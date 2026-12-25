// SPDX-License-Identifier: Apache-2.0
package com.choptorch.app;

import java.util.Random;

/** Synthetic motion only: shapes are estimates, not recordings from a phone. */
public class DetectorTest {
    /** Each chop: 70 ms swing then 60 ms stop in the other direction. */
    static int run(float thr, float peak, long[] at, int endMs, float walk, float walkHz) {
        ChopDetector d = new ChopDetector(thr);
        Random r = new Random(1);
        int hits = 0;
        for (int t = 0; t < endMs; t += 20) {
            double x = r.nextGaussian() * 0.3, z = 9.8;
            z += walk * Math.pow(Math.max(0, Math.sin(2 * Math.PI * walkHz * t / 1000)), 4);
            for (long c : at) {
                long k = t - c;
                if (k >= 0 && k < 70) x += peak * Math.sin(Math.PI * k / 70);
                else if (k >= 70 && k < 130) x -= peak * Math.sin(Math.PI * (k - 70) / 60);
            }
            if (d.onSample(t, (float) x, 0, (float) z)) hits++;
        }
        return hits;
    }
    static void check(String n, int got, int want) {
        System.out.println((got == want ? "PASS " : "FAIL ") + n + " got=" + got + " want=" + want);
        if (got != want) System.exit(1);
    }
    public static void main(String[] a) {
        long[] none = {};
        for (int gap = 220; gap <= 540; gap += 40)
            check("double chop gap " + gap, run(18, 35, new long[]{2000, 2000 + gap}, 6000, 0, 1), 1);
        check("on then off", run(18, 35, new long[]{2000, 2350, 5000, 5350}, 9000, 0, 1), 2);
        check("single chop", run(18, 35, new long[]{2000}, 6000, 0, 1), 0);
        check("two slow chops", run(18, 35, new long[]{2000, 3200}, 6000, 0, 1), 0);
        check("four shakes", run(18, 35, new long[]{2000, 2300, 2600, 2900}, 7000, 0, 1), 0);
        check("walking", run(18, 0, none, 20000, 8, 1.9f), 0);
        check("running, hard steps", run(18, 0, none, 20000, 30, 2.8f), 0);
        for (float hz = 2.4f; hz < 3.3f; hz += 0.2f)
            check("running " + hz, run(18, 0, none, 20000, 30, hz), 0);
        check("chop while walking", run(18, 35, new long[]{5000, 5350}, 10000, 6, 1.9f), 1);
        check("light chop, default", run(18, 13, new long[]{2000, 2350}, 6000, 0, 1), 0);
        check("light chop, max sensitivity", run(10, 16, new long[]{2000, 2350}, 6000, 0, 1), 1);
    }
}
