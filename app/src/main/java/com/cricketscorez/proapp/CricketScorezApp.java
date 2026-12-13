package com.cricketscorez.proapp;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.util.Log;
import com.google.firebase.FirebaseApp;

public class CricketScorezApp extends Application {

    private static final String TAG = "CricketScorezApp";
    private static java.lang.ref.WeakReference<Activity> current = new java.lang.ref.WeakReference<>(null);

    /** এখন সামনে থাকা Activity (না থাকলে null)। */
    public static Activity currentActivity() { return current.get(); }

    @Override
    public void onCreate() {
        super.onCreate();

        initFirebaseSafely();

        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
                ThemeManager.applyStatusBar(activity);
                FullScreen.apply(activity);
            }

            @Override
            public void onActivityStarted(Activity activity) {}

            @Override
            public void onActivityResumed(Activity activity) {
                ThemeManager.applyStatusBar(activity);
                FullScreen.apply(activity);   // dialog/keyboard-এর পর আবার full screen
                current = new java.lang.ref.WeakReference<>(activity);
                // হোম স্ক্রিনে ফিরলেই আপডেট চেক / আটকে থাকা ইনস্টল (স্কোরিংয়ের মাঝে নয়)
                if (activity instanceof HomeActivity) AppUpdater.autoCheck(activity);
            }

            @Override
            public void onActivityPaused(Activity activity) {
                if (current.get() == activity) current = new java.lang.ref.WeakReference<>(null);
            }

            @Override
            public void onActivityStopped(Activity activity) {}

            @Override
            public void onActivitySaveInstanceState(Activity activity, Bundle outState) {}

            @Override
            public void onActivityDestroyed(Activity activity) {}
        });
    }

    private void initFirebaseSafely() {
        try {
            FirebaseApp.initializeApp(this);
        } catch (Exception e) {
            Log.w(TAG, "Firebase initialization skipped or deferred: " + e.getMessage());
        }
    }
}
