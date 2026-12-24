package id.pengingat.monev.core;

import java.util.Arrays;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

/**
 * Menilai respons API Monev (yang diamati dari halaman Monev di dalam aplikasi) untuk memutuskan
 * apakah isian Monev HARI INI benar-benar sudah tercatat. Prinsip: kalau ragu, anggap BELUM
 * (salah "belum" cuma bikin pengingat bunyi; salah "sudah" bikin isian yang bolong tak terkejar).
 */
public final class Detector {
    private Detector() {}

    public static final class Result {
        /** Bukti kuat: absen hari ini tercatat. */
        public final boolean done;
        /** Respons berasal dari endpoint absen/log dan terbaca (jadi "belum" pun bisa dipercaya). */
        public final boolean relevant;
        public final String detail;

        Result(boolean done, boolean relevant, String detail) {
            this.done = done;
            this.relevant = relevant;
            this.detail = detail;
        }
    }

    private static final Result IRRELEVANT = new Result(false, false, "");

    private static final String[] DATE_KEYS = {"date", "attendance_date", "log_date", "tanggal", "presence_date",
            "work_date", "day", "attendanceDate", "logDate"};
    private static final String[] STATUS_KEYS = {"status", "attendance_status", "state", "presence_status",
            "approval_status", "attendanceStatus", "approvalStatus", "log_status"};
    private static final String[] CLOCK_KEYS = {"clock_in", "check_in", "clock_in_at", "checked_in_at", "time_in",
            "jam_masuk", "clockIn", "checkIn"};
    private static final String[] ACT_KEYS = {"activity_log", "activity", "activities", "uraian", "uraian_aktivitas",
            "activityLog", "lesson_learned", "lessonLearned"};

    private static final Set<String> POS = set("PRESENT", "HADIR", "PERMIT", "PERMISSION", "IZIN", "SICK", "SAKIT",
            "LEAVE", "APPROVED", "PENDING", "WAITING", "SUBMITTED", "VERIFIED", "LATE", "ON_TIME",
            "DONE", "COMPLETED", "SELESAI", "TERKIRIM", "SENT", "DISETUJUI", "MENUNGGU");
    private static final Set<String> NEG = set("EMPTY", "NONE", "NOT_FILLED", "UNFILLED", "BELUM", "NOT_PRESENT",
            "NO_ATTENDANCE", "MISSING", "ALPHA", "ALPA", "NOT_YET", "NOT_SUBMITTED", "BELUM_ABSEN", "BELUM_DIISI");
    /** Laporan dikembalikan: masih harus diperbaiki, jadi belum boleh dianggap selesai. */
    private static final Set<String> FIX = set("REJECTED", "DITOLAK", "REVISION", "REVISI", "NEED_REVISION",
            "NEEDS_REVISION", "PERLU_REVISI");
    /** Butuh bukti kuat lain (jam masuk / isi laporan) karena bisa jadi baris bawaan sistem. */
    private static final Set<String> AMBIG = set("ABSENT", "TIDAK_HADIR", "TIDAK HADIR", "NOT_ATTEND");

    private static Set<String> set(String... v) { return new HashSet<String>(Arrays.asList(v)); }

