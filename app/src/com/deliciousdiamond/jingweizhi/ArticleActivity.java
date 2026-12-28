package com.deliciousdiamond.jingweizhi;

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
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.TypefaceSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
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
import com.deliciousdiamond.jingweizhi.ui.CoverPlaceholderView;
import com.deliciousdiamond.jingweizhi.ui.EqualHeightRow;
import com.deliciousdiamond.jingweizhi.ui.ObservableScrollView;
import com.deliciousdiamond.jingweizhi.ui.Palette;
import com.deliciousdiamond.jingweizhi.ui.RemoteImageLoader;
import com.deliciousdiamond.jingweizhi.ui.ShimmerView;
import com.deliciousdiamond.jingweizhi.ui.Snackbar;
import com.deliciousdiamond.jingweizhi.ui.Ui;
import com.deliciousdiamond.jingweizhi.util.DebugShot;
import com.deliciousdiamond.jingweizhi.util.Diag;
import com.deliciousdiamond.jingweizhi.util.Format;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The long-form encyclopedia reader with a collapsing cover, reading progress and source links. */
public final class ArticleActivity extends Activity {
    private AtlasRepository repo;
    private PlaceData data;
    private Palette palette = Palette.DEFAULT;
    private Snackbar snackbar;

    private FrameLayout root;
    private ObservableScrollView scrollView;
    private LinearLayout content;
    private LinearLayout body;
    private FrameLayout coverFrame;
    private LinearLayout topBar;
    private TextView collapsedTitle;
    private View progressLine;
    private View coverTopScrim;
    private int topInset = 0;
    private int navInset = 0;

    private final List<View> revealViews = new ArrayList<>();
    private final List<Long> revealDelays = new ArrayList<>();
    private final android.os.Handler debugHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private int[] debugPositions;
    private int debugStep = 0;

    private int dp(float v) {
        return Ui.dp(this, v);
    }

