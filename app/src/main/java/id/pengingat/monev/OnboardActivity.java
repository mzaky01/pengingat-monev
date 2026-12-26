package id.pengingat.monev;

import id.pengingat.monev.core.Plan;
import android.app.Activity;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.TimePicker;


/** Perkenalan pertama: Mei Lin memandu login Monev, jam biasanya, dan izin alarm. */
public class OnboardActivity extends Activity {
    private int step;
    private FrameLayout frame;
    private CharaStage stage;
    private LinearLayout content;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b != null) step = b.getInt("step");
        frame = new FrameLayout(this);
        frame.setBackgroundColor(Ui.NAVY);
        ImageView bg = new ImageView(this);
        bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bg.setImageResource(MeiLin.night(System.currentTimeMillis()) ? R.drawable.bg_malam : R.drawable.bg_siang);
        frame.addView(bg, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        View scrim = new View(this);
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xB80E0C1E, 0x1A0E0C1E, 0x000E0C1E, 0x660E0C1E, 0xE60E0C1E, 0xF50E0C1E}));
        frame.addView(scrim, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        stage = new CharaStage(this, 0.40f, 0.20f, 1.2f, 0.10f, 0.24f);
        stage.setOnCharaClick(null);
        frame.addView(stage, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        content.setPadding(p, Ui.dp(this, 24), p, Ui.dp(this, 20));
        frame.addView(content, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(frame);
        Ui.applyInsets(content, null);
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                    new android.window.OnBackInvokedCallback() {
                        @Override public void onBackInvoked() { goBack(); }
                    });
        }
    }

    private void goBack() {
        if (step > 0) { step--; if (step == 1 && Store.token(this) != null) step--; render(); } else finishOnboarding();
    }

    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("step", step); }

    @Override
    protected void onResume() {
        super.onResume();
        if (step == 1 && Store.token(this) != null) step++;   // sudah login: langsung ke langkah berikutnya
        render();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() { goBack(); }

    /** Langkah izin kosong bila tidak ada masalah izin dan semua baris izin HP sudah diatur. */
    private boolean permStepEmpty() {
        for (CekActivity.Issue is : CekActivity.issues(this)) if (!is.login) return false;
        return CekActivity.pendingRows(this) == 0;
    }

    private void render() {
        content.removeAllViews();
        int[] poses = {MeiLin.SENYUM, MeiLin.BINGUNG, MeiLin.NETRAL, MeiLin.NETRAL};
        stage.setPose(poses[step], CharaStage.animationsOn(this));
        stage.setCharaDescription(MeiLin.POSE_DESC[poses[step]]);

        TextView dots = Ui.t(this, (step + 1) + " dari 4", 13, Ui.SOFT, 700);
        content.addView(dots);
        String[] lines = {
                "Halo, aku Mei Lin. Tugasku memastikan Monev-mu nggak bolong lagi.",
                "Login Monev sekali di sini. Dari situ aku tahu tanggal magangmu, hari libur, dan apakah kamu sudah isi.",
                "Biasanya kamu isi Monev jam berapa? Aku mulai mengingatkan di jam itu.",
                "Beberapa izin perlu diatur supaya alarm dan notifikasi tidak telat."};
        LinearLayout bubble = Ui.bubble(this, lines[step]);
        ((TextView) bubble.getChildAt(1)).setMaxWidth(Ui.dp(this, 270));
        bubble.setLayoutParams(Ui.wrap(this, 14));
        content.addView(bubble);
        content.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));

        if (step == 0) {
            TextView disc = Ui.t(this, "Dibuat oleh Zaky untuk membantu mengingatkan.",
                    13, Ui.DIM, 500);
            disc.setLayoutParams(Ui.fill(this, 0));
            disc.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), Ui.dp(this, 12));
            content.addView(disc);
            content.addView(Ui.primary(this, "Lanjut", next()));
        } else if (step == 1) {
            content.addView(Ui.primary(this, "Login Monev", new View.OnClickListener() {
                @Override public void onClick(View v) { startActivity(new Intent(OnboardActivity.this, MonevActivity.class)); }
            }));
            content.addView(Ui.ghost(this, "Nanti saja", Ui.SOFT, next()));
        } else if (step == 2) {
            final int m = Store.usualMinute(this);
            content.addView(Ui.glass(this, "Biasanya jam " + Plan2.clock(m), new View.OnClickListener() {
                @Override public void onClick(View v) {
                    new TimePickerDialog(OnboardActivity.this, new TimePickerDialog.OnTimeSetListener() {
                        @Override public void onTimeSet(TimePicker tp, int h, int min) {
                            int t = h * 60 + min;
                            if (t < id.pengingat.monev.core.Phase.USUAL_MIN || t > id.pengingat.monev.core.Phase.USUAL_MAX) {
                                android.widget.Toast.makeText(OnboardActivity.this, "Pilih antara 11.00 dan 20.30.", android.widget.Toast.LENGTH_LONG).show();
                            }
                            Store.setUsualMinute(OnboardActivity.this, t);
                            App.changed(OnboardActivity.this);
                            render();
                        }
                    }, m / 60, m % 60, true).show();
                }
            }));
            content.addView(Ui.primary(this, "Lanjut", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (permStepEmpty()) { finishOnboarding(); return; }   // semua izin beres: langkah terakhir dilewati
                    step++;
                    render();
                }
            }));
        } else {
            Button fix = Ui.glass(this, "Atur alarm dan notifikasi", new View.OnClickListener() {
                @Override public void onClick(View v) { startActivity(new Intent(OnboardActivity.this, CekActivity.class)); }
            });
            content.addView(fix);
            content.addView(Ui.primary(this, "Selesai", new View.OnClickListener() {
                @Override public void onClick(View v) { finishOnboarding(); }
            }));
        }
    }

    private View.OnClickListener next() {
        return new View.OnClickListener() {
            @Override public void onClick(View v) {
                step++;
                if (step == 1 && Store.token(OnboardActivity.this) != null) step++;
                render();
            }
        };
    }

    private void finishOnboarding() {
        Store.sp(this).edit().putBoolean("onboarded", true).apply();
        finish();
    }

    /** Format jam 21.00. */
    private static final class Plan2 {
        static String clock(int m) { return Plan.fmtMinute(m).replace(':', '.'); }
    }
}
