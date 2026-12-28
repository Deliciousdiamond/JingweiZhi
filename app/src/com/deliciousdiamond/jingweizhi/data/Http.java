package com.deliciousdiamond.jingweizhi.data;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Tiny HTTP helper on top of HttpURLConnection. HTTPS only. */
public final class Http {
    public static final String UA =
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/120.0.0.0 Mobile Safari/537.36";
    private static final Charset GBK = Charset.forName("GBK");

    private Http() {}

    public static final class HttpException extends IOException {
        public final int code;

        public HttpException(int code, String message) {
            super(message);
            this.code = code;
        }
    }

    public static String encode(String s) {
        try {
            return URLEncoder.encode(s == null ? "" : s, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            return s;
        }
    }

    public static String getText(String url, Map<String, String> headers, int connectMs, int readMs) throws IOException {
        return new String(getBytes(url, headers, connectMs, readMs), StandardCharsets.UTF_8);
    }

    public static String getGbk(String url, Map<String, String> headers, int connectMs, int readMs) throws IOException {
        return new String(getBytes(url, headers, connectMs, readMs), GBK);
    }

    /** Fetch with a couple of retries for transient connection errors. */
    public static String getTextRetry(String url, Map<String, String> headers, int connectMs, int readMs, int attempts)
            throws IOException {
        IOException last = null;
        for (int i = 0; i < attempts; i++) {
            try {
                return getText(url, headers, connectMs, readMs);
            } catch (HttpException e) {
                last = e;
                if (e.code >= 400 && e.code < 500) throw e; // do not hammer a rejected request
            } catch (IOException e) {
                last = e;
            }
            if (i + 1 < attempts) {
                try {
                    Thread.sleep(280L * (i + 1));
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new IOException("interrupted", ie);
                }
            }
        }
        throw last != null ? last : new IOException("request failed");
    }

    public static byte[] getBytes(String url, Map<String, String> headers, int connectMs, int readMs) throws IOException {
        URL u = new URL(url);
        String protocol = u.getProtocol();
        if (!"https".equalsIgnoreCase(protocol)) {
            throw new IOException("HTTPS is required: " + url);
        }
        HttpURLConnection conn = (HttpURLConnection) u.openConnection();
        conn.setConnectTimeout(connectMs);
        conn.setReadTimeout(readMs);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestMethod("GET");
        conn.setRequestProperty("User-Agent", UA);
        conn.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.5");
        // Ask for an uncompressed body: some OEM HttpURLConnection stacks do not
        // transparently decode gzip, which would turn JSON into unreadable bytes.
        conn.setRequestProperty("Accept-Encoding", "identity");
        if (headers != null) {
            for (Map.Entry<String, String> e : headers.entrySet()) {
                conn.setRequestProperty(e.getKey(), e.getValue());
            }
        }
        try {
            int code = conn.getResponseCode();
            InputStream in;
            if (code >= 200 && code < 300) {
                in = conn.getInputStream();
            } else {
                in = conn.getErrorStream();
                String body = readAll(in, 2048);
                throw new HttpException(code, "HTTP " + code + " for " + u.getHost() + (body.isEmpty() ? "" : ": " + body));
            }
            try {
                return readBytes(in);
            } finally {
                if (in != null) in.close();
            }
        } finally {
            conn.disconnect();
        }
    }

    public static byte[] readBytes(InputStream in) throws IOException {
        if (in == null) return new byte[0];
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        return out.toByteArray();
    }

    private static String readAll(InputStream in, int limit) {
        if (in == null) return "";
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[1024];
            int n, total = 0;
            while ((n = in.read(buf)) != -1 && total < limit) {
                int take = Math.min(n, limit - total);
                out.write(buf, 0, take);
                total += take;
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        } finally {
            try { in.close(); } catch (IOException ignored) {}
        }
    }
}
