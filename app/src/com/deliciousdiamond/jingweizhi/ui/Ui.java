package com.deliciousdiamond.jingweizhi.ui;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared Material 3-style colour roles, typography and shape helpers. */
public final class Ui {
    private Ui() {}

    // Neutral dark surface roles (shared by every continent palette).
    public static final int BG = 0xFF0B0F17;
    public static final int SURFACE_LOWEST = 0xFF070B12;
    public static final int SURFACE_LOW = 0xFF101621;
    public static final int SURFACE_CONTAINER = 0xFF141B27;
    public static final int SURFACE_HIGH = 0xFF1A2332;
    public static final int SURFACE_HIGHEST = 0xFF222D40;
    public static final int ON_SURFACE = 0xFFE9EDF5;
    public static final int ON_SURFACE_2 = 0xFFB9C2D2;
    public static final int ON_SURFACE_3 = 0xFF8A96A9;
    public static final int ON_SURFACE_VARIANT = 0xFFACB8CA;
    public static final int OUTLINE = 0xFF8793A6;
    public static final int OUTLINE_VARIANT = 0xFF2D384A;
    public static final int ERROR = 0xFFFFB4AB;
    public static final int SUCCESS = 0xFF7EE2A8;
    public static final int SCRIM = 0x99000000;

    public static final int TF_REGULAR = 0;
    public static final int TF_MEDIUM = 1;
    public static final int TF_LIGHT = 2;
    public static final int TF_BOLD = 3;
    public static final int TF_SERIF = 4;
    public static final int TF_SERIF_BOLD = 5;
    public static final int TF_MONO = 6;