    public static Result analyze(String url, String method, int http, String reqBody, String resBody, String today) {
        String path = pathOf(url).toLowerCase(Locale.ROOT);
        boolean att = path.contains("attendance") || path.contains("presensi") || path.contains("absen");
        boolean log = path.contains("daily-log") || path.contains("daily_log") || path.contains("dailylog")
                || path.contains("logbook");
        if (!att && !log) return IRRELEVANT;
        if (http < 200 || http > 299) return new Result(false, false, "HTTP " + http);
        String m = method == null ? "GET" : method.toUpperCase(Locale.ROOT);
        // DELETE dan metode lain tidak membuktikan apa pun (DELETE bisa membalas isi yang baru dihapus).
        if (!m.equals("GET") && !m.equals("POST") && !m.equals("PUT") && !m.equals("PATCH")) return new Result(false, false, "metode " + m);
        Object res = Json.tryParse(resBody == null ? "" : resBody.trim());
        // Ditolak aplikasi walau HTTP 2xx: bukan bukti apa pun.
        if (res instanceof Map && Boolean.FALSE.equals(((Map<?, ?>) res).get("success"))) {
            return new Result(false, !m.equals("GET"), "Monev menjawab gagal");
        }
        Rec found = res == null ? null : scan(res, today, 0);

        if (m.equals("POST") || m.equals("PUT") || m.equals("PATCH")) {
            if (path.contains("draf")) return new Result(false, true, "disimpan sebagai DRAF, belum terkirim");
            Object req = Json.tryParse(reqBody == null ? "" : reqBody.trim());
            Map<?, ?> rq = req instanceof Map ? (Map<?, ?>) req : null;
            if (rq != null && isDraft(rq)) return new Result(false, true, "disimpan sebagai DRAF, belum terkirim");
            if (found != null && found.ok) return new Result(true, true, "terkirim, " + found.why);
            if (found != null && found.why.contains("DRAF")) return new Result(false, true, "disimpan sebagai DRAF, belum terkirim");
            // Respons menyebut tanggal tapi bukan hari ini (mis. mengedit laporan hari lain): bukan bukti hari ini.
            Set<String> resDates = new java.util.TreeSet<String>();
            if (res != null) collectDates(res, resDates, 0);
            if (!resDates.isEmpty() && !resDates.contains(today)) {
                return new Result(false, true, "kiriman untuk tanggal " + resDates.iterator().next());
            }
            String st = null;
            if (rq != null) {
                String d = normDate(str(first(rq, DATE_KEYS)));
                if (d != null && !d.equals(today)) return new Result(false, true, "kiriman untuk tanggal " + d);
                st = statusOf(rq);
                if (st != null && NEG.contains(st)) return new Result(false, true, "status " + st);
                // Sama persis dengan penilaian untuk respons GET: satu aturan untuk semua jalur.
                Rec jr = judge(rq);
                if (jr.ok) return new Result(true, true, "terkirim, " + jr.why);
            }
            return new Result(false, true, "absen masuk terkirim, laporan harian belum terlihat");
        }
        if (res == null) return new Result(false, false, "bukan JSON");
        if (found != null && found.ok) return new Result(true, true, found.why);
        return new Result(false, true, found != null ? "data hari ini ada tapi " + found.why : "belum ada data hari ini");
    }

    /**
     * Riwayat dari satu halaman respons daftar log Monev: tanggal -> true (terisi, ada bukti laporan)
     * atau false (ada baris tapi belum terbukti terisi). Tanggal tanpa baris tidak muncul.
     */
    public static Map<String, Boolean> history(String resBody) {
        Map<String, Boolean> out = new java.util.TreeMap<String, Boolean>();
        Object res = Json.tryParse(resBody == null ? "" : resBody.trim());
        if (res == null) return out;
        Set<String> dates = new java.util.TreeSet<String>();
        collectDates(res, dates, 0);
        for (String d : dates) {
            Rec r = scan(res, d, 0);
            out.put(d, r != null && r.ok);
        }
        return out;
    }

    /**
     * Bentuk JSON tanpa isi: hanya nama kunci dan jenis nilai (untuk diagnosis, tanpa data pribadi).
     * Contoh: {data:[{date:s,report:s}x10],meta:{page:n}}
     */
    public static String shape(String body) {
        Object o = Json.tryParse(body == null ? "" : body.trim());
        if (o == null) return body == null ? "kosong" : "bukan JSON (" + body.length() + " karakter)";
        StringBuilder sb = new StringBuilder();
        shapeOf(o, sb, 0);
        return sb.length() > 600 ? sb.substring(0, 600) + "..." : sb.toString();
    }

