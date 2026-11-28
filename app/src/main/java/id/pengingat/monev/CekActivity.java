package id.pengingat.monev;

import id.pengingat.monev.core.Plan;
import android.Manifest;
import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import id.pengingat.monev.core.TestAlarm;

/** Alarm dan notifikasi: izin dan pengaturan HP yang bisa membuat pengingat gagal. */
public class CekActivity extends Activity implements App.Listener {
    interface Fix { void run(Activity a); }

    static final class Issue {
        final String text, button;
        final Fix fix;
        final boolean login;   // urusan login Monev, bukan izin HP
        Issue(String text, String button, Fix fix) { this(text, button, fix, false); }
        Issue(String text, String button, Fix fix, boolean login) {
            this.text = text; this.button = button; this.fix = fix; this.login = login;
        }
    }

    private LinearLayout root;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.NAVY);
        LinearLayout top = Ui.topBar(this, "Alarm dan notifikasi");
        outer.addView(top);
        ScrollView sv = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        root.setPadding(p, Ui.dp(this, 4), p, p * 2);
        sv.addView(root);
        outer.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(outer);
        Ui.applyInsets(outer, null);
    }

    @Override protected void onResume() { super.onResume(); App.listen(this); render(); }

    @Override protected void onPause() { App.unlisten(this); App.MAIN.removeCallbacks(refresh); App.MAIN.removeCallbacks(countdownTick); super.onPause(); }

    private final Runnable refresh = new Runnable() {
        @Override public void run() { if (!isFinishing()) render(); }
    };

    @Override public void onStateChanged() { if (!isFinishing()) render(); }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) { render(); }

    private void render() {
        root.removeAllViews();
        updateFailures();
        List<Issue> list = issues(this);
        int todo = unconfirmedRows() + (testValid() ? 0 : 1);
        TextView head = Ui.t(this, !list.isEmpty() ? list.size() + " hal perlu dibereskan."
                : todo > 0 ? todo + " hal perlu dicek" : "Siap. Semua sudah dicek.", 16, Ui.INK, 700);
        head.setLayoutParams(Ui.fill(this, 8));
        root.addView(head);
        addBrandGuide();
        for (final Issue is : list) {
            LinearLayout card = Ui.panel(this);
            card.setLayoutParams(Ui.fill(this, 12));
            card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 8));
            card.addView(Ui.t(this, is.text, 15, Ui.SOFT, 500));
            Button bt = Ui.ghost(this, is.button, Ui.AMBER, new View.OnClickListener() {
                @Override public void onClick(View v) { is.fix.run(CekActivity.this); render(); }
            });
            bt.setLayoutParams(Ui.wrap(this, 4));
            card.addView(bt);
            root.addView(card);
        }
        addRecentLock(id.pengingat.monev.core.Missed.latest(Store.config(this), System.currentTimeMillis(), Store.ticks(this),
                Store.tickSince(this), Store.lookup(this)) > 0);
        addTest();
        long ok = Store.sp(this).getLong("chk_ok", 0);
        String okTxt = ok > 0 ? "Terakhir berhasil cek: " + (Plan.dateKey(ok).equals(Plan.dateKey(System.currentTimeMillis())) ? "jam " : Plan.shortDate(Plan.dateKey(ok)) + " jam ")
                + Plan.fmtClock(ok).replace(':', '.') : "Belum pernah berhasil cek status Monev";
        TextView s = Ui.t(this, Store.sessionSummary(this) + "\n" + okTxt, 13, Ui.DIM, 500);
        s.setLayoutParams(Ui.fill(this, 18));
        root.addView(s);
    }

    /** Nama merek yang dikenali, atau null (HP yang jarang mematikan aplikasi latar). */
    static String brandKey() {
        String b = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.toLowerCase(Locale.ROOT);
        if (b.contains("xiaomi") || b.contains("redmi") || b.contains("poco")) return "xiaomi";
        if (b.contains("samsung")) return "samsung";
        if (b.contains("oppo") || b.contains("realme") || b.contains("oneplus")) return "oppo";
        if (b.contains("vivo") || b.contains("iqoo")) return "vivo";
        if (b.contains("infinix") || b.contains("tecno") || b.contains("itel") || b.contains("transsion")) return "transsion";
        if (b.contains("huawei") || b.contains("honor") || b.contains("asus") || b.contains("lenovo")
                || b.contains("meizu") || b.contains("nokia") || b.contains("hmd")) return "lain";
        return null;
    }

    /** Satu baris izin per merek: teks, dan urutan tujuan yang dicoba (yang pertama terbuka dipakai). */
    static final class Row {
        final String id, text;
        final Intent[] go;
        Row(String id, String text, Intent... go) { this.id = id; this.text = text; this.go = go; }
    }

    private static Intent comp(String pkg, String cls) { return new Intent().setComponent(new ComponentName(pkg, cls)); }

    private static Intent appInfo(String pk) {
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pk));
    }

    private static Intent hibernation(String pk) {
        return new Intent("android.intent.action.AUTO_REVOKE_PERMISSIONS", Uri.parse("package:" + pk));
    }

    static List<Row> rows(Context ctx, String key) {
        List<Row> r = new ArrayList<Row>();
        String pk = ctx.getPackageName();
        String sleepT = "Matikan \"Jeda aktivitas aplikasi jika tidak digunakan\".";
        if ("xiaomi".equals(key)) {
            r.add(new Row("auto", "Nyalakan Autostart untuk aplikasi ini.",
                    comp("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
                    new Intent("miui.intent.action.APP_PERM_EDITOR").setPackage("com.miui.securitycenter").putExtra("extra_pkgname", pk), appInfo(pk)));
            r.add(new Row("sleep", "Matikan \"Jeda aktivitas apl jika tidak digunakan\".", hibernation(pk), appInfo(pk)));
            r.add(new Row("batt", "Atur baterai ke \"Tidak ada pembatasan\".", appInfo(pk)));
        } else if ("samsung".equals(key)) {
            r.add(new Row("auto", "Masukkan ke \"Aplikasi yang tidak pernah tidur\".",
                    new Intent("com.samsung.android.sm.ACTION_OPEN_CHECKABLE_LISTACTIVITY").setPackage("com.samsung.android.lool").putExtra("activity_type", 2), appInfo(pk)));
            r.add(new Row("sleep", "Matikan \"Hapus izin jika aplikasi tidak digunakan\".", hibernation(pk), appInfo(pk)));
            r.add(new Row("batt", "Atur baterai ke \"Tidak dibatasi\".", appInfo(pk)));
        } else if ("oppo".equals(key)) {
            r.add(new Row("auto", "Izinkan \"Mulai otomatis\" dan \"Aktivitas latar\".",
                    comp("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
                    comp("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
                    comp("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"), appInfo(pk)));
            r.add(new Row("freeze", "Kalau ada \"Pembekuan cepat\", keluarkan aplikasi ini.", appInfo(pk)));
        } else if ("vivo".equals(key)) {
            r.add(new Row("auto", "Nyalakan Autostart.",
                    comp("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
                    comp("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"), appInfo(pk)));
            r.add(new Row("batt", "Aktifkan \"Konsumsi daya latar tinggi\".", appInfo(pk)));
        } else if ("transsion".equals(key)) {
            r.add(new Row("auto", "Di Phone Master, izinkan Auto-start.",
                    comp("com.transsion.phonemaster", "com.cyin.himgr.autostart.AutoStartActivity"), appInfo(pk)));
            r.add(new Row("batt", "Matikan \"Manajemen penghemat daya\" untuk aplikasi ini.", appInfo(pk)));
        } else {
            r.add(new Row("sleep", sleepT, hibernation(pk), appInfo(pk)));
            r.add(new Row("batt", "Atur baterai ke \"Tidak dibatasi\".", appInfo(pk)));
        }
        return r;
    }

    static int pendingRows(Context c) {
        int n = 0;
        String key = String.valueOf(brandKey());
        for (Row r : rows(c, key)) if (!Store.flag(c, "oem_" + key + "_" + r.id, false)) n++;
        return n;
    }

    private int unconfirmedRows() { return pendingRows(this); }

    /** Uji dianggap sah: lulus, belum lewat 30 hari, dan HP/aplikasi belum diperbarui sejak itu. */
    private boolean testValid() {
        if (testResult() != TestAlarm.RANG) return false;
        return testEnv().equals(Store.get(this, "test_env", ""));
    }

    private int testResult() {
        android.content.SharedPreferences sp = Store.sp(this);
        return TestAlarm.result(sp.getLong("test_at", 0), sp.getLong("test_rang", 0), System.currentTimeMillis(),
                sp.getInt("test_pid", 0), sp.getInt("test_rang_pid", -1));
    }

    private String testEnv() { return Build.FINGERPRINT + "/" + versionCode(); }

    private long versionCode() {
        try {
            android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return android.os.Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
        } catch (Exception e) { return 0; }
    }

    /** Tombol kecil untuk baris sejajar: lebar sesuai teks, tinggi tetap 44 dp. */
    private Button smallBtn(String label, int color, View.OnClickListener l) {
        Button b = Ui.ghost(this, label, color, l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 44));
        lp.setMarginEnd(Ui.dp(this, 8));
        b.setLayoutParams(lp);
        b.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
        b.setMinWidth(0);
        b.setMinimumHeight(0);
        b.setMinHeight(0);
        return b;
    }

    private boolean showRows;

    private void addBrandGuide() {
        final String key = String.valueOf(brandKey());
        LinearLayout card = Ui.panel(this);
        card.setLayoutParams(Ui.fill(this, 18));
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 8));
        card.addView(Ui.t(this, "Izin HP-mu", 15, Ui.INK, 800));
        if (!showRows && unconfirmedRows() == 0 && testValid()) {
            TextView ok = Ui.t(this, "Sudah diuji, alarm bunyi.", 14, Ui.MINT, 500);
            ok.setLayoutParams(Ui.fill(this, 8));
            card.addView(ok);
            LinearLayout one = new LinearLayout(this);
            one.addView(smallBtn("Lihat", Ui.SOFT, new View.OnClickListener() {
                @Override public void onClick(View v) { showRows = true; render(); }
            }));
            card.addView(one);
            root.addView(card);
            return;
        }
        for (final Row r : rows(this, key)) {
            final String fk = "oem_" + key + "_" + r.id;
            final boolean ok = Store.flag(this, fk, false);
            TextView x = Ui.t(this, r.text, 14, ok ? Ui.MINT : Ui.SOFT, 500);
            x.setLayoutParams(Ui.fill(this, 10));
            card.addView(x);
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setLayoutParams(Ui.fill(this, 6));
            line.addView(smallBtn("Buka", Ui.AMBER, new View.OnClickListener() {
                @Override public void onClick(View v) { openFirst(CekActivity.this, r.go); }
            }));
            line.addView(smallBtn(ok ? "Belum" : "Sudah kuatur", Ui.SOFT, new View.OnClickListener() {
                @Override public void onClick(View v) { Store.sp(CekActivity.this).edit().putBoolean(fk, !ok).apply(); render(); }
            }));
            card.addView(line);
        }
        TextView note = Ui.t(this, "Nama menu bisa beda. Cari lewat kolom cari di Pengaturan.", 12, Ui.DIM, 500);
        note.setLayoutParams(Ui.fill(this, 8));
        card.addView(note);
        root.addView(card);
    }

    /** Saran kunci Recent: hanya setelah uji gagal dua kali atau ada alarm yang benar-benar terlewat, dan setelah izin beres. */
    private void addRecentLock(boolean missedAny) {
        int fails = failCount();
        if (!TestAlarm.showRecent(fails, missedAny)) return;
        // Setelah dua uji gagal kartu ini tampil apa adanya. Hanya karena alarm terlewat, izin dulu: kalau masih ada yang belum dikonfirmasi, izin yang dibahas.
        if (fails < 2 && unconfirmedRows() > 0) return;
        LinearLayout card = Ui.panel(this);
        card.setLayoutParams(Ui.fill(this, 12));
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        card.addView(Ui.t(this, "Kunci aplikasi ini di Recent supaya tidak tertutup saat kamu bersihkan Recent. "
                + "Tahan kartunya, ketuk gembok.", 14, Ui.SOFT, 500));
        root.addView(card);
    }

    /** Perbarui hitungan uji gagal sebelum layar digambar. Gagal pertama membuka lagi semua baris izin untuk diperiksa ulang. */
    private void updateFailures() {
        android.content.SharedPreferences sp = Store.sp(this);
        int old = sp.getInt("test_fails", 0);
        long testAt = sp.getLong("test_at", 0);
        boolean sameEnv = testEnv().equals(Store.get(this, "test_env", ""));
        int n = TestAlarm.failsAfter(old, sp.getLong("test_fail_at", 0), testAt, testResult(), sameEnv, testValid());
        if (n == old) return;
        android.content.SharedPreferences.Editor ed = sp.edit().putInt("test_fails", n);
        if (n > old) {
            ed.putLong("test_fail_at", testAt);
            if (old == 0) {
                String key = String.valueOf(brandKey());
                for (Row row : rows(this, key)) ed.putBoolean("oem_" + key + "_" + row.id, false);
            }
        }
        ed.apply();
    }

    private int failCount() { return Store.sp(this).getInt("test_fails", 0); }

    private TextView countdownView;

    private static String countdownText(long leftMs) {
        if (leftMs <= 0) return "Menunggu bunyi...";
        long sec = (leftMs + 999) / 1000;
        return (sec / 60) + ":" + (sec % 60 < 10 ? "0" : "") + (sec % 60);
    }

    /** Hanya angka hitung mundur yang diperbarui tiap detik; layar digambar ulang sekali saat waktunya habis. */
    private final Runnable countdownTick = new Runnable() {
        @Override public void run() {
            if (isFinishing()) return;
            long left = Store.sp(CekActivity.this).getLong("test_at", 0) - System.currentTimeMillis();
            if (left > 0 && countdownView != null) {
                countdownView.setText(countdownText(left));
                App.MAIN.postDelayed(this, 1000);
            } else {
                render();
            }
        }
    };

    private void addTest() {
        final int r = testResult();
        final int fails = failCount();
        LinearLayout card = Ui.panel(this);
        card.setLayoutParams(Ui.fill(this, 12));
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 8));
        card.addView(Ui.t(this, "Uji alarm", 15, Ui.INK, 800));
        String msg = null;
        int color = Ui.SOFT;
        if (r == TestAlarm.WAITING) {
            long left = Store.sp(this).getLong("test_at", 0) - System.currentTimeMillis();
            countdownView = Ui.t(this, countdownText(left), left > 0 ? 40 : 18, Ui.AMBER, 800);
            countdownView.setLayoutParams(Ui.fill(this, 6));
            card.addView(countdownView);
            card.addView(Ui.t(this, "1. Tekan tombol Recent\n2. Geser aplikasi ini sampai tertutup\n3. Kunci layar HP, lalu tunggu bunyi", 14, Ui.SOFT, 500));
            App.MAIN.removeCallbacks(countdownTick);
            App.MAIN.postDelayed(countdownTick, left > 0 ? 1000 : 5000);
        } else if (r == TestAlarm.RANG) {
            msg = "Alarm tetap bunyi setelah Recent dibersihkan.\nUji ini hanya membuktikan alarm tahan saat Recent dibersihkan. Biarkan izin di atas tetap aktif.";
            color = Ui.MINT;
            if (!testValid()) msg = "Uji lama sudah tidak berlaku (HP atau aplikasi diperbarui). Uji lagi.";
        } else if (r == TestAlarm.SAME_PROCESS) {
            msg = "Alarm tes bunyi, tapi aplikasi belum sempat tertutup, jadi belum terbukti. Ulangi: tekan uji, bersihkan Recent, lalu kunci layar.";
            color = Ui.AMBER;
        } else if (r == TestAlarm.FAILED) {
            msg = fails <= 1 ? "Alarm tes tidak bunyi. Cek lagi izin di atas satu per satu, lalu uji lagi."
                    : fails == 2 ? "Alarm tes masih tidak bunyi. Coba kunci aplikasi di Recent (lihat kartu di atas), lalu uji lagi."
                    : "Alarm tes masih tidak bunyi.";
            color = Ui.DANGER;
        } else {
            msg = "Alarm tes bunyi " + TestAlarm.TEST_SECONDS + " detik setelah ditekan. Bersihkan Recent seperti biasa, lalu kunci layar.";
        }
        if (msg != null) {
            TextView m = Ui.t(this, msg, 14, color, 500);
            m.setLayoutParams(Ui.fill(this, 8));
            card.addView(m);
        }
        if (r == TestAlarm.WAITING) {
            Button stop = smallBtn("Batalkan uji", Ui.SOFT, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Scheduler.cancelTest(CekActivity.this);
                    Store.sp(CekActivity.this).edit().remove("test_at").remove("test_rang").remove("test_rang_pid").apply();
                    render();
                }
            });
            LinearLayout one = new LinearLayout(this);
            one.addView(stop);
            card.addView(one);
        } else {
            Button go = Ui.ghost(this, r == TestAlarm.NONE ? "Mulai uji" : "Uji lagi", Ui.AMBER, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    long at = System.currentTimeMillis() + TestAlarm.TEST_SECONDS * 1000L;
                    Store.sp(CekActivity.this).edit().putLong("test_at", at).remove("test_rang").remove("test_rang_pid")
                            .putInt("test_pid", android.os.Process.myPid()).putString("test_env", testEnv()).apply();
                    Scheduler.scheduleTest(CekActivity.this, TestAlarm.TEST_SECONDS);
                    render();
                }
            });
            go.setLayoutParams(Ui.wrap(this, 4));
            card.addView(go);
        }
        root.addView(card);
        if (r == TestAlarm.FAILED && TestAlarm.showReport(fails)) {
            LinearLayout rep = Ui.panel(this);
            rep.setLayoutParams(Ui.fill(this, 12));
            rep.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 8));
            rep.addView(Ui.t(this, "Masih gagal? Kirim info masalah ke pembuat, biar bisa dicek bareng.", 14, Ui.SOFT, 500));
            LinearLayout one = new LinearLayout(this);
            one.addView(smallBtn("Kirim info masalah", Ui.AMBER, new View.OnClickListener() {
                @Override public void onClick(View v) { AboutActivity.sendProblem(CekActivity.this); }
            }));
            rep.addView(one);
            root.addView(rep);
        }
    }

    /** Buka tujuan pertama yang ada; kalau semua gagal, info aplikasi; terakhir pesan singkat. */
    static void openFirst(Activity a, Intent... list) {
        for (Intent i : list) {
            try { a.startActivity(i); return; } catch (RuntimeException ignored) { }
        }
        try {
            a.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.getPackageName())));
        } catch (RuntimeException e) {
            Toast.makeText(a, "Pengaturan ini tidak tersedia di HP ini.", Toast.LENGTH_SHORT).show();
        }
    }

    static List<Issue> issues(final Activity c) {
        List<Issue> out = new ArrayList<Issue>();
        final String pkg = c.getPackageName();
        final long now0 = System.currentTimeMillis();
        final long missed = id.pengingat.monev.core.Missed.latest(Store.config(c), now0, Store.ticks(c), Store.tickSince(c), Store.lookup(c));
        if (missed > 0 && missed > Store.sp(c).getLong("missed_seen", 0)) {
            out.add(new Issue(id.pengingat.monev.core.Missed.label(missed, now0)
                    + " Ikuti petunjuk untuk HP-mu, lalu uji alarm.", "Sudah kulihat", new Fix() {
                public void run(Activity a) { Store.sp(a).edit().putLong("missed_seen", missed).apply(); }
            }));
        }
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        boolean notifOff = nm != null && !nm.areNotificationsEnabled();
        if (notifOff) {
            out.add(new Issue("Notifikasi aplikasi ini mati, jadi pengingat dan alarm tidak muncul.", "Nyalakan", new Fix() {
                public void run(Activity a) {
                    if (Build.VERSION.SDK_INT >= 33 && a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            && a.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                        a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
                    } else {
                        openFirst(a, new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg));
                    }
                }
            }));
        } else if (nm != null) {
            NotificationChannel ch = nm.getNotificationChannel(Notifs.CH_ALARM);
            if (ch != null && ch.getImportance() < NotificationManager.IMPORTANCE_HIGH) {
                out.add(new Issue("Kanal \"Alarm Monev\" dipelankan, alarm bisa tidak muncul layar penuh.", "Atur kanal", new Fix() {
                    public void run(Activity a) {
                        openFirst(a, new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, pkg).putExtra(Settings.EXTRA_CHANNEL_ID, Notifs.CH_ALARM));
                    }
                }));
            }
        }
        if (!Scheduler.canExact(c)) {
            out.add(new Issue("Izin \"Alarm & pengingat\" belum aktif, jam pengingat bisa molor.", "Izinkan", new Fix() {
                public void run(Activity a) { openFirst(a, new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + pkg))); }
            }));
        }
        if (Build.VERSION.SDK_INT >= 34 && nm != null && !nm.canUseFullScreenIntent()) {
            out.add(new Issue("Izin layar penuh mati, alarm hanya muncul sebagai notifikasi kecil.", "Izinkan", new Fix() {
                public void run(Activity a) { openFirst(a, new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + pkg))); }
            }));
        }
        try {
            android.app.ActivityManager am = c.getSystemService(android.app.ActivityManager.class);
            if (Build.VERSION.SDK_INT >= 28 && am != null && am.isBackgroundRestricted()) {
                out.add(new Issue("Aplikasi ini dibatasi di latar. Alarm tidak akan jalan sampai batasannya dicabut.", "Buka info aplikasi", new Fix() {
                    public void run(Activity a) { openFirst(a, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg))); }
                }));
            }
            android.app.usage.UsageStatsManager um = Build.VERSION.SDK_INT >= 28
                    ? (android.app.usage.UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE) : null;
            if (um != null && um.getAppStandbyBucket() >= 45) { // 45 = RESTRICTED
                out.add(new Issue("HP membatasi aplikasi ini di latar, alarm bisa terlambat. Buka aplikasi ini tiap hari.", "Buka info aplikasi", new Fix() {
                    public void run(Activity a) { openFirst(a, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg))); }
                }));
            }
        } catch (RuntimeException ignored) { }
        PowerManager pm = c.getSystemService(PowerManager.class);
        if (pm != null && !pm.isIgnoringBatteryOptimizations(pkg)) {
            out.add(new Issue("Penghemat baterai bisa menahan alarm. Izinkan aplikasi berjalan di latar.", "Izinkan", new Fix() {
                public void run(Activity a) { openFirst(a, new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + pkg))); }
            }));
        }
        if (Store.token(c) == null) {
            String why = Store.sp(c).getLong("keystore_fail", 0) > 0 || Store.sp(c).contains("tok2")
                    ? "HP gagal menyimpan sesi dengan aman, jadi cek otomatis mati. Coba login Monev lagi."
                    : "Cek status otomatis belum aktif. Buka Monev lewat aplikasi ini dan login sekali.";
            out.add(new Issue(why, "Buka Monev", new Fix() {
                public void run(Activity a) { openFirst(a, new Intent(a, MonevActivity.class)); }
            }, true));
        } else if ("expired".equals(Store.get(c, "tokstate", null))) {
            out.add(new Issue("Sesi Monev di aplikasi habis. Login lagi supaya cek otomatis jalan.", "Login lagi", new Fix() {
                public void run(Activity a) { openFirst(a, new Intent(a, MonevActivity.class)); }
            }, true));
        }
        return out;
    }
}
