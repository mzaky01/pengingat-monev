package id.pengingat.monev;

import android.content.Context;
import android.content.SharedPreferences;

import id.pengingat.monev.core.Phase;
import id.pengingat.monev.core.Plan;


/** Semua data aplikasi (status harian, pengaturan, sesi Monev, log) di SharedPreferences privat. */
final class Store {
    private Store() {}

    static final String MONEV_URL = "https://monev.maganghub.kemnaker.go.id/";

    static final String DEF_WORKDAYS = "1111100";
    static final String DEF_START = "2026-09-21";
    static final String DEF_END = "2027-03-20";
    /** Tanda tanya = cuti bersama: libur, kecuali pengguna memilih tetap masuk. */
    static final String DEF_HOLIDAYS = "2026-12-24? Cuti bersama Natal\n"
            + "2026-12-25 Natal\n"
            + "2027-01-01 Tahun Baru 2027\n"
            + "2027-01-05 Isra Mikraj\n"
            + "2027-02-05? Cuti bersama Imlek\n"
            + "2027-03-08 Nyepi\n"
            + "2027-03-09? Cuti bersama Idulfitri\n"
            + "2027-03-10 Idulfitri\n"
            + "2027-03-11 Idulfitri\n"
            + "2027-03-12? Cuti bersama Idulfitri\n"
            + "2027-03-15? Cuti bersama Idulfitri";

    static final String K_WORKDAYS = "workdays",
            K_HOLIDAYS = "holidays", K_START = "startdate", K_END = "enddate",
            K_RINGMIN = "ringmin", K_MASUK = "masuk";