    private TextView tv(CharSequence s, float sizeSp, int color, int face) {
        return Ui.text(this, s, sizeSp, color, face);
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

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.edgeToEdge(this, Ui.BG);
        repo = AtlasRepository.get(this);
        data = repo.current();
        if (data == null) data = repo.loadCache();
        if (data == null) {
            finish();
            return;
        }
        palette = Palette.forContinent(data.continentCode);
        buildUi();
        setContentView(root);
        snackbar = new Snackbar(root);
        snackbar.setPalette(palette);
        setupInsets();
        startRevealAnimations();
        if (Diag.shotsEnabled()) {
            Diag.log("shot", "article capture queued pages=" + data.pages().size());
            debugHandler.postDelayed(debugCaptureRunnable, 2400L);
        }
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
            debugHandler.postDelayed(new Runnable() {
                @Override public void run() {
                    if (isFinishing() || isDestroyed() || scrollView == null) return;
                    DebugShot.capture(ArticleActivity.this, root, "article_" + stepNow);
                    debugStep++;
                    if (debugPositions != null && debugStep < debugPositions.length) {
                        debugHandler.postDelayed(debugCaptureRunnable, 360L);
                    }
                }
            }, 760L);
        }
    };

    @Override public void onBackPressed() {
        super.onBackPressed();
        overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
    }

    @Override protected void onDestroy() {
        debugHandler.removeCallbacksAndMessages(null);
        if (snackbar != null) snackbar.dismissNow();
        super.onDestroy();
    }

    private void setupInsets() {
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                applyInsets(insets.getSystemWindowInsetTop(), insets.getSystemWindowInsetBottom());
                return insets;
            }
        });
        root.requestApplyInsets();
    }

    private void applyInsets(int top, int bottom) {
        topInset = top;
        navInset = bottom;
        if (topBar != null) topBar.setPadding(0, top, 0, 0);
        if (coverFrame != null) {
            ViewGroup.LayoutParams lp = coverFrame.getLayoutParams();
            lp.height = top + dp(320);
            coverFrame.setLayoutParams(lp);
        }
        if (coverTopScrim != null) {
            ViewGroup.LayoutParams lp = coverTopScrim.getLayoutParams();
            if (lp != null) lp.height = top + dp(88);
        }
        if (body != null) body.setPadding(dp(18), dp(4), dp(18), bottom + dp(46));
        if (snackbar != null) snackbar.setBottomInset(bottom);
    }

    // ---------------------------------------------------------------------------------------------
    // Layout construction
    // ---------------------------------------------------------------------------------------------

    private void buildUi() {
        root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);

        scrollView = new ObservableScrollView(this);
        scrollView.setFillViewport(false);
        scrollView.setClipToPadding(false);
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scrollView.setBackgroundColor(Ui.BG);

        content = Ui.column(this);
        content.setBackgroundColor(Ui.BG);

        coverFrame = buildCover();
        content.addView(coverFrame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, topInset + dp(336)));

        body = Ui.column(this);
        body.setPadding(dp(18), dp(4), dp(18), navInset + dp(46));
        buildBody();
        content.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        scrollView.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scrollView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        buildTopBar();
        root.addView(topBar, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        scrollView.setOnScrollListener(new ObservableScrollView.OnScrollListener() {
            @Override public void onScroll(int scrollY) {
                updateScrollUi(scrollY);
            }
        });
        scrollView.post(new Runnable() {
            @Override public void run() {
                updateScrollUi(scrollView.getScrollY());
            }
        });
    }

    private FrameLayout buildCover() {
        final WikiPage main = data.mainPage();
        FrameLayout cover = new FrameLayout(this);
        cover.setBackgroundColor(0xFF101824);

        CoverPlaceholderView placeholder = new CoverPlaceholderView(this);
        placeholder.setPalette(palette);
        placeholder.setLabel(main != null ? main.title : data.heroCity());
        cover.addView(placeholder, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (main != null && main.imageUrl != null && main.imageUrl.startsWith("https://")) {
            ImageView image = new ImageView(this);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setVisibility(View.GONE);
            image.setContentDescription((main.title.isEmpty() ? "地方" : main.title) + " 封面图片");
            cover.addView(image, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            final ShimmerView shimmer = new ShimmerView(this);
            cover.addView(shimmer, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            RemoteImageLoader.get(this).load(main.imageUrl,
                    getResources().getDisplayMetrics().widthPixels, image, new RemoteImageLoader.Callback() {
                        @Override public void onResult(boolean success) {
                            if (isFinishing() || isDestroyed()) return;
                            shimmer.animate().alpha(0f).setDuration(260L).withEndAction(new Runnable() {
                                @Override public void run() { shimmer.setVisibility(View.GONE); }
                            }).start();
                        }
                    });
        }

        // Top scrim for the status bar / floating buttons.
        coverTopScrim = new View(this);
        coverTopScrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xCC0B0F17, 0x770B0F17, 0x000B0F17}));
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, topInset + dp(88));
        tlp.gravity = Gravity.TOP;
        cover.addView(coverTopScrim, tlp);

        // Bottom scrim so the title reads over any photo.
        View bottom = new View(this);
        bottom.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0xFF0B0F17, 0xE60B0F17, 0x990B0F17, 0x000B0F17}));
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(220));
        blp.gravity = Gravity.BOTTOM;
        cover.addView(bottom, blp);

        LinearLayout overlay = Ui.column(this);
        overlay.setPadding(dp(20), dp(20), dp(20), dp(22));
        overlay.setGravity(Gravity.BOTTOM);
        TextView badge = tv(main != null ? main.providerOr() + " · 地方志" : "离线地方档案", 10.5f, Ui.ON_SURFACE, Ui.TF_MEDIUM);
        badge.setLetterSpacing(0.1f);
        badge.setPadding(dp(10), dp(4), dp(10), dp(4));
        badge.setBackground(Ui.pill(this, 0xCC1A2434));
        overlay.addView(badge, wrap(0, 0, 0, 0));

        String title = main != null ? main.title : data.heroCity();
        if (title == null || title.trim().isEmpty()) title = "地方志";
        TextView titleTv = tv(title, 30f, 0xFFFFFFFF, Ui.TF_SERIF_BOLD);
        titleTv.setLineSpacing(dp(1), 1f);
        overlay.addView(titleTv, wrap(0, 10, 0, 0));

        String desc = main != null ? main.desc : data.heroOverline();
        if (desc != null && !desc.trim().isEmpty()) {
            TextView descTv = tv(desc, 13.5f, 0xD9FFFFFF, Ui.TF_REGULAR);
            descTv.setLineSpacing(dp(2), 1f);
            overlay.addView(descTv, wrap(0, 6, 0, 0));
        }
        String flagAndPlace = (data.flag().isEmpty() ? "" : data.flag() + "  ") + data.heroOverline();
        if (!flagAndPlace.trim().isEmpty()) {
            TextView place = tv(flagAndPlace + "  ·  " + data.heroCity(), 12.5f, 0xB8FFFFFF, Ui.TF_REGULAR);
            place.setLineSpacing(dp(2), 1f);
            overlay.addView(place, wrap(0, 10, 0, 0));
        }
        FrameLayout.LayoutParams olp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.gravity = Gravity.BOTTOM;
        cover.addView(overlay, olp);
        addReveal(overlay, 120L);
        return cover;
    }

    private void buildTopBar() {
        topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.VERTICAL);
        topBar.setBackgroundColor(Color.TRANSPARENT);

        LinearLayout row = Ui.row(this);
        row.setPadding(dp(10), 0, dp(12), 0);
        ImageButton back = Ui.glassIconButton(this, R.drawable.ic_arrow_back, "返回", Ui.ON_SURFACE);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onBackPressed(); }
        });
        Ui.addPressScale(back, 0.92f);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(42), dp(42));
        row.addView(back, blp);

        collapsedTitle = tv(coverTitle(), 15f, Ui.ON_SURFACE, Ui.TF_MEDIUM);
        collapsedTitle.setSingleLine(true);
        // Long titles scroll like a ticker instead of ending in an ellipsis.
        collapsedTitle.setEllipsize(TextUtils.TruncateAt.MARQUEE);
        collapsedTitle.setMarqueeRepeatLimit(-1);
        collapsedTitle.setSelected(true);
        collapsedTitle.setAlpha(0f);
        collapsedTitle.setPadding(dp(10), 0, dp(8), 0);
        row.addView(collapsedTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageButton share = Ui.glassIconButton(this, R.drawable.ic_share, "分享", Ui.ON_SURFACE);
        share.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { shareArticle(); }
        });
        Ui.addPressScale(share, 0.92f);
        row.addView(share, new LinearLayout.LayoutParams(dp(42), dp(42)));
        topBar.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));

        progressLine = new View(this);
        progressLine.setBackgroundColor(palette.primary);
        progressLine.setPivotX(0f);
        progressLine.setScaleX(0f);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(2.5f));
        topBar.addView(progressLine, plp);
    }

    private String coverTitle() {
        WikiPage main = data.mainPage();
        String t = main != null ? main.title : data.heroCity();
        return t == null || t.trim().isEmpty() ? "地方志" : t;
    }

    private void buildBody() {
        body.addView(buildChipsRow(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Overview.
        LinearLayout overview = newSection();
        overview.addView(buildHeader("AT A GLANCE", "速览", Ui.TF_MEDIUM, null, null));
        LinearLayout ovCard = newCard();
        TextView auto = Ui.bodyText(this, data.autoSummary(), 15.2f, Ui.ON_SURFACE, true);
        ovCard.addView(auto);
        CountryInfo ci = data.countryInfo;
        if (ci != null && (ci.hasPopulation || ci.hasArea)) {
            EqualHeightRow metrics = new EqualHeightRow(this);
            metrics.setGravity(Gravity.TOP);
            if (ci.hasPopulation) {
                LinearLayout tile = metricTile(data.populationLabel(), R.drawable.ic_groups, Format.num(ci.population),
                        (ci.populationYear > 0 ? ci.populationYear + " 年" : "最新数据") + " · 世界银行");
                metrics.addView(tile, new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            if (ci.hasArea) {
                LinearLayout tile = metricTile(data.areaLabel(), R.drawable.ic_straighten, Format.area(ci.area),
                        "公开" + data.areaLabel() + "资料");
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (ci.hasPopulation) tlp.leftMargin = dp(10);
                metrics.addView(tile, tlp);
            }
            ovCard.addView(metrics, match(0, 14, 0, 0));
        }
        List<Fact> quick = new ArrayList<>();
        String capRole = data.capitalRoleLabel();
        if (!capRole.isEmpty() && !data.capitalName().isEmpty()) quick.add(new Fact(capRole, data.capitalName()));
        if (!data.currencyLine().isEmpty()) quick.add(new Fact("货币", data.currencyLine()));
        String langs = data.languagesLine(3);
        if (!langs.isEmpty()) quick.add(new Fact("官方语言", langs));
        if (!data.callingCodeLine().isEmpty()) quick.add(new Fact("国际区号", data.callingCodeLine()));
        if (!data.continentName().isEmpty()) quick.add(new Fact("所在大洲", data.continentName()));
        String iso = data.countryInfo != null && !data.countryInfo.iso3.isEmpty() ? data.countryInfo.iso3 : data.countryCode;
        if (!iso.isEmpty()) quick.add(new Fact(data.countryCodeLabel(), iso));
        if (!quick.isEmpty()) {
            addDivider(ovCard, 15, 12);
            addFactGrid(ovCard, quick, true, 0);
        }
        overview.addView(ovCard, match(0, 14, 0, 0));
        addSection(overview, 18);

        // Encyclopedia pages, in order from nearest to broadest.
        for (WikiPage page : data.pages()) {
            addPageSection(page);
        }
        if (data.pages().isEmpty()) {
            LinearLayout sec = newSection();
            sec.addView(buildHeader("LOCAL NOTES", "地方速览", Ui.TF_SERIF_BOLD, null, null));
            LinearLayout card = newCard();
            card.addView(Ui.bodyText(this, data.autoSummary(), 16f, Ui.ON_SURFACE, true));
            TextView note = tv("当前网络未取得百科摘录，以上内容由内置资料与 IP 数据整理而成。",
                    12.5f, Ui.ON_SURFACE_3, Ui.TF_REGULAR);
            note.setLineSpacing(dp(3), 1f);
            card.addView(note, match(0, 14, 0, 0));
            sec.addView(card, match(0, 14, 0, 0));
            addSection(sec, 26);
        }

        // Network & positioning details.
        LinearLayout net = newSection();
        net.addView(buildHeader("NETWORK", "网络定位", Ui.TF_MEDIUM, null, null));
        LinearLayout netCard = newCard();
        addInfoRow(netCard, "公网 IP", data.ip + "  ·  " + data.ipTypeLabel(), false);
        String isp = !data.isp.trim().isEmpty() ? data.isp : data.org;
        if (!isp.trim().isEmpty()) addInfoRow(netCard, "网络运营商", isp, false);
        if (data.asn != null && !data.asn.trim().isEmpty()) addInfoRow(netCard, "ASN", "AS" + data.asn.trim(), false);
        String tz = data.timezoneId.isEmpty() ? data.zone().getId() : data.timezoneId;
        String utc = Format.utcOffset(data.zone().getRules().getOffset(java.time.Instant.now()).getTotalSeconds());
        addInfoRow(netCard, "时区", tz + "  ·  " + utc, false);
        if (data.hasCoords) addInfoRow(netCard, "经纬度", Format.coord(data.lat, data.lon) + "\n" + Format.dms(data.lat, data.lon), false);
        if (!data.postal.trim().isEmpty()) addInfoRow(netCard, "邮政编码", data.postal, false);
        if (!data.callingCodeLine().isEmpty()) addInfoRow(netCard, "国际区号", data.callingCodeLine(), false);
        if (!data.countryCode.isEmpty()) addInfoRow(netCard, data.isSpecialRegion() ? "地区代码" : "国家/地区代码",
                data.countryCode + (iso.isEmpty() || iso.equals(data.countryCode) ? "" : "  /  " + iso), false);
        if (!data.geoProvider.isEmpty()) addInfoRow(netCard, "IP 数据来源", data.geoProvider, false);
        if (data.fetchedAt > 0) addInfoRow(netCard, "定位时间", Format.clockDate(data.fetchedAt), true);
        else removeTrailingDivider(netCard);
        net.addView(netCard, match(0, 14, 0, 0));
        addSection(net, 26);

        // Footer sources.
        LinearLayout foot = newSection();
        HorizontalScrollView linksScroll = new HorizontalScrollView(this);
        linksScroll.setHorizontalScrollBarEnabled(false);
        linksScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        linksScroll.setClipToPadding(false);
        LinearLayout links = Ui.row(this);
        addLink(links, "ipwho.is", "https://ipwho.is/");
        addLink(links, "ipinfo.io", "https://ipinfo.io/");
        addLink(links, "百度百科", "https://baike.baidu.com/");
        addLink(links, "维基百科", "https://zh.wikipedia.org/");
        addLink(links, "世界银行", "https://data.worldbank.org/");
        linksScroll.addView(links, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        foot.addView(linksScroll);
        addFootNote(foot, "百科摘录与图片来自百度百科或维基百科（按当前网络可达性自动选择），版权归原作者所有；完整词条请前往原文页面。", 12);
        addFootNote(foot, "国家与地区离线资料来自 mledoze/countries、CLDR 中文列表和世界银行公开数据。", 7);
        addFootNote(foot, "位置由公网 IP 推断，可能与实际位置存在偏差；本应用不使用设备定位权限，不采集个人身份信息。", 7);
        TextView version = tv("经纬志 1.0.1  ·  " + palette.continentLabel + " / " + palette.name + " 配色",
                11.5f, Ui.ON_SURFACE_3, Ui.TF_REGULAR);
        foot.addView(version, wrap(0, 12, 0, 0));
        addSection(foot, 26);
    }

    private HorizontalScrollView buildChipsRow() {
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        hsv.setClipToPadding(false);
        LinearLayout row = Ui.row(this);
        row.setPadding(dp(18), dp(10), dp(18), dp(2));
        addChip(row, R.drawable.ic_schedule, "时区", Format.utcOffsetShort(data.timezoneOffset));
        String currency = data.currencyName();
        if (!currency.isEmpty()) addChip(row, R.drawable.ic_payments, "货币", currency);
        if (data.countryInfo != null && !data.countryInfo.languages.isEmpty()) {
            addChip(row, R.drawable.ic_translate, "语言", data.countryInfo.languages.get(0));
        }
        if (!data.continentName().isEmpty()) addChip(row, R.drawable.ic_public, "大洲", data.continentName());
        hsv.addView(row, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addReveal(hsv, 140L);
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
    // Page sections
    // ---------------------------------------------------------------------------------------------

    private void addPageSection(final WikiPage page) {
        String kicker, zh;
        if ("city".equals(page.role)) { kicker = "CITY FILE"; zh = "城市志"; }
        else if ("region".equals(page.role)) { kicker = "REGION FILE"; zh = "省域志"; }
        else if ("country".equals(page.role)) {
            if (data.isSpecialRegion()) { kicker = "REGION FILE"; zh = "地区志"; }
            else { kicker = "COUNTRY FILE"; zh = "国家志"; }
        }
        else { kicker = "LOCAL FILE"; zh = "地方志"; }

        LinearLayout sec = newSection();
        final String sourceUrl = page.sourceUrl;
        sec.addView(buildHeader(kicker, zh + " · " + page.title, Ui.TF_SERIF_BOLD,
                sourceUrl != null && !sourceUrl.isEmpty() ? "原文" : null,
                sourceUrl != null && !sourceUrl.isEmpty() ? new Runnable() {
                    @Override public void run() { openUrl(sourceUrl); }
                } : null));
        if (page.desc != null && !page.desc.trim().isEmpty()) {
            TextView desc = tv(page.desc, 13.5f, Ui.ON_SURFACE_VARIANT, Ui.TF_REGULAR);
            desc.setLineSpacing(dp(3), 1f);
            sec.addView(desc, match(0, 8, 0, 0));
        }

        LinearLayout card = newCard();
        List<WikiSection> sections = page.sections;
        if (sections == null || sections.isEmpty()) {
            sections = new ArrayList<>();
            String b = page.abstractText == null ? "" : page.abstractText.trim();
            if (b.isEmpty()) b = page.desc;
            if (b.isEmpty()) b = data.autoSummary();
            sections.add(new WikiSection("", b));
        }
        for (int i = 0; i < sections.size(); i++) {
            WikiSection section = sections.get(i);
            if (section.heading != null && !section.heading.isEmpty()) {
                TextView h = tv(section.heading, 15.5f, palette.primary, Ui.TF_MEDIUM);
                LinearLayout.LayoutParams hlp = wrap(0, i == 0 ? 0 : 17, 0, 0);
                card.addView(h, hlp);
                TextView b = Ui.bodyText(this, section.body, 16f, Ui.ON_SURFACE, true);
                card.addView(b, match(0, 7, 0, 0));
            } else {
                TextView b = Ui.bodyText(this, section.body, i == 0 ? 16.2f : 16f, Ui.ON_SURFACE, true);
                card.addView(b, match(0, i == 0 ? 0 : 14, 0, 0));
            }
        }
        if (sourceUrl != null && !sourceUrl.isEmpty()) {
            addDivider(card, 16, 12);
            LinearLayout srcRow = Ui.row(this);
            srcRow.setPadding(0, dp(4), 0, dp(4));
            srcRow.addView(iconView(R.drawable.ic_info, Ui.ON_SURFACE_3, 14));
            TextView note = tv("百科摘录来自" + page.providerOr() + "，完整词条与更多段落请前往原文页面。", 12f, Ui.ON_SURFACE_3, Ui.TF_REGULAR);
            note.setPadding(dp(6), 0, 0, 0);
            srcRow.addView(note, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            card.addView(srcRow, match(0, 0, 0, 0));
            TextView go = tv("阅读原文  →", 13f, palette.primary, Ui.TF_MEDIUM);
            go.setPadding(dp(8), dp(7), dp(8), dp(7));
            go.setBackground(Ui.rippleRound(Ui.round(this, Color.TRANSPARENT, 999),
                    Ui.withAlpha(palette.primary, 0x22), this, 999));
            go.setClickable(true);
            go.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { openUrl(sourceUrl); }
            });
            card.addView(go, wrap(0, 8, 0, 0));
        }
        sec.addView(card, match(0, 14, 0, 0));

        List<Fact> facts = page.uniqueFacts();
        if (!facts.isEmpty()) {
            LinearLayout factsCard = newCard();
            LinearLayout fh = Ui.row(this);
            fh.addView(iconView(R.drawable.ic_article, palette.primary, 15));
            TextView fl = tv("资料卡", 13f, Ui.ON_SURFACE_VARIANT, Ui.TF_MEDIUM);
            fl.setLetterSpacing(0.06f);
            fl.setPadding(dp(7), 0, 0, 0);
            fh.addView(fl);
            factsCard.addView(fh);
            for (int i = 0; i < facts.size(); i++) {
                Fact f = facts.get(i);
                if (i > 0) addHairline(factsCard, 10, 10);
                TextView label = tv(data.prettyLabelFor(f.label), 11.5f, Ui.ON_SURFACE_3, Ui.TF_MEDIUM);
                label.setLetterSpacing(0.04f);
                factsCard.addView(label, match(0, i == 0 ? 13 : 0, 0, 0));
                TextView value = tv(f.value, 14.8f, Ui.ON_SURFACE, Ui.TF_REGULAR);
                value.setLineSpacing(dp(4), 1f);
                factsCard.addView(value, match(0, 5, 0, 0));
            }
            sec.addView(factsCard, match(0, 12, 0, 0));
        }
        addSection(sec, 26);
    }

    private LinearLayout buildHeader(String kicker, String title, int titleFace, String actionLabel, final Runnable action) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout texts = Ui.column(this);
        TextView k = tv(kicker, 10.5f, palette.primary, Ui.TF_MEDIUM);
        k.setLetterSpacing(0.18f);
        texts.addView(k);
        TextView t = tv(title, 25f, Ui.ON_SURFACE, titleFace);
        t.setLetterSpacing(-0.008f);
        t.setLineSpacing(dp(1), 1f);
        texts.addView(t, wrap(0, 6, 0, 0));
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (actionLabel != null && action != null) {
            TextView a = tv(actionLabel + "  →", 13.5f, palette.primary, Ui.TF_MEDIUM);
            a.setPadding(dp(10), dp(10), dp(6), dp(10));
            a.setBackground(Ui.rippleRound(Ui.round(this, Color.TRANSPARENT, 999),
                    Ui.withAlpha(palette.primary, 0x22), this, 999));
            a.setClickable(true);
            a.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { action.run(); }
            });
            LinearLayout.LayoutParams alp = wrap(0, 10, 0, 0);
            row.addView(a, alp);
        }
        return row;
    }

    private LinearLayout newSection() {
        return Ui.column(this);
    }

    private LinearLayout newCard() {
        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.cardBg(this, palette));
        card.setPadding(dp(18), dp(18), dp(18), dp(17));
        return card;
    }

    private void addSection(LinearLayout sec, int topMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topMarginDp);
        body.addView(sec, lp);
        addReveal(sec, 230L + revealViews.size() * 62L);
    }

    private void addReveal(View v, long delay) {
        revealViews.add(v);
        revealDelays.add(delay);
        v.setAlpha(0f);
        v.setTranslationY(dp(22));
    }

    private void startRevealAnimations() {
        for (int i = 0; i < revealViews.size(); i++) {
            View v = revealViews.get(i);
            if (v.getParent() == null) continue;
            v.animate().alpha(1f).translationY(0f)
                    .setStartDelay(revealDelays.get(i)).setDuration(520L)
                    .setInterpolator(new PathInterpolator(0.05f, 0.7f, 0.1f, 1f)).start();
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Fact grids / rows
    // ---------------------------------------------------------------------------------------------

    private LinearLayout metricTile(String label, int iconRes, String value, String caption) {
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
        TextView val = Ui.number(this, value, 22f, Ui.ON_SURFACE, Ui.TF_MEDIUM);
        val.setSingleLine(true);
        val.setAutoSizeTextTypeUniformWithConfiguration(14, 22, 1, TypedValue.COMPLEX_UNIT_SP);
        tile.addView(val, match(0, 5, 0, 0));
        TextView cap = tv(caption, 10.5f, Ui.ON_SURFACE_3, Ui.TF_REGULAR);
        cap.setLineSpacing(dp(2), 1f);
        tile.addView(cap, wrap(0, 3, 0, 0));
        return tile;
    }

    private void addFactGrid(LinearLayout parent, List<Fact> facts, boolean twoLine, int topMarginDp) {
        if (facts.isEmpty()) return;
        for (int i = 0; i < facts.size(); i += 2) {
            EqualHeightRow row = new EqualHeightRow(this);
            row.setGravity(Gravity.TOP);
            row.addView(factTile(facts.get(i), twoLine), new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (i + 1 < facts.size()) {
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                rlp.leftMargin = dp(8);
                row.addView(factTile(facts.get(i + 1), twoLine), rlp);
            } else {
                View pad = new View(this);
                LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, 1, 1f);
                plp.leftMargin = dp(8);
                row.addView(pad, plp);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = i == 0 ? dp(topMarginDp) : dp(8);
            parent.addView(row, lp);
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

    private void addInfoRow(LinearLayout card, String label, String value, boolean last) {
        if (card.getChildCount() > 0) addHairline(card, 11, 0);
        TextView l = tv(label, 11.5f, Ui.ON_SURFACE_3, Ui.TF_MEDIUM);
        l.setLetterSpacing(0.06f);
        card.addView(l, match(0, 0, 0, 0));
        TextView v = tv(value, 15f, Ui.ON_SURFACE, Ui.TF_REGULAR);
        v.setLineSpacing(dp(4), 1f);
        card.addView(v, match(0, 5, 0, 0));
    }

    private void removeTrailingDivider(LinearLayout card) {
        // Rows already separate themselves; nothing else to clean.
    }

    private void addHairline(LinearLayout parent, int topDp, int bottomDp) {
        View line = new View(this);
        line.setBackgroundColor(0x16FFFFFF);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.6f)));
        lp.topMargin = dp(topDp);
        lp.bottomMargin = dp(bottomDp);
        parent.addView(line, lp);
    }

    private void addDivider(LinearLayout parent, int topDp, int bottomDp) {
        addHairline(parent, topDp, bottomDp);
    }

    private void addLink(LinearLayout row, final String label, final String url) {
        TextView b = tv(label, 12f, palette.primary, Ui.TF_MEDIUM);
        b.setPadding(dp(8), dp(7), dp(8), dp(7));
        b.setBackground(Ui.rippleRound(Ui.round(this, 0x14FFFFFF, 999),
                Ui.withAlpha(palette.primary, 0x22), this, 999));
        b.setClickable(true);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openUrl(url); }
        });
        row.addView(b, wrap(0, 0, 2, 0));
    }

    private void addFootNote(LinearLayout parent, String text, int topDp) {
        TextView t = tv(text, 11.5f, Ui.ON_SURFACE_3, Ui.TF_REGULAR);
        t.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topDp);
        parent.addView(t, lp);
    }

    // ---------------------------------------------------------------------------------------------
    // Scrolling, sharing, links
    // ---------------------------------------------------------------------------------------------

    private void updateScrollUi(int y) {
        if (topBar == null) return;
        float f = Math.max(0f, Math.min(1f, (y - dp(150)) / (float) dp(130)));
        topBar.setBackgroundColor(Ui.withAlpha(Ui.BG, Math.round(0xFF * f)));
        if (collapsedTitle != null) collapsedTitle.setAlpha(f);
        if (progressLine != null && content != null && scrollView != null) {
            int max = Math.max(1, content.getHeight() - scrollView.getHeight());
            float p = Math.max(0f, Math.min(1f, y / (float) max));
            progressLine.setScaleX(p);
        }
    }

    private void shareArticle() {
        StringBuilder sb = new StringBuilder("【经纬志】地方志");
        WikiPage main = data.mainPage();
        if (main != null && main.title != null && !main.title.isEmpty()) sb.append(" · ").append(main.title);
        sb.append('\n').append(data.heroOverline()).append(" · ").append(data.heroCity()).append('\n');
        if (!data.ip.isEmpty()) sb.append("公网 IP：").append(data.ip).append('\n');
        if (main != null) {
            String body = main.abstractText == null ? "" : main.abstractText.trim();
            if (body.isEmpty()) body = main.plainText();
            if (!body.isEmpty()) {
                sb.append('\n').append(body.length() > 260 ? body.substring(0, 260) + "…" : body).append('\n');
                if (!main.sourceUrl.isEmpty()) sb.append("百科来源：").append(main.providerOr()).append(' ').append(main.sourceUrl).append('\n');
            }
        }
        sb.append("\n—— 经纬志 · 从 IP 出发，读懂你所在的地方");
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, "经纬志 · " + data.heroCity());
        send.putExtra(Intent.EXTRA_TEXT, sb.toString());
        try {
            startActivity(Intent.createChooser(send, "分享这份地方志"));
        } catch (Exception e) {
            if (snackbar != null) snackbar.show("没有可用的分享应用", null, null);
        }
    }

    private void openUrl(String url) {
        if (url == null || !url.startsWith("https://")) return;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            if (snackbar != null) {
                snackbar.setPalette(palette);
                snackbar.show("没有可用的浏览器", null, null);
            }
        }
    }
}
