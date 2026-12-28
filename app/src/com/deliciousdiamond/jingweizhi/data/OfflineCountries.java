package com.deliciousdiamond.jingweizhi.data;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Iterator;

/** Loads the offline country dataset bundled in assets. */
public final class OfflineCountries {
    private static HashMap<String, CountryInfo> cache;

    private OfflineCountries() {}

    public static synchronized void ensure(Context context) {
        if (cache != null) return;
        HashMap<String, CountryInfo> map = new HashMap<>();
        try (InputStream in = context.getApplicationContext().getAssets().open("countries.json");
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            JSONObject root = new JSONObject(sb.toString());
            Iterator<String> it = root.keys();
            while (it.hasNext()) {
                String code = it.next();
                JSONObject o = root.optJSONObject(code);
                if (o == null) continue;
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
                c.currencySymbol = o.optString("cs", "");
                c.callingCode = o.optString("dial", "");
                c.iso3 = o.optString("ioc", "");
                c.flag = o.optString("f", "");
                c.kind = o.optString("k", "");
                c.area = o.optDouble("a", 0);
                c.hasArea = o.has("a") && !o.isNull("a");
                c.population = o.optLong("p", 0);
                c.hasPopulation = o.has("p") && !o.isNull("p");
                c.populationYear = o.optInt("py", 0);
                JSONArray langs = o.optJSONArray("l");
                if (langs != null) {
                    for (int i = 0; i < langs.length(); i++) {
                        String l = langs.optString(i, "");
                        if (!l.isEmpty()) c.languages.add(l);
                    }
                }
                map.put(code, c);
            }
        } catch (Exception ignored) {
            // The app still works without the offline dataset: live data covers the basics.
        }
        cache = map;
    }

    public static CountryInfo get(Context context, String code) {
        if (code == null || code.trim().isEmpty()) return null;
        ensure(context);
        return cache.get(code.trim().toUpperCase());
    }
}
