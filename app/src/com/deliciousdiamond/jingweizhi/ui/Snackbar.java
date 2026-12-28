package com.deliciousdiamond.jingweizhi.ui;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A lightweight Material 3-style snackbar hosted in the activity's root FrameLayout. */
public final class Snackbar {
    private final FrameLayout root;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private View current;
    private int generation = 0;
    private int bottomInsetPx = 0;
    private Palette palette = Palette.ASIA;
    private Runnable pendingDismiss;

    public Snackbar(FrameLayout root) {
        this.root = root;
    }

    public void setBottomInset(int px) {
        bottomInsetPx = Math.max(0, px);
    }

    public void setPalette(Palette p) {
        if (p != null) palette = p;
    }

    public void show(String message, String actionLabel, Runnable action) {
        show(message, actionLabel, action, 3200L);
    }

    public void show(String message, String actionLabel, Runnable action, long durationMs) {
        if (root == null || message == null) return;
        dismissNow();
        final int gen = ++generation;
        final int marginPx = Ui.dp(root.getContext(), 16);
        int bottom = bottomInsetPx + Ui.dp(root.getContext(), 86);

        LinearLayout bar = new LinearLayout(root.getContext());
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(root.getContext(), 16), Ui.dp(root.getContext(), 12),
                Ui.dp(root.getContext(), 10), Ui.dp(root.getContext(), 12));
        GradientDrawable bg = Ui.round(root.getContext(), 0xFFE3E9F2, 18);
        bar.setBackground(Ui.rippleRound(bg, 0x33000000, root.getContext(), 18));
        bar.setElevation(Ui.dp(root.getContext(), 6));
        bar.setClickable(true);

        TextView msg = Ui.text(root.getContext(), message, 14f, 0xFF16202C, Ui.TF_REGULAR);
        msg.setLineSpacing(Ui.dp(root.getContext(), 2.5f), 1f);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        bar.addView(msg, mp);

        if (actionLabel != null && !actionLabel.isEmpty()) {
            TextView btn = Ui.text(root.getContext(), actionLabel, 14f, palette.primaryContainer, Ui.TF_BOLD);
            btn.setGravity(Gravity.CENTER);
            btn.setPadding(Ui.dp(root.getContext(), 14), Ui.dp(root.getContext(), 8),
                    Ui.dp(root.getContext(), 12), Ui.dp(root.getContext(), 8));
            btn.setBackground(Ui.rippleRound(Ui.round(root.getContext(), Color.TRANSPARENT, 999),
                    0x33000000, root.getContext(), 999));
            btn.setClickable(true);
            btn.setOnClickListener(v -> {
                if (action != null) action.run();
                dismiss(gen);
            });
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bp.setMarginStart(Ui.dp(root.getContext(), 6));
            bar.addView(btn, bp);
        }

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        lp.setMargins(marginPx, 0, marginPx, bottom);
        bar.setLayoutParams(lp);
        bar.setAlpha(0f);
        bar.setTranslationY(Ui.dp(root.getContext(), 26));
        root.addView(bar);
        current = bar;
        bar.animate().alpha(1f).translationY(0f).setDuration(260L)
                .setInterpolator(new DecelerateInterpolator()).start();

        pendingDismiss = () -> dismiss(gen);
        handler.postDelayed(pendingDismiss, Math.max(1200L, durationMs));
    }

    private void dismiss(int gen) {
        if (gen != generation) return;
        final View v = current;
        current = null;
        pendingDismiss = null;
        if (v == null) return;
        v.animate().alpha(0f).translationY(Ui.dp(v.getContext(), 18))
                .setDuration(190L).withEndAction(() -> {
                    if (v.getParent() == root) root.removeView(v);
                }).start();
    }

    public void dismissNow() {
        generation++;
        if (pendingDismiss != null) handler.removeCallbacks(pendingDismiss);
        pendingDismiss = null;
        if (current != null) {
            if (current.getParent() == root) root.removeView(current);
            current = null;
        }
    }
}
