package com.deliciousdiamond.jingweizhi.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** A designed cover fallback shown before (or instead of) a Baike photo. */
public final class CoverPlaceholderView extends View {
    private Palette palette = Palette.ASIA;
    private String label = "";
    private ValueAnimator animator;
    private float phase = 0f;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public CoverPlaceholderView(Context c) {
        super(c);
        setWillNotDraw(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        textPaint.setTypeface(Ui.typeface(Ui.TF_SERIF_BOLD));
        textPaint.setTextAlign(Paint.Align.RIGHT);
    }

    public void setPalette(Palette p) {
        if (p != null) palette = p;
        invalidate();
    }

    public void setLabel(String text) {
        label = text == null ? "" : text.trim();
        invalidate();
    }

    private void start() {
        if (!isShown()) return;
        if (animator == null) {
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(22000L);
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
        Context c = getContext();
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0, 0, w, h,
                new int[]{Ui.mix(palette.primaryContainer, Ui.SURFACE_HIGH, 0.25f), 0xFF132130, 0xFF090F18},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);

        // Coloured glows.
        paint.setShader(new RadialGradient(w * 0.84f, h * 0.18f, w * 0.62f,
                new int[]{Ui.withAlpha(palette.glow1, 108), Ui.withAlpha(palette.glow1, 0)},
                null, Shader.TileMode.CLAMP));
        canvas.drawCircle(w * 0.84f, h * 0.18f, w * 0.62f, paint);
        paint.setShader(new RadialGradient(w * 0.14f, h * 0.98f, w * 0.56f,
                new int[]{Ui.withAlpha(palette.glow2, 78), Ui.withAlpha(palette.glow2, 0)},
                null, Shader.TileMode.CLAMP));
        canvas.drawCircle(w * 0.14f, h * 0.98f, w * 0.56f, paint);

        // Faint dot grid.
        dotPaint.setColor(0x1BFFFFFF);
        float step = Ui.dp(c, 24);
        for (float y = step * 0.6f; y < h; y += step) {
            for (float x = step * 0.6f; x < w; x += step) {
                canvas.drawCircle(x, y, Math.max(0.8f, Ui.dp(c, 0.8f)), dotPaint);
            }
        }

        // Decorative orbits + rotating arc.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, Ui.dp(c, 1f)));
        paint.setColor(Ui.withAlpha(palette.primary, 52));
        canvas.drawCircle(w * 0.84f, h * 0.28f, h * 0.72f, paint);
        paint.setColor(Ui.withAlpha(palette.primary, 32));
        canvas.drawCircle(w * 0.84f, h * 0.28f, h * 1.03f, paint);
        RectF arc = new RectF(w * 0.84f - h * 0.72f, h * 0.28f - h * 0.72f,
                w * 0.84f + h * 0.72f, h * 0.28f + h * 0.72f);
        paint.setStrokeWidth(Math.max(1.4f, Ui.dp(c, 1.8f)));
        paint.setColor(Ui.withAlpha(palette.tertiary, 130));
        canvas.drawArc(arc, phase * 360f, 62f, false, paint);

        // Large ghost glyph.
        if (!label.isEmpty()) {
            int cp = label.codePointAt(0);
            String glyph = new String(Character.toChars(cp));
            if (cp < 128) glyph = glyph.toUpperCase();
            textPaint.setTextSize(h * 0.72f);
            textPaint.setColor(Ui.withAlpha(Ui.ON_SURFACE, 42));
            canvas.drawText(glyph, w * 0.92f, h * 0.92f, textPaint);
        }
    }
}
