package id.pengingat.monev;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import id.pengingat.monev.core.Plan;

import java.util.Locale;

/** Riwayat: rantai hari beruntun dan kalender bulanan bertanda sakura. */
public class RiwayatActivity extends Activity implements App.Listener {
    private static final String[] BULAN = {"Januari", "Februari", "Maret", "April", "Mei", "Juni", "Juli",
            "Agustus", "September", "Oktober", "November", "Desember"};
    private static final String[] HARI = {"Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min"};

    private LinearLayout root;
    private int monthShift;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.NAVY);
        outer.addView(Ui.topBar(this, "Riwayat"));
        ScrollView sv = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        root.setPadding(p, Ui.dp(this, 4), p, p * 2);
        sv.addView(root);
        outer.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(outer);
        Ui.applyInsets(outer, null);
    }

    @Override protected void onResume() { super.onResume(); App.listen(this); render(); Sync.maybe(this, 30 * 60000L); }

    @Override protected void onPause() { App.unlisten(this); super.onPause(); }

    @Override public void onStateChanged() { if (!isFinishing()) render(); }

    private static String monthKey(String today, int shift) {
        int y = Integer.parseInt(today.substring(0, 4)), m = Integer.parseInt(today.substring(5, 7)) - 1 + shift;
        y += Math.floorDiv(m, 12);
        m = Math.floorMod(m, 12);
        return String.format(Locale.US, "%04d-%02d-01", y, m + 1);
    }

    private void render() {
        root.removeAllViews();
        final long now = System.currentTimeMillis();
        final String today = Plan.dateKey(now);
        final String install = Sync.trackedFrom(this, today);
        Plan.Config cfg = Store.config(this);
        String first = monthKey(today, monthShift);
        String month = first.substring(0, 7);

        // ---- hitung bulan ----
        int done = 0, eligible = 0, missed = 0;
        for (String d = first; d.startsWith(month); d = Plan.addDays(d, 1)) {
            if (d.compareTo(today) > 0 || d.compareTo(install) < 0) continue;
            int st = Store.status(this, d), k = cfg.kind(d);
            if (st == Plan.S_DONE) { done++; eligible++; continue; }
            if (st == Plan.S_SKIP || k != Plan.K_WORK) continue;
            if (d.equals(today)) continue;
            eligible++;
            missed++;
        }

        // ---- ringkasan satu baris ----
        int streak = DayState.streak(this, now);
        String sum = (streak > 0 ? streak + " hari beruntun · " : "") + done + " dari " + eligible + " hari terisi";
        TextView st = Ui.t(this, sum, 15, Ui.SOFT, 700);
        st.setLayoutParams(Ui.fill(this, 6));
        root.addView(st);

        // ---- kalender ----
        LinearLayout cal = Ui.panel(this);
        cal.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 16));
        cal.setLayoutParams(Ui.fill(this, 14));
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        ImageView prev = Ui.iconButton(this, R.drawable.ic_back, "Bulan sebelumnya", false, new View.OnClickListener() {
            @Override public void onClick(View v) { monthShift--; render(); }
        });
        prev.setBackground(Ui.ripple(null, 0x22FFFFFF));
        ((LinearLayout.LayoutParams) prev.getLayoutParams()).leftMargin = 0;
        nav.addView(prev);
        TextView mt = Ui.t(this, BULAN[Integer.parseInt(month.substring(5)) - 1] + " " + month.substring(0, 4), 16, Ui.INK, 700);
        mt.setGravity(Gravity.CENTER);
        nav.addView(mt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView next = Ui.iconButton(this, R.drawable.ic_next, "Bulan berikutnya", false, new View.OnClickListener() {
            @Override public void onClick(View v) { if (monthShift < 0) { monthShift++; render(); } }
        });
        next.setBackground(Ui.ripple(null, 0x22FFFFFF));
        next.setAlpha(monthShift < 0 ? 1f : 0.3f);
        nav.addView(next);
        cal.addView(nav);

        LinearLayout head = week();
        for (String h : HARI) {
            TextView t = Ui.t(this, h, 12, Ui.DIM, 700);
            t.setGravity(Gravity.CENTER);
            head.addView(t, cell(0));
        }
        head.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        cal.addView(head);

        LinearLayout wk = week();
        int lead = Plan.dow(first);
        for (int i = 0; i < lead; i++) wk.addView(new View(this), cell(Ui.dp(this, 46)));
        int col = lead;
        for (String d = first; d.startsWith(month); d = Plan.addDays(d, 1)) {
            wk.addView(day(d, today, install, cfg), cell(Ui.dp(this, 46)));
            if (++col == 7) {
                cal.addView(wk);
                wk = week();
                col = 0;
            }
        }
        if (col > 0) {
            for (; col < 7; col++) wk.addView(new View(this), cell(Ui.dp(this, 46)));
            cal.addView(wk);
        }

        LinearLayout legend = new LinearLayout(this);
        legend.setOrientation(LinearLayout.HORIZONTAL);
        legend.setPadding(Ui.dp(this, 4), Ui.dp(this, 12), 0, 0);
        legend.addView(legendItem(Ui.SAKURA, 0, "Terisi"));
        legend.addView(legendItem(0xFF6E6A80, 0, "Terlewat"));
        legend.addView(legendItem(0, Ui.AMBER, "Hari ini"));
        cal.addView(legend);
        root.addView(cal);

    }

    private LinearLayout week() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        return r;
    }

    private LinearLayout.LayoutParams cell(int h) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, h == 0 ? ViewGroup.LayoutParams.WRAP_CONTENT : h, 1f);
        int m = Ui.dp(this, 2);
        lp.setMargins(m, m, m, m);
        return lp;
    }

    private View day(final String d, String today, String install, Plan.Config cfg) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        int st = Store.status(this, d), k = cfg.kind(d);
        boolean past = d.compareTo(today) < 0, tracked = d.compareTo(install) >= 0;
        boolean work = k == Plan.K_WORK;
        TextView n = Ui.t(this, String.valueOf(Integer.parseInt(d.substring(8))), 13,
                Ui.DIM, d.equals(today) ? 800 : 700);
        n.setGravity(Gravity.CENTER);
        String desc = Plan.longDate(d);
        if (st == Plan.S_DONE) {
            ImageView s = new ImageView(this);
            s.setImageResource(R.drawable.ic_sakura);
            c.addView(s, new LinearLayout.LayoutParams(Ui.dp(this, 13), Ui.dp(this, 13)));
            c.setBackground(Ui.round(this, 0x24F2A7C3, 12, 0));
            n.setTextColor(Ui.INK);
            desc += ", terisi";
        } else if (st == Plan.S_SKIP || !work) {
            n.setTextColor(0xFF5E5973);
            desc += st == Plan.S_SKIP ? ", libur kantor" : ", libur";
        } else if (d.equals(today)) {
            desc += ", belum diisi";
        } else if (past && tracked) {
            c.setBackground(Ui.round(this, 0xFF34314A, 12, 0));
            n.setTextColor(0xFF8E899F);
            n.setPaintFlags(n.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            desc += ", terlewat";
        } else {
            n.setTextColor(Ui.DIM);
        }
        if (d.equals(today)) {   // lingkaran "Hari ini" selalu ada, juga saat libur atau sudah terisi
            android.graphics.drawable.GradientDrawable g = Ui.round(this, st == Plan.S_DONE ? 0x24F2A7C3 : 0, 12, 0);
            g.setStroke(Ui.dp(this, 2), Ui.AMBER);
            c.setBackground(g);
            n.setTextColor(Ui.INK);
            desc += ", hari ini";
        }
        c.addView(n);
        c.setContentDescription(desc);
        if (past && (work || st != Plan.S_NONE)) {
            final int stF = st;
            c.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { editPast(d, stF); }
            });
        }
        return c;
    }

    private LinearLayout legendItem(int fill, int stroke, String label) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        android.graphics.drawable.GradientDrawable g = Ui.oval(this, fill, 0);
        if (stroke != 0) g.setStroke(Ui.dp(this, 2), stroke);
        dot.setBackground(g);
        r.addView(dot, new LinearLayout.LayoutParams(Ui.dp(this, 10), Ui.dp(this, 10)));
        TextView t = Ui.t(this, label, 12, Ui.SOFT, 500);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(this, 6);
        lp.rightMargin = Ui.dp(this, 16);
        r.addView(t, lp);
        return r;
    }

    private void editPast(final String d, int st) {
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle(Plan.longDate(d));
        if (st == Plan.S_NONE) {
            b.setMessage("Hanya mengubah catatan di aplikasi ini, tidak mengubah Monev.")
                    .setPositiveButton("Tandai terisi", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface x, int w) { Store.markDone(RiwayatActivity.this, d, "manual", "dicatat belakangan"); App.changed(RiwayatActivity.this); }
                    })
                    .setNeutralButton("Tandai libur", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface x, int w) { Store.markSkip(RiwayatActivity.this, d, "manual"); App.changed(RiwayatActivity.this); }
                    });
        } else {
            b.setMessage("Hapus tanda untuk tanggal ini?")
                    .setPositiveButton("Hapus tanda", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface x, int w) { Store.clearStatus(RiwayatActivity.this, d); App.changed(RiwayatActivity.this); }
                    });
        }
        b.setNegativeButton("Tutup", null).show();
    }
}
