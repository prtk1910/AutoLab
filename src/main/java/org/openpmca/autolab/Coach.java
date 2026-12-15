package org.openpmca.autolab;

/**
 * Looks at what the camera reports while shooting and says the one thing most worth fixing.
 * Rules, not a trained model: each is a check a photographer would make. No Android here.
 */
public final class Coach {
    public static final int GOOD = 0, TIP = 1, WARN = 2;

    /** what the camera reports; 0 or null is unknown, faces is -1 when the body does not say */
    public static final class Reading {
        public Goal.Plan plan;
        public Goal.Lens lens;
        public float shutter;
        public int aperture, iso, ev, minEv = -9, maxEv = 9, faces = -1;
        public int[] histogram;
    }

    public static final class Hint {
        public final int level;
        public final String text;
        /** the key that fixes it: 1 up (brighter), -1 down (darker), 0 none */
        public final int key;

        Hint(int level, String text, int key) { this.level = level; this.text = text; this.key = key; }

        @Override public boolean equals(Object o) {
            return o instanceof Hint && ((Hint) o).level == level && ((Hint) o).text.equals(text) && ((Hint) o).key == key;
        }

        @Override public int hashCode() { return text.hashCode() * 31 + level * 3 + key; }
    }

    private Coach() {}

    public static Hint judge(Reading r) {
        Goal goal = r.plan.goal;
        float handheld = r.lens.handheld();
        if (r.shutter > 0 && !goal.tripod && r.shutter > handheld * 1.05f)
            return new Hint(WARN, Exposure.format(Exposure.nearest(r.shutter)) + " may shake \u2014 brace or add light", 0);
        if (r.shutter > 0 && goal.burst && r.shutter > r.plan.shutter * 1.5f)
            return new Hint(WARN, "Too dark to freeze motion \u2014 find more light", 0);
        if (r.histogram != null) {
            float clipped = share(r.histogram, 0.97f, 1f), dark = share(r.histogram, 0f, 0.12f),
                    bright = share(r.histogram, 0.5f, 1f);
            if (clipped > 0.02f && r.ev > r.minEv) return new Hint(TIP, "Bright areas are lost", -1);
            if (dark > 0.5f && bright < 0.05f && r.ev < r.maxEv) return new Hint(TIP, "Scene looks too dark", 1);
        }
        if (!goal.fixedIso && r.iso >= 6400) return new Hint(TIP, "ISO " + r.iso + " \u2014 grainy, move toward light", 0);
        if (goal.faces && !goal.burst && r.faces == 0) return new Hint(TIP, "No face found \u2014 step closer", 0);
        if (goal.tripod && r.shutter > handheld) return new Hint(GOOD, "Long exposure \u2014 hands off the tripod", 0);
        return new Hint(GOOD, "Ready", 0);
    }

    /** the part of the histogram between two brightnesses, from 0 to 1 */
    static float share(int[] histogram, float from, float to) {
        long all = 0, in = 0;
        int n = histogram.length;
        for (int i = 0; i < n; i++) {
            all += histogram[i];
            float at = (i + 0.5f) / n;
            if (at >= from && at <= to) in += histogram[i];
        }
        return all == 0 ? 0 : in / (float) all;
    }

    /** the sensor's crop factor from the model name */
    public static float crop(String model) {
        if (model == null) return 1.5f;
        if (model.startsWith("ILCE-7") || model.startsWith("ILCE-9")
                || (model.startsWith("DSC-RX1") && !model.startsWith("DSC-RX10"))) return 1;
        if (model.startsWith("DSC-RX100") || model.startsWith("DSC-RX10")) return 2.7f;
        if (model.startsWith("DSC-HX") || model.startsWith("DSC-WX")) return 5.6f;
        return 1.5f;
    }
}
