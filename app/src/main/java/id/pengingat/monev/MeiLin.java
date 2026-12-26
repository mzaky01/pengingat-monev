package id.pengingat.monev;

import android.content.Context;

import id.pengingat.monev.core.Plan;

import static id.pengingat.monev.core.Lines.*;

/** Mei Lin: pose dan kalimat yang ikut status hari ini, jam, sesi Monev, dan tingkat cerewet. */
final class MeiLin {
    private MeiLin() {}

    static final int KALEM = 0, NORMAL = 1, GALAK = 2;
    static final String[] LEVEL_NAME = {"Kalem", "Normal", "Galak"};

    static int level(Context c) {
        int v = Store.sp(c).getInt("meilin_level", NORMAL);
        return v < KALEM || v > GALAK ? NORMAL : v;
    }

    static void setLevel(Context c, int v) { Store.sp(c).edit().putInt("meilin_level", v).apply(); }

    /** Mode karakter: true = Mei Lin tampil, false = tampilan polos tanpa gambar karakter. */
    static boolean useChar(Context c) { return Store.sp(c).getBoolean("char_on", true); }

    static void setUseChar(Context c, boolean on) { Store.sp(c).edit().putBoolean("char_on", on).apply(); }

    /** Nama pengirim pengingat: nama karakter, atau "Pengingat" bila tanpa karakter. */
    static String name(Context c) { return useChar(c) ? "Mei Lin" : "Pengingat"; }

    /**
     * 0 = sebelum jam biasa, 1 = jam biasa sampai cemberut, 2 = cemberut (sejam setelah jam biasa,
     * paling lambat 21.00), 3 = 23.00 ke atas. Aturannya ada di core/Phase.
     */
    static int phase(Context c, long now) {
        return id.pengingat.monev.core.Phase.phase(Plan.minuteOfDay(now), Store.usualMinute(c));
    }

    /** Latar malam mulai 18.00 sampai 05.00. */
    static boolean night(long now) {
        int m = Plan.minuteOfDay(now);
        return m >= 18 * 60 || m < 5 * 60;
    }

    /** 0 = sesi aman, 1 = belum pernah login di aplikasi, 2 = sesi habis. */
    static int session(Context c) {
        if (Store.token(c) == null) return 1;
        return "expired".equals(Store.get(c, "tokstate", null)) ? 2 : 0;
    }

    // ---------------- pose ----------------

    static final int[] FULL = {R.drawable.meilin_netral, R.drawable.meilin_cemberut, R.drawable.meilin_panik,
            R.drawable.meilin_senyum, R.drawable.meilin_tidur, R.drawable.meilin_santai, R.drawable.meilin_bingung,
            R.drawable.meilin_istirahat, R.drawable.meilin_mengantuk};
    static final int[] BUST = {R.drawable.w_netral, R.drawable.w_cemberut, R.drawable.w_panik,
            R.drawable.w_senyum, R.drawable.w_tidur, R.drawable.w_santai, R.drawable.w_bingung,
            R.drawable.w_istirahat, R.drawable.w_mengantuk};
    static final String[] POSE_DESC = {"Mei Lin mengingatkan", "Mei Lin cemberut", "Mei Lin panik",
            "Mei Lin tersenyum", "Mei Lin tertidur", "Mei Lin bersantai", "Mei Lin bingung", "Mei Lin istirahat", "Mei Lin mengantuk"};
    static final int NETRAL = 0, CEMBERUT = 1, PANIK = 2, SENYUM = 3, TIDUR = 4, SANTAI = 5, BINGUNG = 6, ISTIRAHAT = 7, MENGANTUK = 8;

    static int pose(Context c, DayState s, long now) {
        int mod = Plan.minuteOfDay(now);
        if (id.pengingat.monev.core.PoseClock.sleeping(mod)) return TIDUR;
        if (s.status == Plan.S_DONE) return SENYUM;
        boolean drowsy = id.pengingat.monev.core.PoseClock.drowsy(mod);
        if (s.status == Plan.S_SKIP || s.kind == Plan.K_HOLIDAY) return drowsy ? MENGANTUK : ISTIRAHAT;
        if (s.kind == Plan.K_OFF) return drowsy ? MENGANTUK : (Plan.dow(s.today) >= 5 ? SANTAI : ISTIRAHAT);
        if (s.kind == Plan.K_ENDED) return SENYUM;
        if (s.kind == Plan.K_BEFORE) return NETRAL;
        int p = phase(c, now);
        if (session(c) != 0 && p < 2) return BINGUNG;
        return p == 3 ? PANIK : (p == 2 ? CEMBERUT : NETRAL);
    }

