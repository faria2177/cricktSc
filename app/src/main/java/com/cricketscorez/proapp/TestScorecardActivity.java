package com.cricketscorez.proapp;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;

/**
 * Test match-এর পূর্ণ স্কোরকার্ড — প্রতিটি ইনিংস আলাদা ট্যাবে
 * (ব্যাটিং, বোলিং, extras, fall of wickets), উপরে ম্যাচের সারাংশ।
 */
public class TestScorecardActivity extends Activity {

    private MatchData md;
    private final ArrayList<TestMatch.Innings> list = new ArrayList<>();
    private LinearLayout tabsRow, body;
    private int selected = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        md = (MatchData) getIntent().getSerializableExtra("MATCH_DATA");
        if (md == null || md.test == null) { finish(); return; }
        TestMatch tm = md.test;
        list.addAll(tm.innings);
        if (!tm.finished) {
            TestMatch.Innings live = md.archiveTestInnings(false);   // চলতি ইনিংস (কপির উপর)
            if (live.balls > 0 || live.runs > 0 || tm.innings.isEmpty()) list.add(live);
        }
        selected = Math.max(0, list.size() - 1);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#F1F5F9"));

        // header
        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setBackgroundResource(R.drawable.bg_header_light);
        hdr.setPadding(dp(12), dp(10), dp(14), dp(10));
        ImageView back = new ImageView(this);
        back.setImageResource(R.drawable.ic_ui_arrow_left);
        back.setColorFilter(Color.parseColor("#0F172A"));
        back.setBackgroundResource(R.drawable.bg_action_edit);
        back.setPadding(dp(10), dp(10), dp(10), dp(10));
        back.setOnClickListener(v -> finish());
        hdr.addView(back, new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), 0, 0, 0);
        col.addView(text("Test Scorecard", 18, "#0F172A", true));
        col.addView(text(tm.teamA + " vs " + tm.teamB + " · " + tm.days + "-day Test", 12, "#64748B", false));
        hdr.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(hdr, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView sv = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(14), dp(12), dp(14), dp(24));
        sv.addView(content);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        content.addView(summaryCard(tm), full(0));

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        tabsRow = new LinearLayout(this);
        tabsRow.setOrientation(LinearLayout.HORIZONTAL);
        hs.addView(tabsRow);
        content.addView(hs, full(14));

        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        content.addView(body, full(10));

        setContentView(root);
        render();
    }

    private View summaryCard(TestMatch tm) {
        LinearLayout c = card();
        String cur = tm.finished ? "" : md.getBattingTeamName();
        for (String team : new String[]{tm.teamA, tm.teamB}) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(4), 0, dp(4));
            boolean win = tm.result != null && tm.result.toLowerCase().startsWith(team.toLowerCase() + " won");
            TextView n = text(team, 15, win ? "#0F172A" : "#334155", true);
            row.addView(n, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView s = text(tm.scoreLine(team, cur, md.totalRuns, md.totalWickets), 15, "#0F172A", win || team.equals(cur));
            row.addView(s);
            c.addView(row);
        }
        String status;
        if (tm.finished && tm.result != null && !tm.result.isEmpty()) status = tm.result.replace("!", "");
        else status = "Day " + tm.dayNumber(md.ballsBowled) + " · " + ordinal(tm.currentNumber()) + " innings in progress";
        TextView st = text(status, 13, tm.finished ? "#1D4ED8" : "#B45309", true);
        st.setPadding(0, dp(8), 0, 0);
        c.addView(st);
        if (!tm.finished && tm.target > 0) {
            int need = tm.target - md.totalRuns;
            c.addView(text(md.getBattingTeamName() + " need " + Math.max(0, need) + " runs to win", 12, "#64748B", false));
        }
        return c;
    }

    private void render() {
        tabsRow.removeAllViews();
        for (int i = 0; i < list.size(); i++) {
            final int idx = i;
            TestMatch.Innings in = list.get(i);
            TextView chip = text(ordinal(i + 1) + " Inns · " + in.batting, 13, i == selected ? "#FFFFFF" : "#334155", true);
            chip.setBackground(round(i == selected ? "#2563EB" : "#FFFFFF", 18, i == selected ? null : "#E2E8F0"));
            chip.setPadding(dp(14), dp(8), dp(14), dp(8));
            chip.setOnClickListener(v -> { selected = idx; render(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, dp(8), 0);
            tabsRow.addView(chip, lp);
        }
        body.removeAllViews();
        if (list.isEmpty()) {
            body.addView(text("No innings yet", 14, "#64748B", false));
            return;
        }
        TestMatch.Innings in = list.get(selected);

        // ইনিংস হেডার
        LinearLayout head = card();
        LinearLayout hr = new LinearLayout(this);
        hr.setOrientation(LinearLayout.HORIZONTAL);
        hr.setGravity(Gravity.CENTER_VERTICAL);
        String tag = in.declared ? "  (declared)" : in.followOn ? "  (following on)" : "";
        hr.addView(text(in.batting + tag, 15, "#0F172A", true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hr.addView(text(in.scoreText() + "  (" + in.oversText() + " ov)", 15, "#0F172A", true));
        head.addView(hr);
        body.addView(head, full(0));

        // Batting
        LinearLayout bat = card();
        bat.addView(tableRow(new String[]{"Batter", "R", "B", "4s", "6s", "SR"}, true, null));
        for (String[] r : in.batsmen) {
            if (r == null || r.length < 6) continue;
            String raw = r[0] == null ? "" : r[0];
            String[] parts = raw.split("\n", 2);
            String name = parts[0].replace("*", "").trim();
            if (name.isEmpty() || name.equalsIgnoreCase("Striker") || name.equalsIgnoreCase("Non-Striker")) continue;
            String how = parts.length > 1 ? parts[1].trim() : (raw.contains("*") ? "not out" : "");
            bat.addView(tableRow(new String[]{name + (raw.contains("*") ? "*" : ""), r[1], r[2], r[3], r[4], r[5]}, false, how));
        }
        View div = new View(this);
        div.setBackgroundColor(Color.parseColor("#E2E8F0"));
        bat.addView(div, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        bat.addView(kv("Extras", in.extrasTotal + "  " + (in.extras == null ? "" : in.extras)));
        bat.addView(kv("Total", in.runs + "/" + in.wkts + (in.declared ? "d" : "") + "  (" + in.oversText() + " Ov)"));
        body.addView(section("Batting", R.drawable.ic_ui_cricket), full(14));
        body.addView(bat, full(6));

        // Fall of wickets
        if (!in.fow.isEmpty()) {
            LinearLayout fw = card();
            fw.addView(text(TextUtils.join(",  ", in.fow), 13, "#334155", false));
            body.addView(section("Fall of wickets", R.drawable.ic_ui_trending), full(14));
            body.addView(fw, full(6));
        }

        // Bowling
        LinearLayout bowl = card();
        bowl.addView(tableRow(new String[]{"Bowler", "O", "M", "R", "W", "ER"}, true, null));
        for (String[] r : in.bowlers) {
            if (r == null || r.length < 6) continue;
            String name = r[0].replace("*", "").trim();
            if (name.isEmpty() || name.equalsIgnoreCase("Bowler")) continue;
            bowl.addView(tableRow(new String[]{name, r[1], r[2], r[3], r[4], r[5]}, false, null));
        }
        body.addView(section("Bowling", R.drawable.ic_ui_target), full(14));
        body.addView(bowl, full(6));
    }

    // ── UI helpers ──────────────────────────────────────────────────────
    private View tableRow(String[] cells, boolean header, String sub) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(0, dp(header ? 2 : 7), 0, dp(header ? 6 : 7));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        float[] w = {3.2f, 0.9f, 0.9f, 0.8f, 0.8f, 1.2f};
        for (int i = 0; i < cells.length; i++) {
            String col = header ? "#64748B" : (i == 1 && !header ? "#0F172A" : "#334155");
            TextView t = text(cells[i] == null ? "" : cells[i], header ? 12 : 14, col, header || i == 0 || i == 1);
            t.setGravity(i == 0 ? Gravity.START : Gravity.END);
            if (i == 0) { t.setMaxLines(1); t.setEllipsize(TextUtils.TruncateAt.END); t.setTextColor(Color.parseColor(header ? "#64748B" : "#1D4ED8")); }
            row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w[Math.min(i, w.length - 1)]));
        }
        wrap.addView(row);
        if (sub != null && !sub.isEmpty()) wrap.addView(text(sub, 12, "#64748B", false));
        return wrap;
    }

    private View kv(String k, String v) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(8), 0, 0);
        row.addView(text(k, 14, "#0F172A", true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(text(v, 14, "#0F172A", k.equals("Total")));
        return row;
    }

    private View section(String title, int icon) {
        TextView t = text(title, 14, "#0F172A", true);
        UiIcons.setStart(t, icon, 0xFF2563EB, 18, 8);
        return t;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round("#FFFFFF", 16, "#E2E8F0"));
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        return c;
    }

    private GradientDrawable round(String color, int r, String stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor(color));
        g.setCornerRadius(dp(r));
        if (stroke != null) g.setStroke(dp(1), Color.parseColor(stroke));
        return g;
    }

    private TextView text(String s, int sp, String color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(Color.parseColor(color));
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private LinearLayout.LayoutParams full(int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(topDp), 0, 0);
        return lp;
    }

    static String ordinal(int n) {
        switch (n) { case 1: return "1st"; case 2: return "2nd"; case 3: return "3rd"; default: return n + "th"; }
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
