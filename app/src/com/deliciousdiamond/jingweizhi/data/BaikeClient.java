package com.deliciousdiamond.jingweizhi.data;

import com.deliciousdiamond.jingweizhi.util.Diag;
import com.deliciousdiamond.jingweizhi.util.Format;
import com.deliciousdiamond.jingweizhi.util.T2S;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Baidu Baike's public lemma-card endpoint. It returns a short abstract, a structured
 * infobox and a cover image; failures fall back silently to the bundled country data.
 */
public final class BaikeClient {
    private BaikeClient() {}

    private static final String API =
            "https://baike.baidu.com/api/openapi/BaikeLemmaCardApi?scope=103&format=json&appid=379020&bk_length=400&bk_key=";

    private static final String[] ADMIN_SUFFIXES = {
            "特别行政区", "自治区", "地区", "自治州", "自治县", "省", "盟", "旗", "市", "区", "县",
            "州", "都", "道", "府",
    };

    private static final String[] BAD_DESC_WORDS = {
            "运动员", "演员", "歌手", "主持人", "作家", "画家", "导演", "政治家", "革命家",
            "足球俱乐部", "篮球俱乐部", "足球运动员", "篮球运动员", "网球运动员",
            "明星", "艺人", "教授", "院士", "烈士", "将军", "皇帝", "诗人", "企业家", "作曲家",
            "舞蹈家", "模特", "网红", "主播", "赛车手", "拳击手", "游戏", "手机", "电影",
            "电视剧", "歌曲", "单曲", "专辑", "唱片", "小说", "图书", "书籍", "出版社", "出版",
            "杂志", "期刊", "报纸", "网站", "品牌", "公司", "学校", "大学", "医院", "软件",
            "乐队", "组合", "乐团", "俱乐部", "出生于", "动漫", "漫画", "虚拟角色", "角色", "人物",
            "演唱", "综艺", "节目",
    };

    private static final String[] BAD_FACT_LABELS = {
            "国籍", "出生日期", "出生地", "职业", "代表作品", "身高", "体重", "运动项目",
            "主要成就", "毕业院校", "经纪公司", "血型",
    };

    public static final class Targets {
        public final String city, region, country;
        public final List<String> countries = new ArrayList<>();
        public final List<String> regions = new ArrayList<>();
        public final List<String> cities = new ArrayList<>();

        Targets(String city, String region, String country) {
            this.city = city;
            this.region = region;
            this.country = country;
        }
    }

    /** Shared state for one refresh: stop hitting Baike when its network path is down. */
    public static final class Session {
        boolean down = false;
    }

    public static Targets buildTargets(PlaceData d) {
        Targets t = new Targets(T2S.of(Format.safe(d.city)).trim(), T2S.of(Format.safe(d.region)).trim(),
                T2S.of(Format.safe(d.country)).trim());
        addTarget(t.countries, d.country);
        addTarget(t.countries, d.countryEn);
        if (d.countryInfo != null) {
            addTarget(t.countries, d.countryInfo.name);
            addTarget(t.countries, d.countryInfo.official);
            addTarget(t.countries, d.countryInfo.nameEn);
            addTarget(t.countries, d.countryInfo.officialEn);
        }
        String cc = d.countryCode == null ? "" : d.countryCode.toUpperCase(Locale.ROOT);
        if ("TW".equals(cc)) {
            addTarget(t.countries, "台湾");
            addTarget(t.countries, "台湾省");
            addTarget(t.countries, "中国台湾");
            addTarget(t.countries, "中国台湾地区");
            addTarget(t.countries, "中华人民共和国台湾省");
            addTarget(t.countries, "中国");
            addTarget(t.countries, "中华人民共和国");
        } else if ("HK".equals(cc)) {
            addTarget(t.countries, "香港");
            addTarget(t.countries, "香港特别行政区");
            addTarget(t.countries, "中华人民共和国香港特别行政区");
            addTarget(t.countries, "中国");
            addTarget(t.countries, "中华人民共和国");
        } else if ("MO".equals(cc)) {
            addTarget(t.countries, "澳门");
            addTarget(t.countries, "澳门特别行政区");
            addTarget(t.countries, "中华人民共和国澳门特别行政区");
            addTarget(t.countries, "中国");
            addTarget(t.countries, "中华人民共和国");
        }
        addTarget(t.regions, d.region);
        addTarget(t.regions, d.regionEn);
        for (String r : new ArrayList<>(t.regions)) addTarget(t.regions, coreOf(r));
        addTarget(t.cities, d.city);
        addTarget(t.cities, d.cityEn);
        for (String c : new ArrayList<>(t.cities)) addTarget(t.cities, coreOf(c));
        return t;
    }

