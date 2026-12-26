package id.pengingat.monev;

import android.app.Activity;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Map;

import id.pengingat.monev.core.Plan;

/** Daftar libur dari MagangHub untuk lokasi magang ini. Hanya dibaca, tidak bisa diubah. */
public class HolidaysActivity extends Activity implements App.Listener {
    private LinearLayout root;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.NAVY);
        outer.addView(Ui.topBar(this, "Hari libur"));
        ScrollView sv = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        root.setPadding(p, 0, p, p * 2);
        sv.addView(root);
        outer.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(outer);
        Ui.applyInsets(outer, null);
    }

    @Override
    protected void onResume() {
        super.onResume();
        App.listen(this);
        render();
        Kalender.maybe(this, 30 * 60000L);
    }

    @Override
    protected void onPause() {
        App.unlisten(this);
        super.onPause();
    }

    @Override public void onStateChanged() { if (!isFinishing()) render(); }

    private void render() {
        root.removeAllViews();
        String today = Plan.dateKey(System.currentTimeMillis());
        Plan.Config cfg = Store.config(this);
        note(SettingsActivity.source(this));
        LinearLayout next = Ui.panel(this), past = Ui.panel(this);
        for (Map.Entry<String, Plan.Holiday> e : cfg.holidays.entrySet()) {
            String d = e.getKey();
            if (cfg.startDate != null && d.compareTo(cfg.startDate) < 0) continue;
            if (cfg.endDate != null && d.compareTo(cfg.endDate) > 0) continue;
            LinearLayout box = d.compareTo(today) >= 0 ? next : past;
            box.addView(row(d, e.getValue().name, box.getChildCount() > 0));
        }
        if (next.getChildCount() > 0) {
            root.addView(Ui.groupTitle(this, "Mendatang"));
            root.addView(next);
        }
        if (past.getChildCount() > 0) {
            root.addView(Ui.groupTitle(this, "Sudah lewat"));
            root.addView(past);
        }
        if (next.getChildCount() + past.getChildCount() == 0 && Store.fromMonev(this, "mh_holidays")) {
            note("Tidak ada hari libur selama masa magangmu.");
        }
    }

    private void note(String s) {
        TextView t = Ui.t(this, s, 14, Ui.SOFT, 500);
        t.setLayoutParams(Ui.fill(this, 8));
        root.addView(t);
    }

    private LinearLayout row(String d, String name, boolean gap) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 16);
        r.setPadding(p, Ui.dp(this, gap ? 4 : 14), p, Ui.dp(this, 14));
        r.addView(Ui.t(this, name.length() > 0 ? name : "Libur", 15, Ui.INK, 700));
        TextView t = Ui.t(this, Plan.longDate(d), 13, Ui.DIM, 500);
        t.setLayoutParams(Ui.fill(this, 2));
        r.addView(t);
        return r;
    }
}
