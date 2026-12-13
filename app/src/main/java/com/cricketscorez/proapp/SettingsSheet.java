package com.cricketscorez.proapp;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/**
 * Settings — নিচ থেকে ওঠা শিট: উপরে অ্যাকাউন্ট (নাম, ইমেইল, Log out), নিচে অপশনের তালিকা
 * (শিরোনাম + ছোট বর্ণনা), সবশেষে সংস্করণ।
 */
public final class SettingsSheet {

    private SettingsSheet() {}

    private static boolean dark;
    private static int ink, muted, line, bg, accent;

    public static void show(HomeActivity a) {
        dark = ThemeManager.isDarkVariant(a);
        ink = dark ? 0xFFF1F5F9 : 0xFF0F172A;
        muted = dark ? 0xFF94A3B8 : 0xFF64748B;
        line = dark ? 0xFF1E293B : 0xFFEEF2F6;
        bg = dark ? 0xFF111827 : 0xFFFFFFFF;
        accent = dark ? 0xFF60A5FA : 0xFF2563EB;

        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable rbg = new GradientDrawable();
        rbg.setColor(bg);
        float r = dp(a, 24);
        rbg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        root.setBackground(rbg);

        // grab handle
        View handle = new View(a);
        handle.setBackground(round(a, dark ? 0xFF334155 : 0xFFCBD5E1, 3));
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(dp(a, 40), dp(a, 4));
        hl.gravity = Gravity.CENTER_HORIZONTAL;
        hl.setMargins(0, dp(a, 10), 0, dp(a, 6));
        root.addView(handle, hl);

        root.addView(accountHeader(a, d));
        root.addView(divider(a));

        LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);

        FirebaseUser u = user();
        boolean signedIn = u != null;

        addRow(a, list, R.drawable.ic_ui_sun, "App Theme", "Light, dark and colour themes", v -> { d.dismiss(); a.showThemeDialog(); });
        addRow(a, list, R.drawable.ic_ui_sliders, "Match Rules",
                "Default players per team, wide & no-ball runs used for new matches",
                v -> { d.dismiss(); a.startActivity(new Intent(a, MatchRulesActivity.class)); });
        addRow(a, list, R.drawable.ic_ui_settings, "App Settings",
                "Default overs, run-rate display and clearing match history",
                v -> { d.dismiss(); a.startActivity(new Intent(a, AppSettingsActivity.class)); });

        long last = CloudSync.lastSyncTime(a);
        String lastTxt = last > 0
                ? "Last backup " + new java.text.SimpleDateFormat("dd MMM, hh:mm a", java.util.Locale.getDefault()).format(new java.util.Date(last))
                : "Never backed up";
        addRow(a, list, R.drawable.ic_ui_upload, "Backup",
                signedIn ? "Back up your teams, matches and career statistics · " + lastTxt
                         : "Connect with Google to back up your teams, matches and career statistics",
                v -> {
                    if (!signedIn) { d.dismiss(); a.startActivity(signInIntent(a)); a.finish(); return; }
                    CloudSync.setBackupEnabled(a, true);
                    Toast.makeText(a, "Backing up…", Toast.LENGTH_SHORT).show();
                    CloudSync.backupAll(a, (ok, msg) -> Toast.makeText(a, msg, Toast.LENGTH_SHORT).show());
                    d.dismiss();
                });
        if (signedIn) {
            addRow(a, list, R.drawable.ic_ui_download, "Restore from backup",
                    "Replace this phone's data with your cloud backup",
                    v -> { d.dismiss(); confirmRestore(a); });
        }
        addRow(a, list, R.drawable.ic_ui_history, "Match History", "Past scorecards, Man of the Match and resume",
                v -> { d.dismiss(); a.startActivity(new Intent(a, MatchHistoryActivity.class)); });
        addRow(a, list, R.drawable.ic_ui_bolt, "Check for updates",
                "Installed version " + AppUpdater.installedVersionName(a) + " · updates install from GitHub",
                v -> { d.dismiss(); AppUpdater.manualCheck(a); });
        addRow(a, list, R.drawable.ic_ui_share, "Share app", "Send the download link to friends",
                v -> {
                    d.dismiss();
                    Intent s = new Intent(Intent.ACTION_SEND);
                    s.setType("text/plain");
                    s.putExtra(Intent.EXTRA_TEXT, "Cricket ScoreZ Pro — score matches, run tournaments and share scorecards:\n"
                            + "https://github.com/faria2177/cricktSc/releases/latest");
                    a.startActivity(Intent.createChooser(s, "Share app"));
                });
        addRow(a, list, R.drawable.ic_ui_info, "About", "App info, credits and contact",
                v -> { d.dismiss(); a.showAboutDialog(); });