    public static Typeface typeface(int style) {
        switch (style) {
            case TF_MEDIUM: return Typeface.create("sans-serif-medium", Typeface.NORMAL);
            case TF_LIGHT: return Typeface.create("sans-serif-light", Typeface.NORMAL);
            case TF_BOLD: return Typeface.create("sans-serif", Typeface.BOLD);
            case TF_SERIF: return Typeface.create("serif", Typeface.NORMAL);
            case TF_SERIF_BOLD: return Typeface.create("serif", Typeface.BOLD);
            case TF_MONO: return Typeface.create("monospace", Typeface.NORMAL);
            default: return Typeface.create("sans-serif", Typeface.NORMAL);
        }
    }

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    public static int sp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, c.getResources().getDisplayMetrics()));
    }

    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    public static int mix(int a, int b, float t) {
        float f = Math.max(0f, Math.min(1f, t));
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF, aa = (a >>> 24);
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF, ba = (b >>> 24);
        int r = Math.round(ar + (br - ar) * f);
        int g = Math.round(ag + (bg - ag) * f);
        int bl = Math.round(ab + (bb - ab) * f);
        int al = Math.round(aa + (ba - aa) * f);
        return (al << 24) | (r << 16) | (g << 8) | bl;
    }

    public static TextView text(Context c, CharSequence s, float sizeSp, int color, int typeface) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        t.setTextColor(color);
        t.setTypeface(typeface(typeface));
        t.setIncludeFontPadding(false);
        t.setLineSpacing(sp(c, 3f), 1.0f);
        return t;
    }

    public static TextView number(Context c, CharSequence s, float sizeSp, int color, int typeface) {
        TextView t = text(c, s, sizeSp, color, typeface);
        t.setFontFeatureSettings("tnum");
        return t;
    }

    public static TextView bodyText(Context c, CharSequence s, float sizeSp, int color, boolean serif) {
        TextView t = text(c, s, sizeSp, color, serif ? TF_SERIF : TF_REGULAR);
        t.setLineSpacing(sp(c, 7.5f), 1.0f);
        t.setLetterSpacing(0.005f);
        return t;
    }

    public static GradientDrawable round(Context c, int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    public static GradientDrawable roundStroke(Context c, int fill, int stroke, float radiusDp, float strokeDp) {
        GradientDrawable g = round(c, fill, radiusDp);
        g.setStroke(Math.max(1, dp(c, strokeDp)), stroke);
        return g;
    }

    public static GradientDrawable gradientRound(Context c, int[] colors, GradientDrawable.Orientation o,
                                                 float radiusDp) {
        GradientDrawable g = new GradientDrawable(o, colors);
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    public static GradientDrawable gradientRoundStroke(Context c, int[] colors, GradientDrawable.Orientation o,
                                                       float radiusDp, int stroke, float strokeDp) {
        GradientDrawable g = gradientRound(c, colors, o, radiusDp);
        g.setStroke(Math.max(1, dp(c, strokeDp)), stroke);
        return g;
    }

    public static GradientDrawable pill(Context c, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(color);
        g.setCornerRadius(dp(c, 999));
        return g;
    }

    public static GradientDrawable pillStroke(Context c, int fill, int stroke) {
        GradientDrawable g = pill(c, fill);
        g.setStroke(Math.max(1, dp(c, 1)), stroke);
        return g;
    }

    public static GradientDrawable circle(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    public static GradientDrawable circleStroke(int fill, int stroke, float strokeDp, Context c) {
        GradientDrawable g = circle(fill);
        g.setStroke(Math.max(1, dp(c, strokeDp)), stroke);
        return g;
    }

    public static RippleDrawable ripple(Drawable content, int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, null);
    }

    public static RippleDrawable rippleRound(Drawable content, int rippleColor, Context c, float radiusDp) {
        ColorStateList csl = ColorStateList.valueOf(rippleColor);
        GradientDrawable mask = round(c, Color.WHITE, radiusDp);
        return new RippleDrawable(csl, content, mask);
    }

    public static RippleDrawable ripplePill(Drawable content, int rippleColor) {
        return ripple(content, rippleColor);
    }

    public static RippleDrawable rippleCircle(Drawable content, int rippleColor) {
        ColorStateList csl = ColorStateList.valueOf(rippleColor);
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(Color.WHITE);
        return new RippleDrawable(csl, content, mask);
    }

    /** Surface container "card" fill with a hairline outline, used for large sections. */
    public static GradientDrawable cardBg(Context c, Palette p) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF182131, 0xFF121925});
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(c, 28));
        g.setStroke(Math.max(1, dp(c, 1)), 0x22FFFFFF);
        return g;
    }

    public static GradientDrawable tileBg(Context c, int fill, int stroke, float radiusDp) {
        return roundStroke(c, fill, stroke, radiusDp, 1);
    }

    public static ImageButton iconButton(Context c, int resId, String description, int tint) {
        ImageButton b = new ImageButton(c);
        b.setImageResource(resId);
        b.setContentDescription(description);
        b.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        b.setPadding(dp(c, 11), dp(c, 11), dp(c, 11), dp(c, 11));
        b.setColorFilter(tint);
        b.setBackground(rippleCircle(circle(0x14FFFFFF), 0x40FFFFFF));
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 44), dp(c, 44)));
        return b;
    }

    public static ImageButton glassIconButton(Context c, int resId, String description, int tint) {
        ImageButton b = new ImageButton(c);
        b.setImageResource(resId);
        b.setContentDescription(description);
        b.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        b.setPadding(dp(c, 12), dp(c, 12), dp(c, 12), dp(c, 12));
        b.setColorFilter(tint);
        b.setBackground(rippleCircle(circleStroke(0x1AFFFFFF, 0x2BFFFFFF, 1, c), 0x40FFFFFF));
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 44), dp(c, 44)));
        return b;
    }

    public static void setIcon(TextView tv, int iconRes, int tint, int sizeDp) {
        Drawable d = tv.getContext().getResources().getDrawable(iconRes, tv.getContext().getTheme()).mutate();
        d.setTint(tint);
        int s = dp(tv.getContext(), sizeDp);
        d.setBounds(0, 0, s, s);
        tv.setCompoundDrawablesRelative(d, null, null, null);
        tv.setCompoundDrawablePadding(dp(tv.getContext(), 8));
    }

    public static TextView button(Context c, String label, int iconRes, boolean filled, Palette p,
                                  View.OnClickListener click) {
        return button(c, label, iconRes, filled, p, click, true);
    }

    public static TextView button(Context c, String label, int iconRes, boolean filled, Palette p,
                                  View.OnClickListener click, boolean pressScale) {
        TextView b = text(c, label, 15f, filled ? p.onPrimary : p.primary, TF_MEDIUM);
        b.setGravity(Gravity.CENTER);
        b.setMaxLines(2);
        b.setLineSpacing(dp(c, 2), 1f);
        b.setPadding(dp(c, 22), dp(c, 14), dp(c, 22), dp(c, 14));
        b.setMinHeight(dp(c, 52));
        b.setBackground(filled
                ? rippleRound(round(c, p.primary, 999), withAlpha(p.onPrimary, 0x44), c, 999)
                : rippleRound(pillStroke(c, withAlpha(p.primaryContainer, 0x99), withAlpha(p.primary, 0x66)), withAlpha(p.primary, 0x33), c, 999));
        if (iconRes != 0) setIcon(b, iconRes, filled ? p.onPrimary : p.primary, 19);
        b.setClickable(true);
        b.setFocusable(true);
        if (click != null) b.setOnClickListener(click);
        if (pressScale) addPressScale(b, 0.97f);
        return b;
    }

    public static TextView textButton(Context c, String label, int color, View.OnClickListener click) {
        TextView b = text(c, label, 14f, color, TF_MEDIUM);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setPadding(dp(c, 10), dp(c, 10), dp(c, 10), dp(c, 10));
        b.setBackground(rippleRound(round(c, Color.TRANSPARENT, 999), withAlpha(color, 0x22), c, 999));
        b.setClickable(true);
        b.setFocusable(true);
        if (click != null) b.setOnClickListener(click);
        return b;
    }

    public static void addPressScale(View v, float scale) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View view, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        view.animate().scaleX(scale).scaleY(scale).setDuration(110).start();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        view.animate().scaleX(1f).scaleY(1f).setDuration(190).start();
                        break;
                }
                return false;
            }
        });
    }

    public static LinearLayout linear(Context c, int orientation) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(orientation);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = linear(c, LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout column(Context c) {
        return linear(c, LinearLayout.VERTICAL);
    }

    public static LinearLayout.LayoutParams lp(Context c, int w, int h, int ldp, int tdp, int rdp, int bdp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(dp(c, ldp), dp(c, tdp), dp(c, rdp), dp(c, bdp));
        return p;
    }

    public static LinearLayout.LayoutParams match(Context c, int ldp, int tdp, int rdp, int bdp) {
        return lp(c, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, ldp, tdp, rdp, bdp);
    }

    public static LinearLayout.LayoutParams wrap(Context c, int ldp, int tdp, int rdp, int bdp) {
        return lp(c, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, ldp, tdp, rdp, bdp);
    }

    public static LinearLayout.LayoutParams weight(Context c, float weight, int h, int ldp, int tdp, int rdp, int bdp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, h, weight);
        p.setMargins(dp(c, ldp), dp(c, tdp), dp(c, rdp), dp(c, bdp));
        return p;
    }

    public static LinearLayout.LayoutParams weightWrap(Context c, float weight, int ldp, int tdp, int rdp, int bdp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
        p.setMargins(dp(c, ldp), dp(c, tdp), dp(c, rdp), dp(c, bdp));
        return p;
    }

    public static View spacer(Context c, float heightDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, heightDp)));
        return v;
    }

    public static View hspacer(Context c, float widthDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, widthDp), 1));
        return v;
    }

    /** Edge-to-edge with a transparent status bar and a solid navigation bar matching the page. */
    public static void edgeToEdge(Activity a, int background) {
        Window w = a.getWindow();
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(background);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            w.setAttributes(lp);
            w.setNavigationBarDividerColor(Color.TRANSPARENT);
        }
        View decor = w.getDecorView();
        int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN;
        decor.setSystemUiVisibility(flags);
    }

    public static GradientDrawable topFade(int color) {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlpha(color, 0xF2), withAlpha(color, 0xD9), withAlpha(color, 0)});
    }

    public static int[] screenSize(Context c) {
        android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        return new int[]{dm.widthPixels, dm.heightPixels};
    }
}
