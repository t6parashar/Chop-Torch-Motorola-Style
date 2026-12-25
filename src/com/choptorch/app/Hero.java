// SPDX-License-Identifier: Apache-2.0
package com.choptorch.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.Gravity;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;

/** The big card: a torch whose light is an axe blade, with the status text under it. */
final class Hero extends TextView {
    private static final float[] SWING = {0, 26, -30, 18, -30, 0};
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path blade = new Path(), body = new Path(), waves = new Path();
    private final float density;
    private boolean lit, idle, first = true;
    private float glow, swing = 1;

    Hero(Context c) {
        super(c);
        density = getResources().getDisplayMetrics().density;
        setGravity(Gravity.CENTER);
        setIncludeFontPadding(false);
        setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED);
        setTextSize(18);
        setPadding(dp(20), dp(240), dp(20), dp(20));
        setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(5);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        // Same shapes as res/drawable/ic_launcher_art.xml
        blade.moveTo(34, 13);
        blade.cubicTo(25, 13, 16, 8, 9, 0);
        blade.cubicTo(1, 14, 1, 36, 9, 50);
        blade.cubicTo(16, 42, 25, 37, 34, 37);
        blade.close();
        body.addRoundRect(33, 9, 42, 41, 3, 3, Path.Direction.CW);
        Path part = new Path(), cuts = new Path();
        part.addRoundRect(40, 13, 61, 37, new float[] {0, 0, 9, 9, 0, 0, 0, 0}, Path.Direction.CW);
        body.op(part, Path.Op.UNION);
        part.rewind();
        part.addRoundRect(43, 30, 61, 96, new float[] {0, 0, 0, 0, 7, 7, 7, 7}, Path.Direction.CW);
        body.op(part, Path.Op.UNION);
        cuts.addRoundRect(48.5f, 40, 55.5f, 53, 3.5f, 3.5f, Path.Direction.CW);
        for (int y = 64; y <= 80; y += 8) cuts.addRect(42, y, 62, y + 3, Path.Direction.CW);
        body.op(cuts, Path.Op.DIFFERENCE);
        waves.moveTo(70, 6);
        waves.cubicTo(80, 12, 87, 21, 90, 32);
        waves.moveTo(66, 21);
        waves.cubicTo(72, 25, 76, 30, 78, 37);
    }

    void set(boolean lit, boolean on, String text) {
        boolean flip = lit != this.lit && !first;
        this.idle = !on && !lit;
        this.lit = lit;
        if (!text.contentEquals(getText())) setText(text);
        setTextColor(lit ? getContext().getColor(R.color.beam_ink) : getContext().getColor(R.color.white));
        if (flip) animateFlip(); else if (first) glow = lit ? 1 : 0;
        first = false;
        invalidate();
    }

    private void animateFlip() {
        ValueAnimator g = ValueAnimator.ofFloat(glow, lit ? 1 : 0);
        g.setDuration(350);
        g.setInterpolator(new OvershootInterpolator(2.5f));
        g.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) { glow = (float) a.getAnimatedValue(); invalidate(); }
        });
        g.start();
        ValueAnimator s = ValueAnimator.ofFloat(0, 1);
        s.setDuration(520);
        s.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) { swing = (float) a.getAnimatedValue(); invalidate(); }
        });
        s.start();
    }

    @Override protected void onDraw(Canvas c) {
        paint(fill, lit ? R.color.beam : idle ? R.color.idle : R.color.brand);
        float r = dp(32);
        c.drawRoundRect(0, 0, getWidth(), getHeight(), r, r, fill);
        c.save();
        float k = dp(214) / 100f;
        c.translate(getWidth() / 2f - dp(94), dp(14));
        c.scale(k, k);
        c.rotate(-24, 50, 60);
        c.translate(4, 2);
        if (!idle) {
            paint(stroke, lit ? R.color.beam_swing : R.color.brand_swing);
            c.drawPath(waves, stroke);
        }
        c.rotate(angle(), 50, 92);
        c.save();
        float big = 1 + 0.26f * glow;
        c.scale(big, big, 34, 25);
        paint(fill, lit ? R.color.white : idle ? R.color.idle_blade : R.color.brand_blade);
        c.drawPath(blade, fill);
        c.restore();
        paint(fill, lit ? R.color.beam_ink : R.color.white);
        c.drawPath(body, fill);
        c.restore();
        super.onDraw(c);
    }

    private float angle() {
        float at = Math.min(swing, 1) * (SWING.length - 1);
        int i = Math.min((int) at, SWING.length - 2);
        float f = (float) (0.5 - 0.5 * Math.cos(Math.PI * (at - i)));
        return SWING[i] + (SWING[i + 1] - SWING[i]) * f;
    }

    private void paint(Paint p, int color) { p.setColor(getContext().getColor(color)); }
    private int dp(int v) { return Math.round(v * density); }
}
