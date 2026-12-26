package id.pengingat.monev;

import android.content.Context;

import id.pengingat.monev.core.Detector;

/**
 * Cek status absen hari ini langsung ke API Monev memakai sesi yang tersimpan saat kamu login
 * di dalam aplikasi. Hanya MEMBACA data milikmu sendiri; tidak pernah mengirim absen.
 */
final class Checker {
    private Checker() {}

    static final String DEFAULT_BASE = "https://monev-api.maganghub.kemnaker.go.id/api/v1";

    /** Seperti check, tapi paling lama batasMs: DNS atau jaringan yang menggantung tidak boleh menahan jalur alarm. */
    static Detector.Result checkBatas(final Context c, final String today, long batasMs) {
        final java.util.concurrent.atomic.AtomicReference<Detector.Result> hasil =
                new java.util.concurrent.atomic.AtomicReference<Detector.Result>();
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                try {
                    hasil.set(check(c, today));
                } catch (RuntimeException e) {
                    // cek gagal: sama dengan tidak bisa dicek (null), alarm tetap berjalan
                }
            }
        }, "pm-cek");
        t.setDaemon(true);
        t.start();
        try {
            t.join(batasMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return t.isAlive() ? null : hasil.get();
    }

    /** @return hasil analisis, atau null bila tidak bisa dicek (tanpa sesi, sesi habis, jaringan). */
    static Detector.Result check(Context c, String today) {
        if (Store.token(c) == null) return null;
        String path = "/daily-logs?page=1", url = Api.base(c) + path;
        try {
            Net.Resp r = Api.get(c, path, 5000);
            if (r.code == 401) return null;
            if (r.code >= 200 && r.code < 300) Store.sp(c).edit().putLong("chk_ok", System.currentTimeMillis()).apply();
            Detector.Result res = Detector.analyze(url, "GET", r.code, "", r.body, today);
            String s = res.done ? "sudah" : (res.relevant ? "belum" : "tak terbaca (HTTP " + r.code + ")");
            Store.setCheck(c, s, false);
            return res;
        } catch (Exception e) {
            Store.setCheck(c, "gagal (" + e.getClass().getSimpleName() + ")", false);
            return null;
        }
    }
}