    private static void addTarget(List<String> list, String raw) {
        if (raw == null) return;
        String v = T2S.of(raw).trim();
        if (v.isEmpty()) return;
        if (v.length() < 2) return;
        if (!v.matches(".*[\\u3400-\\u9fff].*") && v.length() < 4) return;
        String key = v.toLowerCase(Locale.ROOT);
        for (String e : list) if (e.toLowerCase(Locale.ROOT).equals(key)) return;
        list.add(v);
    }

    private static boolean hasAdminSuffix(String s) {
        for (String suffix : ADMIN_SUFFIXES) if (s.endsWith(suffix)) return true;
        return false;
    }

    private static String coreOf(String s) {
        if (s == null) return "";
        String v = s.trim();
        for (String suffix : ADMIN_SUFFIXES) {
            if (v.endsWith(suffix) && v.length() > suffix.length() + 1) {
                return v.substring(0, v.length() - suffix.length());
            }
        }
        return v;
    }

    public static List<String> cityQueries(PlaceData d) {
        LinkedHashSet<String> q = new LinkedHashSet<>();
        String city = T2S.of(Format.safe(d.city)).trim();
        if (!city.isEmpty()) {
            q.add(city);
            if (!hasAdminSuffix(city) && Format.hasCjk(city)) q.add(city + "市");
            String core = coreOf(city);
            if (!core.equals(city) && core.length() >= 2) q.add(core);
        }
        String en = Format.safe(d.cityEn).trim();
        if (!en.isEmpty() && !en.equalsIgnoreCase(city)) q.add(en);
        return new ArrayList<>(q);
    }

    public static List<String> regionQueries(PlaceData d) {
        LinkedHashSet<String> q = new LinkedHashSet<>();
        String region = T2S.of(Format.safe(d.region)).trim();
        if (!region.isEmpty()) {
            q.add(region);
            String core = coreOf(region);
            if (!core.equals(region) && core.length() >= 2) q.add(core);
        }
        String en = Format.safe(d.regionEn).trim();
        if (!en.isEmpty() && !en.equalsIgnoreCase(region)) q.add(en);
        return new ArrayList<>(q);
    }

    public static List<String> countryQueries(PlaceData d) {
        LinkedHashSet<String> q = new LinkedHashSet<>();
        String country = T2S.of(Format.safe(d.country)).trim();
        String cc = d.countryCode == null ? "" : d.countryCode.toUpperCase(Locale.ROOT);
        if ("TW".equals(cc)) {
            // Baike's canonical lemma for Taiwan is "台湾省"; the display name stays 中国台湾.
            q.add("台湾省");
        }
        if (!country.isEmpty()) q.add(country);
        if (country.startsWith("中国") && country.length() > 2) q.add(country.substring(2));
        if (d.countryInfo != null) {
            String n = T2S.of(Format.safe(d.countryInfo.name)).trim();
            if (!n.isEmpty()) q.add(n);
            if (n.startsWith("中国") && n.length() > 2) q.add(n.substring(2));
        }
        String en = Format.safe(d.countryEn).trim();
        if (!en.isEmpty() && !en.equalsIgnoreCase(country)) q.add(en);
        String ciEn = d.countryInfo != null ? d.countryInfo.nameEn : "";
        if (!ciEn.isEmpty() && !ciEn.equalsIgnoreCase(country)) q.add(ciEn);
        return new ArrayList<>(q);
    }

