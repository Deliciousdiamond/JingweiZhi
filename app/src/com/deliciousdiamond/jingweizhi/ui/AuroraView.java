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

/** Slowly drifting aurora blobs, a faint dot grid and orbital arcs. */
public final class AuroraView extends View {
    private Palette palette = Palette.DEFAULT;
    private ValueAnimator animator;
    private float phase = 0f;
    private boolean animating = false;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float bottomFadeStart = 0.48f;
    private boolean topScrim = true;
    private boolean decorative = true;

    public AuroraView(Context c) {
        super(c);
        setWillNotDraw(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setBackgroundColor(Ui.BG);
    }

    public void setPalette(Palette p) {
        if (p == null) return;
        palette = p;
        invalidate();
    }

    public void setBottomFadeStart(float fraction) {
        bottomFadeStart = fraction;
        invalidate();
    }

    public void setTopScrim(boolean enabled) {
        topScrim = enabled;
        invalidate();
    }

    public void setDecorative(boolean enabled) {
        decorative = enabled;
        invalidate();
    }

    private void start() {
        if (animator == null) {
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(18000L);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(a -> {
                phase = (float) a.getAnimatedValue();
                invalidate();
            });
        }
        if (!animator.isStarted()) animator.start();
        animating = true;
    }

    private void stop() {
        if (animator != null) animator.cancel();
        animating = false;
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
        canvas.drawColor(Ui.BG);
        float t = phase * (float) Math.PI * 2f;

        // Blob 1 — bright primary glow, upper right where the globe lives.
        float x1 = w * (0.82f + 0.045f * (float) Math.sin(t));
        float y1 = h * (0.15f + 0.035f * (float) Math.cos(t * 0.8f));
        float r1 = Math.max(w, h) * 0.62f;
        drawBlob(canvas, paint, x1, y1, r1, palette.glow1, 118, 74);

        // Blob 2 — warm tertiary glow, left side.
        float x2 = w * (0.08f + 0.06f * (float) Math.cos(t * 0.9f + 0.6f));
        float y2 = h * (0.36f + 0.05f * (float) Math.sin(t * 0.7f));
        float r2 = Math.max(w, h) * 0.52f;
        drawBlob(canvas, paint, x2, y2, r2, palette.glow2, 58, 38);

        // Blob 3 — cool secondary glow, lower right.
        float x3 = w * (0.72f + 0.05f * (float) Math.sin(t * 0.7f + 2f));
        float y3 = h * (0.66f + 0.04f * (float) Math.cos(t));
        float r3 = Math.max(w, h) * 0.55f;
        drawBlob(canvas, paint, x3, y3, r3, palette.glow3, 54, 28);

        if (decorative) {
            // Fine dot grid with a slow parallax drift.
            float step = Ui.dp(getContext(), 27);
            dotPaint.setColor(0x13FFFFFF);
            float offX = (phase * step) % step;
            for (float y = step * 0.5f; y < h * 0.86f; y += step) {
                for (float x = step * 0.5f - offX; x < w + step; x += step) {
                    canvas.drawCircle(x, y, Math.max(0.8f, Ui.dp(getContext(), 0.85f)), dotPaint);
                }
            }
            // Orbital arcs anchored near the top-right orb.
            float ox = w * 0.86f, oy = h * 0.09f + Ui.dp(getContext(), 74);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, Ui.dp(getContext(), 0.9f)));
            paint.setShader(null);
            paint.setColor(Ui.withAlpha(palette.primary, 34));
            float rot = phase * 360f;
            RectF r = new RectF(ox - w * 0.62f, oy - w * 0.62f, ox + w * 0.62f, oy + w * 0.62f);
            canvas.drawArc(r, 128 + rot * 0.05f, 168, false, paint);
            paint.setColor(Ui.withAlpha(palette.tertiary, 22));
            r.set(ox - w * 0.82f, oy - w * 0.82f, ox + w * 0.82f, oy + w * 0.82f);
            canvas.drawArc(r, 198 - rot * 0.04f, 150, false, paint);
        }

        // Fade into the page background below the hero.
        float startY = h * bottomFadeStart;
        if (startY < h) {
            paint.setShader(new LinearGradient(0, startY, 0, h,
                    new int[]{Ui.withAlpha(Ui.BG, 0), Ui.withAlpha(Ui.BG, 0xC8), Ui.BG},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            paint.setColor(Ui.BG);
            canvas.drawRect(0, startY, w, h, paint);
        }
        if (topScrim) {
            float end = Math.min(h * 0.22f, Ui.dp(getContext(), 150));
            paint.setShader(new LinearGradient(0, 0, 0, end,
                    new int[]{Ui.withAlpha(Ui.BG, 0xC8), Ui.withAlpha(Ui.BG, 0)}, null, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, end, paint);
        }
        paint.setShader(null);
    }

    private void drawBlob(Canvas canvas, Paint paint, float cx, float cy, float radius, int color,
                          int alphaCore, int alphaMid) {
        int c0 = Ui.withAlpha(color, alphaCore);
        int c1 = Ui.withAlpha(color, alphaMid);
        int c2 = Ui.withAlpha(color, 0);
        paint.setShader(new RadialGradient(cx, cy, radius, new int[]{c0, c1, c2},
                new float[]{0f, 0.46f, 1f}, Shader.TileMode.CLAMP));
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(cx, cy, radius, paint);
    }
}
