package com.cricketscorez.proapp;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class PlayerSelectionActivity extends Activity {

    ImageView btnBack;
    Button btnStartInnings;
    EditText etStriker, etNonStriker, etBowler;

    String team1, team2, overs, tossWinner, tossDecision;
    boolean isSecondInnings = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player_selection);

        Intent intent = getIntent();

        // সব extras সবসময় পড়া হচ্ছে
        isSecondInnings = intent.getBooleanExtra("IS_SECOND_INNINGS", false);
        team1        = intent.getStringExtra("TEAM_1");
        team2        = intent.getStringExtra("TEAM_2");
        overs        = intent.getStringExtra("TOTAL_OVERS");
        tossWinner   = intent.getStringExtra("TOSS_WINNER");
        tossDecision = intent.getStringExtra("TOSS_DECISION");

        // 1st innings হলে team/overs null-check
        if (!isSecondInnings) {
            if (team1 == null || team2 == null || overs == null) {
                Toast.makeText(this,
                        "Match data missing. Please restart the match setup.",
                        Toast.LENGTH_LONG).show();
                finish();
                return;
            }
        }

        btnBack          = findViewById(R.id.btnBack);
        btnStartInnings  = findViewById(R.id.btnStartInnings);
        etStriker        = findViewById(R.id.etStriker);
        etNonStriker     = findViewById(R.id.etNonStriker);
        etBowler         = findViewById(R.id.etBowler);

        btnStartInnings.setText(isSecondInnings ? "Start 2nd Innings" : "Start Match");
        if (intent.getStringExtra("BUTTON_LABEL") != null) btnStartInnings.setText(intent.getStringExtra("BUTTON_LABEL"));
        getWindow().setStatusBarColor(Color.WHITE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        setupHeaderAndSquadChips(intent);

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isSecondInnings) setResult(RESULT_CANCELED);
                finish();
            }
        });

        btnStartInnings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final String s  = etStriker.getText().toString().trim();
                final String ns = etNonStriker.getText().toString().trim();
                final String b  = etBowler.getText().toString().trim();

                if (s.isEmpty() || ns.isEmpty() || b.isEmpty()) {
                    Toast.makeText(PlayerSelectionActivity.this,
                            "Enter all player names", Toast.LENGTH_SHORT).show();
                    return;
                }

                if (isSecondInnings) {
                    // 2nd Innings: শুধু player names ফেরত পাঠানো
                    Intent resultIntent = new Intent();
                    resultIntent.putExtra("STRIKER",     s);
                    resultIntent.putExtra("NON_STRIKER", ns);
                    resultIntent.putExtra("BOWLER",      b);
                    setResult(RESULT_OK, resultIntent);
                    finish();
                } else {
                    // 1st innings এ আসলেই checkTournamentAndStart call করা
                    checkTournamentAndStart(s, ns, b);
                }
            }
        });
    }

    // 🔥 Premium Tournament Dialog Update
    private void checkTournamentAndStart(final String striker,
                                         final String nonStriker,
                                         final String bowler) {
        if (team1 == null || team2 == null || overs == null) {
            Toast.makeText(this, "Match data missing. Please restart the match setup.", Toast.LENGTH_LONG).show();
            return;
        }
        // Test match — টুর্নামেন্ট fixture নয়, সরাসরি শুরু
        if (getIntent().getBooleanExtra("IS_TEST", false)) {
            launchMainActivity(striker, nonStriker, bowler, false, "");
            return;
        }

        SharedPreferences tourPrefs = getSharedPreferences("TournamentData", MODE_PRIVATE);
        String data = tourPrefs.getString("ALL_DATA", "");

        boolean foundMatch = false;
        String matchId = "";

        if (!data.isEmpty()) {
            try {
                JSONObject mainObj = new JSONObject(data);
                List<String> tourTeams = getTournamentTeamsList(mainObj);

                // ✅ FIX: সব স্টেজ চেক করা — Group, QF, SF, Final
                String[][] stages = {
                    {"MatchesGroup", "GroupMatch_"},
                    {"MatchesQF",    "QFMatch_"},
                    {"MatchesSF",    "SFMatch_"},
                    {"MatchesFinal", "FinalMatch_"}
                };

                // আগে খেলা হয়ে গেছে এমন ফিক্সচার বাদ — একই দুই দল পরে আবার (যেমন ফাইনালে) মুখোমুখি হলে ঠিক ম্যাচটা ধরা হয়
                JSONObject playedRes;
                try { playedRes = new JSONObject(getSharedPreferences("TournamentResult", MODE_PRIVATE).getString("RESULT_DATA", "{}")); }
                catch (Exception ex) { playedRes = new JSONObject(); }
                outer:
                for (String[] stage : stages) {
                    JSONArray stageMatches = mainObj.optJSONArray(stage[0]);
                    if (stageMatches == null) continue;
                    for (int i = 0; i < stageMatches.length(); i++) {
                        JSONObject m = stageMatches.getJSONObject(i);
                        int idx1 = m.getInt("team1_idx");
                        int idx2 = m.getInt("team2_idx");
                        // idx 0 = "Select Team" placeholder — skip unset fixtures
                        if (idx1 == 0 || idx2 == 0) continue;
                    if (idx1 >= tourTeams.size() || idx2 >= tourTeams.size()) continue;
                        String t1 = tourTeams.get(idx1);
                        String t2 = tourTeams.get(idx2);

                        if (KnockoutEngine.played(playedRes.optJSONObject(stage[1] + i))) continue;
                        if ((team1.equalsIgnoreCase(t1) && team2.equalsIgnoreCase(t2)) ||
                            (team1.equalsIgnoreCase(t2) && team2.equalsIgnoreCase(t1))) {
                            foundMatch = true;
                            matchId = stage[1] + i;
                            break outer;
                        }
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        if (foundMatch) {
            final String finalMatchId = matchId;
            final Dialog dialog = new Dialog(this);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            
            LinearLayout container = new LinearLayout(this);
            container.setOrientation(LinearLayout.VERTICAL);
            container.setPadding(40, 50, 40, 40);
            container.setGravity(Gravity.CENTER_HORIZONTAL);
            
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.WHITE);
            bg.setCornerRadius(40);
            container.setBackground(bg);

            container.addView(UiIcons.badge(this, R.drawable.ic_ui_trophy, Color.parseColor("#F59E0B"), 64, 30, 20));

            TextView title = new TextView(this);
            title.setText("Tournament Match");
            title.setTextSize(18);
            title.setTypeface(null, Typeface.BOLD);
            title.setTextColor(Color.parseColor("#1E293B"));
            title.setPadding(0, 20, 0, 10);
            title.setGravity(Gravity.CENTER);
            container.addView(title);

            TextView msg = new TextView(this);
            msg.setText("This match matches a tournament fixture. Do you want to play it as a tournament match?");
            msg.setGravity(Gravity.CENTER);
            msg.setTextColor(Color.parseColor("#64748B"));
            msg.setPadding(0, 0, 0, 40);
            container.addView(msg);

            LinearLayout bRow = new LinearLayout(this);
            bRow.setOrientation(LinearLayout.HORIZONTAL);
            
            Button btnNo = new Button(this);
            btnNo.setText("Normal Match");
            btnNo.setAllCaps(false);
            btnNo.setTextColor(Color.parseColor("#64748B"));
            btnNo.setBackgroundColor(Color.TRANSPARENT);
            LinearLayout.LayoutParams lpNo = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lpNo.setMargins(0, 0, 10, 0);
            btnNo.setLayoutParams(lpNo);
            btnNo.setOnClickListener(v -> {
                dialog.dismiss();
                launchMainActivity(striker, nonStriker, bowler, false, "");
            });

            Button btnYes = new Button(this);
            btnYes.setText("Yes, Play");
            btnYes.setAllCaps(false);
            btnYes.setTextColor(Color.WHITE);
            GradientDrawable btnBg = new GradientDrawable();
            btnBg.setColor(Color.parseColor("#2563EB"));
            btnBg.setCornerRadius(20);
            btnYes.setBackground(btnBg);
            btnYes.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            btnYes.setOnClickListener(v -> {
                dialog.dismiss();
                launchMainActivity(striker, nonStriker, bowler, true, finalMatchId);
            });

            bRow.addView(btnNo);
            bRow.addView(btnYes);
            container.addView(bRow);

            dialog.setContentView(container);
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
                int width = (int)(getResources().getDisplayMetrics().widthPixels * 0.85);
                dialog.getWindow().setLayout(width, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            }
            dialog.show();
        } else {
            launchMainActivity(striker, nonStriker, bowler, false, "");
        }
    }

    private void launchMainActivity(String s, String ns, String b,
                                    boolean isTour, String tourId) {
        // ✅ FIX: আগের সেভ করা পুরো রোস্টার (TeamManagerActivity থেকে) মুছে না ফেলে
        // merge করা হচ্ছে — শুধু নতুন নাম (যদি রোস্টারে না থাকে) যোগ হবে
        ArrayList<String> p1 = mergePlayerIntoRoster(team1, s, ns);
        ArrayList<String> p2 = mergePlayerIntoRoster(team2, b);
        DataManager.saveTeam(getApplicationContext(), team1, p1);
        DataManager.saveTeam(getApplicationContext(), team2, p2);

        // ✅ Firebase-এ teams/{teamId}/players সিঙ্ক করা — viewer অ্যাপ/ওয়েবসাইট
        // থেকে টিমের পূর্ণাঙ্গ প্লেয়ার লিস্ট দেখা যাবে
        FirebaseSync.upsertTeam(team1, p1);
        FirebaseSync.upsertTeam(team2, p2);

        Intent i = new Intent(PlayerSelectionActivity.this, MainActivity.class);
        i.putExtra("TEAM_1",              team1);
        i.putExtra("TEAM_2",              team2);
        i.putExtra("TOTAL_OVERS",         overs);
        i.putExtra("TOSS_WINNER",         tossWinner);
        i.putExtra("TOSS_DECISION",       tossDecision);
        i.putExtra("STRIKER",             s);
        i.putExtra("NON_STRIKER",         ns);
        i.putExtra("BOWLER",              b);
        i.putExtra("IS_TOURNAMENT",       isTour);
        i.putExtra("TOURNAMENT_MATCH_ID", tourId);
        Intent src = getIntent();
        if (src.getBooleanExtra("IS_TEST", false)) {
            i.putExtra("IS_TEST", true);
            i.putExtra("TEST_DAYS", src.getIntExtra("TEST_DAYS", 5));
            i.putExtra("TEST_OPD", src.getIntExtra("TEST_OPD", 90));
            i.putExtra("TOSS_INFO", src.getStringExtra("TOSS_INFO"));
        }
        startActivity(i);
        finish();
    }

    // ── Header text + squad quick-pick chips ───────────────────────────────
    private void setupHeaderAndSquadChips(Intent intent) {
        String batTeam = intent.getStringExtra("BATTING_TEAM");
        String bowlTeam = intent.getStringExtra("BOWLING_TEAM");
        if (batTeam == null && team1 != null && team2 != null && tossWinner != null) {
            boolean winnerBats = tossDecision == null || tossDecision.toLowerCase().startsWith("bat");
            String other = tossWinner.equalsIgnoreCase(team1) ? team2 : team1;
            batTeam  = winnerBats ? tossWinner : other;
            bowlTeam = winnerBats ? other : tossWinner;
        }
        TextView tvTitle = findViewById(R.id.tvSelTitle);
        TextView tvSub   = findViewById(R.id.tvSelSubtitle);
        TextView tvStep  = findViewById(R.id.tvSelStep);
        if (isSecondInnings) {
            if (tvTitle != null) tvTitle.setText("2nd Innings");
            if (tvStep != null) tvStep.setText("Innings 2");
        }
        if (tvSub != null && batTeam != null && bowlTeam != null) {
            tvSub.setText(batTeam + " batting · " + bowlTeam + " bowling");
        }
        TextView tvBat = findViewById(R.id.tvBatTeam);
        TextView tvBowl = findViewById(R.id.tvBowlTeam);
        if (tvBat != null && batTeam != null) { tvBat.setText(batTeam); tvBat.setVisibility(View.VISIBLE); }
        if (tvBowl != null && bowlTeam != null) { tvBowl.setText(bowlTeam); tvBowl.setVisibility(View.VISIBLE); }

        boolean any = false;
        any |= fillChips(R.id.chipsBatting, R.id.chipsBattingScroll, batTeam, true);
        any |= fillChips(R.id.chipsBowling, R.id.chipsBowlingScroll, bowlTeam, false);
        View hint = findViewById(R.id.tvSquadHint);
        if (hint != null) hint.setVisibility(any ? View.VISIBLE : View.GONE);
    }

    private boolean fillChips(int containerId, int scrollId, String team, final boolean batting) {
        if (team == null) return false;
        ArrayList<String> squad = DataManager.getPlayers(this, team);
        LinearLayout box = findViewById(containerId);
        View scroll = findViewById(scrollId);
        if (squad == null || squad.isEmpty() || box == null || scroll == null) return false;
        scroll.setVisibility(View.VISIBLE);
        float d = getResources().getDisplayMetrics().density;
        for (final String name : squad) {
            TextView chip = new TextView(this);
            chip.setText(name);
            chip.setTextSize(13);
            chip.setTypeface(null, Typeface.BOLD);
            chip.setTextColor(Color.parseColor("#334155"));
            chip.setBackgroundResource(R.drawable.bg_chip_role);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding((int) (10 * d), 0, (int) (12 * d), 0);
            UiIcons.setStart(chip, R.drawable.ic_ui_user, Color.parseColor("#94A3B8"), 14, 6);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, (int) (36 * d));
            lp.setMargins(0, 0, (int) (8 * d), 0);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                if (batting) {
                    String s1 = etStriker.getText().toString().trim();
                    String s2 = etNonStriker.getText().toString().trim();
                    if (name.equalsIgnoreCase(s1) || name.equalsIgnoreCase(s2)) {
                        Toast.makeText(this, name + " already selected", Toast.LENGTH_SHORT).show();
                    } else if (s1.isEmpty()) etStriker.setText(name);
                    else etNonStriker.setText(name);
                } else {
                    etBowler.setText(name);
                }
            });
            box.addView(chip);
        }
        return true;
    }

    // ✅ NEW: বিদ্যমান রোস্টারের সাথে নতুন নাম merge করে (duplicate ছাড়া)
    private ArrayList<String> mergePlayerIntoRoster(String teamName, String... newNames) {
        ArrayList<String> roster = DataManager.getPlayers(getApplicationContext(), teamName);
        if (roster == null) roster = new ArrayList<>();
        for (String name : newNames) {
            if (name == null || name.trim().isEmpty()) continue;
            boolean exists = false;
            for (String existing : roster) {
                if (existing.trim().equalsIgnoreCase(name.trim())) { exists = true; break; }
            }
            if (!exists) roster.add(name.trim());
        }
        return roster;
    }

    private List<String> getTournamentTeamsList(JSONObject mainObj) throws Exception {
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
}
