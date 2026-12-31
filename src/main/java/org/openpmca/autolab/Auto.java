package org.openpmca.autolab;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;

/**
 * The whole interface: pick a goal, then shoot with the coach on top of the live view. Coordinates
 * are square pixels on a screen 480 high; the view scales to the panel. Time comes in from outside,
 * so every frame of every animation can be drawn on a desktop.
 */
final class Auto {
    static final int PICK = 0, ENTER = 1, SHOOT = 2;
    static final int H = 480;
    static final long ENTER_MS = 460, HINT_MS = 320, TOAST_MS = 900, WHY_MS = 220, FLASH_MS = 200, CHIP_MS = 260;
    private static final int CARD_W = 210, CARD_H = 240, GAP = 246, BAR = 66;

    static final int INK = 0xff0b0e13, CARD = 0xff171c24, LINE = 0xff252c37, CREAM = 0xfff2f5f7, DIM = 0xff8a94a3,
            MINT = 0xff4fe3b0, AMBER = 0xffffb547, CORAL = 0xffff6b5b;

    int screen = PICK;
    long since;
    int selected;
    Goal.Plan plan;
    Goal.Lens lens = new Goal.Lens(0, 1.5f, 0, 0);
    /** what the camera reports, for the bottom bar */
    float shutter;
    int aperture, iso, ev, shots;
    /** where the creative dial sits, 0 to 1 */
    float axis = 0.5f;
    Coach.Hint hint;
    boolean why;
    String error;
    float eyeX = -1, eyeY;
    int width = 854;

    private float scroll;
    private long drawnAt, chipsAt = -10000, hintAt = -10000, toastAt = -10000, whyAt = -10000, shotAt = -10000;
    private Coach.Hint lastHint;
    private String toast = "";
    private final Ink ink = new Ink();

    // ------------------------------------------------------------------ input

    Goal focused() { return Goal.ALL[selected]; }

    private void go(int to, long now) { screen = to; since = now; }

    /** left or right: the next goal, or the creative dial while shooting; true when handled here */
    void step(int by, long now) {
        if (screen != PICK) return;
        int next = Math.max(0, Math.min(Goal.ALL.length - 1, selected + by));
        if (next != selected) { selected = next; chipsAt = now; }
    }

    void enter(long now) {
        if (screen == PICK) {
            plan = focused().plan(lens);
            go(ENTER, now);
        } else if (screen == SHOOT) {
            why = !why;
            whyAt = now;
        }
    }

    /** MENU. False when there is nowhere left to go back to and the app should close. */
    boolean back(long now) {
        if (screen == PICK) return false;
        if (why) { why = false; whyAt = now; return true; }
        go(PICK, now);
        chipsAt = now;
        return true;
    }

    void tick(long now) { if (screen == ENTER && now - since >= ENTER_MS) go(SHOOT, now); }

    /** a new coaching line; the same one again changes nothing */
    void coach(Coach.Hint next, long now) {
        if (next == null || next.equals(hint)) return;
        lastHint = hint;
        hint = next;
        hintAt = now;
    }

    /** a value the photographer just changed, shown large for a moment */
    void toast(String text, long now) { toast = text; toastAt = now; }

    void shot(long now) { shots++; shotAt = now; }

    // ------------------------------------------------------------------ drawing

    /** draws the current screen; true while something is still moving */
    boolean draw(Canvas c, long now) {
        tick(now);
        long dt = Math.min(100, Math.max(0, now - drawnAt));
        drawnAt = now;
        c.drawColor(0, PorterDuff.Mode.CLEAR);          // whatever is not painted shows the live view
        boolean moving;
        if (screen == PICK) moving = pick(c, now, dt, 1);
        else if (screen == ENTER) moving = entering(c, now, dt);
        else moving = shoot(c, now);
        if (error != null) {
            ink.fill(c, 0, 0, width, 36, 0xe0a02820);
            ink.text(c, error, width / 2f, 24, 16, CREAM, Paint.Align.CENTER, Ink.BOLD);
        }
        return moving;
    }