    static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("pm", Context.MODE_PRIVATE);
    }

    static void init(Context c) {
        SharedPreferences p = sp(c);
        if (!p.contains("installday")) {
            long now = System.currentTimeMillis();
            p.edit().putString("installday", Plan.dateKey(now)).putLong("lasttick", now).apply();
        }
        // Fitur WhatsApp dihapus di versi 1.3: buang token dan nomor yang pernah disimpan.
        if (p.contains("wa_provider") || p.contains("wa_token") || p.contains("wa_target")) {
            p.edit().remove("wa_provider").remove("wa_token").remove("wa_target").remove("wa_url")
                    .remove("watimes").remove("wa_last").apply();
        }
    }

    // ---------- pengaturan ----------

    static String get(Context c, String key, String def) { return sp(c).getString(key, def); }

    static boolean flag(Context c, String key, boolean def) { return sp(c).getBoolean(key, def); }

    static Plan.Config config(Context c) {
        SharedPreferences p = sp(c);
        Plan.Config cfg = new Plan.Config();
        cfg.gentle = Phase.gentle(usualMinute(c));
        cfg.alarm = Phase.alarms();
        cfg.workdays = Plan.parseWorkdays(p.getString(K_WORKDAYS, DEF_WORKDAYS));
        cfg.holidays = Plan.parseHolidays(p.getString(K_HOLIDAYS, DEF_HOLIDAYS));
        cfg.masuk = p.getStringSet(K_MASUK, cfg.masuk);
        String s = p.getString(K_START, DEF_START), e = p.getString(K_END, DEF_END);
        cfg.startDate = Plan.isDate(s) ? s : null;
        cfg.endDate = Plan.isDate(e) ? e : null;
        return cfg;
    }

    /** Cuti bersama tapi tetap masuk: tanggal itu diingatkan seperti hari kerja biasa. */
    static void setMasuk(Context c, String dateKey, boolean on) {
        java.util.Set<String> m = new java.util.HashSet<String>(sp(c).getStringSet(K_MASUK, new java.util.HashSet<String>()));
        if (on ? m.add(dateKey) : m.remove(dateKey))
            sp(c).edit().putStringSet(K_MASUK, m).putLong("cfg_time", System.currentTimeMillis()).commit();
    }

    static int ringMinutes(Context c) {
        int m = sp(c).getInt(K_RINGMIN, 3);
        return m < 1 ? 1 : (m > 10 ? 10 : m);
    }

    // ---------- jam "biasanya" ----------

    /** Kunci baru: arti lama ("awal alarm") tidak dipakai lagi, jadi nilai lama diabaikan. */
    static final String K_USUAL = "usual2";

    /** Jam biasanya mengisi Monev (menit sejak 00.00). Sekaligus jam notifikasi pertama. */
    static int usualMinute(Context c) {
        return Phase.clamp(sp(c).getInt(K_USUAL, Phase.USUAL_DEF));
    }

    static void setUsualMinute(Context c, int m) {
        sp(c).edit().putInt(K_USUAL, Phase.clamp(m)).putLong("cfg_time", System.currentTimeMillis()).commit();
    }

    static void resetUsualMinute(Context c) {
        sp(c).edit().remove(K_USUAL).putLong("cfg_time", System.currentTimeMillis()).commit();
    }

    // ---------- catatan jadwal berjalan (untuk deteksi alarm terlewat) ----------

    /** Catat bahwa jadwal dijalankan sekarang. Simpan 3 hari terakhir, paling banyak 150 catatan. */
    static synchronized void addTick(Context c, long now) {
        SharedPreferences p = sp(c);
        StringBuilder sb = new StringBuilder();
        String old = p.getString("ticks", "");
        long min = now - 3 * 86400000L;
        String[] parts = old.length() == 0 ? new String[0] : old.split(",");
        int from = Math.max(0, parts.length - 149);
        for (int i = from; i < parts.length; i++) {
            try {
                long v = Long.parseLong(parts[i]);
                if (v >= min && v <= now) sb.append(v).append(',');
            } catch (NumberFormatException ignored) { }
        }
        sb.append(now);
        SharedPreferences.Editor e = p.edit().putString("ticks", sb.toString());
        if (!p.contains("tick_since")) e.putLong("tick_since", now);
        e.apply();
    }

    static long[] ticks(Context c) {
        String old = sp(c).getString("ticks", "");
        if (old.length() == 0) return new long[0];
        String[] parts = old.split(",");
        long[] out = new long[parts.length];
        int n = 0;
        for (String x : parts) {
            try { out[n++] = Long.parseLong(x); } catch (NumberFormatException ignored) { }
        }
        return java.util.Arrays.copyOf(out, n);
    }

    /** Awal pencatatan, atau saat jadwal terakhir diubah; alarm sebelum itu tidak diperiksa. */
    static long tickSince(Context c) {
        SharedPreferences p = sp(c);
        long t = p.getLong("tick_since", 0);
        if (t == 0) { t = System.currentTimeMillis(); p.edit().putLong("tick_since", t).apply(); }
        return Math.max(t, p.getLong("cfg_time", 0));
    }

    static boolean loginNudge(Context c) { return flag(c, "login_nudge", true); }
    static boolean sessionExpired(Context c) { return token(c) != null && "expired".equals(get(c, "tokstate", "ok")); }

    /** Nama HP untuk dibacakan ke pengguna: pabrikan dan model apa adanya dari sistem. */
    static String phoneName() {
        String m = android.os.Build.MANUFACTURER == null ? "" : android.os.Build.MANUFACTURER;
        String d = android.os.Build.MODEL == null ? "" : android.os.Build.MODEL;
        if (d.toLowerCase(java.util.Locale.ROOT).startsWith(m.toLowerCase(java.util.Locale.ROOT))) return d;
        return (m + " " + d).trim();
    }

    // ---------- status harian ----------

    /** Nilai mentah: "D|sumber|epochMs|detail" (sudah) atau "S|alasan|epochMs|" (libur/izin). */
    static String raw(Context c, String dateKey) { return sp(c).getString("st_" + dateKey, null); }

    static int status(Context c, String dateKey) {
        String r = raw(c, dateKey);
        if (r == null || r.length() == 0) return Plan.S_NONE;
        return r.charAt(0) == 'D' ? Plan.S_DONE : (r.charAt(0) == 'S' ? Plan.S_SKIP : Plan.S_NONE);
    }

    static Plan.StatusLookup lookup(final Context c) {
        final Context app = c.getApplicationContext();
        return new Plan.StatusLookup() {
            @Override public int status(String dateKey) { return Store.status(app, dateKey); }
        };
    }

    static void markDone(Context c, String dateKey, String src, String detail) {
        String d = detail == null ? "" : detail.replace('|', '/').replace('\n', ' ');
        sp(c).edit().putString("st_" + dateKey, "D|" + src + "|" + System.currentTimeMillis() + "|" + d)
                .putLong("snooze", 0).commit();
    }

    static void markSkip(Context c, String dateKey, String reason) {
        sp(c).edit().putString("st_" + dateKey, "S|" + reason + "|" + System.currentTimeMillis() + "|")
                .putLong("snooze", 0).commit();
    }

    static void clearStatus(Context c, String dateKey) {
        sp(c).edit().remove("st_" + dateKey).putLong("cfg_time", System.currentTimeMillis()).commit();
    }

    /** Bagian ke-n dari nilai mentah (0=jenis, 1=sumber/alasan, 2=waktu, 3=detail). */
    static String part(String raw, int n) {
        if (raw == null) return "";
        String[] a = raw.split("\\|", 4);
        return n < a.length ? a[n] : "";
    }

    /** Jam pencatatan, contoh "21.16"; kosong bila tidak diketahui. */
    static String doneClock(String raw) {
        long t = 0;
        try { t = Long.parseLong(part(raw, 2)); } catch (NumberFormatException ignored) { }
        return t > 0 ? Plan.fmtClock(t).replace(':', '.') : "";
    }

    static String describeDone(String raw) {
        long t = 0;
        try { t = Long.parseLong(part(raw, 2)); } catch (NumberFormatException ignored) { }
        String src = part(raw, 1);
        String how = "auto".equals(src) ? "terdeteksi dari Monev" : "ditandai manual";
        String det = part(raw, 3);
        return "Dicatat " + (t > 0 ? Plan.fmtClock(t) : "-") + " · " + how + (det.length() > 0 ? " (" + det + ")" : "");
    }

    // ---------- jadwal ----------

    static long lastTick(Context c) { return sp(c).getLong("lasttick", System.currentTimeMillis()); }

    static void setLastTick(Context c, long t) { sp(c).edit().putLong("lasttick", t).commit(); }

    static long snooze(Context c) { return sp(c).getLong("snooze", 0); }

    static void setSnooze(Context c, long t) { sp(c).edit().putLong("snooze", t).commit(); }

    // ---------- sesi Monev ----------

    /** Token sesi Monev; disimpan terenkripsi (Keystore). Gagal dibuka = dianggap belum login. */
    static String token(Context c) {
        SharedPreferences p = sp(c);
        if (p.contains("tok")) p.edit().remove("tok").apply();   // sisa versi lama (teks biasa): dibuang
        return Vault.open(p.getString("tok2", null));
    }

    static String apiBase(Context c) { return sp(c).getString("apibase", null); }

    static void setToken(Context c, String tok, String base) {
        String sealed = Vault.seal(tok);
        if (sealed == null) {
            sp(c).edit().putLong("keystore_fail", System.currentTimeMillis()).apply();
            return;
        }
        SharedPreferences.Editor e = sp(c).edit().remove("keystore_fail").putString("tok2", sealed).putLong("toktime", System.currentTimeMillis())
                .putString("tokstate", "ok").remove("tok");
        if (base != null) e.putString("apibase", base);
        e.apply();
        Notifs.cancelLoginNudge(c);
    }

    static void forgetSession(Context c) {
        sp(c).edit().remove("tok").remove("tok2").remove("apibase").remove("tokstate").remove("toktime")
                .remove("chk_time").remove("chk_res").apply();
    }

    /** Permintaan ke Monev berhasil (2xx): sesi pasti masih hidup, jadi status "habis" dicabut. */
    static void sessionOk(Context c) {
        if ("expired".equals(sp(c).getString("tokstate", "ok"))) {
            sp(c).edit().putString("tokstate", "ok").apply();
            try { Notifs.cancelLoginNudge(c); } catch (RuntimeException ignored) { }
        }
    }

    static void setCheck(Context c, String result, boolean expired) {
        SharedPreferences.Editor e = sp(c).edit().putLong("chk_time", System.currentTimeMillis())
                .putString("chk_res", result);
        if (expired) e.putString("tokstate", "expired");
        e.apply();
    }

    static String sessionSummary(Context c) {
        SharedPreferences p = sp(c);
        if (token(c) == null) return "Belum pernah login Monev di dalam aplikasi";
        String s = "expired".equals(p.getString("tokstate", "ok")) ? "Sesi habis, buka Monev di aplikasi untuk login lagi"
                : "Sesi tersimpan";
        long t = p.getLong("chk_time", 0);
        if (t > 0) {
            s += " · cek terakhir " + Plan.shortDate(Plan.dateKey(t)) + " " + Plan.fmtClock(t) + ": "
                    + p.getString("chk_res", "-");
        }
        return s;
    }

    // ---------- draf laporan ----------

    /** Draf tetap ada tiap hari sampai dihapus. Draf lama per-tanggal dipindahkan sekali (yang terbaru). */
    static String draft(Context c, int idx) {
        SharedPreferences p = sp(c);
        migrateDrafts(p);
        return p.getString("draft_" + idx, "");
    }

    static void setDraft(Context c, int idx, String v) {
        SharedPreferences p = sp(c);
        migrateDrafts(p);
        p.edit().putString("draft_" + idx, v).apply();
    }

    static void clearDrafts(Context c) {
        SharedPreferences p = sp(c);
        migrateDrafts(p);
        p.edit().remove("draft_0").remove("draft_1").remove("draft_2").apply();
    }

    private static synchronized void migrateDrafts(SharedPreferences p) {
        java.util.List<String> old = new java.util.ArrayList<String>();
        for (String k : p.getAll().keySet()) if (k.startsWith("dr_")) old.add(k);
        if (old.isEmpty()) return;
        java.util.Collections.sort(old); // dr_YYYY-MM-DD_i: tanggal terlama dulu
        java.util.Map<String, String> latest = new java.util.HashMap<String, String>();
        SharedPreferences.Editor e = p.edit();
        for (String k : old) {
            String v = p.getString(k, "");
            if (v.trim().length() > 0) latest.put(k.substring(k.lastIndexOf('_') + 1), v); // yang terbaru menang
            e.remove(k);
        }
        for (java.util.Map.Entry<String, String> en : latest.entrySet())
            if (!p.contains("draft_" + en.getKey())) e.putString("draft_" + en.getKey(), en.getValue());
        e.apply();
    }

}
