package com.cricketscorez.proapp;

import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Build;
import androidx.appcompat.app.AlertDialog;

/**
 * ExitDialogHelper
 * Unified exit confirmation dialog utility that can be invoked from any
 * Activity's onBackPressed() or OnBackPressedCallback / handleOnBackPressed() method.
 * Uses standard AlertDialog with 'Yes' and 'No' buttons to exit the application properly.
 */
public class ExitDialogHelper {

    private static final String DEFAULT_TITLE = "Exit Cricket Scorez Pro?";
    private static final String DEFAULT_MESSAGE = "Your matches and settings are saved.";
    private static final String DEFAULT_POSITIVE = "Exit";
    private static final String DEFAULT_NEGATIVE = "Cancel";

    /**
     * Shows a standard exit confirmation dialog.
     * When the user taps "Yes", finishAffinity() is called to exit the app.
     *
     * @param activity The host activity context.
     */
    public static void show(Activity activity) {
        show(activity, DEFAULT_TITLE, DEFAULT_MESSAGE, DEFAULT_POSITIVE, DEFAULT_NEGATIVE, null);
    }

    /**
     * Shows a standard exit confirmation dialog with a custom exit action.
     *
     * @param activity The host activity context.
     * @param onConfirmExit Custom runnable to execute on exit, or null to finishAffinity().
     */
    public static void show(Activity activity, Runnable onConfirmExit) {
        show(activity, DEFAULT_TITLE, DEFAULT_MESSAGE, DEFAULT_POSITIVE, DEFAULT_NEGATIVE, onConfirmExit);
    }

    /**
     * Full configuration method to display the exit dialog.
     *
     * @param activity The host activity context.
     * @param title Title of the dialog.
     * @param message Message body.
     * @param positiveText Positive button text (e.g., "Yes").
     * @param negativeText Negative button text (e.g., "No").
     * @param onConfirmExit Callback when positive button is clicked (if null, calls finishAffinity()).
     */
    public static void show(
            final Activity activity,
            String title,
            String message,
            String positiveText,
            String negativeText,
            final Runnable onConfirmExit) {

        if (activity == null || activity.isFinishing()) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1 && activity.isDestroyed()) {
            return;
        }

        // ── Modern card dialog ───────────────────────────────────────────────
        final float den = activity.getResources().getDisplayMetrics().density;
        boolean dark = false;
        try { dark = ThemeManager.isDarkVariant(activity); } catch (Throwable ignored) {}

        android.widget.LinearLayout root = new android.widget.LinearLayout(activity);
        root.setOrientation(android.widget.LinearLayout.VERTICAL);
        root.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(dark ? 0xFF1E293B : 0xFFFFFFFF);
        bg.setCornerRadius(24 * den);
        root.setBackground(bg);
        root.setPadding((int) (24 * den), (int) (26 * den), (int) (24 * den), (int) (20 * den));

        android.widget.FrameLayout badge = UiIcons.badge(activity, R.drawable.ic_ui_logout, 0xFFDC2626, 52, 26, 16);
        android.widget.LinearLayout.LayoutParams blp = new android.widget.LinearLayout.LayoutParams((int) (56 * den), (int) (56 * den));
        blp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        badge.setLayoutParams(blp);
        root.addView(badge);

        android.widget.TextView tvT = new android.widget.TextView(activity);
        tvT.setText(title != null ? title : DEFAULT_TITLE);
        tvT.setTextSize(20);
        tvT.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
        tvT.setTextColor(dark ? 0xFFF1F5F9 : 0xFF0F172A);
        tvT.setPadding(0, (int) (16 * den), 0, 0);
        tvT.setGravity(android.view.Gravity.CENTER);
        root.addView(tvT, new android.widget.LinearLayout.LayoutParams(-1, -2));

        android.widget.TextView tvM = new android.widget.TextView(activity);
        tvM.setText(message != null ? message : DEFAULT_MESSAGE);
        tvM.setTextSize(14);
        tvM.setTextColor(dark ? 0xFF94A3B8 : 0xFF64748B);
        tvM.setPadding(0, (int) (6 * den), 0, 0);
        tvM.setGravity(android.view.Gravity.CENTER);
        root.addView(tvM, new android.widget.LinearLayout.LayoutParams(-1, -2));

        final android.app.Dialog dialog = new android.app.Dialog(activity);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        android.widget.LinearLayout row = new android.widget.LinearLayout(activity);
        row.setPadding(0, (int) (22 * den), 0, 0);
        row.setLayoutParams(new android.widget.LinearLayout.LayoutParams(-1, -2));
        android.widget.TextView btnNo = exitButton(activity, negativeText != null ? negativeText : DEFAULT_NEGATIVE,
                dark ? 0xFF334155 : 0xFFF1F5F9, dark ? 0xFFE2E8F0 : 0xFF334155, den);
        android.widget.TextView btnYes = exitButton(activity, positiveText != null ? positiveText : DEFAULT_POSITIVE,
                0xFFDC2626, 0xFFFFFFFF, den);
        android.widget.LinearLayout.LayoutParams l = new android.widget.LinearLayout.LayoutParams(0, (int) (50 * den), 1f);
        l.setMargins(0, 0, (int) (6 * den), 0);
        android.widget.LinearLayout.LayoutParams r = new android.widget.LinearLayout.LayoutParams(0, (int) (50 * den), 1f);
        r.setMargins((int) (6 * den), 0, 0, 0);
        row.addView(btnNo, l);
        row.addView(btnYes, r);
        root.addView(row);

        btnNo.setOnClickListener(v -> dialog.dismiss());
        btnYes.setOnClickListener(v -> {
            dialog.dismiss();
            if (onConfirmExit != null) onConfirmExit.run();
            else activity.finishAffinity();
        });

        dialog.setContentView(root);
        dialog.setCancelable(true);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            dialog.getWindow().setLayout((int) (activity.getResources().getDisplayMetrics().widthPixels * 0.86f),
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private static android.widget.TextView exitButton(Activity a, String text, int bg, int fg, float den) {
        android.widget.TextView b = new android.widget.TextView(a);
        b.setText(text);
        b.setTextSize(15);
        b.setTypeface(null, android.graphics.Typeface.BOLD);
        b.setTextColor(fg);
        b.setGravity(android.view.Gravity.CENTER);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(bg);
        g.setCornerRadius(14 * den);
        b.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x22000000), g, null));
        b.setClickable(true);
        return b;
    }
}
