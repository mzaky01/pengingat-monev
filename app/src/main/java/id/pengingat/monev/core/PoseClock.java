package id.pengingat.monev.core;

/** Aturan jam untuk pose Mei Lin (murni Java supaya bisa diuji). Jam dalam menit sejak 00.00 WIB. */
public final class PoseClock {
    private PoseClock() {}

    public static final int SLEEP_FROM = 1 * 60, SLEEP_TO = 7 * 60, DROWSY_FROM = 20 * 60;

    /** 01.00 sampai 06.59: adegan Tidur, di hari apa pun. */
    public static boolean sleeping(int minuteOfDay) {
        return minuteOfDay >= SLEEP_FROM && minuteOfDay < SLEEP_TO;
    }

    /** 20.00 sampai 00.59: hari libur memakai pose Mengantuk. */
    public static boolean drowsy(int minuteOfDay) {
        return minuteOfDay >= DROWSY_FROM || minuteOfDay < SLEEP_FROM;
    }

    /** Menit sampai pergantian pose berikutnya karena jam (untuk jadwal penyegaran widget), atau -1. */
    public static int minutesToBoundary(int minuteOfDay) {
        int[] b = {SLEEP_FROM, SLEEP_TO};
        int best = -1;
        for (int x : b) {
            int d = x - minuteOfDay;
            if (d <= 0) d += 24 * 60;
            if (best < 0 || d < best) best = d;
        }
        return best;
    }
}
