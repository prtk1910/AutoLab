package org.openpmca.autolab;

/** Guided search for a dark pupil surrounded by lighter iris or feathers. */
final class Pupil {
    final int x, y, radius;
    Pupil(int x, int y, int radius) { this.x = x; this.y = y; this.radius = radius; }

    static Pupil find(byte[] frame, int w, int h, int stride, int offset) {
        if (frame == null || w < 64 || h < 64 || w > 8192 || h > 8192 ||
                stride < 1 || stride > 2 || offset < 0 || offset >= stride ||
                frame.length < w * h * stride) return null;
        int side = Math.min(w, h);
        int best = 32;
        Pupil hit = null;
        for (int r = Math.max(3, side / 125); r <= side / 10; r += Math.max(1, r / 3)) {
            int step = Math.max(1, r / 4);
            int a = r * stride, b = a * w;
            int d = (r * 7 / 10) * stride, e = d * w;
            int[] ring = {a, d+e, b, e-d, -a, -d-e, -b, d-e};
            for (int y = h/2-side/5; y <= h/2+side/5; y += step) {
                for (int x = w/2-side/5; x <= w/2+side/5; x += step) {
                    int i = (y*w+x)*stride + offset;
                    int inner = frame[i] & 255;
                    if (inner > 115) continue;
                    int k = (r/3)*stride;
                    inner = (inner + (frame[i+k]&255) + (frame[i-k]&255)
                            + (frame[i+k*w]&255) + (frame[i-k*w]&255))/5;
                    int sum = 0, strong = 0;
                    for (int delta : ring) {
                        int contrast = (frame[i+delta]&255)-inner;
                        if (contrast >= 20) strong++;
                        sum += Math.min(100, contrast);
                    }
                    if (strong < 7) continue;
                    int score = sum/8 - 80*(Math.abs(x-w/2)+Math.abs(y-h/2))/side;
                    if (score > best) {
                        best = score;
                        hit = new Pupil(x, y, r);
                    }
                }
            }
        }
        return hit;
    }
}
