package id.pengingat.monev;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.widget.Toast;

import id.pengingat.monev.core.Detector;
import id.pengingat.monev.core.Plan;

/**
 * "Sudah terkirim": hari ditandai selesai hanya bila Monev sendiri menunjukkan laporan hari ini.
 * Bila Monev menjawab "belum", tidak ditandai. Bila Monev tak bisa diperiksa (sesi habis, tanpa internet),
 * pengguna boleh menandai manual setelah diperingatkan.
 */
final class Terkirim {
    private static boolean berjalan;

    private Terkirim() { }

    /**
     * @param pulihkan bunyi/pengingat sudah dimatikan saat tombol ditekan; bila hasilnya bukan "sudah terkirim",
     *                 pengingat tanpa bunyi dipasang lagi supaya tidak hilang
     * @param setelahTandai dijalankan setelah hari ditandai selesai (boleh null)
     */
    static void periksa(final Activity a, final boolean pulihkan, final Runnable setelahTandai) {
        final String today = Plan.dateKey(System.currentTimeMillis());
        if (Store.status(a, today) == Plan.S_DONE) {
            if (setelahTandai != null) setelahTandai.run();
            return;
        }
        if (berjalan) return;   // dobel ketuk: satu pemeriksaan saja
        berjalan = true;
        final boolean[] batal = new boolean[1];
        final AlertDialog tunggu = new AlertDialog.Builder(a).setMessage("Memeriksa Monev\u2026").create();
        tunggu.setOnCancelListener(new DialogInterface.OnCancelListener() {
            @Override public void onCancel(DialogInterface d) {
                batal[0] = true;
                berjalan = false;
                pulihkanBila(a, today, pulihkan);
            }
        });
        tunggu.show();
        final Context app = a.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                final Detector.Result r = Checker.check(app, today);   // sampai sekitar 10 detik bila jaringan buruk
                App.MAIN.post(new Runnable() {
                    @Override public void run() {
                        if (batal[0]) return;
                        berjalan = false;
                        try {
                            tunggu.dismiss();
                        } catch (RuntimeException ignored) {
                            // layarnya sudah dibuat ulang; jendela tunggu ikut hilang
                        }
                        hasil(a, today, r, pulihkan, setelahTandai);
                    }
                });
            }
        }, "pm-terkirim").start();
    }

    private static void hasil(final Activity a, final String today, Detector.Result r, final boolean pulihkan, final Runnable setelahTandai) {
        if (r != null && r.done) {
            Store.markDone(a, today, "auto", r.detail);
            Notifs.cancelReminder(a);
            App.changed(a);
            Toast.makeText(a, "Monev hari ini sudah terkirim. Pengingat dimatikan.", Toast.LENGTH_LONG).show();
            if (setelahTandai != null) setelahTandai.run();
            return;
        }
        // bukan "sudah terkirim": pengingat tanpa bunyi dipasang lagi di sini, bukan menunggu tombol dialog,
        // supaya tidak hilang bila layarnya tertutup sendiri (layar alarm punya batas waktu)
        pulihkanBila(a, today, pulihkan);
        if (a.isFinishing() || a.isDestroyed()) return;
        if (r != null && r.relevant) {
            new AlertDialog.Builder(a)
                    .setTitle("Monev belum menunjukkan laporan hari ini")
                    .setMessage("Isi dan kirim dulu di Monev, lalu periksa lagi. Kalau kamu sudah menekan \"Simpan dan Kirim\", tandai saja.")
                    .setNeutralButton("Sudah kukirim, tandai saja", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) { tandaiManual(a, today, setelahTandai); }
                    })
                    .setPositiveButton("Periksa lagi", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) { periksa(a, pulihkan, setelahTandai); }
                    })
                    .setNegativeButton("Buka Monev", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) { BukaMonev.buka(a); }
                    })
                    .show();
            return;
        }
        new AlertDialog.Builder(a)
                .setTitle("Monev belum bisa diperiksa")
                .setMessage("Sesi habis atau tidak ada internet. Tandai terkirim hanya kalau kamu sudah menekan \"Simpan dan Kirim\".")
                .setPositiveButton("Tandai terkirim", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { tandaiManual(a, today, setelahTandai); }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private static void tandaiManual(Activity a, String today, Runnable setelahTandai) {
        Store.markDone(a, today, "manual", "");
        Notifs.cancelReminder(a);
        App.changed(a);
        if (setelahTandai != null) setelahTandai.run();
    }

    private static void pulihkanBila(Activity a, String today, boolean pulihkan) {
        if (pulihkan && Store.status(a, today) == Plan.S_NONE) Notifs.reminder(a, false, false, true);
    }
}
