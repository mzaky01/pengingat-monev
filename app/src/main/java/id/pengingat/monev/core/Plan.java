package id.pengingat.monev.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * Logika murni (tanpa Android): tanggal WIB, hari kerja/libur, dan jadwal pengingat.
 * Batas absen Monev = 23.59 WIB, jadi semua hitungan memakai zona Asia/Jakarta.
 */
public final class Plan {
    private Plan() {}

    public static final TimeZone WIB = TimeZone.getTimeZone("Asia/Jakarta");

    /** Jenis kejadian jadwal (bit flag). */
    public static final int T_REFRESH = 1, T_GENTLE = 2, T_ALARM = 4, T_CHECK = 8, T_SNOOZE = 16;
    /** Status harian. */
    public static final int S_NONE = 0, S_DONE = 1, S_SKIP = 2;
    /** Jenis hari. K_UNSURE: terdaftar libur, tetapi belum terbaca dari MagangHub hari ini, jadi tetap diingatkan. */
    public static final int K_WORK = 0, K_OFF = 1, K_HOLIDAY = 2, K_UNSURE = 3, K_ENDED = 4, K_BEFORE = 5;

    public static final int DEADLINE_MIN = 23 * 60 + 59;

    private static final String[] HARI = {"Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu"};
    private static final String[] BULAN = {"Januari", "Februari", "Maret", "April", "Mei", "Juni", "Juli",
            "Agustus", "September", "Oktober", "November", "Desember"};

    public interface StatusLookup { int status(String dateKey); }

    public static final class Holiday {
        public final String name;
        public final boolean uncertain;
        public Holiday(String name, boolean uncertain) { this.name = name; this.uncertain = uncertain; }
    }

    public static final class Event {
        public final long time;
        public final int types;
        public Event(long time, int types) { this.time = time; this.types = types; }
    }

    public static final class Config {
        /** indeks 0 = Senin ... 6 = Minggu */
        public boolean[] workdays = {true, true, true, true, true, false, false};
        public int[] gentle = new int[0];
        public int[] alarm = new int[0];
        public Map<String, Holiday> holidays = new LinkedHashMap<String, Holiday>();
        public String startDate;
        public String endDate;
        /** Tanggal yang jenisnya sudah dijawab MagangHub (hari ini), atau null. */
        public String knownDay;
        public int knownKind;
        /** true = di hari libur tetap ada cek senyap, kalau-kalau MagangHub mencabut liburnya. */
        public boolean recheck;

        public int kind(String dateKey) {
            if (isDate(startDate) && dateKey.compareTo(startDate) < 0) return K_BEFORE;
            if (isDate(endDate) && dateKey.compareTo(endDate) > 0) return K_ENDED;
            if (dateKey.equals(knownDay)) return knownKind;
            Holiday h = holidays.get(dateKey);
            if (h != null && !h.uncertain) return K_HOLIDAY;
            if (!workdays[dow(dateKey)]) return K_OFF;
            if (h != null) return K_UNSURE;
            return K_WORK;
        }
    }

    // ---------- tanggal & waktu ----------

    private static Calendar cal() {
        Calendar c = new GregorianCalendar(WIB, Locale.US);
        c.setLenient(true);
        return c;
    }

    public static boolean isDate(String s) {
        if (s == null || s.length() != 10 || s.charAt(4) != '-' || s.charAt(7) != '-') return false;
        for (int k = 0; k < 10; k++) {
            if (k == 4 || k == 7) continue;
            char ch = s.charAt(k);
            if (ch < '0' || ch > '9') return false;
        }
        int m = Integer.parseInt(s.substring(5, 7)), d = Integer.parseInt(s.substring(8, 10));
        return m >= 1 && m <= 12 && d >= 1 && d <= 31;
    }

    /** yyyy-MM-dd menurut WIB. */
    public static String dateKey(long ms) {
        Calendar c = cal();
        c.setTimeInMillis(ms);
        return String.format(Locale.US, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1,
                c.get(Calendar.DAY_OF_MONTH));
    }

    public static long atMinute(String dateKey, int minuteOfDay) {
        Calendar c = cal();
        c.clear();
        c.set(Integer.parseInt(dateKey.substring(0, 4)), Integer.parseInt(dateKey.substring(5, 7)) - 1,
                Integer.parseInt(dateKey.substring(8, 10)), minuteOfDay / 60, minuteOfDay % 60, 0);
        return c.getTimeInMillis();
    }

    public static long deadline(String dateKey) { return atMinute(dateKey, DEADLINE_MIN); }

    public static String addDays(String dateKey, int n) {
        return dateKey(atMinute(dateKey, 12 * 60) + n * 86400000L);
    }

    /** 0 = Senin ... 6 = Minggu */
    public static int dow(String dateKey) {
        Calendar c = cal();
        c.setTimeInMillis(atMinute(dateKey, 12 * 60));
        int d = c.get(Calendar.DAY_OF_WEEK); // 1 = Minggu
        return (d + 5) % 7;
    }

