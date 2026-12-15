package org.openpmca.autolab;

import android.graphics.Canvas;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.Set;

/** Host checks, no test library: run with test.sh. */
public class AutoLabTest {
    private static int checks;

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) {
        exposure();
        plans();
        coach();
        screens();
        System.out.println("OK " + checks + " checks");
    }

    private static void exposure() {
        check(Exposure.format(1, 250).equals("1/250"), "1/250");
        check(Exposure.format(1, 2).equals("0.5\""), "half second");
        check(Exposure.format(30, 1).equals("30\""), "30 s");
        check(Exposure.format(10, 25).equals("0.4\""), "0.4 s");
        check(Exposure.fNumber(200).equals("2"), "f/2");
        check(Exposure.fNumber(280).equals("2.8"), "f/2.8");
        check(Exposure.fNumber(1100).equals("11"), "f/11");
        check(Exposure.ev(0).equals("\u00b10") && Exposure.ev(1).equals("+0.3") && Exposure.ev(-3).equals("-1.0"), "ev");
        check(Exposure.format(Exposure.nearest(1 / 120f)).equals("1/125"), "nearest 1/125");
        check(Exposure.format(Exposure.nearest(1 / 75f)).equals("1/80"), "nearest 1/80");
        check(Exposure.thirds(1 / 250f, 1 / 125f) == 3, "one stop slower");
        check(Exposure.thirds(1 / 125f, 1 / 250f) == -3, "one stop faster");
        for (int i = 1; i < Exposure.SPEEDS.length; i++)
            check(Exposure.seconds(Exposure.SPEEDS[i]) > Exposure.seconds(Exposure.SPEEDS[i - 1]), "speeds in order " + i);
    }

    private static void plans() {
        Set<String> ids = new HashSet<String>();
        for (Goal g : Goal.ALL) {
            check(ids.add(g.id), "duplicate " + g.id);
            check(g.why.length == 3, g.id + " has three reasons");
            check(g.plan(new Goal.Lens(50, 1, 180, 2200)).chips().length == 4, g.id + " chips");
        }
        Goal.Lens fast50 = new Goal.Lens(50, 1, 180, 2200), kit = new Goal.Lens(50, 1.5f, 400, 2200);
        Goal portrait = Goal.ALL[Goal.indexOf("portrait")];
        check(portrait.plan(fast50).aperture == 200, "portrait at f/2 on a fast lens");
        check(portrait.plan(kit).aperture == 400, "portrait clamped to the kit lens");
        check(portrait.plan(fast50).shutter <= 1 / 125f, "portrait at least 1/125");
        check(Goal.ALL[Goal.indexOf("night")].plan(fast50).aperture == 180, "night wide open");
        check(Goal.ALL[Goal.indexOf("landscape")].plan(fast50).aperture == 800, "landscape f/8");
        Goal.Plan night = Goal.ALL[Goal.indexOf("night")].plan(new Goal.Lens(200, 1, 400, 2200));
        check(Math.abs(night.shutter - 1 / 200f) < 1e-6, "night handheld limit follows the focal length");
        Goal.Plan sports = Goal.ALL[Goal.indexOf("sports")].plan(fast50);
        check(sports.aperture == 0 && sports.shutter == 1 / 1000f, "sports is shutter priority at 1/1000");
        check(Goal.ALL[Goal.indexOf("tripod")].plan(fast50).shutter == 30, "tripod allows 30 s");
        check(new Goal.Lens(0, 1.5f, 0, 0).equivalent() == 50, "unknown focal length is 50 mm equivalent");
        check(Coach.crop("ILCE-7") == 1 && Coach.crop("ILCE-7RM2") == 1 && Coach.crop("DSC-RX1R") == 1, "full frame");
        check(Coach.crop("ILCE-6000") == 1.5f && Coach.crop("NEX-5R") == 1.5f, "APS-C");
        check(Coach.crop("DSC-RX100M4") == 2.7f && Coach.crop("DSC-RX10M2") == 2.7f, "one inch");
    }

    private static Coach.Reading reading(String goal, float shutter, int iso) {
        Coach.Reading r = new Coach.Reading();
        r.lens = new Goal.Lens(50, 1, 180, 2200);
        r.plan = Goal.ALL[Goal.indexOf(goal)].plan(r.lens);
        r.shutter = shutter;
        r.iso = iso;
        return r;
    }

    private static void coach() {
        check(Coach.judge(reading("portrait", 1 / 250f, 200)).text.equals("Ready"), "ready");
        Coach.Hint shake = Coach.judge(reading("portrait", 1 / 15f, 200));
        check(shake.level == Coach.WARN && shake.text.startsWith("1/15"), "shake at 1/15 with 50 mm");
        check(Coach.judge(reading("tripod", 2f, 100)).level == Coach.GOOD, "no shake warning on a tripod");
        check(Coach.judge(reading("kids", 1 / 60f, 12800)).level == Coach.WARN, "too slow to freeze kids");
        Coach.Reading bright = reading("landscape", 1 / 500f, 100);
        bright.histogram = new int[64];
        bright.histogram[30] = 90;
        bright.histogram[63] = 10;
        Coach.Hint lost = Coach.judge(bright);
        check(lost.level == Coach.TIP && lost.key == -1, "clipped highlights point at darker");
        bright.ev = bright.minEv;
        check(Coach.judge(bright).key != -1, "no darker hint at the darkest setting");
        Coach.Reading dark = reading("landscape", 1 / 500f, 100);
        dark.histogram = new int[64];
        dark.histogram[2] = 80;
        dark.histogram[20] = 20;
        check(Coach.judge(dark).key == 1, "dark scene points at brighter");
        check(Coach.judge(reading("night", 1 / 60f, 12800)).text.startsWith("ISO 12800"), "high ISO");
        Coach.Reading faceless = reading("portrait", 1 / 250f, 200);
        faceless.faces = 0;
        check(Coach.judge(faceless).text.startsWith("No face"), "no face");
        faceless.faces = -1;
        check(Coach.judge(faceless).text.equals("Ready"), "unknown faces say nothing");
        check(Math.abs(Coach.share(new int[]{1, 1, 1, 1}, 0, 0.5f) - 0.5f) < 1e-6, "share");
    }

    private static void screens() {
        Graphics2D g = new BufferedImage(854, Auto.H, BufferedImage.TYPE_INT_RGB).createGraphics();
        Canvas c = new Canvas(g);
        for (int width : new int[]{640, 720, 854}) {
            Auto a = new Auto();
            a.width = width;
            long t = 1000;
            for (int i = 0; i < Goal.ALL.length + 2; i++) { a.step(1, t); for (int k = 0; k < 20; k++) a.draw(c, t += 16); }
            check(a.selected == Goal.ALL.length - 1, "stops at the last goal");
            a.enter(t);
            for (int k = 0; k < 40; k++) a.draw(c, t += 16);
            check(a.screen == Auto.SHOOT, "enter ends in shooting");
            a.coach(new Coach.Hint(Coach.WARN, "x", 0), t);
            a.toast("f/4", t);
            a.enter(t);
            check(a.why, "centre opens why");
            for (int k = 0; k < 40; k++) a.draw(c, t += 16);
            check(a.back(t) && !a.why, "menu closes why first");
            check(a.back(t) && a.screen == Auto.PICK, "then back to the goals");
            check(!a.back(t), "and then out");
        }
        g.dispose();
    }
}
