package id.pengingat.monev;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Tanya jawab singkat. Tiap pertanyaan diketuk untuk membuka jawabannya. */
public class FaqActivity extends Activity {
    static final String EXTRA_OPEN = "open";

    /** Penjelasan fitur "Isi laporan dari draf" (juga dipakai tanda tanya di layar Monev). */
    static final String DRAFT_HELP = "Tombol ini mengisi formulir otomatis. Isinya dari Draf laporan. Kirimnya tetap kamu sendiri.";

    private static final String[][] QA = {
            {"Kenapa ada Draf laporan? Kenapa tidak langsung ditulis di Monev?",
                    "Supaya kamu bisa menulis sedikit dulu dan melanjutkan nanti, tanpa harus mengirim. Draf tersimpan di HP. "
                            + "Saat siap, satu ketukan \"Isi laporan dari draf\" menempelkannya ke formulir, tinggal kamu periksa dan kirim."},
            {"Apakah aplikasi mengirim laporanku sendiri?",
                    "Tidak. Aplikasi hanya menempelkan draf ke kolom. Tombol Simpan dan Kirim selalu kamu yang menekan."},
            {"Dari mana aplikasi tahu aku sudah mengisi?",
                    "Dari akun Monev-mu sendiri, setelah kamu login sekali lewat aplikasi. Kalau ragu, aplikasi menganggap "
                            + "belum terisi dan tetap mengingatkan. Kamu juga bisa menandai sudah secara manual."},
            {"Dari mana aplikasi tahu hari ini libur?",
                    "Dari MagangHub, sama seperti yang tampil di berandanya. Tanggal magang dan hari kerjamu juga dibaca dari sana. "
                            + "Kalau MagangHub tidak bisa dibaca, misalnya sesi habis, aplikasi tidak menebak: kamu tetap diingatkan dan diminta login lagi."},
            {"Apakah datanya aman?",
                    "Semua tersimpan di HP. Tidak ada server dan kata sandi tidak disimpan. Detailnya ada di Privasi dan keamanan."},
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.NAVY);
        outer.addView(Ui.topBar(this, "Tanya jawab"));
        ScrollView sv = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        root.setPadding(p, Ui.dp(this, 8), p, p * 2);
        sv.addView(root);
        outer.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        int open = getIntent() == null ? -1 : getIntent().getIntExtra(EXTRA_OPEN, -1);
        for (int i = 0; i < QA.length; i++) root.addView(item(QA[i][0], QA[i][1], i == open));

        setContentView(outer);
        Ui.applyInsets(outer, null);
    }

    private View item(String q, String a, boolean open) {
        LinearLayout panel = Ui.panel(this);
        LinearLayout.LayoutParams plp = Ui.fill(this, 10);
        panel.setLayoutParams(plp);
        int pad = Ui.dp(this, 16);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(pad, Ui.dp(this, 14), pad, Ui.dp(this, 14));
        head.setBackground(Ui.ripple(null, 0x18FFFFFF));
        TextView qt = Ui.t(this, q, 15, Ui.INK, 700);
        qt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView mark = Ui.t(this, open ? "−" : "+", 20, Ui.AMBER, 800);
        mark.setPadding(Ui.dp(this, 12), 0, 0, 0);
        head.addView(qt);
        head.addView(mark);
        panel.addView(head);

        final TextView at = Ui.t(this, a, 14, Ui.SOFT, 500);
        at.setPadding(pad, 0, pad, Ui.dp(this, 16));
        at.setVisibility(open ? View.VISIBLE : View.GONE);
        panel.addView(at);

        head.setContentDescription(q);
        head.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean show = at.getVisibility() != View.VISIBLE;
                at.setVisibility(show ? View.VISIBLE : View.GONE);
                mark.setText(show ? "−" : "+");
            }
        });
        return panel;
    }
}
