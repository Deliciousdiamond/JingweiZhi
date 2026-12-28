package com.deliciousdiamond.jingweizhi.data;

import com.deliciousdiamond.jingweizhi.util.Format;
import com.deliciousdiamond.jingweizhi.util.T2S;

import org.json.JSONObject;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Everything the UI needs to know about the place behind the current IP. */
public final class PlaceData {
    // Network / geolocation
    public String ip = "";
    public String ipType = "";
    public String city = "";
    public String region = "";
    public String country = "";
    public String countryCode = "";
    public String continentCode = "";
    public String continent = "";
    public String cityEn = "";
    public String regionEn = "";
    public String countryEn = "";
    public String postal = "";
    public String callingCode = "";
    public String capital = "";
    public String flagEmoji = "";
    public double lat = 0;
    public double lon = 0;
    public boolean hasCoords = false;
    public String timezoneId = "";
    public String timezoneAbbr = "";
    public String timezoneUtc = "";
    public int timezoneOffset = 0;
    public boolean timezoneDst = false;
    public String isp = "";
    public String org = "";
    public String asn = "";
    public String domain = "";
    public String geoProvider = "";

    // Encyclopedia
    public WikiPage cityPage;
    public WikiPage regionPage;
    public WikiPage countryPage;

    public long fetchedAt = 0;
    public String warning = "";

    /** Filled from the bundled dataset after parsing; not serialized into the cache. */
    public CountryInfo countryInfo;

    private static final String[][] CONTINENTS = {
            {"AS", "亚洲"}, {"EU", "欧洲"}, {"AF", "非洲"}, {"NA", "北美洲"},
            {"SA", "南美洲"}, {"OC", "大洋洲"}, {"AN", "南极洲"},
    };

    public static String continentName(String code) {
        if (code == null) return "";
        for (String[] pair : CONTINENTS) if (pair[0].equalsIgnoreCase(code)) return pair[1];
        return "";
    }

    public static String continentCodeForName(String name) {
        if (name == null) return "";
        String n = name.trim();
        if (n.equals("北美") || n.equals("北美洲")) return "NA";
        if (n.equals("南美") || n.equals("南美洲")) return "SA";
        if (n.equals("大洋洲") || n.equals("大洋洲地区")) return "OC";
        if (n.equals("南极洲") || n.equals("南极")) return "AN";
        for (String[] pair : CONTINENTS) if (pair[1].equals(n)) return pair[0];
        if (n.equals("Asia")) return "AS";
        if (n.equals("Europe")) return "EU";
        if (n.equals("Africa")) return "AF";
        if (n.equals("North America")) return "NA";
        if (n.equals("South America")) return "SA";
        if (n.equals("Oceania")) return "OC";
        if (n.equals("Antarctica")) return "AN";
        return "";
    }

    public void applyOffline(CountryInfo c) {
        this.countryInfo = c;
        if (c == null) return;
        // Normalise names first: geolocation providers occasionally return traditional
        // characters or variant spellings, which previously leaked into the UI.
        country = T2S.of(country).trim();
        region = T2S.of(region).trim();
        city = T2S.of(city).trim();
        capital = T2S.of(capital).trim();
        if (c.kind != null && !c.kind.isEmpty()) {
            // Hong Kong, Macao and Taiwan are regions of China, never separate countries
            // with their own flag or "capital".
            country = c.name;
            countryEn = c.nameEn;
            flagEmoji = c.flag;
            capital = c.capital;
            if (countryCode.trim().isEmpty()) countryCode = c.code;
        }
        if (country.trim().isEmpty()) country = c.name;
        if (countryEn.trim().isEmpty()) countryEn = c.nameEn;
        if (countryCode.trim().isEmpty()) countryCode = c.code;
        if (continentCode.trim().isEmpty()) continentCode = c.continentCode;
        if (continent.trim().isEmpty()) continent = continentName(continentCode);
        if (continent.trim().isEmpty()) continent = c.continent;
        if (callingCode.trim().isEmpty()) callingCode = c.callingCode;
        if (flagEmoji.trim().isEmpty()) flagEmoji = c.flag;
        if (capital.trim().isEmpty() && (c.kind == null || c.kind.isEmpty())) capital = c.capital;
        if (!region.isEmpty()) region = normalizeRegionName(region, c.code);
        if (isp.trim().isEmpty() && org.trim().isEmpty()) {
            isp = c.name + "网络";
        }
    }