    private boolean pick(Canvas c, long now, long dt, float shown) {
        scroll = Ink.follow(scroll, selected, dt, 80);
        ink.fill(c, 0, 0, width, H, Ink.alpha(0xec0b0e13, shown));
        float middle = width / 2f;
        for (int pass = 0; pass < 2; pass++) {           // the chosen card last, on top of its neighbours
            for (int i = 0; i < Goal.ALL.length; i++) {
                float away = i - scroll;
                float near = Math.max(0, 1 - Math.abs(away));
                if ((near > 0.5f) != (pass == 1)) continue;
                float x = middle + away * GAP;
                if (x < -CARD_W || x > width + CARD_W) continue;
                card(c, Goal.ALL[i], x, 196 - near * 10, 0.8f + 0.2f * near, near, shown);
            }
        }
        boolean moving = chips(c, focused().plan(lens).chips(), now, shown);
        float left = middle - Goal.ALL.length * 9;
        for (int i = 0; i < Goal.ALL.length; i++) {
            float k = Math.max(0, 1 - Math.abs(i - scroll));
            ink.round(c, left + i * 18 - k * 6, H - 26, left + i * 18 + 8 + k * 6, H - 20, 3,
                    Ink.alpha(Ink.mix(LINE, CREAM, k), shown));
        }
        return moving || scroll != selected;
    }

    /** a goal's card centred on (x, y) */
    private void card(Canvas c, Goal g, float x, float y, float scale, float near, float a) {
        c.save();
        c.translate(x, y);
        c.scale(scale, scale);
        float l = -CARD_W / 2f, t = -CARD_H / 2f;
        ink.round(c, l, t, -l, -t, 28, Ink.alpha(CARD, a));
        for (int i = 3; i >= 1; i--) ink.dot(c, 0, -26, 30 + i * 14, Ink.alpha(g.colour, a * (0.05f + 0.07f * near) * (4 - i) / 3));
        c.save();
        c.translate(0, -26);
        c.scale(0.9f, 0.9f);
        Icons.draw(ink, c, g.id, Ink.alpha(Ink.mix(DIM, g.colour, 0.35f + 0.65f * near), a), Ink.alpha(CARD, a));
        c.restore();
        ink.text(c, g.name, 0, 88, 25, Ink.alpha(Ink.mix(DIM, CREAM, near), a), Paint.Align.CENTER, Ink.BOLD);
        if (near > 0.01f) ink.outline(c, l, t, -l, -t, 28, Ink.alpha(g.colour, a * near), 3);
        c.restore();
    }

    /** the settings of the chosen goal, arriving one after the other */
    private boolean chips(Canvas c, String[] chips, long now, float shown) {
        float gap = 10, total = -gap;
        float[] widths = new float[chips.length];
        for (int i = 0; i < chips.length; i++) {
            widths[i] = ink.width(chips[i], 16, Ink.BOLD) + 26;
            total += widths[i] + gap;
        }
        float x = (width - total) / 2;
        boolean moving = false;
        for (int i = 0; i < chips.length; i++) {
            float k = Ink.out((now - chipsAt - i * 50) / (float) CHIP_MS);
            moving |= k < 1;
            float y = 384 + (1 - k) * 12, a = k * shown;
            ink.round(c, x, y - 21, x + widths[i], y + 11, 16, Ink.alpha(0xff1c232d, a));
            ink.text(c, chips[i], x + widths[i] / 2, y, 16, Ink.alpha(i == 0 ? focused().colour : CREAM, a),
                    Paint.Align.CENTER, Ink.BOLD);
            x += widths[i] + gap;
        }
        return moving;
    }

    /** the chosen card grows past the edges and fades, uncovering the live view */
    private boolean entering(Canvas c, long now, long dt) {
        float t = (now - since) / (float) ENTER_MS;
        float k = Ink.ease(t);
        ink.fill(c, 0, 0, width, H, Ink.alpha(0xec0b0e13, 1 - k));
        card(c, plan.goal, width / 2f, 186 + 54 * k, 1 + k * 3.2f, 1, 1 - Ink.out(t * 1.1f));
        return true;
    }