    public static boolean sameName(String a, String b) {
        if (a == null || b == null) return false;
        String x = T2S.of(a).trim().toLowerCase(Locale.ROOT);
        String y = T2S.of(b).trim().toLowerCase(Locale.ROOT);
        if (x.startsWith("中国") && x.length() > 2) x = x.substring(2);
        if (y.startsWith("中国") && y.length() > 2) y = y.substring(2);
        if (x.isEmpty() || y.isEmpty()) return false;
        if (x.equals(y)) return true;
        String xc = coreOf(x), yc = coreOf(y);
        return xc.equals(yc);
    }

    public static WikiPage fetchCity(PlaceData d, Targets t, Session s) {
        if (Format.safe(d.city).trim().isEmpty()) return null;
        return fetch("city", cityQueries(d), t, s);
    }

    public static WikiPage fetchRegion(PlaceData d, Targets t, Session s) {
        if (Format.safe(d.region).trim().isEmpty()) return null;
        if (sameName(d.region, d.country) || sameName(d.region, d.city)) return null;
        return fetch("region", regionQueries(d), t, s);
    }

    public static WikiPage fetchCountry(PlaceData d, Targets t, Session s) {
        return fetch("country", countryQueries(d), t, s);
    }

    private static WikiPage fetch(String role, List<String> candidates, Targets targets, Session session) {
        if (session != null && session.down) return null;
        Diag.log("baike", "fetch role=" + role + " candidates=" + candidates + " countryTargets=" + targets.countries
                + " regionTargets=" + targets.regions + " cityTargets=" + targets.cities);
        int tries = 0;
        for (String q : candidates) {
            if (q == null || q.trim().isEmpty()) continue;
            if (++tries > 4) break;
            WikiPage p;
            try {
                p = query(q.trim());
            } catch (IOException e) {
                Diag.log("baike", "query '" + q + "' failed: " + e);
                if (session != null) session.down = true;
                return null;
            } catch (Exception e) {
                Diag.log("baike", "query '" + q + "' unexpected: " + e);
                p = null;
            }
            if (p == null) {
                Diag.log("baike", "query '" + q + "' -> null");
                continue;
            }
            boolean ok;
            if (role.equals("country")) ok = relevantCountry(p, targets, q);
            else if (role.equals("region")) ok = relevantRegion(p, targets, q, true);
            else ok = relevantRegion(p, targets, q, false);
            Diag.log("baike", "query '" + q + "' -> title=" + p.title + " desc=" + p.desc + " ok=" + ok);
            if (ok) return p;
        }
        return null;
    }

    private static boolean relevantCountry(WikiPage p, Targets t, String query) {
        if (looksLikePerson(p)) return false;
        String text = searchable(p, true);
        if (containsAny(text, t.countries)) return true;
        String title = normalize(p.title);
        String desc = normalize(p.desc);
        return title.contains(normalize(query)) || title.contains(normalize(t.country)) || desc.contains(normalize(t.country));
    }

    private static boolean relevantRegion(WikiPage p, Targets t, String query, boolean regionRole) {
        if (looksLikePerson(p)) return false;
        String text = searchable(p, false);
        boolean countryHit = !t.countries.isEmpty() && containsAny(text, t.countries);
        boolean regionHit = !t.regions.isEmpty() && containsAny(text, t.regions);
        // A city/region lemma is accepted only when the province/state it belongs to is
        // actually mentioned. This filters out same-named people, companies and cities
        // in other provinces (e.g. 朝阳 in Beijing vs. 朝阳市 in Liaoning).
        if (!regionHit) {
            // Municipalities and city-states have no separate region text on the lemma.
            boolean sameAsRegion = sameName(p.title, t.region) || sameName(p.title, t.city);
            if (!(sameAsRegion && (countryHit || t.countries.isEmpty()))) return false;
        }
        if (!t.countries.isEmpty() && !countryHit && !sameName(p.title, t.city)) {
            // Pages such as 东京都 mention Japan in the description; requiring a country
            // hit avoids matches in a different country with the same region name.
            if (!searchable(p, true).contains(normalize(t.country))) return false;
        }
        return true;
    }

