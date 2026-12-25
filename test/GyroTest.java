// SPDX-License-Identifier: Apache-2.0
package com.choptorch.app;

import java.util.Random;

/** Same arm model as SwingTest. Synthetic motion, not phone recordings. */
public class GyroTest {
    static int hits; static double firedAt;
    static void run(float thr, int n, double amp, double down, double up, double raise, boolean lower) {
        GyroDetector d = new GyroDetector(thr); used = d; Random r = new Random(3); hits = 0;
        double h = .002, R = .38, end = 2 + raise + n * down + (n - 1) * up;
        for (int ms = 0; ms < 8000; ms += 10) {
            double t = ms / 1000.0; double[] a = new double[3];
            for (int i = 0; i < 3; i++) {
                double u = t + (i - 1) * h;
                a[i] = SwingTest.angle(u, n, amp, down, up, raise) + (lower ? -.8 * SwingTest.ease((u - end - .1) / .4) : 0);
            }
            double w = (a[2] - a[0]) / (2 * h), al = (a[2] - 2 * a[1] + a[0]) / (h * h);
            d.onForce(ms, (float) Math.hypot(R * al, R * w * w));
            if (d.onSample(ms, (float) (w * .9 + r.nextGaussian() * .1), (float) (w * .43), 0)) { hits++; firedAt = t - end; }
        }
    }
    static int swing(float thr, double hz, double peak) {
        GyroDetector d = new GyroDetector(thr); int c = 0;
        for (int ms = 0; ms < 30000; ms += 10) {
            d.onForce(ms, 25);
            if (d.onSample(ms, (float) (peak * Math.sin(2 * Math.PI * hz * ms / 1000)), 0, 0)) c++;
        }
        return c;
    }
    /** Double chop, pause, double chop: count toggles. */
    static int onOff(float thr, double pause) {
        GyroDetector d = new GyroDetector(thr); int c = 0;
        for (int ms = 0; ms < 6000; ms += 10) {
            double t = ms / 1000.0, w = 0;
            for (double s0 : new double[]{2, 2 + .59 + pause}) {
                double u = t - s0;
                if (u > 0 && u < .17) w = 9 * Math.sin(Math.PI * u / .17);
                else if (u >= .17 && u < .42) w = -6 * Math.sin(Math.PI * (u - .17) / .25);
                else if (u >= .42 && u < .59) w = 9 * Math.sin(Math.PI * (u - .42) / .17);
            }
            d.onForce(ms, 10);
            if (d.onSample(ms, (float) w, 0, 0)) c++;
        }
        return c;
    }
    /** Practise three chops, then see which chops the stored setting accepts. */
    static void practise(double amp, double down) {
        float[] f = new float[3]; double[] vary = {1, .95, 1.08};
        GyroDetector d = null;
        for (int i = 0; i < 3; i++) f[i] = first(amp * vary[i], down);
        float thr = base(f);
        StringBuilder o = new StringBuilder();
        for (double k : new double[]{1.2, 1, .85, .5}) { run(thr, 2, amp * k, down, .22, .4, true); o.append(" x").append(k).append("=").append(hits); }
        run(thr, 1, amp, down, .22, .4, true);
        System.out.printf("set chop amp %.2f down %.2f: thr %.2f, double-chop hits%s, single chop %d%n", amp, down, thr, o, hits);
    }
    static float base(float[] f) { float[] s = f.clone(); java.util.Arrays.sort(s); return Math.max(1.8f, Math.min(8f, s[1] * .7f)); }
    static float first(double amp, double down) { run(1.5f, 2, amp, down, .22, .4, true); return used.firstChop; }
    static GyroDetector used;
    public static void main(String[] z) {
        for (double p : new double[]{.05, .1, .15, .2, .3, .5}) System.out.println("on then off, pause " + p + " s: toggles " + onOff(4f, p));
        for (double a : new double[]{.35, .5, .8, 1.2}) for (double dn : new double[]{.13, .2}) practise(a, dn);
        for (float thr : new float[]{5.2f, 4f, 2.8f}) {
            int ok = 0, all = 0, single = 0, six = 0, light = 0, lightAll = 0; double late = 0;
            for (double amp : new double[]{.35, .5, .7, 1, 1.3}) for (double down : new double[]{.13, .17, .21})
                for (double up : new double[]{.16, .22, .28}) for (double raise : new double[]{.3, .5}) for (boolean low : new boolean[]{false, true}) {
                    run(thr, 2, amp, down, up, raise, low);
                    if (amp < .7) { lightAll++; if (hits == 1) light++; }
                    else { all++; if (hits == 1) { ok++; late += firedAt; } }
                    run(thr, 1, amp, down, up, raise, low); single += hits;
                    run(thr, 6, amp, down, up, raise, low); if (hits > 1) six++;
                }
            System.out.printf("thr %.2f normal %d/%d light %d/%d single-chop false %d/180 repeat toggles %d/180, fires %.0f ms from end of chop 2%n",
                    thr, ok, all, light, lightAll, single, six, late / ok * 1000);
        }
        for (double hz : new double[]{.9, 1.2, 1.4, 1.6}) System.out.println("limb swing " + hz + " Hz false hits " + swing(4f, hz, 7));
    }
}
