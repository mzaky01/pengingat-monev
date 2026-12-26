package id.pengingat.monev;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebStorage;
import android.widget.Button;
import android.widget.DatePicker;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import id.pengingat.monev.core.Phase;
import id.pengingat.monev.core.Plan;

import java.util.Locale;

/** Pengaturan: semua perubahan tersimpan otomatis. */
public class SettingsActivity extends android.app.Activity implements App.Listener {
    private LinearLayout root;
    private static final String[] HARI = {"S", "S", "R", "K", "J", "S", "M"};
    private static final String[] HARI_PANJANG = {"Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu"};
    private static final String[] BULAN = {"Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des"};
    private static final String[] SAMPLE = {
            "Contoh: \"Monev hari ini belum diisi, ya.\"",
            "Contoh: \"Jam segini Monev belum diisi. Ayo isi sekarang.\"",
            "Contoh: \"ISI MONEV. Sekarang.\""};

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.NAVY);
        outer.addView(Ui.topBar(this, "Pengaturan"));
        ScrollView sv = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        root.setPadding(p, 0, p, p * 2);
        sv.addView(root);
        outer.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(outer);
        Ui.applyInsets(outer, null);
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        App.listen(this);
        render();
        Kalender.maybe(this, Kalender.SYNC_MS);
    }

    @Override
    protected void onPause() {
        App.unlisten(this);
        super.onPause();
    }

    @Override public void onStateChanged() { if (!isFinishing()) render(); }

    private static String clock(int m) { return Plan.fmtMinute(m).replace(':', '.'); }

    static String niceDate(String d) {
        return Integer.parseInt(d.substring(8)) + " " + BULAN[Integer.parseInt(d.substring(5, 7)) - 1] + " " + d.substring(0, 4);
    }

    private void changed() {
        App.changed(this);
        render();
    }

    private void render() {
        root.removeAllViews();

        // ---- Karakter (hanya tingkat cerewet; nyala-matikan karakter ada di beranda) ----
        final boolean withChar = MeiLin.useChar(this);
        if (withChar) {
        root.addView(Ui.groupTitle(this, "Mei Lin"));
        LinearLayout ml = Ui.panel(this);
        ml.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        ml.addView(Ui.t(this, "Tingkat cerewet", 15, Ui.INK, 700));
        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        seg.setBackground(Ui.round(this, Ui.NAVY, 14, 0));
        int q = Ui.dp(this, 4);
        seg.setPadding(q, q, q, q);
        seg.setLayoutParams(Ui.fill(this, 12));
        int cur = MeiLin.level(this);
        for (int i = 0; i < 3; i++) {
            final int lv = i;
            boolean on = i == cur;
            Button bt = new Button(this);
            bt.setText(MeiLin.LEVEL_NAME[i]);
            bt.setAllCaps(false);
            bt.setTypeface(Ui.font(this, 700));
            bt.setTextSize(14);
            bt.setStateListAnimator(null);
            bt.setTextColor(on ? Ui.AMBER_INK : Ui.SOFT);
            bt.setBackground(Ui.ripple(Ui.round(this, on ? Ui.AMBER : 0x00000000, 10, 0), 0x22FFFFFF));
            bt.setMinHeight(Ui.dp(this, 44));
            bt.setMinimumHeight(Ui.dp(this, 44));
            bt.setContentDescription("Tingkat cerewet " + MeiLin.LEVEL_NAME[i] + (on ? ", dipilih" : ""));
            bt.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { MeiLin.setLevel(SettingsActivity.this, lv); changed(); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f);
            if (i > 0) lp.leftMargin = Ui.dp(this, 4);
            seg.addView(bt, lp);
        }
        ml.addView(seg);
        TextView sample = Ui.t(this, SAMPLE[cur], 14, Ui.SOFT, 500);
        sample.setLayoutParams(Ui.fill(this, 12));
        ml.addView(sample);
        root.addView(ml);
        }

        // ---- pengingat ----
        root.addView(Ui.groupTitle(this, "Pengingat"));
        LinearLayout pg = Ui.panel(this);
        pg.addView(Ui.listRow(this, "Jam biasa mengisi", clock(Store.usualMinute(this)), Ui.AMBER, false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { pickUsual(); }
                }));
        TextView usualNote = Ui.t(this, "Notifikasi pertama muncul jam ini.", 13, Ui.DIM, 500);
        usualNote.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 12));
        pg.addView(usualNote);
        if (Store.usualMinute(this) != Phase.USUAL_DEF) {
            pg.addView(Ui.listRow(this, "Kembalikan bawaan", clock(Phase.USUAL_DEF), Ui.DIM, true,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            Store.resetUsualMinute(SettingsActivity.this);
                            changed();
                        }
                    }));
        }
        if (Store.fromMonev(this, "mh_off")) {
            pg.addView(Ui.listRow(this, "Hari kerja", workdayText(Store.config(this).workdays), Ui.SOFT, false, null));
        } else {
            LinearLayout daysBox = new LinearLayout(this);
            daysBox.setOrientation(LinearLayout.VERTICAL);
            daysBox.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 16));
            daysBox.addView(Ui.t(this, "Hari kerja", 15, Ui.INK, 700));
            LinearLayout days = new LinearLayout(this);
            days.setOrientation(LinearLayout.HORIZONTAL);
            days.setLayoutParams(Ui.fill(this, 12));
            final boolean[] w = Plan.parseWorkdays(Store.get(this, Store.K_WORKDAYS, Store.DEF_WORKDAYS));
            for (int i = 0; i < 7; i++) {
                final int d = i;
                TextView t = Ui.t(this, HARI[i], 14, w[i] ? Ui.AMBER_INK : Ui.SOFT, 800);
                t.setGravity(Gravity.CENTER);
                t.setBackground(Ui.ripple(w[i] ? Ui.oval(this, Ui.AMBER, 0) : Ui.oval(this, 0, 0x40FFFFFF), 0x33FFFFFF));
                t.setContentDescription(HARI_PANJANG[i] + (w[i] ? ", hari kerja" : ", libur"));
                t.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        w[d] = !w[d];
                        StringBuilder sb = new StringBuilder();
                        for (boolean x : w) sb.append(x ? '1' : '0');
                        Store.sp(SettingsActivity.this).edit().putString(Store.K_WORKDAYS, sb.toString()).putLong("cfg_time", System.currentTimeMillis()).commit();
                        changed();
                    }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40));
                lp.weight = 0;
                days.addView(t, lp);
                if (i < 6) days.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
            }
            daysBox.addView(days);
            pg.addView(daysBox);
        }
        root.addView(pg);
        TextView note = Ui.t(this, "Notifikasi kedua 19.30. Alarm mulai 21.00 dan makin rapat menjelang 23.59.",
                13, Ui.DIM, 500);
        note.setLayoutParams(Ui.fill(this, 8));
        note.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        root.addView(note);

        // ---- magang ----
        root.addView(Ui.groupTitle(this, "Magang"));
        LinearLayout mg = Ui.panel(this);
        Plan.Config cfg = Store.config(this);
        mg.addView(dateRow("Mulai", cfg.startDate, Store.fromMonev(this, "mh_start"), Store.K_START));
        mg.addView(dateRow("Selesai", cfg.endDate, Store.fromMonev(this, "mh_end"), Store.K_END));
        mg.addView(Ui.listRow(this, "Hari libur", Store.fromMonev(this, "mh_holidays") ? "lihat daftar" : "belum terbaca", Ui.SOFT, false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { startActivity(new Intent(SettingsActivity.this, HolidaysActivity.class)); }
                }));
        root.addView(mg);
        TextView src = Ui.t(this, source(this), 13, Ui.DIM, 500);
        src.setLayoutParams(Ui.fill(this, 8));
        src.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        root.addView(src);

        // ---- lanjutan ----
        root.addView(Ui.groupTitle(this, "Alarm"));
        LinearLayout lj = Ui.panel(this);
        lj.addView(Ui.listRow(this, "Lama bunyi alarm", Store.ringMinutes(this) + " menit", Ui.SOFT, true,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { pickRing(); }
                }));
        lj.addView(Ui.listRow(this, "Alarm dan notifikasi", null, 0, true, new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(SettingsActivity.this, CekActivity.class)); }
        }));
        root.addView(lj);

        // ---- akun Monev ----
        root.addView(Ui.groupTitle(this, "Akun Monev"));
        LinearLayout ak = Ui.panel(this);
        ak.addView(Ui.listRow(this, "Ingatkan login saat sesi habis", Store.loginNudge(this) ? "Nyala" : "Mati",
                Store.loginNudge(this) ? Ui.MINT : Ui.DIM, true, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Store.sp(SettingsActivity.this).edit().putBoolean("login_nudge", !Store.loginNudge(SettingsActivity.this)).apply();
                        render();
                    }
                }));
        ak.addView(Ui.listRow(this, "Sinkron dengan Monev", Store.token(this) == null ? "perlu login" : "sekarang", Ui.DIM, true,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { syncNow(); }
                }));
        View forgetRow = Ui.listRow(this, "Lupakan sesi Monev", null, 0, false, new View.OnClickListener() {
            @Override public void onClick(View v) { forget(); }
        });
        if (forgetRow instanceof ViewGroup && ((ViewGroup) forgetRow).getChildCount() > 0
                && ((ViewGroup) forgetRow).getChildAt(0) instanceof TextView) {
            ((TextView) ((ViewGroup) forgetRow).getChildAt(0)).setTextColor(Ui.DANGER);
        }
        ak.addView(forgetRow);
        root.addView(ak);
        TextView nudgeNote = Ui.t(this, "Saat sesi habis, notifikasi pertama dan kedua mengajak login.", 12, Ui.DIM, 500);
        nudgeNote.setLayoutParams(Ui.fill(this, 8));
        root.addView(nudgeNote);

        // ---- tentang ----
        root.addView(Ui.groupTitle(this, "Bantuan"));
        LinearLayout tg = Ui.panel(this);
        tg.addView(Ui.listRow(this, "Privasi & keamanan", null, 0, true, new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(SettingsActivity.this, PrivacyActivity.class)); }
        }));
        tg.addView(Ui.listRow(this, "Tanya jawab", null, 0, true, new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(SettingsActivity.this, FaqActivity.class)); }
        }));
        tg.addView(Ui.listRow(this, "Tentang aplikasi", "versi " + AboutActivity.version(this), Ui.DIM, false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { startActivity(new Intent(SettingsActivity.this, AboutActivity.class)); }
                }));
        root.addView(tg);
    }

    // ---------------- pemilih ----------------

    private void pickUsual() {
        int m = Store.usualMinute(this);
        new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() {
            @Override public void onTimeSet(TimePicker v, int h, int min) {
                int t = h * 60 + min;
                if (t < Phase.USUAL_MIN || t > Phase.USUAL_MAX) {
                    Toast.makeText(SettingsActivity.this, "Pilih antara 11.00 dan 20.30.", Toast.LENGTH_LONG).show();
                }
                Store.setUsualMinute(SettingsActivity.this, t);
                changed();
            }
        }, m / 60, m % 60, true).show();
    }

    /** Tanggal dari MagangHub hanya ditampilkan; baru bisa diisi sendiri kalau MagangHub tidak memberikannya. */
    private View dateRow(String label, String date, boolean fromMonev, final String key) {
        return Ui.listRow(this, label, date != null ? niceDate(date) : "pilih tanggal", Ui.SOFT, true, fromMonev ? null
                : new View.OnClickListener() {
                    @Override public void onClick(View v) { pickDate(key); }
                });
    }

    private void pickDate(final String key) {
        String d = Store.get(this, key, null);
        if (!Plan.isDate(d)) d = Plan.dateKey(System.currentTimeMillis());
        new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() {
            @Override public void onDateSet(DatePicker v, int y, int mo, int day) {
                String nd = String.format(Locale.US, "%04d-%02d-%02d", y, mo + 1, day);
                Plan.Config cfg = Store.config(SettingsActivity.this);
                String st = Store.K_START.equals(key) ? nd : cfg.startDate;
                String en = Store.K_END.equals(key) ? nd : cfg.endDate;
                if (st != null && en != null && st.compareTo(en) >= 0) {
                    Toast.makeText(SettingsActivity.this, "Tanggal mulai harus sebelum tanggal selesai.", Toast.LENGTH_LONG).show();
                    return;
                }
                Store.sp(SettingsActivity.this).edit().putString(key, nd).putLong("cfg_time", System.currentTimeMillis()).commit();
                changed();
            }
        }, Integer.parseInt(d.substring(0, 4)), Integer.parseInt(d.substring(5, 7)) - 1, Integer.parseInt(d.substring(8))).show();
    }

    /** "Senin, Selasa, Rabu" atau "Senin sampai Jumat" bila berurutan. */
    private static String workdayText(boolean[] w) {
        int first = -1, last = -1, n = 0;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 7; i++) {
            if (!w[i]) continue;
            if (first < 0) first = i;
            last = i;
            n++;
            b.append(b.length() > 0 ? ", " : "").append(HARI_PANJANG[i]);
        }
        return n > 2 && last - first == n - 1 ? HARI_PANJANG[first] + " sampai " + HARI_PANJANG[last] : b.toString();
    }

    /** Asal data masa magang dan libur, dan kapan terakhir berhasil dibaca. */
    static String source(android.content.Context c) {
        long t = Store.sp(c).getLong("mh_time", 0);
        if (t > 0) {
            return "Dibaca dari MagangHub, terakhir " + Plan.shortDate(Plan.dateKey(t)) + " jam " + Plan.fmtClock(t).replace(':', '.') + "."
                    + (Store.sessionExpired(c) ? " Sesi habis, login lagi supaya tetap terbaru." : "");
        }
        return Store.token(c) == null ? "Login Monev supaya tanggal magang dan hari libur terisi sendiri dari MagangHub."
                : "Data MagangHub belum terbaca. Dicoba lagi otomatis.";
    }

    private void pickRing() {
        final String[] items = new String[10];
        for (int i = 0; i < 10; i++) items[i] = (i + 1) + " menit";
        new AlertDialog.Builder(this).setTitle("Lama bunyi alarm")
                .setSingleChoiceItems(items, Store.ringMinutes(this) - 1, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Store.sp(SettingsActivity.this).edit().putInt(Store.K_RINGMIN, w + 1).commit();
                        d.dismiss();
                        changed();
                    }
                }).show();
    }

    private void syncNow() {
        if (Store.token(this) == null) {
            Toast.makeText(this, "Login Monev dulu lewat tombol Isi Monev di beranda.", Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, "Mencocokkan dengan Monev…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override public void run() {
                Kalender.sync(SettingsActivity.this);
                final int n = Sync.run(SettingsActivity.this);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        Toast.makeText(SettingsActivity.this, n < 0 ? "Gagal mencocokkan. Coba login Monev lagi."
                                : (n == 0 ? "Riwayat sudah cocok." : n + " hari ditambahkan dari Monev."), Toast.LENGTH_LONG).show();
                        render();
                    }
                });
            }
        }, "pm-sync-now").start();
    }

    private void forget() {
        new AlertDialog.Builder(this)
                .setTitle("Lupakan sesi Monev?")
                .setMessage("Aplikasi keluar dari akun Monev dan berhenti mengecek status otomatis sampai kamu login lagi.")
                .setPositiveButton("Lupakan", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Store.forgetSession(SettingsActivity.this);
                        try {
                            CookieManager.getInstance().removeAllCookies(null);
                            CookieManager.getInstance().flush();
                            WebStorage.getInstance().deleteAllData();
                        } catch (Throwable ignored) { }
                        Toast.makeText(SettingsActivity.this, "Sesi dihapus.", Toast.LENGTH_SHORT).show();
                        changed();
                    }
                })
                .setNegativeButton("Batal", null).show();
    }
}
