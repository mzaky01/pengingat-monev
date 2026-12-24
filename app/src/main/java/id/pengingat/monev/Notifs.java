package id.pengingat.monev;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;

import id.pengingat.monev.core.Plan;

final class Notifs {
    private Notifs() {}

    /** Alarm berbunyi lewat RingService; kanalnya sendiri tanpa suara supaya tidak dobel. */
    static final String CH_ALARM = "alarm_v2", CH_ALARM_LOUD = "alarm_v1", CH_GENTLE = "gentle_v2",
            CH_QUIET = "quiet_v1", CH_INFO = "info_v1";
    static final int ID_REMIND = 1, ID_INFO = 2, ID_LOGIN = 3;
    private static final int PI_MONEV = 10, PI_CONFIRM = 11, PI_SNOOZE = 12, PI_RING = 13, PI_MAIN = 14, PI_SKIP = 15;
    private static final long[] VIB = {0, 400, 250, 400};

    static void ensureChannels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        try { nm.deleteNotificationChannel("gentle_v1"); } catch (RuntimeException ignored) { }

        NotificationChannel a = new NotificationChannel(CH_ALARM, "Alarm Monev", NotificationManager.IMPORTANCE_HIGH);
        a.setDescription("Alarm layar penuh mulai jam biasanya kamu isi. Bunyinya diputar lewat jalur alarm.");
        a.setSound(null, null);
        a.enableVibration(false);
        a.setBypassDnd(true);
        a.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(a);

        // Cadangan bila layanan alarm tidak bisa dijalankan.
        NotificationChannel l = new NotificationChannel(CH_ALARM_LOUD, "Alarm Monev (cadangan)", NotificationManager.IMPORTANCE_HIGH);
        l.setDescription("Dipakai hanya kalau alarm utama gagal dijalankan.");
        Uri u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (u == null) u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        l.setSound(u, new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        l.enableVibration(true);
        l.setVibrationPattern(new long[]{0, 900, 400, 900, 400, 900});
        l.setBypassDnd(true);
        l.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(l);

        NotificationChannel g = new NotificationChannel(CH_GENTLE, "Pengingat sore", NotificationManager.IMPORTANCE_HIGH);
        g.setDescription("Notifikasi dengan getar sebelum jam alarm. Tidak layar penuh.");
        g.enableVibration(true);
        g.setVibrationPattern(VIB);
        nm.createNotificationChannel(g);

        NotificationChannel q = new NotificationChannel(CH_QUIET, "Pengingat tanpa suara", NotificationManager.IMPORTANCE_LOW);
        q.setDescription("Tetap terlihat setelah alarm selesai berbunyi.");
        nm.createNotificationChannel(q);

        NotificationChannel i = new NotificationChannel(CH_INFO, "Info status", NotificationManager.IMPORTANCE_DEFAULT);
        i.setDescription("Konfirmasi saat Monev terdeteksi terisi.");
        i.setSound(null, null);
        nm.createNotificationChannel(i);
    }

    static Intent openMonevIntent(Context c) {
        return new Intent(c, MonevActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    /**
     * Membuka Monev dari layar aplikasi sendiri: tanpa NEW_TASK, jadi layar baru ditumpuk di tugas yang sedang tampil.
     * NEW_TASK memaksa sistem mencari tugas yang cocok; setelah Monev dibuka dari widget lalu ditutup, pencarian itu
     * membuat pembukaan berikutnya dari beranda gagal. Widget, notifikasi, dan alarm tetap memakai openMonevIntent.
     */
    static Intent openMonevInApp(Context c) {
        return new Intent(c, MonevActivity.class);
    }

    private static int flags() { return PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT; }

    static PendingIntent monevPI(Context c) {
        return PendingIntent.getActivity(c, PI_MONEV, openMonevIntent(c), flags());
    }

    static PendingIntent mainPI(Context c) {
        return PendingIntent.getActivity(c, PI_MAIN, new Intent(c, MainActivity.class).setAction(Intent.ACTION_MAIN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP), flags());
    }

    static PendingIntent confirmPI(Context c) {
        return PendingIntent.getActivity(c, PI_CONFIRM, new Intent(c, MainActivity.class).setAction(Intent.ACTION_MAIN)
                .putExtra(MainActivity.EXTRA_CONFIRM, true)
                .putExtra(MainActivity.EXTRA_CONFIRM_DATE, id.pengingat.monev.core.Plan.dateKey(System.currentTimeMillis()))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP), flags());
    }

    static PendingIntent skipPI(Context c) {
        return PendingIntent.getActivity(c, PI_SKIP, new Intent(c, MainActivity.class).setAction(Intent.ACTION_MAIN)
                .putExtra(MainActivity.EXTRA_SKIP_DATE, Plan.dateKey(System.currentTimeMillis()))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP), flags());
    }

