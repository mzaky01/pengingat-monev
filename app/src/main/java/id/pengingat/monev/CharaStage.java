package id.pengingat.monev;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.Keyframe;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

/**
 * Panggung karakter: gambar penuh yang ditata per pose, dengan pudar di bawah.
 *
 * Gambar potret 9:16 dibuat sedikit lebih lebar dari layar (OVERSCAN) supaya tepi kiri-kanan
 * yang terpotong di berkas gambar tidak pernah terlihat, walau karakter bergerak.
 * Pergantian pose: balikan kartu (gambar berputar ke samping, ditukar di tepi, berputar kembali).
 * Tidur adalah adegan kasur layar penuh (bukan potret transparan): masuk dan keluarnya ditutup awan,
 * dan "Z" melayang di atas kepalanya.
 */
final class CharaStage extends FrameLayout {
    static final float OVERSCAN = 1.08f;
    static final float RATIO = 1672f / 941f;   // tinggi : lebar gambar potret
    static final float EYE = 0.215f;           // garis mata pada gambar potret (pecahan tinggi gambar)
    /** Adegan Tidur: ukuran berkas, posisi horizontal potongan, titik "Z" dan kotak wajah (pecahan gambar). */
    static final float SCENE_W = 1080f, SCENE_H = 1935f, SCENE_FOCUS = 0.35f;
    static final float ZZ_X = 0.40f, ZZ_Y = 0.52f;

    private final FrameLayout breath, wig;
    private final ImageView upper, scene;
    private final View fade, hit, sceneScrim;
    private final FrameLayout zz;
    private final CloudView clouds;
    private final TextView[] zs = new TextView[3];
    private final float eyeFrac, fadeBelow, sqSize, sqLeft, sqTop;
    /** shown = pose yang diminta; vis = pose yang benar-benar tampil sekarang (berbeda selama transisi). */
    private int shown = -1, vis = -1;
    private boolean busy;
    private ObjectAnimator breathAnim;
    private Animator trans;
    private final java.util.ArrayList<ObjectAnimator> zAnims = new java.util.ArrayList<ObjectAnimator>();

