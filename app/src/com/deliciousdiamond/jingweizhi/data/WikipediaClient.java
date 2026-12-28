package com.deliciousdiamond.jingweizhi.data;

import com.deliciousdiamond.jingweizhi.util.Diag;
import com.deliciousdiamond.jingweizhi.util.Format;
import com.deliciousdiamond.jingweizhi.util.T2S;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Fallback encyclopedia source for networks where Baidu Baike is unreachable
 * (for example when the user is behind a non-mainland proxy). It uses the public
 * MediaWiki API on zh.wikipedia.org and the same relevance rules as the Baike client.
 */
public final class WikipediaClient {
    private WikipediaClient() {}

    private static final String API =
            "https://zh.wikipedia.org/w/api.php?action=query&format=json&formatversion=2&utf8=1"
                    + "&variant=zh-cn&converttitles=1&redirects=1&generator=search"
                    + "&gsrnamespace=0&gsrlimit=4&prop=extracts|pageimages|info"
                    + "&exintro=1&explaintext=1&exlimit=max&piprop=thumbnail&pithumbsize=1280"
                    + "&inprop=url&gsrsearch=";

    public static final class Session {
        boolean down = false;
    }

    public static WikiPage fetchCity(PlaceData d, BaikeClient.Targets targets, Session session) {
        if (Format.safe(d.city).trim().isEmpty()) return null;
        List<String> q = BaikeClient.cityQueries(d);
        String city = T2S.of(Format.safe(d.city)).trim();
        String extra = "";
        if (!d.region.trim().isEmpty() && !BaikeClient.sameName(d.region, d.country)
                && !BaikeClient.sameName(d.region, d.city)) {
            extra = city + " " + d.region.trim();
        } else if (!d.country.trim().isEmpty()) {
            extra = city + " " + d.country.trim();
        }
        if (!extra.isEmpty() && !q.contains(extra)) q.add(extra);
        return fetch("city", q, targets, session);
    }

    public static WikiPage fetchRegion(PlaceData d, BaikeClient.Targets targets, Session session) {
        if (Format.safe(d.region).trim().isEmpty()) return null;
        if (BaikeClient.sameName(d.region, d.country) || BaikeClient.sameName(d.region, d.city)) return null;
        return fetch("region", BaikeClient.regionQueries(d), targets, session);
    }

    public static WikiPage fetchCountry(PlaceData d, BaikeClient.Targets targets, Session session) {
        if (Format.safe(d.country).trim().isEmpty()) return null;
        return fetch("country", BaikeClient.countryQueries(d), targets, session);
    }

    private static WikiPage fetch(String role, List<String> candidates, BaikeClient.Targets targets, Session session) {
        if (session != null && session.down) return null;
        Diag.log("wiki", "fetch role=" + role + " candidates=" + candidates);
        int tries = 0;
        for (String q : candidates) {
            if (q == null || q.trim().isEmpty()) continue;
            if (++tries > 4) break;
            List<WikiPage> pages;
            try {
                pages = search(q.trim());
            } catch (IOException e) {
                Diag.log("wiki", "search '" + q + "' failed: " + e);
                if (session != null) session.down = true;
                return null;
            } catch (Exception e) {
                Diag.log("wiki", "search '" + q + "' unexpected: " + e);
                if (session != null) session.down = true;
                return null;
            }
            for (WikiPage p : pages) {
                boolean ok = BaikeClient.acceptWiki(p, role, targets, q);
                Diag.log("wiki", "query '" + q + "' -> " + p.title + " desc=" + p.desc + " ok=" + ok);
                if (ok) return p;
            }
        }
        return null;
    }

