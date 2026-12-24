package id.pengingat.monev;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

import id.pengingat.monev.core.Plan;

/** Daftar hari libur & cuti bersama yang bisa diubah tanpa mengetik format tanggal. */
public class HolidaysActivity extends Activity {
    private static final String[] BULAN = {"Januari", "Februari", "Maret", "April", "Mei", "Juni", "Juli",
            "Agustus", "September", "Oktober", "November", "Desember"};
    private static final String[] BLN = {"Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des"};
    private static final String[] HARI = {"Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab"};

    /** Satu baris data: tanggal, nama, dan apakah cuti bersama (bisa dipilih tetap masuk). */
    private static final class Item implements Comparable<Item> {
        String date, name;
        boolean cuti;
        Item(String d, String n, boolean c) { date = d; name = n; cuti = c; }
        @Override public int compareTo(Item o) { return date.compareTo(o.date); }
    }

    private final List<Item> items = new ArrayList<Item>();
    private LinearLayout list;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.NAVY);
        outer.addView(Ui.topBar(this, "Hari libur"));
        ScrollView sv = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        root.setPadding(p, 0, p, p * 2);
        sv.addView(root);
        outer.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView info = Ui.t(this, "Libur dan cuti bersama tidak diingatkan. Tetap masuk saat cuti bersama? "
                + "Hari itu ketuk \"Aku tetap masuk\" di beranda. Ketuk label untuk mengganti jenisnya.", 14, Ui.DIM, 500);
        info.setLayoutParams(Ui.fill(this, 4));
        root.addView(info);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        android.widget.Button add = Ui.primary(this, "+ Tambah hari libur", new View.OnClickListener() {
            @Override public void onClick(View v) { addFlow(); }
        });
        LinearLayout.LayoutParams alp = Ui.fill(this, 20);
        add.setLayoutParams(alp);
        root.addView(add);
        android.widget.Button reset = Ui.ghost(this, "Kembalikan daftar bawaan", Ui.DIM, new View.OnClickListener() {
            @Override public void onClick(View v) { confirmReset(); }
        });
        reset.setLayoutParams(Ui.fill(this, 8));
        root.addView(reset);

        load();
        render();
        setContentView(outer);
        Ui.applyInsets(outer, null);
    }

    private void load() {
        items.clear();
        Map<String, Plan.Holiday> m = Plan.parseHolidays(Store.get(this, Store.K_HOLIDAYS, Store.DEF_HOLIDAYS));
        for (Map.Entry<String, Plan.Holiday> e : m.entrySet())
            items.add(new Item(e.getKey(), e.getValue().name, e.getValue().uncertain));
        Collections.sort(items);
    }

    private void save() {
        Collections.sort(items);
        StringBuilder sb = new StringBuilder();
        for (Item it : items) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(it.date).append(it.cuti ? "? " : " ").append(it.name.replace('\n', ' ').trim());
        }
        Store.sp(this).edit().putString(Store.K_HOLIDAYS, sb.toString()).putLong("cfg_time", System.currentTimeMillis()).commit();
        App.changed(this);
    }

    private void render() {
        list.removeAllViews();
        String today = Plan.dateKey(System.currentTimeMillis());
        if (items.isEmpty()) {
            TextView e = Ui.t(this, "Belum ada hari libur. Tambahkan dengan tombol di bawah.", 14, Ui.DIM, 500);
            e.setLayoutParams(Ui.fill(this, 16));
            list.addView(e);
            return;
        }
        String month = null;
        LinearLayout panel = null;
        for (int i = 0; i < items.size(); i++) {
            final Item it = items.get(i);
            String m = it.date.substring(0, 7);
            if (!m.equals(month)) {
                month = m;
                TextView gt = Ui.groupTitle(this, BULAN[Integer.parseInt(m.substring(5)) - 1] + " " + m.substring(0, 4));
                list.addView(gt);
                panel = Ui.panel(this);
                list.addView(panel);
            }
            boolean last = i == items.size() - 1 || !items.get(i + 1).date.startsWith(month);
            panel.addView(row(it, it.date.compareTo(today) < 0, !last));
        }
    }

    private View row(final Item it, boolean past, boolean divider) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(Ui.dp(this, 64));
        r.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10));
        if (past) r.setAlpha(0.45f);

        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        txt.addView(Ui.t(this, dayLabel(it.date), 15, Ui.INK, 700));
        TextView nm = Ui.t(this, it.name, 13, Ui.DIM, 500);
        nm.setSingleLine(true);
        nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
        txt.addView(nm);
        txt.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { rename(it); }
        });
        r.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // label jenis: ketuk untuk mengganti
        TextView tag = Ui.t(this, it.cuti ? "Cuti bersama" : "Libur", 13, it.cuti ? Ui.AMBER : Ui.MINT, 700);
        int ph = Ui.dp(this, 12), pv = Ui.dp(this, 7);
        tag.setPadding(ph, pv, ph, pv);
        tag.setBackground(Ui.ripple(Ui.round(this, 0x14FFFFFF, 999, it.cuti ? 0x66F0A55A : 0x669BE0B8), 0x30FFFFFF));
        tag.setContentDescription((it.cuti ? "Cuti bersama" : "Libur") + ", ketuk untuk mengganti");
        tag.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { it.cuti = !it.cuti; save(); render(); }
        });
        r.addView(tag);

        TextView del = Ui.t(this, "✕", 16, Ui.DIM, 700);
        del.setGravity(Gravity.CENTER);
        del.setContentDescription("Hapus " + it.name);
        del.setBackground(Ui.ripple(null, 0x30FFFFFF));
        del.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { confirmDelete(it); }
        });
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44));
        dlp.leftMargin = Ui.dp(this, 4);
        r.addView(del, dlp);

        if (!divider) return r;
        LinearLayout w = new LinearLayout(this);
        w.setOrientation(LinearLayout.VERTICAL);
        w.addView(r);
        View d = new View(this);
        d.setBackgroundColor(Ui.DIVIDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1));
        lp.leftMargin = Ui.dp(this, 16);
        w.addView(d, lp);
        return w;
    }

    static String dayLabel(String date) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"));
        c.clear();
        c.set(Integer.parseInt(date.substring(0, 4)), Integer.parseInt(date.substring(5, 7)) - 1, Integer.parseInt(date.substring(8)));
        return HARI[c.get(Calendar.DAY_OF_WEEK) - 1] + ", " + Integer.parseInt(date.substring(8)) + " "
                + BLN[Integer.parseInt(date.substring(5, 7)) - 1] + " " + date.substring(0, 4);
    }

    private Item find(String date) {
        for (Item it : items) if (it.date.equals(date)) return it;
        return null;
    }

    private void addFlow() {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"));
        new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() {
            @Override public void onDateSet(DatePicker v, int y, int mo, int d) {
                final String date = String.format(Locale.US, "%04d-%02d-%02d", y, mo + 1, d);
                Item ex = find(date);
                if (ex != null) {
                    Toast.makeText(HolidaysActivity.this, dayLabel(date) + " sudah ada: " + ex.name, Toast.LENGTH_LONG).show();
                    return;
                }
                askName(dayLabel(date), "", new NameDone() {
                    @Override public void done(String name, boolean cuti) {
                        items.add(new Item(date, name, cuti));
                        save();
                        render();
                    }
                });
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void rename(final Item it) {
        askName(dayLabel(it.date), it.name, new NameDone() {
            @Override public void done(String name, boolean cuti) {
                it.name = name;
                it.cuti = cuti;
                save();
                render();
            }
        });
    }

    private interface NameDone { void done(String name, boolean cuti); }

    /** Nama hari libur + pilih jenisnya lewat dua tombol yang jelas. */
    private void askName(String title, String current, final NameDone cb) {
        final EditText e = Ui.field(this, current, "Contoh: Natal", false);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        box.setPadding(p, Ui.dp(this, 4), p, 0);
        box.addView(Ui.t(this, "Nama hari libur, lalu pilih jenisnya.", 13, Ui.DIM, 500));
        box.addView(e);
        new AlertDialog.Builder(this).setTitle(title).setView(box)
                .setPositiveButton("Libur", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { cb.done(nameOf(e), false); }
                })
                .setNeutralButton("Cuti bersama", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { cb.done(nameOf(e), true); }
                })
                .setNegativeButton("Batal", null).show();
    }

    private static String nameOf(EditText e) {
        String s = e.getText().toString().replace('\n', ' ').trim();
        return s.length() == 0 ? "Libur" : s;
    }

    private void confirmDelete(final Item it) {
        new AlertDialog.Builder(this).setTitle("Hapus hari libur?")
                .setMessage(dayLabel(it.date) + " · " + it.name + "\nHari ini akan kembali diingatkan seperti hari kerja biasa.")
                .setPositiveButton("Hapus", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { items.remove(it); save(); render(); }
                })
                .setNegativeButton("Batal", null).show();
    }

    private void confirmReset() {
        new AlertDialog.Builder(this).setTitle("Kembalikan daftar bawaan?")
                .setMessage("Daftar diganti dengan libur nasional dan cuti bersama resmi sampai Maret 2027. Perubahanmu akan hilang.")
                .setPositiveButton("Kembalikan", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Store.sp(HolidaysActivity.this).edit().putString(Store.K_HOLIDAYS, Store.DEF_HOLIDAYS).putLong("cfg_time", System.currentTimeMillis()).commit();
                        App.changed(HolidaysActivity.this);
                        load();
                        render();
                    }
                })
                .setNegativeButton("Batal", null).show();
    }
}
