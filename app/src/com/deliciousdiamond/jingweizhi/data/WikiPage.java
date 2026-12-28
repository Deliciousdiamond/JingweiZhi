package com.deliciousdiamond.jingweizhi.data;

import com.deliciousdiamond.jingweizhi.util.Format;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A Baike lemma summary: short abstract, structured infobox and cover image. */
public final class WikiPage {
    public String role = ""; // city | region | country
    public String title = "";
    public String desc = "";
    public String abstractText = "";
    public String imageUrl = "";
    public String sourceUrl = "";
    public String query = "";
    /** Human-readable source, e.g. 百度百科 or 维基百科. */
    public String provider = "百度百科";
    public final List<Fact> facts = new ArrayList<>();
    public final List<WikiSection> sections = new ArrayList<>();

    private static final String[] SECTION_KEYS = {
            "名称由来", "历史沿革", "历史", "沿革", "地理环境", "地理位置", "位置境域", "地形地貌",
            "气候条件", "气候", "水文", "自然资源", "行政区划", "政治体制", "政治", "宪法",
            "国家象征", "国旗", "国歌", "首都", "政府", "议会", "司法", "政党", "军事",
            "对外关系", "外交政策", "外交", "经济状况", "经济", "农业", "工业", "服务业",
            "交通运输", "城市交通", "交通", "文化事业", "传统文化", "文化", "教育事业", "教育",
            "科技事业", "科技", "体育事业", "体育", "医疗卫生", "社会事业", "人口数量", "人口",
            "民族人口", "民族", "语言", "宗教", "旅游业", "旅游", "风景名胜", "著名景点",
            "世界遗产", "城市建设", "对外交流", "著名人物", "代表人物", "城市荣誉", "荣誉称号",
            "友好城市", "饮食", "民俗", "传统节日", "节日", "社会保障", "媒体", "通信",
            "财政", "金融", "贸易", "对外贸易", "资源", "能源", "环境", "生态", "动物", "植物"
    };

    private static final String KEY_ALT;
    private static final Pattern SECTION_PATTERN;

    static {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < SECTION_KEYS.length; i++) {
            if (i > 0) sb.append('|');
            sb.append(Pattern.quote(SECTION_KEYS[i]));
        }
        KEY_ALT = sb.toString();
        SECTION_PATTERN = Pattern.compile("(?:^|(?<=[。；！？\\n]))(" + KEY_ALT + ")[：:]");
    }

    public void parseSections() {
        sections.clear();
        String text = Format.safe(abstractText).trim();
        if (text.isEmpty()) return;
        Matcher m = SECTION_PATTERN.matcher(text);
        int last = 0;
        String pendingHeading = "";
        boolean found = false;
        while (m.find()) {
            String body = text.substring(last, m.start()).trim();
            if (!body.isEmpty()) {
                sections.add(new WikiSection(pendingHeading, cleanBody(body)));
            }
            pendingHeading = m.group(1);
            last = m.end();
            found = true;
        }
        String tail = text.substring(last).trim();
        if (!tail.isEmpty()) {
            sections.add(new WikiSection(found ? pendingHeading : "", cleanBody(tail)));
        } else if (!found && !text.isEmpty()) {
            sections.add(new WikiSection("", cleanBody(text)));
        }
    }

    private static String cleanBody(String body) {
        String b = body.trim();
        // The card API returns a hard-truncated abstract that ends in "...". Rather than
        // showing an ellipsis (or a half-finished word), end on the last complete sentence.
        // The UI labels this as an excerpt and links to the full entry.
        if (b.endsWith("...") || b.endsWith("…")) {
            b = b.replaceAll("[.…]+$", "").trim();
            int cut = Math.max(b.lastIndexOf('。'), Math.max(b.lastIndexOf('！'), b.lastIndexOf('？')));
            if (cut >= 0) {
                b = b.substring(0, cut + 1);
            } else {
                // No full stop in this final fragment: close the last complete clause instead.
                int comma = Math.max(b.lastIndexOf('，'), Math.max(b.lastIndexOf('；'), b.lastIndexOf('、')));
                if (comma >= 4) b = b.substring(0, comma) + "。";
            }
        }
        return b;
    }

    public Fact findFact(String... labels) {
        for (String label : labels) {
            for (Fact f : facts) {
                if (label.equals(f.label)) return f;
            }
        }
        return null;
    }

    public String factValue(String... labels) {
        Fact f = findFact(labels);
        return f == null ? "" : f.value;
    }

    /** Facts de-duplicated by label, in original order. */
    public List<Fact> uniqueFacts() {
        Map<String, Fact> map = new LinkedHashMap<>();
        for (Fact f : facts) {
            if (f.label.isEmpty() || f.value.isEmpty()) continue;
            if (!map.containsKey(f.label)) map.put(f.label, f);
        }
        return new ArrayList<>(map.values());
    }

    public String providerOr() {
        return provider == null || provider.trim().isEmpty() ? "百度百科" : provider.trim();
    }

    public String plainText() {
        StringBuilder sb = new StringBuilder();
        if (!desc.isEmpty()) sb.append(desc).append('\n');
        if (!abstractText.isEmpty()) sb.append(abstractText);
        return sb.toString().trim();
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("role", role);
            o.put("title", title);
            o.put("desc", desc);
            o.put("abstract", abstractText);
            o.put("image", imageUrl);
            o.put("source", sourceUrl);
            o.put("query", query);
            o.put("provider", provider);
            JSONArray arr = new JSONArray();
            for (Fact f : facts) arr.put(f.toJson());
            o.put("facts", arr);
        } catch (Exception ignored) {}
        return o;
    }

    public static WikiPage fromJson(JSONObject o) {
        if (o == null || o == JSONObject.NULL) return null;
        WikiPage p = new WikiPage();
        p.role = o.optString("role", "");
        p.title = o.optString("title", "");
        p.desc = o.optString("desc", "");
        p.abstractText = o.optString("abstract", "");
        p.imageUrl = o.optString("image", "");
        p.sourceUrl = o.optString("source", "");
        p.query = o.optString("query", "");
        p.provider = o.optString("provider", "百度百科");
        JSONArray arr = o.optJSONArray("facts");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                Fact f = Fact.fromJson(arr.optJSONObject(i));
                if (f != null) p.facts.add(f);
            }
        }
        p.parseSections();
        return p;
    }
}
