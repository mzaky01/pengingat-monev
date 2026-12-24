package id.pengingat.monev;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;

import id.pengingat.monev.core.Plan;

/** "Kantor libur": selalu dikonfirmasi dulu, karena mematikan semua pengingat hari itu. */
final class KantorLibur {
    private KantorLibur() { }

    /**
     * @param date     hari yang ditawarkan; diabaikan bila sudah lewat atau sudah bertanda
     * @param pulihkan bunyi sudah dimatikan: bila batal, pengingat tanpa bunyi dipasang lagi
     * @param setelah  dijalankan setelah hari ditandai libur (boleh null)
     */
    static AlertDialog tanya(final Activity a, final String date, final boolean pulihkan, final Runnable setelah) {
        if (!date.equals(Plan.dateKey(System.currentTimeMillis())) || Store.status(a, date) != Plan.S_NONE) return null;
        AlertDialog d = new AlertDialog.Builder(a)
                .setTitle("Kantor libur hari ini?")
                .setMessage("Semua pengingat hari ini dimatikan. Kalau izin atau sakit, tetap isi statusnya di Monev.")
                .setPositiveButton("Ya, libur", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface x, int w) {
                        Store.markSkip(a, date, "manual");
                        Notifs.cancelReminder(a);
                        App.changed(a);
                        if (setelah != null) setelah.run();
                    }
                })
                .setNegativeButton("Batal", null)
                .create();
        d.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface x) {
                if (pulihkan && date.equals(Plan.dateKey(System.currentTimeMillis()))) Notifs.restoreQuiet(a);
            }
        });
        d.show();
        return d;
    }
}
