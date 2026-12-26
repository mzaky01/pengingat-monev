package id.pengingat.monev.core;

/** Aturan ukuran dan teks pendek widget (murni Java supaya bisa diuji). */
public final class WidgetGeo {
    private WidgetGeo() {}

    public static final int SMALL = 0, MEDIUM = 1, WIDE = 2, ROW = 3;
    /** Tinggi (dp) di bawah ini = widget satu baris (2 kolom x 1 baris sekitar 156 x 68 dp). */
    public static final int ROW_MAX_H_DP = 100;
    /** Batas lebar (dp) antar-ukuran: 2 kolom ~110-160, 3 kolom ~230-260, 4 kolom ~330+. */
    public static final int MEDIUM_MIN_DP = 160, WIDE_MIN_DP = 300;

    public static int sizeClass(int widthDp) {
        return widthDp >= WIDE_MIN_DP ? WIDE : (widthDp >= MEDIUM_MIN_DP ? MEDIUM : SMALL);
    }

    /** Lebar dan tinggi widget (dp); tinggi 0 = tidak diketahui. */
    public static int sizeClass(int widthDp, int heightDp) {
        if (heightDp > 0 && heightDp < ROW_MAX_H_DP) return ROW;
        return sizeClass(widthDp);
    }

    /**
     * Baris status pendek. Tanpa centang (penandanya titik berwarna di sampingnya).
     * Ukuran sedang: hanya jam ("21.16"); ukuran lebar: jam + rantai ("21.16 · 6 hari").
     */
    public static String meta(int sizeClass, boolean pending, boolean done, String chipBold, String chipRest, int streak) {
        if (pending) return "Batas 23.59";
        if (done) {
            String t = chipRest == null ? "" : chipRest;
            if (sizeClass == WIDE && streak > 1) t += (t.length() > 0 ? " \u00B7 " : "") + streak + " hari";
            return t.length() > 0 ? t : "Sudah diisi";
        }
        String t = chipBold == null ? "" : chipBold;
        return sizeClass == WIDE && chipRest != null && chipRest.length() > 0 ? t + " \u00B7 " + chipRest : t;
    }

    /**
     * Teks widget tanpa karakter: {status besar, keterangan kecil}.
     * Belum diisi: "Batas 23.59". Sudah diisi: jam (lebar: + rantai bila lebih dari 1 hari). Lainnya: nama status + keterangannya.
     */
    public static String[] plain(int sizeClass, boolean pending, boolean done, String chipBold, String chipRest, int streak) {
        if (pending) return new String[]{"Belum diisi", "Batas 23.59"};
        String rest = chipRest == null ? "" : chipRest;
        if (done) {
            String sub = rest;
            if (sizeClass == WIDE && streak > 1) sub += (sub.length() > 0 ? " \u00B7 " : "") + streak + " hari";
            return new String[]{"Sudah diisi", sub};
        }
        return new String[]{chipBold == null ? "" : chipBold, rest};
    }
}
