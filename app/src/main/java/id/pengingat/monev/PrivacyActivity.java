package id.pengingat.monev;

import android.app.Activity;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Penjelasan singkat dan jujur soal data, izin, dan keamanan. */
public class PrivacyActivity extends Activity {
    private LinearLayout root;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.NAVY);
        outer.addView(Ui.topBar(this, "Privasi & keamanan"));
        ScrollView sv = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        root.setPadding(p, 0, p, p * 2);
        sv.addView(root);
        outer.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView lead = Ui.t(this, "Singkatnya: datamu tetap di HP-mu. Aplikasi ini tidak punya server, "
                + "tidak menyimpan kata sandi, dan tidak pernah mengirim isian Monev atau laporan atas namamu.", 15, Ui.SOFT, 600);
        lead.setLayoutParams(Ui.fill(this, 4));
        root.addView(lead);

        section("Data", new String[][]{
                {"Tidak ada server", "Aplikasi hanya terhubung ke situs Monev Kemnaker. Tidak ada data yang dikirim ke pembuat aplikasi atau pihak lain."},
                {"Kata sandi tidak disimpan", "Kamu login di halaman Monev asli di dalam aplikasi. Yang disimpan hanya sesi login (dienkripsi di HP), supaya status Monev bisa dicek otomatis."},
                {"Hanya membaca", "Ke Monev, aplikasi hanya membaca status hari ini, riwayat laporan, tanggal magang, dan hari liburmu, lalu memperpanjang sesi login seperti situsnya. Isian Monev dan laporan tetap kamu kirim sendiri."},
                {"Tersimpan di HP saja", "Status, draf laporan, dan sesi login ada di penyimpanan privat aplikasi dan tidak ikut dicadangkan. Hapus aplikasi = semua data ikut terhapus."},
        });
        section("Izin yang dipakai", new String[][]{
                {"Notifikasi & alarm", "Untuk mengingatkan, termasuk alarm layar penuh yang tetap berbunyi saat HP senyap."},
                {"Berjalan di latar & setelah HP dinyalakan", "Supaya jadwal pengingat tidak hilang setelah HP mati atau dihemat baterainya."},
                {"Lokasi", "Hanya diteruskan ke halaman Monev saat Monev memintanya untuk mengisi. Aplikasi ini tidak membaca atau menyimpan lokasimu."},
        });
        section("Kendali di tanganmu", new String[][]{
                {"Lupakan sesi Monev", "Pengaturan → Lanjutan. Menghapus login dan berhenti mengecek otomatis."},
                {"Kirim info masalah", "Tombol Salin teks hanya menyalin versi aplikasi dan tipe HP, dan hanya kalau kamu menekannya. Kamu sendiri yang memutuskan mengirimnya."},
        });

        TextView disc = Ui.t(this, "Kalau Monev berubah, deteksi bisa meleset, "
                + "jadi pengingat tetap berbunyi sampai kamu menandai sudah. Mengisi Monev tetap tanggung jawabmu.", 13, Ui.DIM, 500);
        disc.setLayoutParams(Ui.fill(this, 20));
        root.addView(disc);

        setContentView(outer);
        Ui.applyInsets(outer, null);
    }

    private void section(String title, String[][] rows) {
        root.addView(Ui.groupTitle(this, title));
        LinearLayout pn = Ui.panel(this);
        int pad = Ui.dp(this, 16);
        for (int i = 0; i < rows.length; i++) {
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.VERTICAL);
            r.setPadding(pad, Ui.dp(this, 14), pad, Ui.dp(this, 14));
            r.addView(Ui.t(this, rows[i][0], 15, Ui.INK, 700));
            TextView d = Ui.t(this, rows[i][1], 14, Ui.DIM, 500);
            d.setLayoutParams(Ui.fill(this, 4));
            r.addView(d);
            pn.addView(r);
            if (i < rows.length - 1) {
                android.view.View dv = new android.view.View(this);
                dv.setBackgroundColor(Ui.DIVIDER);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1));
                lp.leftMargin = pad;
                pn.addView(dv, lp);
            }
        }
        root.addView(pn);
    }
}
