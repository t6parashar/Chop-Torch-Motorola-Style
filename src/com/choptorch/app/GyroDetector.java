// SPDX-License-Identifier: Apache-2.0
package com.choptorch.app;

/**
 * Finds a double chop from rotation speed: two quick turns the same way, 120-520 ms apart. It fires during the
 * second chop, with no wait. Legs and arms swing the same way only every 600 ms or more, even when running.
 */
final class GyroDetector {
    static final long MIN_GAP_MS = 120, MAX_GAP_MS = 520, WINDOW_MS = 900, REARM_MS = 100, COOLDOWN_MS = 250;
    static final float SIMILAR = 0.6f, SAME_WAY = 0.7f, MIN_FORCE = 2.5f;
    private static final int KEEP = 6;

    private static final class Turn { float x, y, z, size; long at = Long.MIN_VALUE / 2; }

    private float threshold;
    private final Turn[] past = new Turn[KEEP];
    private Turn now = new Turn();
    private int next;
    private boolean turning, armed = true;
    private long lastFast = Long.MIN_VALUE / 2, firedAt = Long.MIN_VALUE / 2, jolted = Long.MIN_VALUE / 2;

    volatile float speed;
    /** Peak speed of the first chop in the last double chop, for "set chop". */
    float firstChop;
    volatile String lastResult = "";

    GyroDetector(float threshold) {
        this.threshold = threshold;
        for (int i = 0; i < KEEP; i++) past[i] = new Turn();
    }

    void setThreshold(float t) { threshold = t; }

    /** Force without gravity. A chop also jolts the phone; slowly turning it over in the hand does not. */
    void onForce(long ms, float force) { if (force > MIN_FORCE) jolted = ms; }

    /** Rotation in rad/s. Returns true once per double chop. */
    boolean onSample(long ms, float x, float y, float z) {
        speed = (float) Math.sqrt(x * x + y * y + z * z);
        if (speed > threshold * 0.5f) lastFast = ms;
        if (!armed) {
            if (ms - firedAt >= COOLDOWN_MS && ms - lastFast >= REARM_MS) armed = true;
            return false;
        }
        if (turning && (x * now.x + y * now.y + z * now.z) / now.size < 0.3f * now.size) {
            past[next] = now;
            next = (next + 1) % KEEP;
            now = new Turn();
            turning = false;
        }
        if (!turning && speed > threshold) turning = true;
        if (!turning) return false;
        if (speed > now.size) { now.x = x; now.y = y; now.z = z; now.size = speed; now.at = ms; }

        float biggest = now.size;
        for (Turn t : past) if (ms - t.at <= WINDOW_MS) biggest = Math.max(biggest, t.size);
        if (now.size < SIMILAR * biggest || ms - jolted > WINDOW_MS) return false;
        for (Turn t : past) {
            long gap = now.at - t.at;
            if (gap < MIN_GAP_MS || gap > MAX_GAP_MS || t.size < SIMILAR * biggest) continue;
            float cos = (t.x * now.x + t.y * now.y + t.z * now.z) / (t.size * now.size);
            if (cos < SAME_WAY) continue;
            firstChop = t.size;
            armed = false; turning = false;
            now = new Turn();
            for (int i = 0; i < KEEP; i++) past[i] = new Turn();
            firedAt = ms;
            lastResult = "double chop mila (speed " + Math.round(biggest) + ")";
            return true;
        }
        lastResult = "ek chop mila (speed " + Math.round(biggest) + ")";
        return false;
    }
}
