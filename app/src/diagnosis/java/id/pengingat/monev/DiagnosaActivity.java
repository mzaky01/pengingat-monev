package id.pengingat.monev;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import id.pengingat.monev.core.Detector;
import id.pengingat.monev.core.Json;
import id.pengingat.monev.core.Plan;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Merekam balasan beranda dan riwayat Monev yang sudah disamarkan, lalu membagikannya sebagai berkas. */
public class DiagnosaActivity extends Activity {
    private static final String[] WAJIB = {"/users/me", "/users/me/home", "/holidays"};
    private static final int MAKS = 80;
    private static final long JEDA_COBA = 15000;

    private WebView wv;
    private TextView info;
    private Button bagikan;
    private String hook = "";
    private volatile String curUrl = "";

    // Token hanya di memori: tidak disimpan dan tidak ditulis ke berkas.
    private String token;
    private String base = Checker.DEFAULT_BASE;
    private String umurToken = "tidak diketahui";
    private long terakhirAmbil;
    private boolean riwayatDibuka, riwayatTerekam;
    private final Map<String, String> rekaman = new LinkedHashMap<String, String>();
    private final Map<String, Boolean> dapat = new LinkedHashMap<String, Boolean>();

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            hook = Net.read(getResources().openRawResource(R.raw.hook), 64 * 1024);
        } catch (Exception e) {
            Toast.makeText(this, "Perekam gagal disiapkan. Pasang ulang aplikasi ini.", Toast.LENGTH_LONG).show();
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.NAVY);

        LinearLayout atas = new LinearLayout(this);
        atas.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 16);
        atas.setPadding(p, Ui.dp(this, 12), p, Ui.dp(this, 12));
        atas.addView(Ui.t(this, "Diagnosis Monev", 17, Ui.INK, 800));
        info = Ui.t(this, "", 14, Ui.SOFT, 500);
        info.setLayoutParams(Ui.fill(this, 4));
        atas.addView(info);
        root.addView(atas);

        wv = new WebView(this);
        root.addView(wv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bawah = new LinearLayout(this);
        bawah.setPadding(p, Ui.dp(this, 10), p, Ui.dp(this, 10));
        bagikan = Ui.primary(this, "Bagikan hasil", new View.OnClickListener() {
            @Override public void onClick(View v) { bagikan(); }
        });
        bawah.addView(bagikan, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(bawah);
        setContentView(root);
        Ui.applyInsets(root, null);

        WebSettings s = wv.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setAllowFileAccess(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true);
        wv.addJavascriptInterface(new Bridge(), "PMBridge");
        wv.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView v, String url, Bitmap f) {
                curUrl = url;
                inject();
            }

            @Override
            public void onPageCommitVisible(WebView v, String url) { inject(); }

            @Override
            public void onPageFinished(WebView v, String url) {
                curUrl = url;
                inject();
                CookieManager.getInstance().flush();
                ambil();
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String u = r.getUrl().toString();
                if (u.startsWith("https://") && Detector.isKemnakerHost(u)) return false;
                if (u.startsWith("http://") && Detector.isKemnakerHost(u)) {
                    v.loadUrl("https://" + u.substring(7));
                    return true;
                }
                if (u.startsWith("https://")) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u)));
                    } catch (RuntimeException e) {
                        Toast.makeText(DiagnosaActivity.this, "Tautan tidak bisa dibuka.", Toast.LENGTH_SHORT).show();
                    }
                }
                return true;
            }
        });
        wv.loadUrl(Store.MONEV_URL);
        segarkan();
    }

    private void inject() {
        if (hook.length() > 0 && Detector.isMaganghubHost(curUrl)) wv.evaluateJavascript(hook, null);
    }

    private boolean lengkap() {
        for (String w : WAJIB) if (!dapat.containsKey(w)) return false;
        return true;
    }

    private void segarkan() {
        boolean siap = lengkap();
        if (token == null) info.setText("Login dulu seperti biasa di bawah ini.");
        else if (!siap) info.setText("Login terbaca. Mengambil data " + dapat.size() + " dari " + WAJIB.length + "…");
        else if (!riwayatTerekam) info.setText("Data utama sudah lengkap. Membuka Riwayat…");
        else info.setText("Selesai. Tekan Bagikan hasil.");
        bagikan.setText(siap ? "Bagikan hasil" : "Bagikan hasil sementara");
        bagikan.setEnabled(!rekaman.isEmpty());
        bagikan.setAlpha(rekaman.isEmpty() ? 0.4f : 1f);
    }

    /** Minta tiga data utama dari dalam halaman; balasannya masuk lewat perekam yang sama. Hanya membaca. */
    private void ambil() {
        if (token == null || lengkap() || !Detector.isMaganghubHost(curUrl)) return;
        long now = android.os.SystemClock.elapsedRealtime();
        if (terakhirAmbil > 0 && now - terakhirAmbil < JEDA_COBA) return;
        terakhirAmbil = now;
        StringBuilder js = new StringBuilder("(function(){var h={headers:{'Authorization':")
                .append(Json.quote("Bearer " + token)).append(",'Accept':'application/json'}};[");
        String sep = "";
        for (String w : WAJIB) {
            if (dapat.containsKey(w)) continue;
            js.append(sep).append(Json.quote(base + w + (w.equals("/holidays") ? "?page=1&limit=100" : "")));
            sep = ",";
        }
        js.append("].forEach(function(u){try{fetch(u,h).catch(function(){});}catch(e){}});})();");
        wv.evaluateJavascript(js.toString(), null);
    }

    private void tokenBaru(String tok, String url) {
        if (tok == null || tok.equals(token)) return;
        token = tok;
        String b = url == null ? null : Detector.apiBase(url);
        if (b != null) base = b;
        umurToken = umur(tok);
        terakhirAmbil = 0;
        // beri waktu halaman mengambil datanya sendiri dulu
        wv.postDelayed(new Runnable() { @Override public void run() { ambil(); } }, 3000);
        segarkan();
    }

    /** Hanya lama berlakunya token yang dicatat, bukan isinya. */
    private static String umur(String tok) {
        try {
            String[] a = tok.split("\\.");
            Object o = Json.tryParse(new String(Base64.decode(a[1], Base64.URL_SAFE | Base64.NO_WRAP), StandardCharsets.UTF_8));
            Object exp = ((Map<?, ?>) o).get("exp"), iat = ((Map<?, ?>) o).get("iat");
            return Math.round(((Double) exp - (Double) iat) / 60) + " menit";
        } catch (RuntimeException e) {
            return "tidak diketahui";
        }
    }

    private void catat(String url, String method, int status, String body) {
        String kunci = method + " " + Samar.alamat(url);
        if (!rekaman.containsKey(kunci) && rekaman.size() >= MAKS) return;
        boolean isi = "GET".equals(method) && Samar.perluIsi(url);
        rekaman.put(kunci, "[" + Plan.fmtClock(System.currentTimeMillis()) + "] " + kunci + " -> " + status
                + (isi ? "\n" + Samar.isi(url, body) : ""));
        boolean ok = isi && status >= 200 && status < 300 && Json.tryParse(body == null ? "" : body.trim()) != null;
        if (ok) {
            String path = Detector.pathOf(url);
            for (String w : WAJIB) if (path.endsWith(w)) dapat.put(w, true);
            if (path.endsWith("/attendances") && curUrlRiwayat()) riwayatTerekam = true;
        }
        if (lengkap() && !riwayatDibuka) {
            riwayatDibuka = true;
            wv.postDelayed(new Runnable() {
                @Override public void run() {
                    if (!isFinishing()) wv.loadUrl(Store.MONEV_URL + "dashboard/riwayat");
                }
            }, 1500);
            // Riwayat hanya pelengkap: jangan membuat pengguna menunggu kalau halamannya tidak terbuka.
            wv.postDelayed(new Runnable() {
                @Override public void run() { riwayatTerekam = true; segarkan(); }
            }, 20000);
        }
        segarkan();
    }

    private boolean curUrlRiwayat() {
        String u = wv.getUrl();
        return u != null && Detector.pathOf(u).startsWith("/dashboard/riwayat");
    }

    private String laporan() {
        long now = System.currentTimeMillis();
        StringBuilder b = new StringBuilder("Diagnosis Monev\n");
        b.append("Waktu: ").append(Plan.dateKey(now)).append(' ').append(Plan.fmtClock(now)).append(" WIB\n");
        b.append("Android: ").append(Build.VERSION.SDK_INT).append('\n');
        b.append("Masa berlaku login: ").append(umurToken).append('\n');
        b.append("Lengkap: ").append(lengkap() ? "ya" : "belum").append('\n');
        for (String r : rekaman.values()) b.append('\n').append(r).append('\n');
        return b.toString();
    }

    private void bagikan() {
        try {
            File f = DiagnosaFile.file(this);
            FileOutputStream o = new FileOutputStream(f);
            try { o.write(laporan().getBytes(StandardCharsets.UTF_8)); } finally { o.close(); }
            Uri u = DiagnosaFile.uri(this);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_STREAM, u);
            i.setClipData(ClipData.newRawUri(DiagnosaFile.NAMA, u));
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "Bagikan hasil"));
        } catch (Exception e) {
            Toast.makeText(this, "Berkas gagal dibuat. Coba lagi.", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (wv.canGoBack()) wv.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        wv.removeJavascriptInterface("PMBridge");
        ((ViewGroup) wv.getParent()).removeView(wv);
        wv.destroy();
        super.onDestroy();
    }

    private final class Bridge {
        @JavascriptInterface
        public void report(final String url, final String method, final int status, String req, final String res, final String auth) {
            if (!Detector.isMaganghubHost(curUrl) || !Detector.isMonevApi(url)) return;
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (isFinishing()) return;
                    tokenBaru(Detector.bearer(auth), url);
                    catat(url, method, status, res);
                }
            });
        }

        @JavascriptInterface
        public void tokens(String json) {
            if (!Detector.isMaganghubHost(curUrl)) return;
            Object o = Json.tryParse(json);
            if (!(o instanceof List) || ((List<?>) o).isEmpty() || !(((List<?>) o).get(0) instanceof String)) return;
            final String t = (String) ((List<?>) o).get(0);
            runOnUiThread(new Runnable() {
                @Override public void run() { if (!isFinishing() && token == null) tokenBaru(t, null); }
            });
        }
    }
}
