package id.pengingat.monev;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Pembuat tampilan tanpa XML layout. Palet malam: biru tua, cahaya lampion, aksen sakura. */
final class Ui {
    private Ui() {}

    // ---- palet utama (gelap) ----
    static final int NAVY = 0xFF14132A, PANEL = 0xFF1E1B38, INK = 0xFFF7F1E8,
            SOFT = 0xFFD9D2E6, DIM = 0xFFA9A2BE, AMBER = 0xFFF0A55A, AMBER_INK = 0xFF2A1A0E, SAKURA = 0xFFF2A7C3,
            MINT = 0xFF9BE0B8, DIVIDER = 0x12FFFFFF, GLASS = 0xC81B1938, GLASS_LINE = 0x55A9A2D8,
            BUBBLE = 0xF5FAF6F0, BUBBLE_INK = 0xFF1E1A2E, NAME = 0xFFB4467A, DANGER = 0xFFFF9C8F;

    // ---- palet lama (layar Monev berlatar putih) ----
    static final int WHITE = 0xFFFFFFFF;

    private static Typeface fMed, fBold, fXb;

    static Typeface font(Context c, int weight) {
        try {
            if (fMed == null) {
                fMed = c.getResources().getFont(R.font.pjs_medium);
                fBold = c.getResources().getFont(R.font.pjs_bold);
                fXb = c.getResources().getFont(R.font.pjs_extrabold);
            }
        } catch (RuntimeException e) {
            return weight >= 700 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT;
        }
        return weight >= 800 ? fXb : (weight >= 700 ? fBold : fMed);
    }

    static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    static GradientDrawable round(Context c, int color, float radiusDp, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        if (strokeColor != 0) g.setStroke(dp(c, 1), strokeColor);
        return g;
    }

