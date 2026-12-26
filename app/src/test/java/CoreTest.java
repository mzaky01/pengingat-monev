import id.pengingat.monev.core.PoseClock;
import id.pengingat.monev.core.Detector;
import id.pengingat.monev.core.Json;
import id.pengingat.monev.core.LiburMonev;
import id.pengingat.monev.core.Away;
import id.pengingat.monev.core.Phase;
import id.pengingat.monev.core.TestAlarm;
import id.pengingat.monev.core.Missed;
import id.pengingat.monev.core.Plan;
import id.pengingat.monev.core.Reaction;
import id.pengingat.monev.core.Touch;
import id.pengingat.monev.core.WidgetGeo;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Assert;
import org.junit.Test;

/** Uji logika inti di JVM biasa: ./gradlew test */
public class CoreTest {
    static int pass = 0, fail = 0;

    @Test
    public void logikaInti() {
        pass = 0;
        fail = 0;
        runAll();
        System.out.println("LULUS " + pass + ", GAGAL " + fail);
        Assert.assertEquals("Ada " + fail + " cek gagal, lihat keluaran GAGAL di atas.", 0, fail);
    }

    static void eq(String name, Object exp, Object got) {
        if (exp == null ? got == null : exp.equals(got)) pass++;
        else { fail++; System.out.println("GAGAL " + name + ": harap=" + exp + " dapat=" + got); }
    }

    static long wib(String date, String hhmm) { return Plan.atMinute(date, Plan.parseTime(hhmm)); }

    static Plan.Config cfg() {
        Plan.Config c = new Plan.Config();
        c.gentle = Plan.parseTimes("16:30, 19:30");
        c.alarm = Plan.parseTimes("21:00,21:30,22:00,22:30,23:00,23:10,23:20,23:30,23:40,23:50");
        c.holidays = Plan.parseHolidays("2026-12-24 Cuti bersama Natal\n2026-12-25 Natal\n# komentar\n2027-01-01 Tahun Baru\nngawur");
        c.holidays.put("2026-12-24", new Plan.Holiday("Cuti bersama Natal", true));
        c.startDate = "2026-09-21";
        c.endDate = "2027-03-20";
        return c;
    }

    static String hol(String d, String n, String type, String scope, String prov, String reg) {
        return "{\"date\":\"" + d + "\",\"name\":\"" + n + "\",\"type\":\"" + type + "\",\"scope\":\"" + scope
                + "\",\"province_code\":" + Json.quote(prov) + ",\"regency_code\":" + Json.quote(reg) + "}";
    }

