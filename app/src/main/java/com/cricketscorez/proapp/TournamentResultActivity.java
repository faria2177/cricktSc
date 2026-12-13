package com.cricketscorez.proapp;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.pdf.PdfDocument;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class TournamentResultActivity extends Activity {

    ImageView btnBack;
    Button btnSaveResults, btnPdfResults;
    LinearLayout resultsContainer;
    List<String> allTeams;
    SharedPreferences tournamentPrefs, resultPrefs;
    String tournamentName = "Cricket Tournament";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tournament_result);

        btnBack        = findViewById(R.id.btnBack);
        btnSaveResults = findViewById(R.id.btnSaveResults);
        btnPdfResults  = findViewById(R.id.btnPdfResults);
        resultsContainer = findViewById(R.id.resultsContainer);

        tournamentPrefs = getSharedPreferences("TournamentData",   MODE_PRIVATE);
        resultPrefs     = getSharedPreferences("TournamentResult", MODE_PRIVATE);

        tournamentName = tournamentPrefs.getString("TOURNAMENT_NAME", "Cricket Tournament");
        if (tournamentName.isEmpty()) tournamentName = "Cricket Tournament";

        TextView tvSub = findViewById(R.id.tvResultsSubtitle);
        if (tvSub != null) tvSub.setText(tournamentName);
        btnBack.setOnClickListener(v -> finish());
        btnSaveResults.setOnClickListener(v -> saveResultsAndAutomateKnockouts());
        btnPdfResults.setOnClickListener(v -> generateResultsPDF());

        loadAllMatchesForResults();
    }

    // ─────────────────────────────────────────────────────────────────────
    private void loadAllMatchesForResults() {
        resultsContainer.removeAllViews();
        try {
            String data = tournamentPrefs.getString("ALL_DATA", "");
            if (data.isEmpty()) { addTournamentHeader(0, 0); addEmptyState(); return; }

            JSONObject mainObj = new JSONObject(data);
            allTeams = getAllTeams(mainObj);
            JSONObject savedResults = new JSONObject(resultPrefs.getString("RESULT_DATA", "{}"));
            try { history = DataManager.getAllMatches(this); } catch (Exception e) { history = new ArrayList<>(); }

            String[][] stages = {
                    {"Group Stage",    "MatchesGroup", "GroupMatch_", "M",     "#2563EB"},
                    {"Quarter Finals", "MatchesQF",    "QFMatch_",    "QF ",   "#0891B2"},
                    {"Semi Finals",    "MatchesSF",    "SFMatch_",    "SF ",   "#EA580C"},
                    {"Final",          "MatchesFinal", "FinalMatch_", "Final", "#D97706"}};
            int total = 0, played = 0;
            for (String[] st : stages) {
                JSONArray arr = mainObj.optJSONArray(st[1]);
                if (arr == null) continue;
                for (int i = 0; i < arr.length(); i++) {
                    total++;
                    JSONObject mm = arr.optJSONObject(i);
                    if (mm != null && TourResults.playedBy(savedResults.optJSONObject(st[2] + i),
                            teamAt(mm.optInt("team1_idx", 0)), teamAt(mm.optInt("team2_idx", 0)))) played++;
                }
            }
            addTournamentHeader(played, total);

            // Champion card
            JSONObject fRes = savedResults.optJSONObject("FinalMatch_0");
            if (fRes != null) {
                String txt = fRes.optString("txt", "");
                int w = txt.toLowerCase(Locale.ROOT).indexOf(" won");
                if (w > 0) addChampionCard(txt.substring(0, w).trim());
            }

            if (total == 0) { addEmptyState(); return; }
            int[] icons = {R.drawable.ic_ui_users, R.drawable.ic_ui_bolt, R.drawable.ic_ui_target, R.drawable.ic_ui_trophy};
            for (int k = 0; k < stages.length; k++) {
                renderSection(stages[k][0], icons[k], Color.parseColor(stages[k][4]), stages[k][3],
                        mainObj.optJSONArray(stages[k][1]), stages[k][2], savedResults);
            }
        } catch (Exception e) { e.printStackTrace(); }
    }

    private List<MatchData> history = new ArrayList<>();

    private static boolean hasResult(JSONObject r) {
        return r != null && (!r.optString("s1", "").trim().isEmpty()
                || !r.optString("s2", "").trim().isEmpty() || !r.optString("txt", "").trim().isEmpty());
    }

    private GradientDrawable round(int color, float r, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp((int) r));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private TextView chip(String text, int fg, int bg) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(10.5f);
        t.setTypeface(null, Typeface.BOLD);
        t.setTextColor(fg);
        t.setBackground(round(bg, 20, 0));
        t.setPadding(dp(9), dp(3), dp(9), dp(3));
        return t;
    }

    private static int soft(int color) { return (color & 0x00FFFFFF) | 0x1F000000; }

    private void renderSection(String title, int icon, int color, String prefixLabel, JSONArray matches,
                               String idPrefix, JSONObject savedResults) throws Exception {
        if (matches == null || matches.length() == 0) return;

        int done = 0;
        for (int i = 0; i < matches.length(); i++) {
            JSONObject mm = matches.optJSONObject(i);
            if (mm != null && TourResults.playedBy(savedResults.optJSONObject(idPrefix + i),
                    teamAt(mm.optInt("team1_idx", 0)), teamAt(mm.optInt("team2_idx", 0)))) done++;
        }

        LinearLayout sh = new LinearLayout(this);
        sh.setOrientation(LinearLayout.HORIZONTAL);
        sh.setGravity(Gravity.CENTER_VERTICAL);
        sh.setPadding(dp(16), dp(18), dp(16), dp(10));
        View b = UiIcons.badge(this, icon, color, 30, 16, 9);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(30), dp(30));
        blp.setMarginEnd(dp(10));
        sh.addView(b, blp);
        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextSize(15);
        tvTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvTitle.setTextColor(Color.parseColor("#0F172A"));
        sh.addView(tvTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        boolean all = done == matches.length();
        sh.addView(chip(done + "/" + matches.length() + " played",
                Color.parseColor(all ? "#15803D" : "#475569"), Color.parseColor(all ? "#DCFCE7" : "#E2E8F0")));
        resultsContainer.addView(sh);

        for (int i = 0; i < matches.length(); i++) {
            JSONObject match = matches.getJSONObject(i);
            String t1 = teamAt(match.optInt("team1_idx", 0)); if (t1.isEmpty()) t1 = "TBD";
            String t2 = teamAt(match.optInt("team2_idx", 0)); if (t2.isEmpty()) t2 = "TBD";
            String label = "Final".equals(prefixLabel) ? (matches.length() > 1 ? "Final " + (i + 1) : "Final")
                    : prefixLabel + (i + 1);
            JSONObject r0 = savedResults.optJSONObject(idPrefix + i);
            if (r0 != null && !TourResults.belongsTo(r0, t1, t2)) r0 = null;   // অন্য (পুরোনো) ফিক্সচারের ফলাফল
            resultsContainer.addView(buildMatchCard(idPrefix + i, label, color, t1, t2, r0));
        }
    }

    private View buildMatchCard(final String matchId, String label, int color, final String t1, final String t2, JSONObject res) {
        final boolean has = hasResult(res);
        String s1 = res == null ? "" : res.optString("s1", "");
        String s2 = res == null ? "" : res.optString("s2", "");
        String txt = res == null ? "" : res.optString("txt", "");
        int winner = winnerSide(txt, t1, t2);
        final MatchData found = ManOfMatch.findIn(history, matchId, t1, t2);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setTag(matchId); // Save এই tag দিয়ে ম্যাচ চেনে
        card.setTag(R.id.tagTeams, new String[]{t1, t2});
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(dp(16), 0, dp(16), dp(12));
        card.setLayoutParams(cardLp);
        card.setBackground(round(Color.WHITE, 18, Color.parseColor("#E2E8F0")));
        card.setPadding(dp(14), dp(14), dp(14), dp(14));

        // Top: match label + status
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(chip(label.toUpperCase(Locale.ROOT), color, soft(color)));
        View sp = new View(this);
        top.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
        TextView status;
        if (has) {
            status = chip("Completed", Color.parseColor("#15803D"), Color.parseColor("#DCFCE7"));
            UiIcons.setStart(status, R.drawable.ic_ui_check_circle, Color.parseColor("#15803D"), 12, 4);
        } else {
            status = chip("Pending", Color.parseColor("#B45309"), Color.parseColor("#FEF3C7"));
            UiIcons.setStart(status, R.drawable.ic_ui_clock, Color.parseColor("#B45309"), 12, 4);
        }
        top.addView(status);
        card.addView(top);

        // Teams + scores
        LinearLayout teams = new LinearLayout(this);
        teams.setOrientation(LinearLayout.HORIZONTAL);
        teams.setGravity(Gravity.CENTER_VERTICAL);
        teams.setPadding(0, dp(14), 0, dp(4));
        teams.addView(teamBlock(t1, s1, winner == 1, Color.parseColor("#2563EB"), false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView vs = chip("VS", Color.parseColor("#64748B"), Color.parseColor("#F1F5F9"));
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.setMargins(dp(8), 0, dp(8), 0);
        teams.addView(vs, vlp);
        teams.addView(teamBlock(t2, s2, winner == 2, Color.parseColor("#7C3AED"), true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(teams);

        // Result banner
        if (!txt.trim().isEmpty()) {
            TextView tvRes = new TextView(this);
            UiIcons.setInline(tvRes, R.drawable.ic_ui_trophy, Color.parseColor("#15803D"), 14, txt.trim());
            tvRes.setTextSize(13);
            tvRes.setTypeface(null, Typeface.BOLD);
            tvRes.setTextColor(Color.parseColor("#15803D"));
            tvRes.setGravity(Gravity.CENTER);
            tvRes.setBackground(round(Color.parseColor("#F0FDF4"), 12, 0));
            tvRes.setPadding(dp(12), dp(8), dp(12), dp(8));
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rl.setMargins(0, dp(10), 0, 0);
            card.addView(tvRes, rl);
        }

        // Man of the Match
        final LinearLayout momHolder = new LinearLayout(this);
        momHolder.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ml.setMargins(0, dp(8), 0, 0);
        card.addView(momHolder, ml);
        if (has || found != null) fillMom(momHolder, matchId, found);
        else momHolder.setVisibility(View.GONE);

        // Edit box (inputs) — ফলাফল থাকলে লুকানো, "Edit" চাপলে খোলে
        final LinearLayout edit = new LinearLayout(this);
        edit.setOrientation(LinearLayout.VERTICAL);
        edit.setBackground(round(Color.parseColor("#F8FAFC"), 14, Color.parseColor("#E2E8F0")));
        edit.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        el.setMargins(0, dp(10), 0, 0);
        card.addView(edit, el);

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.HORIZONTAL);
        labels.addView(fieldLabel(t1 + " score"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        View gap = new View(this);
        labels.addView(gap, new LinearLayout.LayoutParams(dp(8), 1));
        labels.addView(fieldLabel(t2 + " score"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        edit.addView(labels);

        LinearLayout scoresRow = new LinearLayout(this);
        scoresRow.setOrientation(LinearLayout.HORIZONTAL);
        EditText etScore1 = createModernInput("150/5 (20)"); etScore1.setTag("etS1");
        EditText etScore2 = createModernInput("151/4 (18.3)"); etScore2.setTag("etS2");
        LinearLayout.LayoutParams in1 = new LinearLayout.LayoutParams(0, dp(46), 1f);
        in1.setMargins(0, dp(4), dp(8), 0);
        LinearLayout.LayoutParams in2 = new LinearLayout.LayoutParams(0, dp(46), 1f);
        in2.setMargins(0, dp(4), 0, 0);
        scoresRow.addView(etScore1, in1);
        scoresRow.addView(etScore2, in2);
        edit.addView(scoresRow);

        TextView rl2 = fieldLabel("Result");
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, dp(10), 0, 0);
        edit.addView(rl2, rlp);
        EditText etSummary = createModernInput("e.g. " + (t1.equals("TBD") ? "Team A" : t1) + " won by 5 runs");
        etSummary.setTag("etRes");
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        sl.setMargins(0, dp(4), 0, 0);
        edit.addView(etSummary, sl);

        TextView tip = new TextView(this);
        tip.setText("Add overs in brackets for exact NRR · use \"Tied\" or \"No result\" when needed");
        tip.setTextSize(11);
        tip.setTextColor(Color.parseColor("#94A3B8"));
        tip.setPadding(0, dp(8), 0, 0);
        edit.addView(tip);

        etScore1.setText(s1);
        etScore2.setText(s2);
        etSummary.setText(txt);
        edit.setVisibility(has ? View.GONE : View.VISIBLE);

        // Actions
        LinearLayout act = new LinearLayout(this);
        act.setOrientation(LinearLayout.HORIZONTAL);
        act.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        al.setMargins(0, dp(12), 0, 0);
        card.addView(act, al);

        TextView btnSc = actionPill("Scorecard", R.drawable.ic_ui_clipboard,
                found != null ? Color.parseColor("#0F172A") : Color.parseColor("#94A3B8"));
        btnSc.setOnClickListener(v -> openDigitalScorecard(found, has));
        act.addView(btnSc);
        View sp2 = new View(this);
        act.addView(sp2, new LinearLayout.LayoutParams(0, 1, 1f));
        final TextView btnEdit = actionPill(has ? "Edit result" : "Hide", R.drawable.ic_ui_edit, Color.parseColor("#2563EB"));
        btnEdit.setOnClickListener(v -> {
            boolean open = edit.getVisibility() != View.VISIBLE;
            edit.setVisibility(open ? View.VISIBLE : View.GONE);
            UiIcons.setStart(btnEdit, open ? R.drawable.ic_ui_minus : R.drawable.ic_ui_edit, Color.parseColor("#2563EB"), 14, 6);
            btnEdit.setText(open ? "Hide" : (has ? "Edit result" : "Enter result"));
        });
        if (!has) UiIcons.setStart(btnEdit, R.drawable.ic_ui_minus, Color.parseColor("#2563EB"), 14, 6);
        act.addView(btnEdit);
        return card;
    }

    private void fillMom(LinearLayout holder, String matchId, MatchData found) {
        holder.removeAllViews();
        holder.setVisibility(View.VISIBLE);
        String name, sub = "";
        boolean manual;
        if (found != null) {
            ManOfMatch.Perf p = ManOfMatch.get(this, found);
            name = p == null ? null : p.name;
            if (p != null) sub = (p.team == null || p.team.isEmpty() ? "" : p.team + "  ·  ") + p.line();
            manual = ManOfMatch.isManual(this, found);
        } else {
            JSONObject r = null;
            try { r = new JSONObject(resultPrefs.getString("RESULT_DATA", "{}")).optJSONObject(matchId); } catch (Exception ignored) {}
            name = r == null ? null : r.optString("mom", "");
            manual = true;
        }
        final String cur = name;
        holder.addView(MomDialog.row(this, name, sub, manual,
                v -> MomDialog.show(this, found, matchId, cur, () -> fillMom(holder, matchId, found))));
    }

    private View teamBlock(String name, String score, boolean winner, int color, boolean right) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(right ? Gravity.END : Gravity.START);

        LinearLayout nr = new LinearLayout(this);
        nr.setOrientation(LinearLayout.HORIZONTAL);
        nr.setGravity(Gravity.CENTER_VERTICAL | (right ? Gravity.END : Gravity.START));
        TextView av = new TextView(this);
        av.setText(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT));
        av.setTextSize(13);
        av.setTypeface(null, Typeface.BOLD);
        av.setTextColor(color);
        av.setGravity(Gravity.CENTER);
        av.setBackground(round(soft(color), 16, 0));
        LinearLayout.LayoutParams avl = new LinearLayout.LayoutParams(dp(30), dp(30));
        TextView tn = new TextView(this);
        tn.setText(name);
        tn.setTextSize(14);
        tn.setTypeface(null, Typeface.BOLD);
        tn.setTextColor(Color.parseColor(winner ? "#15803D" : "#334155"));
        tn.setMaxLines(2);
        tn.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tn.setGravity(right ? Gravity.END : Gravity.START);
        if (winner) UiIcons.setStart(tn, R.drawable.ic_ui_trophy, Color.parseColor("#15803D"), 13, 4);
        LinearLayout.LayoutParams tnl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (right) {
            tnl.setMarginEnd(dp(8));
            nr.addView(tn, tnl);
            nr.addView(av, avl);
        } else {
            avl.setMarginEnd(dp(8));
            nr.addView(av, avl);
            nr.addView(tn, tnl);
        }
        col.addView(nr, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView sc = new TextView(this);
        boolean hasScore = score != null && !score.trim().isEmpty();
        sc.setText(hasScore ? score.trim() : "—");
        sc.setTextSize(hasScore ? 18 : 15);
        sc.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        sc.setTextColor(Color.parseColor(hasScore ? "#0F172A" : "#CBD5E1"));
        sc.setGravity(right ? Gravity.END : Gravity.START);
        LinearLayout.LayoutParams scl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scl.setMargins(0, dp(4), 0, 0);
        col.addView(sc, scl);
        return col;
    }

    /** ১ = প্রথম দল জিতেছে, ২ = দ্বিতীয়, ০ = জানা নেই/টাই। */
    private static int winnerSide(String txt, String t1, String t2) {
        String low = txt == null ? "" : txt.toLowerCase(Locale.ROOT);
        if (!low.contains("won") && !low.contains("beat")) return 0;
        int a = t1.isEmpty() ? -1 : low.indexOf(t1.toLowerCase(Locale.ROOT));
        int b = t2.isEmpty() ? -1 : low.indexOf(t2.toLowerCase(Locale.ROOT));
        if (a >= 0 && (b < 0 || a < b)) return 1;
        if (b >= 0) return 2;
        return 0;
    }

    private TextView fieldLabel(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(11.5f);
        t.setTypeface(null, Typeface.BOLD);
        t.setTextColor(Color.parseColor("#475569"));
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return t;
    }

    private TextView actionPill(String text, int icon, int color) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(12.5f);
        t.setTypeface(null, Typeface.BOLD);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setBackground(round(Color.parseColor("#F1F5F9"), 20, 0));
        t.setPadding(dp(12), dp(8), dp(14), dp(8));
        UiIcons.setStart(t, icon, color, 14, 6);
        t.setClickable(true);
        return t;
    }

    private EditText createModernInput(String hint) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setTextSize(14);
        et.setSingleLine(true);
        et.setPadding(dp(12), 0, dp(12), 0);
        et.setTextColor(Color.parseColor("#0F172A"));
        et.setHintTextColor(Color.parseColor("#94A3B8"));
        et.setBackground(round(Color.WHITE, 12, Color.parseColor("#E2E8F0")));
        return et;
    }

    private void addTournamentHeader(int played, int total) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(Color.WHITE, 18, Color.parseColor("#E2E8F0")));
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(16), dp(12), dp(16), dp(2));
        card.setLayoutParams(lp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        String logoPath = ImageStorageHelper.getTournamentLogoPath(this);
        if (logoPath != null) {
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackground(round(Color.parseColor("#F1F5F9"), 14, 0));
            iv.setClipToOutline(true);
            ImageStorageHelper.loadTournamentLogoInto(this, iv, 0);
            LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(dp(48), dp(48));
            il.setMarginEnd(dp(12));
            row.addView(iv, il);
        } else {
            View b = UiIcons.badge(this, R.drawable.ic_ui_trophy, Color.parseColor("#D97706"), 48, 24, 14);
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dp(48), dp(48));
            bl.setMarginEnd(dp(12));
            row.addView(b, bl);
        }
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(this);
        name.setText(tournamentName);
        name.setTextSize(17);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        name.setTextColor(Color.parseColor("#0F172A"));
        col.addView(name);
        TextView sub = new TextView(this);
        sub.setText(total == 0 ? "No fixtures yet" : played + " of " + total + " matches played");
        sub.setTextSize(12);
        sub.setTextColor(Color.parseColor("#64748B"));
        col.addView(sub);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (total > 0) {
            int pct = Math.round(played * 100f / total);
            row.addView(chip(pct + "%", Color.parseColor("#1D4ED8"), Color.parseColor("#DBEAFE")));
        }
        card.addView(row);

        if (total > 0) {
            LinearLayout track = new LinearLayout(this);
            track.setOrientation(LinearLayout.HORIZONTAL);
            track.setBackground(round(Color.parseColor("#E2E8F0"), 4, 0));
            View fill = new View(this);
            fill.setBackground(round(Color.parseColor("#2563EB"), 4, 0));
            track.setWeightSum(total);
            track.addView(fill, new LinearLayout.LayoutParams(0, dp(6), Math.max(played, 0)));
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6));
            tl.setMargins(0, dp(14), 0, 0);
            card.addView(track, tl);
        }
        resultsContainer.addView(card);
    }

    private void addChampionCard(String champion) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#F59E0B"), Color.parseColor("#D97706")});
        bg.setCornerRadius(dp(18));
        card.setBackground(bg);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(16), dp(12), dp(16), dp(2));
        card.setLayoutParams(lp);

        View b = UiIcons.badge(this, R.drawable.ic_ui_crown, Color.WHITE, 52, 28, 16);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dp(52), dp(52));
        bl.setMarginEnd(dp(14));
        card.addView(b, bl);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView l = new TextView(this);
        l.setText("CHAMPION");
        l.setTextSize(11);
        l.setLetterSpacing(0.12f);
        l.setTypeface(null, Typeface.BOLD);
        l.setTextColor(Color.parseColor("#FEF3C7"));
        col.addView(l);
        TextView n = new TextView(this);
        n.setText(champion);
        n.setTextSize(22);
        n.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        n.setTextColor(Color.WHITE);
        col.addView(n);
        card.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        resultsContainer.addView(card);
    }

    private void addEmptyState() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(32), dp(60), dp(32), dp(40));
        box.addView(UiIcons.badge(this, R.drawable.ic_ui_calendar, Color.parseColor("#64748B"), 64, 30, 20));
        TextView t = new TextView(this);
        t.setText("No fixtures yet");
        t.setTextSize(17);
        t.setTypeface(null, Typeface.BOLD);
        t.setTextColor(Color.parseColor("#0F172A"));
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(14), 0, dp(4));
        box.addView(t);
        TextView s = new TextView(this);
        s.setText("Create fixtures first — results will appear here.");
        s.setTextSize(13);
        s.setTextColor(Color.parseColor("#64748B"));
        s.setGravity(Gravity.CENTER);
        box.addView(s);
        resultsContainer.addView(box);
    }

    // ─────────────────────────────────────────────────────────────────────
    private void saveResultsAndAutomateKnockouts() {
        try {
            // আগের সেভ করা তথ্য (overs1/overs2/team নাম — NRR-এর জন্য দরকার) রেখে দেওয়া হয়
            JSONObject oldObj;
            try { oldObj = new JSONObject(resultPrefs.getString("RESULT_DATA", "{}")); }
            catch (Exception e) { oldObj = new JSONObject(); }
            JSONObject resultObj = new JSONObject();
            for (int i = 0; i < resultsContainer.getChildCount(); i++) {
                View child = resultsContainer.getChildAt(i);
                if (child.getTag() == null) continue;
                String matchId = child.getTag().toString();
                
                // Get elements using Tag instead of R.id
                EditText etS1  = child.findViewWithTag("etS1");
                EditText etS2  = child.findViewWithTag("etS2");
                EditText etRes = child.findViewWithTag("etRes");
                
                if (etS1 == null) continue;
                
                boolean filled = !etS1.getText().toString().trim().isEmpty() || !etS2.getText().toString().trim().isEmpty()
                        || !etRes.getText().toString().trim().isEmpty();
                if (!filled) {
                    // শুধু Man of the Match থাকলে সেটা রেখে দেওয়া
                    JSONObject old = oldObj.optJSONObject(matchId);
                    if (old != null && !old.optString("mom", "").isEmpty()) {
                        JSONObject keep = new JSONObject();
                        keep.put("mom", old.optString("mom"));
                        keep.put("mom_manual", old.optBoolean("mom_manual", true));
                        resultObj.put(matchId, keep);
                    }
                    continue;
                }
                {
                    JSONObject old = oldObj.optJSONObject(matchId);
                    Object tt0 = child.getTag(R.id.tagTeams);
                    if (old != null && tt0 instanceof String[] && !TourResults.belongsTo(old, ((String[]) tt0)[0], ((String[]) tt0)[1])) old = null;
                    String ns1 = etS1.getText().toString(), ns2 = etS2.getText().toString();
                    JSONObject d = new JSONObject();
                    if (old != null && ns1.equals(old.optString("s1")) && ns2.equals(old.optString("s2"))) {
                        // স্কোর না বদলালে অ্যাপে রেকর্ড হওয়া ওভার ইত্যাদি অক্ষত থাকে
                        d = new JSONObject(old.toString());
                    }
                    if (old != null) {
                        for (String k : new String[]{"mom", "mom_manual", "team1", "team2"}) if (old.has(k) && !d.has(k)) d.put(k, old.get(k));
                    }
                    Object tt = child.getTag(R.id.tagTeams);
                    if (tt instanceof String[]) {
                        String[] t12 = (String[]) tt;
                        if (!"TBD".equals(t12[0]) && !"TBD".equals(t12[1])) { d.put("team1", t12[0]); d.put("team2", t12[1]); }
                    }
                    d.put("s1",  ns1);
                    d.put("s2",  ns2);
                    d.put("txt", etRes.getText().toString());
                    resultObj.put(matchId, d);
                }
            }
            resultPrefs.edit().putString("RESULT_DATA", resultObj.toString()).apply();
            automateKnockouts(resultObj);
            Toast.makeText(this, "Results saved · fixtures updated", Toast.LENGTH_SHORT).show();
            loadAllMatchesForResults();
        } catch (Exception e) {
            Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // ─────────────────────────────────────────────────────────────────────
    //  Knockout automation — খালি (TBD) স্লট পূরণ করে, আগে থেকে বসানো দল
    //  (যেমন bye) মুছে না। গ্রুপের সব ম্যাচ শেষ হলে তবেই কোয়ালিফায়ার বসে,
    //  এবং ভিন্ন গ্রুপের দল মুখোমুখি হয় (A1 v B2, B1 v A2)।
    // ─────────────────────────────────────────────────────────────────────
    /** অ্যাপে স্কোর করা এই টুর্নামেন্ট ম্যাচটা Match History থেকে খুঁজে Scorecard-এ দেখানো। */
    private void openDigitalScorecard(MatchData found, boolean hasResult) {
        if (found == null) {
            Toast.makeText(this, hasResult
                    ? "Detailed scorecard is only available for matches scored in the app"
                    : "This match hasn't been played yet", Toast.LENGTH_LONG).show();
            return;
        }
        Intent intent = new Intent(this, ScorecardActivity.class);
        intent.putExtra("MATCH_DATA", found);
        startActivity(intent);
    }

    private String teamAt(int idx) { return (allTeams != null && idx > 0 && idx < allTeams.size()) ? allTeams.get(idx) : ""; }

    private void automateKnockouts(JSONObject resultData) throws Exception {
        KnockoutEngine.run(this, resultData);
        try { allTeams = getAllTeams(new JSONObject(tournamentPrefs.getString("ALL_DATA", "{}"))); } catch (Exception ignored) {}
    }

    private List<String> getWinners(JSONArray matches, String prefix, JSONObject results) throws Exception {
        List<String> winners = new ArrayList<>();
        for (int i = 0; i < matches.length(); i++) {
            String matchId = prefix + i;
            if (!hasResult(results.optJSONObject(matchId))) continue;
            String txt = results.getJSONObject(matchId).optString("txt", "");
            int s1 = getRuns(results.getJSONObject(matchId).optString("s1", "0"));
            int s2 = getRuns(results.getJSONObject(matchId).optString("s2", "0"));
            int t1Idx = matches.getJSONObject(i).getInt("team1_idx");
            int t2Idx = matches.getJSONObject(i).getInt("team2_idx");
            if (txt.contains(" won ")) {
                String winner = txt.substring(0, txt.indexOf(" won ")).trim();
                winners.add(winner);
            } else {
                winners.add(s1 >= s2 ? allTeams.get(t1Idx) : allTeams.get(t2Idx));
            }
        }
        return winners;
    }

    private int getRuns(String scoreStr) {
        try { return Integer.parseInt(scoreStr.split("/")[0].replaceAll("[^0-9]", "")); }
        catch (Exception e) { return 0; }
    }

    private List<String> getAllTeams(JSONObject mainObj) throws Exception {
        List<String> teams = new ArrayList<>();
        teams.add("Select Team");
        if (mainObj.has("DynamicGroups")) {
            JSONArray groups = mainObj.getJSONArray("DynamicGroups");
            for (int i = 0; i < groups.length(); i++) {
                JSONArray tArr = groups.getJSONObject(i).getJSONArray("teams");
                for (int j = 0; j < tArr.length(); j++) teams.add(tArr.getString(j));
            }
        }
        return teams;
    }

    private void generateResultsPDF() {
        PdfDocument document = new PdfDocument();
        PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(595, 842, 1).create();
        PdfDocument.Page page = document.startPage(pageInfo);
        Canvas canvas = page.getCanvas();
        Paint paint = new Paint(); paint.setAntiAlias(true);

        paint.setColor(Color.parseColor("#1D4ED8"));
        canvas.drawRect(0, 0, 595, 80, paint);
        paint.setColor(Color.WHITE); paint.setTextSize(22);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(tournamentName, 297, 42, paint);
        paint.setTextSize(11); paint.setColor(Color.parseColor("#BFDBFE"));
        canvas.drawText("MATCH SCOREBOARD", 297, 64, paint);

        int y = 100;
        try {
            String data = tournamentPrefs.getString("ALL_DATA", "");
            if (!data.isEmpty()) {
                JSONObject mainObj = new JSONObject(data);
                List<String> teams = getAllTeams(mainObj);
                JSONObject savedResults = new JSONObject(resultPrefs.getString("RESULT_DATA", "{}"));
                y = drawResultSection(canvas, paint, "GROUP STAGE",   mainObj.optJSONArray("MatchesGroup"), "GroupMatch_", teams, savedResults, y);
                y = drawResultSection(canvas, paint, "QUARTER FINALS",mainObj.optJSONArray("MatchesQF"),   "QFMatch_",   teams, savedResults, y);
                y = drawResultSection(canvas, paint, "SEMI FINALS",   mainObj.optJSONArray("MatchesSF"),   "SFMatch_",   teams, savedResults, y);
                y = drawResultSection(canvas, paint, "🏆 FINAL",      mainObj.optJSONArray("MatchesFinal"),"FinalMatch_",teams, savedResults, y);
            }
        } catch (Exception e) { e.printStackTrace(); }

        paint.setColor(Color.parseColor("#90A4AE")); paint.setTextSize(10);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.ITALIC));
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("Generated by Cricket ScoreZ Pro", 297, 820, paint);
        document.finishPage(page);

        String safeName = tournamentName.replaceAll("\\s+", "_");
        String fileName = safeName + "_Results_" + System.currentTimeMillis() + ".pdf";
        PdfManager.saveAndOpenPdf(this, document, fileName, "Tournament Results Downloaded \u2705");
    }

    private int drawResultSection(Canvas c, Paint p, String title, JSONArray matches, String prefix, List<String> teams, JSONObject results, int startY) throws Exception {
        p.setColor(Color.parseColor("#2563EB")); c.drawRect(20, startY, 575, startY + 28, p);
        p.setColor(Color.WHITE); p.setTextSize(12); p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        p.setTextAlign(Paint.Align.LEFT); c.drawText("  " + title, 25, startY + 19, p); startY += 36;
        if (matches == null || matches.length() == 0) return startY + 10;
        boolean alt = false;
        for (int i = 0; i < matches.length(); i++) {
            JSONObject match = matches.getJSONObject(i);
            int ia = match.optInt("team1_idx", 0), ib = match.optInt("team2_idx", 0);
            String t1 = (ia > 0 && ia < teams.size()) ? teams.get(ia) : "TBD", t2 = (ib > 0 && ib < teams.size()) ? teams.get(ib) : "TBD";
            String matchId = prefix + i;
            p.setColor(alt ? Color.parseColor("#F8FAFC") : Color.WHITE);
            c.drawRect(20, startY - 14, 575, startY + 14, p); alt = !alt;
            p.setColor(Color.parseColor("#1A237E")); p.setTextSize(12); p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD)); p.setTextAlign(Paint.Align.LEFT);
            c.drawText(t1, 30, startY, p);
            p.setColor(Color.parseColor("#C62828")); p.setTextSize(10); p.setTextAlign(Paint.Align.CENTER); c.drawText("VS", 297, startY, p);
            p.setColor(Color.parseColor("#1A237E")); p.setTextSize(12); p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD)); p.setTextAlign(Paint.Align.RIGHT); c.drawText(t2, 565, startY, p);
            if (hasResult(results.optJSONObject(matchId))) {
                JSONObject res = results.getJSONObject(matchId);
                p.setColor(Color.parseColor("#2563EB")); p.setTextSize(11); p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)); p.setTextAlign(Paint.Align.LEFT); c.drawText(res.optString("s1","-"), 30, startY + 14, p);
                p.setTextAlign(Paint.Align.RIGHT); c.drawText(res.optString("s2","-"), 565, startY + 14, p);
                String txt = res.optString("txt","");
                if (!txt.isEmpty()) { p.setColor(Color.parseColor("#546E7A")); p.setTextSize(9); p.setTextAlign(Paint.Align.CENTER); c.drawText(txt, 297, startY + 14, p); }
                startY += 14;
                String mom = res.optString("mom", "");
                if (!mom.isEmpty()) { p.setColor(Color.parseColor("#B45309")); p.setTextSize(9); p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD)); p.setTextAlign(Paint.Align.CENTER); c.drawText("Man of the Match: " + mom, 297, startY + 14, p); startY += 14; }
            }
            p.setColor(Color.parseColor("#E0E0E0")); p.setStrokeWidth(1); c.drawLine(20, startY + 16, 575, startY + 16, p); startY += 30;
        }
        return startY + 10;
    }

    private int dp(int val) { return Math.round(val * getResources().getDisplayMetrics().density); }

    class TeamStat implements Comparable<TeamStat> {
        String name; int pts = 0; int diff = 0;
        TeamStat(String n) { name = n; }
        @Override public int compareTo(TeamStat o) { return o.pts != this.pts ? o.pts - this.pts : o.diff - this.diff; }
    }
}