    private static List<WikiPage> search(String query) throws IOException {
        String url = API + Http.encode(query);
        Map<String, String> headers = new HashMap<>();
        headers.put("Accept", "application/json");
        headers.put("User-Agent", "JingweiZhi/1.0 (Android; local encyclopedia reader)");
        String body = getQuickRetry(url, headers, 3000, 5200);
        if (body == null) return Collections.emptyList();
        String trimmed = body.trim();
        Diag.log("wiki", "raw query='" + query + "' bytes=" + body.length() + " head="
                + trimmed.substring(0, Math.min(80, trimmed.length())));
        if (!trimmed.startsWith("{")) return Collections.emptyList();
        JSONObject root;
        try {
            root = new JSONObject(trimmed);
        } catch (Exception e) {
            throw new IOException("bad wiki JSON", e);
        }
        JSONObject q = root.optJSONObject("query");
        if (q == null) return Collections.emptyList();
        List<JSONObject> raw = new ArrayList<>();
        Object pages = q.opt("pages");
        if (pages instanceof JSONArray) {
            JSONArray arr = (JSONArray) pages;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject p = arr.optJSONObject(i);
                if (p != null) raw.add(p);
            }
        } else if (pages instanceof JSONObject) {
            JSONObject obj = (JSONObject) pages;
            Iterator<String> it = obj.keys();
            int i = 0;
            while (it.hasNext()) {
                JSONObject p = obj.optJSONObject(it.next());
                if (p != null) {
                    if (!p.has("index")) {
                        try { p.put("index", i); } catch (Exception ignored) {}
                    }
                    raw.add(p);
                    i++;
                }
            }
        }
        Collections.sort(raw, new Comparator<JSONObject>() {
            @Override public int compare(JSONObject a, JSONObject b) {
                return Integer.compare(a.optInt("index", 999), b.optInt("index", 999));
            }
        });
        List<WikiPage> out = new ArrayList<>();
        for (JSONObject o : raw) {
            String title = o.optString("title", "");
            String extract = Format.cleanHtml(o.optString("extract", ""));
            if (title.isEmpty() || extract.trim().isEmpty()) continue;
            if (extract.length() > 12000) extract = extract.substring(0, 12000);
            WikiPage p = new WikiPage();
            p.role = "";
            p.query = query;
            p.provider = "维基百科";
            p.title = T2S.of(title).trim();
            p.abstractText = T2S.of(extract).trim();
            p.desc = shortDescription(p.abstractText);
            JSONObject thumb = o.optJSONObject("thumbnail");
            if (thumb != null) p.imageUrl = normalizeUrl(thumb.optString("source", ""));
            String full = o.optString("fullurl", "");
            if (full.isEmpty()) full = "https://zh.wikipedia.org/wiki/" + Http.encode(title.replace(' ', '_'));
            p.sourceUrl = normalizeUrl(full);
            p.parseSections();
            out.add(p);
        }
        return out;
    }

    private static String shortDescription(String text) {
        if (text == null) return "";
        String t = text.trim();
        if (t.isEmpty()) return "";
        int cut = -1;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c == '。' || c == '！' || c == '？' || c == '\n') { cut = i; break; }
        }
        String first = cut > 0 ? t.substring(0, cut) : t;
        first = first.trim();
        if (first.length() >= 8 && first.length() <= 54) return first;
        return "";
    }

    private static String normalizeUrl(String url) {
        if (url == null) return "";
        String u = url.trim();
        if (u.startsWith("//")) u = "https:" + u;
        if (u.startsWith("http://")) u = "https://" + u.substring(7);
        return u.startsWith("https://") ? u : "";
    }

    private static String getQuickRetry(String url, Map<String, String> headers, int connectMs, int readMs)
            throws IOException {
        long start = System.currentTimeMillis();
        try {
            return Http.getText(url, headers, connectMs, readMs);
        } catch (IOException first) {
            if (System.currentTimeMillis() - start > 1300L) throw first;
            try {
                Thread.sleep(250L);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                throw new IOException("interrupted", ie);
            }
            return Http.getText(url, headers, connectMs, readMs);
        }
    }
}
