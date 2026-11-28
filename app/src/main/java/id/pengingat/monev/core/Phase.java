package id.pengingat.monev.core;

/**
 * Aturan waktu yang bergantung pada "jam biasanya aku isi" (murni Java supaya bisa diuji).
 *
 * Jam biasa = jam notifikasi pertama. Notifikasi kedua tetap 19.30 (dilewati bila jam biasa 19.00 ke atas).
 * Alarm tetap: mulai 21.00, tiap 30 menit sampai 23.00, lalu tiap 10 menit sampai 23.50.
 * Mei Lin mulai cemberut sejam setelah jam biasa, paling lambat 21.00. Panik mulai 23.00.
 */
public final class Phase {
    private Phase() {}

    public static final int USUAL_MIN = 11 * 60, USUAL_MAX = 20 * 60 + 30, USUAL_DEF = 16 * 60 + 30;
    public static final int SECOND_GENTLE = 19 * 60 + 30, SECOND_CUTOFF = 19 * 60;
    public static final int ALARM_START = 21 * 60, PANIC = 23 * 60;

    public static int clamp(int usual) {
        return Math.max(USUAL_MIN, Math.min(USUAL_MAX, usual));
    }

    /** Menit saat Mei Lin mulai cemberut: jam biasa + 1 jam, paling lambat 21.00. */
    public static int cemberutAt(int usual) {
        return Math.min(ALARM_START, clamp(usual) + 60);
    }

    /** Tahap hari ini: 0 sebelum jam biasa, 1 jam biasa sampai cemberut, 2 cemberut, 3 mulai 23.00. */
    public static int phase(int minuteOfDay, int usual) {
        int u = clamp(usual);
        if (minuteOfDay >= PANIC) return 3;
        if (minuteOfDay >= cemberutAt(u)) return 2;
        if (minuteOfDay >= u) return 1;
        return 0;
    }

    /** Notifikasi bergetar: jam biasa, ditambah 19.30 bila jam biasa sebelum 19.00. */
    public static int[] gentle(int usual) {
        int u = clamp(usual);
        return u >= SECOND_CUTOFF ? new int[]{u} : new int[]{u, SECOND_GENTLE};
    }

    /** Alarm tetap: 21.00, tiap 30 menit sampai 23.00, lalu tiap 10 menit sampai 23.50. */
    public static int[] alarms() {
        java.util.List<Integer> l = new java.util.ArrayList<Integer>();
        for (int t = ALARM_START; t < PANIC; t += 30) l.add(t);
        for (int t = PANIC; t <= PANIC + 50; t += 10) l.add(t);
        int[] a = new int[l.size()];
        for (int i = 0; i < a.length; i++) a[i] = l.get(i);
        return a;
    }
}
