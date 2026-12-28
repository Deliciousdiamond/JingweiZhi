package com.deliciousdiamond.jingweizhi.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** A tiny animated compass used in the coordinates tile. */
public final class CompassView extends View {
    private Palette palette = Palette.ASIA;
    private ValueAnimator animator;
    private float phase = 0f;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path needle = new Path();

    public CompassView(Context c) {
        super(c);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setWillNotDraw(false);
        textPaint.setTypeface(Ui.typeface(Ui.TF_BOLD));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(Ui.sp(c, 8.5f));
    }

    public void setPalette(Palette p) {
        if (p != null) palette = p;
        invalidate();
    }

    private void start() {
        if (animator == null) {
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(12000L);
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
        float cx = w * 0.5f, cy = h * 0.5f;
        float r = Math.min(w, h) * 0.44f;
        float t = phase;
        double a = t * Math.PI * 2.0;

        // Face.
        float auraR = r * 1.45f;
        paint.setShader(new RadialGradient(cx, cy, auraR,
                new int[]{Ui.withAlpha(palette.primary, 60), Ui.withAlpha(palette.primary, 0)},
                null, Shader.TileMode.CLAMP));
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(cx, cy, auraR, paint);
        paint.setShader(null);
        paint.setColor(0xFF0C1420);
        canvas.drawCircle(cx, cy, r, paint);

        // Ring + ticks.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, Ui.dp(getContext(), 1.05f)));
        paint.setColor(Ui.withAlpha(palette.primary, 110));
        canvas.drawCircle(cx, cy, r, paint);
        for (int i = 0; i < 24; i++) {
            double ang = Math.toRadians(i * 15 - 90);
            boolean major = i % 6 == 0;
            float r1 = r * (major ? 0.78f : 0.86f);
            float r2 = r * 0.95f;
            paint.setStrokeWidth(Math.max(1f, Ui.dp(getContext(), major ? 1.1f : 0.8f)));
            paint.setColor(Ui.withAlpha(palette.primary, major ? 150 : 70));
            canvas.drawLine(cx + (float) Math.cos(ang) * r1, cy + (float) Math.sin(ang) * r1,
                    cx + (float) Math.cos(ang) * r2, cy + (float) Math.sin(ang) * r2, paint);
        }

        // Rotating sweep arc.
        RectF arc = new RectF(cx - r * 0.72f, cy - r * 0.72f, cx + r * 0.72f, cy + r * 0.72f);
        paint.setStrokeWidth(Math.max(1.2f, Ui.dp(getContext(), 1.5f)));
        paint.setColor(Ui.withAlpha(palette.tertiary, 170));
        canvas.drawArc(arc, (float) Math.toDegrees(a), 54f, false, paint);

        // N label at the top, kept upright.
        textPaint.setColor(palette.tertiary);
        canvas.drawText("N", cx, cy - r * 0.60f, textPaint);

        // Needle with a gentle wobble.
        float wobble = 5f * (float) Math.sin(a * 2.0);
        canvas.save();
        canvas.rotate(wobble, cx, cy);
        needle.reset();
        float nr = r * 0.62f;
        needle.moveTo(cx, cy - nr);
        needle.lineTo(cx - nr * 0.19f, cy);
        needle.lineTo(cx + nr * 0.19f, cy);
        needle.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(cx, cy - nr, cx, cy,
                new int[]{palette.primary, Ui.mix(palette.primary, palette.tertiary, 0.45f)},
                null, Shader.TileMode.CLAMP));
        canvas.drawPath(needle, paint);
        needle.reset();
        needle.moveTo(cx, cy + nr * 0.90f);
        needle.lineTo(cx - nr * 0.15f, cy);
        needle.lineTo(cx + nr * 0.15f, cy);
        needle.close();
        paint.setShader(null);
        paint.setColor(Ui.withAlpha(palette.secondary, 110));
        canvas.drawPath(needle, paint);
        canvas.restore();

        // Pivot.
        paint.setColor(0xFF0C1420);
        canvas.drawCircle(cx, cy, r * 0.15f, paint);
        paint.setColor(palette.tertiary);
        canvas.drawCircle(cx, cy, r * 0.075f, paint);
        paint.setShader(null);
    }
}