        // version footer
        TextView ver = new TextView(a);
        ver.setText("Cricket ScoreZ Pro  ·  Version " + AppUpdater.installedVersionName(a));
        ver.setTextSize(12);
        ver.setTextColor(muted);
        ver.setGravity(Gravity.CENTER);
        ver.setPadding(0, dp(a, 16), 0, dp(a, 22));
        list.addView(ver, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView sv = new ScrollView(a);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setWindowAnimations(android.R.style.Animation_InputMethod);   // নিচ থেকে ওঠে
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.45f);
        }
        // স্ক্রিনের ৮৫%-এর বেশি লম্বা নয়
        root.post(() -> {
            int max = (int) (a.getResources().getDisplayMetrics().heightPixels * 0.85f);
            if (root.getHeight() > max && w != null) w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, max);
        });
        d.show();
    }

    private static FirebaseUser user() {
        try { return FirebaseAuth.getInstance().getCurrentUser(); } catch (Exception e) { return null; }
    }

    private static Intent signInIntent(HomeActivity a) {
        SplashActivity.setGuest(a, false);
        Intent si = new Intent(a, SplashActivity.class);
        si.putExtra(SplashActivity.EXTRA_SIGN_IN, true);
        si.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return si;
    }

    private static View accountHeader(HomeActivity a, Dialog d) {
        FirebaseUser u = user();
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(a, 20), dp(a, 12), dp(a, 16), dp(a, 18));

        String name = u == null ? "Guest" : (u.getDisplayName() != null && !u.getDisplayName().isEmpty() ? u.getDisplayName() : "Player");
        TextView av = new TextView(a);
        av.setText(name.substring(0, 1).toUpperCase());
        av.setTextSize(19);
        av.setTypeface(null, Typeface.BOLD);
        av.setTextColor(Color.WHITE);
        av.setGravity(Gravity.CENTER);
        av.setBackground(round(a, u == null ? 0xFF64748B : 0xFF2563EB, 24));
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(dp(a, 48), dp(a, 48));
        al.setMarginEnd(dp(a, 14));
        row.addView(av, al);

        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView n = new TextView(a);
        n.setText(name);
        n.setTextSize(19);
        n.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        n.setTextColor(ink);
        n.setSingleLine(true);
        n.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(n);
        TextView e = new TextView(a);
        e.setText(u == null ? "Not signed in · data stays on this phone" : (u.getEmail() != null ? u.getEmail() : ""));
        e.setTextSize(13.5f);
        e.setTextColor(muted);
        e.setSingleLine(true);
        e.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(e);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // Back — শিট বন্ধ করে হোমে ফেরা (Log out-এর বাঁয়ে)
        ImageView back = new ImageView(a);
        back.setImageResource(R.drawable.ic_ui_arrow_left);
        back.setColorFilter(ink);
        back.setContentDescription("Back");
        GradientDrawable bb = new GradientDrawable();
        bb.setColor(dark ? 0xFF1E293B : 0xFFF1F5F9);
        bb.setCornerRadius(dp(a, 21));
        back.setBackground(new RippleDrawable(ColorStateList.valueOf(0x220F172A), bb, null));
        back.setPadding(dp(a, 11), dp(a, 11), dp(a, 11), dp(a, 11));
        back.setOnClickListener(v -> d.dismiss());
        LinearLayout.LayoutParams bkl = new LinearLayout.LayoutParams(dp(a, 42), dp(a, 42));
        bkl.setMarginEnd(dp(a, 8));
        row.addView(back, bkl);

        TextView btn = new TextView(a);
        btn.setText(u == null ? "Sign in" : "Log out");
        btn.setTextSize(14);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setTextColor(u == null ? accent : ink);
        btn.setGravity(Gravity.CENTER);
        GradientDrawable pb = new GradientDrawable();
        pb.setColor(Color.TRANSPARENT);
        pb.setCornerRadius(dp(a, 22));
        pb.setStroke(dp(a, 1.5f), u == null ? accent : (dark ? 0xFF64748B : 0xFF334155));
        btn.setBackground(new RippleDrawable(ColorStateList.valueOf(0x220F172A), pb, null));
        btn.setPadding(dp(a, 18), dp(a, 9), dp(a, 18), dp(a, 9));
        btn.setClickable(true);
        btn.setOnClickListener(v -> {
            d.dismiss();
            if (u == null) { a.startActivity(signInIntent(a)); a.finish(); return; }
            confirmLogout(a);
        });
        row.addView(btn);
        return row;
    }

    private static void confirmLogout(HomeActivity a) {
        new android.app.AlertDialog.Builder(a)
                .setTitle("Log out?")
                .setMessage("Your data will be backed up first, then you'll be signed out.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Log out", (dd, w) -> {
                    final java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean(false);
                    final Runnable go = () -> { if (!done.getAndSet(true) && !a.isFinishing()) a.doSignOut(); };
                    if (CloudSync.isBackupEnabled(a)) CloudSync.backupAll(a, (ok, msg) -> go.run()); else go.run();
                    new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(go, 4000);
                })
                .show();
    }

    private static void confirmRestore(HomeActivity a) {
        new android.app.AlertDialog.Builder(a)
                .setTitle("Restore from backup?")
                .setMessage("This phone's teams, matches, tournaments and stats will be replaced with your cloud backup.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Restore", (dd, w) -> {
                    Toast.makeText(a, "Restoring…", Toast.LENGTH_SHORT).show();
                    CloudSync.restore(a, (ok, msg) -> {
                        Toast.makeText(a, msg, Toast.LENGTH_LONG).show();
                        if (ok) a.recreate();
                    });
                })
                .show();
    }

    private static void addRow(HomeActivity a, LinearLayout list, int icon, String title, String sub, View.OnClickListener click) {
        if (list.getChildCount() > 0) list.addView(divider(a));
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(dark ? 0x22FFFFFF : 0x110F172A), null, new ColorDrawable(Color.WHITE)));
        row.setPadding(dp(a, 20), dp(a, 14), dp(a, 16), dp(a, 14));
        row.setClickable(true);
        row.setOnClickListener(click);

        ImageView ic = UiIcons.image(a, icon, accent, 20);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(dp(a, 20), dp(a, 20));
        il.setMarginEnd(dp(a, 16));
        row.addView(ic, il);

        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(a);
        t.setText(title);
        t.setTextSize(16.5f);
        t.setTextColor(ink);
        col.addView(t);
        if (sub != null && !sub.isEmpty()) {
            TextView s = new TextView(a);
            s.setText(sub);
            s.setTextSize(13);
            s.setTextColor(muted);
            s.setPadding(0, dp(a, 3), 0, 0);
            s.setLineSpacing(0, 1.1f);
            col.addView(s);
        }
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(UiIcons.image(a, R.drawable.ic_ui_chevron_right, dark ? 0xFF475569 : 0xFFCBD5E1, 16));
        list.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private static View divider(HomeActivity a) {
        View v = new View(a);
        v.setBackgroundColor(line);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(a, 1))));
        return v;
    }

    private static GradientDrawable round(HomeActivity a, int color, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(a, r));
        return g;
    }

    private static int dp(HomeActivity a, float v) { return Math.round(v * a.getResources().getDisplayMetrics().density); }
}
