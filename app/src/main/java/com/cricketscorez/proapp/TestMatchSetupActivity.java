package com.cricketscorez.proapp;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;

/**
 * Test Match — নতুন ম্যাচ সেটআপ: দুই দল, কত দিনের ম্যাচ (১–৫), দিনে কত ওভার, টস।
 * এরপর PlayerSelectionActivity → MainActivity (Test নিয়মে স্কোরিং)।
 */
public class TestMatchSetupActivity extends Activity {

    private AutoCompleteTextView etA, etB;
    private EditText etOpd;
    private int days = 5;
    private int tossWinner = 0;          // 0 = Team A, 1 = Team B
    private boolean electBat = true;
    private LinearLayout dayRow, tossRow, decisionRow;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.WHITE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#F1F5F9"));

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
        col.addView(text("Test Match", 18, "#0F172A", true));
        col.addView(text("Two innings each · ICC Test rules", 12, "#64748B", false));
        hdr.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(hdr);

        ScrollView sv = new ScrollView(this);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(14), dp(16), dp(24));
        sv.addView(c);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Teams
        LinearLayout teams = card();
        teams.addView(label("Teams", R.drawable.ic_ui_users));
        ArrayList<String> saved = DataManager.getAllTeams(this);
        Collections.sort(saved, String.CASE_INSENSITIVE_ORDER);
        etA = field("Team A");
        etB = field("Team B");
        ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, saved);
        etA.setAdapter(ad); etB.setAdapter(ad);
        etA.setThreshold(1); etB.setThreshold(1);
        teams.addView(etA, full(10));
        TextView vs = text("VS", 12, "#94A3B8", true);
        vs.setGravity(Gravity.CENTER);
        teams.addView(vs, full(6));
        teams.addView(etB, full(6));
        c.addView(teams, full(0));

        // Format
        LinearLayout fmt = card();
        fmt.addView(label("Match length", R.drawable.ic_ui_calendar));
        dayRow = new LinearLayout(this);
        dayRow.setOrientation(LinearLayout.HORIZONTAL);
        fmt.addView(dayRow, full(10));
        TextView opdLbl = text("Overs per day", 13, "#475569", true);
        fmt.addView(opdLbl, full(14));
        etOpd = new EditText(this);
        etOpd.setInputType(InputType.TYPE_CLASS_NUMBER);
        etOpd.setText("90");
        etOpd.setBackground(round("#F8FAFC", 12, "#E2E8F0"));
        etOpd.setPadding(dp(14), dp(12), dp(14), dp(12));
        fmt.addView(etOpd, full(6));
        TextView note = text("ওভারের কোনো সীমা নেই — অল-আউট বা Declare করলে ইনিংস শেষ। Follow-on: ৫ দিনে ২০০, ৩–৪ দিনে ১৫০, ২ দিনে ১০০, ১ দিনে ৭৫ রানের লিড।", 12, "#64748B", false);
        fmt.addView(note, full(10));
        c.addView(fmt, full(12));

        // Toss
        LinearLayout toss = card();
        toss.addView(label("Toss", R.drawable.ic_ui_coin));
        tossRow = new LinearLayout(this);
        tossRow.setOrientation(LinearLayout.HORIZONTAL);
        toss.addView(tossRow, full(10));
        decisionRow = new LinearLayout(this);
        decisionRow.setOrientation(LinearLayout.HORIZONTAL);
        toss.addView(decisionRow, full(8));
        c.addView(toss, full(12));

        TextView start = text("Next: Select Players", 16, "#FFFFFF", true);
        start.setGravity(Gravity.CENTER);
        start.setBackgroundResource(R.drawable.bg_btn_primary_pill);
        start.setOnClickListener(v -> startMatch());
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54));
        sl.setMargins(dp(16), dp(8), dp(16), dp(16));
        root.addView(start, sl);

        setContentView(root);
        renderChips();
        android.text.TextWatcher tw = new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int d) {}
            public void onTextChanged(CharSequence s, int a, int b, int d) {}
            public void afterTextChanged(android.text.Editable e) { renderChips(); }
        };
        etA.addTextChangedListener(tw);
        etB.addTextChangedListener(tw);
    }

    private String nameA() { String s = etA.getText().toString().trim(); return s.isEmpty() ? "Team A" : s; }
    private String nameB() { String s = etB.getText().toString().trim(); return s.isEmpty() ? "Team B" : s; }

    private void renderChips() {
        dayRow.removeAllViews();
        for (int d = 1; d <= 5; d++) {
            final int dd = d;
            dayRow.addView(chip(d + (d == 1 ? " day" : " days"), d == days, v -> { days = dd; renderChips(); }), weight());
        }
        tossRow.removeAllViews();
        tossRow.addView(chip(nameA(), tossWinner == 0, v -> { tossWinner = 0; renderChips(); }), weight());
        tossRow.addView(chip(nameB(), tossWinner == 1, v -> { tossWinner = 1; renderChips(); }), weight());
        decisionRow.removeAllViews();
        decisionRow.addView(chip("Bat first", electBat, v -> { electBat = true; renderChips(); }), weight());
        decisionRow.addView(chip("Bowl first", !electBat, v -> { electBat = false; renderChips(); }), weight());
    }

    private void startMatch() {
        String a = etA.getText().toString().trim(), b = etB.getText().toString().trim();
        if (a.isEmpty() || b.isEmpty()) { Toast.makeText(this, "দুই দলের নাম দিন", Toast.LENGTH_SHORT).show(); return; }
        if (a.equalsIgnoreCase(b)) { Toast.makeText(this, "দুই দলের নাম আলাদা হতে হবে", Toast.LENGTH_SHORT).show(); return; }
        int opd = 90;
        try { opd = Integer.parseInt(etOpd.getText().toString().trim()); } catch (Exception ignored) {}
        if (opd < 1 || opd > 200) { Toast.makeText(this, "Overs per day 1–200 এর মধ্যে দিন", Toast.LENGTH_SHORT).show(); return; }

        String winner = tossWinner == 0 ? a : b;
        String loser = tossWinner == 0 ? b : a;
        String batFirst = electBat ? winner : loser;
        String bowlFirst = electBat ? loser : winner;

        Intent i = new Intent(this, PlayerSelectionActivity.class);
        i.putExtra("TEAM_1", batFirst);           // MatchData-তে team1 = প্রথমে ব্যাট করা দল
        i.putExtra("TEAM_2", bowlFirst);
        i.putExtra("TOTAL_OVERS", String.valueOf(days * opd));
        i.putExtra("TOSS_WINNER", winner);
        i.putExtra("TOSS_DECISION", electBat ? "Bat" : "Bowl");
        i.putExtra("TOSS_INFO", winner + " won the toss and elected to " + (electBat ? "bat" : "bowl") + " first");
        i.putExtra("IS_TEST", true);
        i.putExtra("TEST_DAYS", days);
        i.putExtra("TEST_OPD", opd);
        startActivity(i);
        finish();
    }

    // ── UI helpers ─────────────────────────────────────────────────────
    private TextView chip(String t, boolean on, View.OnClickListener l) {
        TextView v = text(t, 13, on ? "#FFFFFF" : "#334155", true);
        v.setGravity(Gravity.CENTER);
        v.setSingleLine(true);
        v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        v.setBackground(round(on ? "#2563EB" : "#F8FAFC", 12, on ? null : "#E2E8F0"));
        v.setPadding(dp(6), dp(10), dp(6), dp(10));
        v.setOnClickListener(l);
        return v;
    }

    private LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(3), 0, dp(3), 0);
        return lp;
    }

    private AutoCompleteTextView field(String hint) {
        AutoCompleteTextView e = new AutoCompleteTextView(this);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setTextSize(15);
        e.setBackground(round("#F8FAFC", 12, "#E2E8F0"));
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        return e;
    }

    private TextView label(String s, int icon) {
        TextView t = text(s, 15, "#0F172A", true);
        UiIcons.setStart(t, icon, 0xFF2563EB, 18, 8);
        return t;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round("#FFFFFF", 18, "#E2E8F0"));
        c.setPadding(dp(16), dp(14), dp(16), dp(16));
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

    private LinearLayout.LayoutParams full(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(top), 0, 0);
        return lp;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
