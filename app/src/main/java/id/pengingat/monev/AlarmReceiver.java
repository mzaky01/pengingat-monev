package id.pengingat.monev;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import id.pengingat.monev.core.Plan;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        final Context c = ctx.getApplicationContext();
        final String a = intent.getAction();
        final PendingResult pr = goAsync();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (Scheduler.ACTION_TICK.equals(a)) {
                        Scheduler.reschedule(c); // pasang alarm berikutnya dulu: error di bawah tidak boleh memutus rantai
                        Scheduler.onTick(c, "alarm");
                    } else if (Scheduler.ACTION_SETTLE.equals(a)) {
                        Notifs.restoreQuiet(c);
                    } else if (Scheduler.ACTION_POSE.equals(a)) {
                        App.changed(c);
                    } else if (Scheduler.ACTION_SNOOZE.equals(a)) {
                        snooze(c);
                    } else if (Scheduler.ACTION_TEST.equals(a)) {
                        Store.sp(c).edit().putLong("test_rang", System.currentTimeMillis()).putInt("test_rang_pid", android.os.Process.myPid()).apply();
                        Notifs.reminder(c, true, true);
                    }
                } catch (Throwable t) {
                    // jalur alarm tidak boleh crash; alarm berikutnya sudah dipasang di atas, pr.finish() di finally
                } finally {
                    pr.finish();
                }
            }
        }, "pm-alarm").start();
    }

    static void snooze(Context c) {
        Notifs.cancelReminder(c);
        long now = System.currentTimeMillis();
        String today = Plan.dateKey(now);
        long until = Math.min(now + 10 * 60000L, Plan.deadline(today));
        if (until - now >= 60000L && Store.status(c, today) == Plan.S_NONE) {
            Store.setSnooze(c, until);
        } else if (Store.status(c, today) == Plan.S_NONE) {
            final Context app = c;
            App.MAIN.post(new Runnable() {
                @Override public void run() {
                    android.widget.Toast.makeText(app, "Waktu tinggal kurang dari semenit, tidak bisa ditunda.", android.widget.Toast.LENGTH_LONG).show();
                }
            });
        }
        App.changed(c);
    }
}
