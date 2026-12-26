package id.pengingat.monev;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import id.pengingat.monev.core.Detector;
import id.pengingat.monev.core.Plan;

final class Scheduler {
    private Scheduler() {}

    static final String ACTION_TICK = "id.pengingat.monev.TICK";
    static final String ACTION_SNOOZE = "id.pengingat.monev.SNOOZE";
    static final String ACTION_TEST = "id.pengingat.monev.TEST";
    static final String ACTION_POSE = "id.pengingat.monev.POSE";
    static final String ACTION_SETTLE = "id.pengingat.monev.SETTLE";

    private static PendingIntent settlePI(Context c) {
        return PendingIntent.getBroadcast(c, 10, new Intent(c, AlarmReceiver.class).setAction(ACTION_SETTLE), flags());
    }

    /** Alarm cadangan (notifikasi layar penuh) hilang sendiri; sesudahnya pasang pengingat tenang yang tetap tinggal. */
    static void scheduleSettle(Context c, long delayMs) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + delayMs, settlePI(c));
        } catch (SecurityException se) {
            // ditolak sistem: pengingat tenang tidak terpasang, alarm berikutnya tetap datang dari rantai utama
        }
    }

    static void cancelSettle(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am != null) am.cancel(settlePI(c));
    }

    private static int flags() { return PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT; }

    static PendingIntent tickPI(Context c) {
        return PendingIntent.getBroadcast(c, 0, new Intent(c, AlarmReceiver.class).setAction(ACTION_TICK), flags());
    }

    static boolean canExact(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        return am != null && (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms());
    }

    /** Pasang satu alarm sistem untuk kejadian berikutnya. */
    static synchronized void reschedule(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        long now = System.currentTimeMillis();
        Plan.Event e = Plan.next(Store.config(c), now, Store.lookup(c), Store.snooze(c));
        PendingIntent op = tickPI(c);
        boolean ring = (e.types & (Plan.T_ALARM | Plan.T_SNOOZE)) != 0;
        try {
            if (!canExact(c)) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, e.time, op);
            } else if (ring) {
                PendingIntent show = PendingIntent.getActivity(c, 1, new Intent(c, MainActivity.class).setAction(Intent.ACTION_MAIN), flags());
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(e.time, show), op);
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, e.time, op);
            }
        } catch (SecurityException se) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, e.time, op);
        }
        backupRing(c, am, ring, now);
        Store.sp(c).edit().putLong("nexttime", e.time).putInt("nexttypes", e.types).apply();
        poseRefresh(c);
    }

    /**
     * Rantai kedua yang berdiri sendiri: selama kejadian berikutnya hanya pengingat lembut, alarm layar penuh
     * berikutnya sudah terpasang terpisah. Kalau HP membuang alarm lembut, alarm layar penuh tetap berbunyi.
     */
    private static void backupRing(Context c, AlarmManager am, boolean mainIsRing, long now) {
        PendingIntent op = PendingIntent.getBroadcast(c, 3, new Intent(c, AlarmReceiver.class).setAction(ACTION_TICK), flags());
        long t = mainIsRing || !canExact(c) ? 0 : Plan.nextRing(Store.config(c), now, Store.lookup(c), Store.snooze(c));
        try {
            if (t <= 0) { am.cancel(op); return; }
            PendingIntent show = PendingIntent.getActivity(c, 1, new Intent(c, MainActivity.class).setAction(Intent.ACTION_MAIN), flags());
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(t, show), op);
        } catch (SecurityException se) {
            // alarm cadangan ditolak sistem: alarm utama tetap jalan
        }
    }

    /** Penyegaran senyap tampilan (widget, beranda) tepat saat pose berganti karena jam: 01.00 dan 07.00. */
    static void poseRefresh(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        long now = System.currentTimeMillis();
        int mins = id.pengingat.monev.core.PoseClock.minutesToBoundary(Plan.minuteOfDay(now));
        long t = now - now % 60000L + mins * 60000L + 1000L;
        PendingIntent op = PendingIntent.getBroadcast(c, 8, new Intent(c, AlarmReceiver.class).setAction(ACTION_POSE), flags());
        am.setAndAllowWhileIdle(AlarmManager.RTC, t, op); // hanya menyegarkan gambar: telat beberapa menit tidak masalah
    }

    static void cancelTest(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am != null) am.cancel(PendingIntent.getBroadcast(c, 9, new Intent(c, AlarmReceiver.class).setAction(ACTION_TEST), flags()));
    }

    /** Uji: alarm sungguhan lewat jalur yang sama, berbunyi sekian detik lagi. */
    static void scheduleTest(Context c, int seconds) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        long t = System.currentTimeMillis() + seconds * 1000L;
        PendingIntent op = PendingIntent.getBroadcast(c, 9,
                new Intent(c, AlarmReceiver.class).setAction(ACTION_TEST), flags());
        try {
            if (canExact(c)) {
                PendingIntent show = PendingIntent.getActivity(c, 2, new Intent(c, MainActivity.class).setAction(Intent.ACTION_MAIN), flags());
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(t, show), op);
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, op);
            }
        } catch (SecurityException se) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, op);
        }
    }

    /** Jalankan pengingat yang jatuh tempo. Dipanggil dari thread latar (receiver goAsync). */
    static void onTick(Context c, String reason) {
        long now = System.currentTimeMillis();
        boolean system = reason.startsWith("sistem/");
        // Android 15 melarang layanan media dimulai dari BOOT_COMPLETED: saat boot pakai notifikasi layar penuh.
        boolean allowService = !(system && reason.contains("boot"));
        if (!system) Store.addTick(c, now); // hanya detak jadwal asli yang dihitung untuk deteksi alarm terlewat
        Plan.Config cfg = Store.config(c);
        long last = Store.lastTick(c);
        if (last > now) last = now - 1;
        long snooze = Store.snooze(c);
        String today = Plan.dateKey(now);
        int due = Plan.due(cfg, last, now, Store.lookup(c), snooze);
        Thread cek = null;
        // Tanya MagangHub dulu apakah hari ini libur. Alarm hanya menunggu sebentar: jaringan lambat tidak boleh menahannya,
        // dan Android hanya memberi beberapa detik untuk menyalakan layanan alarm.
        if ((due != 0 || Plan.dueCheck(cfg, last, now, Store.lookup(c))) && Store.token(c) != null) {
            cek = Kalender.todayWithin(c, isRing(due) ? TUNGGU_ALARM_MS : TUNGGU_LEMBUT_MS);
            due = Plan.due(Store.config(c), last, now, Store.lookup(c), snooze);
        }
        Store.setLastTick(c, now);
        if ((due & Plan.T_SNOOZE) != 0) Store.setSnooze(c, 0);
        boolean reminded = due != 0;
        if (reminded) Notifs.reminder(c, isRing(due), false, false, allowService);
        if (reminded && Store.token(c) != null) {
            Detector.Result r = Checker.checkBatas(c, today, 15000L);
            if (r != null && r.done) {
                Store.markDone(c, today, "auto", r.detail);
                Notifs.cancelReminder(c);
                Notifs.sudahTercatat(c);
                reminded = false;
            }
        }
        // Jawaban yang datang terlambat tetap dipakai: Kalender mencabut pengingat bila ternyata libur.
        if (cek != null) Kalender.await(cek, TUNGGU_LEMBUT_MS);
        if (reminded && !Store.pendingToday(c)) reminded = false;
        // Sesi habis (401): pada notifikasi pertama dan kedua ditambah ajakan login. Masalah lain diam.
        if (reminded && (due & Plan.T_GENTLE) != 0 && Store.loginNudge(c) && Store.sessionExpired(c)) Notifs.loginNudge(c);
        if (Kalender.stale(c, Kalender.SYNC_MS)) {
            Thread t = Kalender.start(c);
            Kalender.await(t, 12000L);
        }
        Sync.maybe(c, 12 * 3600000L);
        App.changed(c);
    }

    private static final long TUNGGU_ALARM_MS = 4000L, TUNGGU_LEMBUT_MS = 10000L;

    private static boolean isRing(int due) { return (due & (Plan.T_ALARM | Plan.T_SNOOZE)) != 0; }
}
