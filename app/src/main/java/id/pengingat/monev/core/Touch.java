package id.pengingat.monev.core;

/** Hitungan ketukan pada karakter: 1-3 biasa, 4-6 kesal, 7+ ngambek; hitungan mulai lagi setelah jeda. */
public final class Touch {
    public static final long RESET_MS = 6000;
    private int taps;
    private long last;

    /** Catat satu ketukan pada waktu nowMs; mengembalikan tingkat (0, 1, 2). */
    public int tap(long nowMs) {
        if (taps > 0 && nowMs - last > RESET_MS) taps = 0;
        last = nowMs;
        taps++;
        return tier(taps);
    }

    public int count() { return taps; }

    public static int tier(int n) { return n <= 3 ? 0 : (n <= 6 ? 1 : 2); }
}
