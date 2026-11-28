package id.pengingat.monev.core;

/**
 * Deteksi alarm yang seharusnya berbunyi tetapi tidak. Alarm dianggap berbunyi bila ada pemeriksaan
 * jadwal (tick) dalam {@link #GRACE_MS} setelah jamnya. Hanya melihat kemarin dan hari ini.
 */
public final class Missed {
    private Missed() {}

    public static final long GRACE_MS = 10 * 60000L;

    /**
     * @param ticks  waktu-waktu jadwal dijalankan (urutan bebas)
     * @param since  abaikan alarm sebelum waktu ini (mis. awal pencatatan atau pengaturan terakhir diubah)
     * @return waktu alarm terlewat paling akhir, atau 0 bila tidak ada
     */
    public static long latest(Plan.Config c, long now, long[] ticks, long since, Plan.StatusLookup st) {
        String today = Plan.dateKey(now);
        long best = 0;
        for (int d = -1; d <= 0; d++) {
            String key = Plan.addDays(today, d);
            if (!Plan.needsReminder(c, key, st.status(key))) continue;
            for (int m : c.alarm) {
                long t = Plan.atMinute(key, m);
                if (t < since || t > now - GRACE_MS) continue;
                boolean rang = false;
                for (long k : ticks) {
                    if (k >= t && k <= t + GRACE_MS) { rang = true; break; }
                }
                if (!rang && t > best) best = t;
            }
        }
        return best;
    }

    /** "Alarm jam 21.00 kemarin tidak berbunyi" / "... hari ini ...". */
    public static String label(long missedAt, long now) {
        boolean today = Plan.dateKey(missedAt).equals(Plan.dateKey(now));
        return "Alarm jam " + Plan.fmtClock(missedAt).replace(':', '.') + (today ? " hari ini" : " kemarin")
                + " tidak berbunyi.";
    }
}
