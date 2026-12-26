package id.pengingat.monev.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Membaca libur, jadwal, dan masa magang dari balasan MagangHub, dengan aturan yang sama seperti situsnya. */
public final class LiburMonev {
    private LiburMonev() {}

    private static final String[] DAYS = {"MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"};

    /** Jawaban beranda untuk hari ini. */
    public static final class Today {
        public final int kind;
        public final String name;
        Today(int kind, String name) { this.kind = kind; this.name = name; }
    }

    public static final class Profile {
        /** null bila MagangHub tidak memberi tanggalnya. */
        public final String start, end;
        /** Hari kerja "1111100" mulai Senin; tujuh angka 1 bila tidak ada libur mingguan. */
        public final String workdays;
        final String province, regency;
        Profile(String start, String end, String workdays, String province, String regency) {
            this.start = start;
            this.end = end;
            this.workdays = workdays;
            this.province = province;
            this.regency = regency;
        }
    }

    public static final class Row {
        final String date, name, scope, type, province, regency;
        Row(String date, String name, String scope, String type, String province, String regency) {
            this.date = date;
            this.name = name;
            this.scope = scope;
            this.type = type;
            this.province = province;
            this.regency = regency;
        }
    }

    public static final class Page {
        public final List<Row> rows = new ArrayList<Row>();
        /** Banyaknya baris mentah di halaman ini, termasuk yang tanggalnya tak terbaca. */
        public int raw;
        public int total;
    }

    /** null = balasan tidak bisa dibaca (jangan dianggap libur maupun masuk). */
    public static Today today(String body) {
        Map<?, ?> d = data(body);
        if (d == null) return null;
        Object h = d.get("is_holiday"), o = d.get("is_scheduled_off_day");
        if (Boolean.TRUE.equals(h)) {
            Object x = d.get("holiday");
            String n = x instanceof Map ? text(((Map<?, ?>) x).get("name")) : "";
            return new Today(Plan.K_HOLIDAY, n);
        }
        if (Boolean.TRUE.equals(o)) return new Today(Plan.K_OFF, "");
        if (Boolean.FALSE.equals(h) && Boolean.FALSE.equals(o)) return new Today(Plan.K_WORK, "");
        return null;
    }

    public static Profile profile(String body) {
        Map<?, ?> d = data(body);
        if (d == null || !d.containsKey("internship_start_date") && !d.containsKey("off_days")) return null;
        return new Profile(date(d.get("internship_start_date")), date(d.get("internship_end_date")), workdays(d.get("off_days")),
                code(d.get("internship_location_province_code")), code(d.get("internship_location_regency_code")));
    }

    private static String workdays(Object off) {
        char[] w = "1111111".toCharArray();
        if (off instanceof List) {
            for (Object x : (List<?>) off) {
                String s = text(x).toUpperCase(Locale.ROOT);
                for (int i = 0; i < 7; i++) if (DAYS[i].equals(s)) w[i] = '0';
            }
        }
        return new String(w);
    }

    /** Satu halaman daftar libur, atau null bila balasannya bukan daftar yang dikenal. */
    public static Page page(String body) {
        Object o = Json.tryParse(body == null ? "" : body.trim());
        if (!(o instanceof Map)) return null;
        Object l = ((Map<?, ?>) o).get("data"), t = ((Map<?, ?>) o).get("total");
        if (!(l instanceof List) || !(t instanceof Double)) return null;
        Page p = new Page();
        p.total = ((Double) t).intValue();
        p.raw = ((List<?>) l).size();
        for (Object x : (List<?>) l) {
            if (!(x instanceof Map)) continue;
            Map<?, ?> m = (Map<?, ?>) x;
            String d = date(m.get("date"));
            if (d == null) continue;
            p.rows.add(new Row(d, text(m.get("name")), text(m.get("scope")), text(m.get("type")),
                    code(m.get("province_code")), code(m.get("regency_code"))));
        }
        return p;
    }

    /** Libur yang berlaku untuk lokasi magang ini, tanggal -> nama, urut tanggal. */
    public static Map<String, String> filter(List<Row> rows, Profile p) {
        Map<String, Row> best = new TreeMap<String, Row>();
        for (Row r : rows) {
            if (!applies(r, p)) continue;
            Row old = best.get(r.date);
            if (old == null || scope(r) > scope(old) || scope(r) == scope(old) && type(r) > type(old)) best.put(r.date, r);
        }
        Map<String, String> out = new LinkedHashMap<String, String>();
        for (Row r : best.values()) out.put(r.date, r.name);
        return out;
    }

    private static boolean applies(Row r, Profile p) {
        if ("NATIONAL".equals(r.scope)) return true;
        String mine = "PROVINCE".equals(r.scope) ? p.province : p.regency;
        String its = "PROVINCE".equals(r.scope) ? r.province : r.regency;
        return mine.length() > 0 && mine.equals(its);
    }

    private static int scope(Row r) {
        return "REGENCY".equals(r.scope) ? 3 : ("PROVINCE".equals(r.scope) ? 2 : 1);
    }

    private static int type(Row r) {
        return "FORCE_MAJEURE".equals(r.type) ? 3 : ("REGIONAL".equals(r.type) ? 2 : 1);
    }

    /** Bentuk simpan: satu baris "tanggal nama", dibaca lagi oleh {@link Plan#parseHolidays}. */
    public static String save(Map<String, String> days) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, String> e : days.entrySet()) {
            b.append(e.getKey()).append(' ').append(oneLine(e.getValue())).append('\n');
        }
        return b.toString();
    }

    public static String oneLine(String s) { return s == null ? "" : s.replaceAll("\\s+", " ").trim(); }

    private static Map<?, ?> data(String body) {
        Object o = Json.tryParse(body == null ? "" : body.trim());
        if (!(o instanceof Map)) return null;
        Object d = ((Map<?, ?>) o).get("data");
        return d instanceof Map ? (Map<?, ?>) d : null;
    }

    private static String date(Object v) {
        String s = text(v);
        if (s.length() < 10) return null;
        s = s.substring(0, 10);
        return Plan.isDate(s) ? s : null;
    }

    private static String code(Object v) {
        if (v instanceof Double) return String.valueOf(((Double) v).longValue());
        return text(v).replace(".", "").trim();
    }

    private static String text(Object v) { return v instanceof String ? oneLine((String) v) : ""; }
}
