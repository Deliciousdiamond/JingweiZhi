import com.deliciousdiamond.jingweizhi.data.*;
import com.deliciousdiamond.jingweizhi.util.Format;
import com.deliciousdiamond.jingweizhi.util.T2S;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

public class LogicTest {
    static int failures = 0;
    static void check(boolean ok, String what) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }
    static CountryInfo country(JSONObject root, String code) throws Exception {
        JSONObject o = root.getJSONObject(code);
        CountryInfo c = new CountryInfo();
        c.code = code;
        c.name = o.optString("n", "");
        c.official = o.optString("o", c.name);
        c.nameEn = o.optString("en", "");
        c.officialEn = o.optString("oen", c.nameEn);
        c.capital = o.optString("c", "");
        c.continentCode = o.optString("rc", "");
        c.continent = o.optString("r", "");
        c.subregion = o.optString("s", "");
        c.currency = o.optString("cur", "");
        c.currencyCode = o.optString("cc", "");
        c.callingCode = o.optString("dial", "");
        c.iso3 = o.optString("ioc", "");
        c.flag = o.optString("f", "");
        c.kind = o.optString("k", "");
        c.area = o.optDouble("a", 0);
        c.hasArea = o.has("a") && !o.isNull("a");
        c.population = o.optLong("p", 0);
        c.hasPopulation = o.has("p") && !o.isNull("p");
        c.populationYear = o.optInt("py", 0);
        JSONArray l = o.optJSONArray("l");
        if (l != null) for (int i = 0; i < l.length(); i++) c.languages.add(l.optString(i));
        return c;
    }
    static PlaceData base(String cc, String country, String region, String city, String rawFlag) {
        PlaceData d = new PlaceData();
        d.ip = "203.0.113.9"; d.ipType = "IPv4";
        d.countryCode = cc; d.country = country; d.region = region; d.city = city;
        d.lat = 25.0330; d.lon = 121.5654; d.hasCoords = true;
        d.timezoneId = "Asia/Taipei"; d.timezoneOffset = 28800; d.timezoneUtc = "+08:00";
        d.capital = ""; d.flagEmoji = rawFlag;
        return d;
    }
    public static void main(String[] args) throws Exception {
        // 1. traditional -> simplified mapping
        String[][] t2s = {{"廣東省","广东省"},{"臺灣","台湾"},{"臺北市","台北市"},{"聖荷西","圣荷西"},{"昆士蘭州","昆士兰州"},{"東京都","东京都"},{"重慶市","重庆市"},{"內蒙古自治區","内蒙古自治区"},{"新疆維吾爾自治區","新疆维吾尔自治区"},{"香港特別行政區","香港特别行政区"},{"廣西壯族自治區","广西壮族自治区"}};
        for (String[] t : t2s) check(t[1].equals(T2S.of(t[0])), "T2S " + t[0] + " -> " + T2S.of(t[0]));

        // 2. province normalisation
        check("广东省".equals(PlaceData.normalizeRegionName("廣東省", "CN")), "normalize 廣東省/CN");
        check("广东省".equals(PlaceData.normalizeRegionName("广东", "CN")), "normalize 广东/CN");
        check("北京市".equals(PlaceData.normalizeRegionName("北京", "CN")), "normalize 北京/CN");
        check("内蒙古自治区".equals(PlaceData.normalizeRegionName("内蒙古", "CN")), "normalize 内蒙古/CN");
        check("广西壮族自治区".equals(PlaceData.normalizeRegionName("广西壮族自治区", "CN")), "normalize 广西/CN");
        check("台湾省".equals(PlaceData.normalizeRegionName("臺灣", "TW")), "normalize 臺灣/TW");
        check("中区社区发展理事会".equals(PlaceData.normalizeRegionName("中区社区发展理事会", "SG")), "foreign region untouched");

        // 3. offline asset special regions
        String asset = new String(Files.readAllBytes(Paths.get("app/assets/countries.json")), StandardCharsets.UTF_8);
        JSONObject countries = new JSONObject(asset);
        CountryInfo tw = country(countries, "TW"), hk = country(countries, "HK"), mo = country(countries, "MO"), cn = country(countries, "CN"), us = country(countries, "US"), sg = country(countries, "SG");
        check("中国台湾".equals(tw.name) && "中国台湾地区".equals(tw.official) && "🇨🇳".equals(tw.flag) && "tw".equals(tw.kind), "asset TW naming/flag/kind");
        check("中国香港".equals(hk.name) && "🇨🇳".equals(hk.flag) && hk.capital.isEmpty() && "sar".equals(hk.kind), "asset HK naming/flag/no capital");
        check("中国澳门".equals(mo.name) && "🇨🇳".equals(mo.flag) && mo.capital.isEmpty() && "sar".equals(mo.kind), "asset MO naming/flag/no capital");
        check(!tw.nameEn.contains("Republic") && !tw.officialEn.contains("Republic"), "asset TW English naming");

        // 4. PlaceData applyOffline + labels
        PlaceData d = base("TW", "臺灣", "臺灣", "臺北市", "🇹🇼");
        d.applyOffline(tw);
        check("中国台湾".equals(d.countryName()), "TW country override: " + d.countryName());
        check("🇨🇳".equals(d.flag()), "TW flag override");
        check("台湾省".equals(d.region), "TW region normalised: " + d.region);
        check("台北市".equals(d.city), "TW city simplified: " + d.city);
        check("台北".equals(d.heroCity()), "TW hero city");
        check("中国台湾".equals(d.heroOverline()), "TW overline: " + d.heroOverline());
        check("省会".equals(d.capitalRoleLabel()), "TW capital role");
        check("地区概览".equals(d.countrySectionLabel()) && "地区代码".equals(d.countryCodeLabel()), "TW section/code labels");
        String sum = d.autoSummary();
        check(sum.contains("中国台湾") && sum.contains("省会是台北") && !sum.contains("台湾，") && !sum.contains("首都") && !sum.contains("中华民国"), "TW autoSummary: " + sum);
        check(!"".equals(d.heroSubtitle()) && !d.heroSubtitle().toLowerCase().contains("taiwan"), "TW subtitle without foreign framing: " + d.heroSubtitle());

        PlaceData hkd = base("HK", "香港", "香港", "香港", "🇭🇰");
        hkd.applyOffline(hk);
        check("中国香港".equals(hkd.countryName()) && "🇨🇳".equals(hkd.flag()) && "香港特别行政区".equals(hkd.region), "HK override region/flag");
        check("香港".equals(hkd.heroCity()) && "中国香港".equals(hkd.heroOverline()), "HK hero labels: " + hkd.heroOverline() + " / " + hkd.heroCity());
        check(hkd.capitalName().isEmpty() && hkd.capitalRoleLabel().isEmpty(), "HK has no capital");
        check(!hkd.autoSummary().contains("首都"), "HK autoSummary no capital: " + hkd.autoSummary());

        PlaceData cnd = base("CN", "中国", "广东", "深圳", "🇨🇳");
        cnd.applyOffline(cn);
        check("广东省".equals(cnd.region) && "中国 · 广东省".equals(cnd.heroOverline()), "CN overline: " + cnd.heroOverline());
        check("国家概览".equals(cnd.countrySectionLabel()) && "首都".equals(cnd.capitalRoleLabel()), "CN standard labels");
        PlaceData usd = base("US", "美国", "加利福尼亞州", "聖荷西", "🇺🇸");
        usd.applyOffline(us);
        check("加利福尼亚州".equals(usd.region) && "圣荷西".equals(usd.city) && "美国 · 加利福尼亚州".equals(usd.heroOverline()), "US traditional -> simplified: " + usd.heroOverline() + " " + usd.city);
        check(usd.heroSubtitle().contains("°N") && usd.heroSubtitle().contains("°E"), "US subtitle falls back to coords: " + usd.heroSubtitle());

        // 5. cache round trip & versioning
        d.cityPage = new WikiPage(); d.cityPage.title = "台北市"; d.cityPage.provider = "维基百科"; d.cityPage.abstractText = "台北市是台湾省省会。";
        d.cityPage.facts.add(new Fact("人口", "250万")); d.cityPage.parseSections();
        String json = d.toJson().toString();
        PlaceData back = PlaceData.fromJson(new JSONObject(json));
        check(back != null && "维基百科".equals(back.cityPage.provider) && "台北市".equals(back.cityPage.title), "v2 cache roundtrip + provider");
        JSONObject old = new JSONObject(json); old.put("v", 1);
        check(PlaceData.fromJson(old) == null, "v1 cache rejected");
        back.applyOffline(tw);
        check("中国台湾".equals(back.countryName()) && "🇨🇳".equals(back.flag()) && "台湾省".equals(back.region), "cached TW re-enriched");

        // 6. live Baike lookups + validation (requires network)
        PlaceData sz = base("CN", "中国", "广东省", "深圳", "🇨🇳");
        sz.timezoneId = "Asia/Shanghai"; sz.lat = 22.5455; sz.lon = 114.0683; sz.applyOffline(cn);
        BaikeClient.Targets szt = BaikeClient.buildTargets(sz);
        BaikeClient.Session s1 = new BaikeClient.Session();
        WikiPage szCity = BaikeClient.fetchCity(sz, szt, s1);
        check(szCity != null && szCity.title.contains("深圳"), "live Baike city 深圳: " + (szCity == null ? "null" : szCity.title + " | " + szCity.desc));
        if (szCity != null) check(szCity.facts.size() > 5 && szCity.sections.size() >= 1, "live Baike 深圳 facts=" + szCity.facts.size() + " sections=" + szCity.sections.size());
        BaikeClient.Session s1c = new BaikeClient.Session();
        WikiPage szCountry = BaikeClient.fetchCountry(sz, szt, s1c);
        check(szCountry != null && szCountry.title.equals("中国"), "live Baike country 中国: " + (szCountry == null ? "null" : szCountry.title));

        PlaceData tpe = base("TW", "臺灣", "臺灣", "臺北市", "🇹🇼");
        tpe.applyOffline(tw);
        BaikeClient.Targets tpet = BaikeClient.buildTargets(tpe);
        java.util.List<String> tq = BaikeClient.countryQueries(tpe);
        check(!tq.isEmpty() && tq.get(0).equals("台湾省"), "TW country query starts with 台湾省: " + tq);
        WikiPage tpeCity = BaikeClient.fetchCity(tpe, tpet, new BaikeClient.Session());
        check(tpeCity != null && tpeCity.title.contains("台北"), "live Baike city 台北: " + (tpeCity == null ? "null" : tpeCity.title));
        WikiPage tpeCountry = BaikeClient.fetchCountry(tpe, tpet, new BaikeClient.Session());
        check(tpeCountry != null && tpeCountry.title.contains("台湾"), "live Baike country 台湾省: " + (tpeCountry == null ? "null" : tpeCountry.title + " | " + tpeCountry.desc));
        if (tpeCountry != null) {
            check(tpeCountry.desc.contains("中华人民共和国") || tpeCountry.abstractText.contains("中华人民共和国"), "TW Baike page has PRC framing: " + tpeCountry.desc);
            check(!tpeCountry.title.contains("文化震撼"), "TW book result rejected");
        }
        BaikeClient.Targets tpetRegion = tpet;
        check(BaikeClient.fetchRegion(tpe, tpetRegion, new BaikeClient.Session()) == null, "TW region skipped as duplicate of country");

        PlaceData hkData = base("HK", "香港", "香港", "香港", "🇭🇰");
        hkData.timezoneId = "Asia/Hong_Kong"; hkData.applyOffline(hk);
        WikiPage hkCountry = BaikeClient.fetchCountry(hkData, BaikeClient.buildTargets(hkData), new BaikeClient.Session());
        check(hkCountry != null && hkCountry.title.contains("香港"), "live Baike country 香港: " + (hkCountry == null ? "null" : hkCountry.title + " | " + hkCountry.desc));

        PlaceData tokyo = base("JP", "日本", "東京都", "東京都", "🇯🇵");
        tokyo.timezoneId = "Asia/Tokyo"; tokyo.lat = 35.6895; tokyo.lon = 139.6917;
        CountryInfo jp = country(countries, "JP");
        tokyo.applyOffline(jp);
        BaikeClient.Targets tt = BaikeClient.buildTargets(tokyo);
        WikiPage tokyoCity = BaikeClient.fetchCity(tokyo, tt, new BaikeClient.Session());
        check(tokyoCity != null && tokyoCity.title.equals("东京都"), "live Baike city 东京都: " + (tokyoCity == null ? "null" : tokyoCity.title));
        BaikeClient.Session tts = new BaikeClient.Session();
        WikiPage tokyoCountry = BaikeClient.fetchCountry(tokyo, tt, tts);
        check(tokyoCountry != null && tokyoCountry.title.equals("日本"), "live Baike country 日本: " + (tokyoCountry == null ? "null" : tokyoCountry.title));
        if (tokyoCity != null) {
            check(PlaceData.normalizeRegionName(tokyo.region, "JP").equals("东京都"), "JP region untouched by CN normalizer");
        }

        PlaceData ny = base("US", "美国", "纽约州", "纽约", "🇺🇸");
        ny.timezoneId = "America/New_York"; ny.applyOffline(us);
        WikiPage nyCity = BaikeClient.fetchCity(ny, BaikeClient.buildTargets(ny), new BaikeClient.Session());
        check(nyCity != null && nyCity.title.contains("纽约"), "live Baike city 纽约: " + (nyCity == null ? "null" : nyCity.title));
        PlaceData bcn = base("ES", "西班牙", "加泰罗尼亚自治区", "巴塞罗那", "🇪🇸");
        CountryInfo es = country(countries, "ES"); bcn.applyOffline(es);
        WikiPage bcnCity = BaikeClient.fetchCity(bcn, BaikeClient.buildTargets(bcn), new BaikeClient.Session());
        check(bcnCity != null && bcnCity.title.equals("巴塞罗那"), "live Baike city 巴塞罗那 avoids football club: " + (bcnCity == null ? "null" : bcnCity.title));

        // 7. Wikipedia client validation (no network required; build synthetic pages)
        WikiPage wiki = new WikiPage();
        wiki.provider = "维基百科"; wiki.title = "深圳市"; wiki.desc = "";
        wiki.abstractText = "深圳市，简称深，别称鹏城，是中华人民共和国广东省的地级市，位于中国华南地区。";
        wiki.parseSections();
        BaikeClient.Targets szt2 = BaikeClient.buildTargets(sz);
        check(BaikeClient.acceptWiki(wiki, "city", szt2, "深圳"), "wiki validation accepts 深圳市");
        WikiPage wrong = new WikiPage(); wrong.provider = "维基百科"; wrong.title = "米克尔·圣何塞"; wrong.abstractText = "米克尔·圣何塞是西班牙足球运动员。";
        check(!BaikeClient.acceptWiki(wrong, "city", BaikeClient.buildTargets(usd), "圣荷西"), "wiki validation rejects footballer");
        wiki.sourceUrl = "https://zh.wikipedia.org/wiki/深圳市";
        WikiPage wback = WikiPage.fromJson(wiki.toJson());
        check("维基百科".equals(wback.provider) && "深圳市".equals(wback.title), "wiki page JSON roundtrip");


        // 8. abstract content ends on a complete sentence (no UI ellipsis from a truncated API tail)
        WikiPage trimmed = new WikiPage();
        trimmed.abstractText = "深圳市是中国广东省的地级市。这里有很多科技企业。历史沿革：东晋设县，后来发展迅速，截至2025年人口很多，在太平...";
        trimmed.parseSections();
        String lastBody = trimmed.sections.get(trimmed.sections.size() - 1).body;
        check(!lastBody.endsWith("…") && !lastBody.endsWith("..."), "abstract tail has no ellipsis");
        check(lastBody.endsWith("。"), "abstract tail ends at a complete sentence: " + lastBody);
        check(lastBody.contains("东晋设县"), "abstract tail keeps complete preceding content");

        // 9. special regions never use the Wikipedia fallback target
        check(d.isSpecialRegion() && hkd.isSpecialRegion() && !sz.isSpecialRegion(), "special-region gating flags");

        System.out.println("\nRESULT failures=" + failures);
        if (failures > 0) System.exit(1);
    }
}
