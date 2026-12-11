package com.cricketscorez.proapp;

import android.app.Activity;
import android.os.Build;
import android.view.Window;
import android.view.WindowManager;

import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/**
 * FullScreen — পুরো অ্যাপ immersive full screen।
 * Status bar ও navigation bar লুকানো থাকে; কিনারা থেকে swipe করলে
 * কিছুক্ষণের জন্য দেখা যায়, তারপর আবার লুকিয়ে যায়।
 */
public final class FullScreen {
    private FullScreen() {}

    public static void apply(Activity a) {
        if (a == null) return;
        try {
            Window w = a.getWindow();
            if (Build.VERSION.SDK_INT >= 28) {
                WindowManager.LayoutParams lp = w.getAttributes();
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                w.setAttributes(lp);
            }
            WindowInsetsControllerCompat c = WindowCompat.getInsetsController(w, w.getDecorView());
            c.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            c.hide(WindowInsetsCompat.Type.systemBars());
        } catch (Exception ignored) {}
    }
}
