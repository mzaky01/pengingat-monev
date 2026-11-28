package id.pengingat.monev;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;


/** Draf laporan harian: tulis kapan saja, lalu salin ke Monev. */
public class DraftActivity extends Activity {
    private static final String[] LABEL = {"Uraian aktivitas", "Pelajaran yang didapat", "Kendala"};

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        final java.util.List<EditText> fields = new java.util.ArrayList<EditText>();
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.NAVY);
        outer.addView(Ui.topBar(this, "Draf laporan"));
        ScrollView sv = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        root.setPadding(p, Ui.dp(this, 4), p, p * 2);
        sv.addView(root);

        TextView intro = Ui.t(this, "Tersimpan di HP sampai kamu hapus. Tiap kolom minimal 100 karakter.", 14, Ui.DIM, 500);
        intro.setLayoutParams(Ui.fill(this, 4));
        root.addView(intro);

        for (int i = 0; i < 3; i++) {
            final int idx = i;
            LinearLayout card = Ui.panel(this);
            card.setLayoutParams(Ui.fill(this, 14));
            card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 10));
            card.addView(Ui.t(this, LABEL[i], 15, Ui.INK, 700));
            final EditText e = Ui.field(this, Store.draft(this, i), "Tulis di sini", true);
            e.setLayoutParams(Ui.fill(this, 10));
            card.addView(e);
            fields.add(e);
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            final TextView count = Ui.t(this, "", 13, Ui.DIM, 500);
            line.addView(count, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            count.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
            line.setLayoutParams(Ui.fill(this, 4));
            card.addView(line);
            update(count, e.getText().toString());
            e.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void afterTextChanged(Editable s) {
                    Store.setDraft(DraftActivity.this, idx, s.toString());
                    update(count, s.toString());
                }
            });
            root.addView(card);
        }
        Button clear = Ui.ghost(this, "Hapus semua draf", Ui.DANGER, new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(DraftActivity.this)
                        .setTitle("Hapus semua draf?")
                        .setMessage("Ketiga kolom dikosongkan supaya kamu bisa menulis dari awal. Ini tidak bisa dibatalkan.")
                        .setPositiveButton("Hapus", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                Store.clearDrafts(DraftActivity.this);
                                for (EditText f : fields) f.setText("");
                                Toast.makeText(DraftActivity.this, "Draf dikosongkan.", Toast.LENGTH_SHORT).show();
                            }
                        })
                        .setNegativeButton("Batal", null).show();
            }
        });
        clear.setLayoutParams(Ui.fill(this, 6));
        root.addView(clear);
        outer.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        // satu tombol aksi tetap di bawah: buka Monev, draf diisi otomatis begitu formulir laporan terbuka
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setPadding(p, Ui.dp(this, 6), p, Ui.dp(this, 12));
        bar.setBackgroundColor(Ui.NAVY);
        bar.addView(Ui.primary(this, "Isi ke Monev", new View.OnClickListener() {
            @Override public void onClick(View v) { fillToMonev(); }
        }));
        TextView how = Ui.t(this, "Draf terisi otomatis di Monev. Tinggal tekan Kirim.", 13, Ui.DIM, 500);
        how.setGravity(Gravity.CENTER);
        how.setLayoutParams(Ui.fill(this, 8));
        bar.addView(how);
        outer.addView(bar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        setContentView(outer);
        Ui.applyInsets(outer, null);
    }

    /** Buka Monev dengan perintah mengisi draf. Kolom yang kurang dari 100 karakter diberi tahu dulu. */
    private void fillToMonev() {
        int filled = 0, short100 = 0;
        for (int i = 0; i < 3; i++) {
            int n = Store.draft(this, i).trim().length();
            if (n > 0) filled++;
            if (n < 100) short100++;
        }
        if (filled == 0) {
            Toast.makeText(this, "Draf masih kosong. Tulis dulu di salah satu kolom.", Toast.LENGTH_LONG).show();
            return;
        }
        if (short100 == 0) { openMonevFill(); return; }
        new AlertDialog.Builder(this)
                .setTitle("Ada kolom yang belum cukup")
                .setMessage("Monev meminta tiap kolom minimal 100 karakter. Kolom yang kurang tetap bisa diisi, tapi kamu harus melengkapinya di Monev sebelum Kirim.")
                .setPositiveButton("Tetap isi ke Monev", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { openMonevFill(); }
                })
                .setNegativeButton("Lanjut menulis", null)
                .show();
    }

    private void openMonevFill() {
        try {
            startActivity(Notifs.openMonevIntent(this).putExtra(MonevActivity.EXTRA_FILL, true));
        } catch (RuntimeException e) {
            Toast.makeText(this, "Monev gagal dibuka. Coba lagi.", Toast.LENGTH_LONG).show();
        }
    }

    private static void update(TextView t, String s) {
        int n = s.trim().length();
        t.setText(n >= 100 ? n + " karakter, cukup" : n + " karakter, kurang " + (100 - n));
        t.setTextColor(n >= 100 ? Ui.MINT : Ui.DIM);
    }
}
