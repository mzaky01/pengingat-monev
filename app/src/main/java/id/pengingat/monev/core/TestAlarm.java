package id.pengingat.monev.core;

/** Hasil "uji tahan tutup": apakah alarm tes berbunyi setelah aplikasi ditutup dari Recent. */
public final class TestAlarm {
    private TestAlarm() {}

    public static final int NONE = 0, WAITING = 1, RANG = 2, FAILED = 3, SAME_PROCESS = 4;
    public static final long GRACE_MS = 60000L;
    /** Jeda dari menekan Mulai uji sampai alarm uji bunyi. */
    public static final int TEST_SECONDS = 40;

    /**
     * @param testAt  waktu alarm tes dijadwalkan berbunyi (0 = belum pernah diuji)
     * @param rangAt  waktu alarm tes benar-benar berbunyi (0 = belum tercatat)
     */
    public static int result(long testAt, long rangAt, long now) {
        if (testAt <= 0) return NONE;
        if (rangAt >= testAt - 5000L) return RANG;
        if (now <= testAt + GRACE_MS) return WAITING;
        return FAILED;
    }

    /** Seperti result(), tapi alarm yang berbunyi di proses yang sama dengan saat uji dimulai tidak membuktikan apa-apa. */
    public static int result(long testAt, long rangAt, long now, int pidStart, int pidRang) {
        int r = result(testAt, rangAt, now);
        if (r == RANG && pidStart != 0 && pidStart == pidRang) return SAME_PROCESS;
        return r;
    }

    /**
     * Jumlah uji gagal berturut-turut setelah hasil terbaru. Satu uji dihitung tepat sekali (countedAt = waktu uji yang sudah dihitung),
     * uji dari HP/versi lain (sameEnv = false) tidak dihitung, dan satu uji yang lulus mengembalikan ke nol.
     */
    public static int failsAfter(int fails, long countedAt, long testAt, int result, boolean sameEnv, boolean valid) {
        if (result == RANG) return 0;
        if (result == FAILED && sameEnv && countedAt != testAt) return fails + 1;
        return fails;
    }

    /** Tangga saat uji gagal: 1 = cek izin lagi, 2 = saran kunci Recent, 3 = kirim info masalah ke pembuat. */
    public static boolean showRecent(int fails, boolean missedAny) { return fails >= 2 || missedAny; }

    public static boolean showReport(int fails) { return fails >= 3; }
}
