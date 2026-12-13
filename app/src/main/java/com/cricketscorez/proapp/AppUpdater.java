package com.cricketscorez.proapp;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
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
 *  - অ্যাপ খুললে বা অ্যাপে ফিরে এলে (প্রতি ১০ মিনিটে সর্বোচ্চ একবার) নিজে থেকে চেক করে।
 *  - নতুন সংস্করণ পেলে নিজে থেকেই ব্যাকগ্রাউন্ডে ডাউনলোড করে, তারপর Android ইনস্টল স্ক্রিন খোলে।
 *  - যে ধরনের APK ইনস্টল আছে (debug/release) সেটাই নামায় — অন্যটা নামালে signature না মেলায়
 *    "App not installed" হতো, এটাই আগে অটো-আপডেট ব্যর্থ হওয়ার প্রধান কারণ।
 *  - "Install unknown apps" অনুমতি দিয়ে ফিরলে নিজে থেকেই ইনস্টল চালু হয়।
 *  - Android নিরাপত্তার কারণে শেষ "Install"/"Update" চাপটা ইউজারকেই দিতে হয়।
 * ========================================================
 */
public final class AppUpdater {

    private static final String BASE = "https://github.com/faria2177/cricktSc/releases/download/latest/";
    private static final String VERSION_URL = BASE + "version.json";
    private static final String PREF = "AppUpdaterMeta";
    private static final long AUTO_INTERVAL_MS = 10L * 60 * 1000;

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static boolean shownThisSession = false;

    private AppUpdater() {}

