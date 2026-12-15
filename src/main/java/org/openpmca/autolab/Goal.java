package org.openpmca.autolab;

/**
 * What the photographer wants, and the settings a professional would pick for it. A goal is turned
 * into a {@link Plan} for the lens on the camera. No Android here.
 */
public final class Goal {
    /** what left and right change while shooting */
    public static final int APERTURE = 0, SHUTTER = 1;
    public static final String A = "aperture-priority", S = "shutter-speed";

    public final String id, name;
    public final int colour;
    /** aperture-priority or shutter-speed */
    public final String mode;
    /** f-number x100 to start from, clamped to the lens; 0 for the widest */
    public final int aperture;
    /** shutter-priority speed, or the slowest auto ISO may go to, in seconds; 0 for the handheld limit */
    public final float shutter;
    /** times the handheld limit for the slowest shutter speed: 2 is twice as fast */
    public final float steady;
    /** highest ISO auto may use; a fixed ISO when fixedIso */
    public final int iso;
    public final boolean fixedIso, continuousFocus, burst, faces, tripod;
    /** exposure compensation in thirds of a stop */
    public final int brighter;
    /** what left and right change, and the words at each end */
    public final int axis;
    public final String less, more;
    /** one short line for each choice, shown when asked why */
    public final String[] why;

    private Goal(String id, String name, int colour, String mode, int aperture, float shutter, float steady, int iso,
                 boolean fixedIso, boolean continuousFocus, boolean burst, boolean faces, boolean tripod, int brighter,
                 int axis, String less, String more, String... why) {
        this.id = id; this.name = name; this.colour = colour; this.mode = mode; this.aperture = aperture;
        this.shutter = shutter; this.steady = steady; this.iso = iso; this.fixedIso = fixedIso;
        this.continuousFocus = continuousFocus; this.burst = burst; this.faces = faces; this.tripod = tripod;
        this.brighter = brighter; this.axis = axis; this.less = less; this.more = more; this.why = why;
    }

    public static final Goal[] ALL = {
        new Goal("portrait", "Portrait", 0xffff8a7a, A, 200, 1 / 125f, 2, 6400, false, false, false, true, false, 0,
                APERTURE, "Blur", "Sharp",
                "Wide aperture melts the background", "Fast enough for a living face", "Focus follows the eyes"),
        new Goal("kids", "Kids & Pets", 0xffffc65c, A, 280, 1 / 500f, 1, 12800, false, true, true, true, false, 0,
                APERTURE, "Blur", "Sharp",
                "1/500 s freezes sudden moves", "Focus keeps tracking", "Hold the shutter for a burst"),
        new Goal("sports", "Sports", 0xff5fd4ff, S, 0, 1 / 1000f, 1, 12800, false, true, true, false, false, 0,
                SHUTTER, "Freeze", "Flow",
                "1/1000 s stops fast action", "Focus keeps tracking", "Hold the shutter for a burst"),
        new Goal("landscape", "Landscape", 0xff7be08a, A, 800, 0, 1, 1600, false, false, false, false, false, 0,
                APERTURE, "Near", "Deep",
                "f/8 keeps near and far sharp", "Low ISO for clean detail", "Dynamic range help in bright skies"),
        new Goal("night", "Night", 0xffa98bff, A, 0, 0, 1, 12800, false, false, false, false, false, 0,
                APERTURE, "Bright", "Sharp",
                "Widest aperture gathers light", "Slowest speed you can hold steady", "ISO climbs only as far as needed"),
        new Goal("tripod", "Tripod", 0xff8fa3b8, A, 800, 30, 1, 100, true, false, false, false, true, 0,
                APERTURE, "Near", "Deep",
                "Base ISO for the cleanest file", "Long exposures are fine on a tripod", "2 s timer so touching it does not shake"),
        new Goal("food", "Food", 0xffffa45c, A, 400, 1 / 60f, 1, 6400, false, false, false, false, false, 1,
                APERTURE, "Blur", "Sharp",
                "f/4 keeps the dish sharp, the table soft", "A third of a stop brighter looks fresher", "Fast enough for hands"),
    };

    public static int indexOf(String id) {
        for (int i = 0; i < ALL.length; i++) if (ALL[i].id.equals(id)) return i;
        return -1;
    }

    /** the settings for this goal with the lens on the camera */
    public Plan plan(Lens lens) { return new Plan(this, lens); }

    /** what the camera knows about the lens; values of 0 are unknown */
    public static final class Lens {
        /** millimetres, and the sensor's crop factor */
        public final float focal, crop;
        /** widest and narrowest f-number x100 */
        public final int widest, narrowest;

        public Lens(float focal, float crop, int widest, int narrowest) {
            this.focal = focal; this.crop = crop; this.widest = widest; this.narrowest = narrowest;
        }

        /** the full-frame equivalent focal length, 50 mm when unknown */
        public float equivalent() { return (focal > 0 ? focal : 50 / Math.max(1, crop)) * Math.max(1, crop); }

        /** the slowest shutter speed most people hold steady, in seconds */
        public float handheld() { return 1 / equivalent(); }
    }

    /** a goal made concrete for one lens */
    public static final class Plan {
        public final Goal goal;
        /** f-number x100 to aim for, 0 to leave alone */
        public final int aperture;
        /** shutter-priority speed or slowest auto-ISO speed, in seconds */
        public final float shutter;

        Plan(Goal goal, Lens lens) {
            this.goal = goal;
            if (goal.mode.equals(S)) {
                aperture = 0;
            } else {
                int want = goal.aperture == 0 ? 1 : goal.aperture;
                int lo = lens.widest > 0 ? lens.widest : want, hi = lens.narrowest > 0 ? lens.narrowest : want;
                aperture = Math.max(lo, Math.min(hi, want));
            }
            if (goal.tripod || goal.mode.equals(S)) {
                shutter = goal.shutter;
            } else {
                float limit = lens.handheld() / goal.steady;
                shutter = goal.shutter > 0 ? Math.min(goal.shutter, limit) : limit;
            }
        }

        /** short labels for the settings, shown under the goal */
        public String[] chips() {
            String exposure = goal.mode.equals(S) ? Exposure.format(Exposure.nearest(shutter))
                    : "f/" + Exposure.fNumber(aperture);
            String speed = goal.mode.equals(S) ? "Shutter priority" : goal.tripod ? "Up to 30\"" : "\u2265 " + Exposure.format(Exposure.nearest(shutter));
            String iso = goal.fixedIso ? "ISO " + goal.iso : "ISO \u2264 " + goal.iso;
            String focus = goal.tripod ? "2 s timer" : goal.burst ? "Tracking burst" : goal.faces ? "Eye focus" : "Single focus";
            return new String[]{exposure, speed, iso, focus};
        }
    }
}
