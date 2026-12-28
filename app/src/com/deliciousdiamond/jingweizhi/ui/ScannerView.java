package com.deliciousdiamond.jingweizhi.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** The loading-screen scanner: a rotating globe, radar sweep, pulses and orbiting satellites. */
public final class ScannerView extends View {
    private Palette palette = Palette.DEFAULT;
    private ValueAnimator animator;
    private float phase = 0f;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sweep = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint orbit = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private final Path clip = new Path();

    public ScannerView(Context c) {
        super(c);
        setWillNotDraw(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        orbit.setStyle(Paint.Style.STROKE);
        dot.setStyle(Paint.Style.FILL);
        fill.setStyle(Paint.Style.FILL);
        setContentDescription("正在扫描网络位置");
    }

    public void setPalette(Palette p) {
        if (p != null) palette = p;
        invalidate();
    }

    private void start() {
        if (animator == null) {
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(7200L);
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
        float cx = w * 0.5f, cy = h * 0.5f;
        float size = Math.min(w, h);
        float t = phase;
        float outerR = size * 0.43f;
        float globeR = size * 0.27f;
        double tt = t * Math.PI * 2.0;

        // Aura.
        float ar = size * 0.66f;
        fill.setShader(new RadialGradient(cx, cy, ar,
                new int[]{Ui.withAlpha(palette.glow1, 110), Ui.withAlpha(palette.glow2, 44), Ui.withAlpha(palette.glow1, 0)},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, ar, fill);

        // Outer instrument ring with ticks.
        stroke.setStrokeWidth(Math.max(1f, Ui.dp(c, 1f)));
        stroke.setColor(Ui.withAlpha(palette.primary, 56));
        canvas.drawCircle(cx, cy, outerR, stroke);
        float rotTick = t * 42f;
        for (int i = 0; i < 72; i++) {
            double a = Math.toRadians(i * 5f + rotTick);
            boolean major = i % 6 == 0;
            float r1 = outerR * 1.045f;
            float r2 = outerR * (major ? 1.13f : 1.085f);
            stroke.setColor(Ui.withAlpha(major ? palette.primary : palette.secondary, major ? 135 : 60));
            stroke.setStrokeWidth(Math.max(1f, Ui.dp(c, major ? 1.2f : 0.9f)));
            canvas.drawLine(cx + (float) Math.cos(a) * r1, cy + (float) Math.sin(a) * r1,
                    cx + (float) Math.cos(a) * r2, cy + (float) Math.sin(a) * r2, stroke);
        }

        // Expanding pulse rings.
        for (int k = 0; k < 3; k++) {
            float p = (t * 2.4f + k / 3f) % 1f;
            float r = globeR * 1.06f + (outerR * 1.05f - globeR * 1.06f) * p;
            stroke.setColor(Ui.withAlpha(palette.primary, (int) (125 * (1f - p))));
            stroke.setStrokeWidth(Math.max(1f, Ui.dp(c, 1.25f)));
            canvas.drawCircle(cx, cy, r, stroke);
        }

        // Orbit ellipse with two travelling satellites.
        float orx = size * 0.475f, ory = size * 0.155f;
        RectF or = new RectF(cx - orx, cy - ory, cx + orx, cy + ory);
        canvas.save();
        canvas.rotate(-24f, cx, cy);
        orbit.setStrokeWidth(Math.max(1f, Ui.dp(c, 1f)));
        orbit.setColor(Ui.withAlpha(palette.tertiary, 74));
        canvas.drawOval(or, orbit);
        orbit.setColor(Ui.withAlpha(palette.tertiary, 36));
        canvas.drawArc(or, 0, 180, false, orbit);
        canvas.restore();
        for (int s = 0; s < 2; s++) {
            double sa = tt * (s == 0 ? 1 : -1) + (s == 0 ? 0.6 : 3.4);
            float px = (float) (Math.cos(sa) * orx);
            float py = (float) (Math.sin(sa) * ory);
            float rad = (float) Math.toRadians(-24);
            float sx = cx + px * (float) Math.cos(rad) - py * (float) Math.sin(rad);
            float sy = cy + px * (float) Math.sin(rad) + py * (float) Math.cos(rad);
            float sr = size * (s == 0 ? 0.021f : 0.014f);
            fill.setShader(new RadialGradient(sx, sy, sr * 3f,
                    new int[]{Ui.withAlpha(palette.tertiary, 130), Ui.withAlpha(palette.tertiary, 0)},
                    null, Shader.TileMode.CLAMP));
            canvas.drawCircle(sx, sy, sr * 3f, fill);
            fill.setShader(null);
            fill.setColor(s == 0 ? palette.tertiary : palette.primary);
            canvas.drawCircle(sx, sy, sr, fill);
        }

        // Globe body.
        fill.setShader(new RadialGradient(cx - globeR * 0.35f, cy - globeR * 0.4f, globeR * 1.9f,
                new int[]{Ui.mix(palette.primaryContainer, Ui.SURFACE_HIGH, 0.38f), 0xFF102434, 0xFF070C13},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, globeR, fill);

        // Spinning graticule + radar sweep, clipped to the globe.
        canvas.save();
        clip.reset();
        clip.addCircle(cx, cy, globeR, Path.Direction.CW);
        canvas.clipPath(clip);
        line.setStrokeWidth(Math.max(1f, Ui.dp(c, 0.85f)));
        line.setColor(Ui.withAlpha(palette.primary, 52));
        dot.setColor(Ui.withAlpha(palette.primary, 170));
        GlobeRenderer.drawGraticule(canvas, cx, cy, globeR, 16.0 + 5.0 * Math.sin(tt), t * 360.0, line, dot);

        float sweepAngle = (t * 360f) - 90f;
        SweepGradient sg = new SweepGradient(cx, cy,
                new int[]{Ui.withAlpha(palette.primary, 0), Ui.withAlpha(palette.primary, 76),
                        Ui.withAlpha(palette.primary, 0)},
                new float[]{0f, 0.11f, 0.2f});
        matrix.reset();
        matrix.setRotate(sweepAngle, cx, cy);
        sg.setLocalMatrix(matrix);
        sweep.setShader(sg);
        sweep.setStyle(Paint.Style.FILL);
        canvas.drawCircle(cx, cy, globeR, sweep);
        // Leading beam edge.
        double la = Math.toRadians(sweepAngle + 0.11f * 360f);
        stroke.setStrokeWidth(Math.max(1f, Ui.dp(c, 1.25f)));
        stroke.setColor(Ui.withAlpha(palette.primary, 120));
        canvas.drawLine(cx, cy, cx + (float) Math.cos(la) * globeR, cy + (float) Math.sin(la) * globeR, stroke);
        sweep.setShader(null);
        canvas.restore();

        // Globe rim.
        stroke.setStrokeWidth(Math.max(1.2f, Ui.dp(c, 1.45f)));
        stroke.setShader(new LinearGradient(cx - globeR, cy - globeR, cx + globeR, cy + globeR,
                new int[]{Ui.withAlpha(palette.primary, 245), Ui.withAlpha(palette.secondary, 200),
                        Ui.withAlpha(palette.tertiary, 220)},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, globeR, stroke);
        stroke.setShader(null);

        // A small central scan point.
        float ping = (float) ((t * 5.0) % 1.0);
        stroke.setColor(Ui.withAlpha(palette.primary, (int) (140 * (1f - ping))));
        stroke.setStrokeWidth(Math.max(1f, Ui.dp(c, 1.1f)));
        canvas.drawCircle(cx, cy, globeR * (0.10f + 0.28f * ping), stroke);
        fill.setColor(Ui.withAlpha(Ui.ON_SURFACE, 220));
        canvas.drawCircle(cx, cy, size * 0.012f, fill);
    }
}