    /** অ্যাপ খোলার সময়: নীরবে চেক, নতুন থাকলে ডায়ালগ। */
    public static void autoCheck(Activity a) {
        if (resumePendingInstall(a)) return;
        if (downloading) return;   // বারবার জ্বালাতন নয় — ১০ মিনিটের interval যথেষ্ট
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
                // ইনস্টল থাকা APK-এর ধরন অনুযায়ী (debug হলে debug APK) — signature মিলতে হবে
                final String apk = isDebugBuild(a) ? "CricketScoreZPro-debug.apk"
                        : j.optString("apk", "CricketScoreZPro-release.apk");
                final String notes = j.optString("notes", "");
                final long localCode = installedVersionCode(a);
                MAIN.post(() -> {
                    if (a.isFinishing()) return;
                    if (remoteCode > localCode) {
                        shownThisSession = true;
                        File ready = readyApk(a, remoteCode);
                        if (ready != null) { install(a, ready); return; }
                        if (manual) showUpdateDialog(a, remoteName, notes, BASE + apk, remoteCode);
                        else backgroundDownload(a, remoteName, BASE + apk, remoteCode);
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

    private static volatile boolean downloading = false;

    static boolean isDebugBuild(Context c) {
        return (c.getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
    }

    private static File apkFile(Context c) { return new File(c.getExternalFilesDir(null), "update.apk"); }

    /** আগে নামানো APK যদি এই (বা নতুন) সংস্করণের হয় তো সেটা, নইলে null। */
    private static File readyApk(Context c, long minCode) {
        File f = apkFile(c);
        if (!f.exists() || f.length() < 1024) return null;
        try {
            PackageInfo pi = c.getPackageManager().getPackageArchiveInfo(f.getAbsolutePath(), 0);
            if (pi == null || !c.getPackageName().equals(pi.packageName)) return null;
            long code = Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
            return code >= minCode && code > installedVersionCode(c) ? f : null;
        } catch (Exception e) { return null; }
    }

    /** অনুমতি দিয়ে ফিরে এলে বা ডাউনলোড শেষে আটকে থাকা ইনস্টল চালু করা। */
    public static boolean resumePendingInstall(Activity a) {
        SharedPreferences p = a.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        if (!p.getBoolean("pending_install", false)) return false;
        File f = readyApk(a, 0);
        if (f == null) { p.edit().remove("pending_install").apply(); return false; }
        if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) return false;
        p.edit().remove("pending_install").apply();
        install(a, f);
        return true;
    }

    /** নীরবে নামিয়ে তারপর ইনস্টল স্ক্রিন — "অটোমেটিক আপডেট"। */
    private static void backgroundDownload(final Activity a, String versionName, final String apkUrl, final long code) {
        if (downloading) return;
        downloading = true;
        final Context app = a.getApplicationContext();
        Toast.makeText(a, "Downloading update v" + versionName + "…", Toast.LENGTH_SHORT).show();
        EXEC.execute(() -> {
            File out = apkFile(app);
            File tmp = new File(out.getParentFile(), "update.apk.part");
            HttpURLConnection con = null;
            try {
                con = open(apkUrl);
                try (InputStream in = new BufferedInputStream(con.getInputStream());
                     FileOutputStream fo = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[64 * 1024]; int n;
                    while ((n = in.read(buf)) != -1) fo.write(buf, 0, n);
                }
                if (out.exists()) out.delete();
                if (!tmp.renameTo(out)) throw new Exception("save failed");
                app.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean("pending_install", true).apply();
                MAIN.post(() -> {
                    downloading = false;
                    // শুধু হোম স্ক্রিনে থাকলে ইনস্টল স্ক্রিন খোলে; ম্যাচ স্কোরিংয়ের মাঝে নয় —
                    // তখন pending থাকে, হোমে ফিরলে নিজে থেকে খোলে।
                    Activity target = CricketScorezApp.currentActivity();
                    if (!(target instanceof HomeActivity) || target.isFinishing()) return;
                    File f = readyApk(target, code);
                    if (f != null) {
                        target.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().remove("pending_install").apply();
                        install(target, f);
                    }
                });
            } catch (Exception e) {
                tmp.delete();
                MAIN.post(() -> downloading = false);
            } finally {
                if (con != null) con.disconnect();
            }
        });
    }

    private static void showUpdateDialog(final Activity a, String versionName, String notes, final String apkUrl, final long code) {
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

        final File out = apkFile(a);
        downloading = true;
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
                MAIN.post(() -> { downloading = false; dlg.dismiss(); install(a, out); });
            } catch (Exception e) {
                MAIN.post(() -> {
                    downloading = false;
                    dlg.dismiss();
                    Toast.makeText(a, "Download failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            } finally {
                if (con != null) con.disconnect();
            }
        });
    }

    /** নামানো APK-এর signature ইনস্টল থাকা অ্যাপের সাথে মেলে কিনা (না মিললে Android ইনস্টল করে না)। */
    private static boolean sameSigner(Context c, File apk) {
        try {
            PackageManager pm = c.getPackageManager();
            if (Build.VERSION.SDK_INT >= 28) {
                PackageInfo a1 = pm.getPackageArchiveInfo(apk.getAbsolutePath(), PackageManager.GET_SIGNING_CERTIFICATES);
                PackageInfo b1 = pm.getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
                if (a1 == null || a1.signingInfo == null || b1.signingInfo == null) return true;
                android.content.pm.Signature[] x = a1.signingInfo.getApkContentsSigners();
                android.content.pm.Signature[] y = b1.signingInfo.getApkContentsSigners();
                return x.length > 0 && y.length > 0 && x[0].equals(y[0]);
            } else {
                @SuppressWarnings("deprecation")
                PackageInfo a1 = pm.getPackageArchiveInfo(apk.getAbsolutePath(), PackageManager.GET_SIGNATURES);
                @SuppressWarnings("deprecation")
                PackageInfo b1 = pm.getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNATURES);
                if (a1 == null || a1.signatures == null || b1.signatures == null) return true;
                return a1.signatures.length > 0 && b1.signatures.length > 0 && a1.signatures[0].equals(b1.signatures[0]);
            }
        } catch (Throwable t) { return true; }
    }

    private static void install(Activity a, File apk) {
        if (!sameSigner(a, apk)) {
            LinearLayout root = dialogRoot(a, R.drawable.ic_ui_alert, 0xFFDC2626,
                    "Reinstall needed once",
                    "This copy of the app was installed from a different build, so Android can't update it in place. "
                            + "Uninstall it once and install the latest APK from GitHub — after that, updates install automatically. "
                            + "(Back up first from About → Backup now.)");
            final android.app.Dialog pd = makeDialog(a, root);
            TextView ok = button(a, "OK", true);
            ok.setOnClickListener(v -> pd.dismiss());
            root.addView(buttonRow(a, null, ok));
            pd.show();
            return;
        }
        // Android 8+: "Install unknown apps" অনুমতি লাগে
        if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
            a.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean("pending_install", true).apply();
            LinearLayout root = dialogRoot(a, R.drawable.ic_ui_shield, 0xFFF59E0B,
                    "Permission needed",
                    "Allow \"Install unknown apps\" for Cricket Scorez Pro, then come back — the update installs automatically.");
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
            c.setRequestProperty("Cache-Control", "no-cache");
            c.setUseCaches(false);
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