    private boolean shoot(Canvas c, long now) {
        Goal g = plan.goal;
        boolean moving = false;

        // the goal, top left
        float w = ink.width(g.name, 17, Ink.BOLD) + (shots > 0 ? ink.width("  " + shots, 15, Ink.MONO) : 0);
        ink.round(c, 14, 14, 72 + w, 50, 18, 0xcc0b0e13);
        c.save();
        c.translate(33, 32);
        c.scale(0.17f, 0.17f);
        Icons.draw(ink, c, g.id, g.colour, 0xff0b0e13);
        c.restore();
        ink.text(c, g.name, 54, 38, 17, CREAM, Paint.Align.LEFT, Ink.BOLD);
        if (shots > 0) ink.text(c, String.valueOf(shots), 72 + w - 16, 38, 15, DIM, Paint.Align.RIGHT, Ink.MONO);

        moving |= hint(c, now);

        // the bottom bar: what the camera chose, and the creative dial
        float top = H - BAR;
        ink.fill(c, 0, top, width, H, 0xd90b0e13);
        ink.fill(c, 0, top, width, top + 1, 0x22ffffff);
        float base = H - 26;
        float x = 22;
        x = reading(c, x, base, "SHUTTER", shutter > 0 ? Exposure.format(Exposure.nearest(shutter)) : "--", g.axis == Goal.SHUTTER);
        x = reading(c, x, base, "APERTURE", aperture > 0 ? "f/" + Exposure.fNumber(aperture) : "--", g.axis == Goal.APERTURE);
        x = reading(c, x, base, "ISO", iso > 0 ? String.valueOf(iso) : "AUTO", false);
        reading(c, x, base, "BRIGHTNESS", Exposure.ev(ev), ev != 0);
        dial(c, width - 22, base - 6, g);

        if ("kids".equals(g.id) && eyeX >= 0) {
            x = eyeX * width; float y = eyeY * H;
            for (int sign = -1; sign <= 1; sign += 2) {
                ink.fill(c, x-14, y+sign*14-1, x+14, y+sign*14+1, 0xffffc65c);
                ink.fill(c, x+sign*14-1, y-14, x+sign*14+1, y+14, 0xffffc65c);
            }
        }
        moving |= toast(c, now);
        moving |= whyPanel(c, now);

        long since = now - this.since;
        if (since < 260) {                                // the live view brightening in
            ink.fill(c, 0, 0, width, H, Ink.alpha(0xff0b0e13, 1 - Ink.out(since / 260f)));
            moving = true;
        }
        long flash = now - shotAt;
        if (flash >= 0 && flash < FLASH_MS) {
            ink.fill(c, 0, 0, width, H, Ink.alpha(0xffffffff, 0.55f * (1 - flash / (float) FLASH_MS)));
            moving = true;
        }
        return moving;
    }

    private float reading(Canvas c, float x, float base, String label, String value, boolean lit) {
        ink.text(c, label, x, base - 22, 10, DIM, Paint.Align.LEFT, Ink.BOLD);
        ink.text(c, value, x, base, 21, lit ? CREAM : 0xffc6ccd5, Paint.Align.LEFT, Ink.BOLD);
        return x + Math.max(ink.width(value, 21, Ink.BOLD), ink.width(label, 10, Ink.BOLD)) + 26;
    }

    /** the one thing to do: two words at the ends of a track, and where the camera is on it */
    private void dial(Canvas c, float right, float y, Goal g) {
        float track = width >= 800 ? 150 : 110;
        float r = right - ink.width(g.more, 13, Ink.BOLD);
        float l = r - 12 - track;
        ink.text(c, g.more, right, y + 5, 13, DIM, Paint.Align.RIGHT, Ink.BOLD);
        ink.text(c, g.less, l - 12, y + 5, 13, DIM, Paint.Align.RIGHT, Ink.BOLD);
        ink.round(c, l, y - 2, l + track, y + 2, 2, LINE);
        float at = l + track * Ink.clamp(axis);
        ink.round(c, l, y - 2, at, y + 2, 2, Ink.alpha(g.colour, 0.6f));
        ink.dot(c, at, y, 9, g.colour);
        ink.dot(c, at, y, 4, 0xff0b0e13);
    }

    /** the coach's line, sliding in from the top when it changes */
    private boolean hint(Canvas c, long now) {
        if (hint == null) return false;
        float k = Ink.out((now - hintAt) / (float) HINT_MS);
        if (lastHint != null && k < 1) hintPill(c, lastHint, 30 - 40 * k, 1 - k);
        hintPill(c, hint, 30 + (1 - k) * 22, k);
        boolean fresh = k < 1;
        if (hint.level == Coach.WARN) return true;       // a warning keeps pulsing
        return fresh;
    }