    static void runAll() {
        final Map<String, Integer> st = new HashMap<String, Integer>();
        Plan.StatusLookup lk = new Plan.StatusLookup() {
            public int status(String k) { Integer v = st.get(k); return v == null ? Plan.S_NONE : v; }
        };
        Plan.Config c = cfg();
        String T = "2026-11-11";

        // --- tanggal ---
        eq("dateKey 23:30 WIB", T, Plan.dateKey(1794414600000L)); // 2026-11-11T16:30:00Z
        eq("dateKey 00:00 WIB besok", "2026-11-12", Plan.dateKey(1794416400000L)); // 17:00Z
        eq("atMinute bolak-balik", T, Plan.dateKey(Plan.atMinute(T, 0)));
        eq("atMinute 23:59", T, Plan.dateKey(Plan.deadline(T)));
        eq("dow Rabu", 2, Plan.dow(T));
        eq("dow Minggu", 6, Plan.dow("2026-11-15"));
        eq("dow Senin", 0, Plan.dow("2026-11-16"));
        eq("addDays akhir bulan", "2026-12-01", Plan.addDays("2026-11-30", 1));
        eq("addDays tahun baru", "2027-01-01", Plan.addDays("2026-12-31", 1));
        eq("addDays mundur", "2026-10-31", Plan.addDays("2026-11-01", -1));
        eq("longDate", "Rabu, 11 November 2026", Plan.longDate(T));
        eq("shortDate", "Rab 11 Nov", Plan.shortDate(T));
        eq("fmtRemaining", "2 j 15 m", Plan.fmtRemaining(135 * 60000L));
        eq("fmtRemaining menit", "8 m", Plan.fmtRemaining(7 * 60000L + 1));
        eq("fmtRemaining habis", "habis", Plan.fmtRemaining(0));
        eq("isDate", false, Plan.isDate("2026-13-01"));

        // --- parsing ---
        eq("parseTimes", "16:30, 21:00", Plan.joinTimes(Plan.parseTimes("21:00, 16.30 ,xx, 25:00;21:00")));
        eq("firstBadTime", "25:00", Plan.firstBadTime("21:00, 25:00"));
        eq("firstBadTime ok", null, Plan.firstBadTime("21:00 16.30"));
        eq("holidays size", 3, c.holidays.size());
        eq("holiday nama", "Natal", c.holidays.get("2026-12-25").name);
        eq("workdays", false, Plan.parseWorkdays("1111100")[5]);

        // --- jenis hari ---
        eq("kind kerja", Plan.K_WORK, c.kind(T));
        eq("kind sabtu", Plan.K_OFF, c.kind("2026-11-14"));
        eq("kind natal", Plan.K_HOLIDAY, c.kind("2026-12-25"));
        eq("terdaftar libur tapi belum terbaca hari ini", Plan.K_UNSURE, c.kind("2026-12-24"));
        eq("kind selesai", Plan.K_ENDED, c.kind("2027-03-22"));
        eq("kind hari terakhir", Plan.K_OFF, c.kind("2027-03-20")); // Sabtu
        eq("kind jumat terakhir", Plan.K_WORK, c.kind("2027-03-19"));
        eq("kind sebelum mulai", Plan.K_BEFORE, c.kind("2026-09-18"));

        // --- next ---
        Plan.Event e = Plan.next(c, wib(T, "20:00"), lk, 0);
        eq("next 21:00", wib(T, "21:00"), e.time);
        eq("next jenis alarm", Plan.T_ALARM, e.types);
        e = Plan.next(c, wib(T, "21:00"), lk, 0);
        eq("next sesudah 21:00 tepat", wib(T, "21:30"), e.time);
        e = Plan.next(c, wib(T, "09:00"), lk, 0);
        eq("next pagi = 16:30", wib(T, "16:30"), e.time);
        eq("next pagi jenis", Plan.T_GENTLE, e.types);
        e = Plan.next(c, wib(T, "23:55"), lk, 0);
        eq("next sesudah alarm terakhir = penyegaran", wib("2026-11-12", "00:01"), e.time);
        eq("jenis penyegaran", Plan.T_REFRESH, e.types);
        e = Plan.next(c, wib(T, "21:05"), lk, wib(T, "21:15"));
        eq("snooze menang", wib(T, "21:15"), e.time);
        eq("jenis snooze", Plan.T_SNOOZE, e.types);
        st.put(T, Plan.S_DONE);
        e = Plan.next(c, wib(T, "20:00"), lk, wib(T, "20:10"));
        eq("sudah absen -> penyegaran", wib("2026-11-12", "00:01"), e.time);
        eq("sudah absen -> due 0", 0, Plan.due(c, wib(T, "20:00"), wib(T, "21:00"), lk, 0));
        eq("nextReminder lompat ke besok", wib("2026-11-12", "16:30"), Plan.nextReminder(c, wib(T, "20:00"), lk, 0).time);
        st.clear();
        e = Plan.next(c, wib("2026-11-14", "10:00"), lk, 0);
        eq("sabtu -> penyegaran minggu", wib("2026-11-15", "00:01"), e.time);
        eq("nextReminder dari sabtu = senin", wib("2026-11-16", "16:30"), Plan.nextReminder(c, wib("2026-11-14", "10:00"), lk, 0).time);
        eq("nextReminder lewati natal", wib("2026-12-28", "16:30"), Plan.nextReminder(c, wib("2026-12-25", "08:00"), lk, 0).time);
        eq("libur belum pasti tetap diingatkan", wib("2026-12-24", "16:30"), Plan.nextReminder(c, wib("2026-12-24", "08:00"), lk, 0).time);
        eq("sesudah magang selesai", null, Plan.nextReminder(c, wib("2027-03-21", "08:00"), lk, 0));

        // --- jawaban MagangHub untuk hari ini ---
        Plan.Config mh = cfg();
        mh.recheck = true;
        mh.knownDay = "2026-12-24";
        mh.knownKind = Plan.K_HOLIDAY;
        eq("terbaca libur -> libur", Plan.K_HOLIDAY, mh.kind("2026-12-24"));
        eq("libur tanpa alarm", 0L, Plan.nextRing(mh, wib("2026-12-24", "08:00"), lk, wib("2026-12-24", "08:10")));
        eq("libur due 0", 0, Plan.due(mh, wib("2026-12-24", "08:00"), wib("2026-12-24", "22:00"), lk, 0));
        eq("libur bukan alarm terlewat", 0L, Missed.latest(mh, wib("2026-12-24", "23:58"), new long[0], wib("2026-12-24", "00:00"), lk));
        e = Plan.next(mh, wib("2026-12-24", "08:00"), lk, 0);
        eq("libur: cek senyap di jam notifikasi", wib("2026-12-24", "16:30"), e.time);
        eq("libur: jenis cek senyap", Plan.T_CHECK, e.types);
        eq("libur: cek senyap terakhir jam alarm pertama", wib("2026-12-24", "21:00"), Plan.next(mh, wib("2026-12-24", "19:30"), lk, 0).time);
        eq("libur: sesudah itu penyegaran", Plan.T_REFRESH, Plan.next(mh, wib("2026-12-24", "21:00"), lk, 0).types);
        eq("cek senyap jatuh tempo", true, Plan.dueCheck(mh, wib("2026-12-24", "08:00"), wib("2026-12-24", "16:30"), lk));
        eq("cek senyap belum waktunya", false, Plan.dueCheck(mh, wib("2026-12-24", "16:30"), wib("2026-12-24", "19:00"), lk));
        eq("hari kerja tanpa cek senyap", false, Plan.dueCheck(mh, wib(T, "08:00"), wib(T, "22:00"), lk));
        eq("masuk lagi sesudah natal", "2026-12-28", Plan.nextWork(mh, "2026-12-24"));
        eq("masuk lagi: magang sudah selesai", null, Plan.nextWork(mh, "2027-03-19"));
        mh.knownKind = Plan.K_WORK;
        eq("libur dicabut -> diingatkan", Plan.T_GENTLE, Plan.due(mh, wib("2026-12-24", "08:00"), wib("2026-12-24", "16:30"), lk, 0));
        mh.knownDay = "2026-12-26";
        eq("sabtu tapi MagangHub bilang masuk", Plan.K_WORK, mh.kind("2026-12-26"));
        mh.knownDay = "2027-04-01";
        eq("masa magang tetap menang", Plan.K_ENDED, mh.kind("2027-04-01"));
        mh.recheck = false;
        mh.knownDay = null;
        eq("tanpa login tidak ada cek senyap", Plan.T_REFRESH, Plan.next(mh, wib("2026-12-25", "08:00"), lk, 0).types);

        // --- LiburMonev ---
        eq("home libur", Plan.K_HOLIDAY, LiburMonev.today("{\"data\":{\"is_holiday\":true,\"is_scheduled_off_day\":false,\"holiday\":{\"name\":\"Hari  Raya\\nNatal\"}}}").kind);
        eq("home nama libur satu baris", "Hari Raya Natal", LiburMonev.today("{\"data\":{\"is_holiday\":true,\"holiday\":{\"name\":\"Hari  Raya\\nNatal\"}}}").name);
        eq("home libur tanpa nama", "", LiburMonev.today("{\"data\":{\"is_holiday\":true,\"holiday\":null}}").name);
        eq("home jadwal libur", Plan.K_OFF, LiburMonev.today("{\"data\":{\"is_holiday\":false,\"is_scheduled_off_day\":true}}").kind);
        eq("home masuk", Plan.K_WORK, LiburMonev.today("{\"data\":{\"is_holiday\":false,\"is_scheduled_off_day\":false,\"holiday\":null}}").kind);
        eq("home tanpa penanda -> tidak terbaca", null, LiburMonev.today("{\"data\":{\"has_attendance\":false}}"));
        eq("home penanda separuh -> tidak terbaca", null, LiburMonev.today("{\"data\":{\"is_holiday\":false}}"));
        eq("home html -> tidak terbaca", null, LiburMonev.today("<html></html>"));
        LiburMonev.Profile pr = LiburMonev.profile("{\"data\":{\"off_days\":[\"SATURDAY\",\"SUNDAY\"],\"internship_start_date\":\"2026-09-21T00:00:00Z\","
                + "\"internship_end_date\":\"2027-03-20\",\"internship_location_province_code\":\"31\",\"internship_location_regency_code\":\"31.74\"}}");
        eq("profil mulai", "2026-09-21", pr.start);
        eq("profil selesai", "2027-03-20", pr.end);
        eq("profil hari kerja", "1111100", pr.workdays);
        eq("profil tanpa hari libur", "1111111", LiburMonev.profile("{\"data\":{\"off_days\":null}}").workdays);
        eq("profil lain -> tidak terbaca", null, LiburMonev.profile("{\"data\":{\"message\":\"x\"}}"));
        LiburMonev.Page pg = LiburMonev.page("{\"data\":[" + hol("2026-12-25", "Natal", "NATIONAL", "NATIONAL", null, null) + ","
                + hol("2026-12-28", "Banjir Jakarta", "REGIONAL", "PROVINCE", "31", null) + ","
                + hol("2026-12-29", "Libur Bali", "REGIONAL", "PROVINCE", "51", null) + ","
                + hol("2026-12-30", "Libur Jaksel", "FORCE_MAJEURE", "REGENCY", "31", "3174") + ","
                + hol("2026-12-31", "Libur Jakpus", "REGIONAL", "REGENCY", "31", "31.71") + ","
                + hol("2026-12-25", "Natal Jaksel", "REGIONAL", "REGENCY", "31", "31.74") + ","
                + hol("2027-01-01", "Tahun Baru", "NATIONAL", "NATIONAL", null, null) + ","
                + hol("2027-01-01", "Tahun Baru kedua", "NATIONAL", "NATIONAL", null, null) + ",{\"date\":null}],\"total\":120}");
        eq("halaman total", 120, pg.total);
        eq("halaman baris mentah", 9, pg.raw);
        eq("libur sesuai lokasi, tanggal ganda pilih cakupan tersempit",
                "2026-12-25 Natal Jaksel\n2026-12-28 Banjir Jakarta\n2026-12-30 Libur Jaksel\n2027-01-01 Tahun Baru\n",
                LiburMonev.save(LiburMonev.filter(pg.rows, pr)));
        eq("tanpa lokasi hanya nasional", "2026-12-25 Natal\n2027-01-01 Tahun Baru\n",
                LiburMonev.save(LiburMonev.filter(pg.rows, LiburMonev.profile("{\"data\":{\"off_days\":[]}}"))));
        eq("simpan lalu baca", 4, Plan.parseHolidays(LiburMonev.save(LiburMonev.filter(pg.rows, pr))).size());
        eq("halaman tanpa total -> tidak terbaca", null, LiburMonev.page("{\"data\":[]}"));
        eq("halaman pesan galat -> tidak terbaca", null, LiburMonev.page("{\"message\":\"Unauthorized\"}"));

        // --- due ---
        eq("due 21:00", Plan.T_ALARM, Plan.due(c, wib(T, "20:00"), wib(T, "21:00") + 2000, lk, 0));
        eq("due tak ada", 0, Plan.due(c, wib(T, "21:00") + 2000, wib(T, "21:10"), lk, 0));
        eq("due HP baru nyala 22:47", Plan.T_GENTLE | Plan.T_ALARM,
                Plan.due(c, wib("2026-11-10", "08:00"), wib(T, "22:47"), lk, 0));
        eq("due snooze", Plan.T_SNOOZE, Plan.due(c, wib(T, "21:01"), wib(T, "21:11"), lk, wib(T, "21:11")));
        eq("due hari libur", 0, Plan.due(c, wib("2026-12-24", "23:00"), wib("2026-12-25", "21:00"), lk, 0));
        st.put(T, Plan.S_SKIP);
        eq("due ditandai libur", 0, Plan.due(c, wib(T, "20:00"), wib(T, "21:00"), lk, 0));
        st.clear();

        // --- Json ---
        Object j = Json.parse(" {\"a\":[1,2,{\"b\":\"x\\n\\u0041\"}],\"c\":null,\"d\":true,\"e\":-1.5e2} ");
        Map<?, ?> jm = (Map<?, ?>) j;
        eq("json list", 3, ((List<?>) jm.get("a")).size());
        eq("json escape", "x\nA", ((Map<?, ?>) ((List<?>) jm.get("a")).get(2)).get("b"));
        eq("json num", -150.0, jm.get("e"));
        eq("json null", true, jm.containsKey("c") && jm.get("c") == null);
        eq("json rusak", null, Json.tryParse("{\"a\":"));
        eq("json html", null, Json.tryParse("<!DOCTYPE html><html>"));
        eq("json quote", "\"a\\\"b\\n\"", Json.quote("a\"b\n"));

        // --- Detector ---
        String base = "https://monev-api.maganghub.kemnaker.go.id/api/v1";
        String rows = "{\"data\":[{\"id\":5,\"date\":\"2026-11-11\",\"clock_in\":\"2026-11-11T10:02:11.000Z\",\"activity_log\":\"Scan dokumen\"},"
                + "{\"id\":4,\"date\":\"2026-11-10\",\"clock_in\":\"2026-11-10T09:00:00.000Z\"}],\"total\":35}";
        Detector.Result r = Detector.analyze(base + "/daily-logs?date=2026-11-11&page=1", "GET", 200, "", rows, T);
        eq("log hari ini -> sudah", true, r.done);
        eq("detail jam WIB", "jam masuk 17:02", r.detail);
        r = Detector.analyze(base + "/daily-logs?page=1", "GET", 200, "", rows, "2026-11-12");
        eq("log besok -> belum", false, r.done);
        eq("log besok relevan", true, r.relevant);
        r = Detector.analyze(base + "/daily-logs", "GET", 200, "", "{\"data\":[{\"id\":9,\"date\":\"2026-11-11\"}]}", T);
        eq("log id saja -> belum (tak ada isi)", false, r.done);
        r = Detector.analyze(base + "/attendances/today", "GET", 200, "", "{\"data\":{\"date\":\"2026-11-11\",\"status\":\"ABSENT\",\"note\":"
                + "\"Tidak hadir karena sedang ada keperluan keluarga yang tidak bisa ditinggalkan hari ini\"}}", T);
        eq("ABSENT dengan catatan panjang -> belum", false, r.done);
        r = Detector.analyze(base + "/attendances/with-daily-log/extra", "POST", 200, "", "{\"message\":\"ok\"}", T);
        eq("POST sub-path tanpa body -> belum", false, r.done);
        r = Detector.analyze(base + "/daily-logs", "GET", 200, "", "{\"data\":[{\"id\":9,\"date\":\"2026-11-11\",\"keterangan\":"
                + "\"Mencatat surat masuk dan keluar di buku ekspedisi lalu mengantar surat ke divisi\"}]}", T);
        eq("log kunci asing tapi teks panjang -> belum (bukan kolom kegiatan)", false, r.done);
        r = Detector.analyze(base + "/daily-logs", "GET", 200, "", "{\"data\":[{\"id\":9,\"date\":\"2026-11-11\",\"photo_url\":"
                + "\"https://cdn.example.com/aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa.jpg\"}]}", T);
        eq("URL panjang bukan bukti", false, r.done);
        r = Detector.analyze(base + "/attendances?participant_id=7", "GET", 200, "", "{\"data\":[{\"id\":9,\"date\":\"2026-11-11\"}]}", T);
        eq("absen id saja -> belum (kurang bukti)", false, r.done);
        r = Detector.analyze(base + "/attendances?participant_id=7", "GET", 200, "",
                "{\"data\":{\"items\":[{\"id\":9,\"date\":\"2026-11-11\",\"status\":\"PRESENT\",\"approval_status\":\"PENDING\"}]}}", T);
        eq("absen PRESENT tanpa laporan -> belum", false, r.done);
        eq("detail absen tanpa laporan", "data hari ini ada tapi absen masuk tercatat, laporan harian belum terlihat", r.detail);
        r = Detector.analyze(base + "/attendances", "GET", 200, "",
                "{\"data\":[{\"id\":9,\"date\":\"2026-11-11\",\"status\":\"PRESENT\",\"clock_in\":\"08:01:00\"}]}", T);
        eq("jam masuk tanpa laporan -> belum", false, r.done);
        r = Detector.analyze(base + "/attendances", "GET", 200, "", "{\"data\":[{\"id\":9,\"date\":\"2026-11-11\",\"status\":\"ABSENT\"}]}", T);
        eq("ABSENT tanpa isi -> belum", false, r.done);
        r = Detector.analyze(base + "/attendances", "GET", 200, "", "{\"data\":[{\"id\":null,\"date\":\"2026-11-11\",\"status\":null}]}", T);
        eq("baris kosong -> belum", false, r.done);
        r = Detector.analyze(base + "/attendances/calendar", "GET", 200, "", "{\"data\":[{\"date\":\"2026-11-11\",\"status\":\"NOT_FILLED\",\"id\":3,\"activity_log\":\"\"}]}", T);
        eq("NOT_FILLED -> belum", false, r.done);
        r = Detector.analyze(base + "/daily-logs", "GET", 200, "", "{\"data\":[{\"id\":9,\"date\":\"2026-11-11\",\"status\":\"DRAFT\",\"activity_log\":\"x\"}]}", T);
        eq("draf -> belum", false, r.done);
        r = Detector.analyze(base + "/daily-logs", "GET", 200, "", "{\"data\":[{\"id\":1,\"date\":\"2026-11-10T17:00:00.000Z\",\"activity_log\":\"Scan dokumen kredit\"}]}", T);
        eq("tanggal UTC tengah malam WIB -> sudah", true, r.done);
        r = Detector.analyze(base + "/attendances", "GET", 200, "",
                "{\"data\":[{\"id\":2,\"date\":\"2026-11-11\",\"daily_log\":{\"activity_log\":\"Mencatat surat masuk\"}}]}", T);
        eq("laporan bersarang -> sudah", true, r.done);

        String body = "{\"date\":\"2026-11-11\",\"status\":\"PRESENT\",\"latitude\":\"3.58\",\"activity_log\":\"Mengerjakan laporan\"}";
        r = Detector.analyze(base + "/attendances/with-daily-log", "POST", 201, body, "{\"message\":\"ok\"}", T);
        eq("POST absen 201 -> sudah", true, r.done);
        r = Detector.analyze(base + "/attendances/with-daily-log", "POST", 422, body, "{\"message\":\"gagal\"}", T);
        eq("POST absen 422 -> belum", false, r.done);
        eq("POST 422 tak relevan", false, r.relevant);
        r = Detector.analyze(base + "/attendances/with-daily-log", "POST", 200, "", "", T);
        eq("POST tanpa body terbaca -> belum (tak ada bukti kegiatan)", false, r.done);
        r = Detector.analyze(base + "/attendances/with-daily-log", "POST", 201, body, "{}", "2026-11-12");
        eq("POST tanggal lain -> belum", false, r.done);
        r = Detector.analyze(base + "/daily-logs", "POST", 201, "{\"date\":\"2026-11-11\",\"status\":\"DRAFT\",\"activity_log\":\"x\"}",
                "{\"data\":{\"id\":3,\"date\":\"2026-11-11\",\"activity_log\":\"x\"}}", T);
        eq("POST draf -> belum", false, r.done);
        r = Detector.analyze(base + "/daily-logs", "POST", 201, "{\"date\":\"2026-11-11\",\"is_draft\":true}", "{}", T);
        eq("POST is_draft -> belum", false, r.done);
        r = Detector.analyze(base + "/attendances", "POST", 201, "{\"date\":\"2026-11-11\",\"status\":\"PRESENT\"}", "{\"message\":\"ok\"}", T);
        eq("POST absen masuk saja -> belum", false, r.done);
        r = Detector.analyze(base + "/daily-logs/draft", "POST", 201, "{\"activity_log\":\"x\"}", "{}", T);
        eq("POST jalur draft -> belum", false, r.done);
        r = Detector.analyze(base + "/attendances/with-daily-log", "POST", 201, "{\"is_draft\":\"true\",\"activity_log\":\"x\"}", "{}", T);
        eq("POST is_draft string -> belum", false, r.done);
        r = Detector.analyze(base + "/attendances/with-daily-log", "POST", 201, "{\"activity_log\":\"x\"}",
                "{\"data\":{\"date\":\"2026-11-11\",\"status\":\"DRAFT\"}}", T);
        eq("POST respons DRAFT -> belum", false, r.done);
        r = Detector.analyze(base + "/attendances/with-daily-log", "POST", 201,
                "{\"date\":\"2026-11-11\",\"status\":\"PERMIT\",\"activity_log\":\"Izin sakit demam\",\"photo\":\"[file]\"}", "{\"data\":null}", T);
        eq("POST izin lewat form -> sudah", true, r.done);
        r = Detector.analyze(base + "/attendances/check-location", "POST", 200, "{\"latitude\":1}", "{\"ok\":true}", T);
        eq("POST cek lokasi -> belum", false, r.done);
        // Bukan bukti terkirim: DELETE yang membalas isi, isian "-"/false/0, status berspasi, is_submitted false, PATCH kosong.
        String full = "{\"data\":{\"date\":\"2026-11-11\",\"activity_log\":\"Mengerjakan laporan\",\"status\":\"SUBMITTED\"}}";
        r = Detector.analyze(base + "/daily-logs/3", "DELETE", 200, "", full, T);
        eq("DELETE -> belum", false, r.done);
        r = Detector.analyze(base + "/daily-logs", "GET", 200, "", "{\"data\":[{\"date\":\"2026-11-11\",\"activity_log\":\"-\"}]}", T);
        eq("isian '-' -> belum", false, r.done);
        r = Detector.analyze(base + "/daily-logs", "GET", 200, "", "{\"data\":[{\"date\":\"2026-11-11\",\"activity\":false}]}", T);
        eq("activity false -> belum", false, r.done);
        r = Detector.analyze(base + "/daily-logs", "GET", 200, "", "{\"data\":[{\"date\":\"2026-11-11\",\"activities\":0}]}", T);
        eq("activities 0 -> belum", false, r.done);
        r = Detector.analyze(base + "/daily-logs", "GET", 200, "", "{\"data\":[{\"date\":\"2026-11-11\",\"status\":\"BELUM DIISI\",\"activity_log\":\"Mengerjakan laporan\"}]}", T);
        eq("status 'BELUM DIISI' -> belum", false, r.done);
        r = Detector.analyze(base + "/daily-logs", "GET", 200, "", "{\"data\":[{\"date\":\"2026-11-11\",\"is_submitted\":false,\"activity_log\":\"Mengerjakan laporan\"}]}", T);
        eq("is_submitted false -> belum", false, r.done);
        r = Detector.analyze(base + "/daily-logs/3", "PATCH", 200, "{\"activity_log\":\"x\"}", "{}", T);
        eq("PATCH isian 'x' balasan kosong -> belum", false, r.done);
        r = Detector.analyze(base + "/daily-logs", "GET", 200, "", "{\"data\":[{\"date\":\"2026-11-11\",\"state\":\"NEEDS_REVISION\",\"activity_log\":\"Mengerjakan laporan\"}]}", T);
        eq("laporan perlu diperbaiki -> belum", false, r.done);
        r = Detector.analyze(base + "/daily-logs", "GET", 200, "", "{\"data\":[{\"date\":\"2026-11-11\",\"state\":\"REVISION_SUBMITTED\",\"activity_log\":\"Mengerjakan laporan\"}]}", T);
        eq("perbaikan sudah dikirim -> sudah", true, r.done);
        r = Detector.analyze(base + "/attendances/with-daily-log", "POST", 200, "{\"activity_log\":\"Mengerjakan laporan\"}", "{\"success\":false,\"message\":\"gagal\"}", T);
        eq("POST 200 success false -> belum", false, r.done);
        r = Detector.analyze(base + "/daily-logs", "GET", 200, "", "{\"success\":false,\"data\":[{\"date\":\"2026-11-11\",\"activity_log\":\"Mengerjakan laporan\"}]}", T);
        eq("GET success false tidak dipercaya", false, r.done || r.relevant);
        r = Detector.analyze(base + "/daily-logs", "POST", 201, "{\"status\":\"ABSENT\",\"activity_log\":\"Mengerjakan laporan\"}", "{}", T);
        eq("POST ABSENT + isi sama dengan GET -> belum", false, r.done);
        // Kalimat: tidak ada duplikat dalam satu daftar, tidak ada kata terlarang, tidak ada janji jam bangun.
        java.util.regex.Pattern banned = java.util.regex.Pattern.compile(
                "(?i)\\b(potong|uang saku|absen|geli|colek|rugi)\\b|lima menit|bangun jam|jam [0-9]+ (aku )?bangun");
        for (java.util.Map.Entry<String, String[]> lineSet : id.pengingat.monev.core.Lines.all().entrySet()) {
            java.util.Set<String> inSet = new java.util.HashSet<String>();
            eq("daftar " + lineSet.getKey() + " tidak kosong", true, lineSet.getValue().length > 0);
            for (String ln : lineSet.getValue()) {
                eq("duplikat dalam " + lineSet.getKey() + ": " + ln, true, inSet.add(ln));
                eq("kata terlarang di " + lineSet.getKey() + ": " + ln, false, banned.matcher(ln).find());
                eq("kalimat kosong di " + lineSet.getKey(), true, ln.trim().length() > 0);
            }
        }
        // Kantong kocok: tiap putaran memakai semua kalimat tepat sekali, tanpa ulang beruntun.
        String[] bagSet = {"a", "b", "c", "d", "e"};
        id.pengingat.monev.core.Bag bag = new id.pengingat.monev.core.Bag(new java.util.Random(7));
        String prev = null;
        for (int cyc = 0; cyc < 50; cyc++) {
            java.util.Set<String> got = new java.util.HashSet<String>();
            for (int k = 0; k < bagSet.length; k++) {
                String x = bag.next(bagSet);
                got.add(x);
                eq("kantong tidak mengulang beruntun", false, x.equals(prev));
                prev = x;
            }
            eq("kantong memakai semua kalimat tiap putaran", bagSet.length, got.size());
        }
        // Hari non-kerja: ketukan 7+ tidak pernah membuatnya pergi dan tidak diam.
        for (int t = 7; t <= 40; t++) {
            Reaction.Step ns = Reaction.step(Reaction.SANTAI, t, false);
            eq("non-kerja ketukan " + t + " tidak pergi", false, ns.leave);
            eq("non-kerja ketukan " + t + " berkalimat", Reaction.K_NOLEAVE, ns.kind);
        }
        eq("hari kerja ketukan 8 pergi", true, Reaction.step(Reaction.SANTAI, 8, true).leave);
        for (int bp0 = 0; bp0 <= 8; bp0++) {
            if (bp0 == Reaction.TIDUR) continue;
            for (int t = 1; t <= 30; t++) eq("non-kerja pose " + bp0 + " ketukan " + t + " tidak pergi", false, Reaction.step(bp0, t, false).leave);
        }
        // Tangga uji gagal: hitung tepat sekali per uji, reset saat lulus, uji lama (env beda) tidak dihitung.
        eq("gagal pertama", 1, TestAlarm.failsAfter(0, 0, 100, TestAlarm.FAILED, true, false));
        eq("gagal sama tidak dihitung dua kali", 1, TestAlarm.failsAfter(1, 100, 100, TestAlarm.FAILED, true, false));
        eq("gagal uji baru dihitung", 2, TestAlarm.failsAfter(1, 100, 200, TestAlarm.FAILED, true, false));
        eq("gagal uji lama lingkungan beda tidak dihitung", 0, TestAlarm.failsAfter(0, 0, 100, TestAlarm.FAILED, false, false));
        eq("lulus mereset", 0, TestAlarm.failsAfter(2, 100, 200, TestAlarm.RANG, true, true));
        eq("lulus lingkungan beda juga mereset", 0, TestAlarm.failsAfter(2, 100, 200, TestAlarm.RANG, true, false));
        eq("proses sama tidak mengubah", 2, TestAlarm.failsAfter(2, 100, 200, TestAlarm.SAME_PROCESS, true, false));
        eq("menunggu tidak mengubah", 2, TestAlarm.failsAfter(2, 100, 200, TestAlarm.WAITING, true, false));
        eq("Recent belum di gagal 1", false, TestAlarm.showRecent(1, false));
        eq("Recent di gagal 2", true, TestAlarm.showRecent(2, false));
        eq("Recent saat alarm terlewat", true, TestAlarm.showRecent(0, true));
        eq("laporan belum di gagal 2", false, TestAlarm.showReport(2));
        eq("laporan di gagal 3", true, TestAlarm.showReport(3));
        // Uji alarm: bunyi di proses yang sama belum membuktikan tahan Recent.
        eq("uji beda proses -> lulus", TestAlarm.RANG, TestAlarm.result(1000, 2000, 3000, 111, 222));
        eq("uji proses sama -> belum terbukti", TestAlarm.SAME_PROCESS, TestAlarm.result(1000, 2000, 3000, 111, 111));
        eq("uji tak bunyi -> gagal", TestAlarm.FAILED, TestAlarm.result(100000, 0, 200000, 111, -1));
        r = Detector.analyze(base + "/daily-logs/3", "PUT", 200, "{\"activity_log\":\"Mengerjakan laporan\"}",
                "{\"data\":{\"id\":3,\"date\":\"2026-11-11\",\"activity_log\":\"Mengerjakan laporan\",\"status\":\"SUBMITTED\"}}", T);
        eq("PUT log terkirim -> sudah", true, r.done);
        r = Detector.analyze(base + "/daily-logs/3", "PATCH", 200, "{\"activity_log\":\"revisi isi\"}",
                "{\"data\":{\"id\":3,\"date\":\"2026-11-05\",\"activity_log\":\"revisi isi\"}}", T);
        eq("PATCH laporan tanggal lain -> belum", false, r.done);
        r = Detector.analyze(base + "/daily-logs/3", "PUT", 200, "{\"activity_log\":\"revisi isi\"}",
                "{\"data\":{\"id\":3,\"date\":\"2026-11-05\",\"activity_log\":\"revisi isi\"}}", T);
        eq("PUT laporan tanggal lain -> belum", false, r.done);
        r = Detector.analyze(base + "/daily-logs/3", "PATCH", 200, "{\"activity_log\":\"revisi isi\"}",
                "{\"data\":{\"id\":3,\"date\":\"2026-11-11T03:00:00+07:00\",\"activity_log\":\"revisi isi\"}}", T);
        eq("PATCH laporan hari ini -> sudah", true, r.done);
        r = Detector.analyze(base + "/holidays?page=1", "GET", 200, "", "{\"data\":[{\"date\":\"2026-11-11\",\"id\":1,\"name\":\"x\"}]}", T);
        eq("holidays tak relevan", false, r.relevant);
        eq("holidays bukan sudah", false, r.done);
        r = Detector.analyze(base + "/daily-logs", "GET", 200, "", "<html>cloudflare</html>", T);
        eq("HTML -> tak relevan", false, r.relevant);
        r = Detector.analyze(base + "/daily-logs", "GET", 401, "", "{\"message\":\"Unauthenticated\"}", T);
        eq("401 -> belum", false, r.done);
        r = Detector.analyze(base + "/daily-logs", "GET", 200, "", "{\"data\":[]}", T);
        eq("kosong -> belum tapi relevan", true, !r.done && r.relevant);

        eq("normDate dd-mm-yyyy", "2026-11-11", Detector.normDate("11-11-2026"));
        eq("normDate tanpa zona", "2026-11-11", Detector.normDate("2026-11-11 23:30:00"));
        eq("normDate +07:00", "2026-11-11", Detector.normDate("2026-11-11T00:30:00+07:00"));
        eq("normDate Z lintas hari", "2026-11-12", Detector.normDate("2026-11-11T17:30:00Z"));
        eq("normDate ngawur", null, Detector.normDate("kemarin"));
        eq("bearer", "abcdefghijklmnopqrstuvwxyz", Detector.bearer("Bearer abcdefghijklmnopqrstuvwxyz"));
        eq("bearer kosong", null, Detector.bearer("Basic xyz"));
        eq("apiBase", base, Detector.apiBase(base + "/daily-logs?date=x"));
        eq("apiBase tanpa versi", "https://x.maganghub.kemnaker.go.id/api", Detector.apiBase("https://x.maganghub.kemnaker.go.id/api/logs"));
        eq("host", "monev-api.maganghub.kemnaker.go.id", Detector.hostOf(base + "/x"));
        eq("isMonevApi", true, Detector.isMonevApi(base + "/daily-logs"));
        eq("isMonevApi palsu", false, Detector.isMonevApi("https://maganghub.kemnaker.go.id.evil.com/api/v1/x"));
        eq("isKemnakerHost", true, Detector.isKemnakerHost("https://account.kemnaker.go.id/auth/login"));
        eq("isKemnakerHost palsu", false, Detector.isKemnakerHost("https://kemnaker.go.id.evil.com/"));
        eq("isKemnakerHost palsu lewat ?", false, Detector.isKemnakerHost("https://evil.com?x=.kemnaker.go.id"));
        eq("isKemnakerHost palsu lewat #", false, Detector.isKemnakerHost("https://evil.com#.kemnaker.go.id"));
        eq("isKemnakerHost palsu lewat \\", false, Detector.isKemnakerHost("https://evil.com\\.kemnaker.go.id/"));
        eq("isMaganghubHost palsu lewat ?", false, Detector.isMaganghubHost("https://evil.com?.maganghub.kemnaker.go.id"));
        eq("host dengan ? tanpa /", "maganghub.kemnaker.go.id", Detector.hostOf("https://maganghub.kemnaker.go.id?x=1"));
        eq("pathOf", "/api/v1/daily-logs", Detector.pathOf(base + "/daily-logs?date=x#y"));

        // --- riwayat dari daftar log ---
        Map<String, Boolean> h = Detector.history(rows);
        eq("riwayat 2 tanggal", 2, h.size());
        eq("riwayat 11 terisi", Boolean.TRUE, h.get("2026-11-11"));
        eq("riwayat 10 tanpa laporan", Boolean.FALSE, h.get("2026-11-10"));
        eq("riwayat draf", Boolean.FALSE, Detector.history("{\"data\":[{\"date\":\"2026-11-09\",\"status\":\"DRAFT\",\"activity_log\":\"isi\"}]}").get("2026-11-09"));
        eq("riwayat bukan json", 0, Detector.history("<html>").size());
        // --- widget & sentuhan ---
        eq("widget 2 kolom", 0, WidgetGeo.sizeClass(110));
        eq("widget 3 kolom", 1, WidgetGeo.sizeClass(250));
        eq("widget 4 kolom", 2, WidgetGeo.sizeClass(350));
        eq("widget batas sedang", 1, WidgetGeo.sizeClass(160));
        eq("widget batas lebar", 2, WidgetGeo.sizeClass(300));
        eq("meta pending", "Batas 23.59", WidgetGeo.meta(WidgetGeo.WIDE, true, false, "Belum diisi", "sisa 3 j", 0));
        eq("meta sedang hanya jam", "21.16", WidgetGeo.meta(WidgetGeo.MEDIUM, false, true, "Sudah diisi", "21.16", 6));
        eq("meta lebar jam+rantai", "21.16 \u00B7 6 hari", WidgetGeo.meta(WidgetGeo.WIDE, false, true, "Sudah diisi", "21.16", 6));
        eq("meta lebar tanpa rantai", "21.16", WidgetGeo.meta(WidgetGeo.WIDE, false, true, "Sudah diisi", "21.16", 1));
        eq("meta tanpa jam", "Sudah diisi", WidgetGeo.meta(WidgetGeo.MEDIUM, false, true, "Sudah diisi", "", 0));
        eq("meta libur", "Akhir pekan", WidgetGeo.meta(WidgetGeo.WIDE, false, false, "Akhir pekan", "", 0));
        eq("meta libur lebar dengan alasan", "Libur \u00B7 Natal", WidgetGeo.meta(WidgetGeo.WIDE, false, false, "Libur", "Natal", 0));
        eq("meta tanpa centang", false, WidgetGeo.meta(WidgetGeo.WIDE, false, true, "x", "21.16", 6).contains("\u2713"));
        Touch tc = new Touch();
        eq("sentuh 1", 0, tc.tap(1000));
        eq("sentuh 3", 0, tc.tap(1500) + tc.tap(2000));
        eq("sentuh 4 kesal", 1, tc.tap(2500));
        eq("sentuh 6 kesal", 1, tc.tap(3000) + 0 * tc.tap(3500) + 0);
        eq("sentuh 7 ngambek", 2, tc.tap(4000));
        eq("sentuh reset setelah jeda", 0, tc.tap(4000 + Touch.RESET_MS + 1));
        eq("sentuh hitungan 1 lagi", 1, tc.count());
        // --- tangga reaksi ---
        eq("kritis cemberut", true, Reaction.critical(Reaction.CEMBERUT));
        eq("kritis panik", true, Reaction.critical(Reaction.PANIK));
        eq("kritis bingung", true, Reaction.critical(Reaction.BINGUNG));
        eq("netral tidak kritis", false, Reaction.critical(Reaction.NETRAL));
        eq("senyum tidak kritis", false, Reaction.critical(Reaction.SENYUM));
        for (int bp : new int[]{Reaction.NETRAL, Reaction.SENYUM, Reaction.SANTAI}) {
            for (int n = 1; n <= 3; n++) {
                eq("dasar " + bp + " ketukan " + n + " pose", bp, Reaction.step(bp, n, true).pose);
                eq("dasar " + bp + " ketukan " + n + " jenis", Reaction.K_BASE, Reaction.step(bp, n, true).kind);
            }
            for (int n = 4; n <= 6; n++) {
                eq("dasar " + bp + " ketukan " + n + " cemberut", Reaction.CEMBERUT, Reaction.step(bp, n, true).pose);
                eq("dasar " + bp + " ketukan " + n + " jenis", Reaction.K_ANNOY, Reaction.step(bp, n, true).kind);
                eq("dasar " + bp + " ketukan " + n + " belum pergi", false, Reaction.step(bp, n, true).leave);
            }
            eq("dasar " + bp + " 7 peringatan", Reaction.K_WARN, Reaction.step(bp, 7, true).kind);
            eq("dasar " + bp + " 7 belum pergi", false, Reaction.step(bp, 7, true).leave);
            eq("dasar " + bp + " 8 pergi", true, Reaction.step(bp, 8, true).leave);
            eq("dasar " + bp + " 30 pergi", true, Reaction.step(bp, 30, true).leave);
        }
        // Adegan Tidur: pose tidak pernah berubah, tidak pergi, hanya kalimat yang berganti
        for (int n = 1; n <= 30; n++) {
            eq("tidur " + n + " pose tetap", Reaction.TIDUR, Reaction.step(Reaction.TIDUR, n, true).pose);
            eq("tidur " + n + " tidak pergi", false, Reaction.step(Reaction.TIDUR, n, true).leave);
        }
        eq("tidur 3 kalimat biasa", Reaction.K_BASE, Reaction.step(Reaction.TIDUR, 3, true).kind);
        eq("tidur 4 kalimat jangan ganggu", Reaction.K_SLEEP, Reaction.step(Reaction.TIDUR, 4, true).kind);
        // Istirahat dan Mengantuk: ketukan 4-6 bingung seperti baru dibangunkan, lalu peringatan dan pergi
        for (int rp : new int[]{Reaction.ISTIRAHAT, Reaction.MENGANTUK}) {
            eq("rest " + rp + " 1 pose", rp, Reaction.step(rp, 1, true).pose);
            eq("rest " + rp + " 4 bingung", Reaction.BINGUNG, Reaction.step(rp, 4, true).pose);
            eq("rest " + rp + " 4 jenis bangun", Reaction.K_WAKE, Reaction.step(rp, 4, true).kind);
            eq("rest " + rp + " 7 peringatan", Reaction.K_WARN, Reaction.step(rp, 7, true).kind);
            eq("rest " + rp + " 8 pergi", true, Reaction.step(rp, 8, true).leave);
            eq("rest " + rp + " bukan kritis", false, Reaction.critical(rp));
        }
        // Jam pose
        eq("jam 00.59 mengantuk", true, PoseClock.drowsy(59));
        eq("jam 00.59 belum tidur", false, PoseClock.sleeping(59));
        eq("jam 01.00 tidur", true, PoseClock.sleeping(60));
        eq("jam 06.59 tidur", true, PoseClock.sleeping(7 * 60 - 1));
        eq("jam 07.00 bangun", false, PoseClock.sleeping(7 * 60));
        eq("jam 19.59 belum mengantuk", false, PoseClock.drowsy(20 * 60 - 1));
        eq("jam 20.00 mengantuk", true, PoseClock.drowsy(20 * 60));
        eq("jam 03.00 tidak mengantuk (tidur)", false, PoseClock.drowsy(3 * 60));
        eq("batas berikut dari 00.30", 30, PoseClock.minutesToBoundary(30));
        eq("batas berikut dari 01.00", 6 * 60, PoseClock.minutesToBoundary(60));
        eq("batas berikut dari 07.00", 18 * 60, PoseClock.minutesToBoundary(7 * 60));
        eq("batas berikut dari 23.00", 2 * 60, PoseClock.minutesToBoundary(23 * 60));
        for (int bp : new int[]{Reaction.CEMBERUT, Reaction.PANIK, Reaction.BINGUNG}) {
            boolean leaves = false, changed = false;
            for (int n = 1; n <= 200; n++) {
                Reaction.Step stp = Reaction.step(bp, n, true);
                if (stp.leave) leaves = true;
                if (stp.pose != bp) changed = true;
            }
            eq("kritis " + bp + " tidak pernah pergi", false, leaves);
            eq("kritis " + bp + " pose tetap", false, changed);
            eq("kritis " + bp + " 5 kesal", Reaction.K_UPSET, Reaction.step(bp, 5, true).kind);
            eq("kritis " + bp + " 9 genting", Reaction.K_CRIT, Reaction.step(bp, 9, true).kind);
        }
        eq("gerak halus", 0, Reaction.intensity(Reaction.K_BASE));
        eq("gerak sedang", 1, Reaction.intensity(Reaction.K_ANNOY));
        eq("gerak kuat", 2, Reaction.intensity(Reaction.K_WARN));
        // --- pergi dan kembali ---
        long t0 = wib("2026-11-18", "19:00");
        long until = Away.returnAt(t0);
        eq("pergi 2 jam", t0 + 7200000L, until);
        eq("masih pergi di tengah", true, Away.active(t0 + 3600000L, until, false, 1));
        eq("masih pergi sebelum 20.00 walau belum isi", true, Away.active(wib("2026-11-18", "19:59"), until, true, 1));
        eq("pulang paksa pukul 20.00 belum isi", false, Away.active(wib("2026-11-18", "20:00"), until, true, 2));
        eq("pulang paksa alasan", Away.CALLED_HOME, Away.returnReason(wib("2026-11-18", "20:00"), until, true, 2));
        eq("sudah isi tidak dipanggil", true, Away.active(wib("2026-11-18", "20:30"), until, false, 2));
        eq("kembali sendiri setelah 2 jam", false, Away.active(until, until, false, 2));
        eq("kembali sendiri alasan", Away.BY_TIME, Away.returnReason(until + 1000, until, false, 2));
        eq("tidak sedang pergi", Away.STILL_AWAY, Away.returnReason(t0, 0, false, 1));
        eq("masih pergi alasan", Away.STILL_AWAY, Away.returnReason(t0 + 1000, until, false, 1));
        eq("jam dimundurkan jauh tidak hilang selamanya", false, Away.active(t0 - 86400000L, until, false, 1));
        eq("pulang paksa fase 3", true, Away.calledHome(true, 3));
        eq("tidak dipanggil fase 1", false, Away.calledHome(true, 1));
        // --- widget tanpa karakter ---
        eq("plain belum utama", "Belum diisi", WidgetGeo.plain(WidgetGeo.SMALL, true, false, "Belum diisi", "sisa 3 j", 0)[0]);
        eq("plain belum sub tanpa sisa waktu basi", "Batas 23.59", WidgetGeo.plain(WidgetGeo.WIDE, true, false, "Belum diisi", "sisa 3 j", 0)[1]);
        eq("plain sudah utama", "Sudah diisi", WidgetGeo.plain(WidgetGeo.MEDIUM, false, true, "Sudah diisi", "21.16", 6)[0]);
        eq("plain sudah sub jam", "21.16", WidgetGeo.plain(WidgetGeo.MEDIUM, false, true, "Sudah diisi", "21.16", 6)[1]);
        eq("plain sudah lebar rantai", "21.16 \u00B7 6 hari", WidgetGeo.plain(WidgetGeo.WIDE, false, true, "Sudah diisi", "21.16", 6)[1]);
        eq("plain sudah tanpa jam", "", WidgetGeo.plain(WidgetGeo.SMALL, false, true, "Sudah diisi", "", 0)[1]);
        eq("plain libur utama", "Libur", WidgetGeo.plain(WidgetGeo.SMALL, false, false, "Libur", "Natal", 0)[0]);
        eq("plain libur sub", "Natal", WidgetGeo.plain(WidgetGeo.SMALL, false, false, "Libur", "Natal", 0)[1]);
        eq("plain tanpa centang", false, (WidgetGeo.plain(WidgetGeo.WIDE, false, true, "x", "21.16", 6)[0] + WidgetGeo.plain(WidgetGeo.WIDE, false, true, "x", "21.16", 6)[1]).contains("\u2713"));
        // --- jam biasa (Phase) ---
        eq("clamp bawah", 11 * 60, Phase.clamp(5 * 60));
        eq("clamp atas", 20 * 60 + 30, Phase.clamp(23 * 60));
        eq("bawaan 16.30", 16 * 60 + 30, Phase.USUAL_DEF);
        eq("cemberut dari 16.30", 17 * 60 + 30, Phase.cemberutAt(16 * 60 + 30));
        eq("cemberut dari 11.00", 12 * 60, Phase.cemberutAt(11 * 60));
        eq("cemberut dari 20.00 dibatasi 21.00", 21 * 60, Phase.cemberutAt(20 * 60));
        eq("cemberut dari 20.30 dibatasi 21.00", 21 * 60, Phase.cemberutAt(20 * 60 + 30));
        eq("cemberut dari 19.59", 20 * 60 + 59, Phase.cemberutAt(19 * 60 + 59));
        int u = 16 * 60 + 30;
        eq("tahap sebelum jam biasa", 0, Phase.phase(16 * 60 + 29, u));
        eq("tahap jam biasa", 1, Phase.phase(16 * 60 + 30, u));
        eq("tahap sebelum cemberut", 1, Phase.phase(17 * 60 + 29, u));
        eq("tahap cemberut", 2, Phase.phase(17 * 60 + 30, u));
        eq("tahap sebelum panik", 2, Phase.phase(22 * 60 + 59, u));
        eq("tahap panik", 3, Phase.phase(23 * 60, u));
        eq("jam biasa 20.30: tahap 1", 1, Phase.phase(20 * 60 + 30, 20 * 60 + 30));
        eq("jam biasa 20.30: belum cemberut 20.59", 1, Phase.phase(20 * 60 + 59, 20 * 60 + 30));
        eq("jam biasa 20.30: cemberut 21.00", 2, Phase.phase(21 * 60, 20 * 60 + 30));
        eq("jam biasa 11.00: tahap 0 pagi", 0, Phase.phase(10 * 60 + 59, 11 * 60));
        eq("notifikasi dua bila jam biasa 16.30", 2, Phase.gentle(16 * 60 + 30).length);
        eq("notifikasi pertama = jam biasa", 16 * 60 + 30, Phase.gentle(16 * 60 + 30)[0]);
        eq("notifikasi kedua 19.30", 19 * 60 + 30, Phase.gentle(16 * 60 + 30)[1]);
        eq("jam biasa 18.59 masih dua notifikasi", 2, Phase.gentle(18 * 60 + 59).length);
        eq("jam biasa 19.00 hanya satu notifikasi", 1, Phase.gentle(19 * 60).length);
        eq("jam biasa 20.30 hanya satu notifikasi", 20 * 60 + 30, Phase.gentle(20 * 60 + 30)[0]);
        int[] al = Phase.alarms();
        eq("alarm tetap 10 kali", 10, al.length);
        eq("alarm mulai 21.00", 21 * 60, al[0]);
        eq("alarm terakhir 23.50", 23 * 60 + 50, al[al.length - 1]);
        boolean asc = true;
        for (int i = 1; i < al.length; i++) if (al[i] <= al[i - 1]) asc = false;
        eq("alarm menaik", true, asc);
        eq("alarm 22.30 lalu 23.00", 23 * 60, al[4]);
        Plan.Config pc = cfg();
        pc.gentle = Phase.gentle(19 * 60 + 30);
        pc.alarm = Phase.alarms();
        Plan.StatusLookup lk2 = new Plan.StatusLookup() {
            public int status(String d) { return Plan.S_NONE; }
        };
        Plan.Event e1930 = Plan.next(pc, wib(T, "19:31"), lk2, 0L);
        eq("jam biasa 19.30: setelahnya langsung alarm 21.00", wib(T, "21:00"), e1930.time);
        eq("jam biasa 19.30: jenis alarm", Plan.T_ALARM, e1930.types);
        Plan.Event eFirst = Plan.next(pc, wib(T, "10:00"), lk2, 0L);
        eq("tidak ada pengingat sebelum jam biasa", wib(T, "19:30"), eFirst.time);
        pc.gentle = Phase.gentle(16 * 60 + 30);
        eq("jam biasa 16.30: berikutnya 19.30 bergetar", Plan.T_GENTLE, Plan.next(pc, wib(T, "16:31"), lk2, 0L).types);
        eq("uji: belum pernah", TestAlarm.NONE, TestAlarm.result(0, 0, 1000));
        eq("uji: menunggu sebelum bunyi", TestAlarm.WAITING, TestAlarm.result(50000, 0, 40000));
        eq("uji: menunggu dalam jeda 60 dtk", TestAlarm.WAITING, TestAlarm.result(50000, 0, 100000));
        eq("uji: bunyi", TestAlarm.RANG, TestAlarm.result(50000, 50200, 51000));
        eq("uji: tidak bunyi", TestAlarm.FAILED, TestAlarm.result(50000, 0, 111000));
        eq("uji: bunyi lama (uji sebelumnya) tidak dihitung", TestAlarm.FAILED, TestAlarm.result(50000, 10000, 200000));
        eq("widget 2x1 satu baris", WidgetGeo.ROW, WidgetGeo.sizeClass(156, 68));
        eq("widget 2x2 bukan baris", WidgetGeo.SMALL, WidgetGeo.sizeClass(156, 150));
        eq("widget tinggi tak diketahui", WidgetGeo.MEDIUM, WidgetGeo.sizeClass(250, 0));
        eq("widget 4x1 tetap baris", WidgetGeo.ROW, WidgetGeo.sizeClass(330, 68));
        eq("baris belum utama", "Belum diisi", WidgetGeo.plain(WidgetGeo.ROW, true, false, "Belum diisi", "sisa 3 j", 5)[0]);
        eq("baris sudah sub jam saja", "21.16", WidgetGeo.plain(WidgetGeo.ROW, false, true, "Sudah diisi", "21.16", 6)[1]);
        {
            Plan.Config mc = cfg();
            Plan.StatusLookup none = new Plan.StatusLookup() { public int status(String d) { return Plan.S_NONE; } };
            String Y = "2026-11-18", T2 = "2026-11-19";
            long[] all = {wib(Y, "21:00"), wib(Y, "21:30"), wib(Y, "22:00"), wib(Y, "22:30"), wib(Y, "23:00"), wib(Y, "23:10"),
                    wib(Y, "23:20"), wib(Y, "23:30"), wib(Y, "23:40"), wib(Y, "23:50")};
            eq("alarm terlewat: semua berbunyi", 0L, Missed.latest(mc, wib(T2, "08:00"), all, 0L, none));
            long[] hole = {wib(Y, "21:00"), wib(Y, "22:00"), wib(Y, "22:30"), wib(Y, "23:00"), wib(Y, "23:10"),
                    wib(Y, "23:20"), wib(Y, "23:30"), wib(Y, "23:40"), wib(Y, "23:50")};
            eq("alarm terlewat: 21.30 tidak berbunyi", wib(Y, "21:30"), Missed.latest(mc, wib(T2, "08:00"), hole, 0L, none));
            eq("alarm terlewat: tick telat 5 menit tetap dihitung berbunyi", 0L,
                    Missed.latest(mc, wib(T2, "08:00"), new long[]{wib(Y, "21:05"), wib(Y, "21:30"), wib(Y, "22:00"), wib(Y, "22:30"),
                            wib(Y, "23:00"), wib(Y, "23:10"), wib(Y, "23:20"), wib(Y, "23:30"), wib(Y, "23:40"), wib(Y, "23:50")}, 0L, none));
            eq("alarm terlewat: tick telat 11 menit dianggap terlewat", wib(Y, "21:00"),
                    Missed.latest(mc, wib(T2, "08:00"), new long[]{wib(Y, "21:11"), wib(Y, "21:30"), wib(Y, "22:00"), wib(Y, "22:30"),
                            wib(Y, "23:00"), wib(Y, "23:10"), wib(Y, "23:20"), wib(Y, "23:30"), wib(Y, "23:40"), wib(Y, "23:50")}, 0L, none));
            eq("alarm terlewat: belum lewat masa tunggu", 0L, Missed.latest(mc, wib(Y, "21:05"), new long[0], wib(Y, "00:00"), none));
            eq("alarm terlewat: sebelum pencatatan dimulai diabaikan", 0L, Missed.latest(mc, wib(T2, "08:00"), new long[0], wib(T2, "00:00"), none));
            Plan.StatusLookup done = new Plan.StatusLookup() { public int status(String d) { return Plan.S_DONE; } };
            eq("alarm terlewat: hari sudah terisi tidak dihitung", 0L, Missed.latest(mc, wib(T2, "08:00"), new long[0], 0L, done));
            eq("alarm terlewat: akhir pekan tidak dihitung", 0L, Missed.latest(mc, wib("2026-11-22", "08:00"), new long[0], 0L, none));
            eq("alarm terlewat: tulisan kemarin", "Alarm jam 21.30 kemarin tidak berbunyi.", Missed.label(wib(Y, "21:30"), wib(T2, "08:00")));
            eq("alarm terlewat: tulisan hari ini", "Alarm jam 21.00 hari ini tidak berbunyi.", Missed.label(wib(T2, "21:00"), wib(T2, "21:40")));
        }
    }
}
