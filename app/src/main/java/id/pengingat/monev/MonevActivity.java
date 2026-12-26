package id.pengingat.monev;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import id.pengingat.monev.core.Detector;
import id.pengingat.monev.core.Json;
import id.pengingat.monev.core.Plan;

import java.io.InputStream;
import java.util.List;

/**
 * Situs Monev asli di dalam aplikasi. Skrip kecil mengamati respons API Monev di halaman ini
 * supaya aplikasi tahu begitu absen + laporan hari ini terkirim. Draf hanya diisi bila diminta
 * (tombol Isi laporan dari draf).
 */
public class MonevActivity extends Activity implements App.Listener {
    private WebView wv;
    private TextView strip;
    private Button fillBtn;
    private MonevStatus status;
    private boolean errorSeen;
    private ProgressBar bar;
    private FrameLayout root;
    private View scrim, card;
    private FrameLayout fab;
    private TextView fabMark;
    private View fabDot;
    private boolean cardOpen;
    private long lastQuiet;
    private OnBackInvokedCallback backCb;
    private String hook = "";
    private volatile String curUrl = "";
    private volatile boolean checkedThisPage;
    private ValueCallback<Uri[]> fileCb;
    private GeolocationPermissions.Callback geoCb;
    private String geoOrigin;

    private static final int REQ_FILE = 31, REQ_GEO = 32;
    static final String EXTRA_FILL = "fill_draft";
    /** Jendela Monev yang sedang hidup: dijaga satu saja supaya tidak ada dua WebView menumpuk. */
    private static MonevActivity live;
    private static volatile boolean shown;

    /** Halaman Monev sedang tampil di layar. */
    static boolean isShown() { return shown; }

    private boolean fillArmed;
    private int fillTries;
    private final Runnable fillPoll = new Runnable() {
        @Override public void run() {
            if (!fillArmed || isFinishing()) return;
            if (++fillTries > 150) {      // sekitar 3 menit menunggu formulir
                fillArmed = false;
                Toast.makeText(MonevActivity.this, "Formulir belum terbuka. Buka formulir laporan, lalu tekan Isi laporan dari draf.", Toast.LENGTH_LONG).show();
                return;
            }
            if (Detector.isKemnakerHost(curUrl)) runFill(true);
            App.MAIN.postDelayed(this, 1200);
        }
    };

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (live != null && live != this && !live.isFinishing()) {
            live.finish();
        }
        live = this;
        if (Notifs.reminderActive(this)) pulihkanSaatPergi = true;
        Notifs.cancelReminder(this);
        hook = readRaw();

