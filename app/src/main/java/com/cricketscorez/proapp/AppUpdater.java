package com.cricketscorez.proapp;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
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
        Toast.makeText(a, "Checking for updates…", Toast.LENGTH_SHORT).show();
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
                        Toast.makeText(a, "You're on the latest version (v" + installedVersionName(a) + ")",
                                Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception e) {
                if (manual) MAIN.post(() -> Toast.makeText(a,
                        "Couldn't check for updates. Check your internet connection.", Toast.LENGTH_LONG).show());
            }
        });
    }

    // ── Modern dialog helpers ──────────────────────────────────────────────
    private static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    private static boolean isDark(Context c) {
        try { return ThemeManager.isDarkVariant(c); } catch (Throwable t) { return false; }
    }

    private static android.graphics.drawable.GradientDrawable round(int color, float radiusPx) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(color); g.setCornerRadius(radiusPx); return g;
    }

    /** Card-style dialog shell: icon badge + title + subtitle; caller adds body & buttons. */
    private static android.app.Dialog makeDialog(Activity a, LinearLayout root) {
        android.app.Dialog d = new android.app.Dialog(a);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        d.setContentView(root);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            d.getWindow().setLayout((int) (a.getResources().getDisplayMetrics().widthPixels * 0.88f),
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return d;
    }

    private static LinearLayout dialogRoot(Activity a, int iconRes, int accent, String title, String subtitle) {
        boolean dark = isDark(a);
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        // background আগে, padding পরে — না হলে background বসানোর সময় padding মুছে যায়
        root.setBackground(round(dark ? 0xFF1E293B : 0xFFFFFFFF, dp(a, 24)));
        root.setPadding(dp(a, 24), dp(a, 26), dp(a, 24), dp(a, 20));

        android.widget.FrameLayout badge = UiIcons.badge(a, iconRes, accent, 56, 28, 18);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(a, 56), dp(a, 56));
        blp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        badge.setLayoutParams(blp);
        root.addView(badge);

        TextView tvT = new TextView(a);
        tvT.setText(title);
        tvT.setTextSize(20);
        tvT.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
        tvT.setTextColor(dark ? 0xFFF1F5F9 : 0xFF0F172A);
        tvT.setGravity(android.view.Gravity.CENTER);
        tvT.setPadding(0, dp(a, 16), 0, 0);
        root.addView(tvT, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        if (subtitle != null) {
            TextView tvS = new TextView(a);
            tvS.setText(subtitle);
            tvS.setTextSize(14);
            tvS.setTextColor(dark ? 0xFF94A3B8 : 0xFF64748B);
            tvS.setGravity(android.view.Gravity.CENTER);
            tvS.setPadding(0, dp(a, 6), 0, 0);
            tvS.setLineSpacing(0, 1.15f);
            root.addView(tvS, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }
        return root;
    }

    private static TextView button(Activity a, String text, boolean primary) {
        boolean dark = isDark(a);
        TextView b = new TextView(a);
        b.setText(text);
        b.setTextSize(15);
        b.setTypeface(null, android.graphics.Typeface.BOLD);
        b.setGravity(android.view.Gravity.CENTER);
        b.setTextColor(primary ? 0xFFFFFFFF : (dark ? 0xFFE2E8F0 : 0xFF334155));
        int bg = primary ? 0xFF2563EB : (dark ? 0xFF334155 : 0xFFF1F5F9);
        b.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(primary ? 0x33FFFFFF : 0x1A0F172A),
                round(bg, dp(a, 14)), null));
        b.setClickable(true);
        return b;
    }

    private static LinearLayout buttonRow(Activity a, TextView left, TextView right) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(a, 22), 0, 0);
        row.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        if (left != null) {
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, dp(a, 50), 1f);
            l.setMargins(0, 0, dp(a, 6), 0);
            row.addView(left, l);
        }
        LinearLayout.LayoutParams r = new LinearLayout.LayoutParams(0, dp(a, 50), left != null ? 1.4f : 1f);
        if (left != null) r.setMargins(dp(a, 6), 0, 0, 0);
        row.addView(right, r);
        return row;
    }

    private static TextView chip(Activity a, String text, int fg, int bg) {
        TextView t = new TextView(a);
        t.setText(text);
        t.setTextSize(13);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setTextColor(fg);
        t.setBackground(round(bg, dp(a, 10)));
        t.setPadding(dp(a, 12), dp(a, 5), dp(a, 12), dp(a, 5));
        return t;
    }

    private static void showUpdateDialog(final Activity a, String versionName, String notes, final String apkUrl) {
        boolean dark = isDark(a);
        LinearLayout root = dialogRoot(a, R.drawable.ic_ui_download, 0xFF2563EB,
                "Update available", "A new version of Cricket Scorez Pro is ready to install.");

        // v1.9 → v2.0
        LinearLayout ver = new LinearLayout(a);
        ver.setOrientation(LinearLayout.HORIZONTAL);
        ver.setGravity(android.view.Gravity.CENTER);
        ver.setPadding(0, dp(a, 16), 0, 0);
        ver.addView(chip(a, "v" + installedVersionName(a), dark ? 0xFFCBD5E1 : 0xFF475569, dark ? 0xFF334155 : 0xFFF1F5F9));
        android.widget.ImageView arrow = new android.widget.ImageView(a);
        arrow.setImageResource(R.drawable.ic_ui_chevron_right);
        arrow.setColorFilter(dark ? 0xFF64748B : 0xFF94A3B8);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(a, 18), dp(a, 18));
        alp.setMargins(dp(a, 8), 0, dp(a, 8), 0);
        ver.addView(arrow, alp);
        ver.addView(chip(a, "v" + versionName, 0xFF1D4ED8, dark ? 0xFF1E3A8A : 0xFFDBEAFE));
        root.addView(ver, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // What's new
        if (notes != null && !notes.trim().isEmpty()) {
            LinearLayout box = new LinearLayout(a);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setBackground(round(dark ? 0xFF0F172A : 0xFFF8FAFC, dp(a, 14)));
            box.setPadding(dp(a, 14), dp(a, 12), dp(a, 14), dp(a, 12));
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            bl.setMargins(0, dp(a, 14), 0, 0);
            box.setLayoutParams(bl);
            TextView h = new TextView(a);
            h.setText("WHAT'S NEW");
            h.setTextSize(11);
            h.setLetterSpacing(0.1f);
            h.setTypeface(null, android.graphics.Typeface.BOLD);
            h.setTextColor(dark ? 0xFF94A3B8 : 0xFF64748B);
            box.addView(h);
            TextView n = new TextView(a);
            n.setText(notes.trim());
            n.setTextSize(14);
            n.setTextColor(dark ? 0xFFE2E8F0 : 0xFF1E293B);
            n.setPadding(0, dp(a, 6), 0, 0);
            n.setLineSpacing(0, 1.15f);
            box.addView(n);
            root.addView(box);
        }

        // Reassurance line
        TextView safe = new TextView(a);
        safe.setText("Your teams, matches and settings are kept.");
        safe.setTextSize(13);
        safe.setTextColor(dark ? 0xFF94A3B8 : 0xFF64748B);
        safe.setPadding(0, dp(a, 14), 0, 0);
        safe.setGravity(android.view.Gravity.CENTER);
        UiIcons.setInline(safe, R.drawable.ic_ui_check_circle, 0xFF16A34A, 15, "Your teams, matches and settings are kept.");
        root.addView(safe, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        final android.app.Dialog d = makeDialog(a, root);
        TextView later = button(a, "Later", false);
        TextView now = button(a, "Update now", true);
        later.setOnClickListener(v -> d.dismiss());
        now.setOnClickListener(v -> { d.dismiss(); startDownload(a, apkUrl); });
        root.addView(buttonRow(a, later, now));
        d.show();
    }

    private static void startDownload(final Activity a, final String apkUrl) {
        // Progress dialog (modern)
        LinearLayout root = dialogRoot(a, R.drawable.ic_ui_download, 0xFF2563EB,
                "Downloading update", "Please keep the app open.");
        final TextView tv = new TextView(a);
        tv.setText("0%");
        tv.setTextSize(13);
        tv.setTypeface(null, android.graphics.Typeface.BOLD);
        tv.setTextColor(isDark(a) ? 0xFFE2E8F0 : 0xFF334155);
        tv.setGravity(android.view.Gravity.CENTER);
        tv.setPadding(0, dp(a, 18), 0, dp(a, 8));
        root.addView(tv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        final ProgressBar bar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(0xFF2563EB));
        bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(isDark(a) ? 0xFF334155 : 0xFFE2E8F0));
        root.addView(bar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(a, 8)));
        View spacer = new View(a);
        root.addView(spacer, new LinearLayout.LayoutParams(1, dp(a, 10)));
        final android.app.Dialog dlg = makeDialog(a, root);
        dlg.setCancelable(false);
        dlg.show();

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
                                MAIN.post(() -> { bar.setProgress(pct); tv.setText(pct + "%"); });
                            }
                        }
                    }
                }
                MAIN.post(() -> { dlg.dismiss(); install(a, out); });
            } catch (Exception e) {
                MAIN.post(() -> {
                    dlg.dismiss();
                    Toast.makeText(a, "Download failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            } finally {
                if (con != null) con.disconnect();
            }
        });
    }

    private static void install(Activity a, File apk) {
        // Android 8+: "Install unknown apps" অনুমতি লাগে
        if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
            LinearLayout root = dialogRoot(a, R.drawable.ic_ui_shield, 0xFFF59E0B,
                    "Permission needed",
                    "Allow \"Install unknown apps\" for Cricket Scorez Pro, then come back and tap Update now again.");
            final android.app.Dialog pd = makeDialog(a, root);
            TextView cancel = button(a, "Cancel", false);
            TextView open = button(a, "Open Settings", true);
            cancel.setOnClickListener(v -> pd.dismiss());
            open.setOnClickListener(v -> {
                pd.dismiss();
                shownThisSession = false;
                a.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().remove("last_check").apply();
                a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + a.getPackageName())));
            });
            root.addView(buttonRow(a, cancel, open));
            pd.show();
            return;
        }
        try {
            Uri uri = FileProvider.getUriForFile(a, a.getPackageName() + ".provider", apk);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
        } catch (Exception e) {
            Toast.makeText(a, "Couldn't open the installer: " + e.getMessage(), Toast.LENGTH_LONG).show();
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