    private void hintPill(Canvas c, Coach.Hint h, float y, float a) {
        int colour = h.level == Coach.WARN ? CORAL : h.level == Coach.TIP ? AMBER : MINT;
        float size = h.level == Coach.GOOD ? 15 : 17;
        float tw = ink.width(h.text, size, Ink.BOLD);
        float key = h.key != 0 ? 34 : 0;
        float w = tw + 46 + key;
        float l = (width - w) / 2 + 40, t = y - 16;          // a little right of centre, clear of the goal
        if (l < 80 + ink.width(plan.goal.name, 17, Ink.BOLD)) l = 80 + ink.width(plan.goal.name, 17, Ink.BOLD);
        ink.round(c, l, t, l + w, t + 34, 17, Ink.alpha(0xe00b0e13, a));
        float pulse = h.level == Coach.WARN ? 0.5f + 0.5f * (float) Math.sin(drawnAt / 160.0) : 1;
        ink.dot(c, l + 20, y + 1, 5, Ink.alpha(colour, a * (0.4f + 0.6f * pulse)));
        if (h.level == Coach.WARN) ink.ring(c, l + 20, y + 1, 5 + 5 * (1 - pulse), Ink.alpha(colour, a * pulse * 0.6f), 2);
        ink.text(c, h.text, l + 34, y + 7, size, Ink.alpha(CREAM, a), Paint.Align.LEFT, Ink.BOLD);
        if (key != 0) arrow(c, l + w - 26, y + 1, h.key, Ink.alpha(colour, a));
    }

    /** a small key cap with a triangle pointing up or down */
    private void arrow(Canvas c, float x, float y, int dir, int colour) {
        ink.round(c, x - 13, y - 12, x + 13, y + 12, 7, Ink.alpha(colour, 0.25f * ((colour >>> 24) / 255f)));
        ink.path.reset();
        ink.path.moveTo(x - 6, y + 3 * dir);
        ink.path.lineTo(x + 6, y + 3 * dir);
        ink.path.lineTo(x, y - 5 * dir);
        ink.path.close();
        ink.shape(c, colour);
    }

    private boolean toast(Canvas c, long now) {
        long age = now - toastAt;
        if (age < 0 || age >= TOAST_MS) return false;
        float in = Ink.out(age / 140f), outk = 1 - Ink.ease((age - TOAST_MS + 260) / 260f);
        float a = Math.min(in, outk);
        float s = 0.9f + 0.1f * in;
        c.save();
        c.translate(width / 2f, plan != null && "kids".equals(plan.goal.id) ? 110 : H / 2f - 20);
        c.scale(s, s);
        float w = ink.width(toast, 44, Ink.BOLD) + 56;
        ink.round(c, -w / 2, -42, w / 2, 26, 22, Ink.alpha(0xd90b0e13, a));
        ink.text(c, toast, 0, 6, 44, Ink.alpha(CREAM, a), Paint.Align.CENTER, Ink.BOLD);
        c.restore();
        return true;
    }

    /** why each setting was chosen, over the live view */
    private boolean whyPanel(Canvas c, long now) {
        float k = Ink.out((now - whyAt) / (float) WHY_MS);
        float a = why ? k : 1 - k;
        if (a <= 0) return false;
        Goal g = plan.goal;
        ink.fill(c, 0, 0, width, H - BAR, Ink.alpha(0x990b0e13, a));
        float pw = Math.min(width - 60, 520), ph = 250;
        c.save();
        c.translate(width / 2f, (H - BAR) / 2f + (1 - a) * 16);
        float l = -pw / 2, t = -ph / 2;
        ink.round(c, l, t, -l, -t, 24, Ink.alpha(CARD, a));
        c.save();
        c.translate(l + 46, t + 44);
        c.scale(0.32f, 0.32f);
        Icons.draw(ink, c, g.id, Ink.alpha(g.colour, a), Ink.alpha(CARD, a));
        c.restore();
        ink.text(c, g.name, l + 82, t + 53, 26, Ink.alpha(CREAM, a), Paint.Align.LEFT, Ink.BOLD);
        for (int i = 0; i < g.why.length; i++) {
            float rowK = why ? Ink.out((now - whyAt - 60 - i * 50) / 240f) : a;
            float y = t + 108 + i * 42 + (1 - rowK) * 8;
            ink.dot(c, l + 40, y - 6, 5, Ink.alpha(g.colour, a * rowK));
            ink.text(c, g.why[i], l + 58, y, 18, Ink.alpha(0xffd5dae1, a * rowK), Paint.Align.LEFT, Ink.PLAIN);
        }
        c.restore();
        return k < 1 || (why && now - whyAt < WHY_MS + 260);
    }
}
