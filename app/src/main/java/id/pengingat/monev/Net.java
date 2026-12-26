package id.pengingat.monev;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Map;

/** HTTP sederhana (HttpURLConnection) dengan batas waktu dan batas ukuran respons. */
final class Net {
    private Net() {}

    static final class Resp {
        final int code;
        final String body;
        final java.util.List<String> cookies = new java.util.ArrayList<String>();
        Resp(int code, String body) { this.code = code; this.body = body; }
    }

    static Resp request(String method, String url, Map<String, String> headers, String body, int timeoutMs)
            throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        try {
            h.setRequestMethod(method);
            h.setConnectTimeout(timeoutMs);
            h.setReadTimeout(timeoutMs);
            h.setInstanceFollowRedirects(true);
            h.setUseCaches(false);
            if (headers != null) {
                for (Map.Entry<String, String> e : headers.entrySet()) {
                    if (e.getValue() != null) h.setRequestProperty(e.getKey(), e.getValue());
                }
            }
            if (body != null) {
                byte[] b = body.getBytes("UTF-8");
                h.setDoOutput(true);
                h.setFixedLengthStreamingMode(b.length);
                OutputStream os = h.getOutputStream();
                try { os.write(b); } finally { os.close(); }
            }
            int code = h.getResponseCode();
            InputStream in = code >= 400 ? h.getErrorStream() : h.getInputStream();
            Resp r = new Resp(code, read(in, 400 * 1024));
            for (Map.Entry<String, java.util.List<String>> e : h.getHeaderFields().entrySet()) {
                if ("Set-Cookie".equalsIgnoreCase(e.getKey())) r.cookies.addAll(e.getValue());
            }
            return r;
        } finally {
            h.disconnect();
        }
    }

    static String read(InputStream in, int max) throws IOException {
        if (in == null) return "";
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0 && out.size() < max) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally {
            in.close();
        }
    }
}
