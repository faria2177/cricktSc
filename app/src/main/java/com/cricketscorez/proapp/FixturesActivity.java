package com.cricketscorez.proapp;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import android.util.Log;
import com.cricketscorez.proapp.api.ApiClient;
import com.cricketscorez.proapp.api.ApiInterface;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;


public class FixturesActivity extends Activity {

    ImageView btnBack;

    // ✅ FIX: btnAutoGenerate — XML এ LinearLayout, তাই এখানেও LinearLayout
    Button btnView, btnSave, btnAddGroup;
    LinearLayout btnAutoGenerate, btnManualFixtures;

    LinearLayout containerGroups, containerGroupMatches, containerQFMatches,
                 containerSFMatches, containerFinalMatch;

    List<String[]> groupList   = new ArrayList<>();
    List<int[]>    groupMatches = new ArrayList<>();
    List<int[]>    qfMatches    = new ArrayList<>();
    List<int[]>    sfMatches    = new ArrayList<>();
    List<int[]>    finalMatch   = new ArrayList<>();

    List<String>   allTeams = new ArrayList<>();
    SharedPreferences prefs;
    String tournamentName = "Tournament";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fixtures);

        btnBack              = findViewById(R.id.btnBack);
        btnView              = findViewById(R.id.btnView);
        btnSave              = findViewById(R.id.btnSave);
        btnAutoGenerate      = findViewById(R.id.btnAutoGenerate);
        btnManualFixtures    = findViewById(R.id.btnManualFixtures);
        btnAddGroup          = findViewById(R.id.btnAddGroup);
        containerGroups      = findViewById(R.id.containerGroups);
        containerGroupMatches= findViewById(R.id.containerGroupMatches);
        containerQFMatches   = findViewById(R.id.containerQFMatches);
        containerSFMatches   = findViewById(R.id.containerSFMatches);
        containerFinalMatch  = findViewById(R.id.containerFinalMatch);

        prefs = getSharedPreferences("TournamentData", MODE_PRIVATE);
        tournamentName = prefs.getString("TOURNAMENT_NAME", "Tournament");

        btnBack.setOnClickListener(v -> finish());
        UiIcons.setInline(btnAddGroup, R.drawable.ic_ui_plus, Color.parseColor("#2563EB"), 18, "New group");
        UiIcons.setInline(btnSave, R.drawable.ic_ui_upload, Color.WHITE, 15, "Sync");
        TextView tvSub = findViewById(R.id.tvFixturesSubtitle);
        if (tvSub != null && tournamentName != null && !tournamentName.trim().isEmpty()) tvSub.setText(tournamentName);
        btnView.setOnClickListener(v -> startActivity(new Intent(this, ViewFixturesActivity.class)));
        btnSave.setOnClickListener(v -> saveFixtures());
        btnAddGroup.setOnClickListener(v -> showAddGroupDialog());
        btnAutoGenerate.setOnClickListener(v -> showAIGenerateDialog());
        btnManualFixtures.setOnClickListener(v -> showManualFixturesDialog());

        loadExistingData();
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 🤖 AI AUTO-GENERATE DIALOG
    // ═══════════════════════════════════════════════════════════════════════
    // ═══════════════════════════════════════════════════════════════════════
    // 🤖 AI FIXTURE GENERATOR — শুধু কাজ করে এমন অপশন: ফরম্যাট, গ্রুপ, লেগ, ড্র, সময়সূচি
    // ═══════════════════════════════════════════════════════════════════════
    private static class GenOptions {
        int format;              // 0 RR, 1 KO, 2 Group+KO, 3 Super League
        int legs;                // 0 single, 1 home & away
        boolean useMyGroups;     // Group+KO: নিজের গ্রুপ রাখা
        boolean shuffle;         // ড্র এলোমেলো
        boolean schedule;        // তারিখ/সময় বসানো
        java.util.Calendar start = java.util.Calendar.getInstance();
        int perDay = 4, gapDays = 0, firstMinute = 9 * 60, slotMinutes = 120;
    }

    private int countGroups() {
        try {
            JSONArray dg = new JSONObject(prefs.getString("ALL_DATA", "{}")).optJSONArray("DynamicGroups");
            int n = 0;
            if (dg != null) for (int g = 0; g < dg.length(); g++) {
                JSONArray t = dg.getJSONObject(g).optJSONArray("teams");
                if (t != null && t.length() > 0) n++;
            }
            return n;
        } catch (Exception e) { return 0; }
    }

    private int resultCount() {
        try {
            JSONObject r = new JSONObject(getSharedPreferences("TournamentResult", MODE_PRIVATE).getString("RESULT_DATA", "{}"));
            int n = 0;
            java.util.Iterator<String> it = r.keys();
            while (it.hasNext()) if (KnockoutEngine.played(r.optJSONObject(it.next()))) n++;
            return n;
        } catch (Exception e) { return 0; }
    }

    private void showAIGenerateDialog() {
        final List<String> teams = collectAllTeams();
        if (teams.size() < 2) {
            Toast.makeText(this, "Please add at least 2 teams in groups first!", Toast.LENGTH_LONG).show();
            return;
        }
        final int n = teams.size();
        final int myGroups = countGroups();
        final GenOptions o = new GenOptions();
        o.format = getDefaultFormatIndex(n);
        o.useMyGroups = myGroups >= 2;
        o.shuffle = false;

        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(mfRound(Color.parseColor("#F8FAFC"), 22, 0));

        // header
        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable hb = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#1E3A8A"), Color.parseColor("#2563EB")});
        hb.setCornerRadii(new float[]{dp(22), dp(22), dp(22), dp(22), 0, 0, 0, 0});
        hdr.setBackground(hb);
        hdr.setPadding(dp(18), dp(18), dp(18), dp(18));
        View badge = UiIcons.badge(this, R.drawable.ic_ui_sparkles, Color.WHITE, 46, 24, 14);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dp(46), dp(46));
        bl.setMarginEnd(dp(14));
        hdr.addView(badge, bl);
        LinearLayout hc = new LinearLayout(this);
        hc.setOrientation(LinearLayout.VERTICAL);
        TextView ht = new TextView(this);
        ht.setText("AI Fixture Generator");
        ht.setTextSize(18.5f);
        ht.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        ht.setTextColor(Color.WHITE);
        hc.addView(ht);
        TextView hs = new TextView(this);
        hs.setText(n + " teams" + (myGroups > 0 ? " · " + myGroups + (myGroups == 1 ? " group" : " groups") : "") + " · balanced schedule");
        hs.setTextSize(12.5f);
        hs.setTextColor(Color.parseColor("#BFDBFE"));
        hc.addView(hs);
        hdr.addView(hc, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(hdr);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(6), dp(16), dp(6));

        // recommendation
        TextView rec = new TextView(this);
        UiIcons.setInline(rec, R.drawable.ic_ui_bulb, Color.parseColor("#B45309"), 15,
                "Recommended for " + n + " teams: " + getAIRecommendedFormat(n));
        rec.setTextSize(12.5f);
        rec.setTypeface(null, Typeface.BOLD);
        rec.setTextColor(Color.parseColor("#92400E"));
        rec.setBackground(mfRound(Color.parseColor("#FFFBEB"), 12, Color.parseColor("#FDE68A")));
        rec.setPadding(dp(12), dp(10), dp(12), dp(10));
        body.addView(rec, lpTop(14));

        // format cards
        body.addView(fieldLabel("FORMAT"), lpTop(18));
        final String[] fNames = {"Round Robin", "Knockout", "Groups + Knockouts", "Super League"};
        final int[] fIcons = {R.drawable.ic_ui_activity, R.drawable.ic_ui_bolt, R.drawable.ic_ui_users, R.drawable.ic_ui_trophy};
        final LinearLayout[] fCards = new LinearLayout[4];
        final TextView summary = new TextView(this);
        final LinearLayout groupsBlock = new LinearLayout(this);
        final Runnable[] update = new Runnable[1];
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            LinearLayout c = new LinearLayout(this);
            c.setOrientation(LinearLayout.HORIZONTAL);
            c.setGravity(Gravity.CENTER_VERTICAL);
            c.setPadding(dp(12), dp(12), dp(12), dp(12));
            View ib = UiIcons.badge(this, fIcons[i], Color.parseColor("#2563EB"), 38, 19, 11);
            ib.setTag("badge");
            LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(dp(38), dp(38));
            il.setMarginEnd(dp(12));
            c.addView(ib, il);
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            TextView t = new TextView(this);
            t.setText(fNames[i] + (i == getDefaultFormatIndex(n) ? "  ·  Recommended" : ""));
            t.setTextSize(14.5f);
            t.setTypeface(null, Typeface.BOLD);
            t.setTextColor(Color.parseColor("#0F172A"));
            col.addView(t);
            TextView d = new TextView(this);
            d.setText(getFormatDesc(i, n));
            d.setTextSize(12);
            d.setTextColor(Color.parseColor("#64748B"));
            col.addView(d);
            c.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            ImageView ck = new ImageView(this);
            ck.setImageResource(R.drawable.ic_ui_check_circle);
            ck.setTag("check");
            c.addView(ck, new LinearLayout.LayoutParams(dp(20), dp(20)));
            c.setOnClickListener(v -> { o.format = idx; update[0].run(); });
            fCards[i] = c;
            body.addView(c, lpTop(i == 0 ? 8 : 8));
        }

        // groups (Group + KO)
        groupsBlock.setOrientation(LinearLayout.VERTICAL);
        groupsBlock.addView(fieldLabel("GROUPS"), lpTop(18));
        final TextView gMine = chipOption(myGroups >= 2 ? "Use my " + myGroups + " groups" : "Use my groups");
        final TextView gAuto = chipOption("Auto-balance (4 per group)");
        LinearLayout gRow = twoCol(gMine, gAuto);
        groupsBlock.addView(gRow, lpTop(8));
        gMine.setOnClickListener(v -> {
            if (myGroups < 1) { Toast.makeText(this, "Create groups first", Toast.LENGTH_SHORT).show(); return; }
            o.useMyGroups = true; update[0].run();
        });
        gAuto.setOnClickListener(v -> { o.useMyGroups = false; update[0].run(); });
        body.addView(groupsBlock);

        // legs + draw
        body.addView(fieldLabel("MATCHES PER PAIR"), lpTop(18));
        final TextView lSingle = chipOption("Single (play once)");
        final TextView lDouble = chipOption("Home & Away (twice)");
        body.addView(twoCol(lSingle, lDouble), lpTop(8));
        lSingle.setOnClickListener(v -> { o.legs = 0; update[0].run(); });
        lDouble.setOnClickListener(v -> { o.legs = 1; update[0].run(); });

        body.addView(fieldLabel("DRAW"), lpTop(18));
        final TextView dKeep = chipOption("Keep team order");
        final TextView dRand = chipOption("Random draw");
        body.addView(twoCol(dKeep, dRand), lpTop(8));
        dKeep.setOnClickListener(v -> { o.shuffle = false; update[0].run(); });
        dRand.setOnClickListener(v -> { o.shuffle = true; update[0].run(); });

        // schedule
        body.addView(fieldLabel("SCHEDULE"), lpTop(18));
        LinearLayout sch = new LinearLayout(this);
        sch.setOrientation(LinearLayout.VERTICAL);
        sch.setBackground(mfRound(Color.WHITE, 14, Color.parseColor("#E2E8F0")));
        sch.setPadding(dp(14), dp(10), dp(14), dp(12));
        final android.widget.Switch swSch = new android.widget.Switch(this);
        swSch.setText("Add dates & times to matches");
        swSch.setTextSize(14);
        swSch.setTextColor(Color.parseColor("#0F172A"));
        sch.addView(swSch, lpTop(0));
        final LinearLayout schOpts = new LinearLayout(this);
        schOpts.setOrientation(LinearLayout.VERTICAL);
        final TextView startChip = chipOption("");
        final TextView timeChip = chipOption("");
        schOpts.addView(twoCol(startChip, timeChip), lpTop(10));
        final TextView perDayTv = new TextView(this);
        final TextView gapTv = new TextView(this);
        final TextView slotTv = new TextView(this);
        schOpts.addView(stepper(perDayTv, () -> { if (o.perDay > 1) o.perDay--; update[0].run(); }, () -> { if (o.perDay < 8) o.perDay++; update[0].run(); }), lpTop(10));
        schOpts.addView(stepper(gapTv, () -> { if (o.gapDays > 0) o.gapDays--; update[0].run(); }, () -> { if (o.gapDays < 14) o.gapDays++; update[0].run(); }), lpTop(8));
        schOpts.addView(stepper(slotTv, () -> { if (o.slotMinutes > 30) o.slotMinutes -= 15; update[0].run(); }, () -> { if (o.slotMinutes < 480) o.slotMinutes += 15; update[0].run(); }), lpTop(8));
        sch.addView(schOpts);
        body.addView(sch, lpTop(8));
        swSch.setOnCheckedChangeListener((b, on) -> { o.schedule = on; update[0].run(); });
        startChip.setOnClickListener(v -> new android.app.DatePickerDialog(this, (dv, y, m, dd) -> {
            o.start.set(y, m, dd); update[0].run();
        }, o.start.get(java.util.Calendar.YEAR), o.start.get(java.util.Calendar.MONTH), o.start.get(java.util.Calendar.DAY_OF_MONTH)).show());
        timeChip.setOnClickListener(v -> new android.app.TimePickerDialog(this, (tv, hh, mm) -> {
            o.firstMinute = hh * 60 + mm; update[0].run();
        }, o.firstMinute / 60, o.firstMinute % 60, false).show());

        // summary + warning
        summary.setTextSize(13);
        summary.setTypeface(null, Typeface.BOLD);
        summary.setTextColor(Color.parseColor("#1E3A8A"));
        summary.setBackground(mfRound(Color.parseColor("#EFF6FF"), 12, Color.parseColor("#BFDBFE")));
        summary.setPadding(dp(12), dp(10), dp(12), dp(10));
        body.addView(summary, lpTop(18));
        final int results = resultCount();
        if (results > 0) {
            TextView warn = new TextView(this);
            UiIcons.setInline(warn, R.drawable.ic_ui_alert, Color.parseColor("#B91C1C"), 14,
                    "Replaces current fixtures and clears " + results + (results == 1 ? " saved result" : " saved results"));
            warn.setTextSize(12.5f);
            warn.setTextColor(Color.parseColor("#B91C1C"));
            warn.setBackground(mfRound(Color.parseColor("#FEF2F2"), 12, Color.parseColor("#FECACA")));
            warn.setPadding(dp(12), dp(9), dp(12), dp(9));
            body.addView(warn, lpTop(8));
        }

        ScrollView sv = new ScrollView(this);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setPadding(dp(16), dp(12), dp(16), dp(16));
        TextView cancel = new TextView(this);
        cancel.setText("Cancel");
        cancel.setGravity(Gravity.CENTER);
        cancel.setTextSize(14.5f);
        cancel.setTypeface(null, Typeface.BOLD);
        cancel.setTextColor(Color.parseColor("#334155"));
        cancel.setBackground(mfRound(Color.parseColor("#E2E8F0"), 14, 0));
        LinearLayout.LayoutParams c1 = new LinearLayout.LayoutParams(0, dp(50), 1f);
        c1.setMarginEnd(dp(10));
        btnRow.addView(cancel, c1);
        TextView gen = new TextView(this);
        gen.setGravity(Gravity.CENTER);
        gen.setTextSize(14.5f);
        gen.setTypeface(null, Typeface.BOLD);
        gen.setTextColor(Color.WHITE);
        gen.setBackground(mfRound(Color.parseColor("#2563EB"), 14, 0));
        UiIcons.setInline(gen, R.drawable.ic_ui_sparkles, Color.WHITE, 16, "Generate fixtures");
        btnRow.addView(gen, new LinearLayout.LayoutParams(0, dp(50), 1.7f));
        root.addView(btnRow);

        cancel.setOnClickListener(v -> dialog.dismiss());
        gen.setOnClickListener(v -> {
            dialog.dismiss();
            runAIGenerate(new ArrayList<>(teams), o);
        });

        update[0] = () -> {
            for (int i = 0; i < 4; i++) {
                boolean on = i == o.format;
                fCards[i].setBackground(mfRound(on ? Color.parseColor("#EFF6FF") : Color.WHITE, 14,
                        on ? Color.parseColor("#2563EB") : Color.parseColor("#E2E8F0")));
                ((ImageView) fCards[i].findViewWithTag("check")).setColorFilter(on ? Color.parseColor("#2563EB") : Color.parseColor("#E2E8F0"));
            }
            groupsBlock.setVisibility(o.format == 2 ? View.VISIBLE : View.GONE);
            selectChip(gMine, o.useMyGroups);
            selectChip(gAuto, !o.useMyGroups);
            selectChip(lSingle, o.legs == 0);
            selectChip(lDouble, o.legs == 1);
            selectChip(dKeep, !o.shuffle);
            selectChip(dRand, o.shuffle);
            schOpts.setVisibility(o.schedule ? View.VISIBLE : View.GONE);
            startChip.setText(new java.text.SimpleDateFormat("EEE, dd MMM yyyy", java.util.Locale.US).format(o.start.getTime()));
            UiIcons.setStart(startChip, R.drawable.ic_ui_calendar, Color.parseColor("#2563EB"), 13, 5);
            timeChip.setText(fmtTime(o.firstMinute));
            UiIcons.setStart(timeChip, R.drawable.ic_ui_clock, Color.parseColor("#2563EB"), 13, 5);
            perDayTv.setText(o.perDay + (o.perDay == 1 ? " match per day" : " matches per day"));
            gapTv.setText(o.gapDays == 0 ? "Every day (no rest day)" : o.gapDays + (o.gapDays == 1 ? " rest day" : " rest days") + " between match days");
            slotTv.setText("Each match slot: " + (o.slotMinutes / 60 > 0 ? o.slotMinutes / 60 + "h " : "") + (o.slotMinutes % 60 > 0 ? o.slotMinutes % 60 + "m" : "").trim());
            int[] est = estimate(n, o, myGroups);
            summary.setText(est[0] + " matches · " + (est[1] > 0 ? est[1] + " group-stage + " + (est[0] - est[1]) + " knockout" : "league")
                    + (o.schedule ? " · " + (int) Math.ceil(est[0] / (double) o.perDay) + " match days" : ""));
            UiIcons.setStart(summary, R.drawable.ic_ui_bar_chart, Color.parseColor("#1E3A8A"), 14, 6);
        };
        update[0].run();

        dialog.setContentView(root);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.94f),
                    (int) (getResources().getDisplayMetrics().heightPixels * 0.88f));
        }
        dialog.show();
    }

    private static String fmtTime(int minutes) {
        int h = (minutes / 60) % 24, m = minutes % 60;
        return String.format(java.util.Locale.US, "%02d:%02d %s", h % 12 == 0 ? 12 : h % 12, m, h < 12 ? "AM" : "PM");
    }

    /** {মোট ম্যাচ, গ্রুপ-পর্বের ম্যাচ} */
    private int[] estimate(int n, GenOptions o, int myGroups) {
        int mult = o.legs == 1 ? 2 : 1;
        switch (o.format) {
            case 0: return new int[]{n * (n - 1) / 2 * mult, 0};
            case 1: return new int[]{Math.max(1, n - 1), 0};
            case 2: {
                List<Integer> sizes = new ArrayList<>();
                if (o.useMyGroups && myGroups >= 1) {
                    try {
                        JSONArray dg = new JSONObject(prefs.getString("ALL_DATA", "{}")).optJSONArray("DynamicGroups");
                        for (int g = 0; g < dg.length(); g++) {
                            JSONArray t = dg.getJSONObject(g).optJSONArray("teams");
                            if (t != null && t.length() > 0) sizes.add(t.length());
                        }
                    } catch (Exception ignored) {}
                } else {
                    int groups = Math.max(1, n / 4);
                    for (int i = 0; i < groups; i++) sizes.add(n / groups + (i < n % groups ? 1 : 0));
                }
                int gm = 0;
                for (int sz : sizes) gm += sz * (sz - 1) / 2 * mult;
                int q = sizes.size() * 2;
                int ko = q <= 2 ? 1 : q <= 4 ? 3 : 7;
                return new int[]{gm + ko, gm};
            }
            default: return new int[]{n * (n - 1) / 2 + 3, n * (n - 1) / 2};
        }
    }

    private TextView chipOption(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(13);
        t.setTypeface(null, Typeface.BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(10), dp(11), dp(10), dp(11));
        t.setSingleLine(false);
        return t;
    }

    private void selectChip(TextView t, boolean on) {
        t.setBackground(mfRound(on ? Color.parseColor("#EFF6FF") : Color.WHITE, 12,
                on ? Color.parseColor("#2563EB") : Color.parseColor("#E2E8F0")));
        t.setTextColor(on ? Color.parseColor("#1D4ED8") : Color.parseColor("#475569"));
    }

    private LinearLayout twoCol(View a, View b) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        l1.setMarginEnd(dp(8));
        r.addView(a, l1);
        r.addView(b, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return r;
    }

    private LinearLayout stepper(TextView label, Runnable minus, Runnable plus) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        label.setTextSize(13.5f);
        label.setTextColor(Color.parseColor("#334155"));
        r.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        for (int k = 0; k < 2; k++) {
            TextView b = new TextView(this);
            b.setGravity(Gravity.CENTER);
            b.setBackground(mfRound(Color.parseColor("#F1F5F9"), 10, 0));
            UiIcons.setInline(b, k == 0 ? R.drawable.ic_ui_minus : R.drawable.ic_ui_plus, Color.parseColor("#1D4ED8"), 15, "");
            final Runnable act = k == 0 ? minus : plus;
            b.setOnClickListener(v -> act.run());
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dp(36), dp(34));
            bl.setMarginStart(dp(6));
            r.addView(b, bl);
        }
        return r;
    }

    /** সার্কেল পদ্ধতিতে রাউন্ড-রবিন: প্রতিটি রাউন্ডে প্রতিটি দল একবার — পরপর একই দলের খেলা কম। */
    private static List<String[]> circlePairs(List<String> teams, int legs) {
        List<String> t = new ArrayList<>(teams);
        if (t.size() % 2 == 1) t.add(null);
        int n = t.size();
        List<String[]> out = new ArrayList<>();
        List<String[]> second = new ArrayList<>();
        for (int r = 0; r < n - 1; r++) {
            for (int i = 0; i < n / 2; i++) {
                String a = t.get(i), b = t.get(n - 1 - i);
                if (a == null || b == null) continue;
                String[] p = (r % 2 == 0) ? new String[]{a, b} : new String[]{b, a};
                out.add(p);
                if (legs == 1) second.add(new String[]{p[1], p[0]});
            }
            t.add(1, t.remove(n - 1));   // প্রথমটা স্থির, বাকিরা ঘোরে
        }
        out.addAll(second);
        return out;
    }

    private JSONObject fx(String a, String b) throws Exception {
        JSONObject m = new JSONObject();
        m.put("team1_idx", a == null ? 0 : Math.max(0, allTeams.indexOf(a)));
        m.put("team2_idx", b == null ? 0 : Math.max(0, allTeams.indexOf(b)));
        m.put("date", "TBD");
        return m;
    }

    private void runAIGenerate(List<String> teams, GenOptions o) {
        try {
            SharedPreferences prefs = getSharedPreferences("TournamentData", MODE_PRIVATE);
            JSONObject mainObj = new JSONObject(prefs.getString("ALL_DATA", "{}"));
            List<String> before = canonicalTeams(mainObj);

            allTeams.clear();
            allTeams.add("Select Team");
            allTeams.addAll(teams);
            if (o.shuffle) Collections.shuffle(teams);

            JSONArray grp = new JSONArray(), qf = new JSONArray(), sf = new JSONArray(), fin = new JSONArray();
            int n = teams.size();
            int format = o.format;
            if (format == 1 && n > 8) {
                Toast.makeText(this, "Knockout supports up to 8 teams — using Groups + Knockouts", Toast.LENGTH_LONG).show();
                format = 2;
            }

            if (format == 0) {
                for (String[] p : circlePairs(teams, o.legs)) grp.put(fx(p[0], p[1]));
            } else if (format == 1) {
                if (n == 2) fin.put(fx(teams.get(0), teams.get(1)));
                else if (n <= 4) {
                    sf.put(fx(teams.get(0), teams.get(1)));
                    if (n == 4) sf.put(fx(teams.get(2), teams.get(3)));
                    fin.put(n == 3 ? fx(null, teams.get(2)) : fx(null, null));
                } else {
                    int q = n - 4, pos = 0;
                    for (int i = 0; i < q; i++) { qf.put(fx(teams.get(pos), teams.get(pos + 1))); pos += 2; }
                    String[] slots = new String[4];
                    List<String> byes = teams.subList(pos, n);
                    for (int i = 0; i < byes.size() && i < 4; i++) slots[i] = byes.get(i);
                    sf.put(fx(slots[0], slots[2]));
                    sf.put(fx(slots[1], slots[3]));
                    fin.put(fx(null, null));
                }
            } else if (format == 2) {
                // গ্রুপ ঠিক করা
                List<List<String>> groups = new ArrayList<>();
                List<String> gNames = new ArrayList<>();
                JSONArray dg = mainObj.optJSONArray("DynamicGroups");
                if (o.useMyGroups && dg != null && dg.length() > 0) {
                    for (int g = 0; g < dg.length(); g++) {
                        JSONArray t = dg.getJSONObject(g).optJSONArray("teams");
                        List<String> l = new ArrayList<>();
                        if (t != null) for (int i = 0; i < t.length(); i++) l.add(t.getString(i));
                        if (o.shuffle) Collections.shuffle(l);
                        if (!l.isEmpty()) { groups.add(l); gNames.add(dg.getJSONObject(g).optString("name", "Group " + (char) ('A' + g))); }
                    }
                } else {
                    int ng = Math.max(1, n / 4);
                    for (int g = 0; g < ng; g++) { groups.add(new ArrayList<>()); gNames.add("Group " + (char) ('A' + g)); }
                    for (int i = 0; i < n; i++) {   // snake: সমান শক্তির ভাগ
                        int gi = (i / ng % 2 == 0) ? (i % ng) : (ng - 1 - i % ng);
                        groups.get(gi).add(teams.get(i));
                    }
                    JSONArray ndg = new JSONArray();
                    for (int g = 0; g < groups.size(); g++) {
                        JSONObject go = new JSONObject();
                        go.put("name", gNames.get(g));
                        JSONArray ta = new JSONArray();
                        for (String t : groups.get(g)) ta.put(t);
                        go.put("teams", ta);
                        ndg.put(go);
                    }
                    mainObj.put("DynamicGroups", ndg);
                    allTeams.clear();
                    allTeams.addAll(canonicalTeams(mainObj));
                }
                // রাউন্ড ধরে গ্রুপগুলো পালাক্রমে (A-র রাউন্ড ১, B-র রাউন্ড ১, …)
                List<List<String[]>> per = new ArrayList<>();
                int maxLen = 0;
                for (List<String> g : groups) { List<String[]> p = circlePairs(g, o.legs); per.add(p); maxLen = Math.max(maxLen, p.size()); }
                for (int i = 0; i < maxLen; i++) for (List<String[]> p : per) if (i < p.size()) grp.put(fx(p.get(i)[0], p.get(i)[1]));
                int qualifiers = groups.size() * 2;
                if (qualifiers <= 2) fin.put(fx(null, null));
                else if (qualifiers <= 4) { sf.put(fx(null, null)); sf.put(fx(null, null)); fin.put(fx(null, null)); }
                else { for (int i = 0; i < 4; i++) qf.put(fx(null, null)); sf.put(fx(null, null)); sf.put(fx(null, null)); fin.put(fx(null, null)); }
            } else {
                for (String[] p : circlePairs(teams, 0)) grp.put(fx(p[0], p[1]));
                sf.put(fx(null, null)); sf.put(fx(null, null)); fin.put(fx(null, null));
            }

            if (!mainObj.has("DynamicGroups") || mainObj.optJSONArray("DynamicGroups").length() == 0) {
                JSONArray g = new JSONArray();
                JSONObject go = new JSONObject();
                JSONArray ta = new JSONArray();
                for (String t : teams) ta.put(t);
                go.put("name", "Group A"); go.put("teams", ta);
                g.put(go);
                mainObj.put("DynamicGroups", g);
            }

            mainObj.put("MatchesGroup", grp);
            mainObj.put("MatchesQF", qf);
            mainObj.put("MatchesSF", sf);
            mainObj.put("MatchesFinal", fin);
            if (o.schedule) applySchedule(mainObj, o);

            reindexMatches(mainObj, new ArrayList<>(allTeams), null, null);
            prefs.edit().putString("ALL_DATA", mainObj.toString()).apply();

            // পুরোনো ফলাফল আর এই ফিক্সচারের নয় — মুছে ফেলা (শুধু ম্যানুয়াল Man of the Match থাকলেও যায়)
            getSharedPreferences("TournamentResult", MODE_PRIVATE).edit().putString("RESULT_DATA", "{}").apply();
            prefs.edit().remove("POINT_TABLE").apply();

            int total = grp.length() + qf.length() + sf.length() + fin.length();
            showAISuccessDialog(total, n, format);
            loadExistingData();
        } catch (Exception e) {
            Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    /** ক্রমানুসারে তারিখ/সময়: দিনে perDay ম্যাচ, ম্যাচ-দিনের মাঝে gapDays বিরতি; পর্যায় বদলালে নতুন দিন। */
    private void applySchedule(JSONObject mainObj, GenOptions o) throws Exception {
        java.util.Calendar day = (java.util.Calendar) o.start.clone();
        java.text.SimpleDateFormat df = new java.text.SimpleDateFormat("EEE, dd MMM yyyy", java.util.Locale.US);
        int slot = 0;
        boolean first = true;
        for (String key : new String[]{"MatchesGroup", "MatchesQF", "MatchesSF", "MatchesFinal"}) {
            JSONArray a = mainObj.optJSONArray(key);
            if (a == null || a.length() == 0) continue;
            if (!first && slot > 0) { day.add(java.util.Calendar.DAY_OF_MONTH, 1 + o.gapDays); slot = 0; }
            first = false;
            for (int i = 0; i < a.length(); i++) {
                if (slot >= o.perDay) { day.add(java.util.Calendar.DAY_OF_MONTH, 1 + o.gapDays); slot = 0; }
                JSONObject m = a.getJSONObject(i);
                m.put("date", df.format(day.getTime()));
                int startMin = o.firstMinute + slot * o.slotMinutes;
                m.put("time", fmtTime(startMin) + " - " + fmtTime(startMin + o.slotMinutes - 10));
                slot++;
            }
        }
    }

    /** Knockout ম্যাচ (null = TBD/বিজয়ীর অপেক্ষা)। */
    private JSONObject ko(String t1, String t2) throws Exception {
        JSONObject m = new JSONObject();
        m.put("team1_idx", t1 == null ? 0 : Math.max(0, allTeams.indexOf(t1)));
        m.put("team2_idx", t2 == null ? 0 : Math.max(0, allTeams.indexOf(t2)));
        m.put("date", "TBD");
        return m;
    }

    // ── Round Robin generator ─────────────────────────────────────────────
    private JSONArray generateRoundRobin(List<String> teams, int legs) throws Exception {
        JSONArray matches = new JSONArray();
        for (int i = 0; i < teams.size(); i++) {
            for (int j = i + 1; j < teams.size(); j++) {
                JSONObject m = new JSONObject();
                m.put("team1_idx", allTeams.indexOf(teams.get(i)));
                m.put("team2_idx", allTeams.indexOf(teams.get(j)));
                m.put("date", "TBD");
                matches.put(m);
                if (legs == 1) { // Home & Away
                    JSONObject m2 = new JSONObject();
                    m2.put("team1_idx", allTeams.indexOf(teams.get(j)));
                    m2.put("team2_idx", allTeams.indexOf(teams.get(i)));
                    m2.put("date", "TBD");
                    matches.put(m2);
                }
            }
        }
        return matches;
    }

    // ── Smart Group Fixtures ──────────────────────────────────────────────
    private JSONArray generateSmartGroupFixtures(List<String> teams, int legs) throws Exception {
        int numGroups = Math.max(1, teams.size() / 4);
        List<List<String>> groups = new ArrayList<>();
        for (int g = 0; g < numGroups; g++) groups.add(new ArrayList<>());

        try {
            SharedPreferences p = getSharedPreferences("TournamentData", MODE_PRIVATE);
            JSONObject mainObj  = new JSONObject(p.getString("ALL_DATA", "{}"));
            JSONArray dynGroups = new JSONArray();
            for (int g = 0; g < numGroups; g++) {
                JSONObject grpObj = new JSONObject();
                grpObj.put("name", "Group " + (char)('A' + g));
                dynGroups.put(grpObj);
            }
            for (int i = 0; i < teams.size(); i++) {
                int grpIdx = (i / numGroups % 2 == 0) ? (i % numGroups)
                                                       : (numGroups - 1 - i % numGroups);
                groups.get(grpIdx).add(teams.get(i));
            }
            for (int g = 0; g < numGroups; g++) {
                JSONArray tArr = new JSONArray();
                for (String t : groups.get(g)) tArr.put(t);
                dynGroups.getJSONObject(g).put("teams", tArr);
            }
            mainObj.put("DynamicGroups", dynGroups);
            p.edit().putString("ALL_DATA", mainObj.toString()).apply();
        } catch (Exception ignored) {}

        JSONArray matches = new JSONArray();
        for (List<String> grp : groups) {
            for (int i = 0; i < grp.size(); i++) {
                for (int j = i + 1; j < grp.size(); j++) {
                    JSONObject m = new JSONObject();
                    m.put("team1_idx", allTeams.indexOf(grp.get(i)));
                    m.put("team2_idx", allTeams.indexOf(grp.get(j)));
                    m.put("date", "TBD");
                    matches.put(m);
                    if (legs == 1) {
                        JSONObject m2 = new JSONObject();
                        m2.put("team1_idx", allTeams.indexOf(grp.get(j)));
                        m2.put("team2_idx", allTeams.indexOf(grp.get(i)));
                        m2.put("date", "TBD");
                        matches.put(m2);
                    }
                }
            }
        }
        return matches;
    }

    // ── AI helpers ───────────────────────────────────────────────────────
    private String getAIRecommendedFormat(int n) {
        if (n <= 4)  return "Knockout";
        if (n <= 12) return "Group Stage + Knockouts";
        return "Super League";
    }

    private int getDefaultFormatIndex(int n) {
        if (n <= 4)  return 1;
        if (n <= 12) return 2;
        return 3;
    }

    private String getFormatDesc(int idx, int n) {
        switch (idx) {
            case 0: return "Every team plays each other · " + (n * (n - 1) / 2) + " total matches";
            case 1: return "Win or go home · Fast tournament · " + (n - 1) + " matches";
            case 2: return "Groups → QF → SF → Final · Best balance";
            case 3: return "2-phase league + playoffs · High engagement";
            default: return "";
        }
    }

    private String estimateMatches(int n) {
        int groups = Math.max(1, n / 4);
        int groupM = 0;
        for (int i = 0; i < groups; i++) {
            int sz = n / groups + (i < n % groups ? 1 : 0);
            groupM += sz * (sz - 1) / 2;
        }
        return String.valueOf(groupM + groups + 3);
    }

    private void showAISuccessDialog(int total, int teams, int format) {
        String[] fmtNames = {"Round Robin", "Knockout", "Group + Knockouts", "Super League"};
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(24), dp(28), dp(24), dp(24));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE); bg.setCornerRadius(dp(20));
        root.setBackground(bg);

        TextView icon = new TextView(this);
        UiIcons.setInline(icon, R.drawable.ic_ui_check_circle, Color.parseColor("#16A34A"), 44, ""); icon.setGravity(Gravity.CENTER);
        root.addView(icon);

        TextView title = new TextView(this);
        title.setText("Fixtures Generated!");
        title.setTextSize(20); title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Color.parseColor("#1D4ED8")); title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.setMargins(0, dp(8), 0, dp(4));
        title.setLayoutParams(tlp);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText(teams + " teams · " + total + " matches · "
            + (format < fmtNames.length ? fmtNames[format] : "Custom"));
        sub.setTextSize(13); sub.setTextColor(Color.parseColor("#64748B")); sub.setGravity(Gravity.CENTER);
        root.addView(sub);

        Button ok = new Button(this);
        ok.setText("View Fixtures"); ok.setTextColor(Color.WHITE);
        ok.setAllCaps(false); ok.setTypeface(null, Typeface.BOLD);
        GradientDrawable okBg = new GradientDrawable();
        okBg.setColor(Color.parseColor("#1D4ED8")); okBg.setCornerRadius(dp(12));
        ok.setBackground(okBg);
        LinearLayout.LayoutParams oklp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        oklp.setMargins(0, dp(20), 0, 0);
        ok.setLayoutParams(oklp);
        ok.setOnClickListener(v -> {
            d.dismiss();
            startActivity(new Intent(this, ViewFixturesActivity.class));
        });
        root.addView(ok);

        d.setContentView(root);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(
                new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setLayout(
                (int)(getResources().getDisplayMetrics().widthPixels * 0.82f),
                ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    // ═══════════════════════════════════════════════════════════════════════
    // GROUP EDITOR — নতুন গ্রুপ তৈরি / গ্রুপে দল যোগ (এক জায়গায়, আধুনিক)
    // ═══════════════════════════════════════════════════════════════════════

    /** দলের নাম পরিষ্কার: দুই পাশের কমা/সেমিকোলন/ড্যাশ/ফাঁকা বাদ, মাঝের বাড়তি ফাঁকা এক করা। */
    static String cleanTeamName(String raw) {
        if (raw == null) return "";
        String s = raw.replaceAll("[\\s\\u00A0]+", " ").trim();
        s = s.replaceAll("^[,;|،\\-•.·\\s]+", "").replaceAll("[,;|،\\-•.·\\s]+$", "");
        return s.trim();
    }

    /** কমা, নতুন লাইন, সেমিকোলন, | বা আরবি কমা দিয়ে আলাদা করা নাম — খালি ও একই নাম বাদ। */
    static List<String> splitTeams(String text) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        for (String part : text.split("[,\\n;|،]")) {
            String n = cleanTeamName(part);
            if (n.isEmpty()) continue;
            boolean dup = false;
            for (String o : out) if (o.equalsIgnoreCase(n)) { dup = true; break; }
            if (!dup) out.add(n);
        }
        return out;
    }

    /** টুর্নামেন্টের কোনো গ্রুপে এই নাম আছে কিনা (ignoreGroup/ignoreIdx = যেটা সম্পাদনা হচ্ছে)। */
    private String groupOfTeam(String name, int ignoreGroup, int ignoreIdx) {
        try {
            JSONArray dg = new JSONObject(prefs.getString("ALL_DATA", "{}")).optJSONArray("DynamicGroups");
            if (dg == null) return null;
            for (int g = 0; g < dg.length(); g++) {
                JSONArray t = dg.getJSONObject(g).optJSONArray("teams");
                if (t == null) continue;
                for (int i = 0; i < t.length(); i++) {
                    if (g == ignoreGroup && i == ignoreIdx) continue;
                    if (t.optString(i).equalsIgnoreCase(name)) return dg.getJSONObject(g).optString("name", "another group");
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    private String nextGroupName() {
        try {
            JSONArray dg = new JSONObject(prefs.getString("ALL_DATA", "{}")).optJSONArray("DynamicGroups");
            int n = dg == null ? 0 : dg.length();
            java.util.Set<String> used = new java.util.HashSet<>();
            if (dg != null) for (int g = 0; g < dg.length(); g++) used.add(dg.getJSONObject(g).optString("name").toLowerCase());
            for (int k = n; k < n + 26; k++) {
                String cand = "Group " + (char) ('A' + (k % 26));
                if (!used.contains(cand.toLowerCase())) return cand;
            }
        } catch (Exception ignored) {}
        return "Group A";
    }

    private void showAddGroupDialog() { showGroupEditor(-1, null); }

    private void showAddTeamToGroupDialog(int groupIdx, String groupName) { showGroupEditor(groupIdx, groupName); }

    /** groupIdx < 0 → নতুন গ্রুপ; নইলে ওই গ্রুপে দল যোগ। */
    private void showGroupEditor(final int groupIdx, final String groupName) {
        final boolean create = groupIdx < 0;
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(mfRound(Color.WHITE, 22, 0));
        root.setPadding(dp(20), dp(20), dp(20), dp(16));

        // header
        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        View badge = UiIcons.badge(this, create ? R.drawable.ic_ui_users : R.drawable.ic_ui_user_plus, Color.parseColor("#2563EB"), 44, 22, 14);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dp(44), dp(44));
        bl.setMarginEnd(dp(12));
        hdr.addView(badge, bl);
        LinearLayout hc = new LinearLayout(this);
        hc.setOrientation(LinearLayout.VERTICAL);
        TextView ht = new TextView(this);
        ht.setText(create ? "Create new group" : "Add teams");
        ht.setTextSize(18);
        ht.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        ht.setTextColor(Color.parseColor("#0F172A"));
        hc.addView(ht);
        TextView hs = new TextView(this);
        hs.setText(create ? "Name the group and add its teams" : "to " + groupName);
        hs.setTextSize(12.5f);
        hs.setTextColor(Color.parseColor("#64748B"));
        hc.addView(hs);
        hdr.addView(hc, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(hdr);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);

        final EditText etName = makeEditText("Group name");
        if (create) {
            body.addView(fieldLabel("GROUP NAME"), lpTop(18));
            etName.setText(nextGroupName());
            etName.setSingleLine(true);
            body.addView(etName, lpTop(6));
        }

        body.addView(fieldLabel("TEAMS"), lpTop(create ? 16 : 18));
        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        final EditText etTeam = makeEditText("Team name — or paste a list");
        etTeam.setSingleLine(true);
        etTeam.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        inputRow.addView(etTeam, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView btnPlus = new TextView(this);
        btnPlus.setGravity(Gravity.CENTER);
        btnPlus.setBackground(mfRound(Color.parseColor("#2563EB"), 12, 0));
        UiIcons.setInline(btnPlus, R.drawable.ic_ui_plus, Color.WHITE, 18, "");
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(dp(46), dp(46));
        pl.setMarginStart(dp(8));
        inputRow.addView(btnPlus, pl);
        body.addView(inputRow, lpTop(6));

        final TextView tvHint = new TextView(this);
        tvHint.setTextSize(11.5f);
        tvHint.setTextColor(Color.parseColor("#94A3B8"));
        tvHint.setText("Separate several names with commas or new lines");
        body.addView(tvHint, lpTop(6));

        // chips of added teams
        final List<String> added = new ArrayList<>();
        final LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.VERTICAL);
        body.addView(chips, lpTop(10));

        // saved teams (Teams screen) as quick picks
        final List<String> saved = new ArrayList<>();
        try { for (String t : DataManager.getAllTeams(this)) if (groupOfTeam(t, -2, -2) == null) saved.add(t); } catch (Exception ignored) {}
        final LinearLayout savedBox = new LinearLayout(this);
        savedBox.setOrientation(LinearLayout.VERTICAL);
        if (!saved.isEmpty()) {
            body.addView(fieldLabel("YOUR SAVED TEAMS · TAP TO ADD"), lpTop(16));
            body.addView(savedBox, lpTop(6));
        }

        final TextView btnOk = new TextView(this);
        final Runnable[] refresh = new Runnable[1];
        refresh[0] = () -> {
            chips.removeAllViews();
            LinearLayout row = null;
            int inRow = 0;
            for (int i = 0; i < added.size(); i++) {
                if (row == null || inRow == 2) {
                    row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    chips.addView(row, lpTop(chips.getChildCount() == 0 ? 0 : 6));
                    inRow = 0;
                }
                final String nm = added.get(i);
                LinearLayout chip = new LinearLayout(this);
                chip.setOrientation(LinearLayout.HORIZONTAL);
                chip.setGravity(Gravity.CENTER_VERTICAL);
                chip.setBackground(mfRound(Color.parseColor("#EFF6FF"), 12, Color.parseColor("#BFDBFE")));
                chip.setPadding(dp(10), dp(7), dp(6), dp(7));
                TextView num = new TextView(this);
                num.setText(String.valueOf(i + 1));
                num.setTextSize(11);
                num.setTypeface(null, Typeface.BOLD);
                num.setTextColor(Color.WHITE);
                num.setGravity(Gravity.CENTER);
                num.setBackground(mfRound(Color.parseColor("#2563EB"), 10, 0));
                LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(dp(20), dp(20));
                nl.setMarginEnd(dp(8));
                chip.addView(num, nl);
                TextView t = new TextView(this);
                t.setText(nm);
                t.setTextSize(13.5f);
                t.setTypeface(null, Typeface.BOLD);
                t.setTextColor(Color.parseColor("#1E3A8A"));
                t.setSingleLine(true);
                t.setEllipsize(android.text.TextUtils.TruncateAt.END);
                chip.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                ImageView x = new ImageView(this);
                x.setImageResource(R.drawable.ic_ui_minus);
                x.setColorFilter(Color.parseColor("#64748B"));
                x.setPadding(dp(4), dp(4), dp(4), dp(4));
                x.setOnClickListener(v -> { added.remove(nm); refresh[0].run(); });
                chip.addView(x, new LinearLayout.LayoutParams(dp(24), dp(24)));
                LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (inRow == 1) cl.setMarginStart(dp(6));
                row.addView(chip, cl);
                inRow++;
            }
            if (row != null && inRow == 1) row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

            savedBox.removeAllViews();
            LinearLayout srow = null;
            int sIn = 0;
            for (final String sname : saved) {
                boolean taken = false;
                for (String a2 : added) if (a2.equalsIgnoreCase(sname)) { taken = true; break; }
                if (taken) continue;
                if (srow == null || sIn == 3) {
                    srow = new LinearLayout(this);
                    srow.setOrientation(LinearLayout.HORIZONTAL);
                    savedBox.addView(srow, lpTop(savedBox.getChildCount() == 0 ? 0 : 6));
                    sIn = 0;
                }
                TextView sc = new TextView(this);
                sc.setText(sname);
                sc.setTextSize(12.5f);
                sc.setTextColor(Color.parseColor("#334155"));
                sc.setSingleLine(true);
                sc.setEllipsize(android.text.TextUtils.TruncateAt.END);
                sc.setGravity(Gravity.CENTER);
                sc.setBackground(mfRound(Color.parseColor("#F8FAFC"), 18, Color.parseColor("#E2E8F0")));
                sc.setPadding(dp(8), dp(7), dp(8), dp(7));
                UiIcons.setStart(sc, R.drawable.ic_ui_plus, Color.parseColor("#2563EB"), 12, 4);
                sc.setOnClickListener(v -> { added.add(sname); refresh[0].run(); });
                LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (sIn > 0) sl.setMarginStart(dp(6));
                srow.addView(sc, sl);
                sIn++;
            }
            if (srow != null) for (int k = sIn; k < 3; k++) srow.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

            int n = added.size();
            btnOk.setText(create ? (n == 0 ? "Create group" : "Create group · " + n + (n == 1 ? " team" : " teams"))
                                 : (n == 0 ? "Add teams" : "Add " + n + (n == 1 ? " team" : " teams")));
        };

        final Runnable addTyped = () -> {
            List<String> names = splitTeams(etTeam.getText().toString());
            if (names.isEmpty()) return;
            StringBuilder skipped = new StringBuilder();
            for (String nm : names) {
                boolean dup = false;
                for (String a2 : added) if (a2.equalsIgnoreCase(nm)) { dup = true; break; }
                String other = groupOfTeam(nm, -2, -2);
                if (dup || other != null) { skipped.append(skipped.length() == 0 ? "" : ", ").append(nm); continue; }
                added.add(nm);
            }
            etTeam.setText("");
            if (skipped.length() > 0) Toast.makeText(this, "Already added: " + skipped, Toast.LENGTH_SHORT).show();
            refresh[0].run();
        };
        btnPlus.setOnClickListener(v -> addTyped.run());
        etTeam.setOnEditorActionListener((v, actionId, ev) -> { addTyped.run(); return true; });

        ScrollView sv = new ScrollView(this);
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setPadding(0, dp(16), 0, 0);
        TextView btnCancel = new TextView(this);
        btnCancel.setText("Cancel");
        btnCancel.setGravity(Gravity.CENTER);
        btnCancel.setTextSize(14.5f);
        btnCancel.setTypeface(null, Typeface.BOLD);
        btnCancel.setTextColor(Color.parseColor("#334155"));
        btnCancel.setBackground(mfRound(Color.parseColor("#F1F5F9"), 14, 0));
        LinearLayout.LayoutParams c1 = new LinearLayout.LayoutParams(0, dp(48), 1f);
        c1.setMarginEnd(dp(10));
        btnRow.addView(btnCancel, c1);
        btnOk.setGravity(Gravity.CENTER);
        btnOk.setTextSize(14.5f);
        btnOk.setTypeface(null, Typeface.BOLD);
        btnOk.setTextColor(Color.WHITE);
        btnOk.setBackground(mfRound(Color.parseColor("#2563EB"), 14, 0));
        btnRow.addView(btnOk, new LinearLayout.LayoutParams(0, dp(48), 1.6f));
        root.addView(btnRow);

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnOk.setOnClickListener(v -> {
            addTyped.run();   // বক্সে লেখা থাকলে সেটাও
            if (create) {
                String gname = cleanTeamName(etName.getText().toString());
                if (gname.isEmpty()) { Toast.makeText(this, "Enter a group name", Toast.LENGTH_SHORT).show(); return; }
                if (groupNameTaken(gname)) { Toast.makeText(this, "\"" + gname + "\" already exists", Toast.LENGTH_SHORT).show(); return; }
                if (added.isEmpty()) { Toast.makeText(this, "Add at least one team", Toast.LENGTH_SHORT).show(); return; }
                addGroupToData(gname, added);
            } else {
                if (added.isEmpty()) { Toast.makeText(this, "Add at least one team", Toast.LENGTH_SHORT).show(); return; }
                addTeamsToGroup(groupIdx, added);
            }
            dialog.dismiss();
            loadExistingData();
        });

        refresh[0].run();
        dialog.setContentView(root);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.92f), ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dialog.show();
        // খুব লম্বা হলে স্ক্রিনের ৮৫%-এ সীমা
        root.post(() -> {
            int max = (int) (getResources().getDisplayMetrics().heightPixels * 0.85f);
            if (root.getHeight() > max && dialog.getWindow() != null)
                dialog.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.92f), max);
        });
        if (!create) etTeam.requestFocus();
    }

    private boolean groupNameTaken(String name) {
        try {
            JSONArray dg = new JSONObject(prefs.getString("ALL_DATA", "{}")).optJSONArray("DynamicGroups");
            if (dg != null) for (int g = 0; g < dg.length(); g++) if (dg.getJSONObject(g).optString("name").equalsIgnoreCase(name)) return true;
        } catch (Exception ignored) {}
        return false;
    }

    private TextView fieldLabel(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(11);
        t.setLetterSpacing(0.07f);
        t.setTypeface(null, Typeface.BOLD);
        t.setTextColor(Color.parseColor("#64748B"));
        return t;
    }

    private LinearLayout.LayoutParams lpTop(int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(topDp);
        return p;
    }

    private void addGroupToData(String groupName, List<String> teams) {
        try {
            SharedPreferences p = getSharedPreferences("TournamentData", MODE_PRIVATE);
            JSONObject mainObj  = new JSONObject(p.getString("ALL_DATA", "{}"));
            JSONArray dynGroups = mainObj.optJSONArray("DynamicGroups");
            if (dynGroups == null) dynGroups = new JSONArray();
            JSONObject grp = new JSONObject();
            grp.put("name", groupName);
            JSONArray tArr = new JSONArray();
            for (String t : teams) tArr.put(t);
            grp.put("teams", tArr);
            List<String> before = canonicalTeams(mainObj);
            dynGroups.put(grp);
            mainObj.put("DynamicGroups", dynGroups);
            reindexMatches(mainObj, before, null, null);
            p.edit().putString("ALL_DATA", mainObj.toString()).apply();
            Toast.makeText(this, groupName + " created with " + teams.size() + (teams.size() == 1 ? " team" : " teams"), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void addTeamsToGroup(int groupIdx, List<String> teams) {
        try {
            JSONObject mainObj = new JSONObject(prefs.getString("ALL_DATA", "{}"));
            JSONArray dynGroups = mainObj.optJSONArray("DynamicGroups");
            if (dynGroups == null || groupIdx >= dynGroups.length()) return;
            List<String> before = canonicalTeams(mainObj);
            JSONArray tArr = dynGroups.getJSONObject(groupIdx).getJSONArray("teams");
            for (String t : teams) tArr.put(t);
            reindexMatches(mainObj, before, null, null);
            prefs.edit().putString("ALL_DATA", mainObj.toString()).apply();
            Toast.makeText(this, teams.size() == 1 ? "\"" + teams.get(0) + "\" added" : teams.size() + " teams added", Toast.LENGTH_SHORT).show();
            warnFixturesStale();
        } catch (Exception e) { e.printStackTrace(); }
    }

    /** দল/গ্রুপ বদলালে আগের ফিক্সচার আর মেলে না — জানানো। */
    private void warnFixturesStale() {
        try {
            JSONObject mainObj = new JSONObject(prefs.getString("ALL_DATA", "{}"));
            JSONArray gm = mainObj.optJSONArray("MatchesGroup");
            if (gm != null && gm.length() > 0)
                Toast.makeText(this, "Groups changed — regenerate fixtures (AI Generate) so every team gets its matches", Toast.LENGTH_LONG).show();
        } catch (Exception ignored) {}
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 📝 MANUAL FIXTURES DIALOG — পর্যায়ভিত্তিক ট্যাব, দল বাছাই, তারিখ, যোগ/বাদ
    // ═══════════════════════════════════════════════════════════════════════
    private static final String[] MF_KEYS   = {"MatchesGroup", "MatchesQF", "MatchesSF", "MatchesFinal"};
    private static final String[] MF_TABS   = {"Group", "Quarter", "Semi", "Final"};
    private static final String[] MF_LABEL  = {"Match", "QF", "SF", "Final"};
    private static final String[] MF_COLORS = {"#2563EB", "#0891B2", "#EA580C", "#D97706"};

    /** ম্যানুয়াল ফিক্সচারের একটি সারি। base = আগের ম্যাচের JSON (তারিখ ইত্যাদি রাখার জন্য)। */
    private static class ManualRow {
        Spinner a, b;
        JSONObject base;
        String date = "";
        String time = "";
        View card;
        TextView number;
    }

    private GradientDrawable mfRound(int color, float r, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp((int) r));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private void showManualFixturesDialog() {
        JSONObject mainObjTmp;
        try { mainObjTmp = new JSONObject(prefs.getString("ALL_DATA", "{}")); } catch (Exception e) { mainObjTmp = new JSONObject(); }
        final List<String> canonical = canonicalTeams(mainObjTmp);
        if (canonical.size() < 3) {
            Toast.makeText(this, "Please add at least 2 teams in groups first!", Toast.LENGTH_LONG).show();
            return;
        }
        final JSONObject mainObjStart = mainObjTmp;
        // teamOptions[i] == canonical[i] (index 0 = placeholder) — তাই সেভ করা team*_idx সরাসরি মেলে
        final List<String> teamOptions = new ArrayList<>(canonical);
        teamOptions.set(0, "Select team");

        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(mfRound(Color.parseColor("#F8FAFC"), 22, 0));

        // ── Header ──
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable hb = new GradientDrawable();
        hb.setColor(Color.WHITE);
        hb.setCornerRadii(new float[]{dp(22), dp(22), dp(22), dp(22), 0, 0, 0, 0});
        header.setBackground(hb);
        header.setPadding(dp(18), dp(18), dp(18), dp(12));

        LinearLayout hRow = new LinearLayout(this);
        hRow.setOrientation(LinearLayout.HORIZONTAL);
        hRow.setGravity(Gravity.CENTER_VERTICAL);
        View hBadge = UiIcons.badge(this, R.drawable.ic_ui_edit, Color.parseColor("#2563EB"), 42, 20, 13);
        LinearLayout.LayoutParams hbl = new LinearLayout.LayoutParams(dp(42), dp(42));
        hbl.setMarginEnd(dp(12));
        hRow.addView(hBadge, hbl);
        LinearLayout hCol = new LinearLayout(this);
        hCol.setOrientation(LinearLayout.VERTICAL);
        TextView tvTitle = new TextView(this);
        tvTitle.setText("Manual Fixtures");
        tvTitle.setTextSize(18);
        tvTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvTitle.setTextColor(Color.parseColor("#0F172A"));
        hCol.addView(tvTitle);
        TextView tvSub = new TextView(this);
        tvSub.setText((canonical.size() - 1) + " teams · choose both teams for each match");
        tvSub.setTextSize(12);
        tvSub.setTextColor(Color.parseColor("#64748B"));
        hCol.addView(tvSub);
        hRow.addView(hCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(hRow);

        // Stage tabs (segmented)
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setBackground(mfRound(Color.parseColor("#F1F5F9"), 12, 0));
        tabs.setPadding(dp(3), dp(3), dp(3), dp(3));
        LinearLayout.LayoutParams tabsLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tabsLp.setMargins(0, dp(14), 0, 0);
        header.addView(tabs, tabsLp);
        root.addView(header);

        View hDiv = new View(this);
        hDiv.setBackgroundColor(Color.parseColor("#E2E8F0"));
        root.addView(hDiv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        // ── Body ──
        final LinearLayout[] stageBodies = new LinearLayout[4];
        final List<List<ManualRow>> rows = new ArrayList<>();
        final TextView[] tabViews = new TextView[4];
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(14), dp(14), dp(14), dp(14));

        for (int k = 0; k < 4; k++) {
            final int stage = k;
            final int color = Color.parseColor(MF_COLORS[k]);
            final List<ManualRow> list = new ArrayList<>();
            rows.add(list);

            LinearLayout sb = new LinearLayout(this);
            sb.setOrientation(LinearLayout.VERTICAL);
            stageBodies[k] = sb;
            final LinearLayout container = new LinearLayout(this);
            container.setOrientation(LinearLayout.VERTICAL);
            sb.addView(container);

            JSONArray existing = mainObjStart.optJSONArray(MF_KEYS[k]);
            if (existing != null) {
                for (int i = 0; i < existing.length(); i++) {
                    JSONObject m = existing.optJSONObject(i);
                    if (m == null) continue;
                    addManualRow(container, list, teamOptions, stage, color, m);
                }
            }
            if (list.isEmpty() && stage == 0) addManualRow(container, list, teamOptions, stage, color, null);

            TextView add = new TextView(this);
            add.setText(stage == 3 ? "Add final" : "Add " + (stage == 0 ? "group match" : MF_LABEL[stage] + " match"));
            add.setTextSize(13);
            add.setTypeface(null, Typeface.BOLD);
            add.setTextColor(color);
            add.setGravity(Gravity.CENTER);
            add.setBackground(mfRound(Color.WHITE, 14, (color & 0x00FFFFFF) | 0x66000000));
            UiIcons.setStart(add, R.drawable.ic_ui_plus, color, 15, 6);
            add.setPadding(dp(12), dp(12), dp(12), dp(12));
            add.setOnClickListener(v -> {
                addManualRow(container, list, teamOptions, stage, color, null);
                updateManualTabs(tabViews, rows, stageBodies);
            });
            LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            al.setMargins(0, dp(2), 0, 0);
            sb.addView(add, al);

            body.addView(sb);

            TextView tab = new TextView(this);
            tab.setGravity(Gravity.CENTER);
            tab.setTextSize(12.5f);
            tab.setTypeface(null, Typeface.BOLD);
            tab.setPadding(0, dp(8), 0, dp(8));
            tab.setOnClickListener(v -> {
                for (int j = 0; j < 4; j++) stageBodies[j].setVisibility(j == stage ? View.VISIBLE : View.GONE);
                updateManualTabs(tabViews, rows, stageBodies);
            });
            tabViews[k] = tab;
            tabs.addView(tab, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        for (int j = 0; j < 4; j++) stageBodies[j].setVisibility(j == 0 ? View.VISIBLE : View.GONE);
        updateManualTabs(tabViews, rows, stageBodies);

        ScrollView sv = new ScrollView(this);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // ── Footer ──
        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable fb = new GradientDrawable();
        fb.setColor(Color.WHITE);
        fb.setCornerRadii(new float[]{0, 0, 0, 0, dp(22), dp(22), dp(22), dp(22)});
        footer.setBackground(fb);
        footer.setPadding(dp(16), dp(12), dp(16), dp(16));

        TextView btnCancel = new TextView(this);
        btnCancel.setText("Cancel");
        btnCancel.setGravity(Gravity.CENTER);
        btnCancel.setTextSize(14);
        btnCancel.setTypeface(null, Typeface.BOLD);
        btnCancel.setTextColor(Color.parseColor("#334155"));
        btnCancel.setBackground(mfRound(Color.parseColor("#F1F5F9"), 14, 0));
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, dp(48), 1f);
        cl.setMarginEnd(dp(10));
        footer.addView(btnCancel, cl);
        btnCancel.setOnClickListener(v -> dialog.dismiss());

        TextView btnSave2 = new TextView(this);
        btnSave2.setText("Save fixtures");
        btnSave2.setGravity(Gravity.CENTER);
        btnSave2.setTextSize(14);
        btnSave2.setTypeface(null, Typeface.BOLD);
        btnSave2.setTextColor(Color.WHITE);
        btnSave2.setBackground(mfRound(Color.parseColor("#2563EB"), 14, 0));
        UiIcons.setStart(btnSave2, R.drawable.ic_ui_check, Color.WHITE, 16, 6);
        footer.addView(btnSave2, new LinearLayout.LayoutParams(0, dp(48), 1.4f));
        root.addView(footer);

        btnSave2.setOnClickListener(v -> {
            // একই দল দুই পাশে থাকলে আটকানো
            for (int k = 0; k < 4; k++) {
                for (ManualRow r : rows.get(k)) {
                    int x = r.a.getSelectedItemPosition(), y = r.b.getSelectedItemPosition();
                    if (x > 0 && x == y) {
                        for (int j = 0; j < 4; j++) stageBodies[j].setVisibility(j == k ? View.VISIBLE : View.GONE);
                        updateManualTabs(tabViews, rows, stageBodies);
                        r.card.setBackground(mfRound(Color.parseColor("#FEF2F2"), 16, Color.parseColor("#FCA5A5")));
                        Toast.makeText(this, "A team can't play itself — fix the highlighted match", Toast.LENGTH_LONG).show();
                        return;
                    }
                }
            }
            try {
                JSONObject mainObj = new JSONObject(prefs.getString("ALL_DATA", "{}"));
                int total = 0;
                for (int k = 0; k < 4; k++) {
                    JSONArray arr = buildManualArray(rows.get(k), teamOptions);
                    mainObj.put(MF_KEYS[k], arr);
                    total += arr.length();
                }
                reindexMatches(mainObj, canonical, null, null);
                prefs.edit().putString("ALL_DATA", mainObj.toString()).apply();
                Toast.makeText(this, total + " fixture" + (total == 1 ? "" : "s") + " saved", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                loadExistingData();
            } catch (Exception e) {
                Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });

        dialog.setContentView(root);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(
                (int) (getResources().getDisplayMetrics().widthPixels * 0.95f),
                (int) (getResources().getDisplayMetrics().heightPixels * 0.88f));
        }
        dialog.show();
    }

    private void updateManualTabs(TextView[] tabs, List<List<ManualRow>> rows, LinearLayout[] bodies) {
        for (int k = 0; k < tabs.length; k++) {
            boolean on = bodies[k].getVisibility() == View.VISIBLE;
            int n = rows.get(k).size();
            tabs[k].setText(MF_TABS[k] + (n > 0 ? "  " + n : ""));
            tabs[k].setTextColor(on ? Color.parseColor(MF_COLORS[k]) : Color.parseColor("#64748B"));
            tabs[k].setBackground(on ? mfRound(Color.WHITE, 10, 0) : null);
            tabs[k].setElevation(on ? dp(1) : 0);
        }
        for (int k = 0; k < rows.size(); k++) {
            List<ManualRow> l = rows.get(k);
            for (int i = 0; i < l.size(); i++) l.get(i).number.setText(String.valueOf(i + 1));
        }
    }

    private void addManualRow(LinearLayout container, List<ManualRow> list, List<String> teamOptions,
                              int stage, int color, JSONObject base) {
        final ManualRow row = new ManualRow();
        row.base = base;
        String d0 = base == null ? "" : base.optString("date", "");
        row.date = (d0.equalsIgnoreCase("TBD") || d0.equalsIgnoreCase("TBC")) ? "" : d0;
        row.time = base == null ? "" : base.optString("time", "");

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(mfRound(Color.WHITE, 16, Color.parseColor("#E2E8F0")));
        card.setPadding(dp(12), dp(10), dp(10), dp(10));
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cl.setMargins(0, 0, 0, dp(10));
        card.setLayoutParams(cl);
        row.card = card;

        // top line: number + label + date + delete
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView num = new TextView(this);
        num.setTextSize(11.5f);
        num.setTypeface(null, Typeface.BOLD);
        num.setTextColor(color);
        num.setGravity(Gravity.CENTER);
        num.setBackground(mfRound((color & 0x00FFFFFF) | 0x1F000000, 12, 0));
        row.number = num;
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(dp(24), dp(24));
        nl.setMarginEnd(dp(8));
        top.addView(num, nl);
        TextView lbl = new TextView(this);
        lbl.setText(stage == 0 ? "Group match" : stage == 1 ? "Quarter final" : stage == 2 ? "Semi final" : "Final");
        lbl.setTextSize(12);
        lbl.setTypeface(null, Typeface.BOLD);
        lbl.setTextColor(Color.parseColor("#64748B"));
        top.addView(lbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView dateChip = new TextView(this);
        dateChip.setTextSize(11.5f);
        dateChip.setTypeface(null, Typeface.BOLD);
        dateChip.setPadding(dp(10), dp(5), dp(10), dp(5));
        dateChip.setGravity(Gravity.CENTER_VERTICAL);
        Runnable paintDate = () -> {
            boolean has = !row.date.isEmpty();
            dateChip.setText(has ? row.date : "Set date");
            int c = Color.parseColor(has ? "#1D4ED8" : "#64748B");
            dateChip.setTextColor(c);
            dateChip.setBackground(mfRound(Color.parseColor(has ? "#DBEAFE" : "#F1F5F9"), 20, 0));
            UiIcons.setStart(dateChip, R.drawable.ic_ui_calendar, c, 12, 4);
        };
        paintDate.run();
        dateChip.setOnClickListener(v -> {
            java.util.Calendar cal = java.util.Calendar.getInstance();
            android.app.DatePickerDialog picker = new android.app.DatePickerDialog(this, (view, y, m, d) -> {
                java.util.Calendar sel = java.util.Calendar.getInstance();
                sel.set(y, m, d);
                row.date = new java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.US).format(sel.getTime());
                paintDate.run();
            }, cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH), cal.get(java.util.Calendar.DAY_OF_MONTH));
            picker.setButton(android.content.DialogInterface.BUTTON_NEUTRAL, "No date", (di, w) -> { row.date = ""; paintDate.run(); });
            picker.show();
        });

        ImageView del = new ImageView(this);
        del.setImageResource(R.drawable.ic_ui_trash);
        del.setColorFilter(Color.parseColor("#DC2626"));
        del.setBackground(mfRound(Color.parseColor("#FEF2F2"), 10, 0));
        del.setPadding(dp(7), dp(7), dp(7), dp(7));
        del.setContentDescription("Remove match");
        top.addView(del, new LinearLayout.LayoutParams(dp(30), dp(30)));
        card.addView(top);

        // teams line
        LinearLayout teams = new LinearLayout(this);
        teams.setOrientation(LinearLayout.HORIZONTAL);
        teams.setGravity(Gravity.CENTER_VERTICAL);
        int i1 = base == null ? 0 : base.optInt("team1_idx", 0);
        int i2 = base == null ? 0 : base.optInt("team2_idx", 0);
        row.a = teamSpinner(teamOptions, i1);
        row.b = teamSpinner(teamOptions, i2);
        teams.addView(row.a, new LinearLayout.LayoutParams(0, dp(44), 1f));
        TextView vs = new TextView(this);
        vs.setText("VS");
        vs.setTextSize(10.5f);
        vs.setTypeface(null, Typeface.BOLD);
        vs.setTextColor(Color.parseColor("#64748B"));
        vs.setGravity(Gravity.CENTER);
        teams.addView(vs, new LinearLayout.LayoutParams(dp(34), ViewGroup.LayoutParams.WRAP_CONTENT));
        teams.addView(row.b, new LinearLayout.LayoutParams(0, dp(44), 1f));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tl.setMargins(0, dp(10), 0, 0);
        card.addView(teams, tl);

        // তারিখ ও সময় (View Fixtures ও PDF-এ দেখায়)
        final TextView timeChip = new TextView(this);
        timeChip.setTextSize(11.5f);
        timeChip.setTypeface(null, Typeface.BOLD);
        timeChip.setPadding(dp(10), dp(5), dp(10), dp(5));
        timeChip.setGravity(Gravity.CENTER_VERTICAL);
        Runnable paintTime = () -> {
            boolean has = !row.time.isEmpty();
            timeChip.setText(has ? row.time : "Set time");
            int c = Color.parseColor(has ? "#6D28D9" : "#64748B");
            timeChip.setTextColor(c);
            timeChip.setBackground(mfRound(Color.parseColor(has ? "#EDE9FE" : "#F1F5F9"), 20, 0));
            UiIcons.setStart(timeChip, R.drawable.ic_ui_clock, c, 12, 4);
        };
        paintTime.run();
        timeChip.setOnClickListener(v -> {
            int h0 = 9, m0 = 0;
            try {
                java.util.Date d = new java.text.SimpleDateFormat("hh:mm a", java.util.Locale.US).parse(row.time);
                java.util.Calendar c = java.util.Calendar.getInstance(); c.setTime(d);
                h0 = c.get(java.util.Calendar.HOUR_OF_DAY); m0 = c.get(java.util.Calendar.MINUTE);
            } catch (Exception ignored) {}
            android.app.TimePickerDialog tp = new android.app.TimePickerDialog(this, (view, hh, mm) -> {
                java.util.Calendar c = java.util.Calendar.getInstance();
                c.set(java.util.Calendar.HOUR_OF_DAY, hh); c.set(java.util.Calendar.MINUTE, mm);
                row.time = new java.text.SimpleDateFormat("hh:mm a", java.util.Locale.US).format(c.getTime());
                paintTime.run();
            }, h0, m0, false);
            tp.setButton(android.content.DialogInterface.BUTTON_NEUTRAL, "No time", (di, w) -> { row.time = ""; paintTime.run(); });
            tp.show();
        });
        LinearLayout when = new LinearLayout(this);
        when.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dl.setMarginEnd(dp(8));
        when.addView(dateChip, dl);
        when.addView(timeChip);
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wl.setMargins(0, dp(10), 0, 0);
        card.addView(when, wl);

        del.setOnClickListener(v -> {
            container.removeView(card);
            list.remove(row);
            for (int i = 0; i < list.size(); i++) list.get(i).number.setText(String.valueOf(i + 1));
        });

        container.addView(card);
        list.add(row);
        num.setText(String.valueOf(list.size()));
    }

    private Spinner teamSpinner(List<String> options, int sel) {
        ArrayAdapter<String> ad = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, options) {
            @Override public View getView(int pos, View cv, ViewGroup parent) {
                TextView t = (TextView) super.getView(pos, cv, parent);
                t.setTextSize(13.5f);
                t.setTypeface(null, pos == 0 ? Typeface.NORMAL : Typeface.BOLD);
                t.setTextColor(Color.parseColor(pos == 0 ? "#94A3B8" : "#0F172A"));
                t.setSingleLine(true);
                t.setEllipsize(android.text.TextUtils.TruncateAt.END);
                t.setPadding(dp(12), 0, dp(4), 0);
                return t;
            }
            @Override public View getDropDownView(int pos, View cv, ViewGroup parent) {
                TextView t = (TextView) super.getDropDownView(pos, cv, parent);
                t.setTextSize(14);
                t.setTextColor(Color.parseColor(pos == 0 ? "#94A3B8" : "#0F172A"));
                t.setPadding(dp(16), dp(12), dp(16), dp(12));
                return t;
            }
        };
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        Spinner sp = new Spinner(this);
        sp.setAdapter(ad);
        sp.setBackground(mfRound(Color.parseColor("#F8FAFC"), 12, Color.parseColor("#E2E8F0")));
        sp.setSelection(sel >= 0 && sel < options.size() ? sel : 0);
        return sp;
    }

    private JSONArray buildManualArray(List<ManualRow> list, List<String> teamOptions) throws Exception {
        JSONArray arr = new JSONArray();
        for (ManualRow r : list) {
            int t1 = r.a.getSelectedItemPosition();
            int t2 = r.b.getSelectedItemPosition();
            if (t1 == 0 && t2 == 0) continue; // দুটোই খালি — বাদ
            JSONObject m = r.base != null ? new JSONObject(r.base.toString()) : new JSONObject();
            m.put("team1_idx", t1);
            m.put("team2_idx", t2);
            m.put("team1", t1 > 0 ? teamOptions.get(t1) : "");
            m.put("team2", t2 > 0 ? teamOptions.get(t2) : "");
            m.put("date", r.date.isEmpty() ? "TBD" : r.date);
            if (r.time.isEmpty()) m.remove("time"); else m.put("time", r.time);
            arr.put(m);
        }
        return arr;
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 🔗 TEAM INDEX CONSISTENCY
    //  সব ম্যাচ team1_idx/team2_idx রাখে "Select Team" + গ্রুপ-ক্রমের তালিকার index ধরে
    //  (PointTable, Result, Viewer, ম্যাচ শুরু — সবাই এভাবেই পড়ে)। দল যোগ/বাদ/নাম বদল
    //  বা AI-এর গ্রুপ ভাগে ক্রম বদলালে আগে index ভুল দলে চলে যেত। এখন প্রতিটি ম্যাচে
    //  দলের নামও রাখা হয় এবং প্রতিটি বদলের পর index নতুন ক্রম অনুযায়ী ঠিক করা হয়।
    // ═══════════════════════════════════════════════════════════════════════
    private static final String[] MATCH_KEYS = {"MatchesGroup", "MatchesQF", "MatchesSF", "MatchesFinal"};

    static List<String> canonicalTeams(JSONObject mainObj) {
        List<String> list = new ArrayList<>();
        list.add("Select Team");
        JSONArray dyn = mainObj.optJSONArray("DynamicGroups");
        if (dyn != null) {
            for (int g = 0; g < dyn.length(); g++) {
                JSONArray t = dyn.optJSONObject(g) != null ? dyn.optJSONObject(g).optJSONArray("teams") : null;
                if (t == null) continue;
                for (int i = 0; i < t.length(); i++) list.add(t.optString(i));
            }
        }
        return list;
    }

    /** before: যে তালিকা ধরে এখনকার index লেখা (নাম না থাকা পুরোনো ম্যাচের জন্য)। */
    static void reindexMatches(JSONObject mainObj, List<String> before, String renameFrom, String renameTo) {
        try {
            List<String> after = canonicalTeams(mainObj);
            for (String key : MATCH_KEYS) {
                JSONArray arr = mainObj.optJSONArray(key);
                if (arr == null) continue;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject m = arr.optJSONObject(i);
                    if (m == null) continue;
                    for (int side = 1; side <= 2; side++) {
                        String name = m.optString("team" + side, "");
                        if (name.isEmpty()) {
                            int idx = m.optInt("team" + side + "_idx", 0);
                            if (before != null && idx > 0 && idx < before.size()) name = before.get(idx);
                        }
                        if (renameFrom != null && name.equals(renameFrom)) name = renameTo;
                        int ni = name.isEmpty() ? 0 : after.indexOf(name);
                        if (ni < 0) ni = 0;   // দল আর নেই → TBD
                        m.put("team" + side + "_idx", ni);
                        m.put("team" + side, ni > 0 ? name : "");
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    // ═══════════════════════════════════════════════════════════════════════
    // LOAD & DISPLAY
    // ═══════════════════════════════════════════════════════════════════════
    private void loadExistingData() {
        containerGroups.removeAllViews();
        containerGroupMatches.removeAllViews();
        containerQFMatches.removeAllViews();
        containerSFMatches.removeAllViews();
        containerFinalMatch.removeAllViews();
        allTeams.clear();
        allTeams.add("Select Team");

        try {
            String data = prefs.getString("ALL_DATA", "");
            if (data.isEmpty()) { addEmptyGroupsHint(); return; }
            JSONObject mainObj = new JSONObject(data);

            JSONArray dynGroups = mainObj.optJSONArray("DynamicGroups");
            if (dynGroups != null) {
                for (int g = 0; g < dynGroups.length(); g++) {
                    JSONObject grp = dynGroups.getJSONObject(g);
                    String gName   = grp.optString("name", "Group " + (char)('A' + g));
                    JSONArray tArr = grp.getJSONArray("teams");
                    List<String> tl = new ArrayList<>();
                    for (int t = 0; t < tArr.length(); t++) { allTeams.add(tArr.getString(t)); tl.add(tArr.getString(t)); }
                    addGroupCard(gName, tl, tArr.length(), g);
                }
            }

            if (dynGroups == null || dynGroups.length() == 0) addEmptyGroupsHint();

            displayMatchSummary("Group Stage",  mainObj.optJSONArray("MatchesGroup"), containerGroupMatches);
            displayMatchSummary("Quarter Final",mainObj.optJSONArray("MatchesQF"),    containerQFMatches);
            displayMatchSummary("Semi Final",   mainObj.optJSONArray("MatchesSF"),    containerSFMatches);
            displayMatchSummary("Final",        mainObj.optJSONArray("MatchesFinal"), containerFinalMatch);
            if (containerGroupMatches.getChildCount() + containerQFMatches.getChildCount()
                    + containerSFMatches.getChildCount() + containerFinalMatch.getChildCount() == 0) {
                TextView hint = new TextView(this);
                hint.setText("No fixtures yet — use AI Generate or Manual above.");
                hint.setTextColor(Color.parseColor("#94A3B8")); hint.setTextSize(13);
                hint.setGravity(Gravity.CENTER); hint.setPadding(0, dp(12), 0, dp(12));
                containerGroupMatches.addView(hint);
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void addGroupCard(String name, List<String> teamArray, int count, int groupIdx) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setStroke(dp(1), Color.parseColor("#E2E8F0"));
        bg.setCornerRadius(dp(16));
        card.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(12));
        card.setLayoutParams(lp);

        // ── Header row ──────────────────────────────────────────────────
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams topLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        topLp.setMargins(0, 0, 0, dp(10));
        top.setLayoutParams(topLp);

        // Group icon + name
        LinearLayout nameRow = new LinearLayout(this);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        nameRow.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        GradientDrawable iconBg = new GradientDrawable();
        iconBg.setColor(Color.parseColor("#EFF6FF")); iconBg.setCornerRadius(dp(8));
        TextView tvIcon = new TextView(this); UiIcons.setInline(tvIcon, R.drawable.ic_ui_users, Color.parseColor("#2563EB"), 15, "");
        tvIcon.setTextSize(14); tvIcon.setPadding(dp(6), dp(4), dp(6), dp(4));
        tvIcon.setBackground(iconBg);
        nameRow.addView(tvIcon);

        TextView tvName = new TextView(this);
        tvName.setText("  " + name);
        tvName.setTextSize(15); tvName.setTypeface(null, Typeface.BOLD);
        tvName.setTextColor(Color.parseColor("#0F172A"));
        nameRow.addView(tvName);
        top.addView(nameRow);

        // Teams count badge
        TextView tvCount = new TextView(this);
        tvCount.setText(count + " teams");
        tvCount.setTextSize(11); tvCount.setTextColor(Color.parseColor("#1D4ED8")); tvCount.setTypeface(null, Typeface.BOLD);
        GradientDrawable chip = new GradientDrawable();
        chip.setColor(Color.parseColor("#DBEAFE")); chip.setCornerRadius(dp(20));
        tvCount.setBackground(chip); tvCount.setPadding(dp(8), dp(3), dp(8), dp(3));
        LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipLp.setMargins(0, 0, dp(8), 0);
        tvCount.setLayoutParams(chipLp);
        top.addView(tvCount);

        // Delete Group button
        TextView btnDelGroup = new TextView(this);
        UiIcons.setInline(btnDelGroup, R.drawable.ic_ui_trash, Color.parseColor("#DC2626"), 16, "");
        btnDelGroup.setTextSize(15);
        btnDelGroup.setPadding(dp(6), dp(3), dp(6), dp(3));
        btnDelGroup.setClickable(true); btnDelGroup.setFocusable(true);
        GradientDrawable delBg = new GradientDrawable();
        delBg.setColor(Color.parseColor("#FFF5F5")); delBg.setCornerRadius(dp(8));
        delBg.setStroke(dp(1), Color.parseColor("#FECACA"));
        btnDelGroup.setBackground(delBg);
        btnDelGroup.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                .setTitle("Delete Group")
                .setMessage("Delete \"" + name + "\" and all its teams?")
                .setPositiveButton("Delete", (d, w) -> deleteGroup(groupIdx))
                .setNegativeButton("Cancel", null)
                .show();
        });
        top.addView(btnDelGroup);
        card.addView(top);

        // ── Thin divider ─────────────────────────────────────────────────
        View div = new View(this);
        div.setBackgroundColor(Color.parseColor("#F0FDF4"));
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        divLp.setMargins(0, 0, 0, dp(8));
        div.setLayoutParams(divLp);
        card.addView(div);

        // ── Team list with Edit & Delete ──────────────────────────────────
        // আগে নামগুলো ", " দিয়ে জুড়ে আবার ভাঙা হতো — নামে কমা থাকলে (যেমন "Dhaka South, Fortress")
        // দল দুই ভাগ হয়ে যেত আর Edit/Delete ভুল দলে পড়ত। এখন সরাসরি তালিকা।
        for (int t = 0; t < teamArray.size(); t++) {
            final String teamName = teamArray.get(t);
            final int teamIdx = t;

            LinearLayout teamRow = new LinearLayout(this);
            teamRow.setOrientation(LinearLayout.HORIZONTAL);
            teamRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            trLp.setMargins(0, 0, 0, dp(6));
            teamRow.setLayoutParams(trLp);
            GradientDrawable teamRowBg = new GradientDrawable();
            teamRowBg.setColor(Color.parseColor("#F8FFF8"));
            teamRowBg.setStroke(dp(1), Color.parseColor("#DCFCE7"));
            teamRowBg.setCornerRadius(dp(8));
            teamRow.setBackground(teamRowBg);
            teamRow.setPadding(dp(10), dp(7), dp(8), dp(7));

            // Team number badge
            TextView tvNum = new TextView(this);
            tvNum.setText(String.valueOf(t + 1));
            tvNum.setTextSize(10); tvNum.setTypeface(null, Typeface.BOLD);
            tvNum.setTextColor(Color.parseColor("#2563EB"));
            GradientDrawable numBg = new GradientDrawable();
            numBg.setColor(Color.parseColor("#DCFCE7")); numBg.setCornerRadius(dp(20));
            tvNum.setBackground(numBg); tvNum.setGravity(Gravity.CENTER);
            tvNum.setMinWidth(dp(22)); tvNum.setPadding(dp(4), dp(2), dp(4), dp(2));
            LinearLayout.LayoutParams numLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            numLp.setMargins(0, 0, dp(8), 0);
            tvNum.setLayoutParams(numLp);
            teamRow.addView(tvNum);

            // Team name
            TextView tvTeam = new TextView(this);
            tvTeam.setText(teamName);
            tvTeam.setTextSize(13); tvTeam.setTypeface(null, Typeface.BOLD);
            tvTeam.setTextColor(Color.parseColor("#1E293B"));
            tvTeam.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            teamRow.addView(tvTeam);

            // Edit button ✏️
            TextView btnEdit = new TextView(this);
            UiIcons.setInline(btnEdit, R.drawable.ic_ui_edit, Color.parseColor("#475569"), 15, "");
            btnEdit.setTextSize(14);
            btnEdit.setPadding(dp(7), dp(4), dp(7), dp(4));
            btnEdit.setClickable(true); btnEdit.setFocusable(true);
            GradientDrawable editBg = new GradientDrawable();
            editBg.setColor(Color.parseColor("#EFF6FF")); editBg.setCornerRadius(dp(7));
            editBg.setStroke(dp(1), Color.parseColor("#BFDBFE"));
            btnEdit.setBackground(editBg);
            LinearLayout.LayoutParams editLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            editLp.setMargins(0, 0, dp(6), 0);
            btnEdit.setLayoutParams(editLp);
            btnEdit.setOnClickListener(v -> showEditTeamDialog(groupIdx, teamIdx, teamName));
            teamRow.addView(btnEdit);

            // Delete button 🗑️
            TextView btnDel = new TextView(this);
            UiIcons.setInline(btnDel, R.drawable.ic_ui_trash, Color.parseColor("#DC2626"), 15, "");
            btnDel.setTextSize(14);
            btnDel.setPadding(dp(7), dp(4), dp(7), dp(4));
            btnDel.setClickable(true); btnDel.setFocusable(true);
            GradientDrawable delTeamBg = new GradientDrawable();
            delTeamBg.setColor(Color.parseColor("#FFF5F5")); delTeamBg.setCornerRadius(dp(7));
            delTeamBg.setStroke(dp(1), Color.parseColor("#FECACA"));
            btnDel.setBackground(delTeamBg);
            btnDel.setOnClickListener(v -> {
                new AlertDialog.Builder(this)
                    .setTitle("Remove Team")
                    .setMessage("Remove \"" + teamName + "\" from " + name + "?")
                    .setPositiveButton("Remove", (d, w) -> removeTeamFromGroup(groupIdx, teamIdx))
                    .setNegativeButton("Cancel", null)
                    .show();
            });
            teamRow.addView(btnDel);
            card.addView(teamRow);
        }

        // ── Add Team Button (inside group card) ───────────────────────────
        LinearLayout addTeamBtn = new LinearLayout(this);
        addTeamBtn.setOrientation(LinearLayout.HORIZONTAL);
        addTeamBtn.setGravity(Gravity.CENTER);
        addTeamBtn.setClickable(true); addTeamBtn.setFocusable(true);
        GradientDrawable addTeamBg = new GradientDrawable();
        addTeamBg.setColor(Color.parseColor("#EFF6FF"));
        addTeamBg.setStroke(dp(1), Color.parseColor("#BFDBFE"));
        addTeamBg.setCornerRadius(dp(8));
        addTeamBtn.setBackground(addTeamBg);
        addTeamBtn.setPadding(dp(10), dp(9), dp(10), dp(9));
        LinearLayout.LayoutParams addTeamLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        addTeamLp.setMargins(0, dp(6), 0, 0);
        addTeamBtn.setLayoutParams(addTeamLp);

        TextView tvAddIcon = new TextView(this);
        UiIcons.setInline(tvAddIcon, R.drawable.ic_ui_user_plus, Color.parseColor("#2563EB"), 15, "");
        LinearLayout.LayoutParams plusLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plusLp.setMargins(0, 0, dp(6), 0); tvAddIcon.setLayoutParams(plusLp);
        addTeamBtn.addView(tvAddIcon);

        TextView tvAddLabel = new TextView(this); tvAddLabel.setText("Add teams to " + name);
        tvAddLabel.setTextSize(12.5f); tvAddLabel.setTypeface(null, Typeface.BOLD);
        tvAddLabel.setTextColor(Color.parseColor("#1D4ED8"));
        addTeamBtn.addView(tvAddLabel);

        addTeamBtn.setOnClickListener(v -> showAddTeamToGroupDialog(groupIdx, name));
        card.addView(addTeamBtn);

        containerGroups.addView(card);
    }

    // ── Edit team name dialog ─────────────────────────────────────────────
    private void showEditTeamDialog(int groupIdx, int teamIdx, String currentName) {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(24), dp(24), dp(20));
        GradientDrawable rootBg = new GradientDrawable();
        rootBg.setColor(Color.WHITE); rootBg.setCornerRadius(dp(18));
        root.setBackground(rootBg);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("Edit Team Name");
        tvTitle.setTextSize(17); tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(Color.parseColor("#1D4ED8"));
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.setMargins(0, 0, 0, dp(16));
        tvTitle.setLayoutParams(titleLp);
        root.addView(tvTitle);

        EditText et = makeEditText("Team Name");
        et.setText(currentName);
        et.setSelection(currentName.length());
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        etLp.setMargins(0, 0, 0, dp(20));
        et.setLayoutParams(etLp);
        root.addView(et);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        Button btnCancel = new Button(this);
        btnCancel.setText("Cancel"); btnCancel.setAllCaps(false);
        btnCancel.setTextColor(Color.parseColor("#64748B"));
        GradientDrawable cancelBg = new GradientDrawable();
        cancelBg.setColor(Color.parseColor("#F1F5F9")); cancelBg.setCornerRadius(dp(10));
        btnCancel.setBackground(cancelBg);
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(0, dp(46), 1f);
        cancelLp.setMargins(0, 0, dp(8), 0);
        btnCancel.setLayoutParams(cancelLp);
        btnCancel.setOnClickListener(v -> dialog.dismiss());

        Button btnSaveEdit = new Button(this);
        btnSaveEdit.setText("Save"); btnSaveEdit.setAllCaps(false);
        btnSaveEdit.setTextColor(Color.WHITE); btnSaveEdit.setTypeface(null, Typeface.BOLD);
        GradientDrawable saveBg = new GradientDrawable();
        saveBg.setColor(Color.parseColor("#1D4ED8")); saveBg.setCornerRadius(dp(10));
        btnSaveEdit.setBackground(saveBg);
        btnSaveEdit.setLayoutParams(new LinearLayout.LayoutParams(0, dp(46), 1.5f));
        btnSaveEdit.setOnClickListener(v -> {
            String newName = cleanTeamName(et.getText().toString());
            if (newName.isEmpty()) { Toast.makeText(this, "Name cannot be empty", Toast.LENGTH_SHORT).show(); return; }
            String other = groupOfTeam(newName, groupIdx, teamIdx);
            if (other != null) { Toast.makeText(this, "\"" + newName + "\" is already in " + other, Toast.LENGTH_SHORT).show(); return; }
            updateTeamName(groupIdx, teamIdx, newName);
            dialog.dismiss();
        });

        btnRow.addView(btnCancel); btnRow.addView(btnSaveEdit);
        root.addView(btnRow);

        dialog.setContentView(root);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(
                (int)(getResources().getDisplayMetrics().widthPixels * 0.88f),
                ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    // ── Update team name in SharedPreferences ─────────────────────────────
    private void updateTeamName(int groupIdx, int teamIdx, String newName) {
        try {
            JSONObject mainObj = new JSONObject(prefs.getString("ALL_DATA", "{}"));
            JSONArray dynGroups = mainObj.optJSONArray("DynamicGroups");
            if (dynGroups == null || groupIdx >= dynGroups.length()) return;
            JSONArray tArr = dynGroups.getJSONObject(groupIdx).getJSONArray("teams");
            if (teamIdx >= tArr.length()) return;
            List<String> before = canonicalTeams(mainObj);
            String oldName = tArr.getString(teamIdx);
            tArr.put(teamIdx, newName);
            dynGroups.getJSONObject(groupIdx).put("teams", tArr);
            mainObj.put("DynamicGroups", dynGroups);
            reindexMatches(mainObj, before, oldName, newName);
            prefs.edit().putString("ALL_DATA", mainObj.toString()).apply();
            Toast.makeText(this, "Renamed to \"" + newName + "\"", Toast.LENGTH_SHORT).show();
            loadExistingData();
        } catch (Exception e) { e.printStackTrace(); }
    }

    // ── Remove team from group ────────────────────────────────────────────
    private void removeTeamFromGroup(int groupIdx, int teamIdx) {
        try {
            JSONObject mainObj = new JSONObject(prefs.getString("ALL_DATA", "{}"));
            JSONArray dynGroups = mainObj.optJSONArray("DynamicGroups");
            if (dynGroups == null || groupIdx >= dynGroups.length()) return;
            JSONArray oldArr = dynGroups.getJSONObject(groupIdx).getJSONArray("teams");
            JSONArray newArr = new JSONArray();
            for (int i = 0; i < oldArr.length(); i++) {
                if (i != teamIdx) newArr.put(oldArr.getString(i));
            }
            List<String> before = canonicalTeams(mainObj);
            dynGroups.getJSONObject(groupIdx).put("teams", newArr);
            mainObj.put("DynamicGroups", dynGroups);
            reindexMatches(mainObj, before, null, null);
            prefs.edit().putString("ALL_DATA", mainObj.toString()).apply();
            Toast.makeText(this, "Team removed", Toast.LENGTH_SHORT).show();
            loadExistingData();
            warnFixturesStale();
        } catch (Exception e) { e.printStackTrace(); }
    }

    // ── Delete entire group ───────────────────────────────────────────────
    private void deleteGroup(int groupIdx) {
        try {
            JSONObject mainObj = new JSONObject(prefs.getString("ALL_DATA", "{}"));
            JSONArray dynGroups = mainObj.optJSONArray("DynamicGroups");
            if (dynGroups == null || groupIdx >= dynGroups.length()) return;
            JSONArray newGroups = new JSONArray();
            for (int i = 0; i < dynGroups.length(); i++) {
                if (i != groupIdx) newGroups.put(dynGroups.getJSONObject(i));
            }
            List<String> before = canonicalTeams(mainObj);
            mainObj.put("DynamicGroups", newGroups);
            reindexMatches(mainObj, before, null, null);
            prefs.edit().putString("ALL_DATA", mainObj.toString()).apply();
            Toast.makeText(this, "Group deleted", Toast.LENGTH_SHORT).show();
            loadExistingData();
            warnFixturesStale();
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void displayMatchSummary(String stage, JSONArray matches, LinearLayout container) {
        if (matches == null || matches.length() == 0) return;
        int icon, color, bgc;
        switch (stage) {
            case "Quarter Final": icon = R.drawable.ic_ui_target;  color = 0xFF0891B2; bgc = 0xFFCFFAFE; break;
            case "Semi Final":    icon = R.drawable.ic_ui_medal;   color = 0xFFEA580C; bgc = 0xFFFFEDD5; break;
            case "Final":         icon = R.drawable.ic_ui_trophy;  color = 0xFFD97706; bgc = 0xFFFEF3C7; break;
            default:              icon = R.drawable.ic_ui_calendar; color = 0xFF2563EB; bgc = 0xFFDBEAFE; break;
        }
        // কতগুলোতে দুই দলই ঠিক হয়েছে
        int ready = 0;
        for (int i = 0; i < matches.length(); i++) {
            JSONObject m = matches.optJSONObject(i);
            if (m != null && m.optInt("team1_idx", 0) > 0 && m.optInt("team2_idx", 0) > 0) ready++;
        }
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_list_card);
        row.setPadding(dp(14), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(8));
        row.setLayoutParams(lp);
        row.addView(UiIcons.badge(this, icon, color, 38, 19, 12));

        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMargins(dp(12), 0, dp(8), 0);
        txt.setLayoutParams(tlp);
        TextView t1 = new TextView(this);
        t1.setText(stage);
        t1.setTextSize(14); t1.setTypeface(null, Typeface.BOLD);
        t1.setTextColor(Color.parseColor("#0F172A"));
        txt.addView(t1);
        TextView t2 = new TextView(this);
        int n = matches.length();
        t2.setText(n + (n == 1 ? " match" : " matches")
                + (ready < n ? " · " + (n - ready) + " waiting for teams" : ""));
        t2.setTextSize(12);
        t2.setTextColor(Color.parseColor("#64748B"));
        txt.addView(t2);
        row.addView(txt);

        android.widget.ImageView chev = new android.widget.ImageView(this);
        chev.setImageResource(R.drawable.ic_ui_chevron_right);
        chev.setColorFilter(Color.parseColor("#94A3B8"));
        row.addView(chev, new LinearLayout.LayoutParams(dp(18), dp(18)));
        row.setOnClickListener(v -> startActivity(new Intent(this, ViewFixturesActivity.class)));
        container.addView(row);
    }

    private void addEmptyGroupsHint() {
        TextView tv = new TextView(this);
        tv.setText("No groups yet — tap \"New group\" to add teams.");
        tv.setTextColor(Color.parseColor("#94A3B8")); tv.setTextSize(13);
        tv.setGravity(Gravity.CENTER); tv.setPadding(0, dp(16), 0, dp(16));
        containerGroups.addView(tv);
    }

    

    private List<String> collectAllTeams() {
        List<String> teams = new ArrayList<>();
        try {
            JSONObject mainObj  = new JSONObject(prefs.getString("ALL_DATA", "{}"));
            JSONArray dynGroups = mainObj.optJSONArray("DynamicGroups");
            if (dynGroups != null) {
                for (int g = 0; g < dynGroups.length(); g++) {
                    JSONArray tArr = dynGroups.getJSONObject(g).getJSONArray("teams");
                    for (int t = 0; t < tArr.length(); t++) teams.add(tArr.getString(t));
                }
            }
        } catch (Exception e) { e.printStackTrace(); }
        return teams;
    }

    // ═══════════════════════════════════════════════════════════════════════
    // UI HELPERS
    // ═══════════════════════════════════════════════════════════════════════
    private LinearLayout makeFormatOption(String label, String desc, boolean selected) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(12), dp(14), dp(12));
        row.setClickable(true); row.setFocusable(true);
        updateFormatBg(row, selected);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvLabel = new TextView(this); tvLabel.setText(label);
        tvLabel.setTextSize(13); tvLabel.setTypeface(null, Typeface.BOLD);
        tvLabel.setTextColor(selected ? Color.WHITE : Color.parseColor("#1E293B"));
        tvLabel.setTag("label");

        TextView tvDesc = new TextView(this); tvDesc.setText(desc);
        tvDesc.setTextSize(11);
        tvDesc.setTextColor(selected ? Color.parseColor("#BFDBFE") : Color.parseColor("#64748B"));
        tvDesc.setTag("desc");

        textCol.addView(tvLabel); textCol.addView(tvDesc); row.addView(textCol);

        TextView check = new TextView(this); check.setText(selected ? "●" : "○");
        check.setTextSize(16);
        check.setTextColor(selected ? Color.WHITE : Color.parseColor("#CBD5E1"));
        check.setTag("check");
        row.addView(check);
        return row;
    }

    private void setFormatSelected(LinearLayout row, boolean selected) {
        updateFormatBg(row, selected);
        ((TextView) row.findViewWithTag("label")).setTextColor(
            selected ? Color.WHITE : Color.parseColor("#1E293B"));
        ((TextView) row.findViewWithTag("desc")).setTextColor(
            selected ? Color.parseColor("#BFDBFE") : Color.parseColor("#64748B"));
        ((TextView) row.findViewWithTag("check")).setText(selected ? "●" : "○");
        ((TextView) row.findViewWithTag("check")).setTextColor(
            selected ? Color.WHITE : Color.parseColor("#CBD5E1"));
    }

    private void updateFormatBg(LinearLayout row, boolean selected) {
        GradientDrawable bg = new GradientDrawable();
        if (selected) {
            bg.setColor(Color.parseColor("#1D4ED8"));
        } else {
            bg.setColor(Color.WHITE);
            bg.setStroke(dp(1), Color.parseColor("#E2E8F0"));
        }
        bg.setCornerRadius(dp(10));
        row.setBackground(bg);
    }

    private LinearLayout makeCompactOption(String label, boolean selected) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER); row.setPadding(dp(10), dp(10), dp(10), dp(10));
        row.setClickable(true); row.setFocusable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(selected ? Color.parseColor("#EFF6FF") : Color.parseColor("#F8FAFC"));
        bg.setStroke(dp(1), selected ? Color.parseColor("#2563EB") : Color.parseColor("#E2E8F0"));
        bg.setCornerRadius(dp(10)); row.setBackground(bg);
        TextView tv = new TextView(this); tv.setText(label); tv.setTag("lbl");
        tv.setTextSize(12); tv.setTypeface(null, Typeface.BOLD); tv.setGravity(Gravity.CENTER);
        tv.setTextColor(selected ? Color.parseColor("#1D4ED8") : Color.parseColor("#64748B"));
        row.addView(tv);
        return row;
    }

    private void setCompactSelected(LinearLayout row, boolean selected) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(selected ? Color.parseColor("#EFF6FF") : Color.parseColor("#F8FAFC"));
        bg.setStroke(dp(1), selected ? Color.parseColor("#2563EB") : Color.parseColor("#E2E8F0"));
        bg.setCornerRadius(dp(10)); row.setBackground(bg);
        ((TextView) row.findViewWithTag("lbl")).setTextColor(
            selected ? Color.parseColor("#1D4ED8") : Color.parseColor("#64748B"));
    }

    private LinearLayout makeStatChip(String label, String value, String color) {
        LinearLayout chip = new LinearLayout(this); chip.setOrientation(LinearLayout.VERTICAL);
        chip.setGravity(Gravity.CENTER); chip.setPadding(dp(16), dp(10), dp(16), dp(10));
        chip.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView tvVal = new TextView(this); tvVal.setText(value);
        tvVal.setTextSize(20); tvVal.setTypeface(null, Typeface.BOLD);
        tvVal.setTextColor(Color.parseColor(color)); tvVal.setGravity(Gravity.CENTER);
        TextView tvLabel = new TextView(this); tvLabel.setText(label);
        tvLabel.setTextSize(10); tvLabel.setTextColor(Color.parseColor("#94A3B8"));
        tvLabel.setGravity(Gravity.CENTER);
        chip.addView(tvVal); chip.addView(tvLabel);
        return chip;
    }

    private void addSectionLabel(LinearLayout parent, String label) {
        TextView tv = new TextView(this); tv.setText(label);
        tv.setTextSize(12); tv.setTypeface(null, Typeface.BOLD);
        tv.setTextColor(Color.parseColor("#94A3B8"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(8));
        tv.setLayoutParams(lp);
        parent.addView(tv);
    }

    private EditText makeEditText(String hint) {
        EditText et = new EditText(this); et.setHint(hint); et.setTextSize(14);
        et.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#F8FAFC"));
        bg.setStroke(dp(1), Color.parseColor("#E2E8F0")); bg.setCornerRadius(dp(10));
        et.setBackground(bg);
        return et;
    }

    private LinearLayout makeCompactOptionWithDesc(String label, String desc, boolean selected) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setClickable(true); row.setFocusable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(selected ? Color.parseColor("#EFF6FF") : Color.parseColor("#F8FAFC"));
        bg.setStroke(dp(1), selected ? Color.parseColor("#2563EB") : Color.parseColor("#E2E8F0"));
        bg.setCornerRadius(dp(10)); row.setBackground(bg);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvLbl = new TextView(this); tvLbl.setText(label); tvLbl.setTag("lbl");
        tvLbl.setTextSize(13); tvLbl.setTypeface(null, Typeface.BOLD);
        tvLbl.setTextColor(selected ? Color.parseColor("#1D4ED8") : Color.parseColor("#1E293B"));

        TextView tvDesc = new TextView(this); tvDesc.setText(desc); tvDesc.setTag("desc");
        tvDesc.setTextSize(10);
        tvDesc.setTextColor(selected ? Color.parseColor("#4CAF50") : Color.parseColor("#94A3B8"));

        textCol.addView(tvLbl); textCol.addView(tvDesc); row.addView(textCol);

        TextView check = new TextView(this); check.setText(selected ? "●" : "○"); check.setTag("check");
        check.setTextSize(14);
        check.setTextColor(selected ? Color.parseColor("#2563EB") : Color.parseColor("#CBD5E1"));
        row.addView(check);
        return row;
    }

    private void setCompactDescSelected(LinearLayout row, boolean selected) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(selected ? Color.parseColor("#EFF6FF") : Color.parseColor("#F8FAFC"));
        bg.setStroke(dp(1), selected ? Color.parseColor("#2563EB") : Color.parseColor("#E2E8F0"));
        bg.setCornerRadius(dp(10)); row.setBackground(bg);
        View lbl = row.findViewWithTag("lbl");
        View desc = row.findViewWithTag("desc");
        View check = row.findViewWithTag("check");
        if (lbl instanceof TextView)
            ((TextView) lbl).setTextColor(selected ? Color.parseColor("#1D4ED8") : Color.parseColor("#1E293B"));
        if (desc instanceof TextView)
            ((TextView) desc).setTextColor(selected ? Color.parseColor("#4CAF50") : Color.parseColor("#94A3B8"));
        if (check instanceof TextView) {
            ((TextView) check).setText(selected ? "●" : "○");
            ((TextView) check).setTextColor(selected ? Color.parseColor("#2563EB") : Color.parseColor("#CBD5E1"));
        }
    }

    private CheckBox makeStyledCheckbox(String label, boolean checked) {
        CheckBox cb = new CheckBox(this);
        cb.setText(label); cb.setChecked(checked);
        cb.setTextSize(13); cb.setTextColor(Color.parseColor("#374151"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(4), 0, dp(4));
        cb.setLayoutParams(lp);
        return cb;
    }

    private int dp(int val) {
        return Math.round(val * getResources().getDisplayMetrics().density);
    }
    // ১. ফিক্সচার সেভ করার মেইন মেথড
    private void saveFixtures() {
        try {
            JSONObject mainObj = new JSONObject(prefs.getString("ALL_DATA", "{}"));
            List<String> teams = canonicalTeams(mainObj);
            String tournamentId = prefs.getString("SUPABASE_TOURNAMENT_ID", null);
            String[] stages = {"Group Stage", "Quarter Final", "Semi Final", "Final"};
            int count = 0;
            for (int k = 0; k < MATCH_KEYS.length; k++) {
                JSONArray arr = mainObj.optJSONArray(MATCH_KEYS[k]);
                if (arr == null) continue;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject m = arr.optJSONObject(i);
                    if (m == null) continue;
                    int i1 = m.optInt("team1_idx", 0), i2 = m.optInt("team2_idx", 0);
                    String t1 = (i1 > 0 && i1 < teams.size()) ? teams.get(i1) : "TBD";
                    String t2 = (i2 > 0 && i2 < teams.size()) ? teams.get(i2) : "TBD";
                    String date = m.optString("date", "TBD");
                    saveMatchToMySql(t1, t2, date, stages[k]);
                    pushFixtureToFirebase(tournamentId, t1, t2, date);
                    count++;
                }
            }
            Toast.makeText(this, count == 0 ? "No fixtures to sync yet"
                    : count + " fixtures synced", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Sync failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // ➕ Firebase-এ fixture push করা — viewer অ্যাপ/ওয়েবসাইট এখান থেকে schedule দেখতে পারবে
    private void pushFixtureToFirebase(String tournamentId, String teamA, String teamB, String date) {
        if (teamA.equals("TBD") || teamB.equals("TBD")) return;
        if (tournamentId == null || tournamentId.isEmpty()) {
            Log.w("FirebaseSync", "pushFixtureToFirebase() skipped — no tournamentId found. " +
                    "Create a tournament from Tournament Settings first.");
            return;
        }
        FirebaseSync.addFixture(tournamentId, teamA, teamB, date, "");
    }

    // ২. নিজস্ব MySQL সার্ভারে ম্যাচ সেভ করার মেথড
    private void saveMatchToMySql(String team1, String team2, String date, String venue) {
        if(team1.equals("TBD") || team2.equals("TBD")) return; 

        ApiInterface apiInterface = ApiClient.getClient().create(ApiInterface.class);
        apiInterface.addMatch(team1, team2, date, venue).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if(response.isSuccessful()){
                    Log.d("MYSQL_MATCH", team1 + " vs " + team2 + " synced successfully!");
                }
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Log.e("MYSQL_ERROR", "Failed to sync fixture: " + t.getMessage());
            }
        });
    }

    // ৩. নিজস্ব MySQL সার্ভার থেকে ম্যাচ ডিলিট করার মেথড
    private void deleteMatchFromMySql(String matchId) {
        ApiInterface apiInterface = ApiClient.getClient().create(ApiInterface.class);
        apiInterface.deleteMatch(matchId).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if(response.isSuccessful()){
                    Log.d("MYSQL_MATCH", "Fixture deleted from server successfully!");
                }
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Log.e("MYSQL_ERROR", "Failed to delete fixture: " + t.getMessage());
            }
        });
    }

}
