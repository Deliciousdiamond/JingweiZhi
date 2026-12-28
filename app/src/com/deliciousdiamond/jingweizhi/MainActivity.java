package com.deliciousdiamond.jingweizhi;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.TypefaceSpan;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowInsets;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.deliciousdiamond.jingweizhi.data.AtlasRepository;
import com.deliciousdiamond.jingweizhi.data.CountryInfo;
import com.deliciousdiamond.jingweizhi.data.Fact;
import com.deliciousdiamond.jingweizhi.data.PlaceData;
import com.deliciousdiamond.jingweizhi.data.WikiPage;
import com.deliciousdiamond.jingweizhi.data.WikiSection;
import com.deliciousdiamond.jingweizhi.ui.AuroraView;
import com.deliciousdiamond.jingweizhi.ui.CappedScrollView;
import com.deliciousdiamond.jingweizhi.ui.CompassView;
import com.deliciousdiamond.jingweizhi.ui.CoverPlaceholderView;
import com.deliciousdiamond.jingweizhi.ui.DayArcView;
import com.deliciousdiamond.jingweizhi.ui.EqualHeightRow;
import com.deliciousdiamond.jingweizhi.ui.LinearProgressView;
import com.deliciousdiamond.jingweizhi.ui.ObservableScrollView;
import com.deliciousdiamond.jingweizhi.ui.OrbitGlobeView;
import com.deliciousdiamond.jingweizhi.ui.Palette;
import com.deliciousdiamond.jingweizhi.ui.RemoteImageLoader;
import com.deliciousdiamond.jingweizhi.ui.ScannerView;
import com.deliciousdiamond.jingweizhi.ui.ShimmerView;
import com.deliciousdiamond.jingweizhi.ui.SignalBarsView;
import com.deliciousdiamond.jingweizhi.ui.Snackbar;
import com.deliciousdiamond.jingweizhi.ui.Ui;
import com.deliciousdiamond.jingweizhi.util.DebugShot;
import com.deliciousdiamond.jingweizhi.util.Diag;
import com.deliciousdiamond.jingweizhi.util.Format;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * 经纬志首页：探测公网 IP → 反查位置 → 汇编城市/省域/国家百科。
 * 整个界面用 Android 框架视图自绘 Material 3 风格组件与动画。
 */
public final class MainActivity extends Activity implements AtlasRepository.Callback {
    private static final String[] STEP_LABELS = {"公网 IP", "地理坐标", "地方百科"};
    private static final String[] WIKI_PRIORITY = {
            "人口数量", "人口", "面积", "国土面积", "气候条件", "气候", "著名景点", "政府驻地",
            "下辖地区", "行政区类别", "官方语言", "语言", "货币", "首都", "别名", "地区生产总值",
            "车牌代码", "机场", "火车站", "地理位置", "所属地区", "建立时间", "城市精神",
    };

    private AtlasRepository repo;
    private Snackbar snackbar;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private int topInset = 0;
    private int navInset = 0;

    // Root overlays.
    private FrameLayout root;
    private FrameLayout revealRoot;
    private FrameLayout loadingView;
    private FrameLayout errorView;

    // Loading screen.
    private LinearLayout loadingContent;
    private AuroraView loadingAurora;
    private ScannerView scanner;
    private TextView loadingTitle;
    private TextView loadingSub;
    private final LoadStep[] loadSteps = new LoadStep[3];
    private Palette loadingPalette = Palette.DEFAULT;
    private int loadingStage = 0;

    // Error screen.
    private LinearLayout errorContent;
    private AuroraView errorAurora;
    private TextView errorDetail;

    // Content.
    private ObservableScrollView scrollView;
    private LinearLayout heroFrame;
    private LinearLayout heroContent;
    private AuroraView heroAurora;
    private OrbitGlobeView heroGlobe;
    private LinearLayout body;
    private LinearLayout topBar;
    private LinearProgressView topProgress;
    private View topDivider;
    private ImageButton refreshBtn;
    private ImageButton shareBtn;
    private ImageButton fab;
    private ObjectAnimator refreshSpin;
    private boolean fabVisible = false;
    private int currentScrollY = 0;

    // Content state.
    private PlaceData data;
    private Palette palette = Palette.DEFAULT;
    private boolean loading = false;        // a network fetch is running for this screen
    private boolean overlayLoading = false; // ... and the full-screen loading layer is showing
    private boolean manualRefresh = false;
    private boolean started = false;
    private int entranceGeneration = 0;
    private boolean entranceRequested = false;
    private boolean entrancePending = false;
    private int sectionIndex = 0;
    private final List<EntranceItem> entranceItems = new ArrayList<>();
    private final List<CounterSpec> counters = new ArrayList<>();
    private String pendingRevealCity = "";
    private String pendingRevealWarning = "";
    private boolean revealPending = false;
    private boolean debugSequenceStarted = false;
    private int debugStep = 0;
    private int[] debugPositions;
    private boolean debugArticleOpened = false;

    // Hero / clock views.
    private TextView statusValue;
    private TextView ipText;
    private TextView timeMain;
    private TextView timeSeconds;
    private TextView timeDate;
    private TextView timeZoneChip;
    private TextView timeZoneId;
    private TextView dayStatusText;
    private TextView timeDiffText;
    private ImageView dayStatusIcon;
    private DayArcView dayArc;
    private int clockHour = -1;

    // Loading branding.
    private ImageView errorIcon;

    private final Runnable tickRunnable = new Runnable() {
        @Override public void run() {
            if (!started) return;
            updateClock();
            long delay = 1000L - (System.currentTimeMillis() % 1000L);
            ui.postDelayed(this, Math.max(80L, delay));
        }
    };

    private final Runnable revealRunnable = new Runnable() {
        @Override public void run() {
            if (!revealPending || isFinishing() || isDestroyed() || data == null) return;
            revealPending = false;
            beginReveal();
        }
    };

    // ---------------------------------------------------------------------------------------------
    // Lifecycle
    // ---------------------------------------------------------------------------------------------

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        repo = AtlasRepository.get(this);
        Ui.edgeToEdge(this, Ui.BG);

        buildRoot();
        snackbar = new Snackbar(root);
        setContentView(root);
        setupInsets();

