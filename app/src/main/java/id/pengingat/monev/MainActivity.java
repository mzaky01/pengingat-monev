package id.pengingat.monev;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import id.pengingat.monev.core.Plan;

import java.util.ArrayList;
import java.util.List;

/** Beranda: Mei Lin, status hari ini, dan satu tombol utama. */
public class MainActivity extends Activity implements App.Listener {
    static final String EXTRA_CONFIRM = "confirm_done";
    static final String EXTRA_CONFIRM_DATE = "confirm_date";
    private FrameLayout frame;
    private ImageView bg;
    private CharaStage stage;
    private LinearLayout content;
    private View scrim;
    private boolean confirmPending;
    private boolean confirmFromNotif;
    private String touchLine;          // kalimat reaksi sentuh sementara (null = kalimat biasa)
    private int reactPose = -1;        // pose sentuhan sementara (-1 = pose dasar)
    private boolean leaving;           // sedang animasi pergi (karakter masih tampil sebentar)
    private long lastOpen;             // untuk mencegah dobel ketuk tombol Monev
    // bagian yang disorot panduan (diisi ulang tiap render)
    private View chipView, monevBtn, draftBtn, setBtn;
    private TourOverlay tour;
    private android.window.OnBackInvokedCallback tourBack;
    private final Runnable touchEnd = new Runnable() {
        @Override public void run() { touchLine = null; reactPose = -1; render(); }
    };
    private final Runnable leaveRun = new Runnable() {
        @Override public void run() {
            stage.fadeOut(600, new Runnable() {
                @Override public void run() {
                    leaving = false;
                    touchLine = null;
                    reactPose = -1;
                    stage.restore();
                    render();
                }
            });
        }
    };
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            render();
            App.MAIN.postDelayed(this, 60000L);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Store.sp(this).edit().remove("log").apply();   // catatan kejadian dari versi lama tidak dipakai lagi
        frame = new FrameLayout(this);
        frame.setBackgroundColor(Ui.NAVY);

