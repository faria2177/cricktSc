package com.cricketscorez.proapp;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Player Rankings — Most Runs, Most Wickets, Best SR, Best Econ, Top MVP।
 * তথ্য: TournamentRankings → BATSMAN_STATS / BOWLER_STATS (ম্যাচ শেষে MainActivity লেখে),
 *       Man of the Match সংখ্যা: TournamentResult → RESULT_DATA[*].mom
 */
public class RankingActivity extends Activity {

    private static final int MIN_SR_BALLS = 10;     // Best SR: কমপক্ষে ১০ বল খেলা
    private static final int MIN_ECON_BALLS = 12;   // Best Econ: কমপক্ষে ২ ওভার বল করা
    private static final int MAX_ROWS = 20;

    private static final String[] CAT_NAMES = {"Most Runs", "Most Wickets", "Best SR", "Best Econ", "Top MVP"};
    private static final int[] CAT_ICONS = {R.drawable.ic_ui_cricket, R.drawable.ic_ui_target,
            R.drawable.ic_ui_bolt, R.drawable.ic_ui_shield, R.drawable.ic_ui_star};
    // এক রঙ (নীল) — সহজ ও পরিষ্কার
    private static final String[] CAT_COLORS = {"#2563EB", "#2563EB", "#2563EB", "#2563EB", "#2563EB"};

    private LinearLayout chipRow, rankContainer;
    private SharedPreferences rankingPrefs;
    private int current = 0;

    private final Map<String, P> players = new LinkedHashMap<>();

    /** একজন খেলোয়াড়ের টুর্নামেন্ট সমষ্টি। */
    static class P {
        String name;
        int runs, balls, fours, sixes, batInns;
        int wkts, runsConceded, ballsBowled, maidens, bowlInns;
        int mom;
        double sr() { return balls > 0 ? runs * 100.0 / balls : 0; }
        double econ() { return ballsBowled > 0 ? runsConceded * 6.0 / ballsBowled : 0; }
        int mvp() {
            return runs + fours + sixes * 2 + wkts * 25 + maidens * 8 + mom * 10;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ranking);

        ImageView btnBack = findViewById(R.id.btnBack);
        chipRow = findViewById(R.id.chipRow);
        rankContainer = findViewById(R.id.rankContainer);
        btnBack.setOnClickListener(v -> finish());

        rankingPrefs = getSharedPreferences("TournamentRankings", MODE_PRIVATE);
        String tName = getSharedPreferences("TournamentData", MODE_PRIVATE).getString("TOURNAMENT_NAME", "");
        TextView sub = findViewById(R.id.tvRankSubtitle);
        if (sub != null) sub.setText(tName == null || tName.isEmpty() ? "Tournament leaders" : tName);

        loadData();
        buildChips();
        render();
    }

    // ── Data ─────────────────────────────────────────────────────────────
    private P player(String raw) {
        String name = raw == null ? "" : raw.replace("*", "").trim();
        if (name.isEmpty()) return null;
        String key = name.toLowerCase(Locale.ROOT);
        P p = players.get(key);
        if (p == null) { p = new P(); p.name = name; players.put(key, p); }
        return p;
    }

    private void loadData() {
        players.clear();
        try {
            JSONObject bat = new JSONObject(rankingPrefs.getString("BATSMAN_STATS", "{}"));
            Iterator<String> it = bat.keys();
            while (it.hasNext()) {
                String n = it.next();
                P p = player(n);
                if (p == null) continue;
                JSONObject o = bat.optJSONObject(n);
                if (o != null) {
                    p.runs += o.optInt("runs", 0); p.balls += o.optInt("balls", 0);
                    p.fours += o.optInt("fours", 0); p.sixes += o.optInt("sixes", 0);
                    p.batInns += o.optInt("inns", 1);
                } else {
                    p.runs += bat.optInt(n, 0); p.batInns += 1;
                }
            }
        } catch (Exception ignored) {}
        try {
            JSONObject bowl = new JSONObject(rankingPrefs.getString("BOWLER_STATS", "{}"));
            Iterator<String> it = bowl.keys();
            while (it.hasNext()) {
                String n = it.next();
                P p = player(n);
                if (p == null) continue;
                JSONObject o = bowl.optJSONObject(n);
                if (o != null) {
                    p.wkts += o.optInt("wickets", o.optInt("w", 0));
                    p.runsConceded += o.optInt("runs", o.optInt("r", 0));
                    p.ballsBowled += o.optInt("balls", 0);
                    p.maidens += o.optInt("maidens", 0);
                    p.bowlInns += o.optInt("inns", 1);
                } else {
                    p.wkts += bowl.optInt(n, 0); p.bowlInns += 1;
                }
            }
        } catch (Exception ignored) {}
        try {
            JSONObject res = new JSONObject(getSharedPreferences("TournamentResult", MODE_PRIVATE).getString("RESULT_DATA", "{}"));
            Iterator<String> it = res.keys();
            while (it.hasNext()) {
                JSONObject r = res.optJSONObject(it.next());
                if (r == null) continue;
                String mom = r.optString("mom", "");
                if (mom.isEmpty()) continue;
                P p = player(mom);
                if (p != null) p.mom++;
            }
        } catch (Exception ignored) {}
    }

