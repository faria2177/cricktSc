package com.cricketscorez.proapp;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

/**
 * Ball by Ball commentary — সর্বশেষ বল সবার উপরে। প্রতিটি ওভারের শুরুতে "End of over" সারাংশ
 * (রান, স্কোর, রান রেট, বোলারের ফিগার), প্রতিটি বলে শিরোনাম + বর্ণনা + ব্যাটারের রান (বল) + স্কোর,
 * উইকেটে আউটের ধরন ও Fall of Wicket।
 */
public class LiveCommentaryActivity extends Activity {

    private LinearLayout container, tabs;
    private List<BallFeed.Innings> innings;
    private int selected = 0;
    private String toss = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_live_commentary);
        container = findViewById(R.id.containerCommentary);
        tabs = findViewById(R.id.inningsTabs);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        MatchData m = (MatchData) getIntent().getSerializableExtra("MATCH_DATA");
        if (m == null) { finish(); return; }
        TextView sub = findViewById(R.id.tvHeaderSubtitle);
        sub.setText(nz(m.team1Name) + " vs " + nz(m.team2Name));
        toss = m.tossMessage != null && !m.tossMessage.startsWith("Toss info not") ? m.tossMessage : "";
        innings = BallUi.innings(m);
        selected = m.isSecondInnings ? 1 : 0;
        render();
    }

    private static String nz(String s) { return s == null ? "" : s; }
    private int dp(float v) { return BallUi.dp(this, v); }

    private void render() {
        BallUi.tabs(this, tabs, innings, selected, i -> { selected = i; render(); });
        container.removeAllViews();
        BallFeed.Innings in = innings.get(selected);

        if (!toss.isEmpty() && selected == 0) {
            TextView t = new TextView(this);
            UiIcons.setInline(t, R.drawable.ic_ui_coin, Color.parseColor("#B45309"), 14, toss);
            t.setTextSize(12.5f);
            t.setTextColor(Color.parseColor("#92400E"));
            t.setBackground(BallUi.round(this, Color.parseColor("#FFFBEB"), 12, Color.parseColor("#FDE68A")));
            t.setPadding(dp(12), dp(9), dp(12), dp(9));
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tl.setMargins(0, 0, 0, dp(10));
            container.addView(t, tl);
        }
        if (in.isEmpty()) {
            container.addView(BallUi.empty(this, selected == 1 ? "Second innings hasn't started yet" : "No balls bowled yet"));
            return;
        }
        container.addView(BallUi.summary(this, in));

        // সর্বশেষ ওভার আগে, ওভারের ভেতরে সর্বশেষ বল আগে
        for (int i = in.overs.size() - 1; i >= 0; i--) {
            BallFeed.Over o = in.overs.get(i);
            container.addView(overHeader(o, in));
            for (int j = o.balls.size() - 1; j >= 0; j--) container.addView(ballRow(o.balls.get(j)));
        }
    }

    private View overHeader(BallFeed.Over o, BallFeed.Innings in) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(BallUi.round(this, Color.parseColor("#0F172A"), 16, 0));
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(16), 0, dp(6));
        card.setLayoutParams(lp);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(o.complete() ? "END OF OVER " + o.number : "OVER " + o.number + " · IN PROGRESS");
        t.setTextSize(11);
        t.setLetterSpacing(0.08f);
        t.setTypeface(null, Typeface.BOLD);
        t.setTextColor(Color.parseColor("#93C5FD"));
        col.addView(t);
        TextView r = new TextView(this);
        r.setText(o.runs + (o.runs == 1 ? " run" : " runs") + (o.wkts > 0 ? "  ·  " + o.wkts + (o.wkts == 1 ? " wicket" : " wickets") : "")
                + (o.maiden ? "  ·  maiden" : ""));
        r.setTextSize(15);
        r.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        r.setTextColor(Color.WHITE);
        col.addView(r);
        top.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.END);
        TextView sc = new TextView(this);
        sc.setText(in.team.isEmpty() ? (o.endR + "/" + o.endW) : shortTeam(in.team) + "  " + o.endR + "/" + o.endW);
        sc.setTextSize(15);
        sc.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        sc.setTextColor(Color.WHITE);
        sc.setGravity(Gravity.END);
        right.addView(sc);
        int legalSoFar = 0;
        for (int k = 0; k < o.number - 1 && k < in.overs.size(); k++) legalSoFar += in.overs.get(k).legal;
        legalSoFar += o.legal;
        TextView rr = new TextView(this);
        rr.setText("RR " + String.format(Locale.US, "%.2f", legalSoFar > 0 ? o.endR * 6.0 / legalSoFar : 0));
        rr.setTextSize(11.5f);
        rr.setTextColor(Color.parseColor("#94A3B8"));
        rr.setGravity(Gravity.END);
        right.addView(rr, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        top.addView(right);
        card.addView(top);

        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        for (BallFeed.Ball b : o.balls) {
            TextView c = BallUi.ballChip(this, b, 26);
            LinearLayout.LayoutParams cl = (LinearLayout.LayoutParams) c.getLayoutParams();
            cl.setMarginEnd(dp(5));
            chips.addView(c, cl);
        }
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.addView(chips);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hl.setMargins(0, dp(10), 0, 0);
        card.addView(hsv, hl);

        if (!o.bowler.isEmpty()) {
            TextView bw = new TextView(this);
            String fig = o.bowlerFigures.isEmpty() ? "" : "  " + o.bowlerFigures;
            bw.setText(o.bowler + fig + (o.batters.isEmpty() ? "" : "   ·   " + TextUtils.join(", ", o.batters)));
            bw.setTextSize(11.5f);
            bw.setTextColor(Color.parseColor("#CBD5E1"));
            bw.setSingleLine(true);
            bw.setEllipsize(TextUtils.TruncateAt.END);
            UiIcons.setStart(bw, R.drawable.ic_ui_cricket, Color.parseColor("#94A3B8"), 12, 6);
            bw.setPadding(0, dp(8), 0, 0);
            card.addView(bw);
        }
        return card;
    }

    private static String shortTeam(String t) {
        return t.length() <= 14 ? t : t.substring(0, 13) + "…";
    }

    private View ballRow(BallFeed.Ball b) {
        boolean w = b.e.isWicket;
        boolean big = b.batRuns == 4 || b.batRuns == 6;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.TOP);
        int bg = w ? Color.parseColor("#FEF2F2") : big ? Color.parseColor("#F5F3FF") : Color.WHITE;
        int st = w ? Color.parseColor("#FECACA") : big ? Color.parseColor("#DDD6FE") : BallUi.LINE;
        row.setBackground(BallUi.round(this, bg, 14, st));
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(6));
        row.setLayoutParams(lp);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView lab = new TextView(this);
        lab.setText(b.label);
        lab.setTextSize(12);
        lab.setTypeface(null, Typeface.BOLD);
        lab.setTextColor(BallUi.INK);
        lab.setGravity(Gravity.CENTER);
        left.addView(lab);
        TextView chip = BallUi.ballChip(this, b, 34);
        LinearLayout.LayoutParams cl = (LinearLayout.LayoutParams) chip.getLayoutParams();
        cl.topMargin = dp(4);
        left.addView(chip, cl);
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(dp(52), ViewGroup.LayoutParams.WRAP_CONTENT);
        ll.setMarginEnd(dp(12));
        row.addView(left, ll);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int[] c = BallUi.colors(b.e, b.batRuns);
        TextView head = new TextView(this);
        head.setText(BallFeed.headline(b));
        head.setTextSize(11);
        head.setLetterSpacing(0.06f);
        head.setTypeface(null, Typeface.BOLD);
        int headColor = (w || big) ? c[0] : (c[1] == Color.parseColor("#94A3B8") ? BallUi.MUTED : c[1]);
        head.setTextColor(headColor);
        col.addView(head);
        TextView t = new TextView(this);
        t.setText(BallFeed.sentence(b));
        t.setTextSize(14);
        t.setTextColor(w ? Color.parseColor("#991B1B") : BallUi.INK);
        t.setLineSpacing(0, 1.1f);
        t.setPadding(0, dp(2), 0, 0);
        col.addView(t);

        LinearLayout meta = new LinearLayout(this);
        meta.setOrientation(LinearLayout.HORIZONTAL);
        meta.setGravity(Gravity.CENTER_VERTICAL);
        meta.setPadding(0, dp(6), 0, 0);
        if (!b.batter.isEmpty() && !w) {
            meta.addView(BallUi.pill(this, b.batter + " " + b.batterRuns + " (" + b.batterBalls + ")",
                    Color.parseColor("#334155"), Color.parseColor("#F1F5F9")));
            View g = new View(this);
            meta.addView(g, new LinearLayout.LayoutParams(dp(6), 1));
        }
        if (w) {
            meta.addView(BallUi.pill(this, "FoW " + b.wicketNo + ": " + b.scoreR + "/" + b.scoreW + " (" + b.label + ")",
                    Color.parseColor("#B91C1C"), Color.parseColor("#FEE2E2")));
            View g = new View(this);
            meta.addView(g, new LinearLayout.LayoutParams(dp(6), 1));
        } else {
            meta.addView(BallUi.pill(this, "Score " + b.scoreR + "/" + b.scoreW,
                    Color.parseColor("#1D4ED8"), Color.parseColor("#DBEAFE")));
        }
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.addView(meta);
        col.addView(hsv);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }
}
