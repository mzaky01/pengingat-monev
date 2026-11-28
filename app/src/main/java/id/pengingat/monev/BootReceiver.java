package id.pengingat.monev;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** HP menyala ulang / aplikasi diperbarui / jam diubah: pasang ulang alarm dan kejar pengingat yang terlewat. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        final Context c = ctx.getApplicationContext();
        final String a = String.valueOf(intent.getAction());
        final PendingResult pr = goAsync();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String tag = a.substring(a.lastIndexOf('.') + 1).toLowerCase();
                    // HP mati / jam diubah / aplikasi diperbarui: alarm sebelum saat ini tak bisa dituntut berbunyi
                    Store.sp(c).edit().putLong("cfg_time", System.currentTimeMillis()).commit();
                    Scheduler.reschedule(c); // pasang ulang dulu, sebelum kerja lain yang bisa gagal
                    Scheduler.onTick(c, "sistem/" + tag);
                } catch (Throwable t) {
                    // jalur alarm tidak boleh crash; reschedule sudah jalan lebih dulu, pr.finish() di finally
                } finally {
                    pr.finish();
                }
            }
        }, "pm-boot").start();
    }
}