    private static boolean cutiToday(Context c) {
        return Store.config(c).kind(Plan.dateKey(System.currentTimeMillis())) == Plan.K_CUTI;
    }

    static PendingIntent snoozePI(Context c) {
        return PendingIntent.getBroadcast(c, PI_SNOOZE,
                new Intent(c, AlarmReceiver.class).setAction(Scheduler.ACTION_SNOOZE), flags());
    }

    private static Notification.Action action(Context c, String label, PendingIntent pi) {
        return new Notification.Action.Builder(Icon.createWithResource(c, R.drawable.ic_notif), label, pi).build();
    }

    private static Notification.Builder base(Context c, String channel, boolean test, String testLabel) {
        long now = System.currentTimeMillis();
        String today = Plan.dateKey(now);
        String rem = Plan.fmtRemaining(Plan.deadline(today) - now);
        boolean cuti = cutiToday(c);
        String libur = cuti ? DayState.cutiLabel(Store.config(c).holidays.get(today)) : null;
        String line = test ? "Ini " + testLabel + " uji. Kalau kamu melihatnya, uji lulus."
                : MeiLin.line(c, DayState.of(c, now), now);
        String big = line + "\nBatas 23.59 WIB, sisa " + rem + "."
                + (cuti ? "\n" + libur + ". Kantor libur? Ketuk \"Kantor libur\"." : "");
        Notification.Builder nb = new Notification.Builder(c, channel)
                .setSmallIcon(R.drawable.ic_notif)
                .setColor(0xFFF0A55A)
                .setSubText(test ? "uji " + testLabel : (cuti ? "Cuti bersama \u00B7 sisa " + rem : "sisa " + rem))
                .setContentTitle(MeiLin.name(c))
                .setContentText(line)
                .setStyle(new Notification.BigTextStyle().bigText(big))
                .setContentIntent(monevPI(c))
                .setShowWhen(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC);
        if (MeiLin.useChar(c)) nb.setLargeIcon(Icon.createWithResource(c, R.drawable.avatar));
        return nb;
    }

    /** Notifikasi untuk RingService (alarm layar penuh). */
    static Notification buildRing(Context c, boolean test) {
        return buildRingOn(c, CH_ALARM, test).build();
    }

    /** Notifikasi alarm. Bila teks atau data hari ini bermasalah, tetap jadi notifikasi sederhana: alarm tidak boleh mati karena itu. */
    private static Notification.Builder buildRingOn(Context c, String ch, boolean test) {
        try {
            return buildRingFull(c, ch, test);
        } catch (RuntimeException e) {
            Intent ri = new Intent(c, RingActivity.class).putExtra("test", test)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
            return new Notification.Builder(c, ch)
                    .setSmallIcon(R.drawable.ic_notif)
                    .setContentTitle("Pengingat Monev")
                    .setContentText("Isi laporan Monev sebelum 23.59 WIB.")
                    .setCategory(Notification.CATEGORY_ALARM)
                    .setContentIntent(monevPI(c))
                    .setFullScreenIntent(PendingIntent.getActivity(c, PI_RING, ri, flags()), true)
                    .setOngoing(true);
        }
    }

    private static Notification.Builder buildRingFull(Context c, String ch, boolean test) {
        Intent ri = new Intent(c, RingActivity.class).putExtra("test", test)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        // Android hanya menampilkan tiga tombol: saat cuti bersama "Kantor libur" menggantikan "Buka Monev"
        // (mengetuk notifikasi tetap membuka Monev).
        boolean cuti = !test && cutiToday(c);
        Notification.Builder b = base(c, ch, test, "alarm")
                .setCategory(Notification.CATEGORY_ALARM)
                .setFullScreenIntent(PendingIntent.getActivity(c, PI_RING, ri, flags()), true)
                .setOngoing(true);
        if (!cuti) b.addAction(action(c, "Buka Monev", monevPI(c)));
        b.addAction(action(c, "Tunda 10 menit", snoozePI(c)))
                .addAction(action(c, "Sudah terkirim", confirmPI(c)));
        if (cuti) b.addAction(action(c, "Kantor libur", skipPI(c)));
        return b;
    }

    /**
     * Pengingat. ring=true: alarm layar penuh yang berbunyi lewat jalur alarm.
     * ring=false: notifikasi dengan getar (atau tanpa suara bila quiet).
     */
    static void reminder(Context c, boolean ring, boolean test) { reminder(c, ring, test, false); }

