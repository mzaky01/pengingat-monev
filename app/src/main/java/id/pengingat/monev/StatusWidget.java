package id.pengingat.monev;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.util.SizeF;
import android.view.View;
import android.widget.RemoteViews;

import id.pengingat.monev.core.WidgetGeo;

import java.util.HashMap;
import java.util.Map;

/** Widget status. 2×1: wajah + status. 2×2: karakter + chip. 3×2: karakter + kalimat pendek + status. 4×2: ditambah tombol Isi. */
public class StatusWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        update(c, m, ids);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle opts) {
        update(c, m, new int[]{id});
    }

    static void updateAll(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            if (m == null) return;
            int[] ids = m.getAppWidgetIds(new ComponentName(c, StatusWidget.class));
            if (ids != null && ids.length > 0) update(c, m, ids);
        } catch (RuntimeException e) {
            // widget tak bisa diperbarui sekarang: pembaruan berikutnya mencoba lagi
        }
    }

    static void update(Context c, AppWidgetManager m, int[] ids) {
        long now = System.currentTimeMillis();
        DayState s = DayState.of(c, now);
        for (int id : ids) {
            RemoteViews rv;
            if (Build.VERSION.SDK_INT >= 31) {
                Map<SizeF, RemoteViews> map = new HashMap<SizeF, RemoteViews>();
                map.put(new SizeF(100f, 40f), build(c, s, now, WidgetGeo.ROW));
                map.put(new SizeF(100f, 100f), build(c, s, now, WidgetGeo.SMALL));
                map.put(new SizeF(WidgetGeo.MEDIUM_MIN_DP, 100f), build(c, s, now, WidgetGeo.MEDIUM));
                map.put(new SizeF(WidgetGeo.WIDE_MIN_DP, 100f), build(c, s, now, WidgetGeo.WIDE));
                rv = new RemoteViews(map);
            } else {
                Bundle o = m.getAppWidgetOptions(id);
                int minW = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
                int minH = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
                int cls = WidgetGeo.sizeClass(minW, minH);
                rv = build(c, s, now, cls);
            }
            m.updateAppWidget(id, rv);
        }
    }

    /** Pilih tampilan: kartu navy bersih tanpa karakter, atau tampilan karakter per ukuran. */
    private static RemoteViews build(Context c, DayState s, long now, int cls) {
        if (cls == WidgetGeo.ROW) return row(c, s, now);
        if (!MeiLin.useChar(c)) return plain(c, s, now, cls);
        return cls == WidgetGeo.WIDE ? wide(c, s, now) : (cls == WidgetGeo.MEDIUM ? medium(c, s, now) : small(c, s, now));
    }

    /** Tanpa karakter: kartu navy, status besar, keterangan kecil, titik berwarna. Tanpa latar pemandangan. */
    private static RemoteViews plain(Context c, DayState s, long now, int cls) {
        int layout = cls == WidgetGeo.WIDE ? R.layout.widget_plain_wide
                : (cls == WidgetGeo.MEDIUM ? R.layout.widget_plain_medium : R.layout.widget_plain_small);
        RemoteViews rv = new RemoteViews(c.getPackageName(), layout);
        String[] t = WidgetGeo.plain(cls, s.pending, s.done, s.chipBold, s.chipRest, DayState.streak(c, now));
        rv.setImageViewResource(R.id.w_dot, s.pending ? R.drawable.w_dot_amber
                : (s.done ? R.drawable.w_dot_mint : R.drawable.w_dot_gray));
        rv.setTextViewText(R.id.w_main, t[0]);
        rv.setTextViewText(R.id.w_sub, t[1]);
        rv.setViewVisibility(R.id.w_sub, t[1].length() > 0 ? View.VISIBLE : View.GONE);
        rv.setOnClickPendingIntent(R.id.w_root, tap(c, s));
        if (cls == WidgetGeo.WIDE) {
            rv.setViewVisibility(R.id.w_btn, s.pending ? View.VISIBLE : View.GONE);
            if (s.pending) rv.setOnClickPendingIntent(R.id.w_btn, tap(c, s));
        }
        return rv;
    }

    /** Satu baris (2x1): status besar + keterangan; dengan karakter, wajah Mei Lin di kiri. Seluruh widget bisa diketuk. */
    private static RemoteViews row(Context c, DayState s, long now) {
        boolean withChar = MeiLin.useChar(c);
        RemoteViews rv = new RemoteViews(c.getPackageName(), withChar ? R.layout.widget_row : R.layout.widget_plain_row);
        String[] t = WidgetGeo.plain(WidgetGeo.ROW, s.pending, s.done, s.chipBold, s.chipRest, 0);
        rv.setImageViewResource(R.id.w_dot, s.pending ? R.drawable.w_dot_amber
                : (s.done ? R.drawable.w_dot_mint : R.drawable.w_dot_gray));
        rv.setTextViewText(R.id.w_main, t[0]);
        rv.setTextViewText(R.id.w_sub, t[1]);
        rv.setViewVisibility(R.id.w_sub, t[1].length() > 0 ? View.VISIBLE : View.GONE);
        if (withChar) {
            rv.setImageViewResource(R.id.w_bg, MeiLin.night(now) ? R.drawable.wbg_malam : R.drawable.wbg_siang);
            int pose = MeiLin.pose(c, s, now);
            try {
                android.graphics.Bitmap full = android.graphics.BitmapFactory.decodeResource(c.getResources(), MeiLin.BUST[pose]);
                if (full != null) {
                    int w = full.getWidth(), h = full.getHeight();
                    int cx = Math.round(w * 0.14f), cy = Math.round(h * 0.14f);
                    android.graphics.Bitmap face = android.graphics.Bitmap.createBitmap(full, cx, cy,
                            Math.round(w * 0.72f), Math.round(h * 0.58f));
                    rv.setImageViewBitmap(R.id.w_char, face);
                } else {
                    rv.setImageViewResource(R.id.w_char, MeiLin.BUST[pose]);
                }
            } catch (RuntimeException e) {
                rv.setImageViewResource(R.id.w_char, MeiLin.BUST[pose]);
            }
            rv.setContentDescription(R.id.w_char, MeiLin.POSE_DESC[pose]);
        }
        rv.setOnClickPendingIntent(R.id.w_root, tap(c, s));
        return rv;
    }

    private static PendingIntent tap(Context c, DayState s) {
        Intent target = s.pending ? Notifs.openMonevIntent(c)
                : new Intent(c, MainActivity.class).setAction(Intent.ACTION_MAIN).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(c, s.pending ? 20 : 21, target,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static void common(Context c, RemoteViews rv, DayState s, long now) {
        rv.setImageViewResource(R.id.w_bg, MeiLin.night(now) ? R.drawable.wbg_malam : R.drawable.wbg_siang);
        if (MeiLin.useChar(c)) {
            int pose = MeiLin.pose(c, s, now);
            rv.setViewVisibility(R.id.w_char, View.VISIBLE);
            rv.setImageViewResource(R.id.w_char, MeiLin.BUST[pose]);
            rv.setContentDescription(R.id.w_char, MeiLin.POSE_DESC[pose]);
        } else {
            rv.setViewVisibility(R.id.w_char, View.GONE);
        }
        rv.setImageViewResource(R.id.w_dot, s.pending ? R.drawable.w_dot_amber
                : (s.done ? R.drawable.w_dot_mint : R.drawable.w_dot_gray));
        rv.setOnClickPendingIntent(R.id.w_root, tap(c, s));
    }

    private static RemoteViews small(Context c, DayState s, long now) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_small);
        common(c, rv, s, now);
        rv.setTextViewText(R.id.w_bubble, MeiLin.homeShort(c, s, now));
        rv.setTextViewText(R.id.w_chip, s.pending ? "Belum" : (s.done ? "Sudah" : s.chipBold));
        return rv;
    }

    /** Pakai kalimat penuh bila muat di lebar widget, kalau tidak kalimat pendek (supaya tidak terpotong). */
    private static String fit(Context c, DayState s, long now, int maxChars) {
        String l = MeiLin.homeLine(c, s, now);
        return l.length() <= maxChars ? l : MeiLin.homeShort(c, s, now);
    }

    private static void column(Context c, RemoteViews rv, DayState s, long now, String line, int cls) {
        boolean withChar = MeiLin.useChar(c);
        rv.setViewVisibility(R.id.w_name, withChar ? View.VISIBLE : View.GONE);
        rv.setTextViewText(R.id.w_name, "MEI LIN");
        rv.setTextViewText(R.id.w_line, line);
        rv.setTextViewText(R.id.w_meta, WidgetGeo.meta(cls, s.pending, s.done, s.chipBold, s.chipRest, DayState.streak(c, now)));
    }

    private static RemoteViews medium(Context c, DayState s, long now) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_medium);
        common(c, rv, s, now);
        column(c, rv, s, now, fit(c, s, now, 26), WidgetGeo.MEDIUM);
        return rv;
    }

    private static RemoteViews wide(Context c, DayState s, long now) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_wide);
        common(c, rv, s, now);
        column(c, rv, s, now, fit(c, s, now, 50), WidgetGeo.WIDE);
        rv.setViewVisibility(R.id.w_btn, s.pending ? View.VISIBLE : View.GONE);
        if (s.pending) rv.setOnClickPendingIntent(R.id.w_btn, tap(c, s));
        return rv;
    }
}
