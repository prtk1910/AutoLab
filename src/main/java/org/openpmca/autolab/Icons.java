package org.openpmca.autolab;

import android.graphics.Canvas;

/** The goals drawn as simple shapes, centred on the origin and about 100 across. */
final class Icons {
    private Icons() {}

    static void draw(Ink ink, Canvas c, String id, int colour, int back) {
        if (id.equals("portrait")) portrait(ink, c, colour);
        else if (id.equals("kids")) paw(ink, c, colour);
        else if (id.equals("sports")) ball(ink, c, colour, back);
        else if (id.equals("landscape")) mountains(ink, c, colour, back);
        else if (id.equals("night")) moon(ink, c, colour, back);
        else if (id.equals("tripod")) tripod(ink, c, colour);
        else if (id.equals("food")) bowl(ink, c, colour);
    }

    private static void portrait(Ink ink, Canvas c, int colour) {
        ink.dot(c, 0, -16, 22, colour);
        ink.path.reset();
        ink.path.moveTo(-42, 46);
        ink.path.cubicTo(-42, 14, -22, 8, 0, 8);
        ink.path.cubicTo(22, 8, 42, 14, 42, 46);
        ink.path.close();
        ink.shape(c, colour);
    }

    private static void paw(Ink ink, Canvas c, int colour) {
        ink.path.reset();
        ink.path.moveTo(0, 2);
        ink.path.cubicTo(24, 2, 34, 30, 22, 40);
        ink.path.cubicTo(12, 48, -12, 48, -22, 40);
        ink.path.cubicTo(-34, 30, -24, 2, 0, 2);
        ink.shape(c, colour);
        ink.dot(c, -32, -12, 11, colour);
        ink.dot(c, -12, -30, 12, colour);
        ink.dot(c, 12, -30, 12, colour);
        ink.dot(c, 32, -12, 11, colour);
    }

    private static void ball(Ink ink, Canvas c, int colour, int back) {
        for (int i = 0; i < 3; i++) ink.stroke(c, -50, -14 + i * 14, -30 - i * 4, -14 + i * 14, Ink.alpha(colour, 0.6f), 5);
        ink.dot(c, 10, 0, 34, colour);
        ink.path.reset();
        ink.path.moveTo(-14, -24);
        ink.path.cubicTo(4, -8, 4, 8, -14, 24);
        ink.trace(c, back, 4);
        ink.path.reset();
        ink.path.moveTo(34, -24);
        ink.path.cubicTo(16, -8, 16, 8, 34, 24);
        ink.trace(c, back, 4);
        ink.stroke(c, -24, 0, 44, 0, back, 4);
    }

    private static void mountains(Ink ink, Canvas c, int colour, int back) {
        ink.dot(c, 26, -26, 14, Ink.alpha(colour, 0.7f));
        ink.path.reset();
        ink.path.moveTo(-50, 40);
        ink.path.lineTo(-14, -18);
        ink.path.lineTo(6, 12);
        ink.path.lineTo(20, -4);
        ink.path.lineTo(50, 40);
        ink.path.close();
        ink.shape(c, colour);
        ink.path.reset();
        ink.path.moveTo(-24, -2);
        ink.path.lineTo(-14, -18);
        ink.path.lineTo(-4, -2);
        ink.path.lineTo(-10, 2);
        ink.path.lineTo(-16, -4);
        ink.path.close();
        ink.shape(c, Ink.alpha(back, 0.55f));
    }

    private static void moon(Ink ink, Canvas c, int colour, int back) {
        crescent(ink, c, -6, 4, 34, 12, -8, 30, colour);
        star(ink, c, 30, -30, 8, colour);
        star(ink, c, 40, 14, 5, colour);
        star(ink, c, 14, 34, 4, colour);
    }

    /** the disc (x, y, r) less the disc (cx, cy, cr) */
    static void crescent(Ink ink, Canvas c, float x, float y, float r, float cx, float cy, float cr, int colour) {
        double away = Math.atan2(y - cy, x - cx), toward = away + Math.PI;
        ink.path.reset();
        boolean first = true;
        for (int i = 0; i <= 48; i++) {                       // round the outer disc, away from the bite
            double a = away - Math.PI + i * Math.PI * 2 / 48;
            float px = x + r * (float) Math.cos(a), py = y + r * (float) Math.sin(a);
            if (Math.hypot(px - cx, py - cy) < cr) continue;
            if (first) ink.path.moveTo(px, py); else ink.path.lineTo(px, py);
            first = false;
        }
        for (int i = 48; i >= 0; i--) {                       // back along the bite's edge
            double a = toward + i * Math.PI * 2 / 48;
            float px = cx + cr * (float) Math.cos(a), py = cy + cr * (float) Math.sin(a);
            if (Math.hypot(px - x, py - y) > r) continue;
            ink.path.lineTo(px, py);
        }
        ink.path.close();
        ink.shape(c, colour);
    }

    /** a four-pointed sparkle */
    static void star(Ink ink, Canvas c, float x, float y, float r, int colour) {
        ink.path.reset();
        ink.path.moveTo(x, y - r);
        ink.path.quadTo(x, y, x + r, y);
        ink.path.quadTo(x, y, x, y + r);
        ink.path.quadTo(x, y, x - r, y);
        ink.path.quadTo(x, y, x, y - r);
        ink.shape(c, colour);
    }

    private static void tripod(Ink ink, Canvas c, int colour) {
        ink.round(c, -26, -46, 26, -14, 6, colour);
        ink.dot(c, 0, -30, 9, Ink.alpha(0xff000000, 0.45f));
        ink.round(c, -8, -14, 8, -4, 2, colour);
        ink.stroke(c, 0, -4, -30, 46, colour, 6);
        ink.stroke(c, 0, -4, 30, 46, colour, 6);
        ink.stroke(c, 0, -4, 0, 46, colour, 6);
    }

    private static void bowl(Ink ink, Canvas c, int colour) {
        for (int i = -1; i <= 1; i++) {
            ink.path.reset();
            ink.path.moveTo(i * 16, -10);
            ink.path.cubicTo(i * 16 - 8, -22, i * 16 + 8, -30, i * 16, -44);
            ink.trace(c, Ink.alpha(colour, 0.7f), 4);
        }
        ink.path.reset();
        ink.path.moveTo(-46, 0);
        ink.path.lineTo(46, 0);
        ink.path.cubicTo(44, 30, 24, 42, 0, 42);
        ink.path.cubicTo(-24, 42, -44, 30, -46, 0);
        ink.shape(c, colour);
    }
}
