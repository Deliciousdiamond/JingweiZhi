package com.deliciousdiamond.jingweizhi.util;

import android.text.Html;

import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Date;
import java.util.Locale;

/** Formatting helpers shared by the screens. */
public final class Format {
    private Format() {}

    private static final String[] WEEKDAYS = {"星期日", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六"};
    private static final String[] WEEKDAYS_SHORT = {"周日", "周一", "周二", "周三", "周四", "周五", "周六"};

    public static String num(long n) {
        if (n >= 100_000_000L) return trim(String.format(Locale.CHINA, "%.2f", n / 100_000_000.0)) + " 亿";
        if (n >= 10_000L) return trim(String.format(Locale.CHINA, "%.2f", n / 10_000.0)) + " 万";
        return String.format(Locale.CHINA, "%,d", n);
    }

    public static String area(double km2) {
        if (km2 >= 10_000) return trim(String.format(Locale.CHINA, "%.1f", km2 / 10_000.0)) + " 万 km²";
        if (km2 >= 100) return trim(String.format(Locale.CHINA, "%.1f", km2)) + " km²";
        return trim(String.format(Locale.CHINA, "%.2f", km2)) + " km²";
    }

    private static String trim(String s) {
        if (s.indexOf('.') < 0) return s;
        s = s.replaceAll("0+$", "");
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        return s;
    }

    public static String coord(double lat, double lon) {
        return Math.abs(lat) > 90 || Math.abs(lon) > 180 ? "—" : lat(lat) + "  " + lon(lon);
    }

    public static String lat(double lat) {
        return String.format(Locale.US, "%.4f°%s", Math.abs(lat), lat >= 0 ? "N" : "S");
    }

    public static String lon(double lon) {
        return String.format(Locale.US, "%.4f°%s", Math.abs(lon), lon >= 0 ? "E" : "W");
    }

    public static String latShort(double lat) {
        return String.format(Locale.US, "%.2f°%s", Math.abs(lat), lat >= 0 ? "N" : "S");
    }

    public static String lonShort(double lon) {
        return String.format(Locale.US, "%.2f°%s", Math.abs(lon), lon >= 0 ? "E" : "W");
    }

    public static String dms(double lat, double lon) {
        return dms(lat, true) + "  " + dms(lon, false);
    }

    private static String dms(double value, boolean isLat) {
        char hemi = isLat ? (value >= 0 ? 'N' : 'S') : (value >= 0 ? 'E' : 'W');
        double v = Math.abs(value);
        int deg = (int) v;
        double minF = (v - deg) * 60;
        int min = (int) minF;
        int sec = (int) Math.round((minF - min) * 60);
        if (sec == 60) { sec = 0; min++; }
        if (min == 60) { min = 0; deg++; }
        return String.format(Locale.US, "%d°%02d′%02d″%c", deg, min, sec, hemi);
    }

    public static String utcOffset(int seconds) {
        int a = Math.abs(seconds);
        return String.format(Locale.US, "UTC%s%02d:%02d", seconds >= 0 ? "+" : "-", a / 3600, (a % 3600) / 60);
    }

    public static String utcOffsetShort(int seconds) {
        int a = Math.abs(seconds);
        if (a % 3600 == 0) return String.format(Locale.US, "UTC%s%d", seconds >= 0 ? "+" : "-", a / 3600);
        return String.format(Locale.US, "UTC%s%d:%02d", seconds >= 0 ? "+" : "-", a / 3600, (a % 3600) / 60);
    }

    /** Parse an IANA id, falling back to the supplied UTC offset if the id is missing or unknown. */
    public static ZoneId zone(String id, int offsetSeconds) {
        if (id != null && !id.trim().isEmpty()) {
            try {
                return ZoneId.of(id.trim());
            } catch (Exception ignored) {
                // fall through to a fixed offset
            }
        }
        try {
            return ZoneOffset.ofTotalSeconds(offsetSeconds);
        } catch (Exception e) {
            return ZoneOffset.UTC;
        }
    }

    public static String dateCn(ZonedDateTime t) {
        return (t.getMonthValue()) + "月" + t.getDayOfMonth() + "日 · " + WEEKDAYS[t.getDayOfWeek().getValue() % 7];
    }

    public static String dateShort(ZonedDateTime t) {
        return t.getMonthValue() + "月" + t.getDayOfMonth() + "日 " + WEEKDAYS_SHORT[t.getDayOfWeek().getValue() % 7];
    }

    public static String timeDiff(ZoneId zone) {
        int diff = zone.getRules().getOffset(Instant.now()).getTotalSeconds()
                - ZoneId.systemDefault().getRules().getOffset(Instant.now()).getTotalSeconds();
        if (diff == 0) return "与设备时区一致";
        boolean ahead = diff > 0;
        int a = Math.abs(diff);
        int h = a / 3600, m = (a % 3600) / 60;
        StringBuilder sb = new StringBuilder(ahead ? "比设备快 " : "比设备慢 ");
        if (h > 0) sb.append(h).append(" 小时");
        if (m > 0) {
            if (h > 0) sb.append(" ");
            sb.append(m).append(" 分");
        }
        return sb.toString();
    }

    public static String cleanHtml(String input) {
        if (input == null) return "";
        String s = input;
        s = s.replaceAll("(?is)<sup[^>]*>.*?</sup>", "");
        s = s.replaceAll("(?is)<(script|style)[^>]*>.*?</\\1>", "");
        s = s.replaceAll("(?i)<br\\s*/?>", " ");
        s = s.replaceAll("(?s)<[^>]+>", "");
        try {
            s = Html.fromHtml(s, Html.FROM_HTML_MODE_LEGACY).toString();
        } catch (Exception ignored) {
            // keep the stripped text if the HTML decoder is unhappy
        }
        s = s.replace('\u00A0', ' ').replaceAll("\\s+", " ").trim();
        return s;
    }

    public static String prettyLabel(String label) {
        if (label == null) return "";
        switch (label) {
            case "人口数量": return "人口";
            case "国土面积": return "面积";
            case "气候条件": return "气候";
            case "电话区号": return "区号";
            case "国际电话区号": return "国际区号";
            case "行政区划代码": return "区划代码";
            case "官方语言": return "官方语言";
            case "国家代码": return "国家代码";
            default: return label;
        }
    }

    public static String timeAgo(long time) {
        long d = System.currentTimeMillis() - time;
        if (d < 0) d = 0;
        if (d < 90_000) return "刚刚";
        if (d < 3_600_000) return (d / 60_000) + " 分钟前";
        if (d < 86_400_000L) return (d / 3_600_000) + " 小时前";
        return (d / 86_400_000L) + " 天前";
    }

    public static String clockDate(long time) {
        return new SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(new Date(time));
    }

    public static boolean hasCjk(String s) {
        if (s == null) return false;
        for (int i = 0; i < s.length(); i++) {
            Character.UnicodeBlock b = Character.UnicodeBlock.of(s.charAt(i));
            if (b == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS
                    || b == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A
                    || b == Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS) return true;
        }
        return false;
    }

    public static String safe(String s) {
        return s == null ? "" : s;
    }

    public static String nonEmpty(String a, String b) {
        return a != null && !a.trim().isEmpty() ? a : (b == null ? "" : b);
    }

    public static String removeSuffix(String s, String... suffixes) {
        if (s == null) return "";
        String out = s.trim();
        for (String suffix : suffixes) {
            if (out.endsWith(suffix) && out.length() > suffix.length() + 1) {
                return out.substring(0, out.length() - suffix.length());
            }
        }
        return out;
    }
}
