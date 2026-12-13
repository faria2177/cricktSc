package com.cricketscorez.proapp;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.pdf.PdfDocument;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

public class ViewFixturesActivity extends Activity {

    LinearLayout mainContainer;
    View btnBack;
    Button btnPdf;
    List<String> allTeams;
    JSONObject savedData;
    String tournamentName = "Cricket Tournament";

    // Match counter for numbering
    int matchCounter = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_view_fixtures);

        mainContainer = findViewById(R.id.mainContainer);
        btnBack       = findViewById(R.id.btnBack);
        btnPdf        = findViewById(R.id.btnPdf);

        tournamentName = getSharedPreferences("TournamentData", MODE_PRIVATE).getString("TOURNAMENT_NAME", "");
        if (tournamentName == null || tournamentName.isEmpty())
            tournamentName = getSharedPreferences("TournamentSettings", MODE_PRIVATE).getString("TOURNAMENT_NAME", "");
        if (tournamentName == null || tournamentName.isEmpty()) tournamentName = "Cricket Tournament";
        TextView tvSub = findViewById(R.id.tvViewFixturesSubtitle);
        if (tvSub != null) tvSub.setText(tournamentName);

        btnBack.setOnClickListener(v -> finish());

        btnPdf.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                if (checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 100);
                } else {
                    createPdf();
                }
            } else {
                createPdf();
            }
        });

        loadAndDisplayData();
    }

    // ═══════════════════════════════════════════════════════════════════════
    // LOAD & DISPLAY
    // ═══════════════════════════════════════════════════════════════════════
    private void loadAndDisplayData() {
        mainContainer.removeAllViews();
        SharedPreferences prefs = getSharedPreferences("TournamentData", MODE_PRIVATE);
        String data = prefs.getString("ALL_DATA", "");

        if (data.isEmpty()) {
            showEmptyState();
            return;
        }

        try {
            savedData = new JSONObject(data);
            allTeams  = new ArrayList<>();
            allTeams.add("Select Team"); // index 0 = placeholder

            // Load teams from dynamic groups
            loadTeamsFromDynamicGroups(savedData.optJSONArray("DynamicGroups"));
            // Fallback: old static group format
            loadTeamsIntoList(savedData.optJSONArray("GroupA"));
            loadTeamsIntoList(savedData.optJSONArray("GroupB"));
            loadTeamsIntoList(savedData.optJSONArray("GroupC"));
            loadTeamsIntoList(savedData.optJSONArray("GroupD"));

            try { results = new JSONObject(getSharedPreferences("TournamentResult", MODE_PRIVATE).getString("RESULT_DATA", "{}")); }
            catch (Exception e) { results = new JSONObject(); }

            matchCounter = 0;
            String[] keys = {"MatchesGroup", "MatchesQF", "MatchesSF", "MatchesFinal"};
            int total = 0, played = 0;
            for (String k : keys) {
                JSONArray arr = savedData.optJSONArray(k);
                if (arr == null) continue;
                String prefix = prefixFor(k);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject m = arr.optJSONObject(i);
                    if (m == null || (m.optInt("team1_idx", 0) == 0 && m.optInt("team2_idx", 0) == 0)) continue;
                    total++;
                    if (KnockoutEngine.played(results.optJSONObject(prefix + i))) played++;
                }
            }
            if (total == 0) { showEmptyState(); return; }

            addTournamentHeader(total, played, Math.max(0, allTeams.size() - 1));

            int[] icons = {R.drawable.ic_ui_users, R.drawable.ic_ui_bolt, R.drawable.ic_ui_target, R.drawable.ic_ui_trophy};
            String[] titles = {"Group Stage", "Quarter Finals", "Semi Finals", "Final"};
            String[] colors = {"#2563EB", "#0891B2", "#EA580C", "#D97706"};
            for (int k = 0; k < keys.length; k++) {
                JSONArray arr = savedData.optJSONArray(keys[k]);
                if (arr == null || arr.length() == 0) continue;
                addSectionHeader(titles[k], icons[k], Color.parseColor(colors[k]), arr, prefixFor(keys[k]));
                displayMatches(arr, prefixFor(keys[k]), Color.parseColor(colors[k]), k == 0);
            }

        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Error loading fixtures: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private JSONObject results = new JSONObject();

    private static String prefixFor(String key) {
        switch (key) {
            case "MatchesQF": return "QFMatch_";
            case "MatchesSF": return "SFMatch_";
            case "MatchesFinal": return "FinalMatch_";
            default: return "GroupMatch_";
        }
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

    // ═══════════════════════════════════════════════════════════════════════
    // EMPTY STATE
    // ═══════════════════════════════════════════════════════════════════════
    private void showEmptyState() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(32), dp(70), dp(32), dp(40));
        box.addView(UiIcons.badge(this, R.drawable.ic_ui_calendar, Color.parseColor("#2563EB"), 64, 30, 20));

        TextView msg = new TextView(this);
        msg.setText("No fixtures yet");
        msg.setTextSize(18);
        msg.setTypeface(null, Typeface.BOLD);
        msg.setTextColor(Color.parseColor("#0F172A"));
        msg.setGravity(Gravity.CENTER);
        msg.setPadding(0, dp(14), 0, dp(4));
        box.addView(msg, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView sub = new TextView(this);
        sub.setText("Go back and use AI Generate or Manual fixtures to create the schedule.");
        sub.setTextSize(13);
        sub.setTextColor(Color.parseColor("#64748B"));
        sub.setGravity(Gravity.CENTER);
        box.addView(sub, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        mainContainer.addView(box);
    }

    // ═══════════════════════════════════════════════════════════════════════
    // TOURNAMENT HEADER
    // ═══════════════════════════════════════════════════════════════════════
    private void addTournamentHeader(int total, int played, int teams) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(Color.WHITE, 18, Color.parseColor("#E2E8F0")));
        card.setPadding(dp(16), dp(16), dp(16), dp(14));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        View b = UiIcons.badge(this, R.drawable.ic_ui_calendar, Color.parseColor("#2563EB"), 46, 22, 14);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dp(46), dp(46));
        bl.setMarginEnd(dp(12));
        row.addView(b, bl);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView n = new TextView(this);
        n.setText(tournamentName);
        n.setTextSize(17);
        n.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        n.setTextColor(Color.parseColor("#0F172A"));
        col.addView(n);
        TextView s = new TextView(this);
        s.setText("Match fixtures");
        s.setTextSize(12);
        s.setTextColor(Color.parseColor("#64748B"));
        col.addView(s);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(row);

        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        stats.setPadding(0, dp(14), 0, 0);
        String[][] items = {{String.valueOf(total), "Matches", "#2563EB"}, {String.valueOf(played), "Played", "#15803D"},
                {String.valueOf(total - played), "Upcoming", "#B45309"}, {String.valueOf(teams), "Teams", "#7C3AED"}};
        for (int i = 0; i < items.length; i++) {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER);
            box.setBackground(round(Color.parseColor("#F8FAFC"), 12, 0));
            box.setPadding(0, dp(8), 0, dp(8));
            TextView v = new TextView(this);
            v.setText(items[i][0]);
            v.setTextSize(17);
            v.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            v.setTextColor(Color.parseColor(items[i][2]));
            v.setGravity(Gravity.CENTER);
            box.addView(v, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView l = new TextView(this);
            l.setText(items[i][1]);
            l.setTextSize(10.5f);
            l.setTextColor(Color.parseColor("#64748B"));
            l.setGravity(Gravity.CENTER);
            box.addView(l, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.setMarginStart(dp(6));
            stats.addView(box, lp);
        }
        card.addView(stats);
        mainContainer.addView(card);
    }

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION HEADER
    // ═══════════════════════════════════════════════════════════════════════
    private void addSectionHeader(String title, int icon, int color, JSONArray matches, String prefix) {
        int count = 0, done = 0;
        for (int i = 0; i < matches.length(); i++) {
            JSONObject m = matches.optJSONObject(i);
            if (m == null || (m.optInt("team1_idx", 0) == 0 && m.optInt("team2_idx", 0) == 0)) continue;
            count++;
            if (KnockoutEngine.played(results.optJSONObject(prefix + i))) done++;
        }
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(20), 0, dp(10));
        View b = UiIcons.badge(this, icon, color, 30, 16, 9);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dp(30), dp(30));
        bl.setMarginEnd(dp(10));
        row.addView(b, bl);
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextSize(15);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setTextColor(Color.parseColor("#0F172A"));
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(chip(count == 0 ? "TBD" : done + "/" + count + " played",
                Color.parseColor("#475569"), Color.parseColor("#E2E8F0")));
        mainContainer.addView(row);
    }

    // ═══════════════════════════════════════════════════════════════════════
    // DISPLAY MATCHES
    // ═══════════════════════════════════════════════════════════════════════
    private void displayMatches(JSONArray matches, String prefix, int color, boolean groupStage) {
        int count = 0;
        for (int i = 0; i < matches.length(); i++) {
            try {
                JSONObject match = matches.getJSONObject(i);
                int idx1 = match.optInt("team1_idx", 0);
                int idx2 = match.optInt("team2_idx", 0);
                if (idx1 == 0 && idx2 == 0) continue;
                String t1 = (idx1 > 0 && idx1 < allTeams.size()) ? allTeams.get(idx1) : "TBD";
                String t2 = (idx2 > 0 && idx2 < allTeams.size()) ? allTeams.get(idx2) : "TBD";
                String date = match.optString("date", "");
                if (date.equalsIgnoreCase("TBD") || date.equalsIgnoreCase("TBC")) date = "";
                JSONObject res = results.optJSONObject(prefix + i);
                boolean done = KnockoutEngine.played(res);
                matchCounter++;
                count++;
                mainContainer.addView(matchCard(matchCounter, color, t1, t2, date, done ? res : null,
                        groupStage ? groupOf(t1, t2) : null));
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        if (count == 0) addNoMatchesPlaceholder();
    }

    private String groupOf(String t1, String t2) {
        try {
            JSONArray groups = savedData.optJSONArray("DynamicGroups");
            if (groups == null || groups.length() < 2) return null;
            for (int g = 0; g < groups.length(); g++) {
                JSONObject go = groups.getJSONObject(g);
                JSONArray ts = go.optJSONArray("teams");
                if (ts == null) continue;
                boolean a = false, b = false;
                for (int j = 0; j < ts.length(); j++) {
                    if (ts.getString(j).equals(t1)) a = true;
                    if (ts.getString(j).equals(t2)) b = true;
                }
                if (a && b) return go.optString("name", "Group " + (char) ('A' + g));
            }
        } catch (Exception ignored) {}
        return null;
    }

    private View matchCard(int num, int color, String t1, String t2, String date, JSONObject res, String group) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(Color.WHITE, 16, Color.parseColor("#E2E8F0")));
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(10));
        card.setLayoutParams(lp);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(chip("MATCH " + num, color, soft(color)));
        if (group != null) {
            TextView g = chip(group, Color.parseColor("#475569"), Color.parseColor("#F1F5F9"));
            LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            gl.setMarginStart(dp(6));
            top.addView(g, gl);
        }
        View sp = new View(this);
        top.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
        TextView st;
        if (res != null) {
            st = chip("Completed", Color.parseColor("#15803D"), Color.parseColor("#DCFCE7"));
            UiIcons.setStart(st, R.drawable.ic_ui_check_circle, Color.parseColor("#15803D"), 12, 4);
        } else if (!date.isEmpty()) {
            st = chip(date, Color.parseColor("#1D4ED8"), Color.parseColor("#DBEAFE"));
            UiIcons.setStart(st, R.drawable.ic_ui_calendar, Color.parseColor("#1D4ED8"), 12, 4);
        } else {
            st = chip("Upcoming", Color.parseColor("#B45309"), Color.parseColor("#FEF3C7"));
            UiIcons.setStart(st, R.drawable.ic_ui_clock, Color.parseColor("#B45309"), 12, 4);
        }
        top.addView(st);
        card.addView(top);

        LinearLayout.LayoutParams tl1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tl1.setMargins(0, dp(12), 0, 0);
        card.addView(teamLine(t1, res == null ? null : res.optString("s1", ""), Color.parseColor("#2563EB")), tl1);
        LinearLayout.LayoutParams tl2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tl2.setMargins(0, dp(8), 0, 0);
        card.addView(teamLine(t2, res == null ? null : res.optString("s2", ""), Color.parseColor("#7C3AED")), tl2);

        if (res != null) {
            String txt = res.optString("txt", "").trim();
            String mom = res.optString("mom", "").trim();
            if (!txt.isEmpty() || !mom.isEmpty()) {
                View div = new View(this);
                div.setBackgroundColor(Color.parseColor("#F1F5F9"));
                LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
                dl.setMargins(0, dp(10), 0, dp(8));
                card.addView(div, dl);
            }
            if (!txt.isEmpty()) {
                TextView t = new TextView(this);
                UiIcons.setInline(t, R.drawable.ic_ui_trophy, Color.parseColor("#15803D"), 13, txt);
                t.setTextSize(12.5f);
                t.setTypeface(null, Typeface.BOLD);
                t.setTextColor(Color.parseColor("#15803D"));
                card.addView(t);
            }
            if (!mom.isEmpty()) {
                TextView t = new TextView(this);
                UiIcons.setInline(t, R.drawable.ic_ui_crown, MomDialog.GOLD, 13, "Man of the Match: " + mom);
                t.setTextSize(12);
                t.setTextColor(Color.parseColor("#92400E"));
                t.setPadding(0, dp(4), 0, 0);
                card.addView(t);
            }
        }
        return card;
    }

    private View teamLine(String name, String score, int color) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView av = new TextView(this);
        av.setText(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(java.util.Locale.ROOT));
        av.setTextSize(12);
        av.setTypeface(null, Typeface.BOLD);
        av.setTextColor(color);
        av.setGravity(Gravity.CENTER);
        av.setBackground(round(soft(color), 14, 0));
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(dp(28), dp(28));
        al.setMarginEnd(dp(10));
        row.addView(av, al);
        TextView n = new TextView(this);
        n.setText(name);
        n.setTextSize(14.5f);
        n.setTypeface(null, Typeface.BOLD);
        n.setTextColor(Color.parseColor("TBD".equals(name) ? "#94A3B8" : "#0F172A"));
        n.setSingleLine(true);
        n.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(n, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (score != null && !score.trim().isEmpty()) {
            TextView s = new TextView(this);
            s.setText(score.trim());
            s.setTextSize(14);
            s.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            s.setTextColor(Color.parseColor("#0F172A"));
            row.addView(s);
        }
        return row;
    }

    private void addNoMatchesPlaceholder() {
        TextView tv = new TextView(this);
        tv.setText("Teams will be decided after the previous stage");
        tv.setTextSize(12);
        tv.setTextColor(Color.parseColor("#94A3B8"));
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(round(Color.parseColor("#F8FAFC"), 12, Color.parseColor("#E2E8F0")));
        tv.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(10));
        mainContainer.addView(tv, lp);
    }

    // ═══════════════════════════════════════════════════════════════════════
    // TEAM LOADING HELPERS
    // ═══════════════════════════════════════════════════════════════════════
    private void loadTeamsFromDynamicGroups(JSONArray groups) throws Exception {
        if (groups == null) return;
        for (int g = 0; g < groups.length(); g++) {
            JSONArray tArr = groups.getJSONObject(g).optJSONArray("teams");
            if (tArr == null) continue;
            for (int j = 0; j < tArr.length(); j++) allTeams.add(tArr.getString(j));
        }
    }

    private void loadTeamsIntoList(JSONArray arr) throws Exception {
        if (arr == null) return;
        for (int i = 0; i < arr.length(); i++) allTeams.add(arr.getString(i));
    }

    // ═══════════════════════════════════════════════════════════════════════
    // PDF GENERATION
    // ═══════════════════════════════════════════════════════════════════════
    private void createPdf() {
        if (savedData == null) {
            Toast.makeText(this, "No data to export!", Toast.LENGTH_SHORT).show();
            return;
        }
        PdfDocument document = new PdfDocument();
        PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(595, 842, 1).create();
        PdfDocument.Page page = document.startPage(pageInfo);
        Canvas canvas = page.getCanvas();
        Paint paint = new Paint();
        paint.setAntiAlias(true);

        // Header
        paint.setColor(Color.parseColor("#1D4ED8"));
        canvas.drawRect(0, 0, 595, 80, paint);

        paint.setColor(Color.parseColor("#BFDBFE"));
        paint.setTextSize(11);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("🏆  FIXTURES", 297, 25, paint);

        paint.setColor(Color.WHITE);
        paint.setTextSize(24);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        canvas.drawText(tournamentName, 297, 58, paint);

        int y = 104;
        try {
            y = drawSectionToPdf(canvas, paint, "GROUP STAGE",   savedData.optJSONArray("MatchesGroup"), y);
            y = drawSectionToPdf(canvas, paint, "QUARTER FINALS",savedData.optJSONArray("MatchesQF"),    y);
            y = drawSectionToPdf(canvas, paint, "SEMI FINALS",   savedData.optJSONArray("MatchesSF"),    y);
            y = drawSectionToPdf(canvas, paint, "FINAL MATCH",   savedData.optJSONArray("MatchesFinal"), y);
        } catch (Exception e) {
            e.printStackTrace();
        }

        paint.setColor(Color.parseColor("#90A4AE"));
        paint.setTextSize(10);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.ITALIC));
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("Generated by Cricket ScoreZ Pro", 297, 820, paint);

        document.finishPage(page);

        String safeName = tournamentName.replaceAll("[^a-zA-Z0-9_]", "_");
        String fileName = safeName + "_Fixtures_" + System.currentTimeMillis() + ".pdf";
        PdfManager.saveAndOpenPdf(this, document, fileName, "Fixtures Downloaded \u2705");
    }

    private int drawSectionToPdf(Canvas canvas, Paint paint, String title, JSONArray matches, int startY) throws Exception {
        paint.setColor(Color.parseColor("#2563EB"));
        canvas.drawRect(20, startY, 575, startY + 26, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(12);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        paint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText("  " + title, 25, startY + 18, paint);
        startY += 34;

        if (matches == null || matches.length() == 0) {
            paint.setColor(Color.GRAY);
            paint.setTextSize(11);
            paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.ITALIC));
            canvas.drawText("  No matches scheduled.", 30, startY + 14, paint);
            return startY + 30;
        }

        boolean alt = false;
        int num = 0;
        for (int i = 0; i < matches.length(); i++) {
            JSONObject match = matches.getJSONObject(i);
            int idx1 = match.optInt("team1_idx", 0);
            int idx2 = match.optInt("team2_idx", 0);
            if (idx1 == 0 && idx2 == 0) continue;
            String date = match.optString("date", "TBC");
            String t1 = (idx1 > 0 && idx1 < allTeams.size()) ? allTeams.get(idx1) : "TBD";
            String t2 = (idx2 > 0 && idx2 < allTeams.size()) ? allTeams.get(idx2) : "TBD";
            num++;

            paint.setColor(alt ? Color.parseColor("#F8FAFC") : Color.parseColor("#FAFAFA"));
            canvas.drawRect(20, startY - 14, 575, startY + 14, paint);
            alt = !alt;

            paint.setColor(Color.parseColor("#4CAF50"));
            canvas.drawCircle(36, startY - 1, 10, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(9);
            paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(String.valueOf(num), 36, startY + 3, paint);

            paint.setColor(Color.parseColor("#78909C"));
            paint.setTextSize(10);
            paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
            paint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(date.isEmpty() ? "TBC" : date, 55, startY, paint);

            paint.setColor(Color.parseColor("#1A237E"));
            paint.setTextSize(12);
            paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            canvas.drawText(t1, 140, startY, paint);

            paint.setColor(Color.parseColor("#C62828"));
            paint.setTextSize(10);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("VS", 360, startY, paint);

            paint.setColor(Color.parseColor("#1A237E"));
            paint.setTextSize(12);
            paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            paint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(t2, 385, startY, paint);

            paint.setColor(Color.parseColor("#EFF6FF"));
            paint.setStrokeWidth(1);
            canvas.drawLine(20, startY + 14, 575, startY + 14, paint);
            startY += 30;
        }
        return startY + 10;
    }

    private void showDownloadNotification(String fileName) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            String channelId = "pdf_channel";
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(channelId, "PDF Downloads", NotificationManager.IMPORTANCE_HIGH);
                nm.createNotificationChannel(ch);
            }
            Notification.Builder builder = (Build.VERSION.SDK_INT >= 26)
                ? new Notification.Builder(this, channelId)
                : new Notification.Builder(this);
            builder.setSmallIcon(android.R.drawable.stat_sys_download_done)
                   .setContentTitle("Fixtures Downloaded ✅")
                   .setContentText(fileName + " saved to Downloads")
                   .setAutoCancel(true);
            nm.notify((int) System.currentTimeMillis(), builder.build());
        } catch (Exception ignored) {}
    }

    private int dp(int val) {
        return Math.round(val * getResources().getDisplayMetrics().density);
    }
}