        PlaceData cached = repo.loadCache();
        if (cached != null) {
            data = cached;
            palette = Palette.forContinent(data.continentCode);
            loading = false;
            overlayLoading = false;
            errorView.setVisibility(View.GONE);
            loadingView.setVisibility(View.GONE);
            revealRoot.setVisibility(View.VISIBLE);
            buildContent(data, true);
            applyInsets(topInset, navInset);
            startEntranceAnimations();
            if (Diag.shotsEnabled()) {
                maybeRunDebugCapture();
            } else {
                // Refresh silently in the background; the cached page is already usable.
                beginNetworkRefresh(false);
            }
        } else {
            startOverlayFetch();
        }
    }

    @Override protected void onStart() {
        super.onStart();
        started = true;
        if (data != null) startTicker();
    }

    @Override protected void onStop() {
        started = false;
        stopTicker();
        super.onStop();
    }

    @Override protected void onDestroy() {
        started = false;
        stopTicker();
        ui.removeCallbacksAndMessages(null);
        if (refreshSpin != null) {
            refreshSpin.cancel();
            refreshSpin = null;
        }
        if (snackbar != null) snackbar.dismissNow();
        super.onDestroy();
    }

    private int dp(float v) {
        return Ui.dp(this, v);
    }

    private TextView tv(CharSequence s, float sizeSp, int color, int face) {
        return Ui.text(this, s, sizeSp, color, face);
    }

    private LinearLayout.LayoutParams mlp(int w, int h, int l, int t, int r, int b) {
        return Ui.lp(this, w, h, l, t, r, b);
    }

    private LinearLayout.LayoutParams match(int l, int t, int r, int b) {
        return Ui.lp(this, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, l, t, r, b);
    }

    private LinearLayout.LayoutParams wrap(int l, int t, int r, int b) {
        return Ui.lp(this, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, l, t, r, b);
    }

    private ImageView iconView(int resId, int tint, int sizeDp) {
        ImageView v = new ImageView(this);
        v.setImageResource(resId);
        if (tint != 0) v.setColorFilter(tint);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return v;
    }

    // ---------------------------------------------------------------------------------------------
    // Root, insets, loading and error layers
    // ---------------------------------------------------------------------------------------------

    private void buildRoot() {
        root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);

        loadingView = new FrameLayout(this);
        loadingView.setBackgroundColor(Ui.BG);
        buildLoadingView();
        root.addView(loadingView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        revealRoot = new FrameLayout(this);
        revealRoot.setBackgroundColor(Ui.BG);
        revealRoot.setVisibility(View.GONE);
        root.addView(revealRoot, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        errorView = new FrameLayout(this);
        errorView.setBackgroundColor(Ui.BG);
        errorView.setVisibility(View.GONE);
        buildErrorView();
        root.addView(errorView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void setupInsets() {
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int top = insets.getSystemWindowInsetTop();
                int bottom = insets.getSystemWindowInsetBottom();
                applyInsets(top, bottom);
                return insets;
            }
        });
        root.requestApplyInsets();
    }

    private void applyInsets(int top, int bottom) {
        topInset = top;
        navInset = bottom;
        if (snackbar != null) snackbar.setBottomInset(bottom);
        if (loadingContent != null) {
            loadingContent.setPadding(dp(24), top + dp(12), dp(24), bottom + dp(16));
        }
        if (errorContent != null) {
            errorContent.setPadding(dp(24), top + dp(20), dp(24), bottom + dp(20));
        }
        if (topBar != null) topBar.setPadding(0, top, 0, 0);
        if (heroContent != null) heroContent.setPadding(dp(20), top + dp(58), dp(20), dp(16));
        if (body != null) body.setPadding(dp(18), 0, dp(18), bottom + dp(112));
        if (fab != null) {
            ViewGroup.LayoutParams lp = fab.getLayoutParams();
            if (lp instanceof FrameLayout.LayoutParams) {
                ((FrameLayout.LayoutParams) lp).bottomMargin = bottom + dp(18);
                fab.setLayoutParams(lp);
            }
        }
    }

    private void buildLoadingView() {
        loadingAurora = new AuroraView(this);
        loadingAurora.setPalette(loadingPalette);
        loadingAurora.setBottomFadeStart(0.62f);
        loadingAurora.setTopScrim(false);
        loadingView.addView(loadingAurora, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        loadingContent = new LinearLayout(this);
        loadingContent.setOrientation(LinearLayout.VERTICAL);
        loadingContent.setGravity(Gravity.CENTER_HORIZONTAL);
        loadingView.addView(loadingContent, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout brand = Ui.row(this);
        brand.setGravity(Gravity.CENTER);
        ImageView logo = iconView(R.drawable.ic_logo_mark, 0, 28);
        brand.addView(logo, new LinearLayout.LayoutParams(dp(28), dp(28)));
        TextView brandText = tv("经纬志  ·  ATLAS OF HERE", 9.5f, Ui.ON_SURFACE_2, Ui.TF_MEDIUM);
        brandText.setLetterSpacing(0.16f);
        brandText.setPadding(dp(9), 0, 0, 0);
        brand.addView(brandText);
        loadingContent.addView(brand, wrap(0, 0, 0, 0));

        DisplayMetrics dm = getResources().getDisplayMetrics();
        int scannerSize = (int) Math.min(dp(260), Math.min(dm.widthPixels * 0.67f, dm.heightPixels * 0.34f));
        scanner = new ScannerView(this);
        scanner.setPalette(loadingPalette);
        FrameLayout scannerBox = new FrameLayout(this);
        scannerBox.addView(scanner, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        loadingContent.addView(scannerBox, new LinearLayout.LayoutParams(scannerSize, scannerSize));
        ((LinearLayout.LayoutParams) scannerBox.getLayoutParams()).topMargin = dp(6);

        loadingTitle = tv("正在读取你的网络坐标", 22f, Ui.ON_SURFACE, Ui.TF_BOLD);
        loadingTitle.setGravity(Gravity.CENTER);
        loadingTitle.setLetterSpacing(-0.01f);
        loadingContent.addView(loadingTitle, wrap(0, 0, 0, 0));

        loadingSub = tv("正在扫描公网出口…", 14f, Ui.ON_SURFACE_VARIANT, Ui.TF_REGULAR);
        loadingSub.setGravity(Gravity.CENTER);
        loadingSub.setMinHeight(dp(22));
        LinearLayout.LayoutParams slp = wrap(0, 11, 0, 0);
        loadingContent.addView(loadingSub, slp);

        LinearLayout steps = Ui.row(this);
        steps.setGravity(Gravity.CENTER);
        for (int i = 0; i < 3; i++) {
            LinearLayout item = Ui.row(this);
            TextView badge = tv(String.valueOf(i + 1), 11.5f, Ui.ON_SURFACE_3, Ui.TF_BOLD);
            badge.setGravity(Gravity.CENTER);
            badge.setIncludeFontPadding(false);
            badge.setLayoutParams(new LinearLayout.LayoutParams(dp(26), dp(26)));
            TextView label = tv(STEP_LABELS[i], 12.5f, Ui.ON_SURFACE_3, Ui.TF_MEDIUM);
            label.setPadding(dp(7), 0, 0, 0);
            item.addView(badge, new LinearLayout.LayoutParams(dp(26), dp(26)));
            item.addView(label);
            LoadStep step = new LoadStep(item, badge, label);
            loadSteps[i] = step;
            steps.addView(item);
            if (i < 2) {
                View conn = new View(this);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(16), dp(2));
                clp.leftMargin = dp(8);
                clp.rightMargin = dp(8);
                conn.setBackgroundColor(Ui.OUTLINE_VARIANT);
                steps.addView(conn, clp);
                step.connector = conn;
            }
        }
        LinearLayout.LayoutParams stlp = wrap(0, 24, 0, 0);
        loadingContent.addView(steps, stlp);

        LinearLayout privacy = Ui.row(this);
        privacy.setGravity(Gravity.CENTER);
        privacy.addView(iconView(R.drawable.ic_lock, Ui.ON_SURFACE_3, 13));
        TextView priv = tv("仅通过公网 IP 推断 · 不读取定位权限", 11.5f, Ui.ON_SURFACE_3, Ui.TF_REGULAR);
        priv.setPadding(dp(6), 0, 0, 0);
        privacy.addView(priv);
        loadingContent.addView(privacy, wrap(0, 24, 0, 0));

        // Apply the palette once all step views exist.
        refreshLoadingSteps();
    }

    private void buildErrorView() {
        errorAurora = new AuroraView(this);
        errorAurora.setPalette(Palette.DEFAULT);
        errorAurora.setBottomFadeStart(0.72f);
        errorAurora.setTopScrim(false);
        errorView.addView(errorAurora, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        errorContent = new LinearLayout(this);
        errorContent.setOrientation(LinearLayout.VERTICAL);
        errorContent.setGravity(Gravity.CENTER_HORIZONTAL);
        errorView.addView(errorContent, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        FrameLayout halo = new FrameLayout(this);
        GradientDrawable haloBg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF263A4C, 0xFF141F2C});
        haloBg.setShape(GradientDrawable.OVAL);
        haloBg.setStroke(dp(1), 0x33FFFFFF);
        halo.setBackground(haloBg);
        errorIcon = iconView(R.drawable.ic_cloud_off, Palette.DEFAULT.primary, 48);
        FrameLayout.LayoutParams eilp = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER);
        halo.addView(errorIcon, eilp);
        errorContent.addView(halo, new LinearLayout.LayoutParams(dp(116), dp(116)));

        TextView title = tv("没连上定位服务", 22f, Ui.ON_SURFACE, Ui.TF_BOLD);
        title.setGravity(Gravity.CENTER);
        errorContent.addView(title, wrap(0, 22, 0, 0));

        errorDetail = tv("", 14f, Ui.ON_SURFACE_VARIANT, Ui.TF_REGULAR);
        errorDetail.setGravity(Gravity.CENTER);
        errorDetail.setLineSpacing(dp(3), 1f);
        errorDetail.setMaxWidth(dp(290));
        errorContent.addView(errorDetail, wrap(0, 12, 0, 0));

        TextView retry = Ui.button(this, "再试一次", R.drawable.ic_refresh, true, Palette.DEFAULT,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        startOverlayFetch();
                    }
                });
        retry.setPadding(dp(26), dp(14), dp(26), dp(14));
        errorContent.addView(retry, wrap(0, 26, 0, 0));

        LinearLayout note = Ui.row(this);
        note.setGravity(Gravity.CENTER);
        note.addView(iconView(R.drawable.ic_lock, Ui.ON_SURFACE_3, 13));
        TextView noteText = tv("经纬志只读取公网 IP · 不采集个人身份信息", 11.5f, Ui.ON_SURFACE_3, Ui.TF_REGULAR);
        noteText.setPadding(dp(6), 0, 0, 0);
        note.addView(noteText);
        errorContent.addView(note, wrap(0, 18, 0, 0));
    }

    private void applyLoadingPalette(Palette p) {
        loadingPalette = p;
        if (loadingAurora != null) loadingAurora.setPalette(p);
        if (scanner != null) scanner.setPalette(p);
        refreshLoadingSteps();
    }

    private void refreshLoadingSteps() {
        for (int i = 0; i < 3; i++) {
            LoadStep s = loadSteps[i];
            if (s == null) continue;
            if (s.pulse != null) {
                s.pulse.cancel();
                s.pulse = null;
            }
            s.badge.setScaleX(1f);
            s.badge.setScaleY(1f);
            boolean done = i < loadingStage;
            boolean active = i == loadingStage && loadingStage < 3;
            if (done) {
                s.badge.setText("✓");
                s.badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                s.badge.setTextColor(loadingPalette.onPrimaryContainer);
                s.badge.setBackground(Ui.circle(loadingPalette.primaryContainer));
                s.label.setTextColor(Ui.ON_SURFACE_2);
            } else if (active) {
                s.badge.setText(String.valueOf(i + 1));
                s.badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                s.badge.setTextColor(loadingPalette.onPrimary);
                s.badge.setBackground(Ui.circle(loadingPalette.primary));
                s.label.setTextColor(Ui.ON_SURFACE);
                s.pulse = ObjectAnimator.ofPropertyValuesHolder(s.badge,
                        PropertyValuesHolder.ofFloat("scaleX", 1f, 1.09f),
                        PropertyValuesHolder.ofFloat("scaleY", 1f, 1.09f));
                s.pulse.setDuration(640L);
                s.pulse.setRepeatCount(ValueAnimator.INFINITE);
                s.pulse.setRepeatMode(ValueAnimator.REVERSE);
                s.pulse.setInterpolator(new AccelerateDecelerateInterpolator());
                s.pulse.start();
            } else {
                s.badge.setText(String.valueOf(i + 1));
                s.badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                s.badge.setTextColor(Ui.ON_SURFACE_3);
                s.badge.setBackground(Ui.circle(0xFF222D40));
                s.label.setTextColor(Ui.ON_SURFACE_3);
            }
            if (s.connector != null) {
                s.connector.setBackgroundColor(i < loadingStage ? loadingPalette.primary : Ui.OUTLINE_VARIANT);
            }
        }
    }

    private void setLoadingStage(int stage, String detail) {
        loadingStage = stage;
        refreshLoadingSteps();
        if (loadingSub != null) loadingSub.setText(detail);
        if (loadingTitle != null) {
            if (stage == 0) loadingTitle.setText("正在读取你的网络坐标");
            else if (stage == 1) loadingTitle.setText("正在解析地理坐标");
            else if (stage == 3) loadingTitle.setText("你的地方志已就绪");
            else loadingTitle.setText("正在汇编地方百科");
        }
    }

    private void cancelLoadingAnimations() {
        for (int i = 0; i < 3; i++) {
            if (loadSteps[i] != null) {
                if (loadSteps[i].pulse != null) {
                    loadSteps[i].pulse.cancel();
                    loadSteps[i].pulse = null;
                }
                loadSteps[i].badge.setScaleX(1f);
                loadSteps[i].badge.setScaleY(1f);
            }
        }
    }

    private void resetLoadingUi() {
        loadingPalette = Palette.DEFAULT;
        if (loadingAurora != null) loadingAurora.setPalette(loadingPalette);
        if (scanner != null) scanner.setPalette(loadingPalette);
        if (loadingSub != null) loadingSub.setAlpha(1f);
        if (loadingView != null) {
            loadingView.setAlpha(1f);
            loadingView.setVisibility(View.VISIBLE);
        }
        loadingStage = 0;
        refreshLoadingSteps();
        if (loadingSub != null) loadingSub.setText("正在扫描公网出口…");
        if (loadingTitle != null) loadingTitle.setText("正在读取你的网络坐标");
    }

    private void startOverlayFetch() {
        if (isFinishing() || isDestroyed()) return;
        revealPending = false;
        ui.removeCallbacks(revealRunnable);
        loading = true;
        overlayLoading = true;
        manualRefresh = false;
        if (errorView != null) {
            errorView.animate().cancel();
            errorView.setVisibility(View.GONE);
        }
        if (revealRoot != null) revealRoot.setVisibility(View.GONE);
        resetLoadingUi();
        repo.fetch(this);
        if (Diag.shotsEnabled()) {
            ui.postDelayed(new Runnable() {
                @Override public void run() {
                    if (!isFinishing() && loadingView.getVisibility() == View.VISIBLE) {
                        DebugShot.capture(MainActivity.this, root, "loading");
                    }
                }
            }, 800L);
        }
    }

    private void showErrorView(String message) {
        cancelLoadingAnimations();
        revealPending = false;
        ui.removeCallbacks(revealRunnable);
        if (loadingView != null) loadingView.setVisibility(View.GONE);
        if (revealRoot != null && data == null) revealRoot.setVisibility(View.GONE);
        if (errorDetail != null) {
            String msg = message == null ? "发生了未知错误" : message;
            if (!msg.endsWith("。") && !msg.endsWith("！")) msg += "。";
            errorDetail.setText(msg + "\n请检查网络或代理设置后重试。");
        }
        errorView.setVisibility(View.VISIBLE);
        errorView.setAlpha(0f);
        errorView.animate().alpha(1f).setDuration(280L).start();
    }

    // ---------------------------------------------------------------------------------------------
    // Repository callbacks (main thread)
    // ---------------------------------------------------------------------------------------------

    @Override public void onProgress(int stage, String label) {
        if (isFinishing() || isDestroyed()) return;
        if (overlayLoading) setLoadingStage(stage, label);
    }

    @Override public void onGeo(PlaceData geo) {
        if (isFinishing() || isDestroyed()) return;
        if (!overlayLoading || geo == null) return;
        applyLoadingPalette(Palette.forContinent(geo.continentCode));
        String city = geo.heroCity();
        setLoadingStage(2, "已定位 · " + city);
    }

    @Override public void onSuccess(PlaceData result, boolean fromCache, String warning) {
        if (isFinishing() || isDestroyed() || result == null) return;
        String warn = warning == null ? "" : warning;

        if (overlayLoading) {
            overlayLoading = false;
            loading = false;
            manualRefresh = false;
            data = result;
            palette = Palette.forContinent(result.continentCode);
            applyLoadingPalette(palette);
            setLoadingStage(3, "已定位 · " + result.heroCity());
            if (loadingTitle != null) loadingTitle.setText("你的地方志已就绪");
            buildContent(result, true);
            applyInsets(topInset, navInset);
            if (started) startTicker();
            pendingRevealCity = result.heroCity();
            pendingRevealWarning = warn;
            revealPending = true;
            ui.postDelayed(revealRunnable, 230L);
            return;
        }

        PlaceData old = data;
        boolean manual = manualRefresh;
        manualRefresh = false;
        loading = false;
        overlayLoading = false;
        if (old == null) {
            data = result;
            palette = Palette.forContinent(result.continentCode);
            revealRoot.setVisibility(View.VISIBLE);
            if (loadingView != null) loadingView.setVisibility(View.GONE);
            buildContent(result, false);
            applyInsets(topInset, navInset);
            setRefreshVisuals(false);
            refreshStatusLabel();
            if (started) startTicker();
            if (!warn.isEmpty()) showSnack(warn, "重试", new Runnable() {
                @Override public void run() { manualRefresh(); }
            });
            return;
        }

        boolean changed = !signature(old).equals(signature(result));
        String oldCity = old.heroCity();
        data = result;
        palette = Palette.forContinent(result.continentCode);
        snackbar.setPalette(palette);

        if (changed) {
            int keepY = scrollView != null ? scrollView.getScrollY() : currentScrollY;
            buildContent(result, false);
            applyInsets(topInset, navInset);
            final int restoreY = keepY;
            if (scrollView != null) {
                scrollView.post(new Runnable() {
                    @Override public void run() {
                        if (!isDestroyed() && scrollView != null) scrollView.scrollTo(0, restoreY);
                    }
                });
            }
            revealRoot.setAlpha(0.35f);
            revealRoot.animate().alpha(1f).setDuration(300L).start();
            refreshStatusLabel();
        } else {
            setRefreshVisuals(false);
            refreshStatusLabel();
        }
        if (started) startTicker();

        if (!warn.isEmpty()) {
            showSnack(warn, "重试", new Runnable() {
                @Override public void run() { manualRefresh(); }
            });
        } else if (manual) {
            showSnack(changed ? "地方资料已更新 · " + data.heroCity() : "已是最新资料 · " + data.heroCity(), null, null);
        } else if (!oldCity.equals(data.heroCity())) {
            showSnack("已识别到新位置 · " + data.heroCity(), null, null);
        }
    }

    @Override public void onError(String message) {
        if (isFinishing() || isDestroyed()) return;
        boolean hadData = data != null;
        overlayLoading = false;
        loading = false;
        manualRefresh = false;
        if (hadData) {
            setRefreshVisuals(false);
            refreshStatusLabel();
            String msg = message == null ? "网络暂时不可用" : message;
            if (!msg.endsWith("。")) msg += "。";
            snackbar.setPalette(palette);
            snackbar.show(msg + "已保留上次结果", "重试", new Runnable() {
                @Override public void run() { manualRefresh(); }
            }, 5200L);
        } else {
            showErrorView(message);
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Refresh plumbing
    // ---------------------------------------------------------------------------------------------

    private void beginNetworkRefresh(boolean manual) {
        if (loading || data == null) return;
        loading = true;
        manualRefresh = manual;
        overlayLoading = false;
        setRefreshVisuals(true);
        refreshStatusLabel();
        repo.fetch(this);
    }

    private void manualRefresh() {
        if (loading) return;
        if (data == null) {
            startOverlayFetch();
        } else {
            beginNetworkRefresh(true);
        }
    }

    private void refreshStatusLabel() {
        if (statusValue == null) return;
        if (loading) {
            statusValue.setText("刷新中…");
        } else if (data != null) {
            statusValue.setText(Format.timeAgo(data.fetchedAt));
        }
    }

    private void setRefreshVisuals(boolean refreshing) {
        if (topProgress != null) {
            topProgress.setPalette(palette);
            topProgress.setVisibility(refreshing ? View.VISIBLE : View.GONE);
        }
        if (refreshBtn == null) return;
        if (refreshing) {
            refreshBtn.setEnabled(false);
            refreshBtn.animate().alpha(0.55f).setDuration(160L).start();
            if (refreshSpin == null) {
                refreshSpin = ObjectAnimator.ofFloat(refreshBtn, "rotation", 0f, 360f);
                refreshSpin.setDuration(920L);
                refreshSpin.setRepeatCount(ValueAnimator.INFINITE);
                refreshSpin.setInterpolator(new LinearInterpolator());
            }
            if (!refreshSpin.isStarted()) refreshSpin.start();
            refreshBtn.setContentDescription("正在更新位置");
        } else {
            refreshBtn.setEnabled(true);
            refreshBtn.animate().alpha(1f).setDuration(160L).start();
            if (refreshSpin != null) {
                refreshSpin.cancel();
                refreshSpin = null;
            }
            refreshBtn.setRotation(0f);
            refreshBtn.setContentDescription("重新定位");
        }
    }

    private void beginReveal() {
        if (isFinishing() || isDestroyed() || data == null || revealRoot == null) return;
        revealRoot.setVisibility(View.VISIBLE);
        revealRoot.setAlpha(1f);
        int w = root.getWidth(), h = root.getHeight();
        int[] sLoc = new int[2], rLoc = new int[2];
        scanner.getLocationInWindow(sLoc);
        root.getLocationInWindow(rLoc);
        float cx = sLoc[0] - rLoc[0] + scanner.getWidth() / 2f;
        float cy = sLoc[1] - rLoc[1] + scanner.getHeight() / 2f;
        if (scanner.getWidth() == 0 || cx < 0 || cy < 0) {
            cx = w / 2f;
            cy = h / 2f;
        }
        float dx = Math.max(cx, w - cx);
        float dy = Math.max(cy, h - cy);
        float radius = (float) Math.sqrt(dx * dx + dy * dy);
        if (w == 0 || h == 0) {
            loadingView.setVisibility(View.GONE);
            startEntranceAnimations();
            afterRevealSnack();
            return;
        }
        android.animation.Animator reveal = android.view.ViewAnimationUtils.createCircularReveal(
                revealRoot, Math.round(cx), Math.round(cy), 0f, radius);
        reveal.setDuration(700L);
        reveal.setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f));
        reveal.addListener(new android.animation.AnimatorListenerAdapter() {
            private boolean cancelled = false;

            @Override public void onAnimationCancel(android.animation.Animator animation) {
                cancelled = true;
            }

            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (cancelled || isFinishing() || isDestroyed()) return;
                loadingStage = 3;
                refreshLoadingSteps();
                loadingView.setVisibility(View.GONE);
                afterRevealSnack();
            }
        });
        reveal.start();
        // Content rises into place while the circle expands.
        ui.postDelayed(new Runnable() {
            @Override public void run() {
                if (!isFinishing() && !isDestroyed()) startEntranceAnimations();
            }
        }, 110L);
    }

    private void afterRevealSnack() {
        if (isFinishing() || isDestroyed()) return;
        if (pendingRevealWarning != null && !pendingRevealWarning.isEmpty()) {
            snackbar.setPalette(palette);
            snackbar.show(pendingRevealWarning, "重试", new Runnable() {
                @Override public void run() { manualRefresh(); }
            }, 5200L);
        }
        pendingRevealWarning = "";
        maybeRunDebugCapture();
    }

    private void maybeRunDebugCapture() {
        if (!Diag.shotsEnabled() || debugSequenceStarted || data == null || scrollView == null) return;
        debugSequenceStarted = true;
        debugStep = 0;
        debugPositions = null;
        debugArticleOpened = false;
        Diag.log("shot", "main capture sequence queued pages=" + data.pages().size());
        ui.postDelayed(debugCaptureRunnable, 2400L);
    }

    private final Runnable debugCaptureRunnable = new Runnable() {
        @Override public void run() {
            if (isFinishing() || isDestroyed() || scrollView == null) return;
            View child = scrollView.getChildAt(0);
            if (child == null) return;
            if (debugPositions == null) {
                int max = Math.max(0, child.getHeight() - scrollView.getHeight());
                if (max < dp(160)) {
                    debugPositions = new int[]{0};
                } else {
                    debugPositions = new int[]{0, max / 5, max * 2 / 5, max * 3 / 5, max * 4 / 5, max};
                }
            }
            scrollView.scrollTo(0, debugPositions[debugStep]);
            final int stepNow = debugStep;
            ui.postDelayed(new Runnable() {
                @Override public void run() {
                    if (isFinishing() || isDestroyed() || scrollView == null) return;
                    DebugShot.capture(MainActivity.this, root, "main_" + stepNow);
                    debugStep++;
                    if (debugPositions != null && debugStep < debugPositions.length) {
                        ui.postDelayed(debugCaptureRunnable, 360L);
                    } else {
                        ui.postDelayed(new Runnable() {
                            @Override public void run() {
                                if (isFinishing() || isDestroyed() || debugArticleOpened) return;
                                debugArticleOpened = true;
                                DebugShot.capture(MainActivity.this, root, "main_bottom");
                                openArticle();
                            }
                        }, 700L);
                    }
                }
            }, 760L);
        }
    };

    // ---------------------------------------------------------------------------------------------
    // Clock
    // ---------------------------------------------------------------------------------------------

    private void startTicker() {
        ui.removeCallbacks(tickRunnable);
        updateClock();
        long delay = 1000L - (System.currentTimeMillis() % 1000L);
        ui.postDelayed(tickRunnable, Math.max(80L, delay));
    }

    private void stopTicker() {
        ui.removeCallbacks(tickRunnable);
    }

    private void updateClock() {
        if (data == null || timeMain == null) return;
        ZoneId zone = data.zone();
        ZonedDateTime now = ZonedDateTime.now(zone);
        int hour = now.getHour(), minute = now.getMinute(), second = now.getSecond();
        timeMain.setText(String.format(Locale.US, "%02d:%02d", hour, minute));
        timeSeconds.setText(String.format(Locale.US, ":%02d", second));
        timeDate.setText(Format.dateCn(now));
        int offset = now.getOffset().getTotalSeconds();
        timeZoneChip.setText(Format.utcOffset(offset));
        String zid = data.timezoneId == null || data.timezoneId.trim().isEmpty() ? zone.getId() : data.timezoneId.trim();
        timeZoneId.setText(zid);
        if (dayArc != null) dayArc.setHour(hour + minute / 60f + second / 3600f);
        boolean day = hour >= 6 && hour < 18;
        if (dayStatusIcon != null) {
            dayStatusIcon.setImageResource(day ? R.drawable.ic_wb_sunny : R.drawable.ic_dark_mode);
            dayStatusIcon.setColorFilter(day ? palette.tertiary : palette.secondary);
        }
        if (dayStatusText != null) dayStatusText.setText(day ? "白昼时段" : "夜晚时段");
        if (timeDiffText != null) timeDiffText.setText(Format.timeDiff(zone));
        if (clockHour != hour) clockHour = hour;
    }

    // ---------------------------------------------------------------------------------------------
    // Share / links / clipboard
    // ---------------------------------------------------------------------------------------------

    private void shareCurrent() {
        if (data == null) return;
        String text = buildShareText();
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, "经纬志 · " + data.heroCity());
        send.putExtra(Intent.EXTRA_TEXT, text);
        try {
            startActivity(Intent.createChooser(send, "分享这份地方志"));
        } catch (Exception e) {
            snackbar.show("没有可用的分享应用", null, null);
        }
    }

    private String buildShareText() {
        StringBuilder sb = new StringBuilder("【经纬志】我的 IP 归属地\n");
        sb.append(data.heroOverline()).append(" · ").append(data.heroCity()).append('\n');
        if (!data.ip.isEmpty()) {
            sb.append("公网 IP：").append(data.ip).append("（").append(data.ipTypeLabel()).append("）\n");
        }
        if (!data.timezoneId.isEmpty()) {
            sb.append("时区：").append(data.timezoneId).append(" · ").append(Format.utcOffset(data.timezoneOffset)).append('\n');
        }
        try {
            ZonedDateTime now = ZonedDateTime.now(data.zone());
            sb.append("当地时间：").append(Format.dateCn(now)).append(' ')
                    .append(String.format(Locale.US, "%02d:%02d", now.getHour(), now.getMinute())).append('\n');
        } catch (Exception ignored) {}
        WikiPage main = data.mainPage();
        if (main != null) {
            String body = main.abstractText;
            if (body == null || body.trim().isEmpty()) {
                body = main.plainText();
            }
            if (body != null && !body.isEmpty()) {
                String excerpt = body.length() > 150 ? body.substring(0, 150) + "…" : body;
                sb.append('\n').append(excerpt).append('\n');
                sb.append("百科来源：").append(main.providerOr());
                if (!main.sourceUrl.isEmpty()) sb.append(' ').append(main.sourceUrl);
                sb.append('\n');
            }
        }
        sb.append("\n—— 经纬志 · 从 IP 出发，读懂你所在的地方");
        return sb.toString();
    }

    private void openArticle() {
        if (data == null) return;
        try {
            startActivity(new Intent(this, ArticleActivity.class));
            overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        } catch (Exception e) {
            snackbar.show("暂时无法打开百科页", null, null);
        }
    }

    private void openUrl(String url) {
        if (url == null || !url.startsWith("https://")) return;
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(i);
        } catch (Exception e) {
            snackbar.show("没有可用的浏览器", null, null);
        }
    }

    private void copyText(String label, String value) {
        if (value == null || value.isEmpty()) return;
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText(label, value));
                snackbar.setPalette(palette);
                snackbar.show(label + "已复制", null, null, 1800L);
            }
        } catch (Exception ignored) {}
    }

    private void showSnack(String message, String actionLabel, Runnable action) {
        if (snackbar == null || root == null) return;
        snackbar.setPalette(palette);
        snackbar.setBottomInset(navInset);
        snackbar.show(message, actionLabel, action);
    }

    // ---------------------------------------------------------------------------------------------
    // Top bar layer
    // ---------------------------------------------------------------------------------------------

    private void buildTopBar() {
        topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.VERTICAL);
        topBar.setBackgroundColor(Color.TRANSPARENT);

        LinearLayout row = Ui.row(this);
        row.setPadding(dp(16), 0, dp(10), 0);
        ImageView logo = iconView(R.drawable.ic_logo_mark, 0, 30);
        row.addView(logo, new LinearLayout.LayoutParams(dp(30), dp(30)));
        LinearLayout brands = Ui.column(this);
        brands.setPadding(dp(8), 0, 0, 0);
        TextView appName = tv("经纬志", 16f, Ui.ON_SURFACE, Ui.TF_MEDIUM);
        appName.setLetterSpacing(0.08f);
        TextView tagline = tv("ATLAS OF HERE", 8f, Ui.ON_SURFACE_3, Ui.TF_MEDIUM);
        tagline.setLetterSpacing(0.22f);
        brands.addView(appName);
        brands.addView(tagline, wrap(0, 2, 0, 0));
        row.addView(brands);
        row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        shareBtn = Ui.glassIconButton(this, R.drawable.ic_share, "分享这份地方志", Ui.ON_SURFACE);
        shareBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { shareCurrent(); }
        });
        Ui.addPressScale(shareBtn, 0.92f);
        LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(dp(42), dp(42));
        sblp.rightMargin = dp(6);
        row.addView(shareBtn, sblp);

        refreshBtn = Ui.glassIconButton(this, R.drawable.ic_refresh, "重新定位", Ui.ON_SURFACE);
        refreshBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { manualRefresh(); }
        });
        Ui.addPressScale(refreshBtn, 0.92f);
        row.addView(refreshBtn, new LinearLayout.LayoutParams(dp(42), dp(42)));
        topBar.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));

        topProgress = new LinearProgressView(this);
        topProgress.setPalette(palette);
        topProgress.setVisibility(View.GONE);
        topBar.addView(topProgress, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(3)));

        topDivider = new View(this);
        topDivider.setBackgroundColor(0x002D384A);
        topBar.addView(topDivider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.5f))));

        revealRoot.addView(topBar, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));
    }

    private void buildFab() {
        fab = new ImageButton(this);
        fab.setImageResource(R.drawable.ic_arrow_upward);
        fab.setColorFilter(palette.onPrimaryContainer);
        fab.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        fab.setPadding(dp(13), dp(13), dp(13), dp(13));
        fab.setContentDescription("回到顶部");
        fab.setBackground(Ui.rippleCircle(Ui.circle(palette.primaryContainer), Ui.withAlpha(palette.onPrimaryContainer, 0x44)));
        fab.setElevation(dp(6));
        fab.setVisibility(View.INVISIBLE);
        fab.setAlpha(0f);
        fab.setScaleX(0.6f);
        fab.setScaleY(0.6f);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                dp(52), dp(52), Gravity.END | Gravity.BOTTOM);
        lp.rightMargin = dp(18);
        lp.bottomMargin = navInset + dp(18);
        revealRoot.addView(fab, lp);
        fab.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (scrollView != null) scrollView.smoothScrollTo(0, 0);
            }
        });
    }

    private void onScrollChanged(int y) {
        currentScrollY = y;
        if (topBar != null) {
            float f = Math.max(0f, Math.min(1f, (y - dp(2)) / (float) dp(50)));
            topBar.setBackgroundColor(Ui.withAlpha(Ui.BG, Math.round(0xFF * f)));
            if (topDivider != null) {
                topDivider.setBackgroundColor(Ui.withAlpha(Ui.OUTLINE_VARIANT, Math.round(0xFF * f)));
            }
        }
        boolean show = y > dp(900);
        if (show != fabVisible) {
            fabVisible = show;
            if (fab != null) {
                fab.animate().cancel();
                if (show) {
                    fab.setVisibility(View.VISIBLE);
                    fab.setScaleX(0.6f);
                    fab.setScaleY(0.6f);
                    fab.setAlpha(0f);
                    fab.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(260L)
                            .setInterpolator(new OvershootInterpolator(1.1f)).start();
                } else {
                    fab.animate().scaleX(0.6f).scaleY(0.6f).alpha(0f).setDuration(180L)
                            .withEndAction(new Runnable() {
                                @Override public void run() {
                                    if (!fabVisible && fab != null) fab.setVisibility(View.INVISIBLE);
                                }
                            }).start();
                }
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Content assembly
    // ---------------------------------------------------------------------------------------------

    private void buildContent(PlaceData d, boolean entrance) {
        if (refreshSpin != null) {
            refreshSpin.cancel();
            refreshSpin = null;
        }
        revealPending = false;
        ui.removeCallbacks(revealRunnable);
        revealRoot.removeAllViews();
        revealRoot.setBackgroundColor(Ui.BG);
        entranceGeneration++;
        entranceItems.clear();
        counters.clear();
        sectionIndex = 0;
        entranceRequested = entrance;
        entrancePending = false;
        clockHour = -1;
        statusValue = null;
        ipText = null;
        timeMain = null;
        timeSeconds = null;
        timeDate = null;
        timeZoneChip = null;
        timeZoneId = null;
        dayStatusText = null;
        timeDiffText = null;
        dayStatusIcon = null;
        dayArc = null;
        topBar = null;
        topProgress = null;
        topDivider = null;
        refreshBtn = null;
        shareBtn = null;
        fab = null;
        fabVisible = false;

        palette = Palette.forContinent(d.continentCode);
        snackbar.setPalette(palette);

        scrollView = new ObservableScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setClipToPadding(false);
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scrollView.setBackgroundColor(Ui.BG);

        LinearLayout content = Ui.column(this);
        content.setBackgroundColor(Ui.BG);
        heroFrame = buildHero(d);
        content.addView(heroFrame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(buildQuickChips(d), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        body = Ui.column(this);
        body.setPadding(dp(18), 0, dp(18), navInset + dp(112));
        content.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        buildLocalTimeSection(d);
        buildBasicsSection(d);
        buildWikiSection(d);
        buildCountrySection(d);
        buildFooterSection(d);

        scrollView.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        revealRoot.addView(scrollView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        buildTopBar();
        buildFab();

        scrollView.setOnScrollListener(new ObservableScrollView.OnScrollListener() {
            @Override public void onScroll(int scrollY) {
                onScrollChanged(scrollY);
            }
        });
        applyInsets(topInset, navInset);

        if (topBar != null) {
            topBar.setBackgroundColor(Color.TRANSPARENT);
        }
        if (data != null) {
            updateClock();
            refreshStatusLabel();
        }

        if (entrance) {
            entrancePending = true;
            for (EntranceItem e : entranceItems) {
                e.view.setAlpha(0f);
                e.view.setTranslationY(dp(24));
            }
        } else {
            entrancePending = false;
        }
        // Keep the live loading indicator in sync with the state.
        setRefreshVisuals(loading && revealRoot.getVisibility() == View.VISIBLE);
        if (!loading) refreshStatusLabel();
    }

    private void addEntrance(View v, long delayMs) {
        if (v == null) return;
        if (entranceRequested) entranceItems.add(new EntranceItem(v, delayMs));
    }

    private void startEntranceAnimations() {
        if (!entrancePending) return;
        entrancePending = false;
        final int gen = entranceGeneration;
        for (EntranceItem e : entranceItems) {
            if (e.view.getParent() == null) continue;
            e.view.animate().alpha(1f).translationY(0f)
                    .setStartDelay(e.delay).setDuration(540L)
                    .setInterpolator(new PathInterpolator(0.05f, 0.7f, 0.1f, 1f)).start();
        }
        if (data != null && ipText != null) {
            final String ip = data.ip;
            final TextView target = ipText;
            ui.postDelayed(new Runnable() {
                int frame = 0;
                final Random rnd = new Random();

                @Override public void run() {
                    if (gen != entranceGeneration || isFinishing() || isDestroyed()) return;
                    if (target != ipText) return;
                    if (frame >= 13) {
                        target.setText(ip);
                        return;
                    }
                    String pool = ip.contains(":") ? "0123456789abcdef" : "0123456789";
                    StringBuilder sb = new StringBuilder(ip.length());
                    for (int i = 0; i < ip.length(); i++) {
                        char c = ip.charAt(i);
                        if (Character.isDigit(c) || (ip.contains(":") && Character.isLetter(c))) {
                            sb.append(pool.charAt(rnd.nextInt(pool.length())));
                        } else {
                            sb.append(c);
                        }
                    }
                    target.setText(sb.toString());
                    frame++;
                    ui.postDelayed(this, 46L);
                }
            }, 420L);
        }
        for (final CounterSpec c : counters) {
            c.view.postDelayed(new Runnable() {
                @Override public void run() {
                    if (gen != entranceGeneration || isFinishing() || isDestroyed()) return;
                    animateCounter(c);
                }
            }, c.delay);
        }
    }

    private void animateCounter(final CounterSpec c) {
        if (!c.view.isAttachedToWindow()) return;
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(980L);
        a.setInterpolator(new DecelerateInterpolator(1.7f));
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator anim) {
                float f = (float) anim.getAnimatedValue();
                double v = c.value * f;
                c.view.setText(c.population ? Format.num((long) v) : Format.area(v));
            }
        });
        a.start();
    }

    // ---------------------------------------------------------------------------------------------
    // Hero
    // ---------------------------------------------------------------------------------------------

    private LinearLayout buildHero(PlaceData d) {
        FrameLayout frame = new FrameLayout(this);
        heroAurora = new AuroraView(this);
        heroAurora.setPalette(palette);
        heroAurora.setBottomFadeStart(0.52f);
        frame.addView(heroAurora, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        heroContent = new LinearLayout(this);
        heroContent.setOrientation(LinearLayout.VERTICAL);
        heroContent.setPadding(dp(20), topInset + dp(58), dp(20), dp(16));
        heroContent.setBackgroundColor(Color.TRANSPARENT);
        frame.addView(heroContent, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Header: status/location/privacy on the left, globe on the right.
        EqualHeightRow headerRow = new EqualHeightRow(this);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout leftCol = Ui.column(this);
        leftCol.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout statusPill = Ui.row(this);
        statusPill.setBackground(Ui.pill(this, Ui.withAlpha(palette.primaryContainer, 0xE6)));
        statusPill.setPadding(dp(12), dp(7), dp(14), dp(7));
        View dot = new View(this);
        dot.setBackground(Ui.circle(palette.primary));
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(7), dp(7));
        dotLp.rightMargin = dp(7);
        statusPill.addView(dot, dotLp);
        final ObjectAnimator dotPulse = ObjectAnimator.ofFloat(dot, "alpha", 1f, 0.35f);
        dotPulse.setDuration(900L);
        dotPulse.setRepeatCount(ValueAnimator.INFINITE);
        dotPulse.setRepeatMode(ValueAnimator.REVERSE);
        dotPulse.setInterpolator(new AccelerateDecelerateInterpolator());
        dot.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {}
            @Override public void onViewDetachedFromWindow(View v) { dotPulse.cancel(); }
        });
        dotPulse.start();
        statusPill.addView(tv("IP 定位", 11.5f, palette.onPrimaryContainer, Ui.TF_MEDIUM));
        statusPill.addView(tv("  ·  ", 11.5f, Ui.withAlpha(palette.onPrimaryContainer, 0x99), Ui.TF_MEDIUM));
        statusValue = tv("刚刚", 11.5f, Ui.withAlpha(palette.onPrimaryContainer, 0xDD), Ui.TF_REGULAR);
        statusValue.setSingleLine(true);
        statusPill.addView(statusValue);
        addEntrance(statusPill, 40L);
        leftCol.addView(statusPill, wrap(0, 0, 0, 0));

        LinearLayout locRow = Ui.row(this);
        TextView flag = tv(d.flag().isEmpty() ? "◎" : d.flag(), 19f, Ui.ON_SURFACE, Ui.TF_REGULAR);
        flag.setGravity(Gravity.CENTER);
        flag.setIncludeFontPadding(false);
        flag.setBackground(Ui.circleStroke(Ui.withAlpha(palette.primaryContainer, 0xCC),
                Ui.withAlpha(palette.primary, 0x44), 1, this));
        locRow.addView(flag, new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout locTexts = Ui.column(this);
        locTexts.setPadding(dp(10), 0, 0, 0);
        String overline = d.heroOverline();
        if (overline.isEmpty()) overline = "未知位置";
        TextView over = tv(overline, 15f, Ui.ON_SURFACE, Ui.TF_MEDIUM);
        over.setLineSpacing(dp(2), 1f);
        locTexts.addView(over);
        TextView cap = tv("IP 归属地", 10.5f, Ui.ON_SURFACE_3, Ui.TF_REGULAR);
        cap.setLetterSpacing(0.08f);
        locTexts.addView(cap, wrap(0, 3, 0, 0));
        locRow.addView(locTexts);
        addEntrance(locRow, 110L);
        leftCol.addView(locRow, wrap(0, 12, 0, 0));

        LinearLayout privacy = Ui.row(this);
        privacy.addView(iconView(R.drawable.ic_lock, Ui.ON_SURFACE_3, 13));
        TextView privText = tv("无需定位权限，仅读取公网 IP", 10.5f, Ui.ON_SURFACE_3, Ui.TF_REGULAR);
        privText.setLineSpacing(dp(2), 1f);
        privText.setPadding(dp(6), 0, 0, 0);
        privacy.addView(privText);
        leftCol.addView(privacy, wrap(0, 10, 0, 0));
        headerRow.addView(leftCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        heroGlobe = new OrbitGlobeView(this);
        heroGlobe.setPalette(palette);
        heroGlobe.setLocation(d.lat, d.lon, d.hasCoords);
        heroGlobe.setMinimumHeight(dp(148));
        headerRow.addView(heroGlobe, new LinearLayout.LayoutParams(dp(148), dp(148)));
        addEntrance(heroGlobe, 80L);
        heroContent.addView(headerRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = tv(d.heroCity(), 46f, Ui.ON_SURFACE, Ui.TF_MEDIUM);
        title.setLetterSpacing(-0.02f);
        title.setAutoSizeTextTypeUniformWithConfiguration(24, 46, 1, TypedValue.COMPLEX_UNIT_SP);
        title.setLineSpacing(0f, 0.95f);
        heroContent.addView(title, match(0, 6, 0, 0));
        addEntrance(title, 160L);

        TextView sub = tv(d.heroSubtitle(), 14f, Ui.ON_SURFACE_VARIANT, Ui.TF_REGULAR);
        sub.setLineSpacing(dp(3), 1f);
        heroContent.addView(sub, match(0, 8, 0, 0));
        addEntrance(sub, 220L);

        // IP pill card.
        LinearLayout ipCard = Ui.row(this);
        ipCard.setBackground(Ui.rippleRound(Ui.gradientRoundStroke(this,
                new int[]{0xE61D293B, 0xE6131B29}, GradientDrawable.Orientation.TL_BR, 22, 0x33FFFFFF, 1),
                0x30FFFFFF, this, 22));
        ipCard.setPadding(dp(16), dp(11), dp(8), dp(11));
        ipCard.setClickable(true);
        ipCard.setFocusable(true);
        ipCard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (data != null) copyText("IP 地址", data.ip);
            }
        });
        Ui.addPressScale(ipCard, 0.985f);
        LinearLayout ipLeft = Ui.column(this);
        LinearLayout ipLabelRow = Ui.row(this);
        TextView ipCap = tv("公网 IP", 10.5f, Ui.ON_SURFACE_3, Ui.TF_MEDIUM);
        ipCap.setLetterSpacing(0.14f);
        ipLabelRow.addView(ipCap);
        TextView typeChip = tv(d.ipTypeLabel(), 9.5f, palette.primary, Ui.TF_MEDIUM);
        typeChip.setBackground(Ui.pill(this, Ui.withAlpha(palette.primary, 0x1F)));
        typeChip.setPadding(dp(7), dp(2), dp(7), dp(2));
        LinearLayout.LayoutParams tclp = wrap(0, 0, 0, 0);
        tclp.leftMargin = dp(8);
        ipLabelRow.addView(typeChip, tclp);
        ipLeft.addView(ipLabelRow);
        ipText = Ui.number(this, d.ip, 19f, Ui.ON_SURFACE, Ui.TF_MEDIUM);
        ipText.setMaxLines(2);
        ipText.setAutoSizeTextTypeUniformWithConfiguration(11, 19, 1, TypedValue.COMPLEX_UNIT_SP);
        ipLeft.addView(ipText, wrap(0, 5, 0, 0));
        ipCard.addView(ipLeft, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageButton copy = Ui.iconButton(this, R.drawable.ic_content_copy, "复制 IP 地址", palette.primary);
        copy.setBackground(Ui.rippleCircle(Ui.circle(0x16FFFFFF), 0x38FFFFFF));
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (data != null) copyText("IP 地址", data.ip);
            }
        });
        ipCard.addView(copy, new LinearLayout.LayoutParams(dp(40), dp(40)));
        heroContent.addView(ipCard, match(0, 20, 0, 0));
        addEntrance(ipCard, 280L);

        if (d.hasCoords) {
            LinearLayout coordRow = Ui.row(this);
            coordRow.addView(iconView(R.drawable.ic_my_location, palette.primary, 14));
            TextView coord = Ui.number(this, Format.coord(d.lat, d.lon) + "   ·   城市级估算", 11.5f,
                    Ui.ON_SURFACE_3, Ui.TF_REGULAR);
            coord.setPadding(dp(6), 0, 0, 0);
            coordRow.addView(coord);
            heroContent.addView(coordRow, wrap(4, 9, 0, 0));
            addEntrance(coordRow, 330L);
        }
        return wrapFrame(frame);
    }

    /** FrameLayout needs a concrete subclass-friendly wrapper only to keep method signatures tidy. */
    private LinearLayout wrapFrame(FrameLayout frame) {
        // heroFrame is a LinearLayout field typed for legacy reasons; use a vertical LinearLayout
        // wrapper with the FrameLayout as its only child.
        LinearLayout wrapper = Ui.column(this);
        wrapper.addView(frame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        heroAurora = (AuroraView) frame.getChildAt(0);
        return wrapper;
    }

    // ---------------------------------------------------------------------------------------------
    // Quick chips
    // ---------------------------------------------------------------------------------------------

    private View buildQuickChips(PlaceData d) {
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        hsv.setClipToPadding(false);
        LinearLayout row = Ui.row(this);
        row.setPadding(dp(20), dp(2), dp(20), dp(2));

        addChip(row, R.drawable.ic_schedule, "时区", Format.utcOffsetShort(d.timezoneOffset));
        String currency = d.currencyName();
        if (!currency.isEmpty()) addChip(row, R.drawable.ic_payments, "货币", currency);
        String lang = "";
        if (d.countryInfo != null && !d.countryInfo.languages.isEmpty()) lang = d.countryInfo.languages.get(0);
        if (!lang.isEmpty()) addChip(row, R.drawable.ic_translate, "语言", lang);
        String continent = d.continentName();
        if (!continent.isEmpty()) addChip(row, R.drawable.ic_public, "大洲", continent);

        hsv.addView(row, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(2);
        lp.bottomMargin = dp(6);
        hsv.setLayoutParams(lp);
        addEntrance(hsv, 350L);
        return hsv;
    }

    private void addChip(LinearLayout row, int iconRes, String label, String value) {
        SpannableStringBuilder ssb = new SpannableStringBuilder(label + "  " + value);
        ssb.setSpan(new ForegroundColorSpan(Ui.ON_SURFACE_3), 0, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ssb.setSpan(new ForegroundColorSpan(Ui.ON_SURFACE), label.length() + 2, ssb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ssb.setSpan(new TypefaceSpan("sans-serif-medium"), label.length() + 2, ssb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView chip = tv(ssb, 12.5f, Ui.ON_SURFACE, Ui.TF_REGULAR);
        chip.setSingleLine(true);
        Ui.setIcon(chip, iconRes, palette.primary, 15);
        chip.setPadding(dp(12), dp(8), dp(13), dp(8));
        chip.setBackground(Ui.rippleRound(Ui.pillStroke(this, 0xE6141B27, 0x22FFFFFF), 0x30FFFFFF, this, 999));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(8);
        row.addView(chip, lp);
    }

    // ---------------------------------------------------------------------------------------------
    // Section helpers
    // ---------------------------------------------------------------------------------------------

    private LinearLayout buildSectionHeader(String kicker, String title, String actionLabel, final Runnable action) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout texts = Ui.column(this);
        TextView k = tv(kicker, 10.5f, palette.primary, Ui.TF_MEDIUM);
        k.setLetterSpacing(0.18f);
        texts.addView(k);
        TextView t = tv(title, 23f, Ui.ON_SURFACE, Ui.TF_MEDIUM);
        t.setLetterSpacing(-0.01f);
        texts.addView(t, wrap(0, 5, 0, 0));
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (actionLabel != null && !actionLabel.isEmpty() && action != null) {
            TextView a = tv(actionLabel + "  →", 13.5f, palette.primary, Ui.TF_MEDIUM);
            a.setPadding(dp(10), dp(10), dp(6), dp(10));
            a.setBackground(Ui.rippleRound(Ui.round(this, Color.TRANSPARENT, 999), Ui.withAlpha(palette.primary, 0x22), this, 999));
            a.setClickable(true);
            a.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { action.run(); }
            });
            row.addView(a, wrap(0, 12, 0, 0));
        }
        return row;
    }

    private void addSection(LinearLayout section, int topMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topMarginDp);
        body.addView(section, lp);
        addEntrance(section, 390L + sectionIndex * 65L);
        sectionIndex++;
    }

    private LinearLayout newSection() {
        LinearLayout s = Ui.column(this);
        return s;
    }

    private LinearLayout newCard() {
        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.cardBg(this, palette));
        card.setPadding(dp(18), dp(18), dp(18), dp(16));
        return card;
    }

    private void addDivider(LinearLayout parent, int topDp, int bottomDp) {
        View line = new View(this);
        line.setBackgroundColor(0x18FFFFFF);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.6f)));
        lp.topMargin = dp(topDp);
        lp.bottomMargin = dp(bottomDp);
        parent.addView(line, lp);
    }

    // ---------------------------------------------------------------------------------------------
    // Local time
    // ---------------------------------------------------------------------------------------------

    private void buildLocalTimeSection(final PlaceData d) {
        LinearLayout sec = newSection();
        sec.addView(buildSectionHeader("LOCAL TIME", "此刻，当地", null, null));

        LinearLayout card = newCard();
        LinearLayout topRow = Ui.row(this);
        topRow.setGravity(Gravity.TOP);

        LinearLayout timeCol = Ui.column(this);
        TextView cap = tv("当地时间", 12f, Ui.ON_SURFACE_VARIANT, Ui.TF_REGULAR);
        Ui.setIcon(cap, R.drawable.ic_schedule, palette.primary, 14);
        timeCol.addView(cap);

        LinearLayout timeLine = Ui.row(this);
        timeLine.setGravity(Gravity.BOTTOM);
        timeMain = Ui.number(this, "--:--", 40f, Ui.ON_SURFACE, Ui.TF_LIGHT);
        timeMain.setLetterSpacing(-0.02f);
        timeSeconds = Ui.number(this, ":--", 17f, Ui.ON_SURFACE_2, Ui.TF_REGULAR);
        timeSeconds.setPadding(0, 0, 0, dp(6));
        timeLine.addView(timeMain);
        timeLine.addView(timeSeconds);
        timeCol.addView(timeLine, wrap(0, 8, 0, 0));

        timeDate = tv("", 13f, Ui.ON_SURFACE_VARIANT, Ui.TF_REGULAR);
        timeCol.addView(timeDate, wrap(0, 5, 0, 0));
        topRow.addView(timeCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout rightCol = Ui.column(this);
        rightCol.setGravity(Gravity.END);
        timeZoneChip = Ui.number(this, "UTC+00:00", 12f, palette.onPrimaryContainer, Ui.TF_MEDIUM);
        timeZoneChip.setPadding(dp(11), dp(6), dp(11), dp(6));
        timeZoneChip.setBackground(Ui.pill(this, Ui.withAlpha(palette.primaryContainer, 0xE6)));
        rightCol.addView(timeZoneChip);
        timeZoneId = tv("", 10.5f, Ui.ON_SURFACE_3, Ui.TF_REGULAR);
        timeZoneId.setMaxWidth(dp(118));
        timeZoneId.setLineSpacing(dp(2), 1f);
        timeZoneId.setGravity(Gravity.END);
        rightCol.addView(timeZoneId, wrap(0, 8, 0, 0));
        topRow.addView(rightCol, wrap(8, 10, 0, 0));
        card.addView(topRow);

        dayArc = new DayArcView(this);
        dayArc.setPalette(palette);
        card.addView(dayArc, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(92)));
        LinearLayout.LayoutParams dalp = (LinearLayout.LayoutParams) dayArc.getLayoutParams();
        dalp.topMargin = dp(8);

        LinearLayout bottomRow = Ui.row(this);
        LinearLayout dayChip = Ui.row(this);
        dayStatusIcon = iconView(R.drawable.ic_wb_sunny, palette.tertiary, 15);
        dayChip.addView(dayStatusIcon);
        dayStatusText = tv("", 12f, Ui.ON_SURFACE_VARIANT, Ui.TF_MEDIUM);
        dayStatusText.setPadding(dp(6), 0, 0, 0);
        dayChip.addView(dayStatusText);
        bottomRow.addView(dayChip, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        timeDiffText = tv("", 11.5f, Ui.ON_SURFACE_3, Ui.TF_REGULAR);
        bottomRow.addView(timeDiffText);
        LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brlp.topMargin = dp(2);
        card.addView(bottomRow, brlp);

        sec.addView(card, match(0, 14, 0, 0));
        addSection(sec, 18);
    }

    // ---------------------------------------------------------------------------------------------
    // Basics: coordinate tile, network tile, fact grid
    // ---------------------------------------------------------------------------------------------

    private void buildBasicsSection(final PlaceData d) {
        LinearLayout sec = newSection();
        sec.addView(buildSectionHeader("BASICS", "基础信息", null, null));

        EqualHeightRow tileRow = new EqualHeightRow(this);
        tileRow.setGravity(Gravity.TOP);
        View coord = buildCoordTile(d);
        View net = buildNetworkTile(d);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nlp.leftMargin = dp(12);
        tileRow.addView(coord, clp);
        tileRow.addView(net, nlp);

        sec.addView(tileRow, match(0, 14, 0, 0));
        sec.addView(buildBasicFactsCard(d), match(0, 12, 0, 0));
        addSection(sec, 26);
    }

    private View buildCoordTile(final PlaceData d) {
        final FrameLayout tile = new FrameLayout(this);
        GradientDrawable bg = Ui.gradientRoundStroke(this,
                new int[]{Ui.mix(Ui.SURFACE_HIGH, palette.primaryContainer, 0.28f), 0xFF111925},
                GradientDrawable.Orientation.TL_BR, 24, 0x26FFFFFF, 1);
        tile.setBackground(Ui.rippleRound(bg, 0x2AFFFFFF, this, 24));
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setMinimumHeight(dp(158));

        LinearLayout content = Ui.column(this);
        content.setPadding(dp(14), dp(13), dp(14), dp(12));
        LinearLayout labelRow = Ui.row(this);
        labelRow.addView(iconView(R.drawable.ic_my_location, palette.primary, 14));
        TextView lab = tv("网络坐标", 11.5f, Ui.ON_SURFACE_VARIANT, Ui.TF_MEDIUM);
        lab.setPadding(dp(5), 0, 0, 0);
        labelRow.addView(lab);
        content.addView(labelRow);
        content.addView(new View(this), new LinearLayout.LayoutParams(1, dp(14)));

        TextView lat = Ui.number(this, d.hasCoords ? Format.latShort(d.lat) : "—", 21f, Ui.ON_SURFACE, Ui.TF_MEDIUM);
        lat.setSingleLine(true);
        lat.setAutoSizeTextTypeUniformWithConfiguration(14, 21, 1, TypedValue.COMPLEX_UNIT_SP);
        TextView lon = Ui.number(this, d.hasCoords ? Format.lonShort(d.lon) : "", 21f, Ui.ON_SURFACE, Ui.TF_MEDIUM);
        lon.setSingleLine(true);
        lon.setAutoSizeTextTypeUniformWithConfiguration(14, 21, 1, TypedValue.COMPLEX_UNIT_SP);
        content.addView(lat, match(0, 2, 0, 0));
        content.addView(lon, match(0, 0, 0, 0));

        TextView foot = tv("IP 城市级估算 · 点按复制", 10.5f, Ui.ON_SURFACE_3, Ui.TF_REGULAR);
        foot.setLineSpacing(dp(2), 1f);
        content.addView(foot, match(0, 9, 0, 0));

        tile.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        CompassView compass = new CompassView(this);
        compass.setPalette(palette);
        FrameLayout.LayoutParams colp = new FrameLayout.LayoutParams(dp(58), dp(58), Gravity.END | Gravity.TOP);
        colp.topMargin = dp(8);
        colp.rightMargin = dp(8);
        tile.addView(compass, colp);

        final String coordText = d.hasCoords ? String.format(Locale.US, "%.6f, %.6f", d.lat, d.lon) : "";
        tile.setContentDescription("网络坐标 " + (d.hasCoords ? Format.coord(d.lat, d.lon) : "未知") + "，点按复制");
        tile.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                copyText("经纬度", coordText);
            }
        });
        Ui.addPressScale(tile, 0.97f);
        return tile;
    }

    private View buildNetworkTile(final PlaceData d) {
        final LinearLayout tile = Ui.column(this);
        GradientDrawable bg = Ui.gradientRoundStroke(this,
                new int[]{Ui.mix(Ui.SURFACE_HIGH, palette.primaryContainer, 0.22f), 0xFF111925},
                GradientDrawable.Orientation.TL_BR, 24, 0x26FFFFFF, 1);
        tile.setBackground(Ui.rippleRound(bg, 0x2AFFFFFF, this, 24));
        tile.setPadding(dp(14), dp(13), dp(14), dp(12));
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setMinimumHeight(dp(158));

        LinearLayout labelRow = Ui.row(this);
        labelRow.addView(iconView(R.drawable.ic_cell_tower, palette.primary, 14));
        TextView lab = tv("网络归属", 11.5f, Ui.ON_SURFACE_VARIANT, Ui.TF_MEDIUM);
        lab.setPadding(dp(5), 0, 0, 0);
        labelRow.addView(lab);
        tile.addView(labelRow);

        String isp = !d.isp.trim().isEmpty() ? d.isp : (!d.org.trim().isEmpty() ? d.org : "");
        if (isp.isEmpty()) isp = d.countryName().isEmpty() ? "未知网络" : d.countryName() + "网络";
        TextView ispTv = tv(isp, 16.5f, Ui.ON_SURFACE, Ui.TF_MEDIUM);
        ispTv.setLineSpacing(dp(2), 1f);
        tile.addView(ispTv, match(0, 10, 0, 0));

        tile.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));

        LinearLayout bottomRow = Ui.row(this);
        String asnText = d.asn == null || d.asn.trim().isEmpty() ? "AS —" : "AS" + d.asn.trim();
        TextView asn = Ui.number(this, asnText, 11f, palette.primary, Ui.TF_MEDIUM);
        asn.setPadding(dp(8), dp(4), dp(8), dp(4));
        asn.setBackground(Ui.pill(this, Ui.withAlpha(palette.primary, 0x1F)));
        bottomRow.addView(asn);
        bottomRow.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        SignalBarsView bars = new SignalBarsView(this);
        bars.setPalette(palette);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(42), dp(26));
        blp.leftMargin = dp(6);
        bottomRow.addView(bars, blp);
        tile.addView(bottomRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView foot = tv("公网出口 · 点按复制", 10.5f, Ui.ON_SURFACE_3, Ui.TF_REGULAR);
        foot.setLineSpacing(dp(2), 1f);
        tile.addView(foot, match(0, 7, 0, 0));

        final String copy = "IP: " + d.ip + "\n运营商: " + isp + "\n" + asnText
                + (d.timezoneId.isEmpty() ? "" : "\n时区: " + d.timezoneId);
        tile.setContentDescription("网络归属 " + isp + " " + asnText + "，点按复制");
        tile.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                copyText("网络信息", copy);
            }
        });
        Ui.addPressScale(tile, 0.97f);
        return tile;
    }

    private LinearLayout buildBasicFactsCard(PlaceData d) {
        List<Fact> facts = new ArrayList<>();
        facts.add(new Fact("国家 / 地区", safe(d.countryName(), "—")));
        facts.add(new Fact("省 / 州", safe(d.region, "—")));
        facts.add(new Fact("城市", safe(d.city, "—")));
        facts.add(new Fact("大洲", safe(d.continentName(), "—")));
        int off = d.zone().getRules().getOffset(Instant.now()).getTotalSeconds();
        facts.add(new Fact("时区", Format.utcOffset(off)));
        facts.add(new Fact("邮政编码", safe(d.postal, "—")));
        facts.add(new Fact("国际区号", safe(d.callingCodeLine(), "—")));
        String iso = d.countryInfo != null && !d.countryInfo.iso3.isEmpty() ? d.countryInfo.iso3 : d.countryCode;
        facts.add(new Fact(d.countryCodeLabel(), safe(iso, "—")));

        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.cardBg(this, palette));
        card.setPadding(dp(10), dp(10), dp(10), dp(10));
        addFactGrid(card, facts, false, 0);
        return card;
    }

    private String safe(String s, String fallback) {
        return s == null || s.trim().isEmpty() ? fallback : s.trim();
    }

    // ---------------------------------------------------------------------------------------------
    // Fact grid
    // ---------------------------------------------------------------------------------------------

    private void addFactGrid(LinearLayout parent, List<Fact> facts, boolean twoLineValues, int topMarginDp) {
        if (facts == null || facts.isEmpty()) return;
        for (int i = 0; i < facts.size(); i += 2) {
            EqualHeightRow row = new EqualHeightRow(this);
            row.setGravity(Gravity.TOP);
            row.addView(factTile(facts.get(i), twoLineValues), new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (i + 1 < facts.size()) {
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                rlp.leftMargin = dp(8);
                row.addView(factTile(facts.get(i + 1), twoLineValues), rlp);
            } else {
                View pad = new View(this);
                LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, 1, 1f);
                plp.leftMargin = dp(8);
                row.addView(pad, plp);
            }
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = i == 0 ? dp(topMarginDp) : dp(8);
            parent.addView(row, rlp);
        }
    }

    private LinearLayout factTile(Fact fact, boolean twoLine) {
        LinearLayout tile = Ui.column(this);
        tile.setBackground(Ui.roundStroke(this, 0x14FFFFFF, 0x20FFFFFF, 18, 1));
        tile.setPadding(dp(12), dp(10), dp(12), dp(11));
        TextView label = tv(fact.label, 11f, Ui.ON_SURFACE_3, Ui.TF_REGULAR);
        label.setLineSpacing(dp(2), 1f);
        tile.addView(label);
        TextView value = tv(fact.value, 14.5f, Ui.ON_SURFACE, Ui.TF_MEDIUM);
        value.setLineSpacing(dp(2), 1f);
        tile.addView(value, match(0, 5, 0, 0));
        return tile;
    }

    // ---------------------------------------------------------------------------------------------
    // Encyclopedia
    // ---------------------------------------------------------------------------------------------

    private void buildWikiSection(final PlaceData d) {
        final WikiPage main = d.mainPage();
        String kicker = "ENCYCLOPEDIA";
        String title = "地方速览";
        if (main != null) {
            if ("city".equals(main.role)) title = "城市百科";
            else if ("region".equals(main.role)) title = "省域百科";
            else if ("country".equals(main.role)) title = d.countryWikiLabel();
            else title = "地方百科";
        }
        LinearLayout sec = newSection();
        sec.addView(buildSectionHeader(kicker, title, null, null));

        final LinearLayout card = Ui.column(this);
        card.setBackground(Ui.cardBg(this, palette));
        card.setClipToOutline(true);
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(28));
            }
        });

        // Cover.
        final FrameLayout cover = new FrameLayout(this);
        cover.setBackgroundColor(0xFF111A27);
        CoverPlaceholderView placeholder = new CoverPlaceholderView(this);
        placeholder.setPalette(palette);
        placeholder.setLabel(main != null ? main.title : d.heroCity());
        cover.addView(placeholder, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (main != null && main.imageUrl != null && main.imageUrl.startsWith("https://")) {
            ImageView image = new ImageView(this);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setVisibility(View.GONE);
            image.setContentDescription((main.title.isEmpty() ? "地方" : main.title) + " 图片");
            cover.addView(image, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            final ShimmerView shimmer = new ShimmerView(this);
            cover.addView(shimmer, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            int width = getResources().getDisplayMetrics().widthPixels;
            RemoteImageLoader.get(this).load(main.imageUrl, width, image, new RemoteImageLoader.Callback() {
                @Override public void onResult(boolean success) {
                    if (isFinishing() || isDestroyed()) return;
                    shimmer.animate().alpha(0f).setDuration(240L).withEndAction(new Runnable() {
                        @Override public void run() {
                            shimmer.setVisibility(View.GONE);
                        }
                    }).start();
                }
            });
        }

        View scrim = new View(this);
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0xFA0D131D, 0xCC0D131D, 0x000D131D}));
        FrameLayout.LayoutParams sclp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(136));
        sclp.gravity = Gravity.BOTTOM;
        cover.addView(scrim, sclp);

        LinearLayout overlay = Ui.column(this);
        overlay.setGravity(Gravity.BOTTOM);
        overlay.setPadding(dp(16), dp(12), dp(16), dp(13));
        TextView badge = tv(main != null ? main.providerOr() + " · 摘录" : "离线地方档案", 10f, Ui.ON_SURFACE, Ui.TF_MEDIUM);
        badge.setLetterSpacing(0.08f);
        badge.setPadding(dp(9), dp(4), dp(9), dp(4));
        badge.setBackground(Ui.pill(this, 0xCC121A26));
        LinearLayout.LayoutParams blp = wrap(0, 0, 0, 0);
        overlay.addView(badge, blp);
        String pageTitle = main != null ? main.title : d.heroCity();
        if (pageTitle == null || pageTitle.trim().isEmpty()) pageTitle = "地方档案";
        TextView ptitle = tv(pageTitle, 21f, 0xFFFFFFFF, Ui.TF_SERIF_BOLD);
        ptitle.setLineSpacing(dp(2), 1f);
        overlay.addView(ptitle, wrap(0, 8, 0, 0));
        String pdesc = main != null ? main.desc : d.heroOverline();
        if (pdesc != null && !pdesc.trim().isEmpty()) {
            TextView dsc = tv(pdesc, 12.5f, 0xCCFFFFFF, Ui.TF_REGULAR);
            dsc.setLineSpacing(dp(2), 1f);
            overlay.addView(dsc, wrap(0, 5, 0, 0));
        }
        cover.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        card.addView(cover, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(196)));

        LinearLayout content = Ui.column(this);
        content.setPadding(dp(18), dp(16), dp(18), dp(16));
        List<Fact> facts;
        if (main != null) {
            List<WikiSection> sections = main.sections;
            if (sections == null || sections.isEmpty()) {
                sections = new ArrayList<>();
                String fallbackBody = main.abstractText;
                if (fallbackBody == null || fallbackBody.trim().isEmpty()) fallbackBody = main.desc;
                if (fallbackBody == null || fallbackBody.trim().isEmpty()) fallbackBody = d.autoSummary();
                sections.add(new WikiSection("", fallbackBody));
            }
            // Long excerpts live in a capped, scrollable column instead of being ellipsized.
            final LinearLayout preview = Ui.column(this);
            for (int i = 0; i < sections.size(); i++) {
                WikiSection section = sections.get(i);
                if (section.heading != null && !section.heading.isEmpty()) {
                    TextView h = tv(section.heading, i == 0 ? 14.5f : 13.5f, palette.primary, Ui.TF_MEDIUM);
                    preview.addView(h, wrap(0, i == 0 ? 0 : 13, 0, 0));
                    TextView b = Ui.bodyText(this, section.body, i == 0 ? 15.2f : 14.4f,
                            i == 0 ? Ui.ON_SURFACE : Ui.ON_SURFACE_2, true);
                    preview.addView(b, match(0, 6, 0, 0));
                } else {
                    TextView b = Ui.bodyText(this, section.body, i == 0 ? 15.2f : 14.4f,
                            i == 0 ? Ui.ON_SURFACE : Ui.ON_SURFACE_2, true);
                    preview.addView(b, match(0, i == 0 ? 0 : 12, 0, 0));
                }
            }
            final CappedScrollView previewScroll = new CappedScrollView(this);
            previewScroll.setMaxHeight(dp(336));
            previewScroll.setFillViewport(false);
            previewScroll.setVerticalScrollBarEnabled(false);
            previewScroll.setVerticalFadingEdgeEnabled(true);
            previewScroll.setFadingEdgeLength(dp(28));
            previewScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
            previewScroll.setClipToPadding(false);
            previewScroll.addView(preview, new ScrollView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            content.addView(previewScroll, match(0, 0, 0, 0));
            final TextView scrollHint = tv("↓ 摘要较长，可在框内上下滑动查看", 11f, Ui.ON_SURFACE_3, Ui.TF_REGULAR);
            scrollHint.setVisibility(View.GONE);
            content.addView(scrollHint, match(0, 8, 0, 0));
            previewScroll.post(new Runnable() {
                @Override public void run() {
                    if (!isDestroyed() && preview.getHeight() > previewScroll.getHeight() + dp(2)) {
                        scrollHint.setVisibility(View.VISIBLE);
                    }
                }
            });
            facts = pickWikiFacts(main, 6);
            if (!facts.isEmpty()) {
                addDivider(content, 15, 12);
                LinearLayout factsHead = Ui.row(this);
                factsHead.addView(iconView(R.drawable.ic_article, palette.primary, 14));
                TextView fh = tv("基础档案", 12.5f, Ui.ON_SURFACE_VARIANT, Ui.TF_MEDIUM);
                fh.setPadding(dp(6), 0, 0, 0);
                factsHead.addView(fh);
                content.addView(factsHead, wrap(0, 0, 0, 0));
                addFactGrid(content, facts, true, 10);
            }
            addDivider(content, 15, 0);

            final String sourceUrl = main.sourceUrl;
            final String pageTitleForShare = main.title;
            LinearLayout actions = Ui.row(this);
            TextView read = Ui.button(this, "阅读完整百科", R.drawable.ic_auto_stories, true, palette,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { openArticle(); }
                    });
            actions.addView(read, new LinearLayout.LayoutParams(0, dp(52), 1f));
            Ui.setIcon(read, R.drawable.ic_auto_stories, palette.onPrimary, 19);
            TextView source = Ui.button(this, "原文", R.drawable.ic_open_in_new, false, palette,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { openUrl(sourceUrl); }
                    }, true);
            LinearLayout.LayoutParams srclp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(52));
            srclp.leftMargin = dp(10);
            actions.addView(source, srclp);
            content.addView(actions, match(0, 14, 0, 0));

            TextView note = tv("百科摘录与图片来自" + main.providerOr() + "，完整内容请查看原文。", 11.5f, Ui.ON_SURFACE_3, Ui.TF_REGULAR);
            note.setLineSpacing(dp(2), 1f);
            content.addView(note, match(0, 10, 0, 0));
        } else {
            TextView intro = Ui.bodyText(this, d.autoSummary(), 15.2f, Ui.ON_SURFACE, true);
            content.addView(intro, match(0, 0, 0, 0));

            List<Fact> offline = new ArrayList<>();
            if (d.countryInfo != null) {
                CountryInfo c = d.countryInfo;
                String capRole = d.capitalRoleLabel();
                if (!capRole.isEmpty() && !d.capitalName().isEmpty()) offline.add(new Fact(capRole, d.capitalName()));
                if (!c.currency.isEmpty()) offline.add(new Fact("货币", c.currency + (c.currencyCode.isEmpty() ? "" : " · " + c.currencyCode)));
                if (!c.languages.isEmpty()) offline.add(new Fact("语言", d.languagesLine(2)));
                if (c.hasPopulation) offline.add(new Fact("人口", Format.num(c.population)));
                if (c.hasArea) offline.add(new Fact("面积", Format.area(c.area)));
                if (!c.callingCode.isEmpty()) offline.add(new Fact("国际区号", c.callingCode));
            }
            if (!offline.isEmpty()) {
                addDivider(content, 15, 12);
                LinearLayout factsHead = Ui.row(this);
                factsHead.addView(iconView(R.drawable.ic_article, palette.primary, 14));
                TextView fh = tv("离线基础档案", 12.5f, Ui.ON_SURFACE_VARIANT, Ui.TF_MEDIUM);
                fh.setPadding(dp(6), 0, 0, 0);
                factsHead.addView(fh);
                content.addView(factsHead);
                addFactGrid(content, offline, true, 10);
            }
            addDivider(content, 15, 0);
            TextView read = Ui.button(this, "查看离线地方志", R.drawable.ic_auto_stories, true, palette,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { openArticle(); }
                    });
            content.addView(read, match(0, 14, 0, 0));
            Ui.setIcon(read, R.drawable.ic_auto_stories, palette.onPrimary, 19);
            TextView note = tv("当前网络未能取得百科摘录，以上为内置资料整理。", 11.5f, Ui.ON_SURFACE_3, Ui.TF_REGULAR);
            content.addView(note, match(0, 10, 0, 0));
        }

        card.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sec.addView(card, match(0, 14, 0, 0));
        addSection(sec, 26);
    }

    private List<Fact> pickWikiFacts(WikiPage page, int limit) {
        Map<String, Fact> out = new LinkedHashMap<>();
        for (String label : WIKI_PRIORITY) {
            if (out.size() >= limit) break;
            Fact f = page.findFact(label);
            if (f == null) continue;
            putPretty(out, f);
        }
        if (out.size() < limit) {
            for (Fact f : page.uniqueFacts()) {
                if (out.size() >= limit) break;
                if (f.label.equals("中文名") || f.label.equals("外文名") || f.label.equals("简称")) continue;
                putPretty(out, f);
            }
        }
        return new ArrayList<>(out.values());
    }

    private void putPretty(Map<String, Fact> out, Fact f) {
        String label = data != null ? data.prettyLabelFor(f.label) : Format.prettyLabel(f.label);
        if (out.containsKey(label)) return;
        String value = f.value == null ? "" : f.value.trim();
        if (value.isEmpty()) return;
        out.put(label, new Fact(label, value));
    }

    // ---------------------------------------------------------------------------------------------
    // Country overview
    // ---------------------------------------------------------------------------------------------

    private void buildCountrySection(final PlaceData d) {
        LinearLayout sec = newSection();
        sec.addView(buildSectionHeader("COUNTRY FILE", d.countrySectionLabel(), null, null));
        LinearLayout card = newCard();

        LinearLayout header = Ui.row(this);
        header.setGravity(Gravity.TOP);
        TextView flag = tv(d.flag().isEmpty() ? "◎" : d.flag(), 21f, Ui.ON_SURFACE, Ui.TF_REGULAR);
        flag.setGravity(Gravity.CENTER);
        flag.setIncludeFontPadding(false);
        flag.setBackground(Ui.circleStroke(Ui.withAlpha(palette.primaryContainer, 0xCC),
                Ui.withAlpha(palette.primary, 0x44), 1, this));
        header.addView(flag, new LinearLayout.LayoutParams(dp(46), dp(46)));
        LinearLayout ht = Ui.column(this);
        ht.setPadding(dp(11), 0, 0, 0);
        String cname = safe(d.countryName(), "未知国家或地区");
        TextView name = tv(cname, 21f, Ui.ON_SURFACE, Ui.TF_BOLD);
        name.setLineSpacing(dp(2), 1f);
        ht.addView(name);
        List<String> metaParts = new ArrayList<>();
        if (!d.continentName().isEmpty()) metaParts.add(d.continentName());
        if (d.countryInfo != null && !d.countryInfo.subregion.isEmpty()) metaParts.add(d.countryInfo.subregion);
        String capName = d.capitalName();
        String capRole = d.capitalRoleLabel();
        if (!capRole.isEmpty() && !capName.isEmpty()) metaParts.add(capRole + " " + capName);
        StringBuilder meta = new StringBuilder();
        for (int i = 0; i < metaParts.size(); i++) {
            if (i > 0) meta.append(" · ");
            meta.append(metaParts.get(i));
        }
        TextView metaTv = tv(meta.length() == 0 ? "国家与地区档案" : meta.toString(), 12.5f, Ui.ON_SURFACE_VARIANT, Ui.TF_REGULAR);
        metaTv.setLineSpacing(dp(2), 1f);
        ht.addView(metaTv, wrap(0, 6, 0, 0));
        header.addView(ht, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(header);

        // Excerpt: Baike country lemma when available, otherwise an offline blurb.
        WikiPage cp = d.countryPage;
        String excerpt = "";
        if (cp != null) {
            excerpt = cp.abstractText != null ? cp.abstractText.trim() : "";
            if (excerpt.isEmpty()) excerpt = cp.plainText();
        }
        if (excerpt.isEmpty()) excerpt = offlineCountryBlurb(d);
        if (!excerpt.isEmpty()) {
            TextView ex = Ui.bodyText(this, excerpt, 14.5f, Ui.ON_SURFACE_2, true);
            card.addView(ex, match(0, 14, 0, 0));
        }
        if (cp != null) {
            TextView more = tv((d.isSpecialRegion() ? "展开地区志  →" : "展开国家志  →"), 13f, palette.primary, Ui.TF_MEDIUM);
            more.setPadding(dp(8), dp(8), dp(8), dp(8));
            more.setBackground(Ui.rippleRound(Ui.round(this, Color.TRANSPARENT, 999),
                    Ui.withAlpha(palette.primary, 0x22), this, 999));
            more.setClickable(true);
            more.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { openArticle(); }
            });
            LinearLayout.LayoutParams mlp = wrap(0, 6, 0, 0);
            card.addView(more, mlp);
        }

        // Live counters from the offline dataset.
        CountryInfo ci = d.countryInfo;
        if (ci != null && (ci.hasPopulation || ci.hasArea)) {
            EqualHeightRow metrics = new EqualHeightRow(this);
            metrics.setGravity(Gravity.TOP);
            long counterDelay = 390L + sectionIndex * 65L + 600L;
            if (ci.hasPopulation) {
                LinearLayout tile = buildMetricTile(d.populationLabel(), R.drawable.ic_groups,
                        entranceRequested ? "0" : Format.num(ci.population),
                        (ci.populationYear > 0 ? ci.populationYear + " 年" : "最新数据") + " · 世界银行",
                        ci.population, true, counterDelay, entranceRequested);
                metrics.addView(tile, new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            if (ci.hasArea) {
                LinearLayout tile = buildMetricTile(d.areaLabel(), R.drawable.ic_straighten,
                        entranceRequested ? "0" : Format.area(ci.area),
                        "公开" + d.areaLabel() + "资料",
                        ci.area, false, counterDelay + 90L, entranceRequested);
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (ci.hasPopulation) tlp.leftMargin = dp(10);
                metrics.addView(tile, tlp);
            }
            card.addView(metrics, match(0, 14, 0, 0));
        }

        List<Fact> facts = new ArrayList<>();
        String factCapRole = d.capitalRoleLabel();
        if (!factCapRole.isEmpty() && !d.capitalName().isEmpty()) facts.add(new Fact(factCapRole, d.capitalName()));
        String langs = d.languagesLine(3);
        if (!langs.isEmpty()) facts.add(new Fact("官方语言", langs));
        if (!d.currencyLine().isEmpty()) facts.add(new Fact("货币", d.currencyLine()));
        if (!d.callingCodeLine().isEmpty()) facts.add(new Fact("国际区号", d.callingCodeLine()));
        if (!facts.isEmpty()) {
            addDivider(card, 15, 12);
            addFactGrid(card, facts, true, 0);
        }

        sec.addView(card, match(0, 14, 0, 0));
        addSection(sec, 26);
    }

    private LinearLayout buildMetricTile(String label, int iconRes, String valueText, String caption,
                                         double value, boolean population, long delay, boolean animate) {
        LinearLayout tile = Ui.column(this);
        tile.setBackground(Ui.roundStroke(this, 0xFF1A2434, 0x20FFFFFF, 20, 1));
        tile.setPadding(dp(13), dp(11), dp(13), dp(11));
        LinearLayout labelRow = Ui.row(this);
        labelRow.addView(iconView(iconRes, palette.primary, 14));
        TextView lab = tv(label, 11.5f, Ui.ON_SURFACE_VARIANT, Ui.TF_MEDIUM);
        lab.setPadding(dp(5), 0, 0, 0);
        labelRow.addView(lab);
        tile.addView(labelRow);
        tile.addView(new View(this), new LinearLayout.LayoutParams(1, dp(8), 1f));
        TextView val = Ui.number(this, valueText, 22f, Ui.ON_SURFACE, Ui.TF_MEDIUM);
        val.setSingleLine(true);
        val.setAutoSizeTextTypeUniformWithConfiguration(15, 22, 1, TypedValue.COMPLEX_UNIT_SP);
        tile.addView(val, match(0, 5, 0, 0));
        TextView cap = tv(caption, 10.5f, Ui.ON_SURFACE_3, Ui.TF_REGULAR);
        cap.setLineSpacing(dp(2), 1f);
        tile.addView(cap, wrap(0, 3, 0, 0));
        if (animate) counters.add(new CounterSpec(val, value, population, delay));
        return tile;
    }

    private String offlineCountryBlurb(PlaceData d) {
        CountryInfo ci = d.countryInfo;
        StringBuilder sb = new StringBuilder();
        String name = d.countryName();
        if (!name.isEmpty()) sb.append(name);
        String cont = d.continentName();
        if (!cont.isEmpty()) sb.append("位于").append(cont).append("。");
        else if (sb.length() > 0) sb.append("。");
        if (ci != null) {
            String capPhrase = d.countryBlurbCapital();
            if (!capPhrase.isEmpty()) sb.append(capPhrase).append("，");
            String langs = d.languagesLine(2);
            if (!langs.isEmpty()) sb.append("主要语言包括").append(langs).append("，");
            if (!ci.currency.isEmpty()) sb.append("货币为").append(ci.currency).append("。");
        }
        if (ci != null && ci.hasPopulation) {
            sb.append("人口约").append(Format.num(ci.population));
            if (ci.populationYear > 0) sb.append("（").append(ci.populationYear).append("年）");
            sb.append("，");
        }
        if (ci != null && ci.hasArea) sb.append(d.countryBlurbAreaLabel()).append("约").append(Format.area(ci.area)).append("。");
        if (sb.length() == 0) return d.autoSummary();
        String s = sb.toString();
        while (s.endsWith("，") || s.endsWith("、")) s = s.substring(0, s.length() - 1);
        if (!s.endsWith("。")) s += "。";
        return s;
    }

    // ---------------------------------------------------------------------------------------------
    // Footer + sources
    // ---------------------------------------------------------------------------------------------

    private void buildFooterSection(final PlaceData d) {
        LinearLayout sec = newSection();
        TextView again = Ui.button(this, "重新探测我的 IP", R.drawable.ic_radar, false, palette,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { manualRefresh(); }
                });
        sec.addView(again, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));

        HorizontalScrollView linksScroll = new HorizontalScrollView(this);
        linksScroll.setHorizontalScrollBarEnabled(false);
        linksScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        linksScroll.setClipToPadding(false);
        LinearLayout links = Ui.row(this);
        links.setPadding(0, 0, 0, 0);
        addSourceLink(links, "ipwho.is", "https://ipwho.is/");
        addSourceLink(links, "ipinfo.io", "https://ipinfo.io/");
        addSourceLink(links, "百度百科", "https://baike.baidu.com/");
        addSourceLink(links, "维基百科", "https://zh.wikipedia.org/");
        addSourceLink(links, "世界银行", "https://data.worldbank.org/");
        linksScroll.addView(links, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams linkLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        linkLp.topMargin = dp(14);
        sec.addView(linksScroll, linkLp);

        addFooterLine(sec, "IP 归属地由 ipwho.is 提供，ipinfo.io、ip.sb 与 pconline 作为备用来源。", 8);
        addFooterLine(sec, "百科摘录与图片来自百度百科或维基百科（按当前网络可达性自动选择），版权归原作者所有；完整内容请前往原文。", 6);
        addFooterLine(sec, "国家与地区离线资料来自 mledoze/countries、CLDR 中文列表和世界银行公开数据。", 6);
        addFooterLine(sec, "位置由公网 IP 推断，可能与实际位置存在偏差；不使用设备定位权限，不采集个人身份信息。", 6);

        LinearLayout themeRow = Ui.row(this);
        themeRow.setPadding(0, 14, 0, 0);
        themeRow.addView(colorDot(palette.primary));
        themeRow.addView(colorDot(palette.tertiary));
        themeRow.addView(colorDot(palette.secondary));
        TextView themeNote = tv("地域主题 · " + palette.continentLabel + " / " + palette.name,
                11.5f, Ui.ON_SURFACE_3, Ui.TF_REGULAR);
        themeNote.setPadding(dp(8), 0, 0, 0);
        themeRow.addView(themeNote);
        sec.addView(themeRow);

        TextView version = tv("经纬志 1.0.1  ·  Material 3 风格界面", 11f, Ui.ON_SURFACE_3, Ui.TF_REGULAR);
        sec.addView(version, wrap(0, 10, 0, 0));

        addSection(sec, 30);
    }

    private View colorDot(int color) {
        View v = new View(this);
        v.setBackground(Ui.circle(color));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(6), dp(6));
        lp.rightMargin = dp(4);
        v.setLayoutParams(lp);
        return v;
    }

    private void addSourceLink(LinearLayout row, final String label, final String url) {
        TextView b = tv(label, 12f, palette.primary, Ui.TF_MEDIUM);
        b.setPadding(dp(8), dp(7), dp(8), dp(7));
        b.setBackground(Ui.rippleRound(Ui.round(this, 0x14FFFFFF, 999), Ui.withAlpha(palette.primary, 0x22), this, 999));
        b.setClickable(true);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openUrl(url); }
        });
        row.addView(b, wrap(0, 0, 2, 0));
    }

    private void addFooterLine(LinearLayout parent, String text, int topDp) {
        TextView t = tv(text, 11.5f, Ui.ON_SURFACE_3, Ui.TF_REGULAR);
        t.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topDp);
        parent.addView(t, lp);
    }

    // ---------------------------------------------------------------------------------------------
    // Data signature & small helpers
    // ---------------------------------------------------------------------------------------------

    private String signature(PlaceData d) {
        StringBuilder sb = new StringBuilder();
        sb.append(d.ip).append('|').append(d.city).append('|').append(d.region).append('|')
                .append(d.country).append('|').append(d.countryCode).append('|').append(d.continentCode)
                .append('|').append(d.timezoneId).append('|').append(d.postal).append('|')
                .append(d.callingCode).append('|').append(d.lat).append(',').append(d.lon).append('|')
                .append(d.asn).append('|').append(d.isp);
        for (WikiPage p : d.pages()) {
            String abs = p.abstractText == null ? "" : p.abstractText;
            sb.append(p.role).append(':').append(p.title).append(':').append(p.desc).append(':')
                    .append(abs.hashCode()).append(':').append(p.imageUrl).append(':')
                    .append(p.facts.size()).append(':').append(p.sourceUrl).append(';');
        }
        if (d.countryInfo != null) {
            CountryInfo c = d.countryInfo;
            sb.append(c.code).append(c.name).append(c.currencyCode).append(c.population).append(c.area);
        }
        return sb.toString();
    }

    // ---------------------------------------------------------------------------------------------
    // Small inner types
    // ---------------------------------------------------------------------------------------------

    private static final class LoadStep {
        final LinearLayout item;
        final TextView badge;
        final TextView label;
        View connector;
        ObjectAnimator pulse;

        LoadStep(LinearLayout item, TextView badge, TextView label) {
            this.item = item;
            this.badge = badge;
            this.label = label;
        }
    }

    private static final class EntranceItem {
        final View view;
        final long delay;

        EntranceItem(View view, long delay) {
            this.view = view;
            this.delay = delay;
        }
    }

    private static final class CounterSpec {
        final TextView view;
        final double value;
        final boolean population;
        final long delay;

        CounterSpec(TextView view, double value, boolean population, long delay) {
            this.view = view;
            this.value = value;
            this.population = population;
            this.delay = delay;
        }
    }
}
