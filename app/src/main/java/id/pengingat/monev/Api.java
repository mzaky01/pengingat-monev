package id.pengingat.monev;

import android.content.Context;
import android.webkit.CookieManager;

import id.pengingat.monev.core.Detector;
import id.pengingat.monev.core.Json;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/** Permintaan ke API Monev memakai sesi yang tersimpan. Hanya membaca, kecuali memperpanjang sesi login. */
final class Api {
    private Api() {}

    private static final long REFRESH_GAP_MS = 60000L;
    private static long refreshFailed;

    static String base(Context c) {
        String b = Store.apiBase(c);
        return b == null || !Detector.isMonevApi(b + "/") ? Checker.DEFAULT_BASE : b;
    }

    /** GET satu alamat API. 401 dicoba sekali lagi setelah sesi diperpanjang; tetap 401 = sesi habis. */
    static Net.Resp get(Context c, String path, int timeoutMs) throws IOException {
        String tok = Store.token(c);
        if (tok == null) throw new IOException("belum login");
        String url = base(c) + path;
        Net.Resp r = Net.request("GET", url, headers(c, url, tok), null, timeoutMs);
        if (r.code == 401 && refresh(c, tok, timeoutMs)) {
            r = Net.request("GET", url, headers(c, url, Store.token(c)), null, timeoutMs);
        }
        if (r.code == 401) Store.setCheck(c, "sesi habis", true);
        else if (r.code >= 200 && r.code < 300) Store.sessionOk(c);
        return r;
    }

    /** Sama seperti situs Monev: sesi diperpanjang dengan cookie login. true = token baru siap dipakai. */
    private static synchronized boolean refresh(Context c, String old, int timeoutMs) {
        String now = Store.token(c);
        if (now != null && !now.equals(old)) return true;
        // Halaman Monev yang sedang tampil memperpanjang sesinya sendiri; dua kali sekaligus bisa saling membatalkan.
        if (MonevActivity.isShown() || System.currentTimeMillis() - refreshFailed < REFRESH_GAP_MS) return false;
        String url = base(c) + "/auth/refresh";
        Map<String, String> h = headers(c, url, null);
        if (!h.containsKey("Cookie")) return false;
        try {
            Net.Resp r = Net.request("POST", url, h, null, timeoutMs);
            if (r.code >= 200 && r.code < 300) {
                CookieManager cm = CookieManager.getInstance();
                for (String ck : r.cookies) cm.setCookie(url, ck);
                cm.flush();
                Object o = Json.tryParse(r.body);
                Object t = o instanceof Map ? ((Map<?, ?>) o).get("access_token") : null;
                if (t instanceof String && ((String) t).length() > 20) {
                    Store.setToken(c, (String) t, null);
                    return Store.token(c) != null;
                }
            }
        } catch (IOException | RuntimeException e) {
            // jaringan putus: dianggap belum diperpanjang, dicoba lagi pada cek berikutnya
        }
        refreshFailed = System.currentTimeMillis();
        return false;
    }

    private static Map<String, String> headers(Context c, String url, String tok) {
        Map<String, String> h = new LinkedHashMap<String, String>();
        if (tok != null) h.put("Authorization", "Bearer " + tok);
        h.put("Accept", "application/json, text/plain, */*");
        h.put("X-Requested-With", "XMLHttpRequest");
        h.put("Origin", "https://monev.maganghub.kemnaker.go.id");
        h.put("Referer", Store.MONEV_URL);
        String ua = Store.get(c, "ua", null);
        if (ua != null) h.put("User-Agent", ua);
        try {
            String ck = CookieManager.getInstance().getCookie(url);
            if (ck != null && ck.length() > 0) h.put("Cookie", ck);
        } catch (RuntimeException ignored) {
            // komponen web sedang diperbarui: lanjut tanpa cookie
        }
        return h;
    }
}
