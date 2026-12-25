// SPDX-License-Identifier: Apache-2.0
package com.choptorch.app;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Settings survive an app update because Android keeps this file. Never rename the file or these keys, or change what
 * a stored value means: people would lose their settings on the next update.
 */
final class Prefs {
    static final String ENABLED = "enabled", SENSITIVITY = "sensitivity_gyro", VIBRATE = "vibrate", POCKET = "pocket_guard", AUTO_OFF = "auto_off_min",
            LANG = "lang";

    static SharedPreferences get(Context c) { return c.getSharedPreferences("chop", Context.MODE_PRIVATE); }

    static final String BASE = "chop_base";
    static final float DEFAULT_BASE = 4f;

    /** Needed rotation speed in rad/s. "Set chop" stores the base; the slider moves it 30% either way. */
    static float turnSpeed(SharedPreferences p) {
        return p.getFloat(BASE, DEFAULT_BASE) * (1.3f - 0.06f * p.getInt(SENSITIVITY, 5));
    }

    /** Base from three practice chops: the middle one, with room for a somewhat slower chop later. */
    static float baseFrom(float[] three) {
        float[] s = three.clone();
        java.util.Arrays.sort(s);
        return Math.max(1.8f, Math.min(8f, s[1] * 0.7f));
    }

    /** Proximity sensors report cm, or only 0 and their maximum. */
    static boolean covered(float value, float maxRange) { return value < Math.min(5f, maxRange); }

    /** For phones without a gyroscope. Slider 0..10 to force in m/s^2: 0 needs a hard chop (22), 10 a light one (7). */
    static float threshold(SharedPreferences p) { return 22f - 1.5f * p.getInt(SENSITIVITY, 5); }
}