    public static int minuteOfDay(long ms) {
        Calendar c = cal();
        c.setTimeInMillis(ms);
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
    }

    public static String fmtMinute(int m) {
        return String.format(Locale.US, "%02d:%02d", m / 60, m % 60);
    }

    public static String fmtClock(long ms) { return fmtMinute(minuteOfDay(ms)); }

    /** "Rabu, 11 November 2026" */
    public static String longDate(String dateKey) {
        return HARI[dow(dateKey)] + ", " + Integer.parseInt(dateKey.substring(8, 10)) + " "
                + BULAN[Integer.parseInt(dateKey.substring(5, 7)) - 1] + " " + dateKey.substring(0, 4);
    }

    /** "Rab 11 Nov" */
    public static String shortDate(String dateKey) {
        return HARI[dow(dateKey)].substring(0, 3) + " " + Integer.parseInt(dateKey.substring(8, 10)) + " "
                + BULAN[Integer.parseInt(dateKey.substring(5, 7)) - 1].substring(0, 3);
    }

    /** "2 j 15 m", "8 m", atau "habis" */
    public static String fmtRemaining(long ms) {
        if (ms <= 0) return "habis";
        long min = (ms + 59999) / 60000;
        if (min >= 60) return (min / 60) + " j " + (min % 60) + " m";
        return min + " m";
    }

    // ---------- parsing pengaturan ----------

    /** "16:30, 21.00 23:5" -> menit urut naik tanpa duplikat; entri tak valid dilewati. */
    public static int[] parseTimes(String csv) {
        List<Integer> out = new ArrayList<Integer>();
        if (csv != null) {
            for (String part : csv.split("[,;\\s]+")) {
                int m = parseTime(part);
                if (m >= 0 && !out.contains(m)) out.add(m);
            }
        }
        int[] a = new int[out.size()];
        for (int k = 0; k < a.length; k++) a[k] = out.get(k);
        Arrays.sort(a);
        return a;
    }

