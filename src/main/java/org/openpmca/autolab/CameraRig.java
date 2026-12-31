package org.openpmca.autolab;

import android.hardware.Camera;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Log;
import android.util.Pair;

import java.util.List;

/** Puts a goal's plan on Sony's camera and reports what the camera does with it. Main thread only. */
final class CameraRig {
    private static final String TAG = "AutoLab";
    private static final int SEEK_STEPS = 40, SEEK_MS = 360;

    /** what the camera reports, read by the activity */
    volatile int shutterN, shutterD, aperture, widest, narrowest, iso, focal, faces = -1;
    volatile int[] histogram;

    private final Sony sony;
    private final Handler main = new Handler();
    private Goal.Plan plan;
    private int seekLeft, lastSeen;
    private long nudgedAt;

    CameraRig(Sony sony) { this.sony = sony; }

    boolean isOpen() { return sony.isOpen(); }

    /** onShutter runs, on the main thread, each time a picture has been taken */
    void open(final Runnable onShutter) throws Exception {
        sony.open();
        sony.listen("ShutterListener", new Sony.Heard() {
            public void heard(String m, Object[] a) {
                if (!"onShutter".equals(m)) return;
                final boolean ok = (Integer) a[0] == 0;
                main.post(new Runnable() { public void run() { if (ok) onShutter.run(); } });
            }
        });
        sony.listen("ShutterSpeedChangeListener", new Sony.Heard() {
            public void heard(String m, Object[] a) {
                shutterN = field(a[0], "currentShutterSpeed_n");
                shutterD = field(a[0], "currentShutterSpeed_d");
                main.post(seek);
            }
        });
        sony.listen("ApertureChangeListener", new Sony.Heard() {
            public void heard(String m, Object[] a) {
                aperture = field(a[0], "currentAperture");
                widest = field(a[0], "currentAvailableMin");
                narrowest = field(a[0], "currentAvailableMax");
                main.post(seek);
            }
        });
        sony.listen("AutoISOSensitivityListener", new Sony.Heard() {
            public void heard(String m, Object[] a) { iso = (Integer) a[0]; }
        });
        sony.listen("FocalLengthChangeListener", new Sony.Heard() {
            public void heard(String m, Object[] a) { focal = (Integer) a[0]; }
        });
        sony.listen("PreviewAnalizeListener", new Sony.Heard() {
            public void heard(String m, Object[] a) {
                try {
                    Object hist = a[0].getClass().getField("hist").get(a[0]);
                    short[] y = (short[]) hist.getClass().getField("Y").get(hist);
                    int[] out = new int[y.length];
                    for (int i = 0; i < y.length; i++) out[i] = y[i] & 0xffff;
                    histogram = out;
                } catch (Exception e) { histogram = null; }
            }
        });
        if (sony.listen("FaceDetectionListener", new Sony.Heard() {
            public void heard(String m, Object[] a) { faces = a[0] == null ? 0 : ((Object[]) a[0]).length; }
        })) sony.tryCall("startFaceDetection", 0);
        int fixed = number(sony.get("iso"), 0);
        if (fixed > 0) iso = fixed;
    }

    void preview(android.view.SurfaceHolder holder) throws Exception { sony.preview(holder); }

    void close() {
        main.removeCallbacks(seek);
        plan = null;
        sony.close();
    }

    /** the goal's settings, then the aperture or shutter speed walked to where the plan wants it */
    void apply(Goal.Plan plan) {
        this.plan = plan;
        Goal g = plan.goal;
        sony.set("scene-mode", g.mode, "exposure-compensation", String.valueOf(g.brighter), "focus-mode", "auto");
        int[] floor = Exposure.nearest(plan.shutter);
        sony.modify("setISOSensitivity", g.fixedIso ? supportedIso(g.iso) : 0,
                "setISOAutoMax", g.iso,
                "setIsoAutoMinShutterSpeedMode", "manual",
                "setIsoAutoMinShutterSpeedValue", new Pair<Integer, Integer>(floor[0], floor[1]));
        sony.modify("setAutoFocusMode", g.continuousFocus ? "af-c" : "af-s",
                "setDriveMode", g.burst ? "burst" : "single",
                "setBurstDriveSpeed", g.axis == Goal.SHUTTER ? "high" : "low",
                "setFaceDetectionMode", g.faces ? "auto" : "off",
                "setDROMode", "auto",
                "setMeteringMode", "multi");
        if (g.tripod && supports("getSupportedSelfTimers", 2)) sony.modify("setSelfTimer", 2);
        else sony.modify("setSelfTimer", 0);
        iso = g.fixedIso ? g.iso : 0;
        seekLeft = SEEK_STEPS;
        lastSeen = -1;
        main.removeCallbacks(seek);
        main.postDelayed(seek, 300);
    }