    static Drawable ripple(Drawable shape, int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), shape, shape == null ? new ColorDrawable(0xFFFFFFFF) : null);
    }

    static LinearLayout.LayoutParams fill(Context c, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, topDp);
        return lp;
    }

    static LinearLayout.LayoutParams wrap(Context c, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, topDp);
        return lp;
    }

    static LinearLayout.LayoutParams weight(Context c, int sideDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = dp(c, sideDp);
        return lp;
    }

    /** Teks dengan font Plus Jakarta Sans. weight: 500, 700, 800. */
    static TextView t(Context c, String s, float sp, int color, int weight) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(font(c, weight));
        t.setLineSpacing(0, 1.15f);
        t.setIncludeFontPadding(false);
        return t;
    }



    /** Judul kelompok kecil, seperti "PENGINGAT". */
    static TextView groupTitle(Context c, String s) {
        TextView t = t(c, s.toUpperCase(java.util.Locale.ROOT), 12, DIM, 700);
        t.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams lp = fill(c, 22);
        lp.bottomMargin = dp(c, 8);
        t.setLayoutParams(lp);
        t.setPadding(dp(c, 4), 0, 0, 0);
        return t;
    }

    /** Tombol utama jingga lampion. */
    static Button primary(Context c, String label, View.OnClickListener l) {
        Button b = baseButton(c, label, AMBER, AMBER_INK, 0, 17, 800);
        b.setBackground(ripple(round(c, AMBER, 30, 0), 0x33000000));
        b.setMinHeight(dp(c, 56));
        b.setOnClickListener(l);
        return b;
    }

    /** Tombol kaca semi-transparan, untuk di atas gambar latar. */
    static Button glass(Context c, String label, View.OnClickListener l) {
        Button b = baseButton(c, label, GLASS, INK, GLASS_LINE, 16, 700);
        b.setBackground(ripple(thinGlass(c, 30), 0x33FFFFFF));
        b.setMinHeight(dp(c, 52));
        b.setOnClickListener(l);
        return b;
    }

    static final int GLASS_THIN = 0xC81B1938;

    /** Kaca pekat: isi biru-ungu tua, tepi lilac tipis, tanpa kilau putih. */
    static Drawable thinGlass(Context c, float radiusDp) {
        return round(c, GLASS_THIN, radiusDp, GLASS_LINE);
    }

    /** Tombol teks tanpa latar. */
    static Button ghost(Context c, String label, int color, View.OnClickListener l) {
        Button b = baseButton(c, label, 0, color, 0, 14, 700);
        b.setBackground(ripple(null, 0x22FFFFFF));
        b.setMinHeight(dp(c, 44));
        b.setOnClickListener(l);
        return b;
    }

    private static Button baseButton(Context c, String label, int bg, int fg, int stroke, float sp, int weight) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(fg);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        b.setTypeface(font(c, weight));
        b.setStateListAnimator(null);
        b.setIncludeFontPadding(false);   // teks tidak turun ~2 dp
        b.setGravity(android.view.Gravity.CENTER);
        b.setMinWidth(0);
        if (bg != 0) b.setBackground(ripple(round(c, bg, 20, stroke), 0x33000000));
        int p = dp(c, 12);
        b.setPadding(p, p, p, p);
        b.setMinimumHeight(dp(c, 44));
        b.setLayoutParams(fill(c, 10));
        return b;
    }


    /** Tombol ikon bulat 44dp. */
    static ImageView iconButton(Context c, int icon, String desc, boolean onImage, View.OnClickListener l) {
        ImageView v = new ImageView(c);
        v.setImageResource(icon);
        v.setScaleType(ImageView.ScaleType.CENTER);
        v.setContentDescription(desc);
        v.setBackground(ripple(onImage ? oval(c, GLASS, GLASS_LINE) : oval(c, 0x0FFFFFFF, 0x24FFFFFF), 0x33FFFFFF));
        v.setOnClickListener(l);
        int s = dp(c, 44);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(s, s);
        lp.leftMargin = dp(c, 10);
        v.setLayoutParams(lp);
        return v;
    }

    static GradientDrawable oval(Context c, int color, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        if (stroke != 0) g.setStroke(dp(c, 1), stroke);
        return g;
    }

    static LinearLayout row(Context c, View... views) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setLayoutParams(fill(c, 0));
        for (int i = 0; i < views.length; i++) {
            views[i].setLayoutParams(weight(c, i == 0 ? 0 : 8));
            ((LinearLayout.LayoutParams) views[i].getLayoutParams()).topMargin = dp(c, 8);
            r.addView(views[i]);
        }
        return r;
    }

    /** Panel gelap membulat. */
    static LinearLayout panel(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(round(c, PANEL, 20, 0x14FFFFFF));
        l.setLayoutParams(fill(c, 0));
        return l;
    }

    /** Baris pengaturan: label kiri, nilai kanan, bisa diketuk. */
    static LinearLayout listRow(Context c, String label, String value, int valueColor, boolean divider,
                                View.OnClickListener l) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(c, 56));
        r.setPadding(dp(c, 16), dp(c, 10), dp(c, 16), dp(c, 10));
        TextView a = t(c, label, 15, INK, 700);
        a.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(a);
        if (value != null) {
            TextView b = t(c, value, 14, valueColor, 700);
            b.setGravity(Gravity.END);
            b.setMaxWidth(dp(c, 200));
            r.addView(b);
        }
        if (l != null) {
            r.setOnClickListener(l);
            r.setBackground(ripple(null, 0x18FFFFFF));
        }
        r.setLayoutParams(fill(c, 0));
        if (divider) {
            LinearLayout w = new LinearLayout(c);
            w.setOrientation(LinearLayout.VERTICAL);
            w.addView(r);
            View d = new View(c);
            d.setBackgroundColor(DIVIDER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 1));
            lp.leftMargin = dp(c, 16);
            w.addView(d, lp);
            w.setLayoutParams(fill(c, 0));
            return w;
        }
        return r;
    }

    /** Bilah atas layar sekunder: tombol kembali + judul. */
    static LinearLayout topBar(final android.app.Activity a, String title) {
        LinearLayout h = new LinearLayout(a);
        h.setOrientation(LinearLayout.HORIZONTAL);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setPadding(dp(a, 16), dp(a, 12), dp(a, 16), dp(a, 8));
        ImageView back = iconButton(a, R.drawable.ic_back, "Kembali", false, new View.OnClickListener() {
            @Override public void onClick(View v) { a.finish(); }
        });
        ((LinearLayout.LayoutParams) back.getLayoutParams()).leftMargin = 0;
        h.addView(back);
        TextView t = t(a, title, 20, INK, 800);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = dp(a, 12);
        h.addView(t, lp);
        return h;
    }



    /**
     * Android 15+ menggambar aplikasi sampai ke balik status bar dan bar navigasi. Geser isi ke dalam
     * area aman: bilah judul (top) memanjang di balik status bar, sisanya diberi jarak.
     */
    static void applyInsets(final View root, final View top) {
        final int bl = root.getPaddingLeft(), bt = root.getPaddingTop(), br = root.getPaddingRight(),
                bb = root.getPaddingBottom();
        final int tt = top == null ? 0 : top.getPaddingTop();
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            @SuppressWarnings("deprecation")
            public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                int l = in.getSystemWindowInsetLeft(), t = in.getSystemWindowInsetTop(),
                        r = in.getSystemWindowInsetRight(), b = in.getSystemWindowInsetBottom();
                v.setPadding(bl + l, bt + (top == null ? t : 0), br + r, bb + b);
                if (top != null) top.setPadding(top.getPaddingLeft(), tt + t, top.getPaddingRight(), top.getPaddingBottom());
                return in.consumeSystemWindowInsets();
            }
        });
        root.requestApplyInsets();
    }

    /** Kolom isian gelap. */
    static EditText field(Context c, String value, String hint, boolean multi) {
        EditText e = new EditText(c);
        e.setText(value);
        e.setHint(hint);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        e.setTypeface(font(c, 500));
        e.setTextColor(INK);
        e.setHintTextColor(0xFF77718C);
        e.setBackground(round(c, NAVY, 12, 0x24FFFFFF));
        int p = dp(c, 12);
        e.setPadding(p, p, p, p);
        if (multi) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setGravity(Gravity.TOP | Gravity.START);
            e.setMinLines(3);
        } else {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            e.setSingleLine(true);
        }
        e.setLayoutParams(fill(c, 6));
        return e;
    }

    /** Gelembung omongan Mei Lin. */
    static LinearLayout bubble(Context c, String line) { return bubble(c, line, "MEI LIN"); }

    /** Gelembung omongan; name null = tanpa nama (mode tanpa karakter). */
    static LinearLayout bubble(Context c, String line, String name) {
        LinearLayout b = new LinearLayout(c);
        b.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(BUBBLE);
        float r = dp(c, 18), s = dp(c, 6);
        g.setCornerRadii(new float[]{r, r, r, r, r, r, s, s});
        b.setBackground(g);
        b.setElevation(dp(c, 8));
        b.setPadding(dp(c, 16), dp(c, 13), dp(c, 16), dp(c, 14));
        if (name != null) {
            TextView n = t(c, name, 12, NAME, 800);
            n.setLetterSpacing(0.06f);
            b.addView(n);
        }
        TextView l = t(c, line, 17, BUBBLE_INK, 700);
        l.setLineSpacing(0, 1.2f);
        l.setLayoutParams(fill(c, name == null ? 0 : 6));
        b.addView(l);
        return b;
    }

    /** Chip status: titik/ikon + teks tebal + teks redup. */
    static LinearLayout chip(Context c, int dotColor, int iconRes, String bold, String rest, int strokeColor) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8));
        r.setBackground(thinGlass(c, 999));
        if (strokeColor != 0 && strokeColor != GLASS_LINE) r.setBackground(new android.graphics.drawable.LayerDrawable(new Drawable[]{round(c, GLASS_THIN, 999, strokeColor)}));
        if (iconRes != 0) {
            ImageView i = new ImageView(c);
            i.setImageResource(iconRes);
            r.addView(i, new LinearLayout.LayoutParams(dp(c, 14), dp(c, 14)));
        } else {
            View d = new View(c);
            d.setBackground(oval(c, dotColor, 0));
            r.addView(d, new LinearLayout.LayoutParams(dp(c, 8), dp(c, 8)));
        }
        TextView a = t(c, bold, 13, INK, 700);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(c, 8);
        r.addView(a, lp);
        if (rest != null && rest.length() > 0) {
            TextView b = t(c, " · " + rest, 13, SOFT, 500);
            b.setSingleLine(true);
            b.setEllipsize(android.text.TextUtils.TruncateAt.END);
            // bobot: hanya teks ini yang menyusut bila tempatnya sempit
            r.addView(b, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        return r;
    }
}