    private List<P> listFor(int cat) {
        List<P> out = new ArrayList<>();
        for (P p : players.values()) {
            switch (cat) {
                case 0: if (p.batInns > 0 && (p.runs > 0 || p.balls > 0)) out.add(p); break;
                case 1: if (p.wkts > 0) out.add(p); break;
                case 2: if (p.balls >= MIN_SR_BALLS) out.add(p); break;
                case 3: if (p.ballsBowled >= MIN_ECON_BALLS) out.add(p); break;
                default: if (p.mvp() > 0) out.add(p);
            }
        }
        switch (cat) {
            case 0: Collections.sort(out, (a, b) -> a.runs != b.runs ? b.runs - a.runs : Double.compare(b.sr(), a.sr())); break;
            case 1: Collections.sort(out, (a, b) -> {
                if (a.wkts != b.wkts) return b.wkts - a.wkts;
                if (a.ballsBowled > 0 && b.ballsBowled > 0) return Double.compare(a.econ(), b.econ());
                return a.runsConceded - b.runsConceded;
            }); break;
            case 2: Collections.sort(out, (a, b) -> {
                int c = Double.compare(b.sr(), a.sr());
                return c != 0 ? c : b.runs - a.runs;
            }); break;
            case 3: Collections.sort(out, (a, b) -> {
                int c = Double.compare(a.econ(), b.econ());
                return c != 0 ? c : b.wkts - a.wkts;
            }); break;
            default: Collections.sort(out, (a, b) -> b.mvp() - a.mvp());
        }
        return out;
    }

    private String value(int cat, P p) {
        switch (cat) {
            case 0: return String.valueOf(p.runs);
            case 1: return String.valueOf(p.wkts);
            case 2: return String.format(Locale.US, "%.1f", p.sr());
            case 3: return String.format(Locale.US, "%.2f", p.econ());
            default: return String.valueOf(p.mvp());
        }
    }

    private String unit(int cat) {
        return new String[]{"runs", "wkts", "SR", "econ", "pts"}[cat];
    }

    private String detail(int cat, P p) {
        switch (cat) {
            case 0: case 2:
                return p.batInns + " inns · " + p.balls + " balls · " + p.fours + "×4 · " + p.sixes + "×6"
                        + (cat == 0 ? " · SR " + String.format(Locale.US, "%.1f", p.sr()) : " · " + p.runs + " runs");
            case 1: case 3: {
                String ov = p.ballsBowled > 0 ? (p.ballsBowled / 6) + "." + (p.ballsBowled % 6) + " ov · " : "";
                String eco = p.ballsBowled > 0 ? " · Econ " + String.format(Locale.US, "%.2f", p.econ()) : "";
                return (cat == 3 ? p.wkts + " wkts · " : "") + ov + p.runsConceded + " runs" + (cat == 1 ? eco : "");
            }
            default: {
                StringBuilder sb = new StringBuilder();
                if (p.runs > 0 || p.balls > 0) sb.append(p.runs).append(" runs");
                if (p.wkts > 0) { if (sb.length() > 0) sb.append(" · "); sb.append(p.wkts).append(" wkts"); }
                if (p.mom > 0) { if (sb.length() > 0) sb.append(" · "); sb.append("MoM ×").append(p.mom); }
                return sb.toString();
            }
        }
    }

    private String note(int cat) {
        switch (cat) {
            case 2: return "Minimum " + MIN_SR_BALLS + " balls faced";
            case 3: return "Minimum 2 overs bowled";
            case 4: return "1 pt per run · +1 per four · +2 per six · 25 per wicket · 8 per maiden · 10 per Man of the Match";
            default: return null;
        }
    }

