package com.cricketscorez.proapp;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;

import com.google.firebase.auth.FirebaseAuth;

/**
 * Splash screen — লোগো, নাম ও ট্যাগলাইনের ছোট অ্যানিমেশন, তারপর:
 *  লগইন করা থাকলে সরাসরি Home, নইলে Login।
 */
public class SplashActivity extends Activity {

    private static final long SHOW_MS = 1600;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean launched = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // অ্যাপ আগে থেকেই খোলা থাকলে (launcher আবার চাপলে) splash আবার দেখানো নয়
        if (!isTaskRoot() && getIntent() != null && getIntent().hasCategory(Intent.CATEGORY_LAUNCHER)
                && Intent.ACTION_MAIN.equals(getIntent().getAction())) {
            finish();
            return;
        }

        setContentView(R.layout.activity_splash);

        TextView ver = findViewById(R.id.splashVersion);
        ver.setText("Version " + AppUpdater.installedVersionName(this));

        animateIn();
        handler.postDelayed(this::goNext, SHOW_MS);
    }

    private void animateIn() {
        View logoBox = findViewById(R.id.splashLogoBox);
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
        title.setAlpha(0f);
        title.setTranslationY(dy);
        title.animate().alpha(1f).translationY(0).setStartDelay(300).setDuration(500)
                .setInterpolator(new DecelerateInterpolator()).start();

        tagline.setAlpha(0f);
        tagline.setTranslationY(dy);
        tagline.animate().alpha(1f).translationY(0).setStartDelay(450).setDuration(500)
                .setInterpolator(new DecelerateInterpolator()).start();

        bottom.setAlpha(0f);
        bottom.animate().alpha(1f).setStartDelay(700).setDuration(400).start();
    }

    private void goNext() {
        if (launched || isFinishing()) return;
        launched = true;
        boolean signedIn = false;
        try {
            signedIn = FirebaseAuth.getInstance().getCurrentUser() != null;
        } catch (Exception ignored) {}
        Intent next = new Intent(this, signedIn ? HomeActivity.class : LoginActivity.class);
        if (getIntent() != null && getIntent().getExtras() != null) next.putExtras(getIntent().getExtras());
        startActivity(next);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        // splash-এর সময় back চাপলে অ্যাপ বন্ধ
        handler.removeCallbacksAndMessages(null);
        finish();
    }
}
