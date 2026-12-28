package com.deliciousdiamond.jingweizhi.data;

import org.json.JSONObject;

/** One label/value pair from a Baike infobox card. */
public final class Fact {
    public final String label;
    public final String value;

    public Fact(String label, String value) {
        this.label = label == null ? "" : label;
        this.value = value == null ? "" : value;
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("l", label);
            o.put("v", value);
        } catch (Exception ignored) {}
        return o;
    }

    public static Fact fromJson(JSONObject o) {
        if (o == null) return null;
        return new Fact(o.optString("l", ""), o.optString("v", ""));
    }
}
