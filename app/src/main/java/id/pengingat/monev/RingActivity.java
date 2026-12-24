package id.pengingat.monev;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import id.pengingat.monev.core.Plan;

/** Layar penuh saat alarm berbunyi (juga di layar kunci). */
public class RingActivity extends Activity implements App.Listener {
    private final Runnable autoClose = new Runnable() {
        @Override public void run() { finish(); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        build();
        App.MAIN.postDelayed(autoClose, Store.ringMinutes(this) * 60000L);
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        build();
    }

    private boolean openedMonev;
    private android.app.AlertDialog liburDialog;

    /** Layar alarm ditutup setelah layar Monev benar-benar tampil; bila Monev gagal terbuka, layar ini tetap ada. */
    @Override
    protected void onStop() {
        if (openedMonev && BukaMonev.sudahTiba()) finish();
        super.onStop();
    }

    private boolean isTest() { return getIntent() != null && getIntent().getBooleanExtra("test", false); }

    /** Layar ini tidak boleh tetap menyala setelah hari ini terdeteksi sudah diisi. */
    private void closeIfDone() {
        if (!isTest() && Store.status(this, Plan.dateKey(System.currentTimeMillis())) != Plan.S_NONE) {
            Notifs.cancelReminder(this);
            finish();
        }
    }

    @Override public void onStateChanged() { if (!isFinishing()) closeIfDone(); }

    @Override
    protected void onResume() {
        super.onResume();
        App.listen(this);
        closeIfDone();
    }

    @Override
    protected void onPause() {
        App.unlisten(this);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        App.MAIN.removeCallbacks(autoClose);
        if (liburDialog != null) liburDialog.dismiss();   // layar tertutup sendiri: pengingat dipasang lagi
        super.onDestroy();
    }

    private void build() {
        boolean test = getIntent() != null && getIntent().getBooleanExtra("test", false);
        long now = System.currentTimeMillis();
        String today = Plan.dateKey(now);
        DayState s = DayState.of(this, now);

        final FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(Ui.NAVY);
        ImageView bg = new ImageView(this);
        bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bg.setImageResource(MeiLin.night(now) ? R.drawable.bg_malam : R.drawable.bg_siang);
        frame.addView(bg, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        View scrim = new View(this);
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xC00E0C1E, 0x330E0C1E, 0x000E0C1E, 0x000E0C1E, 0xD00E0C1E, 0xF50E0C1E}));
        frame.addView(scrim, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        final boolean withChar = MeiLin.useChar(this);
        final CharaStage stage = new CharaStage(this, 0.46f, 0.20f, 1.28f, 0.15f, 0.27f);
        stage.setPose(MeiLin.CEMBERUT, false);
        stage.setCharaDescription("Mei Lin cemberut");
        stage.setVisibility(withChar ? View.VISIBLE : View.GONE);
        frame.addView(stage, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        content.setPadding(p, Ui.dp(this, 24), p, Ui.dp(this, 20));
        frame.addView(content, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView clock = Ui.t(this, Plan.fmtClock(now).replace(':', '.'), 44, Ui.INK, 800);
        content.addView(clock);
        LinearLayout chip = Ui.chip(this, Ui.AMBER, 0, test ? "Uji alarm" : "Belum diisi",
                "sisa " + Plan.fmtRemaining(Plan.deadline(today) - now), 0x8CF0A55A);
        chip.setLayoutParams(Ui.wrap(this, 10));
        content.addView(chip);
        if (!test && s.cuti != null) {
            LinearLayout cuti = Ui.chip(this, Ui.SAKURA, 0, s.cuti, "", 0x99F2A7C3);
            cuti.setLayoutParams(Ui.wrap(this, 8));
            content.addView(cuti);
        }
        LinearLayout bubble = Ui.bubble(this, test ? "Ini alarm uji. Kalau kamu mendengarnya, uji lulus."
                : MeiLin.line(this, s, now), withChar ? "MEI LIN" : null);
        ((TextView) bubble.getChildAt(bubble.getChildCount() - 1)).setMaxWidth(Ui.dp(this, 260));
        bubble.setLayoutParams(Ui.wrap(this, 16));
        content.addView(bubble);
        content.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));

        if (test) {
            content.addView(Ui.primary(this, "Matikan bunyi", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Notifs.cancelReminder(RingActivity.this);
                    finish();
                }
            }));
            setContentView(frame);
            Ui.applyInsets(content, null);
            return;
        }
        content.addView(Ui.primary(this, "Buka Monev sekarang", new View.OnClickListener() {
            @Override public void onClick(View v) {
                // bunyi berhenti saat ditekan; bila Monev gagal terbuka, BukaMonev memasang pengingat tanpa bunyi
                Notifs.cancelReminder(RingActivity.this);
                KeyguardManager km = getSystemService(KeyguardManager.class);
                if (km != null && km.isKeyguardLocked()) {
                    // HP terkunci: Monev akan terbuka di balik layar kunci dan tidak terlihat, jadi minta buka kunci dulu
                    km.requestDismissKeyguard(RingActivity.this, new KeyguardManager.KeyguardDismissCallback() {
                        @Override public void onDismissSucceeded() {
                            openedMonev = true;
                            BukaMonev.buka(RingActivity.this, true);
                        }
                        @Override public void onDismissCancelled() { Notifs.restoreQuiet(RingActivity.this); }
                        @Override public void onDismissError() { Notifs.restoreQuiet(RingActivity.this); }
                    });
                    return;
                }
                openedMonev = true;
                BukaMonev.buka(RingActivity.this, true);
            }
        }));
        content.addView(Ui.glass(this, "Tunda 10 menit", new View.OnClickListener() {
            @Override public void onClick(View v) {
                sendBroadcast(new Intent(RingActivity.this, AlarmReceiver.class).setAction(Scheduler.ACTION_SNOOZE));
                finish();
            }
        }));
        if (s.cuti != null) {
            content.addView(Ui.glass(this, "Kantor libur hari ini", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Notifs.cancelReminder(RingActivity.this);
                    liburDialog = KantorLibur.tanya(RingActivity.this, Plan.dateKey(System.currentTimeMillis()), true,
                            new Runnable() { @Override public void run() { finish(); } });
                }
            }));
        }
        Button done = Ui.ghost(this, "Sudah terkirim", Ui.SOFT, new View.OnClickListener() {
            @Override public void onClick(View v) { confirmDone(); }
        });
        done.setLayoutParams(Ui.wrap(this, 10));
        content.addView(done);
        setContentView(frame);
        Ui.applyInsets(content, null);
    }

    private void confirmDone() {
        // bunyi berhenti saat ditekan; bila Monev belum menunjukkan laporan, pengingat tanpa bunyi dipasang lagi
        Notifs.cancelReminder(this);
        openedMonev = true;   // dari kartu "belum" tombol Buka Monev bisa dipakai; layar ini ditutup saat Monev tampil
        Terkirim.periksa(this, true, new Runnable() {
            @Override public void run() { finish(); }
        });
    }
}
