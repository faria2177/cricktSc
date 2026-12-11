package com.cricketscorez.proapp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.ProgressBar;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * ========================================================
 *  AppUpdater — GitHub Releases থেকে নতুন সংস্করণ খোঁজা ও ইনস্টল
 *
 *  CI প্রতিটি বিল্ডে "latest" রিলিজে version.json রাখে:
 *    { "versionCode": 10, "versionName": "1.9", "apk": "CricketScoreZPro-release.apk", "notes": "..." }
 *
 *  - অ্যাপ খুললে (প্রতি ৩ ঘণ্টায় সর্বোচ্চ একবার) নিজে থেকে চেক করে।
 *  - নতুন সংস্করণ থাকলে ডায়ালগ → ডাউনলোড (প্রগ্রেসসহ) → Android ইনস্টল স্ক্রিন।
 *  - Android নিরাপত্তার কারণে শেষ "Install" চাপটা ইউজারকেই দিতে হয়।
 * ========================================================
 */
public final class AppUpdater {

    private static final String BASE = "https://github.com/faria2177/cricktSc/releases/download/latest/";
    private static final String VERSION_URL = BASE + "version.json";
    private static final String PREF = "AppUpdaterMeta";
    private static final long AUTO_INTERVAL_MS = 3L * 60 * 60 * 1000;

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static boolean shownThisSession = false;

    private AppUpdater() {}

    /** অ্যাপ খোলার সময়: নীরবে চেক, নতুন থাকলে ডায়ালগ। */
    public static void autoCheck(Activity a) {
        if (shownThisSession) return;
        SharedPreferences p = a.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        long last = p.getLong("last_check", 0);
        if (System.currentTimeMillis() - last < AUTO_INTERVAL_MS) return;
        p.edit().putLong("last_check", System.currentTimeMillis()).apply();
        check(a, false);
    }

    /** About থেকে "Check for updates": ফলাফল সবসময় জানায়। */
    public static void manualCheck(Activity a) {
        Toast.makeText(a, "আপডেট খোঁজা হচ্ছে…", Toast.LENGTH_SHORT).show();
        check(a, true);
    }

