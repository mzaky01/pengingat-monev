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

import java.util.List;

/** Perkenalan pertama: Mei Lin memandu tanggal magang, jam biasanya, izin alarm, dan login Monev. */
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
        if (step > 0) { step--; if (step == 3 && permStepEmpty()) step--; render(); } else finishOnboarding();
    }

    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("step", step); }

    @Override protected void onResume() { super.onResume(); render(); }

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
        int[] poses = {MeiLin.SENYUM, MeiLin.BINGUNG, MeiLin.NETRAL, MeiLin.NETRAL, MeiLin.NETRAL};
        stage.setPose(poses[step], CharaStage.animationsOn(this));
        stage.setCharaDescription(MeiLin.POSE_DESC[poses[step]]);

        TextView dots = Ui.t(this, (step + 1) + " dari 5", 13, Ui.SOFT, 700);
        content.addView(dots);
        String[] lines = {
                "Halo, aku Mei Lin. Tugasku memastikan Monev-mu nggak bolong lagi.",
                "Magangmu mulai dan selesai tanggal berapa? Di luar tanggal itu aku nggak akan bunyi.",
                "Biasanya kamu isi Monev jam berapa? Aku mulai mengingatkan di jam itu.",
                "Beberapa izin perlu diatur supaya alarm dan notifikasi tidak telat.",
                "Terakhir, login Monev sekali di sini. Habis itu aku bisa ngecek sendiri apakah kamu sudah isi."};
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
            Runnable again = new Runnable() { @Override public void run() { render(); } };
            String st = Store.get(this, Store.K_START, Store.DEF_START), en = Store.get(this, Store.K_END, Store.DEF_END);
            content.addView(dateButton("Mulai", st, Store.K_START, Store.DEF_START, again));
            content.addView(dateButton("Selesai", en, Store.K_END, Store.DEF_END, again));
            content.addView(Ui.primary(this, "Lanjut", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    // simpan nilai yang tampil walau tidak diubah, supaya jelas sudah dipilih
                    Store.sp(OnboardActivity.this).edit()
                            .putString(Store.K_START, Store.get(OnboardActivity.this, Store.K_START, Store.DEF_START))
                            .putString(Store.K_END, Store.get(OnboardActivity.this, Store.K_END, Store.DEF_END)).apply();
                    App.changed(OnboardActivity.this);
                    step++;
                    render();
                }
            }));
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
            content.addView(Ui.primary(this, "Lanjut", next()));
        } else if (step == 3) {
            // Langkah ini hanya izin. Login Monev dibahas di langkah terakhir, jangan dua kali.
            List<CekActivity.Issue> list = new java.util.ArrayList<CekActivity.Issue>();
            for (CekActivity.Issue is : CekActivity.issues(this)) if (!is.login) list.add(is);
            int rows = CekActivity.pendingRows(this);
            if (list.isEmpty() && rows == 0) {
                step++;   // semua beres: lewati langkah ini
                render();
                return;
            }
            Button fix = Ui.glass(this, "Atur alarm dan notifikasi", new View.OnClickListener() {
                @Override public void onClick(View v) { startActivity(new Intent(OnboardActivity.this, CekActivity.class)); }
            });
            content.addView(fix);
            content.addView(Ui.primary(this, "Lanjut dulu", next()));
        } else {
            content.addView(Ui.primary(this, "Login Monev", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    finishOnboarding();
                    startActivity(new Intent(OnboardActivity.this, MonevActivity.class));
                }
            }));
            Button later = Ui.ghost(this, "Nanti saja", Ui.SOFT, new View.OnClickListener() {
                @Override public void onClick(View v) { finishOnboarding(); }
            });
            content.addView(later);
        }
    }

    private Button dateButton(String label, String date, final String key, final String def, final Runnable done) {
        String shown = Plan.isDate(date) ? SettingsActivity.niceDate(date) : "pilih tanggal";
        return Ui.glass(this, label + ": " + shown, new View.OnClickListener() {
            @Override public void onClick(View v) { SettingsActivity.pickDate(OnboardActivity.this, key, def, done); }
        });
    }

    private View.OnClickListener next() {
        return new View.OnClickListener() {
            @Override public void onClick(View v) { step++; render(); }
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
