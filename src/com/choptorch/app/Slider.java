// SPDX-License-Identifier: Apache-2.0
package com.choptorch.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.ColorDrawable;
import android.widget.SeekBar;

/** A SeekBar with the look of the new Material slider: thick track, gap, thin handle. */
final class Slider extends SeekBar {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shape = new Path();
    private final float d;

    Slider(Context c) {
        super(c);
        d = getResources().getDisplayMetrics().density;
        setThumb(new ColorDrawable(0));
        setProgressDrawable(new ColorDrawable(0));
        setBackground(null);
        setSplitTrack(false);
        setPadding(px(10), 0, px(10), 0);
        setMinimumHeight(px(48));
    }

    @Override protected synchronized void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), px(48));
    }

    @Override protected synchronized void onDraw(Canvas c) {
        float left = getPaddingLeft(), room = getWidth() - left - getPaddingRight();
        float x = left + room * getProgress() / getMax();
        float top = 10 * d, bottom = 38 * d, gap = 8.5f * d;
        part(c, 0, x - gap, 14, 4, R.color.accent, top, bottom);
        part(c, x + gap, getWidth(), 4, 14, R.color.tone, top, bottom);
        p.setColor(getContext().getColor(R.color.tick));
        for (int i = 0; i <= getMax(); i++) {
            float t = left + room * i / getMax();
            if (Math.abs(t - x) > gap + 3 * d) c.drawCircle(t, 24 * d, 2 * d, p);
        }
        p.setColor(getContext().getColor(R.color.accent));
        float half = (isPressed() ? 1.5f : 2.5f) * d;
        c.drawRoundRect(x - half, 0, x + half, 48 * d, half, half, p);
    }

    private void part(Canvas c, float from, float to, float r1, float r2, int color, float top, float bottom) {
        if (to - from < 2 * d) return;
        float a = Math.min(r1 * d, (to - from) / 2), b = Math.min(r2 * d, (to - from) / 2);
        shape.rewind();
        shape.addRoundRect(from, top, to, bottom, new float[] {a, a, b, b, b, b, a, a}, Path.Direction.CW);
        p.setColor(getContext().getColor(color));
        c.drawPath(shape, p);
    }

    private int px(int v) { return Math.round(v * d); }
}