    static void reminder(Context c, boolean ring, boolean test, boolean quiet) { reminder(c, ring, test, quiet, true); }

    /** Bunyi lewat notifikasi layar penuh yang berulang, tanpa layanan latar (jalur cadangan). */
    static void ringFallback(Context c, boolean test) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        Notification n = buildRingOn(c, CH_ALARM_LOUD, test).setTimeoutAfter(Store.ringMinutes(c) * 60000L).build();
        n.flags |= Notification.FLAG_INSISTENT;
        nm.notify(ID_REMIND, n);
        if (!test) Scheduler.scheduleSettle(c, Store.ringMinutes(c) * 60000L + 2000L);
    }

    static void reminder(Context c, boolean ring, boolean test, boolean quiet, boolean allowService) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        if (ring) {
            if (allowService) {
                try {
                    RingService.start(c, test);
                    return;
                } catch (RuntimeException e) {
                    // layanan alarm ditolak sistem: lanjut ke notifikasi layar penuh (ringFallback) di bawah
                }
            }
            ringFallback(c, test);
            return;
        }
        Notification.Builder b = base(c, quiet ? CH_QUIET : CH_GENTLE, test, "notifikasi")
                .setCategory(Notification.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .addAction(action(c, "Buka Monev", monevPI(c)))
                .addAction(action(c, "Sudah terkirim", confirmPI(c)));
        if (!test && cutiToday(c)) b.addAction(action(c, "Kantor libur", skipPI(c)));
        if (quiet) { // sisa notifikasi tenang tidak boleh bertahan sampai besok
            long left = id.pengingat.monev.core.Plan.deadline(id.pengingat.monev.core.Plan.dateKey(System.currentTimeMillis()))
                    - System.currentTimeMillis() + 60000L;
            if (left > 0) b.setTimeoutAfter(left);
        }
        nm.notify(ID_REMIND, b.build());
    }

    static void info(Context c, String title, String text) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        Notification.Builder ib = new Notification.Builder(c, CH_INFO)
                .setSmallIcon(R.drawable.ic_notif)
                .setColor(0xFF9BE0B8)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(mainPI(c))
                .setAutoCancel(true);
        if (MeiLin.useChar(c)) ib.setLargeIcon(Icon.createWithResource(c, R.drawable.avatar));
        nm.notify(ID_INFO, ib.build());
    }

    /** Ajakan login saat sesi Monev habis. Mengetuknya membuka Monev. */
    static void loginNudge(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        Notification.Builder b = new Notification.Builder(c, CH_GENTLE)
                .setSmallIcon(R.drawable.ic_notif)
                .setColor(0xFFF0A55A)
                .setContentTitle("Sesi Monev habis")
                .setContentText("Login lagi supaya aku tahu kapan kamu sudah mengisi.")
                .setStyle(new Notification.BigTextStyle().bigText("Login lagi supaya aku tahu kapan kamu sudah mengisi."))
                .setContentIntent(monevPI(c))
                .setAutoCancel(true);
        nm.notify(ID_LOGIN, b.build());
    }

    static void cancelLoginNudge(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null) nm.cancel(ID_LOGIN);
    }

    /** Kabar bahwa Monev hari ini terdeteksi sudah terkirim, supaya berhentinya pengingat ada penjelasannya. */
    static void sudahTercatat(Context c) {
        info(c, MeiLin.name(c), MeiLin.useChar(c)
                ? "Monev hari ini sudah tercatat. Hari ini aku nggak perlu ngomel."
                : "Monev hari ini sudah tercatat.");
    }

    /** Apakah pengingat hari ini sedang tampil di bilah notifikasi. */
    static boolean reminderActive(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return false;
        try {
            for (android.service.notification.StatusBarNotification s : nm.getActiveNotifications()) {
                if (s.getId() == ID_REMIND) return true;
            }
        } catch (RuntimeException e) {
            // sistem tidak mau memberi daftar; anggap tidak ada, pengingat berikutnya tetap datang dari alarm
        }
        return false;
    }

    /** Pasang lagi pengingat tanpa bunyi bila hari ini masih perlu diisi. */
    static void restoreQuiet(Context c) {
        String today = Plan.dateKey(System.currentTimeMillis());
        if (Plan.needsReminder(Store.config(c), today, Store.status(c, today))) reminder(c, false, false, true);
    }

    static void cancelReminder(Context c) {
        RingService.stop(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        Scheduler.cancelSettle(c);
        if (nm != null) { nm.cancel(ID_REMIND); nm.cancel(ID_LOGIN); }
    }
}
