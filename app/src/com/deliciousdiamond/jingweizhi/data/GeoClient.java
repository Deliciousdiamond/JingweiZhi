package com.deliciousdiamond.jingweizhi.data;

import android.content.Context;

import com.deliciousdiamond.jingweizhi.util.Diag;
import com.deliciousdiamond.jingweizhi.util.Format;
import com.deliciousdiamond.jingweizhi.util.T2S;

import org.json.JSONObject;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Resolve the current public IP to a location, with several providers as fallbacks. */
public final class GeoClient {
    private GeoClient() {}

    private static final Pattern ORG_ASN = Pattern.compile("^AS(\\d+)\\s*(.*)$", Pattern.CASE_INSENSITIVE);

    public static PlaceData resolve(Context context) throws IOException {
        long start = System.currentTimeMillis();
        IOException last = null;
        Diag.log("geo", "resolve start");
        Map<String, String> jsonHeaders = new HashMap<>();
        jsonHeaders.put("Accept", "application/json");

        // 1) ipwho.is supports zh-CN place names directly, which keeps the Chinese UI natural.
        try {
            String body = getQuickRetry("https://ipwho.is/?lang=zh-CN", jsonHeaders, 3800, 6000);
            PlaceData d = parseIpwho(new JSONObject(body), "ipwho.is");
            if (d != null) {
                d.applyOffline(OfflineCountries.get(context, d.countryCode));
                Diag.log("geo", "ipwho.is ok ip=" + d.ip + " country=" + d.country + " region=" + d.region
                        + " city=" + d.city + " lat=" + d.lat + " lon=" + d.lon + " tz=" + d.timezoneId);
                return d;
            }
            last = new IOException("ipwho.is returned no location");
        } catch (Exception e) {
            last = e instanceof IOException ? (IOException) e : new IOException(e);
            Diag.log("geo", "ipwho.is failed: " + last);
        }

        // 2) ipinfo.io
        try {
            String body = Http.getText("https://ipinfo.io/json", jsonHeaders, 3200, 5000);
            PlaceData d = parseIpinfo(new JSONObject(body), context);
            if (d != null) {
                localizeEnglishFallback(context, d);
                Diag.log("geo", "ipinfo.io ok ip=" + d.ip + " country=" + d.country + " region=" + d.region
                        + " city=" + d.city + " lat=" + d.lat + " lon=" + d.lon);
                return d;
            }
            last = new IOException("ipinfo.io returned no location");
        } catch (Exception e) {
            last = e instanceof IOException ? (IOException) e : new IOException(e);
            Diag.log("geo", "ipinfo.io failed: " + last);
        }

        // 3) api.ip.sb
        if (System.currentTimeMillis() - start > 14000) {
            throw last != null ? last : new IOException("IP 定位超时");
        }
        try {
            String body = Http.getText("https://api.ip.sb/geoip", jsonHeaders, 3200, 5000);
            PlaceData d = parseIpSb(new JSONObject(body), context);
            if (d != null) {
                localizeEnglishFallback(context, d);
                Diag.log("geo", "api.ip.sb ok ip=" + d.ip + " country=" + d.country + " region=" + d.region
                        + " city=" + d.city + " lat=" + d.lat + " lon=" + d.lon);
                return d;
            }
            last = new IOException("api.ip.sb returned no location");
        } catch (Exception e) {
            last = e instanceof IOException ? (IOException) e : new IOException(e);
            Diag.log("geo", "api.ip.sb failed: " + last);
        }

        Diag.log("geo", "all providers failed; last=" + last);
        throw last != null ? last : new IOException("IP 定位失败");
    }

    /** Retry once only when the first failure was quick (typically a reset connection). */
    private static String getQuickRetry(String url, Map<String, String> headers, int connectMs, int readMs)
            throws IOException {
        long t0 = System.currentTimeMillis();
        try {
            return Http.getText(url, headers, connectMs, readMs);
        } catch (IOException first) {
            if (System.currentTimeMillis() - t0 > 1500) throw first;
            return Http.getText(url, headers, connectMs, readMs);
        }
    }