    /** one step towards the plan's aperture or shutter speed each time the camera reports a change */
    private final Runnable seek = new Runnable() {
        public void run() {
            if (plan == null || seekLeft <= 0 || !sony.isOpen()) return;
            int seen, shutterBy = 0;
            String step = null;
            if (plan.goal.mode.equals(Goal.S)) {
                if (shutterD == 0) return;
                seen = shutterN * 100000 / shutterD;
                int thirds = Exposure.thirds(Exposure.seconds(shutterN, shutterD), plan.shutter);
                shutterBy = thirds > 0 ? -1 : thirds < 0 ? 1 : 0;      // Sony: positive is faster
            } else {
                if (aperture == 0 || plan.aperture == 0) return;
                seen = aperture;
                if (aperture < plan.aperture * 0.95f && aperture < narrowest) step = "incrementAperture";
                else if (aperture > plan.aperture * 1.05f && aperture > widest) step = "decrementAperture";
            }
            if (step == null && shutterBy == 0) { seekLeft = 0; return; }                 // there
            if (seen == lastSeen) {                                  // not moved yet: wait, or give up
                if (SystemClock.uptimeMillis() - nudgedAt < SEEK_MS - 20) return;
                seekLeft = 0;
                return;
            }
            lastSeen = seen;
            nudgedAt = SystemClock.uptimeMillis();
            seekLeft--;
            if (step == null) sony.nudge("adjustShutterSpeed", shutterBy);
            else sony.nudge(step);
            main.removeCallbacks(this);
            main.postDelayed(this, SEEK_MS);                  // in case no change is reported
        }
    };

    /** left or right while shooting: aperture, or shutter speed in shutter priority */
    void axis(int dir) {
        if (plan == null) return;
        seekLeft = 0;
        if (plan.goal.axis == Goal.SHUTTER) sony.nudge("adjustShutterSpeed", -dir);   // left is faster
        else sony.nudge(dir < 0 ? "decrementAperture" : "incrementAperture");
    }

    /** up or down: brighter or darker by a step, within what the camera allows; returns the new value */
    int brighter(int by) {
        Camera.Parameters p = sony.camera.getParameters();
        int ev = Math.max(p.getMinExposureCompensation(), Math.min(p.getMaxExposureCompensation(), p.getExposureCompensation() + by));
        sony.set("exposure-compensation", String.valueOf(ev));
        return ev;
    }

    int[] evRange() {
        Camera.Parameters p = sony.camera.getParameters();
        return new int[]{p.getMinExposureCompensation(), p.getMaxExposureCompensation(), p.getExposureCompensation()};
    }

    private String previousArea;
    private Pair<?, ?> previousPoint;
    private Auto active;
    private int probe;
    private boolean awaiting;

    boolean assisting() { return active != null; }

    private String aim(Pair<Integer,Integer> point) {
        Object old = sony.read("getFocusAreaMode", null);
        Object modes = sony.read("getSupportedFocusAreaModes", null);
        Object prior = sony.read("getFocusPoint", null);
        if (!(old instanceof String) || !(modes instanceof List)
                || !((List<?>) modes).contains("flex-spot")) return "No flex spot";
        if (!(prior instanceof Pair)) return "No point API";
        previousArea = (String) old;
        previousPoint = (Pair<?, ?>) prior;
        try {
            sony.modify("setFocusAreaMode", "flex-spot", "setFocusPoint", point);
            if ("flex-spot".equals(sony.read("getFocusAreaMode", null))
                    && point.equals(sony.read("getFocusPoint", null))) {
                sony.camera.autoFocus(null);
                return "AF requested";
            }
        } catch (RuntimeException e) { Log.w(TAG, "eye AF", e); }
        restoreArea();
        return "Point refused";
    }

