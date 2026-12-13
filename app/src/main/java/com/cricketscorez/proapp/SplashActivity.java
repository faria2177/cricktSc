package com.cricketscorez.proapp;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/**
 * Splash + Sign-in — এক পর্দায়:
 *  1. লোগো + পাতলা লোডিং লাইন।
 *  2. লগইন করা (বা আগে অতিথি বাছা) থাকলে সরাসরি Home।
 *  3. নইলে লোগোর নিচে "Connect with Google" ও "Continue as guest" (আর "Sign in with email")।
 *  4. Google → অ্যাকাউন্ট বাছাই → "Signing in…" → Cloud backup ডায়ালগ →
 *     "Checking for backup…" → রিস্টোর / "No backup found…" → Home।
 */
public class SplashActivity extends Activity {

    public static final String EXTRA_SIGN_IN = "show_sign_in";
    private static final String PREF = "AuthPrefs";
    private static final long SHOW_MS = 1300;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private View logoBox, line, buttons, center;
    private TextView status;
    private boolean busy = false;

    public static void setGuest(Context c, boolean guest) {
        c.getApplicationContext().getSharedPreferences(PREF, MODE_PRIVATE).edit().putBoolean("guest", guest).apply();
    }

    private static boolean isGuest(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREF, MODE_PRIVATE).getBoolean("guest", false);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // অ্যাপ আগে থেকেই খোলা থাকলে (launcher আবার চাপলে) splash আবার নয়
        if (!isTaskRoot() && getIntent() != null && getIntent().hasCategory(Intent.CATEGORY_LAUNCHER)
                && Intent.ACTION_MAIN.equals(getIntent().getAction())) {
            finish();
            return;
        }

        setContentView(R.layout.activity_splash);
        center = findViewById(R.id.splashCenter);
        logoBox = findViewById(R.id.splashLogoBox);
        line = findViewById(R.id.splashLine);
        buttons = findViewById(R.id.splashButtons);
        status = findViewById(R.id.splashStatus);
        ((TextView) findViewById(R.id.splashVersion)).setText("Version " + AppUpdater.installedVersionName(this));

        findViewById(R.id.btnSplashGoogle).setOnClickListener(v -> startGoogle());
        findViewById(R.id.btnSplashGuest).setOnClickListener(v -> {
            if (busy) return;
            setGuest(this, true);
            goHome();
        });
        findViewById(R.id.btnSplashEmail).setOnClickListener(v -> {
            if (busy) return;
            startActivity(new Intent(this, LoginActivity.class));
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        });