    public static long installedVersionCode(Context c) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
        } catch (Exception e) { return 0; }
    }

    public static String installedVersionName(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; }
        catch (Exception e) { return "?"; }
    }

    private static void check(final Activity a, final boolean manual) {
        EXEC.execute(() -> {
            try {
                String body = httpGetString(VERSION_URL);
                JSONObject j = new JSONObject(body);
                final long remoteCode = j.optLong("versionCode", 0);
                final String remoteName = j.optString("versionName", "");
                final String apk = j.optString("apk", "CricketScoreZPro-release.apk");
                final String notes = j.optString("notes", "");
                final long localCode = installedVersionCode(a);
                MAIN.post(() -> {
                    if (a.isFinishing()) return;
                    if (remoteCode > localCode) {
                        shownThisSession = true;
                        showUpdateDialog(a, remoteName, notes, BASE + apk);
                    } else if (manual) {
                        Toast.makeText(a, "আপনি সর্বশেষ সংস্করণ (v" + installedVersionName(a) + ") ব্যবহার করছেন",
                                Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception e) {
                if (manual) MAIN.post(() -> Toast.makeText(a,
                        "আপডেট চেক করা যায়নি — ইন্টারনেট সংযোগ দেখুন", Toast.LENGTH_LONG).show());
            }
        });
    }

    private static void showUpdateDialog(final Activity a, String versionName, String notes, final String apkUrl) {
        String msg = "নতুন সংস্করণ v" + versionName + " এসেছে (আপনার: v" + installedVersionName(a) + ")।";
        if (notes != null && !notes.trim().isEmpty()) msg += "\n\nনতুন কী: " + notes.trim();
        msg += "\n\nডেটা মুছবে না — সরাসরি আপডেট হবে।";
        new AlertDialog.Builder(a)
                .setTitle("আপডেট পাওয়া গেছে")
                .setIcon(UiIcons.get(a, R.drawable.ic_ui_download, 0xFF2563EB, 24))
                .setMessage(msg)
                .setPositiveButton("এখন আপডেট করুন", (d, w) -> startDownload(a, apkUrl))
                .setNegativeButton("পরে", null)
                .show();
    }

    private static void startDownload(final Activity a, final String apkUrl) {
        // Progress dialog
        final int pad = Math.round(20 * a.getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad, pad, pad / 2);
        final TextView tv = new TextView(a);
        tv.setText("ডাউনলোড হচ্ছে… 0%");
        tv.setTextColor(0xFF334155);
        box.addView(tv);
        final ProgressBar bar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        box.addView(bar);
        final AlertDialog dlg = new AlertDialog.Builder(a)
                .setTitle("আপডেট ডাউনলোড")
                .setView(box)
                .setCancelable(false)
                .show();

        final File out = new File(a.getExternalFilesDir(null), "update.apk");
        EXEC.execute(() -> {
            HttpURLConnection con = null;
            try {
                con = open(apkUrl);
                long total = con.getContentLengthLong();
                try (InputStream in = new BufferedInputStream(con.getInputStream());
                     FileOutputStream fo = new FileOutputStream(out)) {
                    byte[] buf = new byte[64 * 1024];
                    long done = 0; int n, lastPct = -1;
                    while ((n = in.read(buf)) != -1) {
                        fo.write(buf, 0, n);
                        done += n;
                        if (total > 0) {
                            final int pct = (int) (done * 100 / total);
                            if (pct != lastPct) {
                                lastPct = pct;
                                MAIN.post(() -> { bar.setProgress(pct); tv.setText("ডাউনলোড হচ্ছে… " + pct + "%"); });
                            }
                        }
                    }
                }
                MAIN.post(() -> { dlg.dismiss(); install(a, out); });
            } catch (Exception e) {
                MAIN.post(() -> {
                    dlg.dismiss();
                    Toast.makeText(a, "ডাউনলোড ব্যর্থ: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            } finally {
                if (con != null) con.disconnect();
            }
        });
    }

    private static void install(Activity a, File apk) {
        // Android 8+: "Install unknown apps" অনুমতি লাগে
        if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(a)
                    .setTitle("অনুমতি দরকার")
                    .setMessage("আপডেট ইনস্টল করতে এই অ্যাপকে \"Install unknown apps\" অনুমতি দিন, তারপর ফিরে এসে আবার \"এখন আপডেট করুন\" চাপুন।")
                    .setPositiveButton("Settings খুলুন", (d, w) -> {
                        shownThisSession = false;
                        a.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().remove("last_check").apply();
                        a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:" + a.getPackageName())));
                    })
                    .setNegativeButton("বাতিল", null)
                    .show();
            return;
        }
        try {
            Uri uri = FileProvider.getUriForFile(a, a.getPackageName() + ".provider", apk);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
        } catch (Exception e) {
            Toast.makeText(a, "ইনস্টলার খোলা যায়নি: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // ── HTTP helpers (GitHub redirect অনুসরণ করে) ──────────────────────────
    private static HttpURLConnection open(String url) throws Exception {
        String u = url;
        for (int i = 0; i < 6; i++) {
            HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            c.setRequestProperty("User-Agent", "CricketScorezPro-Updater");
            int code = c.getResponseCode();
            if (code >= 300 && code < 400) {
                String loc = c.getHeaderField("Location");
                c.disconnect();
                if (loc == null) throw new Exception("Bad redirect");
                u = new URL(new URL(u), loc).toString();
                continue;
            }
            if (code != 200) { c.disconnect(); throw new Exception("HTTP " + code); }
            return c;
        }
        throw new Exception("Too many redirects");
    }

    private static String httpGetString(String url) throws Exception {
        HttpURLConnection c = open(url);
        try (InputStream in = c.getInputStream(); ByteArrayOutputStream bo = new ByteArrayOutputStream()) {
            byte[] b = new byte[8192]; int n;
            while ((n = in.read(b)) != -1) bo.write(b, 0, n);
            return bo.toString("UTF-8");
        } finally { c.disconnect(); }
    }
}
