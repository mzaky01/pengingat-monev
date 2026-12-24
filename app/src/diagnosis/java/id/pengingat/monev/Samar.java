package id.pengingat.monev;

import id.pengingat.monev.core.Detector;
import id.pengingat.monev.core.Json;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Menyamarkan balasan Monev sebelum masuk berkas. Semua nilai disamarkan kecuali yang ada di daftar boleh,
 * jadi kolom yang belum dikenal tidak pernah ikut tertulis.
 */
final class Samar {
    private Samar() {}

    private static final Set<String> TANGGAL = set("date", "start_date", "end_date", "period_start", "period_end",
            "internship_start_date", "internship_end_date");
    private static final Set<String> STATUS = set("status", "state", "approval_status");
    private static final Set<String> ANGKA = set("page", "page_size", "limit", "total", "total_pages");
    private static final Set<String> YA_TIDAK = set("success", "is_holiday", "is_scheduled_off_day", "has_attendance",
            "is_active");
    private static final Set<String> QUERY = set("page", "limit", "date", "start_date", "end_date", "year", "month");
    private static final Set<String> HARI = set("SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY");

    private static final String RE_TANGGAL = "\\d{4}-\\d{2}-\\d{2}([T ][0-9:.+Z-]{0,24})?";
    private static final String RE_KODE = "[A-Z][A-Z_]{1,40}";

    private static Set<String> set(String... v) { return new HashSet<String>(Arrays.asList(v)); }

    /** Endpoint yang isinya perlu dilihat; selain ini hanya alamat dan kode balasannya yang dicatat. */
    static boolean perluIsi(String url) {
        String p = Detector.pathOf(url).toLowerCase(Locale.ROOT);
        return p.endsWith("/users/me") || p.endsWith("/users/me/home") || p.endsWith("/holidays")
                || p.endsWith("/attendances") || p.endsWith("/daily-logs");
    }

    static String alamat(String url) {
        StringBuilder b = new StringBuilder();
        for (String s : Detector.pathOf(url).split("/")) {
            if (s.length() == 0) continue;
            b.append('/').append(s.matches("v\\d{1,2}|[a-z]{1,24}([-_][a-z]{1,24}){0,5}") ? s : "<id>");
        }
        int q = url.indexOf('?');
        if (q < 0) return b.toString();
        String sep = "?";
        for (String kv : url.substring(q + 1).split("[&#]")) {
            int e = kv.indexOf('=');
            String k = e < 0 ? kv : kv.substring(0, e);
            String v = e < 0 ? "" : kv.substring(e + 1);
            boolean boleh = QUERY.contains(k) && v.matches("\\d{1,4}|\\d{4}-\\d{2}-\\d{2}");
            b.append(sep).append(kunci(k)).append('=').append(boleh ? v : "<disamarkan>");
            sep = "&";
        }
        return b.toString();
    }

    static String isi(String url, String body) {
        Object o = Json.tryParse(body == null ? "" : body.trim());
        if (o == null) return "(bukan JSON, " + (body == null ? 0 : body.length()) + " karakter)";
        String p = Detector.pathOf(url).toLowerCase(Locale.ROOT);
        StringBuilder b = new StringBuilder();
        tulis(o, "", p.endsWith("/holidays"), p.endsWith("/users/me"), b, 0);
        return b.toString();
    }

    private static void tulis(Object o, String key, boolean libur, boolean profil, StringBuilder b, int lv) {
        if (lv > 12) { b.append("\"<dalam>\""); return; }
        if (o instanceof Map) {
            Map<?, ?> m = (Map<?, ?>) o;
            if (m.isEmpty()) { b.append("{}"); return; }
            b.append('{');
            String sep = "\n";
            for (Map.Entry<?, ?> e : m.entrySet()) {
                String k = String.valueOf(e.getKey());
                b.append(sep);
                indent(b, lv + 1);
                b.append(Json.quote(kunci(k))).append(": ");
                tulis(e.getValue(), k, libur || k.equals("holiday") || k.equals("holidays"),
                        profil && !k.equals("participant_status"), b, lv + 1);
                sep = ",\n";
            }
            b.append('\n');
            indent(b, lv);
            b.append('}');
        } else if (o instanceof List) {
            List<?> l = (List<?>) o;
            int max = libur ? 200 : (key.equals("off_days") ? 7 : 3);
            b.append('[');
            String sep = "\n";
            for (int i = 0; i < l.size() && i < max; i++) {
                b.append(sep);
                indent(b, lv + 1);
                tulis(l.get(i), key, libur, profil, b, lv + 1);
                sep = ",\n";
            }
            if (l.size() > max) {
                b.append(sep);
                indent(b, lv + 1);
                b.append("\"<").append(l.size() - max).append(" lagi>\"");
            }
            if (!l.isEmpty()) { b.append('\n'); indent(b, lv); }
            b.append(']');
        } else if (o == null) {
            b.append("null");
        } else if (o instanceof Boolean) {
            b.append(YA_TIDAK.contains(key) ? o.toString() : "\"<ya/tidak>\"");
        } else if (o instanceof Double) {
            double d = (Double) o;
            b.append(ANGKA.contains(key) && d == Math.rint(d) ? String.valueOf((long) d) : "\"<angka>\"");
        } else {
            b.append(Json.quote(teks(String.valueOf(o), key, libur, profil)));
        }
    }

    private static String teks(String v, String key, boolean libur, boolean profil) {
        if (v.matches(RE_TANGGAL)) return TANGGAL.contains(key) ? v : "<tanggal>";
        if (key.equals("off_days") && HARI.contains(v.trim().toUpperCase(Locale.ROOT))) return v;
        if (v.matches(RE_KODE)) {
            if (STATUS.contains(key) && !profil) return v;
            if (libur && (key.equals("scope") || key.equals("type"))) return v;
        }
        if (libur && key.equals("name") && v.length() <= 100 && v.indexOf('@') < 0 && !v.matches(".*\\d{5,}.*")) return v;
        return v.length() == 0 ? "" : "<teks>";
    }

    private static String kunci(String k) {
        return k.matches("[A-Za-z_][A-Za-z0-9_]{0,40}") && !k.matches(".*\\d{4,}.*") || k.matches("\\d{4}-\\d{2}-\\d{2}")
                ? k : "<kunci>";
    }

    private static void indent(StringBuilder b, int n) {
        for (int i = 0; i < n; i++) b.append(' ');
    }
}