    // ── UI ───────────────────────────────────────────────────────────────
    private void buildChips() {
        chipRow.removeAllViews();
        for (int i = 0; i < CAT_NAMES.length; i++) {
            final int idx = i;
            boolean on = i == current;
            int col = Color.parseColor(CAT_COLORS[i]);
            TextView c = new TextView(this);
            c.setText(CAT_NAMES[i]);
            c.setTextSize(13);
            c.setTypeface(null, Typeface.BOLD);
            c.setTextColor(on ? Color.WHITE : Color.parseColor("#334155"));
            c.setGravity(Gravity.CENTER_VERTICAL);
            c.setBackground(round(on ? col : Color.parseColor("#F1F5F9"), 20, on ? 0 : Color.parseColor("#E2E8F0")));
            c.setPadding(dp(12), dp(8), dp(14), dp(8));
            UiIcons.setStart(c, CAT_ICONS[i], on ? Color.WHITE : Color.parseColor("#64748B"), 15, 6);
            c.setOnClickListener(v -> { current = idx; buildChips(); render(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(8));
            chipRow.addView(c, lp);
        }
    }

    private void render() {
        rankContainer.removeAllViews();
        int cat = current;
        int col = Color.parseColor(CAT_COLORS[cat]);
        List<P> list = listFor(cat);

        if (list.isEmpty()) { addEmpty(cat); return; }

        rankContainer.addView(leaderCard(cat, col, list.get(0)));

        LinearLayout board = new LinearLayout(this);
        board.setOrientation(LinearLayout.VERTICAL);
        board.setBackground(round(Color.WHITE, 18, Color.parseColor("#E2E8F0")));
        board.setPadding(dp(4), dp(6), dp(4), dp(6));

        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setPadding(dp(12), dp(8), dp(12), dp(6));
        TextView ht = new TextView(this);
        ht.setText("LEADERBOARD");
        ht.setTextSize(11);
        ht.setLetterSpacing(0.08f);
        ht.setTypeface(null, Typeface.BOLD);
        ht.setTextColor(Color.parseColor("#64748B"));
        hdr.addView(ht, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView hc = new TextView(this);
        hc.setText(list.size() + " player" + (list.size() == 1 ? "" : "s"));
        hc.setTextSize(11);
        hc.setTextColor(Color.parseColor("#94A3B8"));
        hdr.addView(hc);
        board.addView(hdr);

        int n = Math.min(list.size(), MAX_ROWS);
        for (int i = 0; i < n; i++) {
            if (i > 0) {
                View div = new View(this);
                div.setBackgroundColor(Color.parseColor("#F1F5F9"));
                LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
                dl.setMargins(dp(56), 0, dp(12), 0);
                board.addView(div, dl);
            }
            board.addView(rankRow(cat, col, i + 1, list.get(i)));
        }
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bl.setMargins(0, dp(14), 0, 0);
        rankContainer.addView(board, bl);

        String note = note(cat);
        if (note != null) {
            TextView t = new TextView(this);
            UiIcons.setInline(t, R.drawable.ic_ui_info, Color.parseColor("#94A3B8"), 13, note);
            t.setTextSize(11.5f);
            t.setTextColor(Color.parseColor("#64748B"));
            t.setPadding(dp(4), dp(12), dp(4), 0);
            rankContainer.addView(t);
        }
    }

    private View leaderCard(int cat, int col, P p) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(Color.WHITE, 18, Color.parseColor("#E2E8F0")));
        card.setPadding(dp(18), dp(16), dp(18), dp(18));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView tag = new TextView(this);
        tag.setText(CAT_NAMES[cat].toUpperCase(Locale.ROOT) + " · LEADER");
        tag.setTextSize(10.5f);
        tag.setLetterSpacing(0.1f);
        tag.setTypeface(null, Typeface.BOLD);
        tag.setTextColor(Color.parseColor("#64748B"));
        UiIcons.setStart(tag, R.drawable.ic_ui_crown, Color.parseColor("#64748B"), 14, 6);
        top.addView(tag, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(top);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(14), 0, 0);

        TextView av = new TextView(this);
        av.setText(initials(p.name));
        av.setTextSize(18);
        av.setTypeface(null, Typeface.BOLD);
        av.setTextColor(col);
        av.setGravity(Gravity.CENTER);
        av.setBackground(round(Color.parseColor("#EFF6FF"), 28, 0));
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(dp(56), dp(56));
        al.setMarginEnd(dp(14));
        row.addView(av, al);

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(this);
        name.setText(p.name);
        name.setTextSize(19);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        name.setTextColor(Color.parseColor("#0F172A"));
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        mid.addView(name);
        TextView det = new TextView(this);
        det.setText(detail(cat, p));
        det.setTextSize(12);
        det.setTextColor(Color.parseColor("#64748B"));
        det.setMaxLines(2);
        det.setEllipsize(TextUtils.TruncateAt.END);
        mid.addView(det);
        row.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout val = new LinearLayout(this);
        val.setOrientation(LinearLayout.VERTICAL);
        val.setGravity(Gravity.END);
        TextView big = new TextView(this);
        big.setText(value(cat, p));
        big.setTextSize(30);
        big.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        big.setTextColor(col);
        big.setGravity(Gravity.END);
        val.addView(big);
        TextView u = new TextView(this);
        u.setText(unit(cat));
        u.setTextSize(11);
        u.setTypeface(null, Typeface.BOLD);
        u.setTextColor(Color.parseColor("#94A3B8"));
        u.setGravity(Gravity.END);
        val.addView(u, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams vl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vl.setMarginStart(dp(10));
        row.addView(val, vl);
        card.addView(row);
        return card;
    }

    private View rankRow(int cat, int col, int rank, P p) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));

