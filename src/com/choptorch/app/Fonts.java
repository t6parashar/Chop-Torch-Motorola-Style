// SPDX-License-Identifier: Apache-2.0
package com.choptorch.app;

import android.content.Context;
import android.graphics.Typeface;
import java.util.HashMap;
import java.util.Map;

/** Anek, one Indian type family for all six languages. The files hold only the letters the app shows. */
final class Fonts {
    private static final Map<String, Typeface> CACHE = new HashMap<>();

    static Typeface get(Context c, String lang, int weight) {
        String file = "hi".equals(lang) || "mr".equals(lang) ? "AnekDevanagari" : "pa".equals(lang) ? "AnekGurmukhi"
                : "ta".equals(lang) ? "AnekTamil" : "te".equals(lang) ? "AnekTelugu" : "AnekLatin";
        String key = file + weight;
        Typeface t = CACHE.get(key);
        if (t == null) {
            t = new Typeface.Builder(c.getAssets(), "fonts/" + file + ".ttf")
                    .setFontVariationSettings("'wght' " + weight).setWeight(weight).build();
            if (t == null) t = weight >= 600 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT;
            CACHE.put(key, t);
        }
        return t;
    }
}