    /** Map Chinese province names to one consistent simplified form. */
    public static String normalizeRegionName(String raw, String countryCode) {
        String r = T2S.of(Format.safe(raw)).trim();
        if (r.isEmpty()) return r;
        String cc = countryCode == null ? "" : countryCode.trim().toUpperCase(Locale.ROOT);
        if (!("CN".equals(cc) || "HK".equals(cc) || "MO".equals(cc) || "TW".equals(cc))) return r;
        String base = r;
        String[] suffixes = {"维吾尔自治区", "壮族自治区", "回族自治区", "特别行政区", "自治区", "省", "市"};
        for (String suffix : suffixes) {
            if (base.endsWith(suffix) && base.length() > suffix.length()) {
                base = base.substring(0, base.length() - suffix.length());
                break;
            }
        }
        String canonical = null;
        switch (base) {
            case "北京": canonical = "北京市"; break;
            case "天津": canonical = "天津市"; break;
            case "上海": canonical = "上海市"; break;
            case "重庆": canonical = "重庆市"; break;
            case "河北": case "山西": case "辽宁": case "吉林": case "黑龙江": case "江苏": case "浙江":
            case "安徽": case "福建": case "江西": case "山东": case "河南": case "湖北": case "湖南":
            case "广东": case "海南": case "四川": case "贵州": case "云南": case "陕西": case "甘肃":
            case "青海": case "台湾":
                canonical = base + "省"; break;
            case "内蒙古": canonical = "内蒙古自治区"; break;
            case "广西": canonical = "广西壮族自治区"; break;
            case "西藏": canonical = "西藏自治区"; break;
            case "宁夏": canonical = "宁夏回族自治区"; break;
            case "新疆": canonical = "新疆维吾尔自治区"; break;
            case "香港": canonical = "香港特别行政区"; break;
            case "澳门": canonical = "澳门特别行政区"; break;
            default: canonical = null;
        }
        return canonical != null ? canonical : r;
    }

    public boolean isSpecialRegion() {
        if (countryInfo != null && countryInfo.kind != null && !countryInfo.kind.isEmpty()) return true;
        String cc = countryCode == null ? "" : countryCode.trim().toUpperCase(Locale.ROOT);
        return "HK".equals(cc) || "MO".equals(cc) || "TW".equals(cc);
    }

    public String capitalRoleLabel() {
        if (isTaiwanRegion()) return "省会";
        if (isSar()) return "";
        return "首都";
    }

    private boolean isTaiwanRegion() {
        if (countryInfo != null) return "tw".equals(countryInfo.kind);
        return "TW".equalsIgnoreCase(countryCode);
    }

    private boolean isSar() {
        if (countryInfo != null) return "sar".equals(countryInfo.kind);
        return "HK".equalsIgnoreCase(countryCode) || "MO".equalsIgnoreCase(countryCode);
    }

    public String countrySectionLabel() {
        return isSpecialRegion() ? "地区概览" : "国家概览";
    }

    public String countryCodeLabel() {
        return isSpecialRegion() ? "地区代码" : "国家代码";
    }

    public String populationLabel() {
        return isSpecialRegion() ? "人口" : "国家人口";
    }

    public String areaLabel() {
        return isSpecialRegion() ? "面积" : "国土面积";
    }

    public String countryWikiLabel() {
        return isSpecialRegion() ? "地区百科" : "国家百科";
    }

    public String countryBlurbAreaLabel() {
        return isSpecialRegion() ? "面积" : "国土面积";
    }

    /** Adjust labels coming from Baike infoboxes for special regions of China. */
    public String prettyLabelFor(String rawLabel) {
        String p = Format.prettyLabel(rawLabel);
        if (isSpecialRegion()) {
            if ("国家代码".equals(p)) return "地区代码";
            if ("首都".equals(p)) {
                String role = capitalRoleLabel();
                return role.isEmpty() ? "首府" : role;
            }
        }
        return p;
    }

