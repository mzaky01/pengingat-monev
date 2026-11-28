package id.pengingat.monev.core;

/**
 * Tangga reaksi saat karakter diketuk (murni Java supaya bisa diuji).
 *
 * Pose dasar mengikuti status hari ini. Pose sentuhan bersifat sementara:
 *  - ketukan 1-3: pose dasar tetap
 *  - 4-6: Cemberut (Istirahat/Mengantuk: Bingung dulu; Tidur: tidak berubah sama sekali)
 *  - 7: peringatan (Cemberut)
 *  - 8+: karakter pergi
 * Zona kritis (Cemberut jam 20.00-22.59 belum isi, Panik, Bingung login) tidak pernah pergi
 * dan tidak berganti pose: pengingat harus tetap membantu justru pada jam genting.
 */
public final class Reaction {
    private Reaction() {}

    /** Nomor pose, sama dengan MeiLin. */
    public static final int NETRAL = 0, CEMBERUT = 1, PANIK = 2, SENYUM = 3, TIDUR = 4, SANTAI = 5, BINGUNG = 6, ISTIRAHAT = 7, MENGANTUK = 8;

    /** Jenis kalimat yang dipakai pada satu langkah. */
    public static final int K_BASE = 0, K_ANNOY = 1, K_WAKE = 2, K_WARN = 3, K_LEAVE = 4, K_UPSET = 5, K_CRIT = 6, K_SLEEP = 7, K_NOLEAVE = 8;

    /** Satu langkah tangga: pose yang tampil, jenis kalimat, dan apakah karakter pergi. */
    public static final class Step {
        public final int pose, kind;
        public final boolean leave;
        Step(int pose, int kind, boolean leave) { this.pose = pose; this.kind = kind; this.leave = leave; }
    }

    /** Zona kritis: pose yang menandakan Monev belum diisi dan waktu/sesi genting. */
    public static boolean critical(int basePose) {
        return basePose == CEMBERUT || basePose == PANIK || basePose == BINGUNG;
    }

    /** Pose istirahat: ketukan 4-6 membuatnya bingung seperti baru dibangunkan. */
    public static boolean isRest(int pose) {
        return pose == ISTIRAHAT || pose == MENGANTUK;
    }

    /**
     * Langkah untuk ketukan ke-n (n mulai dari 1). Hari wajib yang belum diisi: ketukan 8+ membuatnya pergi.
     * Hari non-kerja (pending = false): tidak ada ancaman dan tidak ada kepergian, ketukan 7+ tetap berbalas
     * kalimat yang berganti-ganti dengan pose Cemberut.
     */
    public static Step step(int basePose, int taps, boolean pending) {
        // Adegan Tidur: pose tidak pernah berubah, tidak bangun, tidak pergi. Hanya kalimat yang berganti.
        if (basePose == TIDUR) return new Step(TIDUR, taps <= 3 ? K_BASE : K_SLEEP, false);
        boolean crit = critical(basePose);
        if (taps <= 3) return new Step(basePose, K_BASE, false);
        if (taps <= 6) {
            if (crit) return new Step(basePose, K_UPSET, false);
            if (isRest(basePose)) return new Step(BINGUNG, K_WAKE, false);
            return new Step(CEMBERUT, K_ANNOY, false);
        }
        if (crit) return new Step(basePose, K_CRIT, false);
        if (!pending) return new Step(CEMBERUT, K_NOLEAVE, false);
        if (taps == 7) return new Step(CEMBERUT, K_WARN, false);
        return new Step(CEMBERUT, K_LEAVE, true);
    }

    /** Tingkat gerak (0 halus, 1 sedang, 2 kuat) untuk jenis kalimat tertentu. */
    public static int intensity(int kind) {
        switch (kind) {
            case K_BASE: return 0;
            case K_ANNOY: case K_WAKE: case K_UPSET: case K_NOLEAVE: return 1;
            default: return 2;
        }
    }
}