        animateIn();
        boolean forceSignIn = getIntent() != null && getIntent().getBooleanExtra(EXTRA_SIGN_IN, false);
        handler.postDelayed(() -> {
            if (isFinishing()) return;
            if (!forceSignIn && (currentUser() != null || isGuest(this))) goHome();
            else showOptions();
        }, forceSignIn ? 500 : SHOW_MS);
    }

    private static FirebaseUser currentUser() {
        try { return FirebaseAuth.getInstance().getCurrentUser(); } catch (Exception e) { return null; }
    }

    // ── animation ────────────────────────────────────────────────────────
    private void animateIn() {
        View ring = findViewById(R.id.splashRing);
        View title = findViewById(R.id.splashTitle);
        View tagline = findViewById(R.id.splashTagline);
        View bottom = findViewById(R.id.splashBottom);

        logoBox.setScaleX(0.6f);
        logoBox.setScaleY(0.6f);
        logoBox.setAlpha(0f);
        logoBox.animate().scaleX(1f).scaleY(1f).alpha(1f)
                .setDuration(600).setInterpolator(new OvershootInterpolator(1.4f)).start();
        ring.setScaleX(0.8f);
        ring.setScaleY(0.8f);
        ring.animate().scaleX(1.12f).scaleY(1.12f).alpha(0.35f)
                .setStartDelay(350).setDuration(1100).setInterpolator(new DecelerateInterpolator()).start();

        float dy = 24 * getResources().getDisplayMetrics().density;
        for (View v : new View[]{title, tagline}) {
            v.setAlpha(0f);
            v.setTranslationY(dy);
        }
        title.animate().alpha(1f).translationY(0).setStartDelay(300).setDuration(500).setInterpolator(new DecelerateInterpolator()).start();
        tagline.animate().alpha(1f).translationY(0).setStartDelay(450).setDuration(500).setInterpolator(new DecelerateInterpolator()).start();
        line.setAlpha(0f);
        line.animate().alpha(1f).setStartDelay(500).setDuration(300).start();
        bottom.setAlpha(0f);
        bottom.animate().alpha(1f).setStartDelay(700).setDuration(400).start();
    }

    /** লোডিং লাইন সরিয়ে সাইন-ইন বাটন — লোগো একটু ওপরে ওঠে। */
    private void showOptions() {
        busy = false;
        line.animate().alpha(0f).setDuration(200).withEndAction(() -> line.setVisibility(View.GONE)).start();
        status.setVisibility(View.GONE);
        buttons.setVisibility(View.VISIBLE);
        buttons.setAlpha(0f);
        buttons.setTranslationY(30 * getResources().getDisplayMetrics().density);
        buttons.animate().alpha(1f).translationY(0).setDuration(420).setInterpolator(new DecelerateInterpolator()).start();
        center.animate().translationY(-28 * getResources().getDisplayMetrics().density).setDuration(420)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    /** বাটন লুকিয়ে লোডিং লাইন + অবস্থা লেখা। */
    private void showWorking(String text) {
        busy = true;
        buttons.animate().alpha(0f).setDuration(180).withEndAction(() -> buttons.setVisibility(View.GONE)).start();
        line.setVisibility(View.VISIBLE);
        line.setAlpha(1f);
        if (text == null || text.isEmpty()) {
            status.setVisibility(View.GONE);
        } else {
            status.setText(text);
            status.setVisibility(View.VISIBLE);
        }
    }

    // ── Google sign-in flow ──────────────────────────────────────────────
    private void startGoogle() {
        if (busy) return;
        showWorking("");
        GoogleSignInHelper.signIn(this, new GoogleSignInHelper.Result() {
            @Override public void onSuccess(FirebaseUser user) {
                if (isFinishing()) return;
                setGuest(SplashActivity.this, false);
                String name = user.getDisplayName() != null ? user.getDisplayName() : "";
                showWorking(name.isEmpty() ? "Signed in" : "Welcome, " + name.split(" ")[0]);
                handler.postDelayed(() -> showBackupDialog(), 500);
            }
            @Override public void onCancel() { if (!isFinishing()) showOptions(); }
            @Override public void onError(String message) {
                if (isFinishing()) return;
                Toast.makeText(SplashActivity.this, message, Toast.LENGTH_LONG).show();
                showOptions();
            }
        });
    }

    /** Cloud backup সম্পর্কে জানানো — Continue হলে ব্যাকআপ চেক/রিস্টোর, Not now হলে অটো-ব্যাকআপ বন্ধ। */
    private void showBackupDialog() {
        if (isFinishing()) return;
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setCancelable(false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(round(Color.WHITE, 22));
        root.setPadding(dp(22), dp(24), dp(22), dp(18));

        root.addView(UiIcons.badge(this, R.drawable.ic_ui_upload, Color.parseColor("#2563EB"), 54, 26, 17));
        TextView t = new TextView(this);
        t.setText("Cloud backup");
        t.setTextSize(19);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setTextColor(Color.parseColor("#0F172A"));
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(14), 0, dp(6));
        root.addView(t, full());
        TextView m = new TextView(this);
        FirebaseUser u = currentUser();
        String mail = u != null && u.getEmail() != null ? u.getEmail() : "your Google account";
        m.setText("Your teams, matches, tournaments and player stats will be backed up to " + mail
                + " and kept in sync automatically. If a backup already exists, it can be restored now.");
        m.setTextSize(14);
        m.setLineSpacing(0, 1.15f);
        m.setTextColor(Color.parseColor("#475569"));
        m.setGravity(Gravity.CENTER);
        root.addView(m, full());

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(20), 0, 0);
        TextView later = pill("Not now", false);
        TextView ok = pill("Continue", true);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, dp(48), 1f);
        l1.setMarginEnd(dp(10));
        row.addView(later, l1);
        row.addView(ok, new LinearLayout.LayoutParams(0, dp(48), 1.3f));
        root.addView(row, full());

        later.setOnClickListener(v -> {
            d.dismiss();
            CloudSync.setBackupEnabled(this, false);
            CloudSync.markChecked(this);
            goHome();
        });
        ok.setOnClickListener(v -> {
            d.dismiss();
            CloudSync.setBackupEnabled(this, true);
            checkBackup();
        });

        d.setContentView(root);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.86f), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    private void checkBackup() {
        showWorking("Checking for backup…");
        CloudSync.peekBackup((ok, at) -> {
            if (isFinishing()) return;
            if (!ok) {
                // নেটওয়ার্ক নেই — Home পরে আবার চেষ্টা করবে
                showWorking("Couldn't reach the cloud — will try again later");
                handler.postDelayed(this::goHome, 1200);
                return;
            }
            if (at == null) {
                showWorking("No backup found…");
                CloudSync.backupAll(this, null);   // ফোনে ডেটা থাকলে প্রথম ব্যাকআপ
                CloudSync.markChecked(this);
                handler.postDelayed(this::goHome, 1200);
            } else if (!CloudSync.hasLocalData(this)) {
                restore();
            } else {
                askRestore(at);
            }
        });
    }

    private void restore() {
        showWorking("Restoring your data…");
        CloudSync.restore(this, (ok, msg) -> {
            if (isFinishing()) return;
            if (ok) CloudSync.markChecked(this);
            showWorking(ok ? "Backup restored" : msg);
            handler.postDelayed(this::goHome, ok ? 800 : 1500);
        });
    }

    private void askRestore(long at) {
        String when = new java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault())
                .format(new java.util.Date(at));
        new android.app.AlertDialog.Builder(this)
                .setTitle("Backup found")
                .setMessage("Your Google account has a backup from " + when + ", and this phone also has data.\n\n"
                        + "• Restore: replace this phone's data with the backup\n"
                        + "• Keep phone data: upload this phone's data to the cloud instead")
                .setCancelable(false)
                .setPositiveButton("Restore", (dd, w) -> restore())
                .setNegativeButton("Keep phone data", (dd, w) -> {
                    CloudSync.backupAll(this, null);
                    CloudSync.markChecked(this);
                    goHome();
                })
                .show();
    }

    // ── helpers ──────────────────────────────────────────────────────────
    private void goHome() {
        if (isFinishing()) return;
        Intent next = new Intent(this, HomeActivity.class);
        next.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(next);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private GradientDrawable round(int color, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(r));
        return g;
    }

    private LinearLayout.LayoutParams full() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private TextView pill(String text, boolean primary) {
        TextView b = new TextView(this);
        b.setText(text);
        b.setGravity(Gravity.CENTER);
        b.setTextSize(15);
        b.setTypeface(null, Typeface.BOLD);
        b.setTextColor(primary ? Color.WHITE : Color.parseColor("#334155"));
        b.setBackground(round(Color.parseColor(primary ? "#2563EB" : "#F1F5F9"), 14));
        b.setClickable(true);
        return b;
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (busy) return;   // সাইন-ইন/রিস্টোর চলার সময় নয়
        handler.removeCallbacksAndMessages(null);
        finish();
    }
}