    public String countryBlurbCapital() {
        String role = capitalRoleLabel();
        String cap = capitalName();
        if (role.isEmpty() || cap.isEmpty()) return "";
        return role + "是" + cap;
    }

    public String countryName() {
        if (!country.trim().isEmpty()) return country.trim();
        if (countryInfo != null) return countryInfo.name;
        return countryCode;
    }

    public String countryOfficialName() {
        if (countryInfo != null && !countryInfo.official.trim().isEmpty()) return countryInfo.official;
        return countryName();
    }

    public String continentName() {
        String n = continentName(continentCode);
        if (!n.isEmpty()) return n;
        if (!continent.trim().isEmpty()) return continent.trim();
        if (countryInfo != null) return countryInfo.continent;
        return "";
    }

    public String capitalName() {
        if (!capital.trim().isEmpty()) return capital.trim();
        if (countryInfo != null) return countryInfo.capital;
        return "";
    }

    public String callingCodeLine() {
        String c = callingCode.trim();
        if (!c.isEmpty()) return c.startsWith("+") ? c : "+" + c;
        if (countryInfo != null) return countryInfo.callingCode;
        return "";
    }

    public String currencyLine() {
        if (countryInfo == null) return "";
        String cur = countryInfo.currency;
        String code = countryInfo.currencyCode;
        if (!cur.isEmpty() && !code.isEmpty()) return cur + " · " + code;
        return !cur.isEmpty() ? cur : code;
    }

    public String currencyName() {
        if (countryInfo == null) return "";
        return !countryInfo.currency.isEmpty() ? countryInfo.currency : countryInfo.currencyCode;
    }

    public String languagesLine(int max) {
        if (countryInfo == null || countryInfo.languages.isEmpty()) return "";
        List<String> l = countryInfo.languages;
        StringBuilder sb = new StringBuilder();
        int count = Math.min(max, l.size());
        for (int i = 0; i < count; i++) {
            if (i > 0) sb.append("、");
            sb.append(l.get(i));
        }
        if (l.size() > count) sb.append(" 等 ").append(l.size()).append(" 种");
        return sb.toString();
    }

    public String flag() {
        if (!flagEmoji.trim().isEmpty()) return flagEmoji.trim();
        if (countryInfo != null) return countryInfo.flag;
        return "";
    }

    /** Concise title used in the hero. Strips a trailing 市 for readability. */
    public String heroCity() {
        String c = city.trim();
        if (c.isEmpty()) c = region.trim();
        if (c.isEmpty()) c = countryName();
        if (c.endsWith("特别行政区") && c.length() > 4) c = c.substring(0, c.length() - 5);
        if (c.endsWith("市") && c.length() > 2) c = c.substring(0, c.length() - 1);
        return c;
    }

    public boolean showRegionInOverline() {
        String r = region.trim();
        if (r.isEmpty()) return false;
        String cn = countryName();
        if (samePlace(r, cn) || samePlace(r, city.trim())) return false;
        if (cn.startsWith("中国") && cn.length() > 2) {
            if (samePlace(r, cn.substring(2))) return false;
        }
        return true;
    }

