package id.pengingat.monev;

import android.content.Context;
import android.content.SharedPreferences;

import id.pengingat.monev.core.LiburMonev;
import id.pengingat.monev.core.Plan;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Libur, hari kerja, dan masa magang dari MagangHub. Data lama tetap dipakai bila pembacaan baru gagal. */
final class Kalender {
    private Kalender() {}

    static final long SYNC_MS = 6 * 3600000L;
    private static final long RETRY_MS = 5 * 60000L;
    private static final int PAGE_SIZE = 100, MAX_PAGES = 20;

    private static volatile boolean running;

    static boolean stale(Context c, long maxAgeMs) {
        if (Store.token(c) == null) return false;
        SharedPreferences p = Store.sp(c);
        long now = System.currentTimeMillis();
        long tried = p.getLong("mh_try", 0);
        String today = Plan.dateKey(now);
        if (tried <= now && now - tried < RETRY_MS && today.equals(Plan.dateKey(tried))) return false;
        long done = p.getLong("mh_time", 0);
        return done > now || now - done >= maxAgeMs || !today.equals(p.getString("mh_day", null));
    }

    static void maybe(Context ctx, long maxAgeMs) {
        if (!running && stale(ctx, maxAgeMs)) start(ctx);
    }

    static Thread start(Context ctx) {
        final Context c = ctx.getApplicationContext();
        Thread t = new Thread(new Runnable() {
            @Override public void run() { sync(c); }
        }, "pm-kalender");
        t.start();
        return t;
    }

    /** Jalankan di thread sendiri, tunggu paling lama batasMs. Thread dikembalikan supaya bisa ditunggu lagi. */
    static Thread todayWithin(final Context c, long batasMs) {
        Thread t = new Thread(new Runnable() {
            @Override public void run() { today(c); }
        }, "pm-libur");
        t.setDaemon(true);
        t.start();
        await(t, batasMs);
        return t;
    }

    static void await(Thread t, long ms) {
        try {
            t.join(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Tanya beranda MagangHub apakah hari ini libur. false = tidak terbaca. */
    static boolean today(Context c) {
        try {
            String day = Plan.dateKey(System.currentTimeMillis());
            Net.Resp r = Api.get(c, "/users/me/home", 5000);
            return r.code >= 200 && r.code < 300 && saveToday(c, day, r.body);
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    /** Simpan jawaban beranda untuk tanggal day; diabaikan bila harinya sudah berganti. */
    static boolean saveToday(Context c, String day, String body) {
        LiburMonev.Today t = LiburMonev.today(body);
        if (t == null || !day.equals(Plan.dateKey(System.currentTimeMillis()))) return false;
        int before = kind(c, day);
        Store.sp(c).edit().putString("mh_day", day).putInt("mh_day_kind", t.kind).putString("mh_day_name", t.name).commit();
        settle(c, day, before);
        return true;
    }

    /** Ambil semuanya. Profil dan daftar libur hanya disimpan bila seluruhnya terbaca. */
    static boolean sync(Context c) {
        synchronized (Kalender.class) {
            if (running) return false;
            running = true;
        }
        try {
            Store.sp(c).edit().putLong("mh_try", System.currentTimeMillis()).apply();
            if (Store.token(c) == null) return false;
            today(c);
            Net.Resp me = Api.get(c, "/users/me", 8000);
            LiburMonev.Profile p = ok(me) ? LiburMonev.profile(me.body) : null;
            if (p == null) return false;
            List<LiburMonev.Row> rows = new ArrayList<LiburMonev.Row>();
            int seen = 0, total = Integer.MAX_VALUE;
            for (int page = 1; seen < total; page++) {
                if (page > MAX_PAGES) return false;
                Net.Resp r = Api.get(c, "/holidays?page=" + page + "&limit=" + PAGE_SIZE, 8000);
                LiburMonev.Page pg = ok(r) ? LiburMonev.page(r.body) : null;
                if (pg == null || pg.raw == 0 && seen < pg.total) return false;
                rows.addAll(pg.rows);
                seen += pg.raw;
                total = pg.total;
            }
            if (Store.token(c) == null) return false;   // sesi dilupakan di tengah jalan
            String day = Plan.dateKey(System.currentTimeMillis());
            int before = kind(c, day);
            SharedPreferences.Editor e = Store.sp(c).edit()
                    .putString("mh_holidays", LiburMonev.save(LiburMonev.filter(rows, p)))
                    .putString("mh_off", p.workdays)
                    .putLong("mh_time", System.currentTimeMillis());
            if (p.start != null) e.putString("mh_start", p.start); else e.remove("mh_start");
            if (p.end != null) e.putString("mh_end", p.end); else e.remove("mh_end");
            e.commit();
            settle(c, day, before);
            return true;
        } catch (IOException | RuntimeException e) {
            return false;
        } finally {
            running = false;
            App.changed(c);
        }
    }

    private static boolean ok(Net.Resp r) { return r.code >= 200 && r.code < 300; }

    private static int kind(Context c, String day) { return Store.config(c).kind(day); }

    /** Jenis hari ini berubah: alarm sebelum saat ini tidak dituntut, dan pengingat yang tampil dicabut bila ternyata libur. */
    private static void settle(Context c, String day, int before) {
        int now = kind(c, day);
        if (now == before) return;
        Store.sp(c).edit().putLong("cfg_time", System.currentTimeMillis()).commit();
        if (!Plan.asks(now)) {
            Store.setSnooze(c, 0);
            if (Plan.asks(before)) Notifs.cancelReminder(c);
        }
        App.changed(c);
    }
}
