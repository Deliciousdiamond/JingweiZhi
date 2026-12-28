package android.text;
public class SpannedString implements Spanned {
    private final String s;
    public SpannedString(String s) { this.s = s == null ? "" : s; }
    public int length() { return s.length(); }
    public char charAt(int i) { return s.charAt(i); }
    public CharSequence subSequence(int a, int b) { return s.subSequence(a, b); }
    public String toString() { return s; }
}