    public String heroOverline() {
        List<String> parts = new ArrayList<>();
        String cn = countryName();
        if (!cn.isEmpty()) parts.add(cn);
        String r = region.trim();
        if (showRegionInOverline()) parts.add(r);
        if (parts.isEmpty() && !countryCode.isEmpty()) parts.add(countryCode);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append(" · ");
            sb.append(parts.get(i));
        }
        return sb.toString();
    }

    public String heroSubtitle() {
        WikiPage main = mainPage();
        if (main != null && !main.desc.trim().isEmpty()) return main.desc.trim();
        if (!cityEn.trim().isEmpty()) {
            List<String> en = new ArrayList<>();
            en.add(cityEn.trim());
            if (!regionEn.trim().isEmpty() && !samePlace(regionEn, cityEn) && !samePlace(regionEn, countryEn)) en.add(regionEn.trim());
            if (!countryEn.trim().isEmpty() && !samePlace(countryEn, cityEn)) en.add(countryEn.trim());
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < en.size(); i++) {
                if (i > 0) sb.append(", ");
                sb.append(en.get(i));
            }
            return sb.toString();
        }
        if (hasCoords) return Format.lat(lat) + " · " + Format.lon(lon);
        return "IP 归属地";
    }

    private static String coreName(String raw) {
        if (raw == null) return "";
        String x = T2S.of(raw).trim().toLowerCase(Locale.ROOT);
        if (x.startsWith("中国") && x.length() > 2) x = x.substring(2);
        String[] suffixes = {"特别行政区", "维吾尔自治区", "壮族自治区", "回族自治区", "自治区",
                "省", "市", "州", "县", "区", "都", "府"};
        for (String suffix : suffixes) {
            if (x.endsWith(suffix) && x.length() > suffix.length() + 1) {
                return x.substring(0, x.length() - suffix.length());
            }
        }
        return x;
    }

    private static boolean samePlace(String a, String b) {
        if (a == null || b == null) return false;
        String x = a.trim().toLowerCase(Locale.ROOT);
        String y = b.trim().toLowerCase(Locale.ROOT);
        if (x.isEmpty() || y.isEmpty()) return false;
        if (x.equals(y)) return true;
        return coreName(a).equals(coreName(b));
    }

    public String ipTypeLabel() {
        if (ipType == null || ipType.trim().isEmpty()) return ip.contains(":") ? "IPv6" : "IPv4";
        return ipType.trim();
    }

    public ZoneId zone() {
        return Format.zone(timezoneId, timezoneOffset);
    }

    public boolean hasWiki() {
        return cityPage != null || regionPage != null || countryPage != null;
    }

    public List<WikiPage> pages() {
        List<WikiPage> list = new ArrayList<>();
        if (cityPage != null) list.add(cityPage);
        if (regionPage != null) list.add(regionPage);
        if (countryPage != null) list.add(countryPage);
        return list;
    }

    public WikiPage mainPage() {
        if (cityPage != null) return cityPage;
        if (regionPage != null) return regionPage;
        return countryPage;
    }

    public String findFact(String... labels) {
        for (WikiPage p : pages()) {
            String v = p.factValue(labels);
            if (!v.isEmpty()) return v;
        }
        return "";
    }

    /** A short, factual introduction used when no Baike abstract is available. */
    public String autoSummary() {
        StringBuilder sb = new StringBuilder("你此刻的网络坐标位于");
        String cont = continentName();
        String cn = countryName();
        if (!cont.isEmpty()) sb.append(cont).append("的");
        sb.append(cn.isEmpty() ? "未知地区" : cn);
        if (showRegionInOverline()) sb.append(" · ").append(region.trim());
        if (!city.trim().isEmpty() && !samePlace(city, region) && !samePlace(city, cn)) {
            sb.append(" · ").append(city.trim());
        }
        sb.append("。");
        if (countryInfo != null) {
            String capPhrase = countryBlurbCapital();
            if (!capPhrase.isEmpty()) sb.append(capPhrase).append("，");
            if (!countryInfo.currency.isEmpty()) {
                sb.append("当地使用").append(countryInfo.currency);
                if (!countryInfo.currencyCode.isEmpty()) sb.append("（").append(countryInfo.currencyCode).append("）");
                sb.append("，");
            }
            String langs = languagesLine(3);
            if (!langs.isEmpty()) sb.append("主要语言包括").append(langs).append("，");
            if (countryInfo.hasPopulation) {
                sb.append(populationLabel()).append("约").append(Format.num(countryInfo.population));
                if (countryInfo.populationYear > 0) sb.append("（").append(countryInfo.populationYear).append("年）");
                sb.append("，");
            }
            if (countryInfo.hasArea) {
                sb.append(countryBlurbAreaLabel()).append("约").append(Format.area(countryInfo.area)).append("，");
            }
            // Replace the trailing comma with a full stop.
            if (sb.length() > 0 && sb.charAt(sb.length() - 1) == '，') sb.setCharAt(sb.length() - 1, '。');
        }
        if (sb.length() > 0 && sb.charAt(sb.length() - 1) != '。') sb.append("。");
        if (!timezoneId.trim().isEmpty() || timezoneOffset != 0) {
            String tzName = !timezoneId.trim().isEmpty() ? timezoneId.trim() : Format.utcOffset(timezoneOffset);
            sb.append("当地时区为 ").append(tzName).append("（").append(Format.utcOffsetShort(timezoneOffset)).append("）。");
        }
        return sb.toString();
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("v", 2);
            o.put("fetchedAt", fetchedAt);
            o.put("warning", warning);
            o.put("ip", ip);
            o.put("ipType", ipType);
            o.put("city", city);
            o.put("region", region);
            o.put("country", country);
            o.put("countryCode", countryCode);
            o.put("continentCode", continentCode);
            o.put("continent", continent);
            o.put("cityEn", cityEn);
            o.put("regionEn", regionEn);
            o.put("countryEn", countryEn);
            o.put("postal", postal);
            o.put("callingCode", callingCode);
            o.put("capital", capital);
            o.put("flagEmoji", flagEmoji);
            o.put("lat", lat);
            o.put("lon", lon);
            o.put("hasCoords", hasCoords);
            o.put("timezoneId", timezoneId);
            o.put("timezoneAbbr", timezoneAbbr);
            o.put("timezoneUtc", timezoneUtc);
            o.put("timezoneOffset", timezoneOffset);
            o.put("timezoneDst", timezoneDst);
            o.put("isp", isp);
            o.put("org", org);
            o.put("asn", asn);
            o.put("domain", domain);
            o.put("geoProvider", geoProvider);
            o.put("cityPage", cityPage == null ? JSONObject.NULL : cityPage.toJson());
            o.put("regionPage", regionPage == null ? JSONObject.NULL : regionPage.toJson());
            o.put("countryPage", countryPage == null ? JSONObject.NULL : countryPage.toJson());
        } catch (Exception ignored) {}
        return o;
    }

    public static PlaceData fromJson(JSONObject o) {
        if (o == null) return null;
        // Version 2 introduced corrected special-region labels, simplified names and wiki providers.
        if (o.optInt("v", 0) < 2) return null;
        PlaceData d = new PlaceData();
        d.fetchedAt = o.optLong("fetchedAt", 0);
        d.warning = o.optString("warning", "");
        d.ip = o.optString("ip", "");
        d.ipType = o.optString("ipType", "");
        d.city = o.optString("city", "");
        d.region = o.optString("region", "");
        d.country = o.optString("country", "");
        d.countryCode = o.optString("countryCode", "");
        d.continentCode = o.optString("continentCode", "");
        d.continent = o.optString("continent", "");
        d.cityEn = o.optString("cityEn", "");
        d.regionEn = o.optString("regionEn", "");
        d.countryEn = o.optString("countryEn", "");
        d.postal = o.optString("postal", "");
        d.callingCode = o.optString("callingCode", "");
        d.capital = o.optString("capital", "");
        d.flagEmoji = o.optString("flagEmoji", "");
        d.lat = o.optDouble("lat", 0);
        d.lon = o.optDouble("lon", 0);
        d.hasCoords = o.optBoolean("hasCoords", false);
        d.timezoneId = o.optString("timezoneId", "");
        d.timezoneAbbr = o.optString("timezoneAbbr", "");
        d.timezoneUtc = o.optString("timezoneUtc", "");
        d.timezoneOffset = o.optInt("timezoneOffset", 0);
        d.timezoneDst = o.optBoolean("timezoneDst", false);
        d.isp = o.optString("isp", "");
        d.org = o.optString("org", "");
        d.asn = o.optString("asn", "");
        d.domain = o.optString("domain", "");
        d.geoProvider = o.optString("geoProvider", "");
        d.cityPage = WikiPage.fromJson(o.optJSONObject("cityPage"));
        d.regionPage = WikiPage.fromJson(o.optJSONObject("regionPage"));
        d.countryPage = WikiPage.fromJson(o.optJSONObject("countryPage"));
        return d;
    }
}