    // ---------------- tanpa karakter ----------------

    private static final String[] PLAIN_PENDING = {
        "Monev hari ini belum diisi.",
        "Sudah waktunya. Monev hari ini belum diisi.",
        "Monev hari ini masih belum diisi.",
        "Waktu tinggal sedikit. Isi Monev sekarang.",
    };

    private static String plain(Context c, DayState s, long now) {
        if (s.status == Plan.S_DONE) return "Monev hari ini sudah tercatat.";
        if (s.status == Plan.S_SKIP) return "Ditandai kantor libur. Tidak perlu mengisi Monev.";
        if (s.kind == Plan.K_HOLIDAY) return "Hari ini libur. Monev tidak perlu diisi.";
        if (s.kind == Plan.K_OFF) return s.chipBold + ". Tidak ada Monev hari ini.";
        if (s.kind == Plan.K_ENDED) return "Masa magang sudah selesai.";
        if (s.kind == Plan.K_BEFORE) return "Magang belum mulai. Cek tanggalnya di pengaturan.";
        int p = phase(c, now);
        String l = PLAIN_PENDING[p];
        if (s.kind == Plan.K_UNSURE) l += " Data libur hari ini belum terbaca.";
        return l;
    }

    // ---------------- sentuhan ----------------

    /** Gambar potret 9:16 transparan (true), urutan NETRAL..BINGUNG. TIDUR (false) adalah adegan kasur layar penuh. */
    static final boolean[] PORTRAIT = {true, true, true, true, false, true, true, true, true};


    private static final id.pengingat.monev.core.Touch TOUCH_STATE = new id.pengingat.monev.core.Touch();
    private static final java.util.Random RND = new java.util.Random();
    private static final id.pengingat.monev.core.Bag BAG = new id.pengingat.monev.core.Bag(RND);

    /** Catat satu ketukan. Mengembalikan tingkat lama (0-2); hitungan ketukan ada di taps(). */
    static int tap(long nowMs) { return TOUCH_STATE.tap(nowMs); }

    static int taps() { return TOUCH_STATE.count(); }

    /** Kalimat reaksi untuk jenis langkah (Reaction.K_*) pada pose tampil; tidak mengulang kalimat sebelumnya. */
    static String reactionLine(int kind, int pose) {
        String[] set;
        switch (kind) {
            case id.pengingat.monev.core.Reaction.K_ANNOY: set = ANNOY; break;
            case id.pengingat.monev.core.Reaction.K_WAKE: set = WAKE; break;
            case id.pengingat.monev.core.Reaction.K_SLEEP: set = SLEEP_LEAVE_ME; break;
            case id.pengingat.monev.core.Reaction.K_WARN: set = WARN; break;
            case id.pengingat.monev.core.Reaction.K_LEAVE: set = LEAVE; break;
            case id.pengingat.monev.core.Reaction.K_NOLEAVE: set = NOLEAVE; break;
            case id.pengingat.monev.core.Reaction.K_UPSET: set = UPSET[pose] != null ? UPSET[pose] : BASE[pose]; break;
            case id.pengingat.monev.core.Reaction.K_CRIT: set = CRIT[pose] != null ? CRIT[pose] : BASE[pose]; break;
            default: set = BASE[pose];
        }
        return BAG.next(set);
    }

    // ---------------- pergi dan kembali ----------------

    static long awayUntil(Context c) { return Store.sp(c).getLong("away_until", 0); }

    static void leave(Context c, long now) {
        Store.sp(c).edit().putLong("away_until", id.pengingat.monev.core.Away.returnAt(now)).apply();
    }

    static void clearAway(Context c) { Store.sp(c).edit().remove("away_until").apply(); }

    /** Sedang pergi? Hanya berlaku di mode karakter. */
    static boolean away(Context c, DayState s, long now) {
        // Hari sudah beres atau libur: dia tidak ngambek lagi, kembali dengan sendirinya.
        if (!s.pending) {
            if (awayUntil(c) > 0) clearAway(c);
            return false;
        }
        return useChar(c) && id.pengingat.monev.core.Away.active(now, awayUntil(c), s.pending, phase(c, now));
    }

    /** Catatan di beranda saat karakter pergi. */
    static String awayNote(Context c) {
        return "Mei Lin lagi ngambek. Kembali jam " + Plan.fmtClock(awayUntil(c)).replace(':', '.') + ".";
    }

    /** Kalimat saat dibujuk (karakter kembali atas permintaan). */
    static String coaxLine() {
        return BAG.next(COAX);
    }

