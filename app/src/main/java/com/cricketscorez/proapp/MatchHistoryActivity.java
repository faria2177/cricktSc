package com.cricketscorez.proapp;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Locale;

/**
 * Match History — আন্তর্জাতিক (Cricinfo-ধাঁচের) সাজানো তালিকা:
 * ফিল্টার চিপ (All / Limited overs / Test / Tournament / In progress),
 * মাস অনুযায়ী সেকশন, প্রতিটি কার্ডে ফরম্যাট লাইন, ডানে স্কোর, জয়ী দল বোল্ড, ফলাফল।
 */
public class MatchHistoryActivity extends Activity {

    private ArrayList<MatchData> matchList = new ArrayList<>();
    private TextView tvEmpty, tvSummary;
    private LinearLayout listBox, chipRow;
    private ScrollView scroll;
    private int filter = 0;   // 0 All, 1 Limited, 2 Test, 3 Tournament, 4 In progress
    private static final String[] FILTERS = {"All", "Limited overs", "Test", "Tournament", "In progress"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getIntent().getBooleanExtra("FILTER_TEST", false)) filter = 2;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#F1F5F9"));
        ThemeManager.applyStatusBar(this);

        // ─── Header ───────────────────────────────────────────
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setBackgroundColor(Color.WHITE);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(12), dp(12), dp(16), dp(12));

        android.widget.FrameLayout btnBack = new android.widget.FrameLayout(this);
        btnBack.setBackground(pill(Color.parseColor("#F1F5F9"), 12));
        android.widget.ImageView ivBack = UiIcons.image(this, R.drawable.ic_ui_arrow_left, Color.parseColor("#0F172A"), 20);
        btnBack.addView(ivBack, new android.widget.FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(dp(40), dp(40));
        backLp.setMargins(0, 0, dp(12), 0);
        btnBack.setLayoutParams(backLp);
        btnBack.setContentDescription("Back");
        btnBack.setOnClickListener(v -> finish());
        header.addView(btnBack);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView tvTitle = new TextView(this);
        tvTitle.setText("Match History");
        tvTitle.setTextSize(19);
        tvTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvTitle.setTextColor(Color.parseColor("#0F172A"));
        titleCol.addView(tvTitle);
        tvSummary = new TextView(this);
        tvSummary.setTextColor(Color.parseColor("#64748B"));
        tvSummary.setTextSize(12);
        titleCol.addView(tvSummary);
        header.addView(titleCol);

        TextView btnClearAll = new TextView(this);
        UiIcons.setInline(btnClearAll, R.drawable.ic_ui_trash, Color.parseColor("#DC2626"), 15, "Clear");
        btnClearAll.setTextColor(Color.parseColor("#DC2626"));
        btnClearAll.setTextSize(13);
        btnClearAll.setTypeface(null, Typeface.BOLD);
        btnClearAll.setGravity(Gravity.CENTER);
        btnClearAll.setPadding(dp(12), dp(8), dp(14), dp(8));
        btnClearAll.setBackground(pill(Color.parseColor("#FEF2F2"), 12));
        btnClearAll.setOnClickListener(v -> showPremiumClearAllDialog());
        header.addView(btnClearAll);
        root.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // ─── Filter chips ─────────────────────────────────────
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setBackgroundColor(Color.WHITE);
        chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipRow.setPadding(dp(12), dp(2), dp(12), dp(12));
        hs.addView(chipRow);
        root.addView(hs, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        View line = new View(this);
        line.setBackgroundColor(Color.parseColor("#E2E8F0"));
        root.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        // ─── Empty + list ─────────────────────────────────────
        tvEmpty = new TextView(this);
        tvEmpty.setTextColor(Color.parseColor("#94A3B8"));
        tvEmpty.setTextSize(15);
        tvEmpty.setGravity(Gravity.CENTER);
        tvEmpty.setPadding(dp(32), dp(80), dp(32), dp(80));
        tvEmpty.setVisibility(View.GONE);
        root.addView(tvEmpty, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        scroll = new ScrollView(this);
        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        listBox.setPadding(dp(14), dp(6), dp(14), dp(20));
        scroll.addView(listBox);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadHistory();
    }

    private void loadHistory() {
        matchList = DataManager.getAllMatches(this);
        int completed = 0, inProgress = 0;
        for (MatchData m : matchList) { if (isCompleted(m)) completed++; else inProgress++; }
        tvSummary.setText(matchList.size() + (matchList.size() == 1 ? " match" : " matches") + " · " + completed + " completed · " + inProgress + " in progress");
        renderChips();
        renderList();
    }

    private boolean matches(MatchData m, int f) {
        switch (f) {
            case 1: return m.test == null;
            case 2: return m.test != null;
            case 3: return m.isTournamentMatch;
            case 4: return !isCompleted(m);
            default: return true;
        }
    }

    private void renderChips() {
        chipRow.removeAllViews();
        for (int i = 0; i < FILTERS.length; i++) {
            final int idx = i;
            int count = 0;
            for (MatchData m : matchList) if (matches(m, i)) count++;
            boolean on = i == filter;
            TextView c = new TextView(this);
            c.setText(FILTERS[i] + "  " + count);
            c.setTextSize(13);
            c.setTypeface(null, Typeface.BOLD);
            c.setTextColor(Color.parseColor(on ? "#FFFFFF" : "#334155"));
            GradientDrawable g = new GradientDrawable();
            g.setColor(Color.parseColor(on ? "#0F172A" : "#F1F5F9"));
            g.setCornerRadius(dp(18));
            c.setBackground(g);
            c.setPadding(dp(14), dp(7), dp(14), dp(7));
            c.setOnClickListener(v -> { filter = idx; renderChips(); renderList(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, dp(8), 0);
            chipRow.addView(c, lp);
        }
    }

    private void renderList() {
        listBox.removeAllViews();
        String lastSection = null;
        int shown = 0;
        for (MatchData m : matchList) {
            if (!matches(m, filter)) continue;
            String sec = monthLabel(m.matchDate);
            if (!sec.equals(lastSection)) {
                TextView h = new TextView(this);
                h.setText(sec.toUpperCase(Locale.ROOT));
                h.setTextSize(12);
                h.setLetterSpacing(0.08f);
                h.setTypeface(null, Typeface.BOLD);
                h.setTextColor(Color.parseColor("#64748B"));
                h.setPadding(dp(4), dp(shown == 0 ? 10 : 18), 0, dp(8));
                listBox.addView(h);
                lastSection = sec;
            }
            listBox.addView(buildCard(m));
            shown++;
        }
        boolean empty = shown == 0;
        tvEmpty.setText(matchList.isEmpty() ? "No matches recorded yet.\nStart a new match to see history here."
                : "No " + FILTERS[filter].toLowerCase(Locale.ROOT) + " matches");
        tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        scroll.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    /** "dd/MM/yyyy - hh:mm a" → "December 2026" */
    private static String monthLabel(String date) {
        try {
            java.util.Date d = new java.text.SimpleDateFormat("dd/MM/yyyy", Locale.US).parse(date.substring(0, 10));
            return new java.text.SimpleDateFormat("MMMM yyyy", Locale.US).format(d);
        } catch (Exception e) { return "Earlier"; }
    }

    private static String shortDate(String date) {
        if (date == null) return "";
        try {
            java.util.Date d = new java.text.SimpleDateFormat("dd/MM/yyyy", Locale.US).parse(date.substring(0, 10));
            String day = new java.text.SimpleDateFormat("EEE, d MMM", Locale.US).format(d);
            int dash = date.indexOf(" - ");
            return dash > 0 ? day + " · " + date.substring(dash + 3) : day;
        } catch (Exception e) { return date; }
    }

    private boolean isCompleted(MatchData m) {
        if (m == null || m.matchStatus == null || m.matchStatus.trim().isEmpty()) return false;
        String s = m.matchStatus.trim().toLowerCase(Locale.ROOT);
        if (s.equals("incomplete") || s.equals("in progress") || s.equals("live") || s.startsWith("incomplete")) return false;
        return s.equals("completed") || s.contains("won") || s.contains("tied") || s.contains("win") || s.contains("drawn");
    }

    private static String oversOnly(String o) {
        if (o == null) return "";
        int i = o.indexOf('/');
        return (i > 0 ? o.substring(0, i) : o).trim();
    }

    // ─── Card ────────────────────────────────────────────────
    private View buildCard(final MatchData match) {
        final boolean completed = isCompleted(match);
        final boolean isTest = match.test != null;
        String status = match.matchStatus == null ? "" : match.matchStatus.trim();
        String low = status.toLowerCase(Locale.ROOT);

        String tA, tB, sA, sB;
        boolean batA, batB;
        if (isTest) {
            TestMatch tm = match.test;
            tA = tm.teamA; tB = tm.teamB;
            String cur = tm.finished ? "" : match.getBattingTeamName();
            sA = tm.scoreLine(tA, cur, match.totalRuns, match.totalWickets);
            sB = tm.scoreLine(tB, cur, match.totalRuns, match.totalWickets);
            batA = !sA.equals("Yet to bat"); batB = !sB.equals("Yet to bat");
        } else {
            tA = match.teamBattingFirst != null && !match.teamBattingFirst.isEmpty() ? match.teamBattingFirst : match.team1Name;
            tB = match.teamBattingSecond != null && !match.teamBattingSecond.isEmpty() ? match.teamBattingSecond : match.team2Name;
            if (match.isSecondInnings) {
                sA = match.scoreInn1 + "  (" + oversOnly(match.oversInn1) + ")";
                sB = match.totalRuns + "/" + match.totalWickets + "  (" + match.currentOvers + "." + match.currentBalls + ")";
            } else {
                sA = match.totalRuns + "/" + match.totalWickets + "  (" + match.currentOvers + "." + match.currentBalls + ")";
                sB = "Yet to bat";
            }
            batA = true; batB = match.isSecondInnings;
        }
        boolean winA = completed && tA != null && low.startsWith(tA.toLowerCase(Locale.ROOT) + " won");
        boolean winB = completed && tB != null && low.startsWith(tB.toLowerCase(Locale.ROOT) + " won");

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(0, 0, 0, dp(10));
        card.setLayoutParams(cardLp);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.WHITE);
        cardBg.setCornerRadius(dp(14));
        cardBg.setStroke(dp(1), Color.parseColor("#E2E8F0"));
        card.setBackground(cardBg);
        card.setPadding(dp(14), dp(12), dp(14), dp(10));

        // Row 1: STATUS tag · format · date
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView tag = new TextView(this);
        tag.setText(completed ? "RESULT" : "IN PROGRESS");
        tag.setTextSize(10);
        tag.setLetterSpacing(0.06f);
        tag.setTypeface(null, Typeface.BOLD);
        tag.setTextColor(Color.parseColor(completed ? "#0F172A" : "#B45309"));
        tag.setBackground(pill(Color.parseColor(completed ? "#F1F5F9" : "#FEF3C7"), 6));
        tag.setPadding(dp(6), dp(2), dp(6), dp(2));
        top.addView(tag);

        String fmt;
        if (isTest) fmt = match.test.days + "-day Test";
        else fmt = (match.totalOvers == null ? "" : match.totalOvers + " overs") + (match.isTournamentMatch ? " · Tournament" : "");
        if (match.isTournamentMatch && match.tournamentName != null && !match.tournamentName.isEmpty())
            fmt = match.totalOvers + " overs · " + match.tournamentName;
        TextView tvFmt = new TextView(this);
        tvFmt.setText(" " + fmt);
        tvFmt.setTextSize(12);
        tvFmt.setTextColor(Color.parseColor("#475569"));
        tvFmt.setSingleLine(true);
        tvFmt.setEllipsize(TextUtils.TruncateAt.END);
        tvFmt.setPadding(dp(6), 0, dp(6), 0);
        top.addView(tvFmt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView tvDate = new TextView(this);
        tvDate.setText(shortDate(match.matchDate));
        tvDate.setTextSize(11);
        tvDate.setTextColor(Color.parseColor("#94A3B8"));
        top.addView(tvDate);
        card.addView(top);

        // Team rows
        card.addView(teamRow(tA, sA, winA, batA, Color.parseColor("#2563EB")), full(10));
        card.addView(teamRow(tB, sB, winB, batB, Color.parseColor("#7C3AED")), full(6));

        // Result / situation
        TextView tvRes = new TextView(this);
        String resText;
        if (completed) resText = status.endsWith("!") ? status.substring(0, status.length() - 1) : status;
        else if (isTest) resText = "Day " + match.test.dayNumber(match.ballsBowled) + " · " + TestScorecardActivity.ordinal(match.test.currentNumber()) + " innings";
        else if (match.isSecondInnings) {
            int need = match.targetRuns - match.totalRuns;
            int left = 0;
            try { left = Integer.parseInt(match.totalOvers) * 6 - match.ballsBowled; } catch (Exception ignored) {}
            resText = tB + " need " + Math.max(0, need) + " runs" + (left > 0 ? " from " + left + " balls" : "");
        } else resText = tA + " batting · 1st innings";
        tvRes.setText(resText);
        tvRes.setTextSize(13);
        tvRes.setTypeface(null, Typeface.BOLD);
        tvRes.setTextColor(Color.parseColor(completed ? "#1D4ED8" : "#B45309"));
        card.addView(tvRes, full(10));

        // Man of the Match (tournament)
        if (completed && match.isTournamentMatch) {
            ManOfMatch.Perf mom = ManOfMatch.get(this, match);
            boolean manual = ManOfMatch.isManual(this, match);
            String momSub = mom == null ? "" : ((mom.team == null || mom.team.isEmpty() ? "" : mom.team + "  ·  ") + mom.line());
            LinearLayout momRow = MomDialog.row(this, mom == null ? null : mom.name, momSub, manual,
                    v -> MomDialog.show(this, match, match.tournamentMatchId, mom == null ? null : mom.name, this::renderList));
            card.addView(momRow, full(8));
        }

        // Divider + actions
        View d = new View(this);
        d.setBackgroundColor(Color.parseColor("#F1F5F9"));
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        dLp.setMargins(0, dp(10), 0, dp(8));
        card.addView(d, dLp);

        LinearLayout act = new LinearLayout(this);
        act.setOrientation(LinearLayout.HORIZONTAL);
        act.setGravity(Gravity.CENTER_VERTICAL);
        act.addView(link(R.drawable.ic_ui_clipboard, "Scorecard", "#0F172A", v -> {
            Intent i = new Intent(this, isTest ? TestScorecardActivity.class : ScorecardActivity.class);
            i.putExtra("MATCH_DATA", match);
            startActivity(i);
        }));
        if (!completed) {
            act.addView(link(R.drawable.ic_ui_play_solid, "Resume", "#2563EB", v -> {
                Intent i = new Intent(this, MainActivity.class);
                i.putExtra("RESUME_MATCH_DATA", match);
                startActivity(i);
                finish();
            }));
        } else {
            act.addView(link(R.drawable.ic_ui_share, "Share", "#0F172A", v -> MatchShareManager.showShareDialog(this, match)));
        }
        View sp = new View(this);
        act.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
        TextView del = link(R.drawable.ic_ui_trash, "", "#DC2626", v -> showPremiumDeleteDialog(match));
        del.setContentDescription("Delete match");
        act.addView(del);
        card.addView(act);
        return card;
    }

    private View teamRow(String team, String score, boolean winner, boolean batted, int color) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView ic = new TextView(this);
        String initial = team != null && !team.isEmpty() ? team.substring(0, 1).toUpperCase(Locale.ROOT) : "?";
        ic.setText(initial);
        ic.setTextSize(12);
        ic.setTypeface(null, Typeface.BOLD);
        ic.setTextColor(color);
        ic.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(8));
        bg.setColor((color & 0x00FFFFFF) | 0x1F000000);
        ic.setBackground(bg);
        LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(dp(26), dp(26));
        icLp.setMargins(0, 0, dp(10), 0);
        row.addView(ic, icLp);

        TextView n = new TextView(this);
        n.setText(team == null ? "Team" : team);
        n.setTextSize(15);
        n.setSingleLine(true);
        n.setEllipsize(TextUtils.TruncateAt.END);
        n.setTypeface(winner ? Typeface.create("sans-serif-medium", Typeface.BOLD) : Typeface.DEFAULT);
        n.setTextColor(Color.parseColor(winner ? "#0F172A" : "#334155"));
        row.addView(n, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (winner) {
            android.widget.ImageView cup = UiIcons.image(this, R.drawable.ic_ui_trophy, Color.parseColor("#D97706"), 14);
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(dp(14), dp(14));
            cl.setMargins(dp(4), 0, dp(8), 0);
            row.addView(cup, cl);
        }
        TextView s = new TextView(this);
        s.setText(score);
        s.setTextSize(batted ? 15 : 13);
        s.setGravity(Gravity.END);
        s.setTypeface(batted ? Typeface.create("sans-serif-medium", winner ? Typeface.BOLD : Typeface.NORMAL) : Typeface.DEFAULT);
        s.setTextColor(Color.parseColor(batted ? (winner ? "#0F172A" : "#334155") : "#94A3B8"));
        row.addView(s);
        return row;
    }

    private TextView link(int icon, String label, String color, View.OnClickListener l) {
        TextView b = new TextView(this);
        int c = Color.parseColor(color);
        UiIcons.setInline(b, icon, c, 15, label);
        b.setTextSize(13);
        b.setTypeface(null, Typeface.BOLD);
        b.setTextColor(c);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(36));
        b.setPadding(dp(label.isEmpty() ? 10 : 10), 0, dp(label.isEmpty() ? 10 : 12), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.TRANSPARENT);
        bg.setCornerRadius(dp(10));
        b.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(Color.parseColor("#1A000000")), bg, pill(Color.WHITE, 10)));
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout.LayoutParams full(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(top), 0, 0);
        return lp;
    }

    private void showPremiumClearAllDialog() {
        if (matchList == null || matchList.isEmpty()) {
            Toast.makeText(this, "No match history to clear.", Toast.LENGTH_SHORT).show();
            return;
        }

        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(24), dp(32), dp(24), dp(24));
        container.setGravity(Gravity.CENTER_HORIZONTAL);

        GradientDrawable bgShape = new GradientDrawable();
        bgShape.setColor(Color.WHITE);
        bgShape.setCornerRadius(dp(20));
        container.setBackground(bgShape);

        // Warning icon
        container.addView(UiIcons.badge(this, R.drawable.ic_ui_alert, Color.parseColor("#F59E0B"), 64, 30, 20));

        // Title
        TextView title = new TextView(this);
        title.setText("Clear All History?");
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Color.parseColor("#1E293B"));
        title.setPadding(0, dp(16), 0, dp(8));
        title.setGravity(Gravity.CENTER);
        container.addView(title);

        // Match count info
        TextView countInfo = new TextView(this);
        countInfo.setText(matchList.size() + " match" + (matchList.size() > 1 ? "es" : "") + " will be permanently deleted.");
        countInfo.setTextSize(13);
        countInfo.setTypeface(null, Typeface.BOLD);
        countInfo.setTextColor(Color.parseColor("#EF4444"));
        countInfo.setGravity(Gravity.CENTER);
        countInfo.setPadding(0, 0, 0, dp(6));
        container.addView(countInfo);

        // Message
        TextView message = new TextView(this);
        message.setText("This will remove your entire match history. This action cannot be undone.");
        message.setTextSize(14);
        message.setTextColor(Color.parseColor("#64748B"));
        message.setGravity(Gravity.CENTER);
        message.setPadding(0, 0, 0, dp(28));
        container.addView(message);

        // Buttons row
        LinearLayout btnLayout = new LinearLayout(this);
        btnLayout.setOrientation(LinearLayout.HORIZONTAL);
        btnLayout.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Cancel button
        Button btnCancel = new Button(this);
        btnCancel.setText("Cancel");
        btnCancel.setTextColor(Color.parseColor("#475569"));
        btnCancel.setBackgroundColor(Color.TRANSPARENT);
        btnCancel.setAllCaps(false);
        btnCancel.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(0, dp(48), 1.0f);
        cancelParams.setMargins(0, 0, dp(8), 0);
        btnCancel.setLayoutParams(cancelParams);
        btnCancel.setOnClickListener(v -> dialog.dismiss());

        // Clear All button
        Button btnClear = new Button(this);
        btnClear.setText("Clear All");
        btnClear.setTextColor(Color.WHITE);
        btnClear.setAllCaps(false);
        btnClear.setTypeface(null, Typeface.BOLD);
        GradientDrawable clearBg = new GradientDrawable();
        clearBg.setColor(Color.parseColor("#EF4444"));
        clearBg.setCornerRadius(dp(12));
        btnClear.setBackground(clearBg);
        LinearLayout.LayoutParams clearParams = new LinearLayout.LayoutParams(0, dp(48), 1.0f);
        btnClear.setLayoutParams(clearParams);
        btnClear.setOnClickListener(v -> {
            dialog.dismiss();
            DataManager.clearAllMatches(this);
            loadHistory();
            Toast.makeText(this, "Match history cleared!", Toast.LENGTH_SHORT).show();
        });

        btnLayout.addView(btnCancel);
        btnLayout.addView(btnClear);
        container.addView(btnLayout);

        dialog.setContentView(container);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(
                    (int)(getResources().getDisplayMetrics().widthPixels * 0.85),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private int dp(int val) { return Math.round(val * getResources().getDisplayMetrics().density); }

    private GradientDrawable pill(int color, int cornerDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(cornerDp));
        return d;
    }

    private void showPremiumDeleteDialog(final MatchData match) {
        final Context ctx = this;
        final Dialog dialog = new Dialog(ctx);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        
        // Main Container (Rounded White Background)
        LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(24), dp(32), dp(24), dp(24));
        container.setGravity(Gravity.CENTER_HORIZONTAL);
        
        GradientDrawable bgShape = new GradientDrawable();
        bgShape.setColor(Color.WHITE);
        bgShape.setCornerRadius(dp(20)); // Premium rounded corners
        container.setBackground(bgShape);

        // Warning Icon
        container.addView(UiIcons.badge(ctx, R.drawable.ic_ui_trash, Color.parseColor("#DC2626"), 64, 30, 20));

        // Dialog Title
        TextView title = new TextView(ctx);
        title.setText("Delete Match?");
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Color.parseColor("#1E293B")); // Dark Slate color
        title.setPadding(0, dp(16), 0, dp(8));
        title.setGravity(Gravity.CENTER);
        container.addView(title);

        // Dialog Message
        TextView message = new TextView(ctx);
        message.setText("Are you sure you want to delete this match from history? This action cannot be undone.");
        message.setTextSize(14);
        message.setTextColor(Color.parseColor("#64748B")); // Slate Grey color
        message.setGravity(Gravity.CENTER);
        message.setPadding(0, 0, 0, dp(28));
        container.addView(message);

        // Buttons Layout
        LinearLayout btnLayout = new LinearLayout(ctx);
        btnLayout.setOrientation(LinearLayout.HORIZONTAL);
        btnLayout.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        btnLayout.setGravity(Gravity.CENTER);

        // Cancel Button (Flat look)
        Button btnCancel = new Button(ctx);
        btnCancel.setText("Cancel");
        btnCancel.setTextColor(Color.parseColor("#475569"));
        btnCancel.setBackgroundColor(Color.TRANSPARENT);
        btnCancel.setAllCaps(false);
        btnCancel.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(
                0, dp(48), 1.0f);
        cancelParams.setMargins(0, 0, dp(8), 0);
        btnCancel.setLayoutParams(cancelParams);
        
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });

        // Delete Button (Premium Red color)
        Button btnDelete = new Button(ctx);
        btnDelete.setText("Delete");
        btnDelete.setTextColor(Color.WHITE);
        btnDelete.setAllCaps(false);
        btnDelete.setTypeface(null, Typeface.BOLD);
        GradientDrawable deleteBg = new GradientDrawable();
        deleteBg.setColor(Color.parseColor("#EF4444")); // Modern Red
        deleteBg.setCornerRadius(dp(12));
        btnDelete.setBackground(deleteBg);
        
        LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(
                0, dp(48), 1.0f);
        deleteParams.setMargins(dp(8), 0, 0, 0);
        btnDelete.setLayoutParams(deleteParams);
        
        btnDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Database থেকে ডিলিট
                DataManager.deleteMatch(ctx, match.matchId);
                
                loadHistory();

                Toast.makeText(ctx, "Match deleted", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
            }
        });

        btnLayout.addView(btnCancel);
        btnLayout.addView(btnDelete);
        container.addView(btnLayout);

        dialog.setContentView(container);
        
        // Background Transparent for showing curved corners
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            int width = (int)(ctx.getResources().getDisplayMetrics().widthPixels * 0.85);
            dialog.getWindow().setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        
        dialog.show();
    }}
