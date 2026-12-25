// SPDX-License-Identifier: Apache-2.0
package com.choptorch.app;

import java.util.Random;

/** Forearm model: phone at radius R swings through an angle, with gravity rotating in the phone's frame. */
public class SwingTest {
    static double ease(double u) { u = Math.max(0, Math.min(1, u)); return u * u * u * (10 - 15 * u + 6 * u * u); }
    /** Raise, then n times down and (between chops) up. */
    static double angle(double t, int n, double amp, double down, double up, double raise) {
        double a = 0, s = 2.0;
        a += amp * ease((t - s) / raise); s += raise;
        for (int i = 0; i < n; i++) {
            a -= amp * ease((t - s) / down); s += down;
            if (i < n - 1) { a += amp * ease((t - s) / up); s += up; }
        }
        return a;
    }
    static int hits(float thr, int n, double amp, double down, double up, double raise, int stepMs) {
        ChopDetector d = new ChopDetector(thr);
        Random r = new Random(3);
        int hit = 0; double R = 0.38, h = 0.002;
        for (int ms = 0; ms < 8000; ms += stepMs) {
            double t = ms / 1000.0, a = angle(t, n, amp, down, up, raise);
            double p = angle(t + h, n, amp, down, up, raise), m = angle(t - h, n, amp, down, up, raise);
            double w = (p - m) / (2 * h), al = (p - 2 * a + m) / (h * h);
            double x = R * al + 9.8 * Math.cos(a) + r.nextGaussian() * .3, y = -R * w * w + 9.8 * Math.sin(a);
            if (d.onSample(ms, (float) x, (float) y, 0)) hit++;
        }
        return hit;
    }
    public static void main(String[] z) {
        float thr = Float.parseFloat(z[0]);
        int ok = 0, all = 0, bad = 0, others = 0;
        for (double amp : new double[]{0.7, 1.0, 1.3})
            for (double down : new double[]{.13, .17, .21})
                for (double up : new double[]{.16, .22, .28})
                    for (double raise : new double[]{.3, .5})
                        for (int step : new int[]{10, 20}) {
                            all++; if (hits(thr, 2, amp, down, up, raise, step) == 1) ok++;
                            others += 2;
                            bad += hits(thr, 1, amp, down, up, raise, step) + hits(thr, 6, amp, down, up, raise, step);
                        }
        System.out.println("double chops caught " + ok + "/" + all + ", false hits on 1 or 6 chops " + bad + "/" + others);
    }
}