    private static boolean looksLikePerson(WikiPage p) {
        String desc = Format.cleanHtml(p.desc).toLowerCase(Locale.ROOT);
        for (String w : BAD_DESC_WORDS) if (desc.contains(w)) return true;
        int checked = 0;
        for (Fact f : p.facts) {
            for (String label : BAD_FACT_LABELS) {
                if (label.equals(f.label)) return true;
            }
            if (++checked > 40) break;
        }
        return false;
    }

    private static String normalize(String s) {
        return T2S.of(Format.cleanHtml(s)).toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    }

    private static boolean startsWithLatin(String s) {
        return s != null && !s.isEmpty() && s.charAt(0) < 128;
    }

    private static boolean containsAny(String textLower, List<String> targets) {
        if (textLower == null || textLower.isEmpty()) return false;
        boolean cjk = textLower.matches(".*[\\u3400-\\u9fff].*");
        for (String target : targets) {
            String t = normalize(target);
            if (t.isEmpty()) continue;
            if (t.matches(".*[\\u3400-\\u9fff].*")) {
                if (t.length() >= 2 && textLower.contains(t)) return true;
            } else {
                if (t.length() >= 4 && textLower.contains(t)) return true;
            }
        }
        return false;
    }

    private static String searchable(WikiPage p, boolean countryOnly) {
        StringBuilder sb = new StringBuilder();
        sb.append(normalize(p.title)).append(' ').append(normalize(p.desc)).append(' ');
        String ab = normalize(p.abstractText);
        if (ab.length() > 900) ab = ab.substring(0, 900);
        sb.append(ab).append(' ');
        for (Fact f : p.facts) {
            String label = f.label;
            if (!(label.contains("所属地区") || label.contains("地理位置") || label.contains("行政区类别")
                    || label.contains("下辖地区") || label.contains("所属洲") || label.contains("首都")
                    || label.contains("主要城市") || label.contains("国家代码") || label.contains("简称")
                    || label.contains("别名") || label.equals("面积") || label.equals("人口数量"))) {
                continue;
            }
            sb.append(normalize(f.value)).append(' ');
        }
        return sb.toString();
    }

    /** Raw API request; returns null when the lemma does not exist. */
    public static WikiPage query(String key) throws IOException {
        String url = API + Http.encode(key);
        Map<String, String> headers = new HashMap<>();
        headers.put("Accept", "application/json,text/plain,*/*");
        headers.put("Referer", "https://baike.baidu.com/");
        String body = requestWithRetry(url, headers);
        if (body == null) return null;
        String trimmed = body.trim();
        Diag.log("baike", "raw query='" + key + "' bytes=" + body.length() + " head="
                + trimmed.substring(0, Math.min(90, trimmed.length())));
        if (trimmed.isEmpty() || trimmed.charAt(0) != '{') return null;
        try {
            JSONObject j = new JSONObject(trimmed);
            if (j.has("errno")) return null;
            String title = Format.cleanHtml(j.optString("title", ""));
            if (title.isEmpty()) return null;
            WikiPage p = new WikiPage();
            p.query = key;
            p.title = title;
            p.desc = Format.cleanHtml(j.optString("desc", ""));
            p.abstractText = Format.cleanHtml(j.optString("abstract", ""));
            String image = j.optString("image", "");
            if (image.isEmpty()) image = j.optString("customImg", "");
            p.imageUrl = normalizeUrl(image);
            String src = j.optString("url", "");
            if (src.isEmpty()) src = j.optString("wapUrl", "");
            if (src.isEmpty()) src = "https://baike.baidu.com/item/" + Http.encode(title);
            p.sourceUrl = normalizeUrl(src);
            JSONArray card = j.optJSONArray("card");
            List<Fact> facts = new ArrayList<>();
            Set<String> seen = new LinkedHashSet<>();
            if (card != null) {
                for (int i = 0; i < card.length(); i++) {
                    JSONObject c = card.optJSONObject(i);
                    if (c == null) continue;
                    String name = Format.cleanHtml(c.optString("name", ""));
                    JSONArray vals = c.optJSONArray("value");
                    StringBuilder vb = new StringBuilder();
                    if (vals != null) {
                        for (int k = 0; k < vals.length(); k++) {
                            String v = Format.cleanHtml(vals.optString(k, ""));
                            if (v.isEmpty()) continue;
                            if (vb.length() > 0) vb.append("、");
                            vb.append(v);
                        }
                    }
                    String val = vb.toString().trim();
                    if (name.isEmpty() || val.isEmpty()) continue;
                    String dedupeKey = name + "\u0000" + val;
                    if (!seen.add(dedupeKey)) continue;
                    facts.add(new Fact(name, val));
                }
            }
            p.facts.addAll(facts);
            p.parseSections();
            return p;
        } catch (Exception e) {
            Diag.log("baike", "parse error for '" + key + "': " + e);
            throw new IOException("unexpected Baike response", e);
        }
    }

