package com.cricketscorez.proapp;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * UiIcons — ছোট helper: emoji-র বদলে আধুনিক line vector আইকন (res/drawable/ic_ui_*) ব্যবহার করার জন্য।
 */
public final class UiIcons {

    private UiIcons() {}

    private static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** Tinted, sized drawable (bounds set — compound drawable হিসেবে ব্যবহারযোগ্য). */
    public static Drawable get(Context c, int resId, int color, int sizeDp) {
        Drawable d = c.getDrawable(resId);
        if (d == null) return null;
        d = d.mutate();
        d.setTint(color);
        int px = dp(c, sizeDp);
        d.setBounds(0, 0, px, px);
        return d;
    }

    /** একটি tinted ImageView (নির্দিষ্ট সাইজ, center gravity সহ LinearLayout params). */
    public static ImageView image(Context c, int resId, int color, int sizeDp) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(resId);
        iv.setColorFilter(color);
        iv.setImportantForAccessibility(ImageView.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp));
        lp.gravity = android.view.Gravity.CENTER;
        iv.setLayoutParams(lp);
        return iv;
    }


    /** TextView/Button-এর লেখার শুরুতে আইকন বসানো. */
    public static void setStart(TextView tv, int resId, int color, int sizeDp, int paddingDp) {
        Context c = tv.getContext();
        tv.setCompoundDrawables(get(c, resId, color, sizeDp), null, null, null);
        tv.setCompoundDrawablePadding(dp(c, paddingDp));
    }

    /** Header-এ ব্যবহারের জন্য: রাউন্ডেড টিন্টেড ব্যাজের ভেতরে আইকন. */
    public static android.widget.FrameLayout badge(Context c, int resId, int color, int boxDp, int iconDp, float radiusDp) {
        android.widget.FrameLayout box = new android.widget.FrameLayout(c);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(dp(c, radiusDp));
        bg.setColor((color & 0x00FFFFFF) | 0x24000000);
        box.setBackground(bg);
        ImageView iv = new ImageView(c);
        iv.setImageResource(resId);
        iv.setColorFilter(color);
        iv.setImportantForAccessibility(ImageView.IMPORTANT_FOR_ACCESSIBILITY_NO);
        android.widget.FrameLayout.LayoutParams ilp = new android.widget.FrameLayout.LayoutParams(dp(c, iconDp), dp(c, iconDp));
        ilp.gravity = android.view.Gravity.CENTER;
        box.addView(iv, ilp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, boxDp), dp(c, boxDp));
        lp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        box.setLayoutParams(lp);
        return box;
    }

    /** আইকন + লেখা এক লাইনে, centered button-এও লেখার ঠিক পাশে থাকে (ImageSpan). */
    public static void setInline(TextView tv, int resId, int color, int sizeDp, CharSequence text) {
        Drawable d = get(tv.getContext(), resId, color, sizeDp);
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(
                (text == null || text.length() == 0) ? "\u00A0" : "\u00A0\u00A0\u00A0");
        if (text != null) sb.append(text);
        if (d != null) {
            int align = android.os.Build.VERSION.SDK_INT >= 29
                    ? android.text.style.DynamicDrawableSpan.ALIGN_CENTER
                    : android.text.style.DynamicDrawableSpan.ALIGN_BOTTOM;
            sb.setSpan(new android.text.style.ImageSpan(d, align), 0, 1,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        tv.setText(sb);
    }
}