    /** @return menit sejak tengah malam, atau -1 bila tidak valid */
    public static int parseTime(String t) {
        if (t == null) return -1;
        t = t.trim();
        int sep = t.indexOf(':');
        if (sep < 0) sep = t.indexOf('.');
        if (sep <= 0 || sep == t.length() - 1) return -1;
        try {
            int h = Integer.parseInt(t.substring(0, sep)), m = Integer.parseInt(t.substring(sep + 1));
            if (h < 0 || h > 23 || m < 0 || m > 59) return -1;
            return h * 60 + m;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** @return null bila semua entri valid, atau entri pertama yang salah. */
    public static String firstBadTime(String csv) {
        if (csv == null) return null;
        for (String part : csv.split("[,;\\s]+")) {
            if (part.length() == 0) continue;
            if (parseTime(part) < 0) return part;
        }
        return null;
    }

    public static String joinTimes(int[] a) {
        StringBuilder b = new StringBuilder();
        for (int k = 0; k < a.length; k++) {
            if (k > 0) b.append(", ");
            b.append(fmtMinute(a[k]));
        }
        return b.toString();
    }

    /** Satu baris per tanggal: "2026-12-25 Natal". */
    public static Map<String, Holiday> parseHolidays(String text) {
        Map<String, Holiday> m = new LinkedHashMap<String, Holiday>();
        if (text == null) return m;
        for (String line : text.split("\n")) {
            line = line.trim();
            if (line.length() < 10 || line.charAt(0) == '#') continue;
            String d = line.substring(0, 10);
            if (!isDate(d)) continue;
            m.put(d, new Holiday(line.substring(10).trim(), false));
        }
        return m;
    }

    /** "1111100" -> boolean[7] mulai Senin. */
    public static boolean[] parseWorkdays(String bits) {
        boolean[] w = {true, true, true, true, true, false, false};
        if (bits != null && bits.length() == 7) {
            for (int k = 0; k < 7; k++) w[k] = bits.charAt(k) == '1';
        }
        return w;
    }

    // ---------- jadwal ----------

    public static boolean needsReminder(Config c, String dateKey, int status) {
        return asks(c.kind(dateKey)) && status == S_NONE;
    }

    /** Jenis hari yang masih meminta laporan. */
    public static boolean asks(int kind) { return kind == K_WORK || kind == K_UNSURE; }

    public static boolean isOff(int kind) { return kind == K_OFF || kind == K_HOLIDAY; }

    /** Hari kerja pertama sesudah dateKey, atau null bila magang selesai lebih dulu. */
    public static String nextWork(Config c, String dateKey) {
        for (int i = 1; i <= 60; i++) {
            String d = addDays(dateKey, i);
            int k = c.kind(d);
            if (asks(k)) return d;
            if (k == K_ENDED) return null;
        }
        return null;
    }

    /** Jam cek senyap di hari libur: jam notifikasi dan alarm pertama. */
    private static List<Integer> checkTimes(Config c) {
        List<Integer> l = new ArrayList<Integer>();
        for (int m : c.gentle) l.add(m);
        if (c.alarm.length > 0) l.add(c.alarm[0]);
        return l;
    }

    private static boolean rechecks(Config c, String dateKey, int status) {
        return c.recheck && status == S_NONE && isOff(c.kind(dateKey));
    }

    /** true = jam cek senyap hari libur jatuh di (lastTick, now]. */
    public static boolean dueCheck(Config c, long lastTick, long now, StatusLookup st) {
        String today = dateKey(now);
        if (!rechecks(c, today, st.status(today))) return false;
        for (int m : checkTimes(c)) {
            long t = atMinute(today, m);
            if (t > lastTick && t <= now) return true;
        }
        return false;
    }

    /** Kejadian berikutnya setelah {@code now}. Selalu ada (minimal penyegaran 00:01 besok). */
    public static Event next(Config c, long now, StatusLookup st, long snoozeUntil) {
        String today = dateKey(now);
        long best = atMinute(addDays(today, 1), 1);
        int types = T_REFRESH;
        if (snoozeUntil > now && needsReminder(c, today, st.status(today))
                && snoozeUntil <= deadline(today) + 60000L) {
            if (snoozeUntil < best) { best = snoozeUntil; types = T_SNOOZE; }
        }
        for (int d = 0; d <= 1; d++) {
            String key = addDays(today, d);
            if (rechecks(c, key, st.status(key))) {
                for (int m : checkTimes(c)) {
                    long t = atMinute(key, m);
                    if (t > now && t < best) { best = t; types = T_CHECK; }
                }
            }
            if (!needsReminder(c, key, st.status(key))) continue;
            int[][] lists = {c.gentle, c.alarm};
            int[] flags = {T_GENTLE, T_ALARM};
            for (int li = 0; li < 2; li++) {
                for (int m : lists[li]) {
                    long t = atMinute(key, m);
                    if (t <= now) continue;
                    if (t < best) { best = t; types = flags[li]; }
                    else if (t == best) types |= flags[li];
                }
            }
        }
        return new Event(best, types);
    }

    /** Waktu alarm layar penuh (atau tunda) berikutnya, atau 0 bila tidak ada. Dipakai sebagai alarm cadangan. */
    public static long nextRing(Config c, long now, StatusLookup st, long snoozeUntil) {
        String today = dateKey(now);
        long best = 0;
        if (snoozeUntil > now && needsReminder(c, today, st.status(today)) && snoozeUntil <= deadline(today) + 60000L) best = snoozeUntil;
        for (int d = 0; d <= 1; d++) {
            String key = addDays(today, d);
            if (!needsReminder(c, key, st.status(key))) continue;
            for (int m : c.alarm) {
                long t = atMinute(key, m);
                if (t > now && (best == 0 || t < best)) best = t;
            }
        }
        return best;
    }

    /**
     * Kejadian hari ini yang jatuh di (lastTick, now]. Dipakai saat alarm berbunyi atau HP baru menyala,
     * supaya pengingat yang terlewat tetap dijalankan.
     */
    public static int due(Config c, long lastTick, long now, StatusLookup st, long snoozeUntil) {
        String today = dateKey(now);
        if (!needsReminder(c, today, st.status(today))) return 0;
        long from = Math.max(lastTick, atMinute(today, 0) - 1);
        int types = 0;
        int[][] lists = {c.gentle, c.alarm};
        int[] flags = {T_GENTLE, T_ALARM};
        for (int li = 0; li < 2; li++) {
            for (int m : lists[li]) {
                long t = atMinute(today, m);
                if (t > from && t <= now) types |= flags[li];
            }
        }
        if (snoozeUntil > from && snoozeUntil <= now) types |= T_SNOOZE;
        return types;
    }

    /** Pengingat sungguhan berikutnya (tanpa penyegaran), sampai 21 hari ke depan; null bila tidak ada. */
    public static Event nextReminder(Config c, long now, StatusLookup st, long snoozeUntil) {
        String today = dateKey(now);
        long best = Long.MAX_VALUE;
        int types = 0;
        if (snoozeUntil > now && needsReminder(c, today, st.status(today))) { best = snoozeUntil; types = T_SNOOZE; }
        for (int d = 0; d <= 21; d++) {
            String key = addDays(today, d);
            if (!needsReminder(c, key, st.status(key))) continue;
            int[][] lists = {c.gentle, c.alarm};
            int[] flags = {T_GENTLE, T_ALARM};
            for (int li = 0; li < 2; li++) {
                for (int m : lists[li]) {
                    long t = atMinute(key, m);
                    if (t <= now) continue;
                    if (t < best) { best = t; types = flags[li]; }
                    else if (t == best) types |= flags[li];
                }
            }
            if (best != Long.MAX_VALUE && best <= atMinute(key, DEADLINE_MIN)) break;
        }
        return best == Long.MAX_VALUE ? null : new Event(best, types);
    }
}