    /** Kalimat saat karakter kembali karena waktu atau dipanggil jam kritis. */
    static String backLine(int reason, boolean pending) {
        if (reason == id.pengingat.monev.core.Away.CALLED_HOME) return CALLED;
        String l = BAG.next(BACK);
        return pending ? l + " Monev-mu belum diisi, lho." : l;
    }

    private static int offset;

    /** Ganti ke kalimat berikutnya (dipanggil saat Mei Lin diketuk). */
    static void next() { offset++; }

    private static String pick(String[] list, String seed) {
        int h = Math.abs(seed.hashCode() % list.length);
        return list[(h + offset) % list.length];
    }

    /** Kalimat lengkap untuk beranda, widget lebar, notifikasi, dan alarm. */
    static String line(Context c, DayState s, long now) {
        if (!useChar(c)) return plain(c, s, now);
        int lv = level(c);
        int p = phase(c, now);
        String seed = s.today + p;
        int mod = Plan.minuteOfDay(now);
        if (id.pengingat.monev.core.PoseClock.sleeping(mod)) return pick(SLEEP_DEEP, seed);
        if (s.status == Plan.S_DONE) return pick(DONE[lv], seed);
        boolean off = s.status == Plan.S_SKIP || s.kind == Plan.K_HOLIDAY || s.kind == Plan.K_OFF;
        if (off && id.pengingat.monev.core.PoseClock.drowsy(mod)) return pick(DROWSY, seed);
        if (s.status == Plan.S_SKIP) return pick(REST, seed);
        if (s.kind == Plan.K_HOLIDAY) return pick(HOLIDAY, seed);
        if (s.kind == Plan.K_OFF) return pick(Plan.dow(s.today) >= 5 ? WEEKEND : HOLIDAY, seed);
        if (s.kind == Plan.K_ENDED) return pick(ENDED, seed);
        if (s.kind == Plan.K_BEFORE) return pick(BEFORE, seed);
        String l = pick(PENDING[lv][p], seed);
        if (s.kind == Plan.K_UNSURE) l += " Data libur hari ini belum terbaca.";
        return l;
    }

    /** Kalimat sangat pendek untuk widget kecil. */
    static String shortLine(Context c, DayState s, long now) {
        if (!useChar(c)) {
            if (s.status == Plan.S_DONE) return "Sudah diisi.";
            return s.pending ? "Belum diisi." : "Libur.";
        }
        if (id.pengingat.monev.core.PoseClock.sleeping(Plan.minuteOfDay(now))) return "Zzz...";
        if (s.status == Plan.S_DONE) return "Aman.";
        if (!s.pending) return "Libur.";
        int p = phase(c, now), lv = level(c);
        if (p == 0) return "Monev, ya.";
        if (p == 1) return lv == GALAK ? "Belum juga?" : "Sudah belum?";
        if (p == 3) return lv == KALEM ? "Cepat, ya." : "Cepat!!";
        return lv == KALEM ? "Isi, ya." : (lv == NORMAL ? "Monev?!" : "Isi!!");
    }

    /**
     * Login perlu didahulukan: belum login atau sesi habis, selama masa magang berjalan. Pengecualian satu-satunya:
     * jam terakhir hari kerja yang belum diisi (fase 3, mulai 23.00), saat desakan mengisi Monev tidak boleh tertutup.
     */
    static boolean loginFirst(Context c, DayState s, long now) {
        if (session(c) == 0 || s.kind == Plan.K_ENDED || s.kind == Plan.K_BEFORE) return false;
        return !(s.pending && phase(c, now) == 3);
    }

    /** Kalimat beranda dan widget: ajakan login selalu paling utama (kecuali saat Mei Lin tertidur). */
    static String homeLine(Context c, DayState s, long now) {
        if (!loginFirst(c, s, now) || id.pengingat.monev.core.PoseClock.sleeping(Plan.minuteOfDay(now))) return line(c, s, now);
        if (!useChar(c)) {
            return session(c) == 1 ? "Login Monev sekali di sini agar status bisa dicek otomatis."
                    : "Sesi Monev habis. Login lagi agar status bisa dicek.";
        }
        return pick(session(c) == 1 ? LOGIN_NEW : LOGIN_EXPIRED, s.today + "login");
    }

    static String homeShort(Context c, DayState s, long now) {
        if (!loginFirst(c, s, now) || id.pengingat.monev.core.PoseClock.sleeping(Plan.minuteOfDay(now))) return shortLine(c, s, now);
        return "Login, ya.";
    }
}
