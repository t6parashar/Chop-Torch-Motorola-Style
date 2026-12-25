// SPDX-License-Identifier: Apache-2.0
package com.choptorch.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.animation.OvershootInterpolator;

/** A Material 3 switch, drawn only: the whole row around it is the control. */
final class SwitchMark extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;
    private boolean on;
    private float at;

    SwitchMark(Context c) {
        super(c);
        d = getResources().getDisplayMetrics().density;
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void set(boolean value, boolean animate) {
        on = value;
        if (!animate) { at = on ? 1 : 0; invalidate(); return; }
        ValueAnimator a = ValueAnimator.ofFloat(at, on ? 1 : 0);
        a.setDuration(240);
        a.setInterpolator(new OvershootInterpolator(1.4f));
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) { at = (float) v.getAnimatedValue(); invalidate(); }
        });
        a.start();
    }

    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(Math.round(52 * d), Math.round(32 * d)); }

    @Override protected void onDraw(Canvas c) {
        c.scale(d, d);
        fill(on ? R.color.accent : R.color.bg);
        c.drawRoundRect(0, 0, 52, 32, 16, 16, p);
        if (!on) {
            fill(R.color.line);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2);
            c.drawRoundRect(1, 1, 51, 31, 15, 15, p);
        }
        fill(on ? R.color.on_accent : R.color.line);
        float x = 16 + 20 * at;
        c.drawCircle(x, 16, Math.max(6, 8 + 4 * at), p);
        if (on) {
            fill(R.color.accent);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2);
            c.drawLine(x - 4.7f, 16.3f, x - 1.7f, 19.3f, p);
            c.drawLine(x - 1.7f, 19.3f, x + 4.7f, 13, p);
        }
    }

    private void fill(int color) { p.setStyle(Paint.Style.FILL); p.setColor(getContext().getColor(color)); }
}