        String[] medal = {"#2563EB", "#60A5FA", "#93C5FD"};
        TextView r = new TextView(this);
        r.setText(String.valueOf(rank));
        r.setTextSize(13);
        r.setTypeface(null, Typeface.BOLD);
        r.setGravity(Gravity.CENTER);
        if (rank <= 3) {
            r.setTextColor(Color.WHITE);
            r.setBackground(round(Color.parseColor(medal[rank - 1]), 15, 0));
        } else {
            r.setTextColor(Color.parseColor("#475569"));
            r.setBackground(round(Color.parseColor("#F1F5F9"), 15, 0));
        }
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(dp(30), dp(30));
        rl.setMarginEnd(dp(12));
        row.addView(r, rl);

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(this);
        name.setText(p.name);
        name.setTextSize(14.5f);
        name.setTypeface(null, Typeface.BOLD);
        name.setTextColor(Color.parseColor("#0F172A"));
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        mid.addView(name);
        TextView det = new TextView(this);
        det.setText(detail(cat, p));
        det.setTextSize(11.5f);
        det.setTextColor(Color.parseColor("#64748B"));
        det.setSingleLine(true);
        det.setEllipsize(TextUtils.TruncateAt.END);
        mid.addView(det);
        row.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout val = new LinearLayout(this);
        val.setOrientation(LinearLayout.VERTICAL);
        val.setGravity(Gravity.END);
        TextView v = new TextView(this);
        v.setText(value(cat, p));
        v.setTextSize(17);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        v.setTextColor(rank == 1 ? col : Color.parseColor("#0F172A"));
        v.setGravity(Gravity.END);
        val.addView(v);
        TextView u = new TextView(this);
        u.setText(unit(cat));
        u.setTextSize(10);
        u.setTextColor(Color.parseColor("#94A3B8"));
        u.setGravity(Gravity.END);
        val.addView(u, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams vl = new LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT);
        vl.setMarginStart(dp(8));
        row.addView(val, vl);
        return row;
    }

    private void addEmpty(int cat) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setBackground(round(Color.WHITE, 18, Color.parseColor("#E2E8F0")));
        box.setPadding(dp(24), dp(36), dp(24), dp(36));
        box.addView(UiIcons.badge(this, CAT_ICONS[cat], Color.parseColor(CAT_COLORS[cat]), 60, 28, 18));
        TextView t = new TextView(this);
        t.setText("No data yet");
        t.setTextSize(17);
        t.setTypeface(null, Typeface.BOLD);
        t.setTextColor(Color.parseColor("#0F172A"));
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(14), 0, dp(4));
        box.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView s = new TextView(this);
        String msg = "Rankings fill in automatically when tournament matches are scored in the app.";
        if (cat == 2) msg = "Players need at least " + MIN_SR_BALLS + " balls faced to qualify.";
        if (cat == 3) msg = "Bowlers need at least 2 overs to qualify. Economy is recorded for matches scored from v2.10.";
        s.setText(msg);
        s.setTextSize(13);
        s.setTextColor(Color.parseColor("#64748B"));
        s.setGravity(Gravity.CENTER);
        box.addView(s, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        rankContainer.addView(box);
    }

    // ── helpers ──────────────────────────────────────────────────────────
    private static String initials(String n) {
        String[] parts = n.trim().split("\\s+");
        String s = parts[0].substring(0, 1);
        if (parts.length > 1 && !parts[parts.length - 1].isEmpty()) s += parts[parts.length - 1].substring(0, 1);
        return s.toUpperCase(Locale.ROOT);
    }

    private static int darker(int c) {
        float[] hsv = new float[3];
        Color.colorToHSV(c, hsv);
        hsv[2] *= 0.78f;
        return Color.HSVToColor(hsv);
    }

    private GradientDrawable round(int color, float r, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(r));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
