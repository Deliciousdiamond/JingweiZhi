package com.deliciousdiamond.jingweizhi.data;

/** A headed paragraph inside a Baike abstract. */
public final class WikiSection {
    public final String heading;
    public final String body;

    public WikiSection(String heading, String body) {
        this.heading = heading == null ? "" : heading;
        this.body = body == null ? "" : body;
    }
}
