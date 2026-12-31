package org.openpmca.autolab;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Log;
import android.view.KeyEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.widget.FrameLayout;

/** Connects the keys and the camera to {@link Auto}, and runs the coach twice a second. */
public class MainActivity extends Activity implements SurfaceHolder.Callback {
    private static final String TAG = "AutoLab";
    private static final int COACH_MS = 450, STUCK_MS = 6000;

    private final Auto auto = new Auto();
    private final Handler main = new Handler();
    private CameraRig rig;
    private View view;
    private SurfaceView live;
    private boolean surfaceReady, shutterHeld, halfHeld;
    private long exposingSince;
    private float aspect, crop;
    private int screen = Auto.PICK;
    private Coach.Hint candidate;
    private int agreed;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        rig = new CameraRig(new Sony(getPreferences(MODE_PRIVATE)));
        crop = Coach.crop(Build.MODEL);
        int last = Goal.indexOf(getPreferences(MODE_PRIVATE).getString("goal", ""));
        if (last >= 0) auto.selected = last;
        FrameLayout root = new FrameLayout(this);
        live = new SurfaceView(this);
        live.getHolder().setType(SurfaceHolder.SURFACE_TYPE_PUSH_BUFFERS);
        live.getHolder().addCallback(this);
        root.addView(live);
        view = new AutoView(this);
        root.addView(view);
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        aspect = Sony.displayAspect();
        Sony.announce(this, getClass());
        openCamera();
        main.post(coach);
        view.invalidate();
    }

    @Override
    protected void onPause() {
        main.removeCallbacksAndMessages(null);
        halfHeld = false;
        rig.endAssist(false);
        rig.close();
        screen = Auto.PICK;
        super.onPause();
    }

    private void openCamera() {
        if (rig.isOpen()) return;
        try {
            rig.open(new Runnable() {
                public void run() {
                    exposingSince = 0;
                    if (!shutterHeld) rig.shutterDone();
                    auto.shot(SystemClock.uptimeMillis());
                    view.invalidate();
                }
            });
            auto.error = null;
            startPreview();
            if (auto.screen != Auto.PICK) rig.apply(auto.plan);
        } catch (Throwable t) {
            Log.e(TAG, "camera did not open", t);
            auto.error = "Camera unavailable";
        }
    }

    private void startPreview() {
        if (!surfaceReady || !rig.isOpen()) return;
        try {
            rig.preview(live.getHolder());
        } catch (Exception e) {                         // just reopened, the camera can refuse the first time
            Log.w(TAG, "preview", e);
            main.postDelayed(new Runnable() { public void run() { startPreview(); } }, 250);
        }
    }

    public void surfaceCreated(SurfaceHolder holder) { surfaceReady = true; startPreview(); }
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {}
    public void surfaceDestroyed(SurfaceHolder holder) { surfaceReady = false; }

    /** what the lens is, as far as the camera has said */
    private Goal.Lens lens() { return new Goal.Lens(rig.focal, crop, rig.widest, rig.narrowest); }

    /** brings the camera in line with the screen */
    private void sync() {
        if (auto.screen == screen) return;
        int from = screen;
        screen = auto.screen;
        if (screen == Auto.ENTER && rig.isOpen()) {
            rig.apply(auto.plan);
            int[] ev = rig.evRange();
            auto.ev = ev[2];
            getPreferences(MODE_PRIVATE).edit().putString("goal", auto.plan.goal.id).commit();
            candidate = null;
            auto.hint = null;
        }
        if (screen == Auto.PICK && from != Auto.PICK) auto.lens = lens();
    }

    /** reads the camera into the screen, and asks the coach; a new line has to hold for two looks */
    private final Runnable coach = new Runnable() {
        public void run() {
            main.postDelayed(this, COACH_MS);
            if (!rig.isOpen()) return;
            auto.lens = lens();
            auto.shutter = Exposure.seconds(rig.shutterN, rig.shutterD);
            auto.aperture = rig.aperture;
            auto.iso = rig.iso;
            auto.axis = axis();
            if (auto.screen != Auto.SHOOT || auto.plan == null) return;
            Coach.Reading r = new Coach.Reading();
            r.plan = auto.plan;
            r.lens = auto.lens;
            r.shutter = auto.shutter;
            r.aperture = auto.aperture;
            r.iso = auto.iso;
            r.faces = rig.faces;
            r.histogram = rig.histogram;
            int[] ev = rig.evRange();
            r.minEv = ev[0];
            r.maxEv = ev[1];
            r.ev = auto.ev = ev[2];
            Coach.Hint next = Coach.judge(r);
            agreed = next.equals(candidate) ? agreed + 1 : 0;
            candidate = next;
            if (agreed >= 1 || auto.hint == null) auto.coach(next, SystemClock.uptimeMillis());
            view.invalidate();
        }
    };

    /** where the creative dial sits: aperture or shutter speed between the ends the camera allows */
    private float axis() {
        if (auto.plan != null && auto.plan.goal.axis == Goal.SHUTTER) {
            float s = Exposure.seconds(rig.shutterN, rig.shutterD);
            if (s <= 0) return 0.5f;
            return (float) (Math.log(s * 4000) / Math.log(4000 / 30.0));
        }
        if (rig.aperture <= 0 || rig.narrowest <= rig.widest) return 0.5f;
        return (float) (Math.log(rig.aperture / (double) rig.widest) / Math.log(rig.narrowest / (double) rig.widest));
    }

    private final class AutoView extends View {
        AutoView(Context context) { super(context); }

        @Override
        protected void onDraw(Canvas canvas) {
            float shape = aspect > 0 ? aspect : getWidth() / (float) getHeight();
            auto.width = Math.round(Auto.H * shape);
            canvas.save();
            canvas.scale(getWidth() / (float) auto.width, getHeight() / (float) Auto.H);
            boolean moving = auto.draw(canvas, SystemClock.uptimeMillis());
            canvas.restore();
            if (auto.screen != screen) main.post(new Runnable() { public void run() { sync(); } });
            if (moving) invalidate();
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        long now = SystemClock.uptimeMillis();
        boolean exposing = exposingSince != 0 && now - exposingSince < STUCK_MS;
        boolean repeat = event.getRepeatCount() > 0;
        boolean shooting = auto.screen == Auto.SHOOT && rig.isOpen();
        int code = event.getScanCode();
        int dial = Sony.dial(code);
        if (code == Sony.LEFT) dial = -1;
        if (code == Sony.RIGHT) dial = 1;
        if (dial != 0) {
            if (auto.screen == Auto.PICK) auto.step(dial, now);
            else if (shooting && !auto.why) {
                rig.axis(dial);
                final long at = now;
                main.postDelayed(new Runnable() {          // the camera reports the new value a moment later
                    public void run() { auto.toast(toastText(), at + 120); view.invalidate(); }
                }, 120);
            }
        } else switch (code) {
            case Sony.UP: case Sony.DOWN:
                if (shooting && !auto.why) {
                    auto.ev = rig.brighter(code == Sony.UP ? 1 : -1);
                    auto.toast(Exposure.ev(auto.ev), now);
                }
                break;
            case Sony.CENTRE:
                if (repeat) break;
                if (shooting && "kids".equals(auto.plan.goal.id)) {
                    if (!exposing && !halfHeld && !rig.assisting()) {
                        auto.toast(rig.assist(), now);
                        rig.probePreview(auto, view);
                    }
                } else auto.enter(now);
                break;
            case Sony.MENU: case Sony.SK1: case Sony.TRASH: case Sony.SK2:
                if (!repeat && !exposing) {
                    rig.endAssist(halfHeld);
                    if (!auto.back(now)) finish();
                }
                break;
            case Sony.HALF: if (shooting && !repeat) { halfHeld = true; if (!rig.assisting()) rig.focus(); } break;
            case Sony.FULL:
                if (shooting && !repeat && !exposing) {
                    shutterHeld = true;
                    if (rig.shoot()) exposingSince = now;
                }
                break;
            default: return super.onKeyDown(keyCode, event);
        }
        sync();
        view.invalidate();
        return true;
    }

    private String toastText() {
        if (auto.plan != null && auto.plan.goal.axis == Goal.SHUTTER)
            return Exposure.format(rig.shutterN, rig.shutterD);
        return "f/" + Exposure.fNumber(rig.aperture);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        int code = event.getScanCode();
        switch (code) {
            case Sony.CENTRE: rig.endAssist(halfHeld); return true;
            case Sony.HALF:
                halfHeld = false;
                if (auto.screen == Auto.SHOOT && rig.isOpen() && !rig.assisting()) rig.unfocus();
                return true;
            case Sony.FULL:
                if (shutterHeld && rig.isOpen()) rig.shutterDone();
                shutterHeld = false;
                return true;
            case Sony.LEFT: case Sony.RIGHT: case Sony.UP: case Sony.DOWN: case Sony.MENU:
            case Sony.SK1: case Sony.TRASH: case Sony.SK2: case Sony.PLAY:
                return true;
            default: return Sony.dial(code) != 0 || super.onKeyUp(keyCode, event);
        }
    }

    @Override
    public void onBackPressed() {
        if (!auto.back(SystemClock.uptimeMillis())) finish();
        else { sync(); view.invalidate(); }
    }
}
