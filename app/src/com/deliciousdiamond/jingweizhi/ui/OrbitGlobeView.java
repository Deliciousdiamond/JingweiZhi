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

/** An animated wireframe globe with a pulsing beacon at the detected coordinates. */
public final class OrbitGlobeView extends View {
    private Palette palette = Palette.ASIA;
    private ValueAnimator animator;
    private float phase = 0f;
    private double markerLat = 22.54;
    private double markerLon = 114.06;
    private boolean hasMarker = true;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint orbit = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();

    public OrbitGlobeView(Context c) {
        super(c);
        setWillNotDraw(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        orbit.setStyle(Paint.Style.STROKE);
        orbit.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        dot.setStyle(Paint.Style.FILL);
        fill.setStyle(Paint.Style.FILL);
        setContentDescription("当前位置的地球示意图");
    }

    public void setPalette(Palette p) {
        if (p != null) palette = p;
        invalidate();
    }

    public void setLocation(double lat, double lon, boolean has) {
        this.markerLat = lat;
        this.markerLon = lon;
        this.hasMarker = has;
        invalidate();
    }

    private void start() {
        if (animator == null) {
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(15000L);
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
        float size = Math.min(w, h);
        float R = size * 0.335f;
        Context c = getContext();
        float t = phase;
        double tt = t * Math.PI * 2.0;
        float pulse = (float) ((t * 7.5) % 1.0);

        double lat0 = hasMarker ? markerLat * 0.30 + 5.0 : 18.0;
        double lon0 = hasMarker ? markerLon - 28.0 - 25.0 * Math.sin(tt) : tt * 57.2958;

        // Soft halo behind the globe.
        float hr = R * (1.75f + 0.08f * (float) Math.sin(tt));
        fill.setShader(new RadialGradient(cx, cy, hr,
                new int[]{Ui.withAlpha(palette.glow1, 92), Ui.withAlpha(palette.glow1, 34), Ui.withAlpha(palette.glow1, 0)},
                new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, hr, fill);

        // Orbit ring: back half first, front half over the globe.
        float orx = size * 0.485f, ory = size * 0.165f;
        RectF orbitRect = new RectF(cx - orx, cy - ory, cx + orx, cy + ory);
        orbit.setStrokeWidth(Math.max(1f, Ui.dp(c, 1.05f)));
        canvas.save();
        canvas.rotate(-23f, cx, cy);
        orbit.setColor(Ui.withAlpha(palette.tertiary, 82));
        canvas.drawOval(orbitRect, orbit);
        canvas.restore();

        // Instrument ticks around the globe.
        stroke.setStrokeWidth(Math.max(1f, Ui.dp(c, 0.9f)));
        stroke.setColor(Ui.withAlpha(palette.primary, 50));
        for (int i = 0; i < 48; i++) {
            double a = Math.toRadians(i * 7.5 + t * 12.0);
            boolean major = i % 4 == 0;
            float r1 = R * 1.115f;
            float r2 = R * (major ? 1.185f : 1.15f);
            canvas.drawLine(cx + (float) Math.cos(a) * r1, cy + (float) Math.sin(a) * r1,
                    cx + (float) Math.cos(a) * r2, cy + (float) Math.sin(a) * r2, stroke);
        }

        // Globe body.
        fill.setShader(new RadialGradient(cx - R * 0.32f, cy - R * 0.38f, R * 1.9f,
                new int[]{Ui.mix(palette.primaryContainer, Ui.SURFACE_HIGH, 0.35f), 0xFF102331, 0xFF080D14},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, R, fill);

        // Graticule clipped to the disc.
        canvas.save();
        clip.reset();
        clip.addCircle(cx, cy, R, Path.Direction.CW);
        canvas.clipPath(clip);
        line.setStrokeWidth(Math.max(1f, Ui.dp(c, 0.8f)));
        line.setColor(Ui.withAlpha(palette.primary, 46));
        dot.setColor(Ui.withAlpha(palette.primary, 150));
        GlobeRenderer.drawGraticule(canvas, cx, cy, R, lat0, lon0, line, dot);
        canvas.restore();

        // Orbit front half.
        canvas.save();
        canvas.rotate(-23f, cx, cy);
        orbit.setColor(Ui.withAlpha(palette.tertiary, 155));
        canvas.drawArc(orbitRect, 0f, 180f, false, orbit);
        canvas.restore();

        // Satellite on the orbit.
        double satAngle = tt + 4.1;
        float sx = (float) (Math.cos(satAngle) * orx);
        float sy = (float) (Math.sin(satAngle) * ory);
        float rx = (float) (sx * Math.cos(Math.toRadians(-23)) - sy * Math.sin(Math.toRadians(-23)));
        float ry = (float) (sx * Math.sin(Math.toRadians(-23)) + sy * Math.cos(Math.toRadians(-23)));
        float satX = cx + rx, satY = cy + ry;
        float satR = size * 0.021f;
        fill.setShader(new RadialGradient(satX, satY, satR * 3.2f,
                new int[]{Ui.withAlpha(palette.tertiary, 140), Ui.withAlpha(palette.tertiary, 0)},
                null, Shader.TileMode.CLAMP));
        canvas.drawCircle(satX, satY, satR * 3.2f, fill);
        fill.setShader(null);
        fill.setColor(palette.tertiary);
        canvas.drawCircle(satX, satY, satR, fill);
        fill.setColor(Ui.withAlpha(Ui.ON_SURFACE, 205));
        canvas.drawCircle(satX - satR * 0.22f, satY - satR * 0.22f, satR * 0.32f, fill);

        // Bright rim.
        stroke.setStrokeWidth(Math.max(1.2f, Ui.dp(c, 1.35f)));
        stroke.setShader(new LinearGradient(cx - R, cy - R, cx + R, cy + R,
                new int[]{Ui.withAlpha(palette.primary, 235), Ui.withAlpha(palette.secondary, 190),
                        Ui.withAlpha(palette.tertiary, 210)},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, R, stroke);
        stroke.setShader(null);

        if (hasMarker) {
            double[] p = GlobeRenderer.project(markerLat, markerLon, lat0, lon0);
            if (p[2] > 0) {
                float mx = cx + (float) (p[0] * R);
                float my = cy + (float) (p[1] * R);
                // Two expanding pulse rings.
                for (int k = 0; k < 2; k++) {
                    float pp = (pulse + k * 0.5f) % 1f;
                    float pr = R * (0.075f + 0.26f * pp);
                    stroke.setStrokeWidth(Math.max(1f, Ui.dp(c, 1.2f)));
                    stroke.setColor(Ui.withAlpha(palette.tertiary, (int) (165 * (1f - pp))));
                    canvas.drawCircle(mx, my, pr, stroke);
                }
                // Core glow + beacon.
                float gr = R * 0.22f;
                fill.setShader(new RadialGradient(mx, my, gr,
                        new int[]{Ui.withAlpha(palette.tertiary, 150), Ui.withAlpha(palette.tertiary, 0)},
                        null, Shader.TileMode.CLAMP));
                canvas.drawCircle(mx, my, gr, fill);
                fill.setShader(null);
                fill.setColor(palette.tertiary);
                canvas.drawCircle(mx, my, R * 0.058f, fill);
                fill.setColor(0xFFFFF7E8);
                canvas.drawCircle(mx, my, R * 0.025f, fill);
            }
        }
    }
}
