package com.deliciousdiamond.jingweizhi.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** A 24-hour arch that shows local daytime, elapsed hours and a sun/moon marker. */
public final class DayArcView extends View {
    private Palette palette = Palette.ASIA;
    private float hour = 12f;
    private ValueAnimator animator;
    private float pulse = 0f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path base = new Path();
    private final Path dayPath = new Path();
    private final Path progressPath = new Path();
    private final PathMeasure measure = new PathMeasure();

    public DayArcView(Context c) {
        super(c);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        textPaint.setTypeface(Ui.typeface(Ui.TF_MEDIUM));
        textPaint.setTextSize(Ui.sp(c, 10.5f));
        textPaint.setLetterSpacing(0.02f);
        setContentDescription("一天 24 小时进度");
    }

    public void setPalette(Palette p) {
        if (p != null) palette = p;
        invalidate();
    }

    public void setHour(float hourOfDay) {
        this.hour = Math.max(0f, Math.min(24f, hourOfDay));
        invalidate();
    }

    private void start() {
        if (animator == null) {
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(4200L);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(a -> {
                pulse = (float) a.getAnimatedValue();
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

    private float px0, py0, cx, cy, px1, py1;

    private float pointX(float t) {
        float u = 1f - t;
        return u * u * px0 + 2f * u * t * cx + t * t * px1;
    }

    private float pointY(float t) {
        float u = 1f - t;
        return u * u * py0 + 2f * u * t * cy + t * t * py1;
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        Context c = getContext();
        float pad = Ui.dp(c, 16);
        px0 = pad;
        px1 = w - pad;
        py0 = py1 = h * 0.56f;
        cx = w * 0.5f;
        cy = -h * 0.28f;

        base.reset();
        base.moveTo(px0, py0);
        base.quadTo(cx, cy, px1, py1);

        // Base track.
        paint.setStyle(Paint.Style.STROKE);
        paint.setShader(null);
        paint.setStrokeWidth(Ui.dp(c, 2f));
        paint.setColor(Ui.withAlpha(Ui.ON_SURFACE, 34));
        canvas.drawPath(base, paint);

        // Daytime section 06:00–18:00.
        measure.setPath(base, false);
        float len = measure.getLength();
        dayPath.reset();
        measure.getSegment(len * (6f / 24f), len * (18f / 24f), dayPath, true);
        paint.setStrokeWidth(Ui.dp(c, 2.4f));
        paint.setColor(Ui.withAlpha(palette.tertiary, 105));
        canvas.drawPath(dayPath, paint);

        // Elapsed part of the day.
        float t = Math.max(0f, Math.min(1f, hour / 24f));
        progressPath.reset();
        measure.getSegment(0f, len * t, progressPath, true);
        paint.setStrokeWidth(Ui.dp(c, 3f));
        paint.setColor(Ui.withAlpha(palette.primary, 230));
        canvas.drawPath(progressPath, paint);

        // Hour ticks and labels.
        boolean day = hour >= 6f && hour < 18f;
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(Ui.withAlpha(Ui.ON_SURFACE, 125));
        float labelY = h - Ui.dp(c, 6);
        for (int k = 0; k <= 4; k++) {
            float f = k / 4f;
            float x = pointX(f), y = pointY(f);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Ui.withAlpha(Ui.ON_SURFACE, k == 2 ? 190 : 105));
            canvas.drawCircle(x, y, Ui.dp(c, k == 2 ? 2.2f : 1.6f), paint);
            String label = (k * 6) + "时";
            if (k == 0) textPaint.setTextAlign(Paint.Align.LEFT);
            else if (k == 4) textPaint.setTextAlign(Paint.Align.RIGHT);
            else textPaint.setTextAlign(Paint.Align.CENTER);
            float tx = k == 0 ? pad : (k == 4 ? w - pad : x);
            canvas.drawText(label, tx, labelY, textPaint);
        }

        // Current-time marker.
        float mx = pointX(t), my = pointY(t);
        float breathe = 1f + 0.12f * (float) Math.sin(pulse * Math.PI * 2.0);
        int glowColor = day ? palette.tertiary : palette.secondary;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(mx, my, Ui.dp(c, 22) * breathe,
                new int[]{Ui.withAlpha(glowColor, 130), Ui.withAlpha(glowColor, 0)},
                null, Shader.TileMode.CLAMP));
        canvas.drawCircle(mx, my, Ui.dp(c, 22) * breathe, paint);
        paint.setShader(null);
        if (day) {
            paint.setColor(palette.tertiary);
            canvas.drawCircle(mx, my, Ui.dp(c, 6.2f), paint);
            paint.setColor(0xFFFFF3D6);
            canvas.drawCircle(mx - Ui.dp(c, 1.5f), my - Ui.dp(c, 1.6f), Ui.dp(c, 2f), paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.dp(c, 1.4f));
            paint.setColor(Ui.withAlpha(palette.tertiary, 200));
            for (int i = 0; i < 8; i++) {
                double a = Math.toRadians(i * 45 + pulse * 18);
                float r1 = Ui.dp(c, 9.5f), r2 = Ui.dp(c, 12.2f);
                canvas.drawLine(mx + (float) Math.cos(a) * r1, my + (float) Math.sin(a) * r1,
                        mx + (float) Math.cos(a) * r2, my + (float) Math.sin(a) * r2, paint);
            }
        } else {
            // Crescent moon using an even-odd path.
            Path moon = new Path();
            float mr = Ui.dp(c, 7.2f);
            moon.addCircle(mx, my, mr, Path.Direction.CW);
            moon.addCircle(mx + mr * 0.55f, my - mr * 0.22f, mr * 0.86f, Path.Direction.CW);
            moon.setFillType(Path.FillType.EVEN_ODD);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(palette.secondary);
            canvas.drawPath(moon, paint);
            paint.setColor(Ui.withAlpha(palette.tertiary, 210));
            canvas.drawCircle(mx - Ui.dp(c, 10f), my + Ui.dp(c, 7f), Ui.dp(c, 1.1f), paint);
            paint.setColor(Ui.withAlpha(Ui.ON_SURFACE, 150));
            canvas.drawCircle(mx + Ui.dp(c, 8f), my - Ui.dp(c, 8f), Ui.dp(c, 0.9f), paint);
        }
    }
}