    private void restoreArea() {
        if (previousArea == null) return;
        try { sony.modify("setFocusPoint", previousPoint, "setFocusAreaMode", previousArea); }
        catch (RuntimeException e) { Log.w(TAG, "restore area", e); }
        previousArea = null;
    }

    void endAssist(boolean halfHeld) {
        if (!assisting()) return;
        probe++;
        active.eyeX = -1;
        active = null;
        if (!isOpen()) return;
        if (awaiting) {
            try { sony.camera.setOneShotPreviewCallback(null); } catch (RuntimeException ignored) {}
            awaiting = false;
        }
        if (previousArea != null) {
            sony.unfocus();
            restoreArea();
        }
        if (halfHeld) focus();
    }

    void probePreview(final Auto ui, final android.view.View view) {
        final int id = ++probe;
        active = ui;
        final Camera source = sony.camera;
        class Result implements Camera.PreviewCallback, Runnable {
            boolean valid() { return probe == id && source == sony.camera; }
            void show(String message) {
                ui.toast(message, SystemClock.uptimeMillis());
                view.invalidate();
            }
            public void onPreviewFrame(final byte[] data, Camera camera) {
                if (!valid() || !awaiting) return;
                awaiting = false;
                main.removeCallbacks(this);
                try {
                    Camera.Parameters params = source.getParameters();
                    final Camera.Size size = params.getPreviewSize();
                    final int format = params.getPreviewFormat();
                    final int stride = format == 20 ? 2 : 1;
                    if (format != 17 && format != 16 && format != 20 && format != 842094169) {
                        show("Format " + format);
                        return;
                    }
                    if (size == null || data == null || data.length < size.width*size.height*stride) {
                        show("Bad frame");
                        return;
                    }
                    new Thread(new Runnable() {
                        public void run() {
                            final Pupil hit = Pupil.find(data, size.width, size.height, stride, 0);
                            main.post(new Runnable() {
                                public void run() {
                                    if (!valid()) return;
                                    if (hit == null) { show("No pupil"); return; }
                                    ui.eyeX = (hit.x + .5f) / size.width;
                                    ui.eyeY = (hit.y + .5f) / size.height;
                                    // Hypothesis for body testing: normalized, uncropped preview coordinates.
                                    show(aim(new Pair<Integer,Integer>(Math.round(2000*ui.eyeX)-1000,
                                            Math.round(2000*ui.eyeY)-1000)));
                                }
                            });
                        }
                    }, "Pupil").start();
                } catch (RuntimeException e) { show("Frame error"); }
            }
            public void run() {
                if (!valid() || !awaiting) return;
                awaiting = false;
                try { source.setOneShotPreviewCallback(null); } catch (RuntimeException ignored) {}
                show("No frame");
            }
        }
        Result result = new Result();
        awaiting = true;
        try {
            source.setOneShotPreviewCallback(result);
            main.postDelayed(result, 1500);
        } catch (RuntimeException e) { result.run(); }
    }

    void focus() { sony.focus(); }
    void unfocus() { sony.unfocus(); }
    boolean shoot() { return sony.shoot(); }
    void shutterDone() { sony.shutterDone(); }

    private int supportedIso(int want) {
        Object list = sony.read("getSupportedISOSensitivities", null);
        if (!(list instanceof List)) return want;
        int best = want, gap = Integer.MAX_VALUE;
        for (Object o : (List<?>) list) {
            int v = o instanceof Integer ? (Integer) o : number(String.valueOf(o), 0);
            if (v > 0 && Math.abs(v - want) < gap) { gap = Math.abs(v - want); best = v; }
        }
        return best;
    }

    private boolean supports(String getter, int value) {
        Object list = sony.read(getter, null);
        if (!(list instanceof List)) return false;
        for (Object o : (List<?>) list) if (String.valueOf(o).equals(String.valueOf(value))) return true;
        return false;
    }

    private static int field(Object on, String name) {
        try { return on.getClass().getField(name).getInt(on); } catch (Exception e) { Log.w(TAG, name, e); return 0; }
    }

    static int number(String s, int fallback) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return fallback; }
    }
}
