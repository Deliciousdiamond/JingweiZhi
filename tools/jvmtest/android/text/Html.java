package android.text;
public final class Html {
    public static final int FROM_HTML_MODE_LEGACY = 0;
    public static Spanned fromHtml(String source, int flags) { return new SpannedString(source); }
}
