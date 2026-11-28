package id.pengingat.monev;

import android.content.Context;
import android.webkit.CookieManager;

import id.pengingat.monev.core.Detector;
import id.pengingat.monev.core.Plan;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Mencocokkan riwayat aplikasi dengan riwayat laporan di Monev (hanya MEMBACA).
 * Hari yang di Monev terbukti terisi ditandai "sudah" di aplikasi.
 */
final class Sync {
    private Sync() {}

    private static volatile boolean running;

    /** Jalankan di latar kalau sinkron terakhir lebih lama dari minAgeMs. */
    static void maybe(final Context ctx, long minAgeMs) {
        final Context c = ctx.getApplicationContext();
        if (running || Store.token(c) == null) return;
        long last = Store.sp(c).getLong("sync_time", 0);
        if (System.currentTimeMillis() - last < minAgeMs) return;
        new Thread(new Runnable() {
            @Override public void run() { Sync.run(c); }
        }, "pm-sync").start();
    }

    /** @return jumlah hari yang baru ditandai, atau -1 kalau gagal. Panggil dari thread latar. */
    static synchronized int run(Context c) {
        if (running) return 0;
        running = true;
        try {
            String tok = Store.token(c);
            if (tok == null) return -1;
            String base = Store.apiBase(c);
            if (base == null || !Detector.isMonevApi(base + "/")) base = Checker.DEFAULT_BASE;
            Plan.Config cfg = Store.config(c);
            String start = cfg.startDate != null ? cfg.startDate : "2000-01-01";
            String today = Plan.dateKey(System.currentTimeMillis());
            Map<String, String> h = new LinkedHashMap<String, String>();
            h.put("Authorization", "Bearer " + tok);
            h.put("Accept", "application/json, text/plain, */*");
            h.put("X-Requested-With", "XMLHttpRequest");
            h.put("Origin", "https://monev.maganghub.kemnaker.go.id");
            h.put("Referer", Store.MONEV_URL);
            String ua = Store.get(c, "ua", null);
            if (ua != null) h.put("User-Agent", ua);
            try {
                String ck = CookieManager.getInstance().getCookie(base);
                if (ck != null && ck.length() > 0) h.put("Cookie", ck);
            } catch (Throwable ignored) { }

            int marked = 0;
            String oldest = null;
            boolean reachedEnd = false;
            for (int page = 1; page <= 25; page++) {
                Net.Resp r = Net.request("GET", base + "/daily-logs?page=" + page, h, null, 8000);
                if (r.code == 401) {
                    Store.setCheck(c, "sesi habis", true);
                    return -1;
                }
                if (r.code < 200 || r.code > 299) {
                    return -1;
                }
                Store.sessionOk(c);
                Map<String, Boolean> hist = Detector.history(r.body);
                if (hist.isEmpty()) {
                    reachedEnd = true;
                    break;
                }
                String pageOldest = null;
                for (Map.Entry<String, Boolean> e : hist.entrySet()) {
                    String d = e.getKey();
                    if (pageOldest == null || d.compareTo(pageOldest) < 0) pageOldest = d;
                    if (!e.getValue() || d.compareTo(today) > 0) continue;
                    if (Store.status(c, d) == Plan.S_NONE) {
                        Store.markDone(c, d, "monev", "dari riwayat Monev");
                        marked++;
                        if (d.equals(today)) {
                            Notifs.cancelReminder(c);
                            Notifs.sudahTercatat(c);
                        }
                    }
                }
                if (oldest != null && pageOldest != null && pageOldest.compareTo(oldest) >= 0) break; // halaman berulang
                oldest = pageOldest;
                if (oldest != null && oldest.compareTo(start) <= 0) { reachedEnd = true; break; }
            }
            android.content.SharedPreferences.Editor ed = Store.sp(c).edit().putLong("sync_time", System.currentTimeMillis());
            // Hanya klaim cakupan kalau benar-benar ada data yang terbaca.
            if (oldest != null) ed.putString("synced_from", reachedEnd ? start : oldest);
            ed.apply();
            if (marked > 0) App.changed(c);
            return marked;
        } catch (Exception e) {
            return -1;
        } finally {
            running = false;
        }
    }

    /** Tanggal awal riwayat yang bisa dipercaya: hari pasang aplikasi atau cakupan sinkron Monev. */
    static String trackedFrom(Context c, String today) {
        String install = Store.get(c, "installday", today);
        String synced = Store.get(c, "synced_from", null);
        return synced != null && synced.compareTo(install) < 0 ? synced : install;
    }
}