    private static PlaceData parseIpwho(JSONObject j, String provider) throws IOException {
        if (j == null || !j.optBoolean("success", false)) {
            String msg = j == null ? "" : j.optString("message", "");
            throw new IOException("ipwho.is: " + (msg.isEmpty() ? "unsuccessful response" : msg));
        }
        PlaceData d = new PlaceData();
        d.geoProvider = provider;
        d.ip = j.optString("ip", "");
        if (d.ip.isEmpty()) throw new IOException("no IP in response");
        d.ipType = j.optString("type", d.ip.contains(":") ? "IPv6" : "IPv4");
        d.countryCode = j.optString("country_code", "").toUpperCase(Locale.ROOT);
        d.country = T2S.of(j.optString("country", ""));
        d.region = j.optString("region", "");
        d.region = T2S.of(d.region);
        d.city = j.optString("city", "");
        d.city = T2S.of(d.city);
        d.countryEn = "";
        d.regionEn = "";
        d.cityEn = "";
        d.postal = j.optString("postal", "");
        d.continentCode = j.optString("continent_code", "");
        d.continent = T2S.of(j.optString("continent", ""));
        if (d.continentCode.isEmpty()) d.continentCode = PlaceData.continentCodeForName(d.continent);
        if (d.continent.isEmpty()) d.continent = PlaceData.continentName(d.continentCode);
        if (j.has("latitude") && !j.isNull("latitude")) {
            d.lat = j.optDouble("latitude", 0);
            d.lon = j.optDouble("longitude", 0);
            d.hasCoords = Math.abs(d.lat) <= 90 && Math.abs(d.lon) <= 180;
        }
        d.callingCode = j.optString("calling_code", "");
        d.capital = T2S.of(j.optString("capital", ""));
        JSONObject flag = j.optJSONObject("flag");
        if (flag != null) d.flagEmoji = flag.optString("emoji", "");
        if (d.flagEmoji.isEmpty()) d.flagEmoji = flagFromCode(d.countryCode);
        JSONObject conn = j.optJSONObject("connection");
        if (conn != null) {
            int asn = conn.optInt("asn", 0);
            if (asn > 0) d.asn = String.valueOf(asn);
            d.isp = conn.optString("isp", "");
            d.org = conn.optString("org", "");
            d.domain = conn.optString("domain", "");
            if (d.isp.isEmpty()) d.isp = d.org;
        }
        JSONObject tz = j.optJSONObject("timezone");
        if (tz != null) {
            d.timezoneId = tz.optString("id", "");
            d.timezoneAbbr = tz.optString("abbr", "");
            d.timezoneUtc = tz.optString("utc", "");
            d.timezoneOffset = tz.optInt("offset", 0);
            d.timezoneDst = tz.optBoolean("is_dst", false);
        }
        fillZoneDerived(d);
        return d;
    }

    private static PlaceData parseIpinfo(JSONObject j, Context context) {
        if (j == null) return null;
        String ip = j.optString("ip", "");
        if (ip.isEmpty()) return null;
        PlaceData d = new PlaceData();
        d.geoProvider = "ipinfo.io";
        d.ip = ip;
        d.ipType = ip.contains(":") ? "IPv6" : "IPv4";
        d.countryCode = j.optString("country", "").toUpperCase(Locale.ROOT);
        d.city = j.optString("city", "");
        d.cityEn = d.city;
        d.region = j.optString("region", "");
        d.regionEn = d.region;
        d.postal = j.optString("postal", "");
        CountryInfo ci = OfflineCountries.get(context, d.countryCode);
        d.country = ci != null ? ci.name : j.optString("country", "");
        d.countryEn = j.optString("country", ci != null ? ci.nameEn : "");
        d.applyOffline(ci);
        String loc = j.optString("loc", "");
        if (loc.contains(",")) {
            String[] parts = loc.split(",");
            try {
                d.lat = Double.parseDouble(parts[0].trim());
                d.lon = Double.parseDouble(parts[1].trim());
                d.hasCoords = true;
            } catch (Exception ignored) {}
        }
        String org = j.optString("org", "");
        Matcher m = ORG_ASN.matcher(org.trim());
        if (m.matches()) {
            d.asn = m.group(1);
            d.isp = m.group(2).trim();
        } else {
            d.isp = org;
        }
        d.org = org;
        d.timezoneId = j.optString("timezone", "");
        if (!d.timezoneId.isEmpty()) {
            ZoneId z = Format.zone(d.timezoneId, 0);
            d.timezoneOffset = z.getRules().getOffset(Instant.now()).getTotalSeconds();
            d.timezoneUtc = Format.utcOffset(d.timezoneOffset);
            d.timezoneAbbr = z.getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
        }
        d.isp = d.isp.trim();
        return d;
    }

