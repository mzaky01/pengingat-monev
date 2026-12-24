package id.pengingat.monev;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SamarTest {
    private static final String API = "https://monev-api.maganghub.kemnaker.go.id/api/v1";

    @Test
    public void profilHanyaMenyisakanTanggalMagangDanHariLibur() {
        String s = Samar.isi(API + "/users/me", "{\"data\":{\"id\":\"7f0c1b7e-1111-4222-8333-944455556666\",\"name\":\"Budi Santoso\","
                + "\"nik\":\"3173010101010001\",\"nik_num\":3173010101010001,\"email\":\"budi@contoh.id\",\"phone\":\"081234567890\","
                + "\"birth_date\":\"2001-02-03\",\"gender\":\"MALE\",\"status\":\"MARRIED\",\"is_disabled\":true,"
                + "\"access_token\":\"eyJhbGciOi.eyJzdWIi.c2lnbmF0dXJl\",\"bank\":{\"account\":\"9876543210\",\"type\":\"BCA\"},"
                + "\"internship_company\":\"PT Rahasia\",\"3173010101010001\":\"x\","
                + "\"internship_start_date\":\"2026-09-21T00:00:00Z\",\"internship_end_date\":\"2027-03-20\","
                + "\"off_days\":[\"SATURDAY\",\"SUNDAY\"],\"participant_status\":{\"status\":\"ACTIVE\",\"reason\":\"ISI BEBAS\"}}}");
        for (String x : new String[]{"Budi", "3173", "budi@", "0812", "2001-02-03", "MALE", "MARRIED", "eyJ", "98765", "BCA",
                "Rahasia", "7f0c", "true", "BEBAS"}) assertFalse(x + " bocor: " + s, s.contains(x));
        for (String x : new String[]{"\"internship_start_date\": \"2026-09-21T00:00:00Z\"", "\"internship_end_date\": \"2027-03-20\"",
                "SATURDAY", "SUNDAY", "\"status\": \"ACTIVE\"", "\"birth_date\": \"<tanggal>\"", "\"is_disabled\": \"<ya/tidak>\""})
            assertTrue(x + " hilang: " + s, s.contains(x));
    }

    @Test
    public void berandaMenyisakanAlasanLibur() {
        String s = Samar.isi(API + "/users/me/home", "{\"data\":{\"is_holiday\":true,\"is_scheduled_off_day\":false,\"has_attendance\":false,"
                + "\"mentor\":{\"name\":\"Siti\"},\"holiday\":{\"id\":\"abc\",\"date\":\"2026-12-24\",\"name\":\"Cuti Bersama Natal\","
                + "\"scope\":\"NATIONAL\",\"regency_code\":\"31.73\",\"justification\":\"SKB\",\"created_by\":{\"email\":\"a@b.id\"}}}}");
        assertTrue(s, s.contains("\"is_holiday\": true") && s.contains("Cuti Bersama Natal") && s.contains("NATIONAL")
                && s.contains("2026-12-24"));
        assertFalse(s, s.contains("Siti") || s.contains("31.73") || s.contains("SKB") || s.contains("a@b.id"));
    }

    @Test
    public void laporanHarianTidakIkut() {
        String s = Samar.isi(API + "/daily-logs", "{\"data\":[{\"date\":\"2026-12-23\",\"state\":\"APPROVED\",\"activity_log\":\"Membuat rekap\","
                + "\"reviewer_notes\":\"BAGUS\",\"latitude\":-6.2}],\"total\":1}");
        assertTrue(s, s.contains("2026-12-23") && s.contains("APPROVED") && s.contains("\"total\": 1"));
        assertFalse(s, s.contains("rekap") || s.contains("BAGUS") || s.contains("6.2"));
    }

    @Test
    public void semuaHariLiburTertulis() {
        StringBuilder b = new StringBuilder("{\"data\":[");
        for (int i = 1; i <= 28; i++) b.append(i > 1 ? "," : "").append(String.format("{\"date\":\"2027-02-%02d\",\"name\":\"Libur\"}", i));
        String s = Samar.isi(API + "/holidays?page=1", b.append("]}").toString());
        assertTrue(s, s.contains("2027-02-01") && s.contains("2027-02-28"));
    }

    @Test
    public void alamatTanpaIdentitas() {
        assertEquals("/api/v1/attendances?participant_id=<disamarkan>&start_date=2026-12-21&limit=500",
                Samar.alamat(API + "/attendances?participant_id=7f0c1b7e&start_date=2026-12-21&limit=500"));
        assertEquals("/api/v1/users/<id>/home", Samar.alamat(API + "/users/7f0c1b7e-1111/home"));
        assertEquals("/api/v1/users/<id>", Samar.alamat(API + "/users/3173010101010001"));
    }

    @Test
    public void isiHanyaUntukEndpointYangPerlu() {
        assertTrue(Samar.perluIsi(API + "/users/me") && Samar.perluIsi(API + "/holidays?page=1"));
        assertFalse(Samar.perluIsi(API + "/auth/refresh") || Samar.perluIsi(API + "/users/me/bank-account"));
        assertEquals("(bukan JSON, 5 karakter)", Samar.isi(API + "/users/me", "<rusak".substring(1)));
    }
}
