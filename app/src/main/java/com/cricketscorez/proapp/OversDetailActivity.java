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

/**
 * Overs — দুই দলের ওভার-বাই-ওভার ও বল-বাই-বল (Scorecard → Overs)।
 * উপরে ইনিংস ট্যাব, প্রতিটি ওভার কার্ডে চাপলে প্রতিটি বলের বিস্তারিত।
 */
public class OversDetailActivity extends Activity {

    private LinearLayout container, tabs;
    private List<BallFeed.Innings> innings;
    private int selected = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_overs_detail);
        container = findViewById(R.id.containerOvers);
        tabs = findViewById(R.id.inningsTabs);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        MatchData m = (MatchData) getIntent().getSerializableExtra("MATCH_DATA");
        if (m == null) { finish(); return; }
        TextView sub = findViewById(R.id.tvHeaderSubtitle);
        sub.setText(nz(m.team1Name) + " vs " + nz(m.team2Name));
        innings = BallUi.innings(m);
        render();
    }

    private static String nz(String s) { return s == null ? "" : s; }
    private int dp(float v) { return BallUi.dp(this, v); }

    private void render() {
        BallUi.tabs(this, tabs, innings, selected, i -> { selected = i; render(); });
        container.removeAllViews();
        BallFeed.Innings in = innings.get(selected);
        if (in.isEmpty()) {
            container.addView(BallUi.empty(this, selected == 1 ? "Second innings hasn't started yet" : "No ball data for this innings"));
            return;
        }
        container.addView(BallUi.summary(this, in));

        TextView h = new TextView(this);
        h.setText("OVER BY OVER  ·  tap an over for ball details");
        h.setTextSize(11);
        h.setLetterSpacing(0.06f);
        h.setTypeface(null, Typeface.BOLD);
        h.setTextColor(BallUi.MUTED);
        h.setPadding(dp(4), dp(18), dp(4), dp(8));
        container.addView(h);

        for (BallFeed.Over o : in.overs) container.addView(overCard(o));
    }

    private View overCard(BallFeed.Over o) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(BallUi.round(this, Color.WHITE, 16, BallUi.LINE));
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(10));
        card.setLayoutParams(lp);

        // header
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView ov = new TextView(this);
        ov.setText(String.valueOf(o.number));
        ov.setTextSize(14);
        ov.setTypeface(null, Typeface.BOLD);
        ov.setTextColor(Color.WHITE);
        ov.setGravity(Gravity.CENTER);
        ov.setBackground(BallUi.round(this, Color.parseColor("#2563EB"), 12, 0));
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(dp(36), dp(36));
        ol.setMarginEnd(dp(12));
        top.addView(ov, ol);

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        TextView bw = new TextView(this);
        bw.setText(o.bowler.isEmpty() ? "Over " + o.number : o.bowler);
        bw.setTextSize(14);
        bw.setTypeface(null, Typeface.BOLD);
        bw.setTextColor(BallUi.INK);
        bw.setSingleLine(true);
        bw.setEllipsize(TextUtils.TruncateAt.END);
        mid.addView(bw);
        TextView bt = new TextView(this);
        String bats = TextUtils.join(", ", o.batters);
        bt.setText("Over " + o.number + (o.complete() ? "" : " (in progress)") + (bats.isEmpty() ? "" : "  ·  " + bats));
        bt.setTextSize(11.5f);
        bt.setTextColor(BallUi.MUTED);
        bt.setSingleLine(true);
        bt.setEllipsize(TextUtils.TruncateAt.END);
        mid.addView(bt);
        top.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.END);
        TextView r = new TextView(this);
        r.setText(o.runs + (o.runs == 1 ? " run" : " runs") + (o.wkts > 0 ? " · " + o.wkts + "W" : ""));
        r.setTextSize(13.5f);
        r.setTypeface(null, Typeface.BOLD);
        r.setTextColor(o.wkts > 0 ? Color.parseColor("#DC2626") : BallUi.INK);
        r.setGravity(Gravity.END);
        right.addView(r);
        TextView s = new TextView(this);
        s.setText(o.endR + "/" + o.endW);
        s.setTextSize(11.5f);
        s.setTextColor(BallUi.MUTED);
        s.setGravity(Gravity.END);
        right.addView(s, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rl.setMarginStart(dp(8));
        top.addView(right, rl);
        card.addView(top);

        // chips
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setGravity(Gravity.CENTER_VERTICAL);
        for (BallFeed.Ball b : o.balls) {
            TextView c = BallUi.ballChip(this, b, 32);
            LinearLayout.LayoutParams cl = (LinearLayout.LayoutParams) c.getLayoutParams();
            cl.setMarginEnd(dp(6));
            chips.addView(c, cl);
        }
        if (o.maiden) {
            TextView md = BallUi.pill(this, "MAIDEN", Color.parseColor("#15803D"), Color.parseColor("#DCFCE7"));
            chips.addView(md);
        }
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.addView(chips);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hl.setMargins(0, dp(12), 0, 0);
        card.addView(hsv, hl);

        // details (tap to expand)
        final LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setVisibility(View.GONE);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dl.setMargins(0, dp(10), 0, 0);
        card.addView(details, dl);
        for (BallFeed.Ball b : o.balls) details.addView(detailRow(b));
        if (!o.bowlerFigures.isEmpty()) {
            TextView f = new TextView(this);
            f.setText(o.bowler + "  " + o.bowlerFigures + "  (O-M-R-W)");
            f.setTextSize(11.5f);
            f.setTypeface(null, Typeface.BOLD);
            f.setTextColor(Color.parseColor("#2563EB"));
            f.setPadding(0, dp(8), 0, 0);
            details.addView(f);
        }

        final TextView more = new TextView(this);
        more.setText("Ball details");
        more.setTextSize(11.5f);
        more.setTypeface(null, Typeface.BOLD);
        more.setTextColor(Color.parseColor("#2563EB"));
        UiIcons.setStart(more, R.drawable.ic_ui_chevron_right, Color.parseColor("#2563EB"), 13, 4);
        more.setPadding(0, dp(10), 0, 0);
        card.addView(more);

        card.setOnClickListener(v -> {
            boolean open = details.getVisibility() != View.VISIBLE;
            details.setVisibility(open ? View.VISIBLE : View.GONE);
            more.setText(open ? "Hide details" : "Ball details");
            UiIcons.setStart(more, open ? R.drawable.ic_ui_minus : R.drawable.ic_ui_chevron_right, Color.parseColor("#2563EB"), 13, 4);
        });
        return card;
    }

    private View detailRow(BallFeed.Ball b) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.TOP);
        row.setPadding(0, dp(6), 0, dp(6));

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView lab = new TextView(this);
        lab.setText(b.label);
        lab.setTextSize(11);
        lab.setTypeface(null, Typeface.BOLD);
        lab.setTextColor(BallUi.MUTED);
        lab.setGravity(Gravity.CENTER);
        left.addView(lab);
        TextView chip = BallUi.ballChip(this, b, 28);
        left.addView(chip);
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.WRAP_CONTENT);
        ll.setMarginEnd(dp(10));
        row.addView(left, ll);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(BallFeed.sentence(b));
        t.setTextSize(13);
        t.setTextColor(b.e.isWicket ? Color.parseColor("#B91C1C") : BallUi.INK);
        if (b.e.isWicket) t.setTypeface(null, Typeface.BOLD);
        col.addView(t);
        TextView meta = new TextView(this);
        meta.setText((b.batter.isEmpty() ? "" : b.batter + " " + b.batterRuns + " (" + b.batterBalls + ")  ·  ")
                + "Score " + b.scoreR + "/" + b.scoreW);
        meta.setTextSize(11);
        meta.setTextColor(BallUi.MUTED);
        meta.setPadding(0, dp(2), 0, 0);
        col.addView(meta);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }
}
