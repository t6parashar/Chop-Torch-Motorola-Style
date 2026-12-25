// SPDX-License-Identifier: Apache-2.0
package com.choptorch.app;

/**
 * Finds a double chop in accelerometer data. No Android dependencies, so it runs in a plain JVM test.
 * Strong motion is recorded as one episode until the hand is calm. The episode is a double chop when it has two
 * main jolts in the same direction; the raise before the first chop may add a third. Long episodes are ignored.
 */
final class ChopDetector {
    static final long CALM_MS = 450, MAX_EPISODE_MS = 1700, MIN_GAP_MS = 180, MAX_GAP_MS = 750;
    private static final int CAP = 1024;

    private float threshold;
    private final float[] g = new float[3];
    private final float[][] v = new float[CAP][3];
    private final long[] time = new long[CAP];
    private boolean primed, active;
    private int n;
    private long lastMs, start, lastHot;

    /** For the diagnostics card. */
    volatile float force;
    volatile String lastResult = "";

    ChopDetector(float threshold) { this.threshold = threshold; }

    void setThreshold(float t) { threshold = t; }

    /** Returns true once, when a double chop is confirmed. */
    boolean onSample(long ms, float x, float y, float z) {
        if (!primed || ms - lastMs > 1000) {
            g[0] = x; g[1] = y; g[2] = z;
            primed = true; active = false; lastMs = ms;
            return false;
        }
        float dt = Math.max(0, ms - lastMs) / 1000f;
        lastMs = ms;
        float k = dt / (0.5f + dt);
        g[0] += k * (x - g[0]); g[1] += k * (y - g[1]); g[2] += k * (z - g[2]);
        float dx = x - g[0], dy = y - g[1], dz = z - g[2];
        force = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);

        if (force > threshold) {
            if (!active) { active = true; start = ms; n = 0; }
            lastHot = ms;
        }
        if (!active) return false;
        if (n < CAP) { v[n][0] = dx; v[n][1] = dy; v[n][2] = dz; time[n++] = ms; }
        if (ms - lastHot < CALM_MS) return false;
        active = false;
        if (lastHot - start > MAX_EPISODE_MS || n == CAP) { lastResult = "lagataar hilna, ignore kiya"; return false; }
        return judge();
    }

    private boolean judge() {
        int best = 0;
        float peak = 0;
        for (int i = 0; i < n; i++) {
            float m = v[i][0] * v[i][0] + v[i][1] * v[i][1] + v[i][2] * v[i][2];
            if (m > peak) { peak = m; best = i; }
        }
        peak = (float) Math.sqrt(peak);
        float ax = v[best][0] / peak, ay = v[best][1] / peak, az = v[best][2] / peak;
        float high = Math.max(threshold * 0.8f, peak * 0.5f), low = high * 0.5f;
        int jolts = 0;
        boolean above = false, spaced = false;
        long last = 0;
        for (int i = 0; i < n; i++) {
            float p = v[i][0] * ax + v[i][1] * ay + v[i][2] * az;
            if (above) { if (p < low) above = false; continue; }
            if (p < high) continue;
            above = true;
            long gap = time[i] - last;
            if (jolts > 0 && gap < MIN_GAP_MS) continue;
            if (jolts > 0 && gap <= MAX_GAP_MS) spaced = true;
            jolts++;
            last = time[i];
        }
        boolean ok = spaced && jolts <= 3;
        lastResult = (ok ? "double chop mila" : jolts < 2 ? "sirf ek jhatka mila" : "zyada jhatke mile")
                + " (taakat " + Math.round(peak) + ")";
        return ok;
    }
}