        root = new FrameLayout(this);
        root.setBackgroundColor(Ui.WHITE);
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 3));
        blp.gravity = Gravity.TOP;
        root.addView(bar, blp);
        if (!buildWeb()) return;
        status = new MonevStatus(this, new MonevStatus.Aksi() {
            @Override public void muatUlang() { reloadPage(); }
        });
        root.addView(status, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        buildFloating();
        setContentView(root);
        Ui.applyInsets(root, null);
        if (Build.VERSION.SDK_INT >= 33) {
            backCb = new OnBackInvokedCallback() {
                @Override public void onBackInvoked() { goBackOrClose(); }
            };
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, backCb);
        }
        if (b == null || wv.restoreState(b) == null) wv.loadUrl(Store.MONEV_URL);
        status.memuat();
        updateStrip();
        if (!Store.flag(this, "monev_help_seen", false)) {
            Store.sp(this).edit().putBoolean("monev_help_seen", true).apply();
            App.MAIN.postDelayed(new Runnable() {
                @Override public void run() { if (!isFinishing()) showDraftHelp(); }
            }, 1500);
        }
        if (b == null && getIntent() != null && getIntent().getBooleanExtra(EXTRA_FILL, false)) {
            fillArmed = true;
            Toast.makeText(this, "Buka formulir laporan. Draf diisi otomatis begitu kolomnya muncul.", Toast.LENGTH_LONG).show();
            App.MAIN.postDelayed(fillPoll, 2500);
        }
    }

    /** Buat WebView dan pasang di bawah tombol melayang. false = gagal (jendela ditutup). */
    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private boolean buildWeb() {
        try {
            wv = new WebView(this);
        } catch (RuntimeException e) {
            // WebView sistem sedang diperbarui atau rusak: jangan crash, buka di browser saja
            Toast.makeText(this, "Komponen web HP sedang bermasalah. Monev dibuka di browser.", Toast.LENGTH_LONG).show();
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Store.MONEV_URL)));
            } catch (ActivityNotFoundException ignored) { }
            finish();
            return false;
        }
        root.addView(wv, 0, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        WebSettings s = wv.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setGeolocationEnabled(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setAllowFileAccess(false);
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        Store.sp(this).edit().putString("ua", s.getUserAgentString()).apply();

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(wv, true);
        wv.addJavascriptInterface(new Bridge(), "PMBridge");

        wv.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView v, String url, Bitmap fav) {
                curUrl = url;
                checkedThisPage = false;
                errorSeen = false;
                inject();
            }

            @Override
            public void onPageCommitVisible(WebView v, String url) {
                inject();
                if (!errorSeen) status.sembunyi();
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                curUrl = url;
                inject();
                CookieManager.getInstance().flush();
                maybeCheckInPage();
                if (!errorSeen) status.sembunyi();
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return route(r.getUrl().toString());
            }

            @Override
            public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
                setStrip(Ui.AMBER, "Halaman berhenti, memuat ulang");
                final String back = curUrl != null && curUrl.startsWith("https://") && Detector.isKemnakerHost(curUrl)
                        ? curUrl : Store.MONEV_URL;
                App.MAIN.post(new Runnable() {
                    @Override public void run() {
                        if (isFinishing()) return;
                        if (wv != null) {
                            if (wv.getParent() instanceof ViewGroup) ((ViewGroup) wv.getParent()).removeView(wv);
                            try { wv.destroy(); } catch (RuntimeException ignored) { }
                            wv = null;
                        }
                        if (buildWeb()) {
                            wv.loadUrl(back);
                            status.memuat();
                            updateStrip();
                        } else {
                            finish();
                        }
                    }
                });
                return true;
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) {
                    errorSeen = true;
                    status.gagal("Halaman gagal dimuat. Cek internet, lalu muat ulang.", false);
                }
            }

            @Override
            public void onReceivedHttpError(WebView v, WebResourceRequest r, WebResourceResponse resp) {
                if (r.isForMainFrame() && resp.getStatusCode() >= 400) {
                    errorSeen = true;
                    status.gagal("Monev membalas " + resp.getStatusCode() + ".", true);
                }
            }
        });
        wv.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView v, int pct) {
                bar.setProgress(pct);
                bar.setVisibility(pct >= 100 ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
                // lokasi hanya untuk halaman Monev resmi, tidak untuk situs lain
                android.net.Uri ou = android.net.Uri.parse(origin == null ? "" : origin);
                String host = ou.getHost() == null ? "" : ou.getHost();
                if (!"https".equals(ou.getScheme()) || !(host.equals("maganghub.kemnaker.go.id") || host.endsWith(".maganghub.kemnaker.go.id"))) {
                    cb.invoke(origin, false, false);
                    return;
                }
                if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                    cb.invoke(origin, true, false);
                } else {
                    geoCb = cb;
                    geoOrigin = origin;
                    requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_GEO);
                }
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                try {
                    startActivityForResult(params.createIntent(), REQ_FILE);
                    return true;
                } catch (ActivityNotFoundException e) {
                    fileCb = null;
                    return false;
                }
            }
        });

        return true;
    }

    /** Muat ulang halaman sekarang; kalau alamatnya bukan situs Monev resmi, mulai dari beranda Monev. */
    private void reloadPage() {
        if (wv == null) return;
        errorSeen = false;
        status.memuat();
        String u = wv.getUrl();
        wv.loadUrl(u != null && u.startsWith("https://") && Detector.isKemnakerHost(u) ? u : Store.MONEV_URL);
    }

    /** Tombol kaca bulat di tepi kanan dan kartu kecil di atasnya. */
    private void buildFloating() {
        scrim = new View(this);
        scrim.setBackgroundColor(0x33000000);
        scrim.setVisibility(View.GONE);
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setCard(false); }
        });
        root.addView(scrim, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(Ui.round(this, 0xF51A1836, 22, 0x33FFFFFF));
        c.setElevation(Ui.dp(this, 10));
        c.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 8));
        LinearLayout st = new LinearLayout(this);
        st.setOrientation(LinearLayout.HORIZONTAL);
        st.setGravity(Gravity.CENTER_VERTICAL);
        strip = Ui.t(this, "", 15, Ui.INK, 700);
        strip.setSingleLine(true);
        strip.setEllipsize(android.text.TextUtils.TruncateAt.END);
        st.addView(strip, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView q = Ui.t(this, "?", 15, Ui.SOFT, 800);
        q.setGravity(Gravity.CENTER);
        q.setBackground(Ui.oval(this, 0x1AFFFFFF, 0x33FFFFFF));
        q.setContentDescription("Cara isi laporan");
        q.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showDraftHelp(); }
        });
        st.addView(q, new LinearLayout.LayoutParams(Ui.dp(this, 28), Ui.dp(this, 28)));
        c.addView(st);
        fillBtn = Ui.primary(this, "Isi laporan dari draf", new View.OnClickListener() {
            @Override public void onClick(View v) { setCard(false); runFill(false); }
        });
        fillBtn.setMinHeight(Ui.dp(this, 48));
        fillBtn.setTextSize(15);
        fillBtn.setLayoutParams(Ui.fill(this, 12));
        c.addView(fillBtn);
        Button reload = Ui.ghost(this, "Muat ulang", Ui.SOFT, new View.OnClickListener() {
            @Override public void onClick(View v) { setCard(false); if (wv != null) wv.reload(); }
        });
        reload.setLayoutParams(Ui.fill(this, 2));
        c.addView(reload);
        c.setVisibility(View.GONE);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(Ui.dp(this, 268), ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.BOTTOM | Gravity.END;
        clp.rightMargin = Ui.dp(this, 16);
        clp.bottomMargin = Ui.dp(this, 168);
        root.addView(c, clp);
        card = c;

        fab = new FrameLayout(this);
        fab.setBackground(Ui.ripple(Ui.round(this, 0xE614122A, 22, 0x40FFFFFF), 0x33FFFFFF));
        fab.setElevation(Ui.dp(this, 6));
        fab.setContentDescription("Menu Pengingat Monev");
        fabDot = new View(this);
        fabDot.setBackground(Ui.oval(this, Ui.AMBER, 0));
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(Ui.dp(this, 12), Ui.dp(this, 12));
        dlp.gravity = Gravity.CENTER;
        fab.addView(fabDot, dlp);
        fabMark = Ui.t(this, "\u2715", 18, Ui.INK, 700);
        fabMark.setGravity(Gravity.CENTER);
        fabMark.setVisibility(View.GONE);
        fab.addView(fabMark, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        fab.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setCard(!cardOpen); }
        });
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44));
        flp.gravity = Gravity.BOTTOM | Gravity.END;
        flp.rightMargin = Ui.dp(this, 16);
        flp.bottomMargin = Ui.dp(this, 110);
        root.addView(fab, flp);

        FrameLayout back = new FrameLayout(this);
        back.setBackground(Ui.ripple(null, 0x33000000));
        back.setContentDescription("Kembali");
        // Panah saja, tanpa lingkaran: gelap dengan tepi putih tipis supaya terbaca di halaman terang maupun gelap.
        TextView arrow = Ui.t(this, "\u2190", 30, 0xFF1A1836, 700);
        arrow.setGravity(Gravity.CENTER);
        arrow.setShadowLayer(Ui.dp(this, 3), 0, 0, 0xFFFFFFFF);
        back.addView(arrow, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (cardOpen) { setCard(false); return; }
                goBackOrClose();   // sama dengan tombol Back sistem: mundur lewat riwayat Monev hanya memutar lewat halaman login
            }
        });
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44));
        blp.gravity = Gravity.BOTTOM | Gravity.START;
        blp.leftMargin = Ui.dp(this, 16);
        blp.bottomMargin = Ui.dp(this, 110);
        root.addView(back, blp);
    }

    private void setCard(boolean open) {
        cardOpen = open;
        card.setVisibility(open ? View.VISIBLE : View.GONE);
        scrim.setVisibility(open ? View.VISIBLE : View.GONE);
        fabMark.setVisibility(open ? View.VISIBLE : View.GONE);
        fabDot.setVisibility(open ? View.GONE : View.VISIBLE);
        if (open) {
            updateStrip();
            quietCheck();
        }
    }

    private void showDraftHelp() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("Isi laporan dari draf")
                .setMessage(FaqActivity.DRAFT_HELP)
                .setPositiveButton("Mengerti", null)
                .show();
    }

    /** Cek ulang status diam-diam saat kartu dibuka (paling cepat tiap 20 detik). */
    private void quietCheck() {
        long t = android.os.SystemClock.elapsedRealtime();
        if (Store.token(this) == null || t - lastQuiet < 20000L) return;
        lastQuiet = t;
        new Thread(new Runnable() {
            @Override public void run() {
                String today = Plan.dateKey(System.currentTimeMillis());
                Detector.Result r = Checker.check(MonevActivity.this, today);
                if (r != null && r.done) onDetected(r.detail);
                runOnUiThread(new Runnable() {
                    @Override public void run() { if (!isFinishing()) updateStrip(); }
                });
            }
        }, "pm-check").start();
    }

    /**
     * Tempel tiga kolom draf ke formulir laporan Monev. Tombol kirim tetap ditekan sendiri.
     * auto = dipanggil berkala setelah "Isi ke Monev": diam kalau formulir belum terbuka, dan tidak menimpa kolom yang sudah berisi.
     */
    private void runFill(final boolean auto) {
        String[] v = new String[3];
        int filled = 0;
        for (int i = 0; i < 3; i++) {
            v[i] = Store.draft(this, i).trim();
            if (v[i].length() > 0) filled++;
        }
        if (filled == 0) {
            fillArmed = false;
            Toast.makeText(this, "Draf masih kosong. Tulis dulu di Draf laporan.", Toast.LENGTH_LONG).show();
            return;
        }
        String js = "(function(v,auto){try{var t=[].slice.call(document.querySelectorAll('textarea')).filter(function(e){"
                + "return e.offsetParent!==null&&!e.disabled&&!e.readOnly;});if(t.length<3)return 'kurang:'+t.length;"
                + "var set=Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype,'value').set;var n=0,k=0;"
                + "for(var i=0;i<3;i++){if(!v[i])continue;if(auto&&t[i].value&&t[i].value.trim().length>0){k++;continue;}"
                + "t[i].focus();set.call(t[i],v[i]);"
                + "t[i].dispatchEvent(new Event('input',{bubbles:true}));t[i].dispatchEvent(new Event('change',{bubbles:true}));"
                + "t[i].blur();n++;}return 'ok:'+n+':'+k;}catch(e){return 'gagal';}})(["
                + Json.quote(v[0]) + "," + Json.quote(v[1]) + "," + Json.quote(v[2]) + "]," + auto + ");";
        wv.evaluateJavascript(js, new android.webkit.ValueCallback<String>() {
            @Override public void onReceiveValue(String r) {
                String s = r == null ? "" : r.replace("\"", "");
                if (s.startsWith("ok:")) {
                    fillArmed = false;
                    App.MAIN.removeCallbacks(fillPoll);
                    String[] parts = s.split(":");
                    String keep = parts.length > 2 && !"0".equals(parts[2]) ? " Kolom yang sudah berisi tidak diubah." : "";
                    Toast.makeText(MonevActivity.this, "Draf ditempel." + keep + " Periksa dulu, lalu tekan \"Simpan dan Kirim\".", Toast.LENGTH_LONG).show();
                } else if (auto) {
                    // formulir belum terbuka atau kolomnya belum cocok: tunggu putaran berikutnya
                } else if (s.startsWith("kurang:")) {
                    // Formulir belum dibuka: cukup beri tahu, tanpa dialog.
                    Toast.makeText(MonevActivity.this, "Buka formulir laporan dulu, lalu tekan Isi laporan dari draf lagi.", Toast.LENGTH_LONG).show();
                } else {
                    // Formulir terlihat tapi kolomnya tak cocok, jadi tawarkan salin manual.
                    showCopyDialog("Pengisian otomatis gagal");
                }
            }
        });
    }

    private void showCopyDialog(String title) {
        String[] items = {"Salin uraian aktivitas", "Salin pelajaran", "Salin kendala"};
        new android.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setItems(items, new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) { copier(w).onClick(null); }
                })
                .setNegativeButton("Tutup", null)
                .show();
    }

    private View.OnClickListener copier(final int idx) {
        return new View.OnClickListener() {
            @Override public void onClick(View v) {
                String d = Store.draft(MonevActivity.this, idx);
                if (d.trim().length() == 0) {
                    Toast.makeText(MonevActivity.this, "Draf kolom ini kosong.", Toast.LENGTH_LONG).show();
                    return;
                }
                ClipboardManager cm = getSystemService(ClipboardManager.class);
                cm.setPrimaryClip(ClipData.newPlainText("draf", d));
                Toast.makeText(MonevActivity.this, "Disalin (" + d.trim().length() + " karakter). Tempel di kolom Monev.", Toast.LENGTH_SHORT).show();
            }
        };
    }

    private String readRaw() {
        try {
            InputStream in = getResources().openRawResource(R.raw.hook);
            return Net.read(in, 64 * 1024);
        } catch (Exception e) {
            return "";
        }
    }

    private void inject() {
        if (hook.length() > 0 && Detector.isKemnakerHost(curUrl)) wv.evaluateJavascript(hook, null);
    }

    private boolean route(String url) {
        if (url.startsWith("http://") && Detector.isKemnakerHost(url)) {
            if (wv != null) wv.loadUrl("https://" + url.substring(7));
            return true;
        }
        if (url.startsWith("https://") && Detector.isKemnakerHost(url)) return false;
        try {
            Intent i = url.startsWith("intent:") ? Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
                    : new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addCategory(Intent.CATEGORY_BROWSABLE);
            i.setComponent(null);
            i.setSelector(null);
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "Tautan tidak bisa dibuka: " + url, Toast.LENGTH_SHORT).show();
        }
        return true;
    }

    private void maybeCheckInPage() {
        String today = Plan.dateKey(System.currentTimeMillis());
        if (checkedThisPage || Store.status(this, today) != Plan.S_NONE) return;
        String tok = Store.token(this);
        if (tok == null || !Detector.isMaganghubHost(curUrl)) return;
        checkedThisPage = true;
        String base = Store.apiBase(this);
        if (base == null) base = Checker.DEFAULT_BASE;
        String js = "(function(){try{fetch(" + Json.quote(base + "/daily-logs?page=1") + ",{headers:{'Authorization':"
                + Json.quote("Bearer " + tok) + ",'Accept':'application/json'}}).catch(function(){});}catch(e){}})();";
        wv.evaluateJavascript(js, null);
    }

    private void onDetected(final String detail) {
        String today = Plan.dateKey(System.currentTimeMillis());
        if (Store.status(this, today) == Plan.S_DONE) return;
        Store.markDone(this, today, "auto", detail);
        Notifs.cancelReminder(this);
        App.changed(this);
        runOnUiThread(new Runnable() {
            @Override public void run() {
                Toast.makeText(MonevActivity.this, "Monev hari ini terdeteksi sudah diisi. Pengingat hari ini dimatikan.", Toast.LENGTH_LONG).show();
                updateStrip();
            }
        });
    }

    /** Kotak status kecil: penanda berwarna (titik, atau centang bila sudah diisi) + teks singkat. */
    private void setStrip(int dotColor, String msg) {
        android.text.SpannableString sp = new android.text.SpannableString("\u25CF  " + msg);
        sp.setSpan(new android.text.style.ForegroundColorSpan(dotColor), 0, 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        strip.setText(sp);
        if (fabDot != null) fabDot.setBackground(Ui.oval(this, dotColor, 0));
    }

    private void updateStrip() {
        long now = System.currentTimeMillis();
        String today = Plan.dateKey(now);
        DayState s = DayState.of(this, now);
        if (fillBtn != null) fillBtn.setVisibility(s.libur() ? View.GONE : View.VISIBLE);
        if (s.status == Plan.S_DONE) {
            String t = Store.doneClock(Store.raw(this, today));
            setStrip(Ui.MINT, "Sudah diisi" + (t.length() > 0 ? " \u00B7 " + t : ""));
        } else if (s.libur()) {
            setStrip(Ui.DIM, s.chipBold + (s.chipRest.length() > 0 ? " \u00B7 " + s.chipRest : ""));
        } else if (!s.pending) {
            setStrip(Ui.DIM, "Tidak ada Monev hari ini");
        } else if (Store.token(this) == null) {
            setStrip(Ui.AMBER, "Belum login \u00B7 login dulu");
        } else {
            // jingga selama masih lega, merah muda mulai pukul 20.00 saat alarm mulai mengejar
            boolean late = now >= Plan.atMinute(today, 20 * 60);
            setStrip(late ? Ui.DANGER : Ui.AMBER,
                    "Belum diisi \u00B7 sisa " + Plan.fmtRemaining(Plan.deadline(today) - now));
        }
    }

    @Override public void onStateChanged() { updateStrip(); }

    @Override
    protected void onResume() {
        super.onResume();
        shown = true;
        BukaMonev.tiba();
        App.listen(this);
        updateStrip();
    }

    /** Pengingat dimatikan saat Monev dibuka; kalau Monev ditinggal tanpa terkirim, pasang lagi tanpa bunyi. */
    private static boolean pulihkanSaatPergi;

    @Override
    protected void onStop() {
        if (pulihkanSaatPergi && !isChangingConfigurations()) {
            pulihkanSaatPergi = false;
            Notifs.restoreQuiet(this);
        }
        super.onStop();
    }

    @Override
    protected void onPause() {
        shown = false;
        App.unlisten(this);
        CookieManager.getInstance().flush();
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (wv != null) wv.saveState(out);
    }

    /** Kembali selalu ke layar utama aplikasi (riwayat halaman Monev berisi pengalihan login yang membingungkan). */
    private void goBackOrClose() {
        if (cardOpen) { setCard(false); return; }
        if (isTaskRoot()) startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() { goBackOrClose(); }

    @Override
    protected void onDestroy() {
        App.MAIN.removeCallbacks(fillPoll);
        if (Build.VERSION.SDK_INT >= 33 && backCb != null) getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backCb);
        if (live == this) live = null;
        if (wv != null) {
            if (wv.getParent() instanceof ViewGroup) ((ViewGroup) wv.getParent()).removeView(wv);
            wv.removeJavascriptInterface("PMBridge");
            wv.destroy();
        }
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        if (code == REQ_GEO && geoCb != null) {
            boolean ok = false;
            for (int r : res) ok |= r == PackageManager.PERMISSION_GRANTED;
            geoCb.invoke(geoOrigin, ok, false);
            geoCb = null;
        }
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        if (code == REQ_FILE && fileCb != null) {
            fileCb.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result, data));
            fileCb = null;
            return;
        }
        super.onActivityResult(code, result, data);
    }

    /** Sesi baru: langsung ambil libur dan masa magang; saat perkenalan, beri tahu bahwa login sudah beres. */
    private void loggedIn() {
        Kalender.start(this);
        if (Store.flag(this, "onboarded", false)) return;
        runOnUiThread(new Runnable() {
            @Override public void run() {
                Toast.makeText(MonevActivity.this, "Login berhasil. Tekan Kembali untuk lanjut.", Toast.LENGTH_LONG).show();
            }
        });
    }

    /** Dipanggil oleh skrip pemantau di halaman (thread JavaBridge). */
    private final class Bridge {
        @JavascriptInterface
        public void report(String url, String method, int status, String req, String res, String auth) {
            try {
                if (!Detector.isMaganghubHost(curUrl) || !Detector.isMonevApi(url)) return;
                String tok = Detector.bearer(auth);
                if (tok != null && !tok.equals(Store.token(MonevActivity.this))) {
                    boolean first = Store.token(MonevActivity.this) == null || Store.sessionExpired(MonevActivity.this);
                    Store.setToken(MonevActivity.this, tok, Detector.apiBase(url));
                    if (first) loggedIn(); else Kalender.maybe(MonevActivity.this, Kalender.SYNC_MS);
                    runOnUiThread(new Runnable() {
                        @Override public void run() { maybeCheckInPage(); updateStrip(); }
                    });
                }
                String today = Plan.dateKey(System.currentTimeMillis());
                if ("GET".equals(method) && status == 200 && Detector.pathOf(url).endsWith("/users/me/home")) {
                    Kalender.saveToday(MonevActivity.this, today, res);
                    return;
                }
                Detector.Result r = Detector.analyze(url, method, status, req, res, today);
                if (!r.relevant) return;
                if (r.done) {
                    onDetected(r.detail);
                } else if (Store.status(MonevActivity.this, today) == Plan.S_NONE) {
                    Store.setCheck(MonevActivity.this, "belum (" + r.detail + ")", false);
                }
            } catch (Throwable t) {
                // pemantau latar: respons yang tak terbaca diabaikan; status lain tetap dari cek terjadwal
            }
        }

        @JavascriptInterface
        public void tokens(String json) {
            try {
                if (!Detector.isMaganghubHost(curUrl)) return;
                boolean have = Store.token(MonevActivity.this) != null
                        && !"expired".equals(Store.get(MonevActivity.this, "tokstate", "ok"));
                if (have) return;
                Object o = Json.tryParse(json);
                if (!(o instanceof List) || ((List<?>) o).isEmpty()) return;
                Object t = ((List<?>) o).get(0);
                if (!(t instanceof String)) return;
                Store.setToken(MonevActivity.this, (String) t, null);
                loggedIn();
                runOnUiThread(new Runnable() {
                    @Override public void run() { maybeCheckInPage(); updateStrip(); }
                });
            } catch (Throwable t) {
                // pemantau latar: gagal membaca token tidak boleh mengganggu halaman; cek berikutnya mengulang
            }
        }
    }
}