    private static PlaceData parseIpSb(JSONObject j, Context context) {
        if (j == null) return null;
        String ip = j.optString("ip", "");
        if (ip.isEmpty()) return null;
        PlaceData d = new PlaceData();
        d.geoProvider = "api.ip.sb";
        d.ip = ip;
        d.ipType = ip.contains(":") ? "IPv6" : "IPv4";
        d.countryCode = j.optString("country_code", "").toUpperCase(Locale.ROOT);
        d.city = j.optString("city", "");
        d.cityEn = d.city;
        d.region = j.optString("region", "");
        d.regionEn = d.region;
        CountryInfo ci = OfflineCountries.get(context, d.countryCode);
        d.country = ci != null ? ci.name : j.optString("country", "");
        d.countryEn = j.optString("country", ci != null ? ci.nameEn : "");
        d.applyOffline(ci);
        if (j.has("latitude") && !j.isNull("latitude")) {
            d.lat = j.optDouble("latitude", 0);
            d.lon = j.optDouble("longitude", 0);
            d.hasCoords = true;
        }
        d.isp = j.optString("isp", "");
        if (d.isp.isEmpty()) d.isp = j.optString("organization", "");
        if (d.isp.isEmpty()) d.isp = j.optString("asn_organization", "");
        d.org = j.optString("organization", "");
        int asn = j.optInt("asn", 0);
        if (asn > 0) d.asn = String.valueOf(asn);
        d.timezoneId = j.optString("timezone", "");
        d.timezoneOffset = j.optInt("offset", 0);
        d.timezoneUtc = Format.utcOffset(d.timezoneOffset);
        d.continentCode = j.optString("continent_code", ci != null ? ci.continentCode : "");
        d.continent = PlaceData.continentName(d.continentCode);
        if (d.timezoneId.isEmpty() && ci != null) d.timezoneId = "";
        fillZoneDerived(d);
        return d;
    }

    /** Convert fallback English names to Chinese where the offline dataset or pconline can help. */
    private static void localizeEnglishFallback(Context context, PlaceData d) {
        if ("CN".equalsIgnoreCase(d.countryCode) && needChineseLocalization(d)) {
            try {
                Map<String, String> headers = new HashMap<>();
                headers.put("Referer", "https://whois.pconline.com.cn/");
                headers.put("Accept", "application/json");
                String body = Http.getGbk("https://whois.pconline.com.cn/ipJson.jsp?json=true", headers, 3500, 5500).trim();
                int a = body.indexOf('{'), b = body.lastIndexOf('}');
                if (a >= 0 && b > a) {
                    JSONObject o = new JSONObject(body.substring(a, b + 1));
                    String pro = o.optString("pro", "").trim();
                    String city = o.optString("city", "").trim();
                    if (!pro.isEmpty() && !pro.equals("None")) d.region = pro;
                    if (!city.isEmpty() && !city.equals("None")) d.city = city;
                    d.region = T2S.of(d.region);
                    d.city = T2S.of(d.city);
                    Diag.log("geo", "pconline localized region=" + d.region + " city=" + d.city);
                }
            } catch (Exception e) {
                Diag.log("geo", "pconline failed: " + e);
                // keep the English fallback names
            }
        }
        // Clear English variants if they merely duplicate a now-Chinese value; they are only
        // displayed if they still add information.
        if (d.cityEn.equals(d.city)) d.cityEn = "";
        if (d.regionEn.equals(d.region)) d.regionEn = "";
    }

    private static boolean needChineseLocalization(PlaceData d) {
        return !Format.hasCjk(d.city) || !Format.hasCjk(d.region) || !Format.hasCjk(d.country);
    }

    private static void fillZoneDerived(PlaceData d) {
        if (!d.timezoneId.isEmpty()) {
            ZoneId z = Format.zone(d.timezoneId, d.timezoneOffset);
            int off = z.getRules().getOffset(Instant.now()).getTotalSeconds();
            d.timezoneOffset = off;
            if (d.timezoneUtc.isEmpty()) d.timezoneUtc = Format.utcOffset(off);
            if (d.timezoneAbbr.isEmpty()) d.timezoneAbbr = z.getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
        } else if (d.timezoneUtc.isEmpty()) {
            d.timezoneUtc = Format.utcOffset(d.timezoneOffset);
        }
    }

    private static String flagFromCode(String code) {
        if (code == null) return "";
        String c = code.trim().toUpperCase(Locale.ROOT);
        if (c.length() != 2 || !Character.isLetter(c.charAt(0)) || !Character.isLetter(c.charAt(1))) return "";
        return new String(Character.toChars(0x1F1E6 + c.charAt(0) - 'A'))
                + new String(Character.toChars(0x1F1E6 + c.charAt(1) - 'A'));
    }
}
