package com.cricketscorez.proapp;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;

/** Dashboard-এর Test Match কার্ড: New match · Resume (select players → scoring) · Scoreboard। */
public final class TestMatchMenu {
    private TestMatchMenu() {}

    public static void show(final Activity a) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(a, 20), dp(a, 22), dp(a, 20), dp(a, 16));
        root.setBackground(round(a, "#FFFFFF", 22, null));

        LinearLayout head = new LinearLayout(a);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(UiIcons.badge(a, R.drawable.ic_ui_cricket, Color.parseColor("#DC2626"), 46, 24, 14));
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(a, 12), 0, 0, 0);
        col.addView(text(a, "Test Match", 18, "#0F172A", true));
        col.addView(text(a, "Two innings each · declare · follow-on", 12, "#64748B", false));
        head.addView(col);
        root.addView(head);

        final MatchData live = latestLiveTest(a);

        root.addView(row(a, R.drawable.ic_ui_plus, "#2563EB", "New Test Match",
                "Teams, days, toss → select players", v -> {
                    d.dismiss();
                    a.startActivity(new Intent(a, TestMatchSetupActivity.class));
                }), lp(a, 16));
        root.addView(row(a, R.drawable.ic_ui_play_solid, "#16A34A", "Resume Test Match",
                live == null ? "No test match in progress"
                        : live.test.teamA + " vs " + live.test.teamB + " · Day " + live.test.dayNumber(live.ballsBowled), v -> {
                    d.dismiss();
                    if (live == null) { Toast.makeText(a, "কোনো চলমান Test match নেই", Toast.LENGTH_SHORT).show(); return; }
                    Intent i = new Intent(a, MainActivity.class);
                    i.putExtra("RESUME_MATCH_DATA", live);
                    a.startActivity(i);
                }), lp(a, 8));
        root.addView(row(a, R.drawable.ic_ui_clipboard, "#7C3AED", "Test Scoreboards",
                "All innings scorecards & results", v -> {
                    d.dismiss();
                    Intent i = new Intent(a, MatchHistoryActivity.class);
                    i.putExtra("FILTER_TEST", true);
                    a.startActivity(i);
                }), lp(a, 8));

        d.setContentView(root);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setLayout((int) (a.getResources().getDisplayMetrics().widthPixels * 0.9), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    private static MatchData latestLiveTest(Activity a) {
        try {
            ArrayList<MatchData> all = DataManager.getAllMatches(a);
            for (MatchData m : all) {
                if (m == null || m.test == null || m.test.finished) continue;
                String s = m.matchStatus == null ? "" : m.matchStatus.toLowerCase();
                if (s.contains("won") || s.contains("tied") || s.contains("drawn")) continue;
                return m;
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static View row(Activity a, int icon, String color, String title, String sub, View.OnClickListener l) {
        LinearLayout r = new LinearLayout(a);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(a, 14), dp(a, 12), dp(a, 12), dp(a, 12));
        r.setBackground(round(a, "#F8FAFC", 16, "#E2E8F0"));
        r.addView(UiIcons.badge(a, icon, Color.parseColor(color), 40, 20, 12));
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(a, 12), 0, dp(a, 8), 0);
        c.addView(text(a, title, 15, "#0F172A", true));
        TextView s = text(a, sub, 12, "#64748B", false);
        s.setSingleLine(true);
        s.setEllipsize(android.text.TextUtils.TruncateAt.END);
        c.addView(s);
        r.addView(c, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(UiIcons.image(a, R.drawable.ic_ui_chevron_right, Color.parseColor("#94A3B8"), 18),
                new LinearLayout.LayoutParams(dp(a, 18), dp(a, 18)));
        r.setOnClickListener(l);
        return r;
    }

    private static LinearLayout.LayoutParams lp(Activity a, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, dp(a, top), 0, 0);
        return p;
    }

    private static GradientDrawable round(Activity a, String color, int r, String stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor(color));
        g.setCornerRadius(dp(a, r));
        if (stroke != null) g.setStroke(dp(a, 1), Color.parseColor(stroke));
        return g;
    }

    private static TextView text(Activity a, String s, int sp, String color, boolean bold) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(Color.parseColor(color));
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private static int dp(Activity a, int v) { return Math.round(v * a.getResources().getDisplayMetrics().density); }
}
