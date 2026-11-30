package id.pengingat.monev;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

/**
 * Membuka layar Monev dari tombol di aplikasi. startActivity hanya mengirim permintaan dan tidak
 * memberi tahu kalau layarnya tidak muncul, jadi di sini ada reaksi langsung, lalu pemeriksaan:
 * bila MonevActivity belum tampil dalam 3 detik, muncul kartu maaf dengan jalan keluar ke browser.
 */
final class BukaMonev {
    private static final long BATAS_MS = 3000;
    private static long mulai;
    private static long tibaPada;
    private static Dialog kartu;
    private static Runnable cek;
    private static boolean pulihkan;   // dari layar alarm: bunyi sudah dimatikan, jadi pengingat dipasang ulang bila Monev gagal

    private BukaMonev() { }

    /** Dipanggil MonevActivity saat layarnya tampil: pemeriksaan batal, kartu maaf (bila ada) ditutup. */
    static void tiba() {
        tibaPada = SystemClock.elapsedRealtime();
        if (cek != null) {
            App.MAIN.removeCallbacks(cek);
            cek = null;
        }
        tutupKartuLama();
    }

    /** Layar Monev sudah tampil sejak ketukan terakhir. */
    static boolean sudahTiba() { return mulai > 0 && tibaPada >= mulai; }

    static void buka(Activity a) { buka(a, false); }

    static void buka(final Activity a, boolean pulihkanPengingat) {
        pulihkan = pulihkanPengingat;
        Toast.makeText(a, "Membuka Monev…", Toast.LENGTH_SHORT).show();
        mulai = SystemClock.elapsedRealtime();
        if (cek != null) App.MAIN.removeCallbacks(cek);
        try {
            // layar alarm punya tugasnya sendiri (kunci layar): tetap NEW_TASK; layar aplikasi lain cukup ditumpuk
            a.startActivity(pulihkanPengingat ? Notifs.openMonevIntent(a) : Notifs.openMonevInApp(a));
        } catch (RuntimeException e) {      // termasuk ActivityNotFoundException
            cek = null;
            tampilKartu(a);
            return;
        }
        cek = new Runnable() {
            @Override public void run() {
                cek = null;
                if (tibaPada >= mulai) return;
                // jendela lain sedang di depan (kunci layar, atau layar Monev baru saja menyusul): jangan ganggu
                if (a.isFinishing() || a.isDestroyed()) return;
                if (!a.hasWindowFocus()) {
                    // layar terkunci atau tertutup bayangan: kartu tidak terlihat, tapi pengingat tidak boleh hilang
                    if (pulihkan) { pulihkan = false; Notifs.restoreQuiet(a); }
                    return;
                }
                tampilKartu(a);
            }
        };
        App.MAIN.postDelayed(cek, BATAS_MS);
    }

    private static void tutupKartuLama() {
        Dialog d = kartu;
        kartu = null;
        if (d == null) return;
        try {
            d.dismiss();
        } catch (RuntimeException ignored) {
            // jendelanya sudah dilepas bersama layar yang dibuat ulang; tidak ada yang perlu ditutup
        }
    }

    private static void tampilKartu(final Activity a) {
        if (pulihkan) {
            pulihkan = false;
            Notifs.restoreQuiet(a);
        }
        tutupKartuLama();   // kartu lama bisa tertinggal bila layarnya dibuat ulang (putar layar); jangan biarkan menghalangi yang baru
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(a, 20), Ui.dp(a, 20), Ui.dp(a, 20), Ui.dp(a, 8));
        box.addView(Ui.t(a, "Maaf, Monev belum bisa terbuka", 17, Ui.INK, 800));
        android.widget.TextView isi = Ui.t(a, "Buka lewat browser supaya laporanmu tetap terisi hari ini.", 14, Ui.SOFT, 500);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ip.topMargin = Ui.dp(a, 6);
        ip.bottomMargin = Ui.dp(a, 16);
        isi.setLayoutParams(ip);
        box.addView(isi);

        ScrollView sv = new ScrollView(a);
        sv.setBackground(Ui.round(a, 0xFF221F3D, 20, 0));
        sv.addView(box);
        FrameLayout wrap = new FrameLayout(a);
        wrap.setPadding(Ui.dp(a, 16), Ui.dp(a, 16), Ui.dp(a, 16), Ui.dp(a, 16));
        wrap.addView(sv);
        final AlertDialog dlg = new AlertDialog.Builder(a).setView(wrap).create();
        if (dlg.getWindow() != null) dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));

        Button browser = Ui.primary(a, "Buka di browser", new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Store.MONEV_URL)));
                    dlg.dismiss();
                } catch (RuntimeException e) {
                    Toast.makeText(a, "Tidak ada aplikasi browser.", Toast.LENGTH_SHORT).show();
                }
            }
        });
        browser.setTextSize(14);
        browser.setMinHeight(Ui.dp(a, 44));
        browser.setMinimumHeight(Ui.dp(a, 44));
        box.addView(browser);
        box.addView(Ui.ghost(a, "Tutup", Ui.SOFT, new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        }));
        dlg.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) { if (kartu == d) kartu = null; }
        });
        kartu = dlg;
        dlg.show();
    }
}
