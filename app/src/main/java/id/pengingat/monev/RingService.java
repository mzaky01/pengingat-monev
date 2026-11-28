package id.pengingat.monev;

import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;

/**
 * Membunyikan alarm sendiri lewat jalur ALARM (seperti aplikasi Jam), jadi tetap terdengar walau
 * HP dalam mode senyap atau getar. Volume alarm dinaikkan sementara kalau terlalu kecil, lalu dikembalikan.
 */
public class RingService extends Service {
    static final String EXTRA_TEST = "test";
    private static final long[] PATTERN = {0, 900, 500, 900, 500, 900, 1400};

    private MediaPlayer player;
    private Vibrator vib;
    private PowerManager.WakeLock wake;
    private boolean timedOut;
    private final Runnable stopper = new Runnable() {
        @Override public void run() { timedOut = true; stopSelf(); }
    };

    static void start(Context c, boolean test) {
        Intent i = new Intent(c, RingService.class).putExtra(EXTRA_TEST, test);
        c.startForegroundService(i);
    }

    static void stop(Context c) {
        try { c.stopService(new Intent(c, RingService.class)); } catch (RuntimeException ignored) { }
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        boolean test = intent != null && intent.getBooleanExtra(EXTRA_TEST, false);
        Notification n = Notifs.buildRing(this, test);
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(Notifs.ID_REMIND, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(Notifs.ID_REMIND, n);
            }
        } catch (RuntimeException e) {
            // Android 12+ bisa menolak layanan latar (mis. dari boot). Jangan crash: pakai notifikasi layar penuh.
            try { Notifs.ringFallback(this, test); } catch (RuntimeException ignored) { }
            stopSelf();
            return START_NOT_STICKY;
        }
        if (player == null) begin();
        App.MAIN.removeCallbacks(stopper);
        App.MAIN.postDelayed(stopper, Store.ringMinutes(this) * 60000L);
        return START_NOT_STICKY;
    }

    private void begin() {
        try {
            PowerManager pm = getSystemService(PowerManager.class);
            wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "pm:ring");
            wake.acquire(11 * 60000L);
        } catch (RuntimeException ignored) { }
        raiseVolume();
        AudioAttributes aa = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
        Uri[] uris = {RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)};
        for (Uri u : uris) {
            if (u == null) continue;
            try {
                MediaPlayer mp = new MediaPlayer();
                mp.setAudioAttributes(aa);
                mp.setDataSource(this, u);
                mp.setLooping(true);
                mp.prepare();
                mp.start();
                player = mp;
                break;
            } catch (Exception e) {
                // nada ini gagal diputar: coba nada berikutnya; bila semua gagal, alarm tetap bergetar
            }
        }
        try {
            vib = getSystemService(Vibrator.class);
            if (vib != null && vib.hasVibrator()) vib.vibrate(VibrationEffect.createWaveform(PATTERN, 0), aa);
        } catch (RuntimeException ignored) { }
    }

    /** Naikkan volume alarm ke maksimum selama berbunyi. Nilai asli disimpan untuk dikembalikan. */
    private void raiseVolume() {
        try {
            AudioManager am = getSystemService(AudioManager.class);
            int max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM);
            int cur = am.getStreamVolume(AudioManager.STREAM_ALARM);
            if (cur < max) {
                Store.sp(this).edit().putInt("vol_prev", cur).commit();
                am.setStreamVolume(AudioManager.STREAM_ALARM, max, 0);
            }
        } catch (RuntimeException e) {
            // volume tak bisa dinaikkan: alarm tetap berbunyi dengan volume sekarang
        }
    }

    private void restoreVolume() {
        int prev = Store.sp(this).getInt("vol_prev", -1);
        if (prev < 0) return;
        try {
            getSystemService(AudioManager.class).setStreamVolume(AudioManager.STREAM_ALARM, prev, 0);
        } catch (RuntimeException ignored) { }
        Store.sp(this).edit().remove("vol_prev").apply();
    }

    @Override
    public void onDestroy() {
        App.MAIN.removeCallbacks(stopper);
        if (player != null) {
            try { player.stop(); } catch (RuntimeException ignored) { }
            player.release();
            player = null;
        }
        if (vib != null) vib.cancel();
        restoreVolume();
        if (wake != null && wake.isHeld()) wake.release();
        stopForeground(true);
        if (timedOut && Store.status(this, id.pengingat.monev.core.Plan.dateKey(System.currentTimeMillis()))
                == id.pengingat.monev.core.Plan.S_NONE) {
            Notifs.reminder(this, false, false, true); // tetap terlihat, tanpa bunyi
        }
        super.onDestroy();
    }
}
