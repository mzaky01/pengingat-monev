package id.pengingat.monev;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.graphics.Outline;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Tentang aplikasi: pembuat, versi, kontak, dan keterangan bahwa ini bukan aplikasi resmi. */
public class AboutActivity extends Activity {
    static final String IG = "mirzazaki04";

    static String version(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "?";
        }
    }

    /** Buka profil Instagram pembuat (aplikasi Instagram kalau ada, kalau tidak lewat browser). */
    static void openInstagram(Activity a) {
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.instagram.com/" + IG)));
        } catch (RuntimeException e) {
            Toast.makeText(a, "Buka Instagram lalu cari @" + IG, Toast.LENGTH_LONG).show();
        }
    }

    /** Latar chip: tampak setinggi 34 dp, tapi tombolnya sendiri 44 dp supaya mudah ditekan. */
    private static android.graphics.drawable.Drawable chipBg(Context a, int color) {
        return new android.graphics.drawable.InsetDrawable(Ui.round(a, color, 30, 0), 0, Ui.dp(a, 5), 0, Ui.dp(a, 5));
    }

    private static void setChip(Context c, TextView chip, int color) {
        chip.setBackground(chipBg(c, color));
        chip.setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 12), 0);
    }

    /**
     * Dialog kecil: tiga baris bernomor ada di kartu dengan tombol Salin. Tombol itu selalu memberi reaksi sendiri
     * (Tersalin atau Gagal), tidak bergantung pada pesan bawaan HP. Pengguna menempelnya di DM Instagram pembuat.
     */
    static void sendProblem(final Activity a) {
        final String info = "1. Masalah: \n2. Versi aplikasi: " + version(a) + "\n3. Tipe HP: " + Store.phoneName();
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(a, 20), Ui.dp(a, 20), Ui.dp(a, 20), Ui.dp(a, 6));
        box.addView(Ui.t(a, "Kirim info masalah", 17, Ui.INK, 800));
        TextView msg = Ui.t(a, "Salin teks ini, tempel di DM ke @" + IG + ", lalu isi masalahmu.", 13, Ui.DIM, 500);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mp.topMargin = Ui.dp(a, 4);
        mp.bottomMargin = Ui.dp(a, 12);
        msg.setLayoutParams(mp);
        box.addView(msg);

        final FrameLayout card = new FrameLayout(a);
        card.setBackground(Ui.round(a, 0xFF171530, 12, 0x14FFFFFF));
        TextView snip = Ui.t(a, info, 13, Ui.INK, 500);
        snip.setLineSpacing(0, 1.35f);
        snip.setTextIsSelectable(true);
        snip.setPadding(Ui.dp(a, 12), Ui.dp(a, 12), Ui.dp(a, 12), Ui.dp(a, 12));
        card.addView(snip, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final TextView chip = Ui.t(a, "Salin", 12, Ui.SOFT, 700);
        chip.setGravity(Gravity.CENTER);
        setChip(a, chip, 0x14FFFFFF);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(a, 44), Gravity.TOP | Gravity.END);
        cp.setMargins(0, Ui.dp(a, 4), Ui.dp(a, 8), 0);
        card.addView(chip, cp);
        box.addView(card);

        final TextView hint = Ui.t(a, "Tahan teks di atas, lalu pilih Salin.", 12, Ui.DANGER, 500);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.topMargin = Ui.dp(a, 8);
        hint.setLayoutParams(hp);
        hint.setVisibility(View.GONE);
        box.addView(hint);

        ScrollView sv = new ScrollView(a);
        sv.setBackground(Ui.round(a, 0xFF221F3D, 20, 0));
        sv.addView(box);
        FrameLayout wrap = new FrameLayout(a);
        wrap.setPadding(Ui.dp(a, 16), Ui.dp(a, 16), Ui.dp(a, 16), Ui.dp(a, 16));
        wrap.addView(sv);
        final AlertDialog dlg = new AlertDialog.Builder(a).setView(wrap).create();
        if (dlg.getWindow() != null) dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
        final Runnable reset = new Runnable() {
            @Override public void run() {
                chip.setText("Salin");
                chip.setTextColor(Ui.SOFT);
                setChip(a, chip, 0x14FFFFFF);
                hint.setVisibility(View.GONE);
            }
        };
        chip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean ok;
                try {
                    ClipboardManager cm = a.getSystemService(ClipboardManager.class);
                    ok = cm != null;
                    if (ok) cm.setPrimaryClip(ClipData.newPlainText("Info masalah", info));
                } catch (RuntimeException e) {
                    ok = false;
                }
                chip.setText(ok ? "Tersalin" : "Gagal");
                chip.setTextColor(ok ? Ui.MINT : Ui.DANGER);
                setChip(a, chip, ok ? 0x299BE0B8 : 0x29FF9C8F);
                hint.setVisibility(ok ? View.GONE : View.VISIBLE);
                App.MAIN.removeCallbacks(reset);
                App.MAIN.postDelayed(reset, ok ? 2500 : 4000);
            }
        });

        Button open = Ui.primary(a, "Buka Instagram", new View.OnClickListener() {
            @Override public void onClick(View v) { openInstagram(a); }
        });
        open.setTextSize(14);
        open.setMinHeight(Ui.dp(a, 44));
        open.setMinimumHeight(Ui.dp(a, 44));
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        op.topMargin = Ui.dp(a, 14);
        open.setLayoutParams(op);
        box.addView(open);
        Button close = Ui.ghost(a, "Tutup", Ui.SOFT, new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        });
        close.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 44)));
        box.addView(close);
        dlg.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) { App.MAIN.removeCallbacks(reset); }
        });
        dlg.show();
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.NAVY);
        outer.addView(Ui.topBar(this, "Tentang"));
        ScrollView sv = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        int p = Ui.dp(this, 24);
        root.setPadding(p, Ui.dp(this, 8), p, p * 2);
        sv.addView(root);
        outer.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        final int size = Ui.dp(this, 112);
        ImageView av = new ImageView(this);
        av.setImageResource(R.drawable.avatar);
        av.setScaleType(ImageView.ScaleType.CENTER_CROP);
        av.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setOval(0, 0, v.getWidth(), v.getHeight()); }
        });
        av.setClipToOutline(true);
        av.setContentDescription("Mei Lin");
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(size, size);
        alp.topMargin = Ui.dp(this, 12);
        root.addView(av, alp);

        TextView name = Ui.t(this, "Pengingat Monev", 22, Ui.INK, 800);
        name.setGravity(Gravity.CENTER);
        name.setLayoutParams(Ui.wrap(this, 16));
        root.addView(name);
        TextView ver = Ui.t(this, "Versi " + version(this), 14, Ui.DIM, 600);
        ver.setGravity(Gravity.CENTER);
        ver.setLayoutParams(Ui.wrap(this, 4));
        root.addView(ver);
        TextView why = Ui.t(this, "Tentang pembuat", 14, Ui.SOFT, 800);
        why.setLetterSpacing(0.04f);
        why.setGravity(Gravity.CENTER);
        why.setLayoutParams(Ui.fill(this, 20));
        root.addView(why);
        TextView whyText = Ui.t(this, "Aku Zaky, peserta magang. Aku dua kali lupa mengisi Monev, jadi kubuat aplikasi ini. "
                + "Semoga kamu nggak mengalami hal yang sama.", 15, Ui.INK, 500);
        whyText.setGravity(Gravity.CENTER);
        whyText.setLineSpacing(0, 1.2f);
        whyText.setLayoutParams(Ui.fill(this, 8));
        root.addView(whyText);
        root.addView(new View(this), new LinearLayout.LayoutParams(1, Ui.dp(this, 14)));
        LinearLayout pn = Ui.panel(this);
        LinearLayout.LayoutParams plp = Ui.fill(this, 24);
        pn.setLayoutParams(plp);
        pn.addView(Ui.listRow(this, "Instagram", "@" + IG, Ui.SAKURA, true, new View.OnClickListener() {
            @Override public void onClick(View v) { openInstagram(AboutActivity.this); }
        }));
        pn.addView(Ui.listRow(this, "Kirim info masalah", "ke pembuat", Ui.DIM, true, new View.OnClickListener() {
            @Override public void onClick(View v) { sendProblem(AboutActivity.this); }
        }));
        pn.addView(Ui.listRow(this, "Privasi & keamanan", null, 0, false, new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(AboutActivity.this, PrivacyActivity.class)); }
        }));
        root.addView(pn);

        TextView disc = Ui.t(this, "Bukan aplikasi resmi Kemnaker atau MagangHub. Aplikasi ini hanya membantu "
                + "mengingatkan dan membaca status Monev dari akunmu sendiri. Mengisi Monev dan laporan tetap tanggung jawabmu.",
                13, Ui.DIM, 500);
        disc.setGravity(Gravity.CENTER);
        disc.setLayoutParams(Ui.fill(this, 20));
        root.addView(disc);

        setContentView(outer);
        Ui.applyInsets(outer, null);
    }
}
