package com.deliciousdiamond.jingweizhi.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Handler;
import android.os.Looper;

import com.deliciousdiamond.jingweizhi.util.Diag;
import com.deliciousdiamond.jingweizhi.util.Format;

import org.json.JSONObject;

import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Single source of truth: geo lookup, Baike pages, in-memory + on-disk cache. */
public final class AtlasRepository {
    public interface Callback {
        void onProgress(int stage, String label);
        void onGeo(PlaceData geo);
        void onSuccess(PlaceData data, boolean fromCache, String warning);
        void onError(String message);
    }

    private static volatile AtlasRepository instance;

    private final Context app;
    private final SharedPreferences prefs;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "atlas-fetch");
        t.setDaemon(true);
        return t;
    });
    private final AtomicBoolean refreshing = new AtomicBoolean(false);
    private volatile PlaceData current;
    private volatile Callback activeCallback;

    private AtlasRepository(Context context) {
        this.app = context.getApplicationContext();
        this.prefs = app.getSharedPreferences("atlas_store", Context.MODE_PRIVATE);
        OfflineCountries.ensure(app);
    }

    public static AtlasRepository get(Context context) {
        if (instance == null) {
            synchronized (AtlasRepository.class) {
                if (instance == null) instance = new AtlasRepository(context);
            }
        }
        return instance;
    }

    public boolean isRefreshing() {
        return refreshing.get();
    }

    public PlaceData current() {
        return current;
    }

    /** Reads the last successful result. Safe to call on the main thread. */
    public PlaceData loadCache() {
        if (current != null) return current;
        try {
            String raw = prefs.getString("last_place", null);
            if (raw == null || raw.isEmpty()) return null;
            PlaceData d = PlaceData.fromJson(new JSONObject(raw));
            if (d == null || d.ip == null || d.ip.isEmpty()) return null;
            d.applyOffline(OfflineCountries.get(app, d.countryCode));
            current = d;
            return d;
        } catch (Exception e) {
            return null;
        }
    }

    public void clearCache() {
        current = null;
        prefs.edit().remove("last_place").apply();
    }

    public boolean isOnline() {
        try {
            ConnectivityManager cm = (ConnectivityManager) app.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Exception e) {
            return true;
        }
    }

    /** Starts a refresh. Returns false when one is already running. */
    public boolean fetch(final Callback cb) {
        activeCallback = cb;
        if (!refreshing.compareAndSet(false, true)) return true;
        final long started = System.currentTimeMillis();
        Diag.log("repo", "fetch begin");
        io.execute(() -> {
            try {
                progress(0, "正在扫描公网出口…");
                if (!isOnline()) {
                    Diag.log("repo", "offline");
                    fail("当前没有网络连接");
                    return;
                }
                PlaceData d;
                try {
                    d = GeoClient.resolve(app);
                } catch (IOException e) {
                    fail("无法连接 IP 定位服务");
                    return;
                } catch (Exception e) {
                    fail("IP 定位失败");
                    return;
                }
                d.applyOffline(OfflineCountries.get(app, d.countryCode));
                if (d.fetchedAt == 0) d.fetchedAt = System.currentTimeMillis();
                if (d.continentCode.isEmpty()) {
                    d.continentCode = PlaceData.continentCodeForName(d.continent);
                }
                emitGeo(d);
                progress(2, "正在调取城市志…");

                BaikeClient.Targets targets = BaikeClient.buildTargets(d);
                BaikeClient.Session session = new BaikeClient.Session();
                if (!d.city.trim().isEmpty()) {
                    WikiPage city = safeFetchCity(d, targets, session);
                    if (city != null) city.role = "city";
                    d.cityPage = city;
                }
                if (!session.down) {
                    progress(2, "正在调取省域志…");
                    WikiPage region = safeFetchRegion(d, targets, session);
                    if (region != null) region.role = "region";
                    d.regionPage = region;
                }
                if (!session.down) {
                    progress(2, "正在调取国家志…");
                    WikiPage country = safeFetchCountry(d, targets, session);
                    if (country != null) country.role = "country";
                    d.countryPage = country;
                }

                if (!d.hasWiki() && !d.isSpecialRegion()) {
                    // Baidu Baike is geo-fenced from some networks (common behind a foreign
                    // proxy). Borrow the encyclopedia from zh.wikipedia.org in that case.
                    // Hong Kong, Macao and Taiwan keep the official mainland framing and
                    // use the bundled/offline records if Baike is unreachable.
                    progress(2, "正在尝试备用百科源…");
                    Diag.log("repo", "no Baike pages; trying Wikipedia fallback");
                    WikipediaClient.Session ws = new WikipediaClient.Session();
                    if (d.cityPage == null && !d.city.trim().isEmpty()) {
                        WikiPage city = safeWikiCity(d, targets, ws);
                        if (city != null) city.role = "city";
                        d.cityPage = city;
                    }
                    if (!ws.down) {
                        WikiPage region = safeWikiRegion(d, targets, ws);
                        if (region != null) region.role = "region";
                        d.regionPage = region;
                    }
                    if (!ws.down) {
                        WikiPage country = safeWikiCountry(d, targets, ws);
                        if (country != null) country.role = "country";
                        d.countryPage = country;
                    }
                }
                dedupePages(d);
                Diag.log("repo", "pages city=" + (d.cityPage == null ? "null" : d.cityPage.title + "/" + d.cityPage.provider)
                        + " region=" + (d.regionPage == null ? "null" : d.regionPage.title + "/" + d.regionPage.provider)
                        + " country=" + (d.countryPage == null ? "null" : d.countryPage.title + "/" + d.countryPage.provider));
                d.fetchedAt = System.currentTimeMillis();
                String warning = "";
                if (!d.hasWiki()) {
                    warning = "百科资料暂时不可用，已为你展示 IP 与离线国家档案";
                }
                d.warning = warning;

                try {
                    String json = d.toJson().toString();
                    prefs.edit().putString("last_place", json).apply();
                } catch (Exception ignored) {}
                current = d;

                Diag.log("repo", "fetch done in " + (System.currentTimeMillis() - started) + "ms pages="
                        + d.pages().size() + " warning=" + warning);
                final PlaceData result = d;
                final String warn = warning;
                emitSuccess(result, false, warn);
            } catch (Exception e) {
                fail("获取信息时出现了问题");
            } finally {
                refreshing.set(false);
            }
        });
        return true;
    }

    private WikiPage safeFetchCity(PlaceData d, BaikeClient.Targets t, BaikeClient.Session s) {
        try {
            return BaikeClient.fetchCity(d, t, s);
        } catch (Exception e) {
            return null;
        }
    }

    private WikiPage safeFetchRegion(PlaceData d, BaikeClient.Targets t, BaikeClient.Session s) {
        try {
            return BaikeClient.fetchRegion(d, t, s);
        } catch (Exception e) {
            return null;
        }
    }

    private WikiPage safeFetchCountry(PlaceData d, BaikeClient.Targets t, BaikeClient.Session s) {
        try {
            return BaikeClient.fetchCountry(d, t, s);
        } catch (Exception e) {
            return null;
        }
    }

    private WikiPage safeWikiCity(PlaceData d, BaikeClient.Targets t, WikipediaClient.Session s) {
        try {
            return WikipediaClient.fetchCity(d, t, s);
        } catch (Exception e) {
            return null;
        }
    }

    private WikiPage safeWikiRegion(PlaceData d, BaikeClient.Targets t, WikipediaClient.Session s) {
        try {
            return WikipediaClient.fetchRegion(d, t, s);
        } catch (Exception e) {
            return null;
        }
    }

    private WikiPage safeWikiCountry(PlaceData d, BaikeClient.Targets t, WikipediaClient.Session s) {
        try {
            return WikipediaClient.fetchCountry(d, t, s);
        } catch (Exception e) {
            return null;
        }
    }

    /** If city/region/country resolve to the same lemma, keep only one copy. */
    private void dedupePages(PlaceData d) {
        if (d.cityPage != null && d.regionPage != null && sameTitle(d.cityPage, d.regionPage)) {
            d.regionPage = null;
        }
        boolean cityWasCountry = false;
        if (d.countryPage != null) {
            if (d.cityPage != null && sameTitle(d.cityPage, d.countryPage)) {
                d.cityPage = null;
                cityWasCountry = true;
            }
            if (d.regionPage != null && sameTitle(d.regionPage, d.countryPage)) {
                d.regionPage = null;
            }
        }
        // A city-state's "region" (e.g. a community development council) is noise once the
        // city lemma is the country lemma; the country page is the main entry.
        if (cityWasCountry) d.regionPage = null;
        if (d.cityPage == null && d.regionPage != null) {
            if (d.regionPage.role.isEmpty()) d.regionPage.role = "region";
        }
    }

    private String titleKey(WikiPage p) {
        String t = Format.safe(p.title);
        t = com.deliciousdiamond.jingweizhi.util.T2S.of(t).trim().toLowerCase(Locale.ROOT);
        return t;
    }

    private boolean sameTitle(WikiPage a, WikiPage b) {
        String ta = titleKey(a), tb = titleKey(b);
        if (ta.isEmpty() || tb.isEmpty()) return false;
        if (ta.equals(tb)) return true;
        return ta.replace("市", "").equals(tb.replace("市", ""));
    }

    private void progress(int stage, String label) {
        post(() -> {
            Callback cb = activeCallback;
            if (cb != null) cb.onProgress(stage, label);
        });
    }

    private void emitGeo(PlaceData d) {
        post(() -> {
            Callback cb = activeCallback;
            if (cb != null) cb.onGeo(d);
        });
    }

    private void emitSuccess(PlaceData d, boolean fromCache, String warning) {
        post(() -> {
            Callback cb = activeCallback;
            if (cb != null) cb.onSuccess(d, fromCache, warning);
        });
    }

    private void fail(String message) {
        post(() -> {
            Callback cb = activeCallback;
            if (cb != null) cb.onError(message);
        });
    }

    private void post(Runnable r) {
        main.post(r);
    }
}