        bg = new ImageView(this);
        bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bg.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        frame.addView(bg, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        scrim = new View(this);
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xB8121126, 0x1A121126, 0x00121126, 0x00121126, 0xA0121126, 0xE0121126, 0xF0121126}));
        frame.addView(scrim, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // panggung karakter: gambar potret lebih lebar dari layar, pudar halus di bawah
        stage = new CharaStage(this, 0.43f, 0.20f, 1.28f, 0.15f, 0.29f);
        stage.setOnCharaClick(new View.OnClickListener() {
            @Override public void onClick(View v) { onTouchChara(); }
        });
        frame.addView(stage, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        content.setPadding(p, Ui.dp(this, 16), p, Ui.dp(this, 20));
        frame.addView(content, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(frame);
        Ui.applyInsets(content, null);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && !Store.flag(this, "askednotif", false)) {
            Store.sp(this).edit().putBoolean("askednotif", true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        handle(getIntent());
        if (!Store.flag(this, "onboarded", false)) startActivity(new Intent(this, OnboardActivity.class));
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        handle(i);
    }

    private void handle(Intent i) {
        if (i != null && i.getBooleanExtra(EXTRA_CONFIRM, false)) {
            i.removeExtra(EXTRA_CONFIRM);
            String d = i.getStringExtra(EXTRA_CONFIRM_DATE);
            // Tombol dari notifikasi hari lain tidak boleh menandai hari ini sudah terkirim.
            confirmPending = d == null || d.equals(Plan.dateKey(System.currentTimeMillis()));
            confirmFromNotif = confirmPending;
            if (confirmPending) Notifs.cancelReminder(this);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        App.listen(this);
        render();
        App.MAIN.removeCallbacks(ticker);
        App.MAIN.postDelayed(ticker, 60000L - System.currentTimeMillis() % 60000L + 500);
        if (confirmPending) {
            confirmPending = false;
            confirmDone();
        }
        refreshFromMonev();
        stage.startBreathing();
        // panduan: sekali setelah perkenalan (selanjutnya lewat ikon ?)
        if (Store.flag(this, "onboarded", false) && !Store.flag(this, "tour_seen", false)) {
            content.post(new Runnable() {
                @Override public void run() { startTour(); }
            });
        }
    }

    /** Cek ulang ke Monev di latar (misalnya kamu mengisi lewat Chrome atau laptop). */
    private void refreshFromMonev() {
        Sync.maybe(this, 6 * 3600000L);
        final long now = System.currentTimeMillis();
        final String today = Plan.dateKey(now);
        if (Store.token(this) == null || Store.status(this, today) != Plan.S_NONE) return;
        if (now - Store.sp(this).getLong("chk_time", 0) < 5 * 60000L) return;
        new Thread(new Runnable() {
            @Override public void run() {
                id.pengingat.monev.core.Detector.Result r = Checker.check(MainActivity.this, today);
                if (r != null && r.done && Store.status(MainActivity.this, today) == Plan.S_NONE) {
                    Store.markDone(MainActivity.this, today, "auto", r.detail);
                    Notifs.cancelReminder(MainActivity.this);
                }
                App.changed(MainActivity.this);
            }
        }, "pm-refresh").start();
    }

    @Override
    protected void onPause() {
        App.unlisten(this);
        App.MAIN.removeCallbacks(ticker);
        App.MAIN.removeCallbacks(touchEnd);
        App.MAIN.removeCallbacks(leaveRun);
        stage.stopBreathing();
        stage.restore();
        touchLine = null;
        reactPose = -1;
        leaving = false;
        endTour();
        super.onPause();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) { render(); }

    @Override
    public void onStateChanged() {
        if (!isFinishing()) render();
    }

    // ------------------------------------------------------------------

    private void render() {
        if (tour != null) return;   // panduan sedang tampil: jangan bangun ulang tampilan di bawahnya
        content.removeAllViews();
        final long now = System.currentTimeMillis();
        final String today = Plan.dateKey(now);
        final DayState s = DayState.of(this, now);
        final boolean withChar = MeiLin.useChar(this);

        // karakter yang sudah waktunya kembali (atau dipanggil jam kritis)
        long until = MeiLin.awayUntil(this);
        if (until > 0 && !leaving) {
            if (!withChar) {
                MeiLin.clearAway(this);
            } else if (!id.pengingat.monev.core.Away.active(now, until, s.pending, MeiLin.phase(this, now))) {
                int reason = id.pengingat.monev.core.Away.returnReason(now, until, s.pending, MeiLin.phase(this, now));
                MeiLin.clearAway(this);
                touchLine = MeiLin.backLine(reason, s.pending);
                reactPose = -1;
                App.MAIN.removeCallbacks(touchEnd);
                App.MAIN.postDelayed(touchEnd, 9000);
            }
        }
        final boolean away = withChar && !leaving && MeiLin.away(this, s, now);

        bg.setImageResource(MeiLin.night(now) ? R.drawable.bg_malam : R.drawable.bg_siang);
        stage.setVisibility(withChar && !away ? View.VISIBLE : View.GONE);
        scrim.setAlpha(1f);
        if (withChar && !away) {
            int base = MeiLin.pose(this, s, now);
            int shown = reactPose >= 0 ? reactPose : base;
            stage.setPose(shown, CharaStage.animationsOn(this));
            stage.setCharaDescription(MeiLin.POSE_DESC[shown] + ". Ketuk untuk reaksi.");
        }

        // ---- bilah atas ----
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        String ld = Plan.longDate(today);
        titles.addView(Ui.t(this, ld.substring(0, ld.lastIndexOf(' ')), 13, Ui.SOFT, 500));
        TextView h = Ui.t(this, "Monev hari ini", 20, Ui.INK, 800);
        h.setLayoutParams(Ui.wrap(this, 4));
        titles.addView(h);
        top.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        content.addView(top);
        addPill(withChar);

        // ---- chip status (satu penanda: titik berwarna) ----
        LinearLayout chip;
        if (s.pending) chip = Ui.chip(this, Ui.AMBER, 0, s.chipBold, s.chipRest, 0x8CF0A55A);
        else if (s.done) chip = Ui.chip(this, Ui.MINT, 0, s.chipBold, s.chipRest, 0x8C9BE0B8);
        else chip = Ui.chip(this, Ui.DIM, 0, s.chipBold, s.chipRest, Ui.GLASS_LINE);
        LinearLayout.LayoutParams clp = Ui.wrap(this, 20);
        clp.rightMargin = Ui.dp(this, 54);   // tidak menabrak pil kanan (46 dp)
        chip.setLayoutParams(clp);
        chip.setMinimumHeight(Ui.dp(this, 44));
        chip.setContentDescription(s.chipBold + ". Ketuk untuk koreksi status.");
        if (s.pending || s.status != Plan.S_NONE || s.cuti) {   // panah hanya bila ada yang bisa diubah
            ImageView panah = new ImageView(this);
            panah.setImageResource(R.drawable.ic_next);
            panah.setRotation(90);
            LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(Ui.dp(this, 16), Ui.dp(this, 16));
            pl.leftMargin = Ui.dp(this, 4);
            chip.addView(panah, pl);
        }
        chip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showCorrections(s, today); }
        });
        content.addView(chip);
        chipView = chip;

        // ---- gelembung Mei Lin (atau catatan saat dia pergi) ----
        String line = away ? MeiLin.awayNote(this) : (touchLine != null ? touchLine : MeiLin.homeLine(this, s, now));
        LinearLayout bubble = Ui.bubble(this, line, withChar && !away ? "MEI LIN" : null);
        ((TextView) bubble.getChildAt(bubble.getChildCount() - 1)).setMaxWidth(Ui.dp(this, 232));
        LinearLayout.LayoutParams blp = Ui.wrap(this, 14);
        bubble.setLayoutParams(blp);
        bubble.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { touchLine = null; reactPose = -1; MeiLin.next(); render(); }
        });
        content.addView(bubble);
        if (away) {
            FrameLayout coaxBox = new FrameLayout(this);
            coaxBox.setMinimumHeight(Ui.dp(this, 44));
            Button coax = new Button(this);
            coax.setText("Bujuk");
            coax.setAllCaps(false);
            coax.setTextSize(13);
            coax.setTextColor(Ui.INK);
            coax.setTypeface(android.graphics.Typeface.create(Ui.font(this, 700), android.graphics.Typeface.BOLD));
            coax.setMinWidth(0);
            coax.setMinHeight(0);
            coax.setMinimumWidth(0);
            coax.setMinimumHeight(0);
            coax.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 18), 0);
            coax.setBackground(Ui.ripple(Ui.thinGlass(this, 999), 0x33FFFFFF));
            coax.setClickable(false);
            coaxBox.addView(coax, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 44), android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.START));
            coaxBox.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { coaxBack(); }
            });
            coaxBox.setLayoutParams(Ui.wrap(this, 6));
            content.addView(coaxBox);
        }

        View space = new View(this);
        content.addView(space, new LinearLayout.LayoutParams(1, 0, 1f));

        // ---- peringatan kesiapan ----
        List<CekActivity.Issue> issues = CekActivity.issues(this);
        if (s.pending && !issues.isEmpty()) {
            LinearLayout warn = Ui.chip(this, Ui.DANGER, 0, (issues.size() + CekActivity.pendingRows(this)) + " hal perlu dicek",
                    "ketuk", 0x99FF9C8F);
            warn.setMinimumHeight(Ui.dp(this, 44));
            warn.setOnClickListener(go(CekActivity.class));
            warn.setLayoutParams(Ui.wrap(this, 0));
            content.addView(warn);
        }

        // ---- baris info: rantai dan pengingat berikutnya ----
        int streak = DayState.streak(this, now);
        long sn = Store.snooze(this);
        String nextTxt = null;
        if (sn > now && s.pending) {
            nextTxt = "Ditunda sampai " + Plan.fmtClock(sn).replace(':', '.');
        } else if (s.done || (s.status != Plan.S_SKIP && s.kind != Plan.K_HOLIDAY)) {   // hari libur: tidak perlu info pengingat
            Plan.Event ev = Plan.nextReminder(Store.config(this), now, Store.lookup(this), sn);
            if (ev != null) {
                String clock = Plan.fmtClock(ev.time).replace(':', '.');
                String when = Plan.dateKey(ev.time).equals(today) ? clock
                        : Plan.shortDate(Plan.dateKey(ev.time)) + ", " + clock;
                nextTxt = "Pengingat berikut: " + when;
            }
        }
        if (streak > 0 || nextTxt != null) {
            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.HORIZONTAL);
            info.setGravity(Gravity.CENTER_VERTICAL);
            info.setMinimumHeight(Ui.dp(this, 44));
            info.setLayoutParams(Ui.fill(this, 4));
            if (streak > 0) info.addView(Ui.t(this, streak + " hari beruntun", 14, Ui.SOFT, 700));
            if (streak > 0 && nextTxt != null) info.addView(Ui.t(this, "  \u00B7  ", 14, Ui.DIM, 700));
            if (nextTxt != null) {
                TextView nx = Ui.t(this, nextTxt, 14, Ui.SOFT, 700);
                nx.setMinimumHeight(Ui.dp(this, 44));
                nx.setGravity(Gravity.CENTER_VERTICAL);
                nx.setContentDescription(nextTxt + ". Ketuk untuk mengatur jam.");
                nx.setOnClickListener(go(SettingsActivity.class));
                info.addView(nx);
            }
            content.addView(info);
        }

        // ---- tombol Monev: selalu ada (terang saat belum diisi, tenang saat sudah) ----
        if (MeiLin.loginFirst(this, s, now)) {
            monevBtn = Ui.primary(this, "Login Monev", openMonev());
        } else if (s.pending) {
            monevBtn = Ui.primary(this, "Isi Monev sekarang", openMonev());
        } else {
            monevBtn = Ui.glass(this, "Buka Monev", openMonev());
        }
        content.addView(monevBtn);
        draftBtn = Ui.glass(this, "Draf laporan", go(DraftActivity.class));
        content.addView(draftBtn);
    }

    /** Pil kaca vertikal di kanan atas: karakter, riwayat, pengaturan, lalu panduan (?). */
    private void addPill(boolean withChar) {
        View old = frame.findViewWithTag("pill");
        if (old != null) frame.removeView(old);
        LinearLayout pill = new LinearLayout(this);
        pill.setTag("pill");
        pill.setOrientation(LinearLayout.VERTICAL);
        pill.setGravity(Gravity.CENTER_HORIZONTAL);
        pill.setBackground(Ui.thinGlass(this, 23));
        pill.setPadding(0, Ui.dp(this, 1), 0, Ui.dp(this, 1));
        pill.addView(pillItem(withChar ? R.drawable.ic_person : R.drawable.ic_person_off,
                withChar ? "Sembunyikan karakter" : "Tampilkan karakter", new View.OnClickListener() {
            @Override public void onClick(View v) {
                MeiLin.setUseChar(MainActivity.this, !MeiLin.useChar(MainActivity.this));
                touchLine = null; reactPose = -1;
                App.changed(MainActivity.this);
                render();
            }
        }));
        pill.addView(pillItem(R.drawable.ic_calendar, "Riwayat", go(RiwayatActivity.class)));
        setBtn = pillItem(R.drawable.ic_settings, "Pengaturan", go(SettingsActivity.class));
        pill.addView(setBtn);
        View line = new View(this);
        line.setBackgroundColor(0x26FFFFFF);
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 1));
        ll.topMargin = Ui.dp(this, 2);
        ll.bottomMargin = Ui.dp(this, 2);
        pill.addView(line, ll);
        pill.addView(pillItem(R.drawable.ic_help, "Panduan singkat", new View.OnClickListener() {
            @Override public void onClick(View v) { startTour(); }
        }));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dp(this, 46), ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.topMargin = Ui.dp(this, 48);
        lp.rightMargin = Ui.dp(this, 20);
        frame.addView(pill, lp);
    }

    private ImageView pillItem(int icon, String desc, View.OnClickListener l) {
        ImageView v = new ImageView(this);
        v.setImageResource(icon);
        v.setScaleType(ImageView.ScaleType.CENTER);
        v.setContentDescription(desc);
        v.setBackground(Ui.ripple(null, 0x33FFFFFF));
        v.setOnClickListener(l);
        v.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 44)));
        return v;
    }

    /** Dibujuk: karakter kembali sekarang dengan satu kalimat luluh. */
    private void coaxBack() {
        MeiLin.clearAway(this);
        touchLine = MeiLin.coaxLine();
        reactPose = -1;
        App.MAIN.removeCallbacks(touchEnd);
        App.MAIN.postDelayed(touchEnd, 9000);
        render();
        stage.wiggle(0);
    }

    /**
     * Ketukan pada karakter. Pose dasar mengikuti status; pose sentuhan bersifat sementara dan kembali
     * ke pose dasar setelah jeda. Tangga: 1-3 biasa, 4-6 kesal, 7 peringatan, 8+ pergi
     * (zona kritis tidak pernah pergi atau berganti pose).
     */
    private void onTouchChara() {
        if (leaving || tour != null) return;
        long t = System.currentTimeMillis();
        MeiLin.tap(t);
        int n = MeiLin.taps();
        DayState s = DayState.of(this, t);
        int base = MeiLin.pose(this, s, t);
        id.pengingat.monev.core.Reaction.Step st = id.pengingat.monev.core.Reaction.step(base, n, s.pending);
        reactPose = st.pose == base ? -1 : st.pose;
        touchLine = MeiLin.reactionLine(st.kind, st.pose);
        App.MAIN.removeCallbacks(touchEnd);
        App.MAIN.removeCallbacks(leaveRun);
        if (st.leave) { // step() hanya memberi leave di hari wajib yang belum diisi
            leaving = true;
            MeiLin.leave(this, t);
            App.MAIN.postDelayed(leaveRun, 1500);
        } else {
            App.MAIN.postDelayed(touchEnd, id.pengingat.monev.core.Touch.RESET_MS);
        }
        render();
        stage.wiggle(id.pengingat.monev.core.Reaction.intensity(st.kind));
    }

    // ---------------- panduan interaktif ----------------

    private void startTour() {
        if (tour != null || chipView == null || monevBtn == null || draftBtn == null) return;
        Store.sp(this).edit().putBoolean("tour_seen", true).apply();
        List<TourOverlay.Step> st = new ArrayList<TourOverlay.Step>();
        st.add(new TourOverlay.Step(chipView, null, true, "Status hari ini",
                "Titik jingga berarti belum diisi, hijau berarti sudah. Salah status? Ketuk untuk mengubahnya."));
        st.add(new TourOverlay.Step(setBtn, null, true, "Riwayat dan pengaturan",
                "Jam pengingat diatur di Pengaturan. Hari yang sudah diisi ada di Riwayat."));
        st.add(new TourOverlay.Step(monevBtn, null, false, "Dua tombol",
                "Buka Monev untuk mengisi. Draf laporan untuk menyiapkan tulisan dulu, nanti ditempel ke Monev.").also(draftBtn));
        tour = new TourOverlay(this, st, new TourOverlay.End() {
            @Override public void onEnd() {
                tour = null;
                unregisterTourBack();
                render();
            }
        });
        frame.addView(tour, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        registerTourBack();
        final TourOverlay t = tour;
        t.post(new Runnable() { @Override public void run() { if (tour == t) t.begin(); } });
    }

    private void endTour() {
        if (tour != null) tour.finish();
    }

    private void registerTourBack() {
        if (Build.VERSION.SDK_INT >= 33 && tourBack == null) {
            tourBack = new android.window.OnBackInvokedCallback() {
                @Override public void onBackInvoked() { endTour(); }
            };
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, tourBack);
        }
    }

    private void unregisterTourBack() {
        if (Build.VERSION.SDK_INT >= 33 && tourBack != null) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(tourBack);
            tourBack = null;
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (tour != null) endTour();
        else super.onBackPressed();
    }

    private View.OnClickListener go(final Class<?> cls) {
        return new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, cls)); }
        };
    }

    private View.OnClickListener openMonev() {
        return new View.OnClickListener() {
            @Override public void onClick(View v) {
                long t = android.os.SystemClock.elapsedRealtime();
                if (t - lastOpen < 800) return;   // dobel ketuk tidak membuka dua jendela
                lastOpen = t;
                BukaMonev.buka(MainActivity.this);
            }
        };
    }

    /** Koreksi status lewat ketuk chip: tandai manual / libur kantor, atau batalkan tanda. */
    private void showCorrections(DayState s, final String today) {
        final List<String> labels = new ArrayList<String>();
        final List<Runnable> acts = new ArrayList<Runnable>();
        if (s.pending) {
            labels.add("Sudah terkirim, tandai manual");
            acts.add(new Runnable() { public void run() { confirmDone(); } });
            labels.add("Hari ini kantor libur");
            acts.add(new Runnable() { public void run() { confirmSkip(); } });
        } else if (s.status != Plan.S_NONE) {
            labels.add(s.status == Plan.S_SKIP ? "Batalkan libur" : "Batalkan tanda sudah diisi");
            acts.add(new Runnable() { public void run() { confirmClear(today); } });
        } else if (s.cuti) {
            labels.add("Aku tetap masuk");
            acts.add(new Runnable() { public void run() {
                Store.setMasuk(MainActivity.this, today, true);
                App.changed(MainActivity.this);
            } });
        } else {
            Toast.makeText(this, "Tidak ada yang perlu dikoreksi hari ini.", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Koreksi status hari ini")
                .setItems(labels.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { acts.get(w).run(); }
                })
                .show();
    }

    // ---------------- dialog ----------------

    private void confirmDone() {
        boolean dariNotifikasi = confirmFromNotif;
        confirmFromNotif = false;
        Terkirim.periksa(this, dariNotifikasi, null);
    }

    private void confirmSkip() {
        final String today = Plan.dateKey(System.currentTimeMillis());
        new AlertDialog.Builder(this)
                .setTitle("Kantor libur hari ini?")
                .setMessage("Pakai hanya kalau kantor benar-benar libur. Kalau izin atau sakit, tetap isi statusnya di Monev.")
                .setPositiveButton("Ya, libur", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Store.setMasuk(MainActivity.this, today, false);   // cuti bersama: cukup kembali ke libur semula
                        if (Plan.needsReminder(Store.config(MainActivity.this), today, Plan.S_NONE))
                            Store.markSkip(MainActivity.this, today, "manual");
                        Notifs.cancelReminder(MainActivity.this);
                        App.changed(MainActivity.this);
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void confirmClear(final String today) {
        boolean libur = Store.status(this, today) == Plan.S_SKIP;
        boolean diingatkan = Plan.needsReminder(Store.config(this), today, Plan.S_NONE);
        new AlertDialog.Builder(this)
                .setTitle(libur ? "Batalkan libur hari ini?" : "Batalkan tanda sudah diisi?")
                .setMessage(diingatkan ? "Pengingat hari ini akan aktif lagi." : "Hari ini tetap libur, jadi tidak ada pengingat.")
                .setPositiveButton(libur ? "Batalkan libur" : "Batalkan tanda", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Store.clearStatus(MainActivity.this, today);
                        App.changed(MainActivity.this);
                    }
                })
                .setNegativeButton("Tidak", null)
                .show();
    }
}
