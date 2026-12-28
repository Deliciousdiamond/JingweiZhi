package com.deliciousdiamond.jingweizhi.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Indeterminate Material 3-style linear progress indicator. */
public final class LinearProgressView extends View {
    private Palette palette = Palette.ASIA;
    private ValueAnimator animator;
    private float phase = 0f;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    public LinearProgressView(Context c) {
        super(c);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        paint.setStyle(Paint.Style.FILL);
    }

    public void setPalette(Palette p) {
        if (p != null) palette = p;
        invalidate();
    }

    @Override public void setVisibility(int visibility) {
        super.setVisibility(visibility);
        if (visibility == VISIBLE) start(); else stop();
    }

    private void start() {
        if (animator == null) {
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(1500L);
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
        if (getVisibility() == VISIBLE) start();
    }

    @Override protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE && getVisibility() == VISIBLE) start(); else stop();
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == VISIBLE) {
            if (isAttachedToWindow() && getVisibility() == VISIBLE) start();
        } else {
            stop();
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        float r = h * 0.5f;
        paint.setColor(Ui.withAlpha(palette.primary, 42));
        rect.set(0, 0, w, h);
        canvas.drawRoundRect(rect, r, r, paint);
        float seg = w * 0.34f;
        float x = -seg + (w + seg) * phase;
        paint.setColor(palette.primary);
        rect.set(x, 0, x + seg, h);
        canvas.drawRoundRect(rect, r, r, paint);
    }
}
