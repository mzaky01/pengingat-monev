package id.pengingat.monev;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/**
 * Kartu di tengah layar Monev: sedang memuat, masih memuat (setelah 8 detik, ada tombol muat ulang),
 * atau gagal (pesan + tombol muat ulang).
 */
final class MonevStatus extends LinearLayout {
    interface Aksi { void muatUlang(); }

    private static final long LAMBAT_MS = 8000;
    private final ProgressBar spin;
    private final TextView teks;
    private final Button ulang;
    private final Button tutup;
    private boolean sedangMemuat;
    private final Runnable lambat = new Runnable() {
        @Override public void run() {
            if (!sedangMemuat) return;
            teks.setText("Masih memuat…");
            ulang.setVisibility(View.VISIBLE);
        }
    };

    MonevStatus(Context c, final Aksi aksi) {
        super(c);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        setBackground(Ui.round(c, 0xFF221F3D, 20, 0));
        setElevation(Ui.dp(c, 8));
        setPadding(Ui.dp(c, 28), Ui.dp(c, 24), Ui.dp(c, 28), Ui.dp(c, 16));
        setMinimumWidth(Ui.dp(c, 220));
        setClickable(true);
        setVisibility(GONE);

        spin = new ProgressBar(c);
        spin.setIndeterminateTintList(ColorStateList.valueOf(Ui.AMBER));
        addView(spin, new LinearLayout.LayoutParams(Ui.dp(c, 32), Ui.dp(c, 32)));

        teks = Ui.t(c, "", 15, Ui.INK, 700);
        teks.setGravity(Gravity.CENTER);
        teks.setMaxWidth(Ui.dp(c, 260));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = Ui.dp(c, 12);
        addView(teks, tp);

        ulang = Ui.ghost(c, "Muat ulang", Ui.AMBER, new View.OnClickListener() {
            @Override public void onClick(View v) { aksi.muatUlang(); }
        });
        addView(ulang, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        tutup = Ui.ghost(c, "Tutup", Ui.SOFT, new View.OnClickListener() {
            @Override public void onClick(View v) { sembunyi(); }
        });
        addView(tutup, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    void memuat() {
        sedangMemuat = true;
        spin.setVisibility(View.VISIBLE);
        teks.setText("Memuat Monev…");
        ulang.setVisibility(View.GONE);
        tutup.setVisibility(View.GONE);
        setVisibility(VISIBLE);
        App.MAIN.removeCallbacks(lambat);
        App.MAIN.postDelayed(lambat, LAMBAT_MS);
    }

    /** bisaTutup: untuk balasan HTTP, di mana halamannya mungkin tetap tampil di belakang kartu. */
    void gagal(String pesan, boolean bisaTutup) {
        sedangMemuat = false;
        App.MAIN.removeCallbacks(lambat);
        spin.setVisibility(View.GONE);
        teks.setText(pesan);
        ulang.setVisibility(View.VISIBLE);
        tutup.setVisibility(bisaTutup ? View.VISIBLE : View.GONE);
        setVisibility(VISIBLE);
    }

    void sembunyi() {
        sedangMemuat = false;
        App.MAIN.removeCallbacks(lambat);
        setVisibility(GONE);
    }

    @Override
    protected void onDetachedFromWindow() {
        App.MAIN.removeCallbacks(lambat);
        super.onDetachedFromWindow();
    }
}
