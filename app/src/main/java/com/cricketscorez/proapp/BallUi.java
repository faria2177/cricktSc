package com.cricketscorez.proapp;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Ball by Ball / Overs পর্দার ছোট UI টুকরো (চিপ, ট্যাব, সারাংশ কার্ড)। */
public final class BallUi {

    private BallUi() {}

    public static final int INK = Color.parseColor("#0F172A");
    public static final int MUTED = Color.parseColor("#64748B");
    public static final int LINE = Color.parseColor("#E2E8F0");

    static int dp(Activity a, float v) { return Math.round(v * a.getResources().getDisplayMetrics().density); }

    static GradientDrawable round(Activity a, int color, float r, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(a, r));
        if (stroke != 0) d.setStroke(dp(a, 1), stroke);
        return d;
    }

    /** {fill, text, stroke} — বলের ধরন অনুযায়ী রং। */
    public static int[] colors(BallEvent e, int batRuns) {
        String et = e.extraType == null ? "" : e.extraType;
        if (e.isWicket) return new int[]{Color.parseColor("#DC2626"), Color.WHITE, 0};
        if (batRuns == 6) return new int[]{Color.parseColor("#7C3AED"), Color.WHITE, 0};
        if (batRuns == 4) return new int[]{Color.parseColor("#2563EB"), Color.WHITE, 0};
        if (e.isExtra) {
            if ("WD".equals(et) || "NB".equals(et)) return new int[]{Color.parseColor("#FEF3C7"), Color.parseColor("#B45309"), Color.parseColor("#FCD34D")};
            return new int[]{Color.parseColor("#E0F2FE"), Color.parseColor("#0369A1"), Color.parseColor("#BAE6FD")};
        }
        if (e.runs == 0) return new int[]{Color.parseColor("#F8FAFC"), Color.parseColor("#94A3B8"), LINE};
        return new int[]{Color.parseColor("#F0FDF4"), Color.parseColor("#15803D"), Color.parseColor("#BBF7D0")};
    }

    /** গোল বল-চিপ। */
    public static TextView ballChip(Activity a, BallFeed.Ball b, int sizeDp) {
        TextView t = new TextView(a);
        String txt = BallFeed.chip(b.e);
        t.setText(txt);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(null, Typeface.BOLD);
        t.setTextSize(txt.length() > 3 ? 9.5f : txt.length() > 2 ? 10.5f : 12.5f);
        int[] c = colors(b.e, b.batRuns);
        t.setTextColor(c[1]);
        GradientDrawable d = new GradientDrawable();
        d.setShape(txt.length() > 2 ? GradientDrawable.RECTANGLE : GradientDrawable.OVAL);
        if (txt.length() > 2) d.setCornerRadius(dp(a, sizeDp / 2f));
        d.setColor(c[0]);
        if (c[2] != 0) d.setStroke(dp(a, 1), c[2]);
        t.setBackground(d);
        t.setMinWidth(dp(a, sizeDp));
        t.setPadding(txt.length() > 2 ? dp(a, 6) : 0, 0, txt.length() > 2 ? dp(a, 6) : 0, 0);
        t.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(a, sizeDp)));
        return t;
    }

    public static TextView pill(Activity a, String text, int fg, int bg) {
        TextView t = new TextView(a);
        t.setText(text);
        t.setTextSize(10.5f);
        t.setTypeface(null, Typeface.BOLD);
        t.setTextColor(fg);
        t.setBackground(round(a, bg, 20, 0));
        t.setPadding(dp(a, 8), dp(a, 3), dp(a, 8), dp(a, 3));
        t.setSingleLine(true);
        return t;
    }

    /** ইনিংস ট্যাব। onPick(index) */
    public interface OnPick { void onPick(int index); }

    public static void tabs(Activity a, LinearLayout holder, List<BallFeed.Innings> inns, int selected, OnPick pick) {
        holder.removeAllViews();
        holder.setBackground(round(a, Color.parseColor("#F1F5F9"), 14, 0));
        holder.setPadding(dp(a, 3), dp(a, 3), dp(a, 3), dp(a, 3));
        for (int i = 0; i < inns.size(); i++) {
            final int idx = i;
            BallFeed.Innings in = inns.get(i);
            boolean on = i == selected;
            LinearLayout tab = new LinearLayout(a);
            tab.setOrientation(LinearLayout.VERTICAL);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(dp(a, 6), dp(a, 7), dp(a, 6), dp(a, 7));
            if (on) { tab.setBackground(round(a, Color.WHITE, 11, 0)); tab.setElevation(dp(a, 1)); }
            TextView t = new TextView(a);
            t.setText(in.team.isEmpty() ? (i == 0 ? "1st Innings" : "2nd Innings") : in.team);
            t.setTextSize(13);
            t.setTypeface(null, Typeface.BOLD);
            t.setTextColor(on ? INK : MUTED);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setGravity(Gravity.CENTER);
            tab.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView s = new TextView(a);
            s.setText((i == 0 ? "1st inns · " : "2nd inns · ") + in.runs + "/" + in.wkts + " (" + in.oversText() + ")");
            s.setTextSize(11);
            s.setTextColor(on ? Color.parseColor("#2563EB") : Color.parseColor("#94A3B8"));
            s.setGravity(Gravity.CENTER);
            tab.addView(s, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            tab.setOnClickListener(v -> pick.onPick(idx));
            holder.addView(tab, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
    }

    /** ইনিংসের সারাংশ: স্কোর, রান রেট, ৪/৬, এক্সট্রা, ডট। */
    public static View summary(Activity a, BallFeed.Innings in) {
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(a, Color.WHITE, 18, LINE));
        card.setPadding(dp(a, 16), dp(a, 14), dp(a, 16), dp(a, 14));

        LinearLayout top = new LinearLayout(a);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView team = new TextView(a);
        team.setText(in.team);
        team.setTextSize(13);
        team.setTypeface(null, Typeface.BOLD);
        team.setTextColor(MUTED);
        col.addView(team);
        TextView sc = new TextView(a);
        sc.setText(in.runs + "/" + in.wkts);
        sc.setTextSize(28);
        sc.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        sc.setTextColor(INK);
        col.addView(sc);
        top.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout right = new LinearLayout(a);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.END);
        TextView ov = new TextView(a);
        ov.setText(in.oversText() + " ov");
        ov.setTextSize(15);
        ov.setTypeface(null, Typeface.BOLD);
        ov.setTextColor(INK);
        ov.setGravity(Gravity.END);
        right.addView(ov);
        TextView rr = new TextView(a);
        rr.setText("RR " + String.format(Locale.US, "%.2f", in.runRate()));
        rr.setTextSize(12);
        rr.setTextColor(Color.parseColor("#2563EB"));
        rr.setTypeface(null, Typeface.BOLD);
        rr.setGravity(Gravity.END);
        right.addView(rr);
        top.addView(right);
        card.addView(top);

        LinearLayout stats = new LinearLayout(a);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        stats.setPadding(0, dp(a, 12), 0, 0);
        String[][] it = {{String.valueOf(in.fours), "Fours", "#2563EB"}, {String.valueOf(in.sixes), "Sixes", "#7C3AED"},
                {String.valueOf(in.extras), "Extras", "#B45309"}, {String.valueOf(in.dots), "Dots", "#64748B"}};
        for (int i = 0; i < it.length; i++) {
            LinearLayout box = new LinearLayout(a);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER);
            box.setBackground(round(a, Color.parseColor("#F8FAFC"), 12, 0));
            box.setPadding(0, dp(a, 7), 0, dp(a, 7));
            TextView v = new TextView(a);
            v.setText(it[i][0]);
            v.setTextSize(16);
            v.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            v.setTextColor(Color.parseColor(it[i][2]));
            v.setGravity(Gravity.CENTER);
            box.addView(v, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView l = new TextView(a);
            l.setText(it[i][1]);
            l.setTextSize(10.5f);
            l.setTextColor(MUTED);
            l.setGravity(Gravity.CENTER);
            box.addView(l, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.setMarginStart(dp(a, 6));
            stats.addView(box, lp);
        }
        card.addView(stats);
        return card;
    }

    public static View empty(Activity a, String msg) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setBackground(round(a, Color.WHITE, 18, LINE));
        box.setPadding(dp(a, 24), dp(a, 32), dp(a, 24), dp(a, 32));
        box.addView(UiIcons.badge(a, R.drawable.ic_ui_activity, Color.parseColor("#64748B"), 56, 26, 18));
        TextView t = new TextView(a);
        t.setText(msg);
        t.setTextSize(14);
        t.setTextColor(MUTED);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(a, 12), 0, 0);
        box.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    /** ম্যাচের দুই ইনিংস (প্রথমটা আগে)। */
    public static List<BallFeed.Innings> innings(MatchData m) {
        List<BallFeed.Innings> l = new ArrayList<>();
        String bat1 = m.teamBattingFirst != null && !m.teamBattingFirst.isEmpty() ? m.teamBattingFirst : m.team1Name;
        String bat2 = m.teamBattingSecond != null && !m.teamBattingSecond.isEmpty() ? m.teamBattingSecond : m.team2Name;
        if (m.isSecondInnings) {
            l.add(BallFeed.build(bat1, m.ballHistoryInn1, m.fallOfWicketsInn1, m.batsmanHistoryInn1));
            l.add(BallFeed.build(bat2, m.ballHistory, m.fallOfWickets, m.batsmanHistory));
        } else {
            l.add(BallFeed.build(bat1, m.ballHistory, m.fallOfWickets, m.batsmanHistory));
            l.add(BallFeed.build(bat2, null, null, null));
        }
        return l;
    }

    public static void lp(View v, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = top;
        v.setLayoutParams(p);
    }
}