    private static void shapeOf(Object o, StringBuilder sb, int depth) {
        if (o == null) { sb.append("null"); return; }
        if (depth > 5) { sb.append(".."); return; }
        if (o instanceof Map) {
            sb.append('{');
            int i = 0;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
                if (i++ > 0) sb.append(',');
                if (i > 15) { sb.append(".."); break; }
                sb.append(e.getKey()).append(':');
                shapeOf(e.getValue(), sb, depth + 1);
            }
            sb.append('}');
        } else if (o instanceof List) {
            List<?> l = (List<?>) o;
            sb.append('[');
            if (!l.isEmpty()) shapeOf(l.get(0), sb, depth + 1);
            sb.append(']');
            if (l.size() > 1) sb.append('x').append(l.size());
        } else if (o instanceof String) sb.append('s');
        else if (o instanceof Boolean) sb.append('b');
        else sb.append('n');
    }

    private static void collectDates(Object node, Set<String> out, int depth) {
        if (depth > 12 || node == null) return;
        if (node instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) node;
            String d = normDate(str(first(map, DATE_KEYS)));
            if (d != null) out.add(d);
            for (Object v : map.values()) if (v instanceof Map || v instanceof List) collectDates(v, out, depth + 1);
        } else if (node instanceof List) {
            for (Object v : (List<?>) node) collectDates(v, out, depth + 1);
        }
    }

    private static final class Rec {
        final boolean ok;
        final String why;
        Rec(boolean ok, String why) { this.ok = ok; this.why = why; }
    }

    /** Cari objek bertanggal hari ini; kembalikan yang terbukti (ok) bila ada, kalau tidak yang pertama ditemukan. */
    private static Rec scan(Object node, String today, int depth) {
        if (depth > 12 || node == null) return null;
        Rec firstBad = null;
        if (node instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) node;
            String d = normDate(str(first(map, DATE_KEYS)));
            if (today.equals(d)) {
                Rec r = judge(map);
                if (r.ok) return r;
                firstBad = r;
            }
            for (Object v : map.values()) {
                if (v instanceof Map || v instanceof List) {
                    Rec r = scan(v, today, depth + 1);
                    if (r != null && r.ok) return r;
                    if (r != null && firstBad == null) firstBad = r;
                }
            }
        } else if (node instanceof List) {
            for (Object v : (List<?>) node) {
                Rec r = scan(v, today, depth + 1);
                if (r != null && r.ok) return r;
                if (r != null && firstBad == null) firstBad = r;
            }
        }
        return firstBad;
    }

    private static Rec judge(Map<?, ?> map) {
        if (isDraft(map)) return new Rec(false, "masih DRAF");
        String st = statusOf(map);
        if (st != null && NEG.contains(st)) return new Rec(false, "status " + st);
        if (st != null && FIX.contains(st)) return new Rec(false, "status " + st + ", perlu diperbaiki");
        if (Boolean.FALSE.equals(map.get("is_submitted")) || Boolean.FALSE.equals(map.get("submitted"))
                || (map.containsKey("submitted_at") && map.get("submitted_at") == null)) return new Rec(false, "belum dikirim");
        Object clock = first(map, CLOCK_KEYS);
        boolean act = nonEmpty(first(map, ACT_KEYS));
        if (!act) {
            for (Object v : map.values()) {
                if (v instanceof Map && nonEmpty(first((Map<?, ?>) v, ACT_KEYS))) { act = true; break; }
            }
        }
        boolean hasLog = act && !(st != null && AMBIG.contains(st));
        if (hasLog) {
            return new Rec(true, nonEmpty(clock) ? "jam masuk " + clockText(str(clock))
                    : "laporan terisi" + (st != null ? " (" + st + ")" : ""));
        }
        if (st != null && AMBIG.contains(st)) return new Rec(false, "status " + st + " tanpa isi laporan");
        if (nonEmpty(clock) || (st != null && POS.contains(st))) {
            return new Rec(false, "absen masuk tercatat, laporan harian belum terlihat");
        }
        return new Rec(false, "tanpa bukti terisi");
    }

    private static boolean isDraft(Map<?, ?> map) {
        Object f = map.get("is_draft");
        if (f == null) f = map.get("isDraft");
        if (f == null) f = map.get("draft");
        if (Boolean.TRUE.equals(f) || Double.valueOf(1).equals(f)) return true;
        if (f instanceof String) {
            String s = ((String) f).trim().toLowerCase(Locale.ROOT);
            if (s.equals("true") || s.equals("1") || s.equals("yes")) return true;
        }
        for (String k : STATUS_KEYS) {
            Object v = map.get(k);
            if (v instanceof String && ((String) v).toUpperCase(Locale.ROOT).contains("DRAF")) return true;
        }
        return false;
    }

    private static String statusOf(Map<?, ?> map) {
        String firstSeen = null;
        for (String k : STATUS_KEYS) {
            Object v = map.get(k);
            if (!(v instanceof String)) continue;
            String u = ((String) v).trim().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
            if (u.length() == 0) continue;
            if (NEG.contains(u) || FIX.contains(u)) return u;
            if (firstSeen == null) firstSeen = u;
        }
        return firstSeen;
    }

    private static Object first(Map<?, ?> map, String[] keys) {
        for (String k : keys) {
            Object v = map.get(k);
            if (v != null) return v;
        }
        return null;
    }

    private static boolean nonEmpty(Object v) {
        if (v == null) return false;
        if (v instanceof String) return hasText((String) v);
        if (v instanceof List) {
            for (Object o : (List<?>) v) if (nonEmpty(o)) return true;
            return false;
        }
        if (v instanceof Map) return !((Map<?, ?>) v).isEmpty();
        return false; // boolean dan angka bukan isi laporan
    }

    /** Teks isian sungguhan: minimal 5 karakter dan ada hurufnya ("-" atau "0" bukan laporan). */
    private static boolean hasText(String s) {
        String t = s.trim();
        if (t.length() < 5) return false;
        for (int i = 0; i < t.length(); i++) if (Character.isLetter(t.charAt(i))) return true;
        return false;
    }

    private static String str(Object v) { return v instanceof String ? (String) v : null; }

    private static String clockText(String v) {
        if (v == null) return "tercatat";
        String d = v.trim();
        if (d.length() >= 16 && (d.charAt(10) == 'T' || d.charAt(10) == ' ')) {
            Long ms = epochOf(d);
            if (ms != null) return Plan.fmtClock(ms);
            return d.substring(11, 16);
        }
        return d.length() > 8 ? d.substring(0, 8) : d;
    }

    /** Ubah berbagai bentuk tanggal ke yyyy-MM-dd (WIB). Tanggal+jam berzona dikonversi ke WIB dulu. */
    public static String normDate(String v) {
        if (v == null) return null;
        v = v.trim();
        if (Plan.isDate(v)) return v;
        if (v.length() == 10 && (v.charAt(2) == '-' || v.charAt(2) == '/') && v.charAt(5) == v.charAt(2)) {
            String iso = v.substring(6, 10) + "-" + v.substring(3, 5) + "-" + v.substring(0, 2);
            return Plan.isDate(iso) ? iso : null;
        }
        if (v.length() >= 16 && Plan.isDate(v.substring(0, 10)) && (v.charAt(10) == 'T' || v.charAt(10) == ' ')) {
            Long ms = epochOf(v);
            return ms != null ? Plan.dateKey(ms) : v.substring(0, 10);
        }
        return null;
    }

    /** Epoch untuk "yyyy-MM-ddTHH:mm[:ss[.SSS]](Z|+hh:mm)"; null bila tanpa zona atau tak terbaca. */
    private static Long epochOf(String v) {
        try {
            int tz = -1;
            for (int k = 16; k < v.length(); k++) {
                char ch = v.charAt(k);
                if (ch == 'Z' || ch == '+' || ch == '-') { tz = k; break; }
            }
            if (tz < 0) return null;
            int offMin = 0;
            if (v.charAt(tz) != 'Z') {
                String o = v.substring(tz + 1).replace(":", "");
                if (o.length() < 2) return null;
                int oh = Integer.parseInt(o.substring(0, 2));
                int om = o.length() >= 4 ? Integer.parseInt(o.substring(2, 4)) : 0;
                offMin = (oh * 60 + om) * (v.charAt(tz) == '-' ? -1 : 1);
            }
            int sec = 0;
            if (v.length() >= 19 && v.charAt(16) == ':') sec = Integer.parseInt(v.substring(17, 19));
            Calendar c = new GregorianCalendar(TimeZone.getTimeZone("UTC"), Locale.US);
            c.clear();
            c.set(Integer.parseInt(v.substring(0, 4)), Integer.parseInt(v.substring(5, 7)) - 1,
                    Integer.parseInt(v.substring(8, 10)), Integer.parseInt(v.substring(11, 13)),
                    Integer.parseInt(v.substring(14, 16)), sec);
            return c.getTimeInMillis() - offMin * 60000L;
        } catch (RuntimeException e) {
            return null;
        }
    }

    // ---------- util URL / token ----------

    public static String pathOf(String url) {
        if (url == null) return "";
        int s = url.indexOf("://");
        int p = url.indexOf('/', s < 0 ? 0 : s + 3);
        if (p < 0) return "/";
        int q = url.indexOf('?', p);
        int h = url.indexOf('#', p);
        int end = url.length();
        if (q >= 0) end = Math.min(end, q);
        if (h >= 0) end = Math.min(end, h);
        return url.substring(p, end);
    }

    public static String hostOf(String url) {
        if (url == null) return "";
        int s = url.indexOf("://");
        if (s < 0) return "";
        // Host berakhir di /, ?, #, atau \ (browser memperlakukan \ seperti /).
        int p = url.length();
        for (int i = s + 3; i < url.length(); i++) {
            char ch = url.charAt(i);
            if (ch == '/' || ch == '?' || ch == '#' || ch == '\\') { p = i; break; }
        }
        String h = url.substring(s + 3, p);
        int at = h.lastIndexOf('@');
        if (at >= 0) h = h.substring(at + 1);
        int c = h.indexOf(':');
        if (c >= 0) h = h.substring(0, c);
        return h.toLowerCase(Locale.ROOT);
    }

    public static boolean isKemnakerHost(String url) {
        String h = hostOf(url);
        return h.equals("kemnaker.go.id") || h.endsWith(".kemnaker.go.id");
    }

    public static boolean isMaganghubHost(String url) {
        String h = hostOf(url);
        return h.equals("maganghub.kemnaker.go.id") || h.endsWith(".maganghub.kemnaker.go.id");
    }

    public static boolean isMonevApi(String url) {
        String h = hostOf(url);
        return (h.equals("maganghub.kemnaker.go.id") || h.endsWith(".maganghub.kemnaker.go.id"))
                && pathOf(url).contains("/api/");
    }

    /** "Bearer xxx" -> "xxx"; selain itu null. */
    public static String bearer(String auth) {
        if (auth == null) return null;
        auth = auth.trim();
        if (auth.length() > 27 && auth.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String t = auth.substring(7).trim();
            return t.indexOf(' ') < 0 ? t : null;
        }
        return null;
    }

    /** ".../api/v1/daily-logs?x" -> ".../api/v1" */
    public static String apiBase(String url) {
        if (url == null) return null;
        int a = url.indexOf("/api/");
        if (a < 0 || !url.startsWith("https://")) return null;
        int end = a + 4;
        int nx = url.indexOf('/', a + 5);
        String seg = nx < 0 ? url.substring(a + 5) : url.substring(a + 5, nx);
        if (seg.matches("v\\d+")) end = a + 5 + seg.length();
        return url.substring(0, end);
    }
}
