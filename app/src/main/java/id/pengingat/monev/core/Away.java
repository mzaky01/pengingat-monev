package id.pengingat.monev.core;

/** Aturan karakter "pergi" lalu kembali (murni Java supaya bisa diuji). */
public final class Away {
    private Away() {}

    /** Lama karakter pergi bila tidak dibujuk: 2 jam. */
    public static final long DURATION_MS = 2 * 3600000L;

    /** Alasan karakter kembali. */
    public static final int STILL_AWAY = 0, BY_TIME = 1, CALLED_HOME = 2, COAXED = 3;

    /** Waktu kembali bila pergi sekarang. */
    public static long returnAt(long nowMs) { return nowMs + DURATION_MS; }

    /**
     * Pulang paksa: begitu Monev belum diisi dan sudah masuk jam kritis (20.00 ke atas),
     * karakter kembali walau belum 2 jam.
     */
    public static boolean calledHome(boolean pending, int phase) { return pending && phase >= 2; }

    /**
     * Apakah masih pergi. Jam HP yang dimundurkan jauh (until terlalu jauh di depan)
     * dianggap tidak valid supaya karakter tidak hilang selamanya.
     */
    public static boolean active(long nowMs, long untilMs, boolean pending, int phase) {
        return untilMs > 0 && nowMs < untilMs && untilMs - nowMs <= DURATION_MS + 60000L
                && !calledHome(pending, phase);
    }

    /** Alasan kembali untuk keadaan sekarang (STILL_AWAY bila masih pergi atau memang tidak sedang pergi). */
    public static int returnReason(long nowMs, long untilMs, boolean pending, int phase) {
        if (untilMs <= 0) return STILL_AWAY;
        if (active(nowMs, untilMs, pending, phase)) return STILL_AWAY;
        return calledHome(pending, phase) && nowMs < untilMs ? CALLED_HOME : BY_TIME;
    }
}
