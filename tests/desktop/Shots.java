package org.openpmca.autolab;

import android.graphics.Canvas;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Draws AutoLab's screens on a desktop, over a drawn scene standing in for the live view. */
public class Shots {
    private static final int W = 854;

    /** a park at golden hour with someone in it */
    static BufferedImage scene() {
        BufferedImage i = new BufferedImage(W, Auto.H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = i.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, new Color(0x6f9fd8), 0, 300, new Color(0xf6c89a)));
        g.fillRect(0, 0, W, Auto.H);
        g.setColor(new Color(0xfff1c8));
        g.fill(new Ellipse2D.Float(600, 150, 90, 90));
        g.setColor(new Color(0x5f7f5a));
        Path2D.Float hill = new Path2D.Float();
        hill.moveTo(0, 330); hill.curveTo(200, 260, 420, 300, 560, 280); hill.curveTo(700, 260, 800, 300, W, 290);
        hill.lineTo(W, Auto.H); hill.lineTo(0, Auto.H); hill.closePath();
        g.fill(hill);
        g.setColor(new Color(0x3e5a3c));
        g.fillRect(0, 380, W, 100);
        g.setColor(new Color(0x2b2724));
        g.fill(new Ellipse2D.Float(330, 150, 80, 92));
        Path2D.Float body = new Path2D.Float();
        body.moveTo(270, 480); body.curveTo(270, 300, 300, 250, 370, 250); body.curveTo(440, 250, 470, 300, 470, 480);
        body.closePath();
        g.setColor(new Color(0xc0533f));
        g.fill(body);
        g.dispose();
        return i;
    }

    private static void save(Auto auto, BufferedImage live, long now, File to) throws Exception {
        BufferedImage out = new BufferedImage(W, Auto.H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(live, 0, 0, null);
        auto.draw(new Canvas(g), now);
        g.dispose();
        ImageIO.write(out, "png", to);
    }

    private static void settle(Auto auto, long until) {
        Graphics2D g = new BufferedImage(W, Auto.H, BufferedImage.TYPE_INT_RGB).createGraphics();
        for (long t = until - 1500; t < until; t += 16) auto.draw(new Canvas(g), t);
        g.dispose();
    }

    public static void all(File dir, File icon) throws Exception {
        dir.mkdirs();
        BufferedImage live = scene();
        Auto auto = new Auto();
        auto.width = W;
        auto.lens = new Goal.Lens(50, 1, 180, 2200);
        String[] picks = {"portrait", "sports", "night"};
        long t = 5000;
        for (String id : picks) {
            auto.step(Goal.indexOf(id) - auto.selected, t);
            settle(auto, t + 1000);
            save(auto, live, t + 1000, new File(dir, "pick-" + id + ".png"));
            t += 5000;
        }
        auto.step(-auto.selected, t);
        settle(auto, t + 1000);
        save(auto, live, t + 60, new File(dir, "pick-chips.png"));
        t += 2000;
        auto.enter(t);
        save(auto, live, t + 200, new File(dir, "enter.png"));
        auto.tick(t + Auto.ENTER_MS);
        t += 1000;
        auto.shutter = 1 / 160f; auto.aperture = 200; auto.iso = 400; auto.axis = 0.1f;
        auto.coach(new Coach.Hint(Coach.GOOD, "Ready", 0), t);
        save(auto, live, t + 600, new File(dir, "shoot-ready.png"));
        t += 2000;
        auto.coach(new Coach.Hint(Coach.TIP, "Bright areas are lost", -1), t);
        save(auto, live, t + 150, new File(dir, "shoot-hint-moving.png"));
        save(auto, live, t + 600, new File(dir, "shoot-tip.png"));
        t += 2000;
        auto.shutter = 1 / 20f; auto.iso = 6400;
        auto.coach(new Coach.Hint(Coach.WARN, "1/20 may shake \u2014 brace or add light", 0), t);
        auto.toast("f/2.8", t);
        save(auto, live, t + 400, new File(dir, "shoot-warn.png"));
        t += 2000;
        auto.enter(t);
        save(auto, live, t + 700, new File(dir, "why.png"));
        auto.back(t + 800);
        auto.back(t + 900);
        settle(auto, t + 2000);
        auto.step(Goal.indexOf("sports"), t + 2000);
        settle(auto, t + 3000);
        auto.enter(t + 3000);
        auto.tick(t + 3000 + Auto.ENTER_MS);
        auto.shutter = 1 / 1000f; auto.aperture = 400; auto.iso = 1600; auto.axis = 0.2f; auto.shot(t + 3500);
        auto.coach(new Coach.Hint(Coach.GOOD, "Ready", 0), t + 3500);
        save(auto, live, t + 4500, new File(dir, "shoot-sports.png"));

        BufferedImage i = new BufferedImage(48, 48, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = i.createGraphics();
        Canvas c = new Canvas(g);
        Ink ink = new Ink();
        ink.round(c, 2, 2, 46, 46, 12, Auto.INK);
        c.translate(24, 25);
        c.scale(0.26f, 0.26f);
        ink.ring(c, 0, 0, 62, Auto.MINT, 9);
        ink.path.reset();
        ink.path.moveTo(-26, 30); ink.path.lineTo(0, -34); ink.path.lineTo(26, 30);
        ink.trace(c, Auto.CREAM, 12);
        ink.stroke(c, -14, 8, 14, 8, Auto.CREAM, 10);
        Icons.star(ink, c, 40, -40, 16, Auto.MINT);
        g.dispose();
        ImageIO.write(i, "png", icon);
    }
}
