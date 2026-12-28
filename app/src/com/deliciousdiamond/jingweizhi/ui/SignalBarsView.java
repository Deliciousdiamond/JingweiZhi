package com.deliciousdiamond.jingweizhi.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Five gently bouncing network signal bars. */
public final class SignalBarsView extends View {
    private Palette palette = Palette.ASIA;
    private ValueAnimator animator;
    private float phase = 0f;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private static final float[] BASE = {0.34f, 0.50f, 0.68f, 0.84f, 1.0f};

    public SignalBarsView(Context c) {
        super(c);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setWillNotDraw(false);
        paint.setStyle(Paint.Style.FILL);
    }

    public void setPalette(Palette p) {
        if (p != null) palette = p;
        invalidate();
    }

    private void start() {
        if (animator == null) {
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(2600L);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(a -> {
                phase = (float) a.getAnimatedValue();
                invalidate();
            });
        }
        if (!animator.isStarted()) animator.start();
    }

    private void stop() {
        if (animator != null) animator.cancel();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (getWindowVisibility() == VISIBLE) start();
    }

    @Override protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) start(); else stop();
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == VISIBLE) {
            if (isAttachedToWindow()) start();
        } else {
            stop();
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        float gap = w * 0.095f;
        float barW = (w - gap * 4f) / 5f;
        float radius = barW * 0.5f;
        float t = phase * (float) Math.PI * 2f;
        for (int i = 0; i < 5; i++) {
            float wave = 0.74f + 0.26f * (float) Math.sin(t + i * 0.85f);
            float bh = Math.max(barW, h * BASE[i] * wave);
            float x = i * (barW + gap);
            rect.set(x, h - bh, x + barW, h);
            paint.setColor(Ui.withAlpha(palette.primary, 70 + i * 35));
            canvas.drawRoundRect(rect, radius, radius, paint);
        }
    }
}