    /** Baidu occasionally resets rapid requests; retry a few times before giving up. */
    private static String requestWithRetry(String url, Map<String, String> headers) throws IOException {
        IOException last = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                return Http.getText(url, headers, 3000, 5000);
            } catch (Http.HttpException he) {
                last = he;
                if (he.code >= 400 && he.code < 500 && he.code != 429) throw he;
            } catch (IOException e) {
                last = e;
            }
            if (attempt < 1) {
                try {
                    Thread.sleep(350L);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new IOException("interrupted", ie);
                }
            }
        }
        Diag.log("baike", "requestWithRetry exhausted err=" + last);
        throw last != null ? last : new IOException("Baike request failed");
    }

    private static String normalizeUrl(String url) {
        if (url == null) return "";
        String u = Format.cleanHtml(url).trim();
        if (u.startsWith("//")) u = "https:" + u;
        if (u.startsWith("http://")) u = "https://" + u.substring(7);
        if (u.startsWith("https://")) return u;
        return "";
    }

    /** Strict validation used for Baike lookups. */
    public static boolean accept(WikiPage p, String role, Targets t, String query) {
        if (p == null) return false;
        if ("country".equals(role)) return relevantCountry(p, t, query);
        return relevantRegion(p, t, query, "region".equals(role));
    }

    /**
     * Slightly more forgiving validation for Wikipedia search results: search ranking
     * already does the fuzzy matching, so a city only needs its own name plus the
     * country to appear; a region needs its name (or core name) plus the country.
     */
    public static boolean acceptWiki(WikiPage p, String role, Targets t, String query) {
        if (p == null) return false;
        if ("country".equals(role)) return relevantCountry(p, t, query);
        if (looksLikePerson(p)) return false;
        String text = searchable(p, false);
        boolean countryHit = t.countries.isEmpty() || containsAny(text, t.countries);
        if ("region".equals(role)) {
            boolean regionHit = containsAny(text, t.regions);
            boolean titleHit = sameName(p.title, t.region) || (t.region != null && !t.region.isEmpty()
                    && normalize(p.title).contains(normalize(coreOf(t.region))));
            return (regionHit || titleHit) && (countryHit || sameName(p.title, t.country));
        }
        boolean cityHit = containsAny(text, t.cities) || sameName(p.title, t.city)
                || (t.city != null && !t.city.isEmpty() && normalize(p.title).contains(normalize(coreOf(t.city))));
        if (!cityHit) return false;
        if (countryHit) return true;
        return sameName(p.title, t.country) || (t.countries.isEmpty());
    }

    /** True when the page actually mentions the detected city/region. */
    public static boolean isRelevantCity(WikiPage p, PlaceData d) {
        if (p == null) return false;
        return relevantRegion(p, buildTargets(d), p.query, false);
    }
}
