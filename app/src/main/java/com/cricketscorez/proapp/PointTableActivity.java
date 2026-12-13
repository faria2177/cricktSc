package com.cricketscorez.proapp;

import android.app.Activity;
import android.app.Dialog;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.pdf.PdfDocument;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.app.NotificationCompat;
import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class PointTableActivity extends Activity {

    ImageView btnBack;
    Button btnPdf, btnEditManual;
    LinearLayout mainContainer;
    SharedPreferences tourPrefs, resultPrefs;
    String tournamentName = "Tournament";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_point_table);

        btnBack        = findViewById(R.id.btnBack);
        btnPdf         = findViewById(R.id.btnPdf);
        btnEditManual  = findViewById(R.id.btnEditManual);
        mainContainer  = findViewById(R.id.mainContainer);

        tourPrefs   = getSharedPreferences("TournamentData",   MODE_PRIVATE);
        resultPrefs = getSharedPreferences("TournamentResult", MODE_PRIVATE);
        tournamentName = tourPrefs.getString("TOURNAMENT_NAME", "Tournament");
        if (tournamentName.isEmpty()) tournamentName = "Tournament";

        btnBack.setOnClickListener(v -> finish());
        btnPdf.setOnClickListener(v -> generatePDF());
        btnEditManual.setOnClickListener(v -> showManualEditDialog());

        loadPointTable();
    }

    @Override
    protected void onResume() { super.onResume(); loadPointTable(); }

    // ─────────────────────────────────────────────────────────────────────
    private void loadPointTable() {
        mainContainer.removeAllViews();
        addHeader();

        try {
            String allData = tourPrefs.getString("ALL_DATA", "");
            if (allData.isEmpty()) { addEmptyState(); return; }

            JSONObject mainObj  = new JSONObject(allData);
            JSONObject results  = new JSONObject(resultPrefs.getString("RESULT_DATA", "{}"));
            JSONObject manualPT = new JSONObject(tourPrefs.getString("MANUAL_PT", "{}"));

            JSONArray dynGroups = mainObj.optJSONArray("DynamicGroups");
            if (dynGroups == null || dynGroups.length() == 0) { addEmptyState(); return; }

            java.util.LinkedHashMap<String, List<TeamRow>> table = computeTable(mainObj, results, manualPT);
            boolean anyGroup = false;
            for (java.util.Map.Entry<String, List<TeamRow>> en : table.entrySet()) {
                String gName = en.getKey();
                List<TeamRow> rows = en.getValue();
                renderGroupTable(gName, rows);
                anyGroup = true;
            }

            if (!anyGroup) addEmptyState();

        } catch (Exception e) {
            e.printStackTrace();
            addEmptyState();
        }
    }

    // ─────────────────────────────────────────────────────────────────────
    // MANUAL EDIT DIALOG
    // ─────────────────────────────────────────────────────────────────────
    private void showManualEditDialog() {
        try {
            String allData = tourPrefs.getString("ALL_DATA", "");
            if (allData.isEmpty()) { Toast.makeText(this, "No groups found", Toast.LENGTH_SHORT).show(); return; }
            JSONObject mainObj = new JSONObject(allData);
            JSONArray dynGroups = mainObj.optJSONArray("DynamicGroups");
            if (dynGroups == null || dynGroups.length() == 0) {
                Toast.makeText(this, "No groups found. Add groups first.", Toast.LENGTH_SHORT).show(); return;
            }
            showGroupPickerForManual(dynGroups);
        } catch (Exception e) { e.printStackTrace(); }
    }

    // ── Manual Point Entry — আধুনিক ডিজাইন ───────────────────────────────
    private GradientDrawable rnd(int color, float r, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp((int) r));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    private TextView actionBtn(String text, boolean primary) {
        TextView b = new TextView(this);
        b.setText(text);
        b.setGravity(Gravity.CENTER);
        b.setTextSize(14.5f);
        b.setTypeface(null, Typeface.BOLD);
        b.setTextColor(primary ? Color.WHITE : Color.parseColor("#334155"));
        b.setBackground(rnd(Color.parseColor(primary ? "#2563EB" : "#F1F5F9"), 14, 0));
        b.setClickable(true);
        return b;
    }

    private LinearLayout dialogHeader(int icon, String title, String sub) {
        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        View badge = UiIcons.badge(this, icon, Color.parseColor("#2563EB"), 42, 20, 13);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dp(42), dp(42));
        bl.setMarginEnd(dp(12));
        hdr.addView(badge, bl);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(18);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setTextColor(Color.parseColor("#0F172A"));
        col.addView(t);
        TextView s = new TextView(this);
        s.setText(sub);
        s.setTextSize(12.5f);
        s.setTextColor(Color.parseColor("#64748B"));
        col.addView(s);
        hdr.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return hdr;
    }

    private int manualCount(JSONObject manualPT, String groupName) {
        int n = 0;
        java.util.Iterator<String> it = manualPT.keys();
        while (it.hasNext()) if (it.next().startsWith(groupName + "__")) n++;
        return n;
    }

    private void showGroupPickerForManual(JSONArray dynGroups) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(rnd(Color.WHITE, 22, 0));
        root.setPadding(dp(18), dp(18), dp(18), dp(14));
        root.addView(dialogHeader(R.drawable.ic_ui_edit, "Manual point entry", "Choose a group to edit its table"));

        JSONObject manualPT;
        try { manualPT = new JSONObject(tourPrefs.getString("MANUAL_PT", "{}")); } catch (Exception e) { manualPT = new JSONObject(); }

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        try {
            for (int g = 0; g < dynGroups.length(); g++) {
                final JSONObject grp = dynGroups.getJSONObject(g);
                final String gName = grp.optString("name", "Group " + (char) ('A' + g));
                JSONArray tArr = grp.optJSONArray("teams");
                int teams = tArr == null ? 0 : tArr.length();
                int manual = manualCount(manualPT, gName);

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(rnd(Color.parseColor("#F8FAFC"), 14, Color.parseColor("#E2E8F0")));
                row.setPadding(dp(12), dp(12), dp(12), dp(12));
                View ib = UiIcons.badge(this, R.drawable.ic_ui_users, Color.parseColor("#2563EB"), 36, 18, 11);
                LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(dp(36), dp(36));
                il.setMarginEnd(dp(12));
                row.addView(ib, il);
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                TextView n = new TextView(this);
                n.setText(gName);
                n.setTextSize(15);
                n.setTypeface(null, Typeface.BOLD);
                n.setTextColor(Color.parseColor("#0F172A"));
                col.addView(n);
                TextView s = new TextView(this);
                s.setText(teams + (teams == 1 ? " team" : " teams") + (manual > 0 ? "  ·  manual values set" : "  ·  automatic"));
                s.setTextSize(12);
                s.setTextColor(manual > 0 ? Color.parseColor("#B45309") : Color.parseColor("#64748B"));
                col.addView(s);
                row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(UiIcons.image(this, R.drawable.ic_ui_chevron_right, Color.parseColor("#94A3B8"), 18));
                row.setOnClickListener(v -> { dialog.dismiss(); showManualEntryForGroup(gName, grp); });
                LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rl.topMargin = dp(list.getChildCount() == 0 ? 0 : 8);
                list.addView(row, rl);
            }
        } catch (Exception e) { e.printStackTrace(); }
        ScrollView sv = new ScrollView(this);
        sv.addView(list);
        LinearLayout.LayoutParams svl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        svl.topMargin = dp(16);
        root.addView(sv, svl);

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setPadding(0, dp(14), 0, 0);
        TextView reset = actionBtn("Reset all to auto", false);
        reset.setTextColor(Color.parseColor("#B91C1C"));
        TextView close = actionBtn("Close", true);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, dp(46), 1.3f);
        l1.setMarginEnd(dp(10));
        btns.addView(reset, l1);
        btns.addView(close, new LinearLayout.LayoutParams(0, dp(46), 1f));
        root.addView(btns);
        reset.setOnClickListener(v -> {
            tourPrefs.edit().remove("MANUAL_PT").apply();
            Toast.makeText(this, "Point table is automatic again", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
            loadPointTable();
        });
        close.setOnClickListener(v -> dialog.dismiss());

        dialog.setContentView(root);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.9f), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private void showManualEntryForGroup(final String groupName, JSONObject grpObj) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(rnd(Color.WHITE, 22, 0));
        root.setPadding(dp(16), dp(18), dp(16), dp(14));
        root.addView(dialogHeader(R.drawable.ic_ui_edit, groupName, "Edit each team's record — overrides the automatic table"));

        int winPts = 2, tiePts = 1;
        try { winPts = Integer.parseInt(tourPrefs.getString("WIN_POINTS", "2").trim()); } catch (Exception ignored) {}
        try { tiePts = Integer.parseInt(tourPrefs.getString("TIE_POINTS", "1").trim()); } catch (Exception ignored) {}
        final int fWin = winPts, fTie = tiePts;

        TextView rule = new TextView(this);
        UiIcons.setInline(rule, R.drawable.ic_ui_info, Color.parseColor("#1D4ED8"), 13,
                "Points fill in automatically: win " + winPts + " · tie / no result " + tiePts + " · loss 0");
        rule.setTextSize(12);
        rule.setTextColor(Color.parseColor("#1E3A8A"));
        rule.setBackground(rnd(Color.parseColor("#EFF6FF"), 12, 0));
        rule.setPadding(dp(10), dp(8), dp(10), dp(8));
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rl.topMargin = dp(12);
        root.addView(rule, rl);

        final List<String> teamNames = new ArrayList<>();
        final List<EditText[]> fieldsList = new ArrayList<>();
        JSONObject manualPT;
        try { manualPT = new JSONObject(tourPrefs.getString("MANUAL_PT", "{}")); } catch (Exception e) { manualPT = new JSONObject(); }

        // বর্তমান (অটো) টেবিল থেকে শুরুর মান — ম্যানুয়াল না থাকলে
        java.util.Map<String, TeamRow> auto = new java.util.HashMap<>();
        try {
            JSONObject mainObj = new JSONObject(tourPrefs.getString("ALL_DATA", "{}"));
            JSONObject results = new JSONObject(resultPrefs.getString("RESULT_DATA", "{}"));
            java.util.LinkedHashMap<String, List<TeamRow>> table = computeTable(mainObj, results, new JSONObject());
            List<TeamRow> rows = table.get(groupName);
            if (rows != null) for (TeamRow r : rows) auto.put(r.name, r);
        } catch (Exception ignored) {}

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        try {
            JSONArray tArr = grpObj.getJSONArray("teams");
            for (int t = 0; t < tArr.length(); t++) {
                String tName = tArr.getString(t);
                teamNames.add(tName);
                String key = groupName + "__" + tName;
                int[] v = new int[6];
                double nrr = 0;
                boolean isManual = manualPT.has(key);
                if (isManual) {
                    JSONObject m = manualPT.getJSONObject(key);
                    v = new int[]{m.optInt("played"), m.optInt("won"), m.optInt("lost"), m.optInt("tied"), m.optInt("nr"), m.optInt("pts")};
                    nrr = m.optDouble("nrr", 0);
                } else if (auto.containsKey(tName)) {
                    TeamRow r = auto.get(tName);
                    v = new int[]{r.played, r.won, r.lost, r.tied, r.nr, r.pts};
                    nrr = r.getNRR();
                }

                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setBackground(rnd(Color.parseColor("#F8FAFC"), 14, Color.parseColor("#E2E8F0")));
                card.setPadding(dp(12), dp(10), dp(12), dp(12));

                LinearLayout top = new LinearLayout(this);
                top.setOrientation(LinearLayout.HORIZONTAL);
                top.setGravity(Gravity.CENTER_VERTICAL);
                TextView av = new TextView(this);
                av.setText(tName.isEmpty() ? "?" : tName.substring(0, 1).toUpperCase());
                av.setTextSize(12);
                av.setTypeface(null, Typeface.BOLD);
                av.setTextColor(Color.parseColor("#1D4ED8"));
                av.setGravity(Gravity.CENTER);
                av.setBackground(rnd(Color.parseColor("#DBEAFE"), 13, 0));
                LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(dp(26), dp(26));
                al.setMarginEnd(dp(10));
                top.addView(av, al);
                TextView name = new TextView(this);
                name.setText(tName);
                name.setTextSize(14.5f);
                name.setTypeface(null, Typeface.BOLD);
                name.setTextColor(Color.parseColor("#0F172A"));
                name.setSingleLine(true);
                name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                top.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView tag = new TextView(this);
                tag.setText(isManual ? "Manual" : "Auto");
                tag.setTextSize(10.5f);
                tag.setTypeface(null, Typeface.BOLD);
                tag.setTextColor(Color.parseColor(isManual ? "#B45309" : "#475569"));
                tag.setBackground(rnd(Color.parseColor(isManual ? "#FEF3C7" : "#E2E8F0"), 20, 0));
                tag.setPadding(dp(8), dp(3), dp(8), dp(3));
                top.addView(tag);
                card.addView(top);

                final EditText[] fs = new EditText[7];
                String[] labels = {"P", "W", "L", "T", "NR", "PTS", "NRR"};
                LinearLayout r1 = new LinearLayout(this);
                r1.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout r2 = new LinearLayout(this);
                r2.setOrientation(LinearLayout.HORIZONTAL);
                for (int f = 0; f < 7; f++) {
                    String val = f < 6 ? String.valueOf(v[f]) : String.format(java.util.Locale.US, "%+.3f", nrr);
                    LinearLayout cell = statCell(labels[f], val, f == 6, f == 5);
                    fs[f] = (EditText) cell.getChildAt(1);
                    LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, f == 6 ? 2f : 1f);
                    if (f != 0 && f != 5) cl.setMarginStart(dp(6));
                    (f < 5 ? r1 : r2).addView(cell, cl);
                }
                LinearLayout.LayoutParams r1l = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                r1l.topMargin = dp(10);
                card.addView(r1, r1l);
                LinearLayout.LayoutParams r2l = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                r2l.topMargin = dp(6);
                card.addView(r2, r2l);

                // W/T/NR বদলালে PTS ও P নিজে থেকে
                android.text.TextWatcher w = new android.text.TextWatcher() {
                    @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                    @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
                    @Override public void afterTextChanged(android.text.Editable s) {
                        int won = safeInt(fs[1]), lost = safeInt(fs[2]), tied = safeInt(fs[3]), nr = safeInt(fs[4]);
                        String pts = String.valueOf(won * fWin + (tied + nr) * fTie);
                        if (!pts.equals(fs[5].getText().toString())) fs[5].setText(pts);
                        String played = String.valueOf(won + lost + tied + nr);
                        if (!played.equals(fs[0].getText().toString())) fs[0].setText(played);
                    }
                };
                for (int f = 1; f <= 4; f++) fs[f].addTextChangedListener(w);

                fieldsList.add(fs);
                LinearLayout.LayoutParams cardL = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                cardL.topMargin = dp(body.getChildCount() == 0 ? 0 : 10);
                body.addView(card, cardL);
            }
        } catch (Exception e) { e.printStackTrace(); }

        ScrollView sv = new ScrollView(this);
        sv.addView(body);
        LinearLayout.LayoutParams svl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        svl.topMargin = dp(12);
        root.addView(sv, svl);

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setPadding(0, dp(14), 0, 0);
        TextView toAuto = actionBtn("Use auto", false);
        TextView cancel = actionBtn("Cancel", false);
        TextView save = actionBtn("Save", true);
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, dp(48), 1f);
        b1.setMarginEnd(dp(8));
        btns.addView(toAuto, b1);
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, dp(48), 1f);
        b2.setMarginEnd(dp(8));
        btns.addView(cancel, b2);
        btns.addView(save, new LinearLayout.LayoutParams(0, dp(48), 1.2f));
        root.addView(btns);

        cancel.setOnClickListener(v -> dialog.dismiss());
        toAuto.setOnClickListener(v -> {
            try {
                JSONObject m = new JSONObject(tourPrefs.getString("MANUAL_PT", "{}"));
                for (String tName : teamNames) m.remove(groupName + "__" + tName);
                tourPrefs.edit().putString("MANUAL_PT", m.toString()).apply();
                Toast.makeText(this, groupName + " uses the automatic table again", Toast.LENGTH_SHORT).show();
            } catch (Exception ignored) {}
            dialog.dismiss();
            loadPointTable();
        });
        save.setOnClickListener(v -> {
            try {
                JSONObject newManual = new JSONObject(tourPrefs.getString("MANUAL_PT", "{}"));
                java.util.List<JSONObject> ptRows = new java.util.ArrayList<>();
                for (int i = 0; i < teamNames.size(); i++) {
                    String tName = teamNames.get(i);
                    EditText[] fs = fieldsList.get(i);
                    JSONObject entry = new JSONObject();
                    entry.put("played", safeInt(fs[0]));
                    entry.put("won", safeInt(fs[1]));
                    entry.put("lost", safeInt(fs[2]));
                    entry.put("tied", safeInt(fs[3]));
                    entry.put("nr", safeInt(fs[4]));
                    entry.put("pts", safeInt(fs[5]));
                    entry.put("nrr", safeDouble(fs[6]));
                    newManual.put(groupName + "__" + tName, entry);

                    JSONObject ptRow = new JSONObject();
                    ptRow.put("team_name", tName);
                    ptRow.put("played", safeInt(fs[0]));
                    ptRow.put("won", safeInt(fs[1]));
                    ptRow.put("lost", safeInt(fs[2]));
                    ptRow.put("tied", safeInt(fs[3]));
                    ptRow.put("no_result", safeInt(fs[4]));
                    ptRow.put("points", safeInt(fs[5]));
                    ptRow.put("nrr", safeDouble(fs[6]));
                    ptRows.add(ptRow);
                }
                tourPrefs.edit().putString("MANUAL_PT", newManual.toString()).apply();
                String supaTournId = tourPrefs.getString("SUPABASE_TOURNAMENT_ID", "");
                if (!supaTournId.isEmpty()) FirebaseSync.upsertPointTable(supaTournId, ptRows);
                Toast.makeText(this, "Point table saved", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                loadPointTable();
            } catch (Exception ex) { ex.printStackTrace(); }
        });

        dialog.setContentView(root);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.94f),
                    (int) (getResources().getDisplayMetrics().heightPixels * 0.85f));
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dialog.show();
    }

    /** ছোট লেবেল + সংখ্যার ঘর (child 0 = label, child 1 = EditText)। */
    private LinearLayout statCell(String label, String val, boolean decimal, boolean highlight) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setBackground(rnd(highlight ? Color.parseColor("#EFF6FF") : Color.WHITE, 10,
                highlight ? Color.parseColor("#BFDBFE") : Color.parseColor("#E2E8F0")));
        c.setPadding(dp(4), dp(5), dp(4), dp(2));
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextSize(10);
        l.setTypeface(null, Typeface.BOLD);
        l.setTextColor(Color.parseColor("#64748B"));
        l.setGravity(Gravity.CENTER);
        c.addView(l, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        EditText et = new EditText(this);
        et.setText(val);
        et.setTextSize(15);
        et.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        et.setTextColor(Color.parseColor(highlight ? "#1D4ED8" : "#0F172A"));
        et.setGravity(Gravity.CENTER);
        et.setBackground(null);
        et.setPadding(0, 0, 0, dp(2));
        et.setSingleLine(true);
        et.setSelectAllOnFocus(true);
        et.setInputType(decimal
                ? InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED
                : InputType.TYPE_CLASS_NUMBER);
        c.addView(et, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return c;
    }

    private int safeInt(EditText et) {
        try { return Integer.parseInt(et.getText().toString().trim()); } catch (Exception e) { return 0; }
    }
    private double safeDouble(EditText et) {
        try { return Double.parseDouble(et.getText().toString().trim()); } catch (Exception e) { return 0.0; }
    }

    // ─────────────────────────────────────────────────────────────────────
    // RENDER TABLE — ছবির মতো premium design
    // ─────────────────────────────────────────────────────────────────────
    private void renderGroupTable(String groupName, List<TeamRow> rows) {

        // ── Outer wrapper card ────────────────────────────────────────────
        LinearLayout outerCard = new LinearLayout(this);
        outerCard.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable outerBg = new GradientDrawable();
        outerBg.setColor(Color.WHITE);
        outerBg.setCornerRadius(dp(12));
        outerBg.setStroke(dp(1), Color.parseColor("#DDE3EA"));
        outerCard.setBackground(outerBg);
        outerCard.setElevation(dp(4));
        LinearLayout.LayoutParams outerLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        outerLp.setMargins(0, dp(12), 0, dp(4));
        outerCard.setLayoutParams(outerLp);

        // ── Compact green header bar — group name, no emoji ───────────────
        LinearLayout headerBar = new LinearLayout(this);
        headerBar.setOrientation(LinearLayout.HORIZONTAL);
        headerBar.setGravity(Gravity.CENTER_VERTICAL);
        headerBar.setPadding(dp(16), dp(10), dp(16), dp(10));
        GradientDrawable headerBg = new GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            new int[]{Color.parseColor("#1E3A8A"), Color.parseColor("#2563EB")});
        headerBg.setCornerRadii(new float[]{dp(12), dp(12), dp(12), dp(12), 0, 0, 0, 0});
        headerBar.setBackground(headerBg);

        // Group badge dot
        View dot = new View(this);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(Color.parseColor("#4ADE80"));
        dot.setBackground(dotBg);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(7), dp(7));
        dotLp.gravity = Gravity.CENTER_VERTICAL;
        dotLp.setMargins(0, 0, dp(8), 0);
        dot.setLayoutParams(dotLp);
        headerBar.addView(dot);

        TextView tvGroupName = new TextView(this);
        tvGroupName.setText(groupName);
        tvGroupName.setTextSize(14);
        tvGroupName.setTypeface(null, Typeface.BOLD);
        tvGroupName.setTextColor(Color.WHITE);
        tvGroupName.setLetterSpacing(0.04f);
        tvGroupName.setLayoutParams(new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        headerBar.addView(tvGroupName);

        // Team count badge
        TextView tvCount = new TextView(this);
        tvCount.setText(rows.size() + " teams");
        tvCount.setTextSize(10);
        tvCount.setTextColor(Color.parseColor("#BFDBFE"));
        tvCount.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        headerBar.addView(tvCount);

        outerCard.addView(headerBar);

        // ── Column header row — aligned with data rows ───────────────────
        LinearLayout colHeader = new LinearLayout(this);
        colHeader.setOrientation(LinearLayout.HORIZONTAL);
        colHeader.setGravity(Gravity.CENTER_VERTICAL);
        colHeader.setPadding(dp(12), dp(9), dp(12), dp(9));
        colHeader.setBackgroundColor(Color.parseColor("#F0F9F0"));

        // Columns use EXACT same weights/widths as data rows below
        addPTH(colHeader, "TEAM",  0,   2.8f, Gravity.START);
        addPTH(colHeader, "M",     0,  0.7f,  Gravity.CENTER);
        addPTH(colHeader, "W",     0,  0.7f,  Gravity.CENTER);
        addPTH(colHeader, "L",     0,  0.7f,  Gravity.CENTER);
        addPTH(colHeader, "T",     0,  0.7f,  Gravity.CENTER);
        addPTH(colHeader, "N/R",   0,  0.8f,  Gravity.CENTER);
        addPTH(colHeader, "PTS",   0,  0.9f,  Gravity.CENTER);
        addPTH(colHeader, "NRR",   0,  1.4f,  Gravity.CENTER);
        outerCard.addView(colHeader);

        // ── 1dp separator ─────────────────────────────────────────────────
        View sep = new View(this);
        sep.setBackgroundColor(Color.parseColor("#DBEAFE"));
        sep.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        outerCard.addView(sep);

        // ── Data rows ─────────────────────────────────────────────────────
        for (int i = 0; i < rows.size(); i++) {
            TeamRow r = rows.get(i);
            double nrr = (r.nrrManual != Double.MAX_VALUE) ? r.nrrManual
                : (r.oversFor > 0 && r.oversAgainst > 0)
                    ? (r.runsFor / r.oversFor) - (r.runsAgainst / r.oversAgainst) : 0.0;
            String nrrStr = String.format("%+.3f", nrr);

            boolean isTop = (i == 0);
            boolean isSecond = (i == 1);

            // Alternating row background for scannability
            int rowBgColor = (i % 2 == 0) ? Color.WHITE : Color.parseColor("#FAFFFE");

            LinearLayout rowCard = new LinearLayout(this);
            rowCard.setOrientation(LinearLayout.HORIZONTAL);
            rowCard.setGravity(Gravity.CENTER_VERTICAL);
            rowCard.setPadding(dp(12), dp(10), dp(12), dp(10));
            rowCard.setBackgroundColor(rowBgColor);
            rowCard.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            // Rank indicator strip on left edge for top 2
            if (isTop || isSecond) {
                View strip = new View(this);
                strip.setBackgroundColor(isTop ? Color.parseColor("#16A34A") : Color.parseColor("#60A5FA"));
                LinearLayout.LayoutParams stripLp = new LinearLayout.LayoutParams(dp(3), ViewGroup.LayoutParams.MATCH_PARENT);
                stripLp.setMargins(-dp(12), -dp(10), dp(8), -dp(10));
                strip.setLayoutParams(stripLp);
                rowCard.addView(strip);
            }

            // Team name — weight 2.8 (more space for name)
            TextView tvTeam = new TextView(this);
            tvTeam.setText(r.name);
            tvTeam.setTextSize(13);
            tvTeam.setTypeface(null, Typeface.BOLD);
            tvTeam.setTextColor(isTop ? Color.parseColor("#15803D") : Color.parseColor("#1E293B"));
            tvTeam.setMaxLines(1);
            tvTeam.setEllipsize(android.text.TextUtils.TruncateAt.END);
            tvTeam.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2.8f));
            rowCard.addView(tvTeam);

            // M — neutral
            addPTStatCell(rowCard, String.valueOf(r.played), 0.7f, Color.parseColor("#64748B"), false, "#F1F5F9", "#CBD5E1");
            // W — green
            addPTStatCell(rowCard, String.valueOf(r.won),    0.7f, Color.parseColor("#15803D"), true,  "#DCFCE7", "#86EFAC");
            // L — red
            addPTStatCell(rowCard, String.valueOf(r.lost),   0.7f, Color.parseColor("#DC2626"), false, "#FEF2F2", "#FCA5A5");
            // T — amber
            addPTStatCell(rowCard, String.valueOf(r.tied),   0.7f, Color.parseColor("#D97706"), false, "#FFFBEB", "#FCD34D");
            // N/R — slate
            addPTStatCell(rowCard, String.valueOf(r.nr),     0.8f, Color.parseColor("#6B7280"), false, "#F9FAFB", "#E5E7EB");

            // PTS — highlighted premium cell
            TextView tvPts = new TextView(this);
            tvPts.setText(String.valueOf(r.pts));
            tvPts.setTextSize(13);
            tvPts.setGravity(Gravity.CENTER);
            tvPts.setTypeface(null, Typeface.BOLD);
            tvPts.setTextColor(Color.WHITE);
            GradientDrawable ptsBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#22C55E"), Color.parseColor("#16A34A")});
            ptsBg.setCornerRadius(dp(7));
            tvPts.setBackground(ptsBg);
            tvPts.setIncludeFontPadding(false);
            tvPts.setPadding(0, dp(2), 0, dp(2));
            LinearLayout.LayoutParams ptsLp = new LinearLayout.LayoutParams(0, dp(30), 0.9f);
            ptsLp.setMargins(dp(3), 0, 0, 0);
            ptsLp.gravity = Gravity.CENTER_VERTICAL;
            tvPts.setLayoutParams(ptsLp);
            rowCard.addView(tvPts);

            // NRR — colored by sign, proper centering
            int nrrColor = nrr > 0 ? Color.parseColor("#1565C0")
                : nrr < 0 ? Color.parseColor("#B91C1C")
                : Color.parseColor("#6B7280");
            String nrrBg = nrr > 0 ? "#EFF6FF" : nrr < 0 ? "#FFF5F5" : "#F9FAFB";
            String nrrBorder = nrr > 0 ? "#BFDBFE" : nrr < 0 ? "#FECACA" : "#E5E7EB";
            addPTStatCell(rowCard, nrrStr, 1.4f, nrrColor, false, nrrBg, nrrBorder);

            outerCard.addView(rowCard);

            // Row divider (not after last row)
            if (i < rows.size() - 1) {
                View rowDiv = new View(this);
                rowDiv.setBackgroundColor(Color.parseColor("#F1F5F9"));
                rowDiv.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
                outerCard.addView(rowDiv);
            }
        }

        // ── Bottom padding inside card ─────────────────────────────────
        View bottomSpacer = new View(this);
        bottomSpacer.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(4)));
        outerCard.addView(bottomSpacer);

        mainContainer.addView(outerCard);
    }

    // Point Table Header cell — weight-based for alignment
    private void addPTH(LinearLayout parent, String text, int widthPx, float weight, int gravity) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(10);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextColor(Color.parseColor("#2563EB"));
        tv.setGravity(gravity);
        tv.setLetterSpacing(0.06f);
        if (weight > 0) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
            if (gravity == Gravity.CENTER) lp.setMargins(dp(3), 0, 0, 0);
            tv.setLayoutParams(lp);
        } else {
            tv.setLayoutParams(new LinearLayout.LayoutParams(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        parent.addView(tv);
    }

    // Premium stat cell — weight-based, colored background, perfect center
    private void addPTStatCell(LinearLayout parent, String text, float weight,
                                int textColor, boolean bold, String bgHex, String borderHex) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(12);
        tv.setGravity(Gravity.CENTER);
        tv.setTextColor(textColor);
        tv.setIncludeFontPadding(false);
        tv.setPadding(0, dp(2), 0, dp(2));
        if (bold) tv.setTypeface(null, Typeface.BOLD);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(bgHex));
        bg.setCornerRadius(dp(6));
        bg.setStroke(dp(1), Color.parseColor(borderHex));
        tv.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(30), weight);
        lp.setMargins(dp(3), 0, 0, 0);
        lp.gravity = Gravity.CENTER_VERTICAL;
        tv.setLayoutParams(lp);
        parent.addView(tv);
    }

    // Legacy addPTCell kept for any other usage
    private void addPTCell(LinearLayout parent, String text, int widthPx, int color, boolean bold) {
        addPTStatCell(parent, text, 0, color, bold, "#F9FAFB", "#E5E7EB");
    }

        private void addTH(LinearLayout parent, String text, int widthDp, float weight, int gravity) {
        TextView tv = new TextView(this); tv.setText(text);
        tv.setTextSize(10); tv.setTypeface(null, Typeface.BOLD);
        tv.setTextColor(Color.parseColor("#6B7280")); tv.setGravity(gravity);
        tv.setLetterSpacing(0.04f);
        if (weight > 0) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
            lp.setMargins(dp(22), 0, 0, 0); tv.setLayoutParams(lp);
        } else {
            tv.setLayoutParams(new LinearLayout.LayoutParams(dp(widthDp), ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        parent.addView(tv);
    }

    private void addTD(LinearLayout parent, String text, int widthDp, int color, boolean bold) {
        TextView tv = new TextView(this); tv.setText(text);
        tv.setTextSize(12); tv.setGravity(Gravity.CENTER);
        tv.setTextColor(color); if (bold) tv.setTypeface(null, Typeface.BOLD);
        tv.setLayoutParams(new LinearLayout.LayoutParams(dp(widthDp), ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(tv);
    }

    private void addFooterLegend(LinearLayout parent, String colorHex, String label) {
        View dot = new View(this);
        GradientDrawable dotBg = new GradientDrawable(); dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(Color.parseColor(colorHex)); dot.setBackground(dotBg);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(8), dp(8));
        dotLp.setMargins(0, 0, dp(4), 0); dotLp.gravity = Gravity.CENTER_VERTICAL;
        dot.setLayoutParams(dotLp); parent.addView(dot);
        TextView tv = new TextView(this); tv.setText(label);
        tv.setTextSize(10); tv.setTextColor(Color.parseColor("#6B7280"));
        LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tvLp.setMargins(0, 0, dp(16), 0); tv.setLayoutParams(tvLp); parent.addView(tv);
    }

    // ─────────────────────────────────────────────────────────────────────
    private void addHeader() {
        // Tournament title card — premium look
        LinearLayout headerCard = new LinearLayout(this);
        headerCard.setOrientation(LinearLayout.VERTICAL);
        headerCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable hBg = new GradientDrawable();
        hBg.setColor(Color.WHITE);
        hBg.setCornerRadius(dp(12));
        hBg.setStroke(dp(1), Color.parseColor("#DDE3EA"));
        headerCard.setBackground(hBg);
        headerCard.setElevation(dp(2));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(tournamentName);
        tvTitle.setTextSize(16);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(Color.parseColor("#0F172A"));
        tvTitle.setLetterSpacing(0.01f);
        headerCard.addView(tvTitle);

        TextView tvSub = new TextView(this);
        tvSub.setText("Points Standings");
        tvSub.setTextSize(11);
        tvSub.setTextColor(Color.parseColor("#64748B"));
        tvSub.setLetterSpacing(0.04f);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.setMargins(0, dp(2), 0, 0);
        tvSub.setLayoutParams(subLp);
        headerCard.addView(tvSub);

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(0, 0, 0, dp(4));
        headerCard.setLayoutParams(cardLp);
        mainContainer.addView(headerCard);
    }

    private void addEmptyState() {
        LinearLayout emptyCard = new LinearLayout(this);
        emptyCard.setOrientation(LinearLayout.VERTICAL);
        emptyCard.setGravity(Gravity.CENTER);
        emptyCard.setPadding(dp(24), dp(48), dp(24), dp(48));
        GradientDrawable emBg = new GradientDrawable();
        emBg.setColor(Color.WHITE);
        emBg.setCornerRadius(dp(14));
        emBg.setStroke(dp(1), Color.parseColor("#E2E8F0"));
        emptyCard.setBackground(emBg);
        LinearLayout.LayoutParams emLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        emLp.setMargins(0, dp(16), 0, 0);
        emptyCard.setLayoutParams(emLp);

        TextView tvIcon = new TextView(this);
        tvIcon.setText("📭");
        tvIcon.setTextSize(36);
        tvIcon.setGravity(Gravity.CENTER);
        emptyCard.addView(tvIcon);

        TextView tvMsg = new TextView(this);
        tvMsg.setText("No match results yet");
        tvMsg.setTextSize(15);
        tvMsg.setTypeface(null, Typeface.BOLD);
        tvMsg.setTextColor(Color.parseColor("#374151"));
        tvMsg.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams msgLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        msgLp.setMargins(0, dp(10), 0, dp(6));
        tvMsg.setLayoutParams(msgLp);
        emptyCard.addView(tvMsg);

        TextView tvHint = new TextView(this);
        tvHint.setText("Play matches or use Manual Entry\nto populate the table.");
        tvHint.setTextSize(12);
        tvHint.setTextColor(Color.parseColor("#94A3B8"));
        tvHint.setGravity(Gravity.CENTER);
        tvHint.setLineSpacing(dp(2), 1f);
        emptyCard.addView(tvHint);

        mainContainer.addView(emptyCard);
    }

    // ─────────────────────────────────────────────────────────────────────
    private void generatePDF() {
        PdfDocument document = new PdfDocument();

        // ── collect data same as loadPointTable ───────────────────────────
        List<String[]> pdfRows = new ArrayList<>(); // groupName marker or data row
        List<Boolean> isGroupHeader = new ArrayList<>();

        try {
            String allData = tourPrefs.getString("ALL_DATA", "");
            JSONObject mainObj  = allData.isEmpty() ? new JSONObject() : new JSONObject(allData);
            JSONObject results  = new JSONObject(resultPrefs.getString("RESULT_DATA", "{}"));
            JSONObject manualPT = new JSONObject(tourPrefs.getString("MANUAL_PT", "{}"));
            JSONArray dynGroups = mainObj.optJSONArray("DynamicGroups");

            java.util.LinkedHashMap<String, List<TeamRow>> table = computeTable(mainObj, results, manualPT);
            if (dynGroups != null) {
                for (java.util.Map.Entry<String, List<TeamRow>> en : table.entrySet()) {
                    String gName = en.getKey();
                    List<TeamRow> rows = en.getValue();

                    pdfRows.add(new String[]{gName});
                    isGroupHeader.add(true);
                    for (TeamRow r : rows) {
                        double nrr = r.getNRR();
                        pdfRows.add(new String[]{
                            r.name, String.valueOf(r.played), String.valueOf(r.won),
                            String.valueOf(r.lost), String.valueOf(r.tied),
                            String.valueOf(r.nr), String.valueOf(r.pts),
                            String.format("%+.3f", nrr)
                        });
                        isGroupHeader.add(false);
                    }
                }
            }
        } catch (Exception e) { e.printStackTrace(); }

        // ── PDF drawing ───────────────────────────────────────────────────
        final int PAGE_W = 595, PAGE_H = 842;
        final int MARGIN = 32;
        final int TABLE_W = PAGE_W - MARGIN * 2;

        // Column widths (sum = TABLE_W = 531)
        final int[] COL_W = {160, 42, 42, 42, 42, 42, 44, 72};
        final String[] COL_HEADERS = {"TEAM", "M", "W", "L", "T", "N/R", "PTS", "NRR"};

        Paint p = new Paint(); p.setAntiAlias(true);

        int pageNum = 1;
        PdfDocument.Page page = null;
        Canvas c = null;
        float y = 0;

        // Helper to start a new page
        // We'll use a simple approach: start first page manually, then check space
        PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create();
        page = document.startPage(pageInfo);
        c = page.getCanvas();

        // ── Page header ───────────────────────────────────────────────────
        p.setColor(Color.parseColor("#1D4ED8"));
        c.drawRect(0, 0, PAGE_W, 70, p);
        p.setColor(Color.WHITE); p.setTextSize(20);
        p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(tournamentName, PAGE_W / 2f, 38, p);
        p.setTextSize(10); p.setColor(Color.parseColor("#BFDBFE"));
        p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
        c.drawText("POINT TABLE", PAGE_W / 2f, 58, p);

        y = 90;

        // ── Draw column header row ────────────────────────────────────────
        final float ROW_H = 22f;

        // Draw each group + its rows
        for (int ri = 0; ri < pdfRows.size(); ri++) {
            boolean isHeader = isGroupHeader.get(ri);
            String[] row = pdfRows.get(ri);

            // Check if we need a new page (leave 40px for footer)
            if (y + ROW_H + 40 > PAGE_H - 20) {
                // footer
                p.setColor(Color.parseColor("#90A4AE")); p.setTextSize(8);
                p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.ITALIC));
                p.setTextAlign(Paint.Align.CENTER);
                c.drawText("Generated by Cricket ScoreZ Pro", PAGE_W / 2f, PAGE_H - 10, p);
                document.finishPage(page);
                pageNum++;
                pageInfo = new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create();
                page = document.startPage(pageInfo);
                c = page.getCanvas();
                y = 20;
            }

            if (isHeader) {
                // Group name bar
                y += 8;
                p.setColor(Color.parseColor("#1E3A8A"));
                c.drawRect(MARGIN, y, MARGIN + TABLE_W, y + ROW_H + 4, p);
                p.setColor(Color.WHITE); p.setTextSize(11);
                p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                p.setTextAlign(Paint.Align.LEFT);
                c.drawText("  " + row[0], MARGIN + 6, y + ROW_H - 2, p);
                y += ROW_H + 4;

                // Column headers
                p.setColor(Color.parseColor("#EFF6FF"));
                c.drawRect(MARGIN, y, MARGIN + TABLE_W, y + ROW_H, p);
                float cx = MARGIN;
                for (int col = 0; col < COL_HEADERS.length; col++) {
                    p.setColor(Color.parseColor("#1D4ED8")); p.setTextSize(8);
                    p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                    p.setTextAlign(col == 0 ? Paint.Align.LEFT : Paint.Align.CENTER);
                    float textX = col == 0 ? cx + 4 : cx + COL_W[col] / 2f;
                    c.drawText(COL_HEADERS[col], textX, y + ROW_H - 6, p);
                    cx += COL_W[col];
                }
                y += ROW_H;
            } else {
                // Data row
                int rowIdx = 0;
                // Count how many data rows before this in current group
                for (int k = ri - 1; k >= 0 && !isGroupHeader.get(k); k--) rowIdx++;

                int bgColor = (rowIdx % 2 == 0) ? Color.WHITE : Color.parseColor("#F0FDF4");
                p.setColor(bgColor);
                c.drawRect(MARGIN, y, MARGIN + TABLE_W, y + ROW_H, p);

                // Border line
                p.setColor(Color.parseColor("#E2F0E2")); p.setStrokeWidth(0.5f);
                p.setStyle(Paint.Style.STROKE);
                c.drawRect(MARGIN, y, MARGIN + TABLE_W, y + ROW_H, p);
                p.setStyle(Paint.Style.FILL);

                float cx = MARGIN;
                for (int col = 0; col < row.length && col < COL_W.length; col++) {
                    String val = row[col];
                    if (col == 0) {
                        // Team name
                        p.setColor(Color.parseColor("#1E293B")); p.setTextSize(9);
                        p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                        p.setTextAlign(Paint.Align.LEFT);
                        c.drawText(val.length() > 20 ? val.substring(0, 19) + "…" : val, cx + 4, y + ROW_H - 6, p);
                    } else if (col == 6) {
                        // PTS — green highlight
                        p.setColor(Color.parseColor("#22C55E"));
                        float bx = cx + 3, bw = COL_W[col] - 6;
                        c.drawRoundRect(bx, y + 3, bx + bw, y + ROW_H - 3, 4, 4, p);
                        p.setColor(Color.WHITE); p.setTextSize(9);
                        p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                        p.setTextAlign(Paint.Align.CENTER);
                        c.drawText(val, cx + COL_W[col] / 2f, y + ROW_H - 6, p);
                    } else if (col == 7) {
                        // NRR — colored
                        double nrrVal = 0;
                        try { nrrVal = Double.parseDouble(val); } catch (Exception ignored) {}
                        p.setColor(nrrVal > 0 ? Color.parseColor("#1565C0")
                            : nrrVal < 0 ? Color.parseColor("#B91C1C") : Color.parseColor("#6B7280"));
                        p.setTextSize(8); p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
                        p.setTextAlign(Paint.Align.CENTER);
                        c.drawText(val, cx + COL_W[col] / 2f, y + ROW_H - 6, p);
                    } else {
                        p.setColor(Color.parseColor("#374151")); p.setTextSize(9);
                        p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
                        p.setTextAlign(Paint.Align.CENTER);
                        c.drawText(val, cx + COL_W[col] / 2f, y + ROW_H - 6, p);
                    }
                    cx += COL_W[col];
                }
                y += ROW_H;
            }
        }

        // Footer on last page
        p.setColor(Color.parseColor("#90A4AE")); p.setTextSize(8);
        p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.ITALIC));
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText("Generated by Cricket ScoreZ Pro", PAGE_W / 2f, PAGE_H - 10, p);
        document.finishPage(page);

        // ── Save & notify ─────────────────────────────────────────────────
        String safeName = tournamentName.replaceAll("\\s+", "_");
        String fileName = safeName + "_PointTable_" + System.currentTimeMillis() + ".pdf";
        PdfManager.saveAndOpenPdf(this, document, fileName, "Point Table Downloaded \u2705");
    }

    // ─────────────────────────────────────────────────────────────────────
    // ICC-নিয়মে পয়েন্ট টেবিল হিসাব
    //  • জয় = WIN_POINTS (ডিফল্ট ২), টাই / নো-রেজাল্ট = TIE_POINTS (ডিফল্ট ১), হার = ০
    //  • বিজয়ী ঠিক হয় ফলাফল-লেখা ("X won by …", "tied", "no result") থেকে; না থাকলে রান তুলনা
    //  • NRR = (মোট রান ÷ মোট খেলা ওভার) − (মোট দেওয়া রান ÷ মোট করা ওভার)
    //    – অল-আউট হলে পুরো কোটার ওভার ধরা হয়
    //    – চেজ করে আগে জিতলে আসল খেলা ওভার (বল÷৬) ধরা হয়
    //    – নো-রেজাল্ট ম্যাচ NRR-এ গোনা হয় না
    //  • ক্রম: পয়েন্ট → জয় → NRR
    // ─────────────────────────────────────────────────────────────────────
    private java.util.LinkedHashMap<String, List<TeamRow>> computeTable(
            JSONObject mainObj, JSONObject results, JSONObject manualPT) throws Exception {
        return computeTable(this, mainObj, results, manualPT);
    }

    /** ICC টেবিল — Point Table, PDF ও Knockout যোগ্যতা (KnockoutEngine) সবাই এটাই ব্যবহার করে। */
    static java.util.LinkedHashMap<String, List<TeamRow>> computeTable(android.content.Context ctx,
            JSONObject mainObj, JSONObject results, JSONObject manualPT) throws Exception {
        SharedPreferences tourPrefs = ctx.getSharedPreferences("TournamentData", android.content.Context.MODE_PRIVATE);
        java.util.LinkedHashMap<String, List<TeamRow>> out = new java.util.LinkedHashMap<>();
        JSONArray dynGroups = mainObj.optJSONArray("DynamicGroups");
        if (dynGroups == null) return out;

        int winPts = 2, tiePts = 1;
        try { winPts = Integer.parseInt(tourPrefs.getString("WIN_POINTS", "2").trim()); } catch (Exception ignored) {}
        try { tiePts = Integer.parseInt(tourPrefs.getString("TIE_POINTS", "1").trim()); } catch (Exception ignored) {}
        double quota = getOversValue(tourPrefs.getString("TOTAL_OVERS", "20"));
        int maxWkts = Math.max(1, MatchRules.players(ctx) - 1);

        JSONArray groupMatches = mainObj.optJSONArray("MatchesGroup");
        List<String> allTeams = getAllTeams(mainObj);

        for (int g = 0; g < dynGroups.length(); g++) {
            JSONObject grpObj = dynGroups.getJSONObject(g);
            String gName = grpObj.optString("name", "Group " + (char) ('A' + g));
            JSONArray tArr = grpObj.getJSONArray("teams");
            List<TeamRow> rows = new ArrayList<>();
            for (int t = 0; t < tArr.length(); t++) rows.add(new TeamRow(tArr.getString(t)));

            if (groupMatches != null) {
                for (int i = 0; i < groupMatches.length(); i++) {
                    String mid = "GroupMatch_" + i;
                    JSONObject res = results.optJSONObject(mid);
                    if (res == null) continue;
                    JSONObject fx = groupMatches.getJSONObject(i);
                    String t1 = fx.optString("team1", ""), t2 = fx.optString("team2", "");
                    int i1 = fx.optInt("team1_idx", 0), i2 = fx.optInt("team2_idx", 0);
                    if ((t1.isEmpty() || findRow(rows, t1) == null) && i1 > 0 && i1 < allTeams.size()) t1 = allTeams.get(i1);
                    if ((t2.isEmpty() || findRow(rows, t2) == null) && i2 > 0 && i2 < allTeams.size()) t2 = allTeams.get(i2);
                    TeamRow r1 = findRow(rows, t1), r2 = findRow(rows, t2);
                    if (r1 == null || r2 == null || r1 == r2) continue;
                    if (!TourResults.belongsTo(res, t1, t2)) continue;   // অন্য (পুরোনো) ফিক্সচারের ফলাফল

                    String s1 = res.optString("s1", "").trim(), s2 = res.optString("s2", "").trim();
                    String txt = res.optString("txt", "").trim();
                    int runs1 = getRuns(s1), runs2 = getRuns(s2);
                    int w1 = getWkts(s1), w2 = getWkts(s2);

                    int outcome = outcome(txt, t1, t2, s1, s2, runs1, runs2); // 1, 2, 0 = tie, -1 = NR, -2 = not decided
                    if (outcome == -2) continue;

                    r1.played++; r2.played++;
                    if (outcome == 1)      { r1.won++;  r2.lost++; r1.pts += winPts; }
                    else if (outcome == 2) { r2.won++;  r1.lost++; r2.pts += winPts; }
                    else if (outcome == 0) { r1.tied++; r2.tied++; r1.pts += tiePts; r2.pts += tiePts; }
                    else                   { r1.nr++;   r2.nr++;   r1.pts += tiePts; r2.pts += tiePts; continue; }

                    double ov1 = inningsOvers(res, "overs1", s1, w1, maxWkts, quota);
                    double ov2 = inningsOvers(res, "overs2", s2, w2, maxWkts, quota);
                    if (ov1 <= 0 || ov2 <= 0) continue;
                    r1.runsFor += runs1; r1.oversFor += ov1; r1.runsAgainst += runs2; r1.oversAgainst += ov2;
                    r2.runsFor += runs2; r2.oversFor += ov2; r2.runsAgainst += runs1; r2.oversAgainst += ov1;
                }
            }

            for (TeamRow r : rows) {
                String key = gName + "__" + r.name;
                if (manualPT.has(key)) {
                    JSONObject m = manualPT.getJSONObject(key);
                    r.played = m.optInt("played", r.played); r.won = m.optInt("won", r.won);
                    r.lost = m.optInt("lost", r.lost); r.tied = m.optInt("tied", r.tied);
                    r.nr = m.optInt("nr", r.nr); r.pts = m.optInt("pts", r.pts);
                    r.nrrManual = m.optDouble("nrr", Double.MAX_VALUE);
                }
            }
            Collections.sort(rows);
            out.put(gName, rows);
        }
        return out;
    }

    /** 1 = team1 জিতেছে, 2 = team2, 0 = টাই, -1 = নো-রেজাল্ট, -2 = ফলাফল এখনও নেই */
    private static int outcome(String txt, String t1, String t2, String s1, String s2, int runs1, int runs2) {
        String low = txt.toLowerCase(java.util.Locale.ROOT);
        if (low.contains("no result") || low.contains("abandon") || low.contains("washed")
                || low.matches(".*\\bn/?r\\b.*") || low.contains("cancel")) return -1;
        boolean superOver = low.contains("super over");
        if (low.contains("won") || low.contains("win") || low.contains("beat")) {
            String a = t1.toLowerCase(java.util.Locale.ROOT), b = t2.toLowerCase(java.util.Locale.ROOT);
            int pa = a.isEmpty() ? -1 : low.indexOf(a), pb = b.isEmpty() ? -1 : low.indexOf(b);
            // দুটো নামই থাকলে (যেমন "A beat B") — যে নাম আগে আসে সে বিজয়ী; একটা নাম অন্যটার অংশ হলে লম্বাটা আগে ধরা
            if (pa >= 0 && pb >= 0) {
                if (a.contains(b) && pa == pb) return 1;
                if (b.contains(a) && pa == pb) return 2;
                return pa < pb ? 1 : 2;
            }
            if (pa >= 0) return 1;
            if (pb >= 0) return 2;
        }
        if (!superOver && (low.contains("tie") || low.contains("draw"))) return 0;
        if (s1.isEmpty() && s2.isEmpty()) return -2;
        if (runs1 > runs2) return 1;
        if (runs2 > runs1) return 2;
        return 0;
    }

    /** ইনিংসের ওভার (আসল দশমিক = বল÷৬)। অল-আউট হলে পুরো কোটা। */
    private static double inningsOvers(JSONObject res, String key, String score, int wkts, int maxWkts, double quota) {
        if (wkts >= maxWkts || score.toLowerCase(java.util.Locale.ROOT).contains("all out")) return quota;
        if (res.has(key)) {
            double v = res.optDouble(key, -1);
            if (v > 0) return Math.min(v, quota);
        }
        // হাতে লেখা স্কোর, যেমন "145/6 (18.3)" — ক্রিকেট নোটেশন থেকে বল÷৬
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\((\\d+)(?:\\.(\\d))?").matcher(score);
        if (m.find()) {
            int o = Integer.parseInt(m.group(1));
            int b = m.group(2) == null ? 0 : Math.min(5, Integer.parseInt(m.group(2)));
            double v = o + b / 6.0;
            if (v > 0) return Math.min(v, quota);
        }
        return quota;
    }

    private static int getWkts(String s) {
        try {
            String[] p = s.split("/");
            if (p.length < 2) return 0;
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("^\\s*(\\d+)").matcher(p[1]);
            return m.find() ? Integer.parseInt(m.group(1)) : 0;
        } catch (Exception e) { return 0; }
    }

    private static int getRuns(String s) {
        try {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+)").matcher(s);
            return m.find() ? Integer.parseInt(m.group(1)) : 0;
        } catch (Exception e) { return 0; }
    }
    private static double getOversValue(String s) {
        try { return Double.parseDouble(s); } catch (Exception e) { return 20.0; }
    }
    private static List<String> getAllTeams(JSONObject mainObj) throws Exception {
        List<String> t = new ArrayList<>(); t.add("Select Team");
        if (mainObj.has("DynamicGroups")) {
            JSONArray g = mainObj.getJSONArray("DynamicGroups");
            for (int i = 0; i < g.length(); i++) {
                JSONArray ta = g.getJSONObject(i).getJSONArray("teams");
                for (int j = 0; j < ta.length(); j++) t.add(ta.getString(j));
            }
        }
        return t;
    }
    private static TeamRow findRow(List<TeamRow> rows, String name) {
        for (TeamRow r : rows) if (r.name.equals(name)) return r;
        return null;
    }
    private int dp(int val) { return Math.round(val * getResources().getDisplayMetrics().density); }

    static class TeamRow implements Comparable<TeamRow> {
        String name; int played = 0, won = 0, lost = 0, tied = 0, nr = 0, pts = 0;
        double runsFor = 0, runsAgainst = 0, oversFor = 0, oversAgainst = 0;
        double nrrManual = Double.MAX_VALUE; // MAX_VALUE = not manually set
        TeamRow(String n) { name = n; }
        double getNRR() {
            if (nrrManual != Double.MAX_VALUE) return nrrManual;
            return (oversFor > 0 && oversAgainst > 0) ? (runsFor / oversFor) - (runsAgainst / oversAgainst) : 0;
        }
        @Override public int compareTo(TeamRow o) {
            if (o.pts != pts) return o.pts - pts;
            if (o.won != won) return o.won - won;
            int c = Double.compare(o.getNRR(), getNRR());
            return c != 0 ? c : name.compareToIgnoreCase(o.name);
        }
    }
}
