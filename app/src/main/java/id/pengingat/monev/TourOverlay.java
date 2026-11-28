package id.pengingat.monev;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * Panduan interaktif: layar digelapkan, satu bagian disorot, lalu kartu kecil menjelaskan fungsinya.
 * Lanjut ke langkah berikutnya, atau Lewati kapan saja.
 */
final class TourOverlay extends FrameLayout {
    static final class Step {
        final View target;      // bagian yang disorot (boleh null bila memakai rect)
        View target2;           // bila ada: sorotan mencakup target dan target2 sekaligus
        final RectF rect;       // sorotan manual dalam koordinat overlay (boleh null)
        final boolean round;    // true = sorotan bulat/pil, false = sudut membulat 16dp
        final String title, body;

        Step(View target, RectF rect, boolean round, String title, String body) {
            this.target = target;
            this.rect = rect;
            this.round = round;
            this.title = title;
            this.body = body;
        }

        Step also(View other) { this.target2 = other; return this; }
    }

    interface End { void onEnd(); }

    private final List<Step> steps;
    private final End end;
    private int i;
    private RectF hole;
    private float holeR;
    private ValueAnimator anim;
    private final Paint clear = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final LinearLayout card;
    private final TextView count, title, body;
    private final Button next;

    TourOverlay(Context c, List<Step> steps, End end) {
        super(c);
        this.steps = steps;
        this.end = end;
        setWillNotDraw(false);
        setLayerType(LAYER_TYPE_HARDWARE, null);
        setClickable(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        clear.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(Ui.dp(c, 1.5f));
        ring.setColor((0xB0 << 24) | (Ui.AMBER & 0xFFFFFF));

        card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(c, (0xFF << 24) | (Ui.PANEL & 0xFFFFFF), 20, Ui.GLASS_LINE));
                card.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        int p = Ui.dp(c, 18);
        card.setPadding(p, p, p, Ui.dp(c, 10));
        count = Ui.t(c, "", 12, Ui.AMBER, 800);
        count.setLetterSpacing(0.06f);
        card.addView(count);
        title = Ui.t(c, "", 19, Ui.INK, 800);
        title.setLayoutParams(Ui.fill(c, 4));
        card.addView(title);
        body = Ui.t(c, "", 15, Ui.SOFT, 500);
        body.setLineSpacing(0, 1.18f);
        body.setLayoutParams(Ui.fill(c, 8));
        card.addView(body);
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        Button skip = Ui.ghost(c, "Lewati", Ui.SOFT, new OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        skip.setIncludeFontPadding(false);
        skip.setGravity(Gravity.CENTER);
        skip.setMinWidth(0);
        skip.setTextSize(14);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(c, 44));
        sl.setMarginStart(-Ui.dp(c, 12));
        skip.setLayoutParams(sl);
        row.addView(skip);
        next = Ui.primary(c, "Lanjut", new OnClickListener() {
            @Override public void onClick(View v) {
                if (i + 1 >= TourOverlay.this.steps.size()) finish();
                else { i++; show(); }
            }
        });
        next.setIncludeFontPadding(false);
        next.setGravity(Gravity.CENTER);
        next.setMinWidth(0);
        next.setMinHeight(0);
        next.setMinimumHeight(0);
        next.setTextSize(15);
        next.setTypeface(next.getTypeface(), android.graphics.Typeface.BOLD);
        next.setBackground(Ui.round(c, Ui.AMBER, 22, 0));
        row.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1f));
        next.setPadding(Ui.dp(c, 22), 0, Ui.dp(c, 22), 0);
        row.addView(next, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(c, 44)));
        LinearLayout.LayoutParams rl = Ui.fill(c, 10);
        card.addView(row, rl);
        addView(card, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    /** Mulai dari langkah pertama (dipanggil setelah overlay terpasang dan punya ukuran). */
    void begin() {
        i = 0;
        if (CharaStage.animationsOn(getContext())) {
            setAlpha(0f);
            animate().alpha(1f).setDuration(250).start();
        }
        show();
    }

    boolean running() { return getParent() != null; }

    void finish() {
        if (anim != null) anim.cancel();
        if (getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup) getParent()).removeView(this);
        if (end != null) end.onEnd();
    }

    private void show() {
        if (getWidth() == 0 || getHeight() == 0) {
            post(new Runnable() { @Override public void run() { show(); } });
            return;
        }
        Step s = steps.get(i);
        count.setText((i + 1) + "/" + steps.size());
        title.setText(s.title);
        body.setText(s.body);
        boolean last = i + 1 >= steps.size();
        next.setText(last ? "Selesai" : "Lanjut");
        next.setContentDescription(last ? "Tutup panduan" : "Langkah berikutnya");

        RectF to = null;
        if (s.rect != null) {
            to = new RectF(s.rect);
        } else if (s.target != null && s.target.getWidth() > 0) {
            int[] a = new int[2], b = new int[2];
            s.target.getLocationInWindow(a);
            getLocationInWindow(b);
            float pad = Ui.dp(getContext(), 6);
            to = new RectF(a[0] - b[0] - pad, a[1] - b[1] - pad,
                    a[0] - b[0] + s.target.getWidth() + pad, a[1] - b[1] + s.target.getHeight() + pad);
            if (s.target2 != null && s.target2.getWidth() > 0) {
                int[] c2 = new int[2];
                s.target2.getLocationInWindow(c2);
                to.union(c2[0] - b[0] - pad, c2[1] - b[1] - pad,
                        c2[0] - b[0] + s.target2.getWidth() + pad, c2[1] - b[1] + s.target2.getHeight() + pad);
            }
        }
        float toR = to == null ? 0f : (s.round ? to.height() / 2f : Ui.dp(getContext(), 24));

        int w = getWidth(), h = getHeight();
        int side = Ui.dp(getContext(), 20);
        card.measure(MeasureSpec.makeMeasureSpec(w - 2 * side, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        int ch = card.getMeasuredHeight();
        int gap = Ui.dp(getContext(), 16), edge = Ui.dp(getContext(), 24);
        int top;
        if (to == null) top = (h - ch) / 2;
        else if (to.centerY() < h / 2f) top = Math.max(Math.round(to.bottom) + gap, Math.round(h * 0.42f));
        else top = Math.round(to.top) - gap - ch;
        top = Math.max(edge, Math.min(top, h - ch - edge));
        LayoutParams lp = (LayoutParams) card.getLayoutParams();
        float oldTop = lp.topMargin + card.getTranslationY();
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.leftMargin = side;
        lp.rightMargin = side;
        lp.topMargin = top;
        card.setLayoutParams(lp);

        if (anim != null) anim.cancel();
        final RectF from = hole == null ? null : new RectF(hole);
        final float fromR = holeR;
        final RectF dest = to;
        final float destR = toR;
        if (!CharaStage.animationsOn(getContext()) || from == null || dest == null) {
            hole = dest;
            holeR = destR;
            card.setTranslationY(0f);
            title.setAlpha(1f);
            body.setAlpha(1f);
            invalidate();
            return;
        }
        // sorotan bergeser dan berubah bentuk pelan, kartu meluncur ke tempat baru, teksnya muncul pelan
        final float ty0 = oldTop - top;
        card.setTranslationY(ty0);
        title.setAlpha(0f);
        body.setAlpha(0f);
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(320);
        anim.setInterpolator(new DecelerateInterpolator(1.6f));
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                float f = (Float) a.getAnimatedValue();
                hole = new RectF(from.left + (dest.left - from.left) * f, from.top + (dest.top - from.top) * f,
                        from.right + (dest.right - from.right) * f, from.bottom + (dest.bottom - from.bottom) * f);
                holeR = fromR + (destR - fromR) * f;
                card.setTranslationY(ty0 * (1f - f));
                float t = Math.max(0f, (f - 0.25f) / 0.75f);
                title.setAlpha(t);
                body.setAlpha(t);
                invalidate();
            }
        });
        anim.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawColor(0x960E0C1E);
        if (hole != null) {
            canvas.drawRoundRect(hole, holeR, holeR, clear);
            canvas.drawRoundRect(hole, holeR, holeR, ring);
        }
    }
}