    /**
     * eyeFrac: letak mata gambar potret (pecahan tinggi layar). fadeBelow: pudar mulai sekian pecahan tinggi
     * layar di bawah mata. sqSize/sqLeft/sqTop: tata letak gambar persegi lama (pecahan lebar/lebar/tinggi layar).
     */
    CharaStage(Context c, float eyeFrac, float fadeBelow, float sqSize, float sqLeft, float sqTop) {
        super(c);
        this.eyeFrac = eyeFrac;
        this.fadeBelow = fadeBelow;
        this.sqSize = sqSize;
        this.sqLeft = sqLeft;
        this.sqTop = sqTop;

        scene = new ImageView(c);
        scene.setScaleType(ImageView.ScaleType.MATRIX);
        scene.setImageResource(R.drawable.meilin_tidur);
        scene.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        scene.setVisibility(GONE);
        addView(scene, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        sceneScrim = new View(c);
        sceneScrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xE00E0C1E, 0x800E0C1E, 0x000E0C1E, 0x000E0C1E, 0x990E0C1E, 0xEE0E0C1E}));
        sceneScrim.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        sceneScrim.setVisibility(GONE);
        addView(sceneScrim, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        breath = new FrameLayout(c);
        wig = new FrameLayout(c);
        upper = new ImageView(c);
        upper.setScaleType(ImageView.ScaleType.FIT_CENTER);
        upper.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        upper.setCameraDistance(9000f * c.getResources().getDisplayMetrics().density);
        wig.addView(upper, new LayoutParams(10, 10));
        breath.addView(wig, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        addView(breath, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        fade = new View(c);
        fade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x0014132A, 0x8014132A, 0xF014132A, 0xFF14132A, 0xFF14132A}));
        fade.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(fade, new LayoutParams(10, 10));

        zz = new FrameLayout(c);
        zz.setVisibility(GONE);
        zz.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        String[] zt = {"z", "Z", "Z"};
        float[] zsz = {20f, 26f, 32f};
        for (int i = 0; i < 3; i++) {
            TextView t = new TextView(c);
            t.setText(zt[i]);
            t.setTextSize(zsz[i]);
            t.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC));
            t.setTextColor(0xFFFFE9F1);
            t.setShadowLayer(Ui.dp(c, 4), 0, 0, 0xCC0E0C1E);
            t.setAlpha(0f);
            zs[i] = t;
            zz.addView(t, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        }
        addView(zz, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        clouds = new CloudView(c);
        clouds.setVisibility(GONE);
        addView(clouds, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        hit = new View(c);
        hit.setClickable(true);
        addView(hit, new LayoutParams(10, 10));
    }

    static boolean animationsOn(Context c) {
        return android.provider.Settings.Global.getFloat(c.getContentResolver(),
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f;
    }

    void setOnCharaClick(OnClickListener l) { hit.setOnClickListener(l); }

    void setCharaDescription(String d) { hit.setContentDescription(d); }

    // ---------------- tata letak ----------------

    /** Kotak gambar untuk pose: {kiri, atas, lebar, tinggi} dalam piksel panggung, plus {fadeTop} di indeks 4. */
    private int[] geo(int pose, int w, int h) {
        if (pose == MeiLin.TIDUR) return new int[]{0, 0, w, h, h};
        if (MeiLin.PORTRAIT[pose]) {
            float iw = w * OVERSCAN, ih = iw * RATIO;
            float top = Math.max(eyeFrac * h - EYE * ih, h - ih);
            int t = Math.round(top);
            return new int[]{-Math.round((iw - w) / 2f), t, Math.round(iw), Math.round(ih),
                    Math.round(top + EYE * ih + fadeBelow * h)};
        }
        int size = Math.round(w * sqSize);
        int t = Math.round(h * sqTop);
        return new int[]{-Math.round(w * sqLeft), t, size, size, t + Math.round(size * 0.55f)};
    }

    /** Pemetaan adegan Tidur ke panggung: {skala, geserX, geserY}; potong tengah-kiri sesuai SCENE_FOCUS. */
    private static float[] sceneMap(int w, int h) {
        float s = Math.max(w / SCENE_W, h / SCENE_H);
        return new float[]{s, -(SCENE_W * s - w) * SCENE_FOCUS, -(SCENE_H * s - h) / 2f};
    }

    private void applySceneMatrix(int w, int h) {
        float[] m = sceneMap(w, h);
        Matrix mx = new Matrix();
        mx.postScale(m[0], m[0]);
        mx.postTranslate(m[1], m[2]);
        scene.setImageMatrix(mx);
    }

    /** Ukuran dan posisi gambar dihitung di sini, sebelum anak diukur, jadi tidak bergantung pada kapan setPose dipanggil. */
    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec), h = MeasureSpec.getSize(hSpec);
        if (w > 0 && h > 0 && vis >= 0) {
            int[] g = geo(vis, w, h);
            if (vis != MeiLin.TIDUR) fit(upper, g);
            LayoutParams fl = (LayoutParams) fade.getLayoutParams();
            fl.width = LayoutParams.MATCH_PARENT;
            fl.height = Math.max(1, h - g[4]);
            fl.gravity = Gravity.TOP | Gravity.START;
            fl.topMargin = g[4];
            LayoutParams hl = (LayoutParams) hit.getLayoutParams();
            hl.width = Math.min(g[2], w);
            hl.height = Math.max(1, h - Math.max(0, g[1]));
            hl.gravity = Gravity.TOP | Gravity.START;
            hl.topMargin = Math.max(0, g[1]);
            if (vis == MeiLin.TIDUR) {
                applySceneMatrix(w, h);
                float[] m = sceneMap(w, h);
                int zx = Math.round(m[1] + ZZ_X * SCENE_W * m[0]), zy = Math.round(m[2] + ZZ_Y * SCENE_H * m[0]);
                for (int i = 0; i < 3; i++) {
                    LayoutParams zl = (LayoutParams) zs[i].getLayoutParams();
                    zl.gravity = Gravity.TOP | Gravity.START;
                    zl.leftMargin = zx + i * Ui.dp(getContext(), 14);
                    zl.topMargin = zy - i * Ui.dp(getContext(), 6);
                }
            }
        }
        super.onMeasure(wSpec, hSpec);
    }

    private static void fit(ImageView iv, int[] g) {
        LayoutParams lp = (LayoutParams) iv.getLayoutParams();
        lp.width = g[2];
        lp.height = g[3];
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.leftMargin = g[0];
        lp.topMargin = g[1];
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        breath.setPivotX(w / 2f);
        breath.setPivotY(h);
        wig.setPivotX(w / 2f);
        wig.setPivotY(h);
        scene.setPivotX(w / 2f);
        scene.setPivotY(h / 2f);
    }

    // ---------------- pose ----------------

    /** Tampilkan gambar untuk pose p tanpa animasi: atur layer mana yang terlihat. */
    private void showNow(int p) {
        vis = p;
        boolean sleep = p == MeiLin.TIDUR;
        scene.setVisibility(sleep ? VISIBLE : GONE);
        sceneScrim.setVisibility(sleep ? VISIBLE : GONE);
        breath.setVisibility(sleep ? GONE : VISIBLE);
        fade.setVisibility(sleep ? GONE : VISIBLE);
        zz.setVisibility(sleep ? VISIBLE : GONE);
        if (!sleep) upper.setImageResource(MeiLin.FULL[p]);
        upper.setRotationY(0f);
        if (sleep) startZ(); else stopZ();
        requestLayout();
    }

    /**
     * Tampilkan pose. Bila berganti dan animate: balikan kartu antar pose biasa, awan untuk masuk atau
     * keluar dari Tidur. Selama transisi berjalan, permintaan baru hanya dicatat; transisi berikutnya menyusul.
     */
    void setPose(int pose, boolean animate) {
        if (pose == shown && !busy) return;
        shown = pose;
        if (!animate || vis < 0) {
            cancelTrans();
            showNow(pose);
            return;
        }
        if (busy) return;
        if (vis != shown) start();
    }

    private void cancelTrans() {
        if (trans != null) { trans.cancel(); trans = null; }
        busy = false;
        clouds.setVisibility(GONE);
        upper.setRotationY(0f);
    }

    private void done() {
        busy = false;
        trans = null;
        if (vis != shown) start();
    }

    private void start() {
        busy = true;
        if (vis == MeiLin.TIDUR || shown == MeiLin.TIDUR) cloud(); else flip();
    }

    /** Balikan kartu: putar sampai tipis, tukar gambar, putar kembali dengan sedikit pantulan. */
    private void flip() {
        ObjectAnimator a = ObjectAnimator.ofFloat(upper, ROTATION_Y, upper.getRotationY(), 90f);
        a.setDuration(160);
        a.setInterpolator(new AccelerateInterpolator());
        a.addListener(new AnimatorListenerAdapter() {
            boolean cancelled;
            @Override public void onAnimationCancel(Animator an) { cancelled = true; }
            @Override public void onAnimationEnd(Animator an) {
                if (cancelled) return;
                showNow(shown);
                upper.setRotationY(-90f);
                ObjectAnimator b = ObjectAnimator.ofFloat(upper, ROTATION_Y, -90f, 0f);
                b.setDuration(220);
                b.setInterpolator(new OvershootInterpolator(1.2f));
                b.addListener(new AnimatorListenerAdapter() {
                    boolean cancelled2;
                    @Override public void onAnimationCancel(Animator an2) { cancelled2 = true; }
                    @Override public void onAnimationEnd(Animator an2) {
                        if (cancelled2) return;
                        upper.setRotationY(0f);
                        done();
                    }
                });
                trans = b;
                b.start();
            }
        });
        trans = a;
        a.start();
    }

    /** Awan menutup layar, gambar ditukar di baliknya, awan membuka lagi. */
    private void cloud() {
        clouds.setVisibility(VISIBLE);
        ValueAnimator in = ValueAnimator.ofFloat(0f, 1f);
        in.setDuration(300);
        in.setInterpolator(new AccelerateDecelerateInterpolator());
        in.addUpdateListener(clouds);
        in.addListener(new AnimatorListenerAdapter() {
            boolean cancelled;
            @Override public void onAnimationCancel(Animator an) { cancelled = true; }
            @Override public void onAnimationEnd(Animator an) {
                if (cancelled) return;
                showNow(shown);
                ValueAnimator out = ValueAnimator.ofFloat(1f, 0f);
                out.setDuration(380);
                out.setStartDelay(60);
                out.setInterpolator(new DecelerateInterpolator());
                out.addUpdateListener(clouds);
                out.addListener(new AnimatorListenerAdapter() {
                    boolean cancelled2;
                    @Override public void onAnimationCancel(Animator an2) { cancelled2 = true; }
                    @Override public void onAnimationEnd(Animator an2) {
                        if (cancelled2) return;
                        clouds.setVisibility(GONE);
                        done();
                    }
                });
                trans = out;
                out.start();
            }
        });
        trans = in;
        in.start();
    }

    // ---------------- Z melayang ----------------

    private void startZ() {
        stopZ();
        for (int i = 0; i < 3; i++) {
            TextView t = zs[i];
            if (!animationsOn(getContext())) { t.setAlpha(0.85f); continue; }
            Keyframe a0 = Keyframe.ofFloat(0f, 0f), a1 = Keyframe.ofFloat(0.2f, 0.95f),
                    a2 = Keyframe.ofFloat(0.75f, 0.95f), a3 = Keyframe.ofFloat(1f, 0f);
            ObjectAnimator o = ObjectAnimator.ofPropertyValuesHolder(t,
                    PropertyValuesHolder.ofKeyframe(ALPHA, a0, a1, a2, a3),
                    PropertyValuesHolder.ofFloat(TRANSLATION_Y, 0f, -Ui.dp(getContext(), 96)),
                    PropertyValuesHolder.ofFloat(TRANSLATION_X, 0f, Ui.dp(getContext(), 22)),
                    PropertyValuesHolder.ofFloat(SCALE_X, 0.6f, 1.25f),
                    PropertyValuesHolder.ofFloat(SCALE_Y, 0.6f, 1.25f));
            o.setDuration(3000);
            o.setStartDelay(i * 1000L);
            o.setRepeatCount(ValueAnimator.INFINITE);
            o.setInterpolator(new android.view.animation.LinearInterpolator());
            zAnims.add(o);
            o.start();
        }
    }

    private void stopZ() {
        for (ObjectAnimator o : zAnims) o.cancel();
        zAnims.clear();
        for (TextView t : zs) {
            t.setAlpha(0f);
            t.setTranslationX(0f);
            t.setTranslationY(0f);
            t.setScaleX(1f);
            t.setScaleY(1f);
        }
    }

    // ---------------- awan ----------------

    /** Awan lembut digambar lewat kode: gumpalan melingkar bergradasi yang menyapu masuk dari kiri dan kanan. */
    private static final class CloudView extends View implements ValueAnimator.AnimatorUpdateListener {
        private static final int ROWS = 9;
        private float p;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RadialGradient grad = new RadialGradient(0f, 0f, 1f,
                new int[]{0xFFF6ECF4, 0xF2F0DEEC, 0x00F0DEEC}, new float[]{0f, 0.58f, 1f}, Shader.TileMode.CLAMP);

        CloudView(Context c) {
            super(c);
            paint.setShader(grad);
            setClickable(true);   // menelan ketukan selama menutup
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override public void onAnimationUpdate(ValueAnimator a) {
            p = (Float) a.getAnimatedValue();
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            if (w == 0 || h == 0 || p <= 0f) return;
            float r = w * 0.62f;
            for (int row = 0; row < ROWS; row++) {
                float pr = Math.max(0f, Math.min(1f, (p - row * 0.035f) / 0.72f));
                if (pr <= 0f) continue;
                float e = 1f - (1f - pr) * (1f - pr);
                float dir = row % 2 == 0 ? -1f : 1f;
                float y = h * row / (ROWS - 1f);
                float[] xs = row % 2 == 0 ? new float[]{0.12f, 0.5f, 0.88f} : new float[]{0f, 0.33f, 0.67f, 1f};
                paint.setAlpha(Math.round(255 * Math.min(1f, pr * 1.8f)));
                for (float fx : xs) {
                    float x = w * fx + dir * (1f - e) * w * 1.3f;
                    c.save();
                    c.translate(x, y);
                    c.scale(r, r);
                    c.drawCircle(0f, 0f, 1f, paint);
                    c.restore();
                }
            }
        }
    }

    // ---------------- gerak ----------------

    /** Gerak napas pelan. Ikut setelan animasi sistem. */
    void startBreathing() {
        if (!animationsOn(getContext())) return;
        if (breathAnim == null) {
            breathAnim = ObjectAnimator.ofPropertyValuesHolder(breath,
                    PropertyValuesHolder.ofFloat(SCALE_X, 1f, 1.008f),
                    PropertyValuesHolder.ofFloat(SCALE_Y, 1f, 1.016f),
                    PropertyValuesHolder.ofFloat(TRANSLATION_Y, 0f, -Ui.dp(getContext(), 3)));
            breathAnim.setDuration(2600);
            breathAnim.setRepeatCount(ValueAnimator.INFINITE);
            breathAnim.setRepeatMode(ValueAnimator.REVERSE);
            breathAnim.setInterpolator(new AccelerateDecelerateInterpolator());
        }
        if (!breathAnim.isStarted()) breathAnim.start();
    }

    void stopBreathing() {
        if (breathAnim != null) breathAnim.cancel();
        breath.setScaleX(1f);
        breath.setScaleY(1f);
        breath.setTranslationY(0f);
    }

    /**
     * Gerak sentuhan: geser ke samping sedikit dan membesar sedikit (bukan memutar), tingkat 0 halus, 1 sedang, 2 kuat.
     * Gambar sudah lebih lebar dari layar, jadi tepinya tidak terlihat. Jarak geser dibatasi di dalam sisa lebar itu.
     */
    void wiggle(int intensity) {
        if (!animationsOn(getContext())) return;
        if (vis == MeiLin.TIDUR) {   // adegan penuh: denyut kecil saja (skala tak pernah di bawah 1, jadi tak ada celah)
            ObjectAnimator z = ObjectAnimator.ofPropertyValuesHolder(scene,
                    PropertyValuesHolder.ofFloat(SCALE_X, 1f, 1.025f, 1f),
                    PropertyValuesHolder.ofFloat(SCALE_Y, 1f, 1.025f, 1f));
            z.setDuration(420);
            z.start();
            return;
        }
        float a = Ui.dp(getContext(), intensity == 0 ? 2 : (intensity == 1 ? 4 : 3));
        float sc = intensity == 0 ? 1.006f : (intensity == 1 ? 1.012f : 1.016f);
        ObjectAnimator w = ObjectAnimator.ofPropertyValuesHolder(wig,
                PropertyValuesHolder.ofFloat(TRANSLATION_X, 0f, -a, a, -a / 2f, 0f),
                PropertyValuesHolder.ofFloat(SCALE_X, 1f, sc, 1f),
                PropertyValuesHolder.ofFloat(SCALE_Y, 1f, sc, 1f));
        w.setDuration(intensity == 2 ? 520 : 340);
        w.start();
    }

    /** Karakter menghilang pelan (saat pergi). */
    void fadeOut(long ms, final Runnable done) {
        if (!animationsOn(getContext())) {
            if (done != null) done.run();
            return;
        }
        scene.animate().alpha(0f).setDuration(ms).start();
        sceneScrim.animate().alpha(0f).setDuration(ms).start();
        zz.animate().alpha(0f).setDuration(ms).start();
        breath.animate().alpha(0f).setDuration(ms).withEndAction(done).start();
    }

    /** Pulihkan setelah fadeOut. */
    void restore() {
        breath.animate().cancel();
        breath.setAlpha(1f);
        for (View v : new View[]{scene, sceneScrim, zz}) {
            v.animate().cancel();
            v.setAlpha(1f);
        }
        scene.setScaleX(1f);
        scene.setScaleY(1f);
        wig.setTranslationX(0f);
        wig.setScaleX(1f);
        wig.setScaleY(1f);
    }

    @Override
    protected void onDetachedFromWindow() {
        stopBreathing();
        stopZ();
        if (trans != null) { trans.cancel(); trans = null; }
        busy = false;
        clouds.setVisibility(GONE);
        upper.setRotationY(0f);
        if (shown >= 0 && vis != shown) showNow(shown);
        super.onDetachedFromWindow();
    }
}
