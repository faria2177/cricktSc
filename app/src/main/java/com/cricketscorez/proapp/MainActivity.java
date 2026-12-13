package com.cricketscorez.proapp;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Typeface;
import android.view.ViewGroup;
import android.view.Window;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import android.util.Log;
import com.cricketscorez.proapp.api.ApiClient;
import com.cricketscorez.proapp.api.ApiInterface;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import java.util.Map;

// 🔥 Live Score Firebase Manager
import com.cricketscorez.proapp.LiveScoreManager;

public class MainActivity extends Activity {

    // Views
    TextView tvMatchTitle, tvTotalScore, tvOvers, tvCRR, tvBattingTeam, tvRRR, tvMatchEquation;
    TextView tvStrikerName, tvNonStrikerName, tvBowlerName;
    TextView tvExtrasDetail, tvPartnership;
    LinearLayout layoutThisOver;

    // Stats Views
    TextView tvStrikerRuns, tvStrikerBalls, tvStriker4s, tvStriker6s, tvStrikerSR;
    TextView tvNonStrikerRuns, tvNonStrikerBalls, tvNonStriker4s, tvNonStriker6s, tvNonStrikerSR;
    TextView tvBowlerOvers, tvBowlerMaidens, tvBowlerRuns, tvBowlerWickets, tvBowlerER;

    // Buttons
    ImageView btnBack;
    Button btnUndo, btnSwap, btnPenalty, btnRetire, btnInjured;

    // UPDATED BUTTONS
    Button btnAnalysis, btnCompare, btnLiveCommentary, btnLiveScoreboard; 

    // Checkboxes
    CheckBox cbWide, cbNoBall, cbByes, cbLegByes, cbWicket;

    private Button[] runButtons = new Button[7];
    MatchData matchData;

    // Request Codes
    private static final int REQUEST_CODE_NEW_BOWLER = 1;
    private static final int REQUEST_CODE_NEW_BATSMAN = 2;
    private static final int REQUEST_CODE_WICKET_FALL = 3;
    private static final int REQUEST_CODE_BATSMAN_RETIRE = 4;
    private static final int REQUEST_CODE_BOWLER_INJURED = 5;
    private static final int REQUEST_CODE_SECOND_INNINGS = 10;
    private static final int REQUEST_CODE_TEST_INNINGS = 31;
    /** Test: পরের ইনিংসে যে দল ব্যাট করবে / follow-on কিনা (অপেক্ষমাণ) */
    private String pendingTestBatting = null;
    private boolean pendingTestFollowOn = false, pendingTestDeclared = false;

    // Data
    private String strikerName;
    private String nonStrikerName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        ThemeManager.applyStatusBar(this);

        // --- 1. Initialize Views ---
        btnBack = findViewById(R.id.btnBack);
        btnUndo = findViewById(R.id.btnUndo);
        btnSwap = findViewById(R.id.btnSwap);
        btnPenalty = findViewById(R.id.btnPenalty);
        btnRetire = findViewById(R.id.btnRetire);
        btnInjured = findViewById(R.id.btnInjured);
        btnAnalysis = findViewById(R.id.btnAnalysis);
        btnCompare = findViewById(R.id.btnCompare);
        btnLiveCommentary = findViewById(R.id.btnLiveCommentary);
        btnLiveScoreboard = findViewById(R.id.btnLiveScoreboard); 
        // আধুনিক আইকন + লেখা (Ball by Ball / Full Scorecard)
        btnLiveCommentary.setAllCaps(false);
        btnLiveScoreboard.setAllCaps(false);
        UiIcons.setInline(btnLiveCommentary, R.drawable.ic_ui_activity, btnLiveCommentary.getCurrentTextColor(), 16, "Ball by Ball");
        UiIcons.setInline(btnLiveScoreboard, R.drawable.ic_ui_clipboard, btnLiveScoreboard.getCurrentTextColor(), 16, "Full Scorecard");

        layoutThisOver = findViewById(R.id.layoutThisOver);

        tvMatchTitle = findViewById(R.id.tvMatchTitle);
        tvBattingTeam = findViewById(R.id.tvBattingTeam);
        tvRRR = findViewById(R.id.tvRRR);
        tvMatchEquation = findViewById(R.id.tvMatchEquation);
        tvTotalScore = findViewById(R.id.tvTotalScore);
        tvOvers = findViewById(R.id.tvOvers);
        tvCRR = findViewById(R.id.tvCRR);
        tvStrikerName = findViewById(R.id.tvStrikerName);
        tvNonStrikerName = findViewById(R.id.tvNonStrikerName);
        tvBowlerName = findViewById(R.id.tvBowlerName);
        tvExtrasDetail = findViewById(R.id.tvExtrasDetail);
        tvPartnership = findViewById(R.id.tvPartnership);

        tvStrikerRuns = findViewById(R.id.tvStrikerRuns); tvStrikerBalls = findViewById(R.id.tvStrikerBalls); tvStriker4s = findViewById(R.id.tvStriker4s); tvStriker6s = findViewById(R.id.tvStriker6s); tvStrikerSR = findViewById(R.id.tvStrikerSR);
        tvNonStrikerRuns = findViewById(R.id.tvNonStrikerRuns); tvNonStrikerBalls = findViewById(R.id.tvNonStrikerBalls); tvNonStriker4s = findViewById(R.id.tvNonStriker4s); tvNonStriker6s = findViewById(R.id.tvNonStriker6s); tvNonStrikerSR = findViewById(R.id.tvNonStrikerSR);
        tvBowlerOvers = findViewById(R.id.tvBowlerOvers); tvBowlerMaidens = findViewById(R.id.tvBowlerMaidens); tvBowlerRuns = findViewById(R.id.tvBowlerRuns); tvBowlerWickets = findViewById(R.id.tvBowlerWickets); tvBowlerER = findViewById(R.id.tvBowlerER);

        cbWide = findViewById(R.id.cbWide); cbNoBall = findViewById(R.id.cbNoBall); cbByes = findViewById(R.id.cbByes); cbLegByes = findViewById(R.id.cbLegByes); cbWicket = findViewById(R.id.cbWicket);

        // ✅ Extra Checkboxes Mutual Exclusion: এক ধরনের Extra সিলেক্ট করলে অন্যগুলো অটো আনচেক হবে
        cbWide.setOnCheckedChangeListener((btn, isChecked) -> {
            if (isChecked) { cbNoBall.setChecked(false); cbByes.setChecked(false); cbLegByes.setChecked(false); }
        });
        cbNoBall.setOnCheckedChangeListener((btn, isChecked) -> {
            if (isChecked) { cbWide.setChecked(false); cbByes.setChecked(false); cbLegByes.setChecked(false); }
        });
        cbByes.setOnCheckedChangeListener((btn, isChecked) -> {
            if (isChecked) { cbWide.setChecked(false); cbNoBall.setChecked(false); cbLegByes.setChecked(false); }
        });
        cbLegByes.setOnCheckedChangeListener((btn, isChecked) -> {
            if (isChecked) { cbWide.setChecked(false); cbNoBall.setChecked(false); cbByes.setChecked(false); }
        });

        // ✅ FIX #1: AppSettings থেকে Keep Screen On ও Show Run Rate apply করা হচ্ছে।
        // AppSettingsActivity-তে ব্যবহারকারী যা সেভ করেছে, এখানে সেটি কার্যকর হবে।
        SharedPreferences appPrefs = getSharedPreferences("AppSettings", MODE_PRIVATE);
        if (appPrefs.getBoolean("KEEP_SCREEN_ON", false)) {
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        boolean showRunRate = appPrefs.getBoolean("SHOW_RUN_RATE", true);
        if (tvCRR != null) tvCRR.setVisibility(showRunRate ? View.VISIBLE : View.GONE);

        // --- MATCH SETUP ---
        if (getIntent().hasExtra("RESUME_MATCH_DATA")) {
            matchData = (MatchData) getIntent().getSerializableExtra("RESUME_MATCH_DATA");
            strikerName = matchData.strikerName;
            nonStrikerName = matchData.nonStrikerName;
            Toast.makeText(this, "Match Resumed!", Toast.LENGTH_SHORT).show();
        } else {
            Intent intent = getIntent();
            String team1 = intent.getStringExtra("TEAM_1");
            String team2 = intent.getStringExtra("TEAM_2");
            String totalOvers = intent.getStringExtra("TOTAL_OVERS");
            strikerName = intent.getStringExtra("STRIKER");
            nonStrikerName = intent.getStringExtra("NON_STRIKER");
            String bowler = intent.getStringExtra("BOWLER");

            matchData = new MatchData(team1, team2, totalOvers);
            MatchRules.applyTo(this, matchData);   // Advanced match settings (players, no ball, wide)
            matchData.strikerName = strikerName;
            matchData.nonStrikerName = nonStrikerName;
            matchData.switchBowler(intent.getStringExtra("BOWLER"));
            // 🔥 FIX: TOSS_INFO বা TOSS_WINNER+TOSS_DECISION দুটো থেকেই tossMessage সেট করা হচ্ছে
            String tossInfo = intent.getStringExtra("TOSS_INFO");
            if (tossInfo == null || tossInfo.isEmpty()) {
                String tossWinner   = intent.getStringExtra("TOSS_WINNER");
                String tossDecision = intent.getStringExtra("TOSS_DECISION");
                if (tossWinner != null && tossDecision != null) {
                    tossInfo = tossWinner + " won the toss and elected to " + tossDecision.toLowerCase() + " first";
                }
            }
            if (tossInfo != null && !tossInfo.isEmpty()) {
                matchData.tossMessage = tossInfo;
            }

            boolean isTestIntent = intent.getBooleanExtra("IS_TEST", false);
            if (isTestIntent) {
                matchData.test = new TestMatch(intent.getIntExtra("TEST_DAYS", 5),
                        intent.getIntExtra("TEST_OPD", 90), team1, team2);
                matchData.currentTestBatting = team1;
                matchData.isTournamentMatch = false;
            } else

            // ✅ FIX: PlayerSelectionActivity থেকে IS_TOURNAMENT intent পড়া হচ্ছে।
            // যদি সেখান থেকে সিদ্ধান্ত আসে (হ্যাঁ/না), তাহলে আর popup দেখাবে না।
            // যদি IS_TOURNAMENT extra না থাকে (পুরোনো flow), তাহলে নিজে চেক করবে।
            if (intent.hasExtra("IS_TOURNAMENT")) {
                boolean isTour = intent.getBooleanExtra("IS_TOURNAMENT", false);
                String tourMatchId = intent.getStringExtra("TOURNAMENT_MATCH_ID");
                if (isTour && tourMatchId != null && !tourMatchId.isEmpty()) {
                    matchData.isTournamentMatch = true;
                    matchData.tournamentMatchId = tourMatchId;
                    Toast.makeText(this,
                        "🏆 Tournament Match! Point Table & Rankings will auto-update.",
                        Toast.LENGTH_LONG).show();
                } else {
                    matchData.isTournamentMatch = false;
                }
            } else {
                // Intent-এ IS_TOURNAMENT নেই — নিজে fixture চেক করে popup দেখাবে
                checkForTournamentFixture();
            }
        }
        tvMatchTitle.setText(matchData.team1Name + " v/s " + matchData.team2Name + (matchData.isTest() ? "  ·  Test" : ""));
        if (matchData.isTest() && btnCompare != null) btnCompare.setText("☰ Test options");
        tvStrikerName.setText(matchData.strikerName + " *");
        tvNonStrikerName.setText(matchData.nonStrikerName);
        tvBowlerName.setText(matchData.currentBowlerName);

        // 🔥 LIVE SCORE: Match শুরু হলে Firebase LiveScoreManager init করুন
        LiveScoreManager.getInstance().initMatch(matchData);

        updateScoreboardDisplay();
        setRunButtonListeners();

        // --- 3. Listeners ---
        btnUndo.setOnClickListener(v -> {
            // ✅ FIX: আগে ballHistory.isEmpty() চেক করা হতো, যা শুধুমাত্র
            // ম্যানুয়াল সোয়াপ (কোনো নতুন বল ছাড়া) undo করার প্রয়োজনটা
            // মিস করত। এখন নতুন snapshot-ভিত্তিক undo stack (canUndo())
            // দিয়ে চেক করা হচ্ছে, যা বোলিং/ব্যাটিং/এক্সট্রা/পার্টনারশিপ/
            // সোয়াপ — সব ধরনের undo-যোগ্য action ঠিকভাবে ধরে।
            if (!matchData.canUndo()) {
                Toast.makeText(MainActivity.this, "Nothing to undo.", Toast.LENGTH_SHORT).show();
                return;
            }
            showPremiumUndoDialog();
        });
        btnSwap.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { matchData.recordManualSwap(); swapBatsmenNames(); updateScoreboardDisplay(); } });
        btnPenalty.setOnClickListener(v -> showPremiumPenaltyDialog());
			
        btnBack.setOnClickListener(new View.OnClickListener() {
				@Override 
				public void onClick(View v) { 
					onBackPressed(); 
				} 
			});

        btnLiveCommentary.setOnClickListener(new View.OnClickListener() {
				@Override public void onClick(View v) {
					Intent i = new Intent(MainActivity.this, LiveCommentaryActivity.class);
					i.putExtra("MATCH_DATA", matchData);
					startActivity(i);
				}
			});

        btnLiveScoreboard.setOnClickListener(new View.OnClickListener() {
				@Override public void onClick(View v) {
					if (matchData.isTest()) {
						Intent ti = new Intent(MainActivity.this, TestScorecardActivity.class);
						ti.putExtra("MATCH_DATA", matchData);
						startActivity(ti);
						return;
					}
					Intent i = new Intent(MainActivity.this, ScorecardActivity.class);
					i.putExtra("MATCH_DATA", matchData);
					i.putExtra("TEAM_1", matchData.teamBattingFirst); 
					i.putExtra("TEAM_2", matchData.teamBattingSecond);
					startActivity(i);
				}
			});

        btnAnalysis.setOnClickListener(new View.OnClickListener() {
				@Override public void onClick(View v) {
					Intent i = new Intent(MainActivity.this, AnalysisActivity.class);
					i.putExtra("TEAM_1_NAME", matchData.teamBattingFirst);
					i.putExtra("TEAM_2_NAME", matchData.teamBattingSecond);
					i.putExtra("TOTAL_OVERS", matchData.totalOvers);

					if (!matchData.isSecondInnings) {
						i.putIntegerArrayListExtra("INN1_DATA", matchData.getCumulativeRunsPerOver());
					} else {
						i.putIntegerArrayListExtra("INN1_DATA", matchData.runRateInn1);
						i.putIntegerArrayListExtra("INN2_DATA", matchData.getCumulativeRunsPerOver());
					}
					startActivity(i);
				}
			});

		btnCompare.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					if (matchData.isTest()) { showTestOptions(); return; }
					if (matchData.ballHistory.isEmpty() && !matchData.isSecondInnings) {
						Toast.makeText(MainActivity.this, "Not enough match data yet", Toast.LENGTH_SHORT).show();
						return;
					}

					Intent intent = new Intent(MainActivity.this, CompareActivity.class);
					intent.putExtra("TEAM_1", matchData.teamBattingFirst);
					intent.putExtra("TEAM_2", matchData.teamBattingSecond);
					intent.putExtra("TOTAL_OVERS", matchData.totalOvers); 

					if (!matchData.isSecondInnings) {
						intent.putIntegerArrayListExtra("INN1_DATA", matchData.getCumulativeRunsPerOver());
						intent.putIntegerArrayListExtra("INN1_WICKET_DATA", matchData.getCumulativeWicketsPerOver());
					} else {
						intent.putIntegerArrayListExtra("INN1_DATA", matchData.runRateInn1);
						intent.putIntegerArrayListExtra("INN1_WICKET_DATA", matchData.wicketsInn1);
						intent.putIntegerArrayListExtra("INN2_DATA", matchData.getCumulativeRunsPerOver());
						intent.putIntegerArrayListExtra("INN2_WICKET_DATA", matchData.getCumulativeWicketsPerOver());
					}

					intent.putExtra("T1_SIXES", matchData.isSecondInnings ? matchData.inn1Sixes : matchData.getSixesCount());
					intent.putExtra("T1_FOURS", matchData.isSecondInnings ? matchData.inn1Fours : matchData.getFoursCount());
					intent.putExtra("T1_DOTS", matchData.isSecondInnings ? matchData.inn1Dots : matchData.getDotsCount());
					intent.putExtra("T1_EXTRAS", matchData.isSecondInnings ? matchData.inn1ExtrasTotal : matchData.getTotalExtras());
					intent.putExtra("T1_BALLS", matchData.isSecondInnings ? matchData.getInn1LegalBalls() : matchData.ballsBowled);
					if (matchData.isSecondInnings) intent.putExtra("T2_BALLS", matchData.ballsBowled);

					if (matchData.isSecondInnings) {
						intent.putExtra("T2_SIXES", matchData.getSixesCount());
						intent.putExtra("T2_FOURS", matchData.getFoursCount());
						intent.putExtra("T2_DOTS", matchData.getDotsCount());
						intent.putExtra("T2_EXTRAS", matchData.getTotalExtras());
					}

					startActivity(intent);
				}
			});

        btnRetire.setOnClickListener(v -> showPremiumRetireDialog());

        btnInjured.setOnClickListener(v -> showPremiumInjuredDialog());
    }

    // =================================================================================
    // 🔥 NEW TOURNAMENT AUTOMATION METHODS 🔥
    // =================================================================================

    // ১. ম্যাচ শুরু করার সময় ফিক্সচার চেক করে পপআপ দেখানো
    // ১. ম্যাচ শুরুতে সকল ফিক্সচার স্টেজ চেক করে পপআপ দেখানো
    private void checkForTournamentFixture() {
        SharedPreferences tourPrefs = getSharedPreferences("TournamentData", MODE_PRIVATE);
        String data = tourPrefs.getString("ALL_DATA", "");
        if (data.isEmpty()) return;

        try {
            JSONObject mainObj = new JSONObject(data);
            List<String> tourTeams = getTeamsFromTourData(mainObj);

            // সব ফিক্সচার স্টেজ চেক করা: Group, QF, SF, Final
            String[][] stages = {
                {"MatchesGroup", "GroupMatch_"},
                {"MatchesQF",    "QFMatch_"},
                {"MatchesSF",    "SFMatch_"},
                {"MatchesFinal", "FinalMatch_"}
            };

            boolean found = false;
            String foundMatchId = "";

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
                    // idx 0 = "Select Team" placeholder — unset fixture, skip
                    if (idx1 == 0 || idx2 == 0) continue;
                    if (idx1 >= tourTeams.size() || idx2 >= tourTeams.size()) continue;
                    String t1 = tourTeams.get(idx1);
                    String t2 = tourTeams.get(idx2);
                    if (KnockoutEngine.played(playedRes.optJSONObject(stage[1] + i))) continue;
                    if ((matchData.team1Name.equalsIgnoreCase(t1) && matchData.team2Name.equalsIgnoreCase(t2)) ||
                        (matchData.team1Name.equalsIgnoreCase(t2) && matchData.team2Name.equalsIgnoreCase(t1))) {
                        found = true;
                        foundMatchId = stage[1] + i;
                        break outer;
                    }
                }
            }

            if (found) {
                final String finalId = foundMatchId;
                showTournamentMatchPopup(finalId);
            }
        } catch (Exception e) { e.printStackTrace(); }
    }

    // 🔥 PREMIUM TOURNAMENT MATCH POPUP
    private void showTournamentMatchPopup(final String matchId) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(false);

        // ── Root container ──────────────────────────────────────────────
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        GradientDrawable rootBg = new GradientDrawable();
        rootBg.setColor(Color.parseColor("#FFFFFF"));
        rootBg.setCornerRadius(dp(24));
        root.setBackground(rootBg);
        root.setClipToOutline(true);

        // ── Top gradient header ─────────────────────────────────────────
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(android.view.Gravity.CENTER);
        header.setPadding(dp(24), dp(28), dp(24), dp(22));
        GradientDrawable headerBg = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{Color.parseColor("#1D4ED8"), Color.parseColor("#2563EB")}
        );
        headerBg.setCornerRadii(new float[]{dp(24),dp(24),dp(24),dp(24),0,0,0,0});
        header.setBackground(headerBg);

        // Trophy icon with glow circle
        LinearLayout iconCircle = new LinearLayout(this);
        iconCircle.setGravity(android.view.Gravity.CENTER);
        int circleSize = dp(72);
        LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(circleSize, circleSize);
        iconCircle.setLayoutParams(icLp);
        GradientDrawable circleBg = new GradientDrawable();
        circleBg.setShape(GradientDrawable.OVAL);
        circleBg.setColor(Color.parseColor("#33FFFFFF"));
        iconCircle.setBackground(circleBg);

        TextView tvTrophy = new TextView(this);
        tvTrophy.setText("🏆");
        tvTrophy.setTextSize(32);
        tvTrophy.setGravity(android.view.Gravity.CENTER);
        iconCircle.addView(tvTrophy);
        header.addView(iconCircle);

        // "TOURNAMENT MATCH" label
        TextView tvBadge = new TextView(this);
        tvBadge.setText("TOURNAMENT MATCH");
        tvBadge.setTextSize(11);
        tvBadge.setTypeface(null, android.graphics.Typeface.BOLD);
        tvBadge.setTextColor(Color.parseColor("#BFDBFE"));
        tvBadge.setLetterSpacing(0.15f);
        tvBadge.setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        badgeLp.setMargins(0, dp(12), 0, 0);
        tvBadge.setLayoutParams(badgeLp);
        header.addView(tvBadge);

        // Title
        TextView tvTitle = new TextView(this);
        tvTitle.setText("Match Found in Fixtures!");
        tvTitle.setTextSize(19);
        tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        titleLp.setMargins(0, dp(6), 0, 0);
        tvTitle.setLayoutParams(titleLp);
        header.addView(tvTitle);

        root.addView(header, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // ── Teams chip row ──────────────────────────────────────────────
        LinearLayout teamsRow = new LinearLayout(this);
        teamsRow.setOrientation(LinearLayout.HORIZONTAL);
        teamsRow.setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        trLp.setMargins(dp(20), dp(20), dp(20), 0);
        teamsRow.setLayoutParams(trLp);

        teamsRow.addView(makeTeamChip(matchData.team1Name));

        TextView tvVs = new TextView(this);
        tvVs.setText("VS");
        tvVs.setTextSize(12);
        tvVs.setTypeface(null, android.graphics.Typeface.BOLD);
        tvVs.setTextColor(Color.parseColor("#78909C"));
        tvVs.setPadding(dp(12), 0, dp(12), 0);
        tvVs.setGravity(android.view.Gravity.CENTER);
        teamsRow.addView(tvVs);

        teamsRow.addView(makeTeamChip(matchData.team2Name));
        root.addView(teamsRow);

        // ── Info message ────────────────────────────────────────────────
        LinearLayout infoBox = new LinearLayout(this);
        infoBox.setOrientation(LinearLayout.HORIZONTAL);
        infoBox.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        infoLp.setMargins(dp(20), dp(16), dp(20), 0);
        infoBox.setLayoutParams(infoLp);
        GradientDrawable infoBg = new GradientDrawable();
        infoBg.setColor(Color.parseColor("#F0FDF4"));
        infoBg.setStroke(dp(1), Color.parseColor("#BBF7D0"));
        infoBg.setCornerRadius(dp(12));
        infoBox.setBackground(infoBg);
        infoBox.setPadding(dp(14), dp(12), dp(14), dp(12));

        TextView tvInfoIcon = new TextView(this);
        tvInfoIcon.setText("ℹ️");
        tvInfoIcon.setTextSize(16);
        infoBox.addView(tvInfoIcon);

        TextView tvInfo = new TextView(this);
        tvInfo.setText("  Select Yes to auto-update Point Table, Results & Player Rankings after the match.");
        tvInfo.setTextSize(12.5f);
        tvInfo.setTextColor(Color.parseColor("#374151"));
        tvInfo.setLineSpacing(dp(3), 1f);
        infoBox.addView(tvInfo);
        root.addView(infoBox);

        // ── Divider ─────────────────────────────────────────────────────
        View divider = new View(this);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        divLp.setMargins(dp(20), dp(20), dp(20), 0);
        divider.setLayoutParams(divLp);
        divider.setBackgroundColor(Color.parseColor("#F1F5F9"));
        root.addView(divider);

        // ── Buttons row ─────────────────────────────────────────────────
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        brLp.setMargins(dp(16), dp(14), dp(16), dp(18));
        btnRow.setLayoutParams(brLp);

        // NO button
        Button btnNo = new Button(this);
        btnNo.setText("No, Skip");
        btnNo.setTextColor(Color.parseColor("#64748B"));
        btnNo.setTextSize(14);
        btnNo.setTypeface(null, android.graphics.Typeface.BOLD);
        btnNo.setAllCaps(false);
        GradientDrawable noBg = new GradientDrawable();
        noBg.setColor(Color.parseColor("#F1F5F9"));
        noBg.setCornerRadius(dp(14));
        btnNo.setBackground(noBg);
        LinearLayout.LayoutParams noLp = new LinearLayout.LayoutParams(0, dp(52), 1f);
        noLp.setMargins(0, 0, dp(8), 0);
        btnNo.setLayoutParams(noLp);
        btnNo.setOnClickListener(v -> {
            matchData.isTournamentMatch = false;
            dialog.dismiss();
            Toast.makeText(this, "Normal Match Started", Toast.LENGTH_SHORT).show();
        });

        // YES button
        Button btnYes = new Button(this);
        btnYes.setText("✓  Yes, It Is!");
        btnYes.setTextColor(Color.WHITE);
        btnYes.setTextSize(14);
        btnYes.setTypeface(null, android.graphics.Typeface.BOLD);
        btnYes.setAllCaps(false);
        GradientDrawable yesBg = new GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            new int[]{Color.parseColor("#1D4ED8"), Color.parseColor("#3B82F6")}
        );
        yesBg.setCornerRadius(dp(14));
        btnYes.setBackground(yesBg);
        LinearLayout.LayoutParams yesLp = new LinearLayout.LayoutParams(0, dp(52), 1.4f);
        yesLp.setMargins(dp(8), 0, 0, 0);
        btnYes.setLayoutParams(yesLp);
        btnYes.setOnClickListener(v -> {
            matchData.isTournamentMatch = true;
            matchData.tournamentMatchId = matchId;
            dialog.dismiss();
            Toast.makeText(this, "🏆 Tournament Match! Results will auto-update.", Toast.LENGTH_LONG).show();
        });

        btnRow.addView(btnNo);
        btnRow.addView(btnYes);
        root.addView(btnRow);

        dialog.setContentView(root);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(
                new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            int width = (int)(getResources().getDisplayMetrics().widthPixels * 0.88f);
            dialog.getWindow().setLayout(width, LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    // Helper: Team name chip card
    private LinearLayout makeTeamChip(String teamName) {
        LinearLayout chip = new LinearLayout(this);
        chip.setOrientation(LinearLayout.VERTICAL);
        chip.setGravity(android.view.Gravity.CENTER);
        chip.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
            LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        chip.setLayoutParams(lp);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#F8FAFC"));
        bg.setStroke(dp(1), Color.parseColor("#E2E8F0"));
        bg.setCornerRadius(dp(12));
        chip.setBackground(bg);

        TextView tvIcon = new TextView(this);
        tvIcon.setText("🏏");
        tvIcon.setTextSize(20);
        tvIcon.setGravity(android.view.Gravity.CENTER);
        chip.addView(tvIcon);

        TextView tvName = new TextView(this);
        tvName.setText(teamName);
        tvName.setTextSize(13);
        tvName.setTypeface(null, android.graphics.Typeface.BOLD);
        tvName.setTextColor(Color.parseColor("#1E293B"));
        tvName.setGravity(android.view.Gravity.CENTER);
        tvName.setMaxLines(1);
        tvName.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        nameLp.setMargins(0, dp(4), 0, 0);
        tvName.setLayoutParams(nameLp);
        chip.addView(tvName);

        return chip;
    }

    // ২. ফিক্সচার ডাটা থেকে টিমের লিস্ট বের করার হেল্পার মেথড
    private List<String> getTeamsFromTourData(JSONObject obj) throws Exception {
        List<String> list = new ArrayList<>();
        list.add("Select Team");
        if (obj.has("DynamicGroups")) {
            JSONArray grps = obj.getJSONArray("DynamicGroups");
            for (int i = 0; i < grps.length(); i++) {
                JSONArray tArr = grps.getJSONObject(i).getJSONArray("teams");
                for (int j = 0; j < tArr.length(); j++) list.add(tArr.getString(j));
            }
        }
        return list;
    }

    // ৩. ম্যাচ শেষে Point Table, Player Ranking ও Tournament Result auto-update
    /** "GroupMatch_3" → সেই fixture-এর team1-এর নাম (না পেলে null)। */
    private String fixtureTeam1(String matchId) {
        if (matchId == null) return null;
        try {
            String[][] map = {{"GroupMatch_", "MatchesGroup"}, {"QFMatch_", "MatchesQF"}, {"SFMatch_", "MatchesSF"}, {"FinalMatch_", "MatchesFinal"}};
            JSONObject mainObj = new JSONObject(getSharedPreferences("TournamentData", MODE_PRIVATE).getString("ALL_DATA", "{}"));
            for (String[] m : map) {
                if (!matchId.startsWith(m[0])) continue;
                int i = Integer.parseInt(matchId.substring(m[0].length()));
                JSONArray arr = mainObj.optJSONArray(m[1]);
                if (arr == null || i >= arr.length()) return null;
                int idx = arr.getJSONObject(i).optInt("team1_idx", 0);
                java.util.List<String> teams = FixturesActivity.canonicalTeams(mainObj);
                return (idx > 0 && idx < teams.size()) ? teams.get(idx) : null;
            }
        } catch (Exception ignored) {}
        return null;
    }

    private void updateTournamentAutomation() {
        if (!matchData.isTournamentMatch) return;

        try {
            // ════════════════════════════════════════════════════
            // STEP 1: Tournament Result সেভ করা
            // ════════════════════════════════════════════════════
            SharedPreferences resPrefs = getSharedPreferences("TournamentResult", MODE_PRIVATE);
            JSONObject resObj = new JSONObject(resPrefs.getString("RESULT_DATA", "{}"));

            String score1, score2;
            if (matchData.isSecondInnings) {
                score1 = (matchData.scoreInn1 != null && !matchData.scoreInn1.isEmpty())
                        ? matchData.scoreInn1
                        : matchData.teamBattingFirst + " score";
                score2 = matchData.totalRuns + "/" + matchData.totalWickets;
            } else {
                score1 = matchData.totalRuns + "/" + matchData.totalWickets;
                score2 = "0/0";
            }

            // ✅ FIX: NRR (Net Run Rate) সঠিকভাবে হিসাব করার জন্য প্রতিটি দল
            // আসলে কত ওভার খেলেছে তা এখানে সেভ করা হচ্ছে। নিয়ম হলো:
            //  - দল অল-আউট হলে বা পূর্ণ কোটার ওভার শেষ করলে → পূর্ণ allotted ওভার ধরতে হবে
            //  - কিন্তু চেজিং দল অল-আউট না হয়েই টার্গেট তাড়া করে জিতে গেলে →
            //    তারা আসলে যত ওভার খেলেছে (partial), শুধু সেটাই ধরতে হবে —
            //    পূর্ণ কোটা ধরলে NRR ভুল হিসাব হয়।
            double totalOversAllotted;
            try { totalOversAllotted = Double.parseDouble(matchData.totalOvers); }
            catch (Exception e) { totalOversAllotted = 20.0; }

            double overs1 = totalOversAllotted; // ১ম ইনিংস সবসময় অল-আউট বা পূর্ণ কোটা
            double overs2;
            if (matchData.isSecondInnings) {
                boolean team2AllOutOrFullQuota = (matchData.totalWickets >= matchData.maxWickets()) || matchData.isInningsFinished();
                overs2 = team2AllOutOrFullQuota ? totalOversAllotted : (matchData.ballsBowled / 6.0);
            } else {
                overs2 = 0.0;
            }

            // Point Table / Knockout ধরে নেয় s1 = fixture-এর team1-এর স্কোর।
            // fixture-এর team1 পরে ব্যাট করলে স্কোর/ওভার অদলবদল করা হয়।
            String fxTeam1 = fixtureTeam1(matchData.tournamentMatchId);
            if (fxTeam1 != null && matchData.isSecondInnings
                    && fxTeam1.equalsIgnoreCase(matchData.teamBattingSecond)) {
                String ts = score1; score1 = score2; score2 = ts;
                double to = overs1; overs1 = overs2; overs2 = to;
            }

            JSONObject mRes = new JSONObject();
            mRes.put("s1", score1);
            mRes.put("s2", score2);
            mRes.put("overs1", overs1);
            mRes.put("overs2", overs2);
            mRes.put("txt", matchData.matchStatus);
            mRes.put("team1", matchData.team1Name);
            mRes.put("team2", matchData.team2Name);
            // Man of the Match — আগে ম্যানুয়ালি দেওয়া থাকলে সেটা, নইলে অটো
            JSONObject prevRes = resObj.optJSONObject(matchData.tournamentMatchId);
            if (prevRes != null && prevRes.optBoolean("mom_manual", false) && !prevRes.optString("mom", "").isEmpty()) {
                mRes.put("mom", prevRes.optString("mom"));
                mRes.put("mom_manual", true);
            } else {
                try {
                    ManOfMatch.Perf mom = ManOfMatch.get(this, matchData);
                    if (mom != null) { mRes.put("mom", mom.name); mRes.put("mom_manual", ManOfMatch.isManual(this, matchData)); }
                } catch (Exception ignored) {}
            }
            resObj.put(matchData.tournamentMatchId, mRes);
            resPrefs.edit().putString("RESULT_DATA", resObj.toString()).apply();
            // Knockout-এর পরের পর্যায় (QF/SF/Final) নিজে থেকে পূরণ
            KnockoutEngine.run(this, resObj);

            // ════════════════════════════════════════════════════
            // STEP 2: Point Table auto-update (Group Stage only)
            // ════════════════════════════════════════════════════
            if (matchData.tournamentMatchId.startsWith("GroupMatch_")) {
                SharedPreferences tourPrefs = getSharedPreferences("TournamentData", MODE_PRIVATE);
                JSONObject pointTable = new JSONObject(tourPrefs.getString("POINT_TABLE", "{}"));

                String winnerTeam = determineWinner();
                int winPts = 2;
                try { winPts = Integer.parseInt(tourPrefs.getString("WIN_POINTS", "2")); } catch (Exception ignored) {}

                if (winnerTeam != null && !winnerTeam.isEmpty()) {
                    JSONObject winnerData = pointTable.optJSONObject(winnerTeam);
                    if (winnerData == null) winnerData = new JSONObject();
                    winnerData.put("pts",    winnerData.optInt("pts", 0) + winPts);
                    winnerData.put("played", winnerData.optInt("played", 0) + 1);
                    winnerData.put("won",    winnerData.optInt("won", 0) + 1);
                    pointTable.put(winnerTeam, winnerData);

                    String loserTeam = matchData.team1Name.equals(winnerTeam)
                            ? matchData.team2Name : matchData.team1Name;
                    JSONObject loserData = pointTable.optJSONObject(loserTeam);
                    if (loserData == null) loserData = new JSONObject();
                    loserData.put("pts",    loserData.optInt("pts", 0));
                    loserData.put("played", loserData.optInt("played", 0) + 1);
                    loserData.put("won",    loserData.optInt("won", 0));
                    pointTable.put(loserTeam, loserData);
                } else {
                    int tiePts = 1;
                    for (String team : new String[]{matchData.team1Name, matchData.team2Name}) {
                        JSONObject td = pointTable.optJSONObject(team);
                        if (td == null) td = new JSONObject();
                        td.put("pts",    td.optInt("pts", 0) + tiePts);
                        td.put("played", td.optInt("played", 0) + 1);
                        td.put("won",    td.optInt("won", 0));
                        pointTable.put(team, td);
                    }
                }
                tourPrefs.edit().putString("POINT_TABLE", pointTable.toString()).apply();
            }

            // ════════════════════════════════════════════════════
            // STEP 3: Player Rankings update (Deduplicated & Accurate)
            // ════════════════════════════════════════════════════
            SharedPreferences rankPrefs = getSharedPreferences("TournamentRankings", MODE_PRIVATE);
            JSONObject batStats  = new JSONObject(rankPrefs.getString("BATSMAN_STATS", "{}"));
            JSONObject bowlStats = new JSONObject(rankPrefs.getString("BOWLER_STATS",  "{}"));
            // এই ম্যাচের অবদান আলাদা হিসাব — একই ম্যাচ আবার শেষ হলে (Undo/আবার স্কোর) দ্বিগুণ যোগ হবে না
            JSONObject mBat  = new JSONObject();
            JSONObject mBowl = new JSONObject();

            // --- Batsmen: Innings 1 ---
            if (matchData.batsmanHistoryInn1 != null) {
                for (String[] p : matchData.batsmanHistoryInn1) {
                    if (p.length >= 5 && p[0] != null) {
                        String name = cleanName(p[0]);
                        if (!name.isEmpty() && !name.equalsIgnoreCase("Striker") && !name.equalsIgnoreCase("Non-Striker")) {
                            updateBatRanking(mBat, name, safeInt(p[1]), safeInt(p[2]), safeInt(p[3]), safeInt(p[4]));
                        }
                    }
                }
            }
            // --- Batsmen: Current Innings (consolidated list of all batters) ---
            ArrayList<String[]> currentBatters = matchData.getAllBattingStats();
            if (currentBatters != null) {
                for (String[] p : currentBatters) {
                    if (p.length >= 5 && p[0] != null) {
                        String name = cleanName(p[0]);
                        if (!name.isEmpty() && !name.equalsIgnoreCase("Striker") && !name.equalsIgnoreCase("Non-Striker")) {
                            updateBatRanking(mBat, name, safeInt(p[1]), safeInt(p[2]), safeInt(p[3]), safeInt(p[4]));
                        }
                    }
                }
            }

            // --- Bowlers: Innings 1 (deduplicated by name so multiple spells are aggregated) ---
            java.util.Map<String, int[]> inn1BowlersMap = new java.util.HashMap<>();
            if (matchData.bowlerHistoryInn1 != null) {
                for (String[] b : matchData.bowlerHistoryInn1) {
                    if (b.length >= 5 && b[0] != null) {
                        String name = cleanName(b[0]);
                        if (!name.isEmpty() && !name.equalsIgnoreCase("Bowler")) {
                            int r = safeInt(b[3]);
                            int w = safeInt(b[4]);
                            inn1BowlersMap.put(name, new int[]{r, w, oversToBalls(b[1]), safeInt(b[2])});
                        }
                    }
                }
            }
            for (java.util.Map.Entry<String, int[]> entry : inn1BowlersMap.entrySet()) {
                updateBowlRanking(mBowl, entry.getKey(), entry.getValue()[0], entry.getValue()[1], entry.getValue()[2], entry.getValue()[3]);
            }

            // --- Bowlers: Current Innings (getAllBowlingStats is already consolidated from bowlerRegistry) ---
            ArrayList<String[]> currentBowlers = matchData.getAllBowlingStats();
            java.util.Map<String, int[]> currentBowlersMap = new java.util.HashMap<>();
            if (currentBowlers != null) {
                for (String[] b : currentBowlers) {
                    if (b.length >= 5 && b[0] != null) {
                        String name = cleanName(b[0]);
                        if (!name.isEmpty() && !name.equalsIgnoreCase("Bowler")) {
                            int r = safeInt(b[3]);
                            int w = safeInt(b[4]);
                            currentBowlersMap.put(name, new int[]{r, w, oversToBalls(b[1]), safeInt(b[2])});
                        }
                    }
                }
            }
            for (java.util.Map.Entry<String, int[]> entry : currentBowlersMap.entrySet()) {
                updateBowlRanking(mBowl, entry.getKey(), entry.getValue()[0], entry.getValue()[1], entry.getValue()[2], entry.getValue()[3]);
            }

            JSONObject contrib = new JSONObject(rankPrefs.getString("MATCH_CONTRIB", "{}"));
            JSONObject prev = contrib.optJSONObject(matchData.tournamentMatchId);
            if (prev != null) {
                mergeStats(batStats,  prev.optJSONObject("bat"),  -1);
                mergeStats(bowlStats, prev.optJSONObject("bowl"), -1);
            }
            mergeStats(batStats,  mBat,  1);
            mergeStats(bowlStats, mBowl, 1);
            JSONObject mine = new JSONObject();
            mine.put("bat", mBat);
            mine.put("bowl", mBowl);
            contrib.put(matchData.tournamentMatchId, mine);

            rankPrefs.edit()
                .putString("MATCH_CONTRIB", contrib.toString())
                .putString("BATSMAN_STATS", batStats.toString())
                .putString("BOWLER_STATS",  bowlStats.toString())
                .apply();

            Toast.makeText(this, "🏆 Tournament Updated!", Toast.LENGTH_SHORT).show();

        } catch (Exception e) { e.printStackTrace(); }
    }

    private String determineWinner() {
        String status = matchData.matchStatus;
        if (status == null || status.toLowerCase().contains("tied")) return null;
        if (status.contains(" won ")) return status.substring(0, status.indexOf(" won ")).trim();
        if (matchData.isSecondInnings) {
            int s1 = parseRuns(matchData.scoreInn1);
            int s2 = matchData.totalRuns;
            if (s2 > s1) return matchData.teamBattingSecond;
            if (s1 > s2) return matchData.teamBattingFirst;
        }
        return null;
    }

    private String cleanName(String name) {
        return name.replace("*", "").replace("(Ret Hurt)", "").replace("(Ret Out)", "").trim();
    }
    private int safeInt(String val) {
        try { return Integer.parseInt(val.trim()); } catch (Exception e) { return 0; }
    }
    private int parseRuns(String scoreStr) {
        try { return Integer.parseInt(scoreStr.split("/")[0].replaceAll("[^0-9]", "")); }
        catch (Exception e) { return 0; }
    }
    private void updateBatRanking(JSONObject stats, String name, int runs, int balls, int fours, int sixes) throws Exception {
        if (name.isEmpty()) return;
        JSONObject p = stats.optJSONObject(name);
        if (p == null) p = new JSONObject();
        p.put("runs",  p.optInt("runs", 0)  + runs);
        p.put("balls", p.optInt("balls", 0) + balls);
        p.put("fours", p.optInt("fours", 0) + fours);
        p.put("sixes", p.optInt("sixes", 0) + sixes);
        p.put("inns",  p.optInt("inns", 0)  + 1);
        stats.put(name, p);
    }
    /** totals-এ part যোগ (sign=1) বা বিয়োগ (sign=-1); সব শূন্য হলে খেলোয়াড় বাদ। */
    private static void mergeStats(JSONObject totals, JSONObject part, int sign) throws Exception {
        if (part == null) return;
        java.util.Iterator<String> it = part.keys();
        while (it.hasNext()) {
            String name = it.next();
            JSONObject src = part.optJSONObject(name);
            if (src == null) continue;
            JSONObject dst = totals.optJSONObject(name);
            if (dst == null) dst = new JSONObject();
            boolean any = false;
            java.util.Iterator<String> ks = src.keys();
            while (ks.hasNext()) {
                String k = ks.next();
                int v = Math.max(0, dst.optInt(k, 0) + sign * src.optInt(k, 0));
                dst.put(k, v);
            }
            java.util.Iterator<String> all = dst.keys();
            while (all.hasNext()) if (dst.optInt(all.next(), 0) != 0) { any = true; break; }
            if (any) totals.put(name, dst); else totals.remove(name);
        }
    }
    private static int oversToBalls(String s) {
        try {
            String[] p = s.trim().split("\\.");
            int o = Integer.parseInt(p[0]);
            int b = p.length > 1 && !p[1].isEmpty() ? Integer.parseInt(p[1].substring(0, 1)) : 0;
            return o * 6 + Math.min(b, 5);
        } catch (Exception e) { return 0; }
    }
    private void updateBowlRanking(JSONObject stats, String name, int runs, int wickets, int balls, int maidens) throws Exception {
        if (name.isEmpty()) return;
        JSONObject b = stats.optJSONObject(name);
        if (b == null) b = new JSONObject();
        b.put("runs",    b.optInt("runs", 0)    + runs);
        b.put("wickets", b.optInt("wickets", 0) + wickets);
        // Best Economy-র জন্য বল ও মেডেন (v2.10 থেকে)
        b.put("balls",   b.optInt("balls", 0)   + balls);
        b.put("maidens", b.optInt("maidens", 0) + maidens);
        b.put("inns",    b.optInt("inns", 0)    + 1);
        stats.put(name, b);
    }

            @Override
    public void onBackPressed() {
        showPremiumExitDialog();
    }

    private void showPremiumExitDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        
        // Main Container (Rounded White Background)
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(24), dp(32), dp(24), dp(24));
        container.setGravity(Gravity.CENTER_HORIZONTAL);
        
        GradientDrawable bgShape = new GradientDrawable();
        bgShape.setColor(Color.WHITE);
        bgShape.setCornerRadius(dp(20)); // Premium rounded corners
        container.setBackground(bgShape);

        // Icon (Exit door or Pause symbol)
        TextView iconView = new TextView(this);
        iconView.setText("🚪"); 
        iconView.setTextSize(38);
        iconView.setGravity(Gravity.CENTER);
        container.addView(iconView);

        // Dialog Title
        TextView title = new TextView(this);
        title.setText("Exit Match?");
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Color.parseColor("#1E293B")); // Dark Slate color
        title.setPadding(0, dp(16), 0, dp(8));
        title.setGravity(Gravity.CENTER);
        container.addView(title);

        // Dialog Message
        TextView message = new TextView(this);
        message.setText("Are you sure you want to exit? The match will be saved as Incomplete.");
        message.setTextSize(14);
        message.setTextColor(Color.parseColor("#64748B")); // Slate Grey color
        message.setGravity(Gravity.CENTER);
        message.setPadding(0, 0, 0, dp(28));
        container.addView(message);

        // Buttons Layout
        LinearLayout btnLayout = new LinearLayout(this);
        btnLayout.setOrientation(LinearLayout.HORIZONTAL);
        btnLayout.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        btnLayout.setGravity(Gravity.CENTER);

        // Cancel Button (Flat look)
        Button btnCancel = new Button(this);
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
                dialog.dismiss(); // ডায়ালগ কেটে যাবে
            }
        });

        // Exit Button (Premium Orange/Red color)
        Button btnExit = new Button(this);
        btnExit.setText("Exit");
        btnExit.setTextColor(Color.WHITE);
        btnExit.setAllCaps(false);
        btnExit.setTypeface(null, Typeface.BOLD);
        GradientDrawable exitBg = new GradientDrawable();
        exitBg.setColor(Color.parseColor("#F97316")); // Modern Orange for Exit/Incomplete status
        exitBg.setCornerRadius(dp(12));
        btnExit.setBackground(exitBg);
        
        LinearLayout.LayoutParams exitParams = new LinearLayout.LayoutParams(
                0, dp(48), 1.0f);
        exitParams.setMargins(dp(8), 0, 0, 0);
        btnExit.setLayoutParams(exitParams);
        
        btnExit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                saveAndExit(); // আপনার আগের সেভ করার লজিক
            }
        });

        btnLayout.addView(btnCancel);
        btnLayout.addView(btnExit);
        container.addView(btnLayout);

        dialog.setContentView(container);
        
        // Background Transparent for showing curved corners perfectly
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            int width = (int)(getResources().getDisplayMetrics().widthPixels * 0.85);
            dialog.getWindow().setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        
        dialog.show();
    }


    @Override
    protected void onPause() {
        super.onPause();
        syncTeamRosters(false);   // ম্যাচ মাঝপথে ছেড়ে দিলেও খেলোয়াড়রা দলে থাকবে
        // 🔥 BUG FIX: matchStatus এ "won"/"Tied" থাকলে Incomplete লেখা হবে না
        String status = matchData.matchStatus;
        boolean isMatchOver = status != null && (
                status.equals("Completed") ||
                status.contains("won") ||
                status.contains("Tied") ||
                status.contains("tied") ||
                status.contains("Drawn")
        );
        if (!isMatchOver) {
            matchData.matchStatus = "Incomplete";
            DataManager.saveMatchToHistory(this, matchData);
            com.cricketscorez.proapp.room.LiveMatchProgressRepository.autoSave(this, matchData);
        }
    }

    private void saveAndExit() {
        matchData.matchStatus = "Incomplete";
        DataManager.saveMatchToHistory(this, matchData);
        // 🔥 LIVE SCORE: Exit-এ Firebase-এ status "Abandoned" করুন এবং cleanup করুন
        LiveScoreManager.getInstance().pushMatchResult(matchData, "Match Abandoned");
        LiveScoreManager.getInstance().cleanup();
        Toast.makeText(this, "Match Saved to History", Toast.LENGTH_SHORT).show();
        finish();
    }

    // --- ACTIVITY RESULT HANDLER ---
    @Override
	protected void onActivityResult(int requestCode, int resultCode, Intent data) {
		super.onActivityResult(requestCode, resultCode, data);

		if (resultCode == RESULT_OK && data != null) {

			// ---------- SECOND INNINGS ----------
			if (requestCode == REQUEST_CODE_TEST_INNINGS) {
				startNextTestInnings(data.getStringExtra("STRIKER"), data.getStringExtra("NON_STRIKER"), data.getStringExtra("BOWLER"));
			}
			else if (requestCode == REQUEST_CODE_SECOND_INNINGS) {
				String s = data.getStringExtra("STRIKER");
				String ns = data.getStringExtra("NON_STRIKER");
				String b = data.getStringExtra("BOWLER");

				matchData.startSecondInnings();
				matchData.switchBowler(b);

				strikerName = s;
				nonStrikerName = ns;
				matchData.strikerName = s;
				matchData.nonStrikerName = ns;

				tvStrikerName.setText(s + " *");
				tvNonStrikerName.setText(ns);
				tvBowlerName.setText(b);

				updateScoreboardDisplay();
				// 🔥 LIVE SCORE: 2nd Innings শুরুর আগে Innings Break push করুন
				LiveScoreManager.getInstance().pushInningsBreak(matchData);
				Toast.makeText(this, "2nd Innings Started!", Toast.LENGTH_SHORT).show();
			}

			// ---------- NEW BOWLER ----------
			else if (requestCode == REQUEST_CODE_NEW_BOWLER || requestCode == REQUEST_CODE_BOWLER_INJURED) {
				String newBowler = data.getStringExtra("NEW_BOWLER_NAME");
				if (newBowler != null) {
					if (requestCode == REQUEST_CODE_NEW_BOWLER) {
						if (newBowler.trim().equalsIgnoreCase(matchData.currentBowlerName)) {
							// ICC Law 17.8 — একই বোলার পরপর দুই ওভার নয়
							Toast.makeText(this, "Same bowler can't bowl consecutive overs", Toast.LENGTH_LONG).show();
							launchNewBowlerActivity();
							return;
						}
						// আগে snapshot (swap), তারপর বোলারের হিসাব — Undo করলে দুটোই ফেরে
						matchData.recordManualSwap();
						swapBatsmenNames();
						matchData.saveBowler();
						syncTeamRosters(false);   // আগের বোলার দলে যোগ (নতুনজন পরের সিঙ্কে)
						matchData.isOverFinished = false;
						setScoringButtonsEnabled(true);
					}
					matchData.switchBowler(newBowler);
					tvBowlerName.setText(newBowler);
				}
			}

			// ---------- NEW / RETIRED BATSMAN ----------
			else if (requestCode == REQUEST_CODE_BATSMAN_RETIRE || requestCode == REQUEST_CODE_NEW_BATSMAN) {
				// ✅ FIX: key ঠিক করা হয়েছে — "NEW_BOWLER_NAME" ভুল ছিল
				String newBatsman = data.getStringExtra("NEW_BATSMAN_NAME");
				if (newBatsman == null) newBatsman = data.getStringExtra("NEW_BOWLER_NAME"); // backward compat
				if (newBatsman != null) {
					tvStrikerName.setText(newBatsman + " *");
					strikerName = newBatsman;
					matchData.strikerName = newBatsman;
				}
			}

			// ---------- 🔥 UPDATED WICKET HANDLING (WITH DISMISSAL DETAILS & RUN-OUT RUNS) ----------
			else if (requestCode == REQUEST_CODE_WICKET_FALL) {

				String outBat = data.getStringExtra(FallOfWicketActivity.OUT_BATSMAN);
				String newBat = data.getStringExtra(FallOfWicketActivity.NEW_BATSMAN_NAME);
				String detail = data.getStringExtra(FallOfWicketActivity.WICKET_TYPE);
				int completedRuns = data.getIntExtra(FallOfWicketActivity.COMPLETED_RUNS, 0);
				boolean nextStrikerIsNew = data.getBooleanExtra(FallOfWicketActivity.NEXT_STRIKER_IS_NEW, true);
				if (detail == null) detail = "out";
				String helper = data.getStringExtra(FallOfWicketActivity.HELPER_NAME);
				// Scorecard-এর জন্য PDF-স্টাইলের পুরো বিবরণ: "c Fielder b Bowler", "run out (Fielder)" ইত্যাদি।
				// detail (ধরন) আগের মতোই recordWicketEvent-এ যায় — run-out চেনার লজিক অপরিবর্তিত।
				String dismissalText = formatDismissal(detail, helper, matchData.currentBowlerName);

				boolean wasStrikerOut = outBat != null && outBat.equals(strikerName);

				recordWicketEvent(data, outBat, wasStrikerOut, detail, completedRuns);

				if (wasStrikerOut) {
					matchData.saveBatsman(
                        strikerName + "\n" + dismissalText,
                        matchData.strikerRuns,
                        matchData.strikerBalls,
                        matchData.striker4s,
                        matchData.striker6s
					);

					if (nextStrikerIsNew) {
						strikerName = newBat;
						matchData.strikerName = newBat;
						matchData.resetStrikerStats();
						tvStrikerName.setText(newBat + " *");
						tvNonStrikerName.setText(nonStrikerName);
					} else {
						// Surviving batsman (non-striker) takes strike
						strikerName = nonStrikerName;
						matchData.strikerName = nonStrikerName;
						matchData.strikerRuns = matchData.nonStrikerRuns;
						matchData.strikerBalls = matchData.nonStrikerBalls;
						matchData.striker4s = matchData.nonStriker4s;
						matchData.striker6s = matchData.nonStriker6s;

						nonStrikerName = newBat;
						matchData.nonStrikerName = newBat;
						matchData.resetNonStrikerStats();
						tvStrikerName.setText(strikerName + " *");
						tvNonStrikerName.setText(newBat);
					}

				} else {
					matchData.saveBatsman(
                        nonStrikerName + "\n" + dismissalText,
                        matchData.nonStrikerRuns,
                        matchData.nonStrikerBalls,
                        matchData.nonStriker4s,
                        matchData.nonStriker6s
					);

					if (!nextStrikerIsNew) {
						// Surviving batsman (striker) stays on strike
						nonStrikerName = newBat;
						matchData.nonStrikerName = newBat;
						matchData.resetNonStrikerStats();
						tvStrikerName.setText(strikerName + " *");
						tvNonStrikerName.setText(newBat);
					} else {
						// Batsmen crossed, so incoming batsman takes strike
						nonStrikerName = strikerName;
						matchData.nonStrikerName = strikerName;
						matchData.nonStrikerRuns = matchData.strikerRuns;
						matchData.nonStrikerBalls = matchData.strikerBalls;
						matchData.nonStriker4s = matchData.striker4s;
						matchData.nonStriker6s = matchData.striker6s;

						strikerName = newBat;
						matchData.strikerName = newBat;
						matchData.resetStrikerStats();
						tvStrikerName.setText(newBat + " *");
						tvNonStrikerName.setText(nonStrikerName);
					}
				}

				matchData.fallOfWickets.add(matchData.getScoreString() + " (" + outBat + ", " + matchData.getOversString() + ")");
				restoreRetiredHurt(newBat);   // retired hurt ব্যাটার আবার নামলে আগের রান থেকে শুরু
				syncTeamRosters(false);   // নতুন ব্যাটার দলে যোগ

				cbWide.setChecked(false);
				cbNoBall.setChecked(false);
				cbByes.setChecked(false);
				cbLegByes.setChecked(false);
				cbWicket.setChecked(false);
				setScoringButtonsEnabled(true);

				afterBallChecks();
			}

			updateScoreboardDisplay();
			// 🔥 LIVE SCORE: Wicket সহ যেকোনো onActivityResult-এর পরে Firebase update
			LiveScoreManager.getInstance().pushLiveScore(matchData, strikerName, nonStrikerName);
		}
		else if (resultCode == RESULT_CANCELED) {
			setScoringButtonsEnabled(true);
			if (requestCode == REQUEST_CODE_TEST_INNINGS) {
				showTestInningsBreak(pendingTestDeclared);
			} else if (requestCode == REQUEST_CODE_SECOND_INNINGS) {
				// ২য় ইনিংসের খেলোয়াড় বাছাই না করে ফিরলে আবার ইনিংস বিরতি (Undo-ও সেখানে আছে)
				showInningsBreakDialog();
			} else if (requestCode == REQUEST_CODE_NEW_BOWLER) {
				Toast.makeText(this, "Choose the next bowler to start the new over (or Undo the last ball)", Toast.LENGTH_LONG).show();
			}
		}
	}

    /** ICC: Wide-এর সাথে অন্য extra হয় না; Bye ও Leg-bye একসাথে হয় না; No-ball + Bye/Leg-bye হতে পারে। */
    private boolean extrasComboInvalid(boolean isWd, boolean isNb, boolean isBye, boolean isLb) {
        if (isWd && (isNb || isBye || isLb)) {
            Toast.makeText(this, "A wide can't be combined with no-ball, bye or leg-bye", Toast.LENGTH_LONG).show();
            return true;
        }
        if (isBye && isLb) {
            Toast.makeText(this, "Choose either Bye or Leg-bye, not both", Toast.LENGTH_LONG).show();
            return true;
        }
        return false;
    }

    /** ইনিংস/ম্যাচ শেষ বা ওভার শেষে নতুন বোলার বাকি থাকলে বল নেওয়া যাবে না। */
    private boolean blockedBeforeBall() {
        boolean allOut = matchData.totalWickets >= matchData.maxWickets();
        boolean oversDone = matchData.isInningsFinished();
        if (!matchData.isSecondInnings && (allOut || oversDone)) { showInningsBreakDialog(); return true; }
        if (matchData.isSecondInnings && (allOut || oversDone || matchData.totalRuns >= matchData.targetRuns)) { afterBallChecks(); return true; }
        if (matchData.isOverFinished) {
            Toast.makeText(this, "Over complete — choose the next bowler", Toast.LENGTH_SHORT).show();
            setScoringButtonsEnabled(false);
            launchNewBowlerActivity();
            return true;
        }
        return false;
    }

    private void recordScoringEvent(final int runs) {
        if (blockedBeforeBall()) return;
        boolean isWkt = cbWicket.isChecked();
        if (isWkt) {
            boolean isWd = cbWide.isChecked();
            boolean isNb = cbNoBall.isChecked();
            boolean isBye = cbByes.isChecked();
            boolean isLb = cbLegByes.isChecked();
            if (extrasComboInvalid(isWd, isNb, isBye, isLb)) return;

            Intent intent = new Intent(MainActivity.this, FallOfWicketActivity.class);
            intent.putExtra("STRIKER_NAME", strikerName);
            intent.putExtra("NON_STRIKER_NAME", nonStrikerName);
            intent.putExtra("RUNS_ENTERED", runs);
            intent.putExtra("IS_NO_BALL", isNb);
            intent.putExtra("IS_WIDE", isWd);
            intent.putExtra("IS_BYE", isBye);
            intent.putExtra("IS_LEG_BYE", isLb);
            startActivityForResult(intent, REQUEST_CODE_WICKET_FALL);
            setScoringButtonsEnabled(false);
            return;
        }

        boolean isWd = cbWide.isChecked(); boolean isNb = cbNoBall.isChecked(); boolean isBye = cbByes.isChecked(); boolean isLb = cbLegByes.isChecked();
        if (extrasComboInvalid(isWd, isNb, isBye, isLb)) return;

        boolean isExtra = isWd || isNb || isBye || isLb; String extraType = ""; int finalRuns = runs; boolean needsStrikeChange = (runs % 2 != 0); 
        if (isWd) {
            extraType = "WD";
            finalRuns = matchData.getWideRuns() + runs;
            // 🔥 BUG FIX 4: Wide strike change depends on BATTER's runs only (not +1 penalty)
            // Wide 0 → batter ran 0 → no strike change
            // Wide 2 → batter ran 2 → no strike change (even)
            // Wide 1 → batter ran 1 → strike changes (odd) — rare but possible
            needsStrikeChange = (runs % 2 != 0);
        } else if (isNb) {
            extraType = "NB";
            finalRuns = matchData.getNoBallRuns() + runs;
            // 🔥 BUG FIX 4: NoBall strike change depends on BATTER's runs (not +1 penalty)
            needsStrikeChange = (runs % 2 != 0);
        } else if (isBye) {
            extraType = "BYE";
            finalRuns = runs;
            needsStrikeChange = (finalRuns % 2 != 0);
        } else if (isLb) {
            extraType = "LB";
            finalRuns = runs;
            needsStrikeChange = (finalRuns % 2 != 0);
        }

        BallEvent event = new BallEvent(finalRuns, isWkt, isExtra, extraType, needsStrikeChange, false, matchData.currentBowlerName, strikerName);
        // No-ball + Bye/Leg-bye: দৌড়ের রান byes/leg-byes হিসেবে (ব্যাটারের নয়)
        if (isNb && (isBye || isLb)) event.nbRunType = isBye ? "BYE" : "LB";
        applyMatchRules(event, isWd, isNb);
        matchData.addEvent(event);
        updateScoreboardDisplay();

        // ✅ FIX: ICC Law 18 — বলের ধরন নির্বিশেষে (legal, wide, no-ball সব ক্ষেত্রে)
        // ব্যাটসম্যান বিজোড় সংখ্যক রান নিলে strike বদলাবে।
        if (event.needsStrikeChange) { matchData.swapStrikerStats(); swapBatsmenNames(); updateScoreboardDisplay(); }
        cbWide.setChecked(false); cbNoBall.setChecked(false); cbByes.setChecked(false); cbLegByes.setChecked(false); cbWicket.setChecked(false);

        // 🔥 LIVE SCORE: প্রতিটি বলের পরে Firebase-এ push করুন
        LiveScoreManager.getInstance().pushLiveScore(matchData, strikerName, nonStrikerName);

        afterBallChecks();
    }

    /** প্রতিটি বল/উইকেট/পেনাল্টি/রিটায়ারের পরে: ম্যাচ জেতা, ইনিংস শেষ, বা ওভার শেষে নতুন বোলার। */
    private void afterBallChecks() {
        if (matchData.isTest()) { testAfterBallChecks(); return; }
        boolean isAllOut = matchData.totalWickets >= matchData.maxWickets();
        boolean isOversDone = matchData.isInningsFinished();

        if (matchData.isSecondInnings) {
            if (matchData.totalRuns >= matchData.targetRuns) {
                int wicketsLeft = matchData.maxWickets() - matchData.totalWickets;
                String wicketWord = (wicketsLeft == 1) ? "wicket" : "wickets";
                showMatchResultDialog(matchData.teamBattingSecond + " won by " + wicketsLeft + " " + wicketWord + "!");
            } else if (isOversDone || isAllOut) {
                if (matchData.totalRuns < matchData.targetRuns - 1) {
                    int runsMargin = (matchData.targetRuns - 1) - matchData.totalRuns;
                    String runWord = (runsMargin == 1) ? "run" : "runs";
                    showMatchResultDialog(matchData.teamBattingFirst + " won by " + runsMargin + " " + runWord + "!");
                } else {
                    showMatchResultDialog("Match Tied!");
                }
            } else if (matchData.isOverFinished) {
                setScoringButtonsEnabled(false);
                launchNewBowlerActivity();
            }
        } else {
            if (isAllOut || isOversDone) {
                showInningsBreakDialog();
            } else if (matchData.isOverFinished) {
                setScoringButtonsEnabled(false);
                launchNewBowlerActivity();
            }
        }
    }

    private void launchNewBowlerActivity() {
        Intent intent = new Intent(MainActivity.this, ChooseBowlerActivity.class);
        intent.putStringArrayListExtra("SUGGESTIONS", matchData.getBowlerSuggestions());
        // ✅ FIX: ICC Law 17.5 — একই বোলার পরপর দুই ওভার করতে পারে না।
        intent.putExtra("LAST_OVER_BOWLER", matchData.currentBowlerName);
        startActivityForResult(intent, REQUEST_CODE_NEW_BOWLER);
    }

    // ✅ FIX: completedRuns parameter যুক্ত করা হলো — Run Out বা অন্যান্য উইকেটে
    // ব্যাটসম্যানরা যে রান দৌড়ে সম্পন্ন করেছে তা স্কোরে যোগ হবে।
    // ✅ FIX: dismissalType parameter — Run Out হলে বোলারের wicket count বাড়বে না।
    /** Cricket scorecard-এর প্রচলিত আউটের বিবরণ (PDF স্টাইল)। */
    static String formatDismissal(String type, String fielder, String bowler) {
        String t = type == null ? "" : type.trim().toLowerCase(java.util.Locale.ROOT);
        String f = fielder == null ? "" : fielder.trim();
        String b = (bowler == null || bowler.trim().isEmpty() || bowler.equals("Bowler")) ? "" : bowler.trim();
        String bPart = b.isEmpty() ? "" : " b " + b;
        if (t.startsWith("caught") || t.startsWith("catch")) {
            if (!f.isEmpty() && f.equalsIgnoreCase(b)) return "c & b " + b;
            return (f.isEmpty() ? "c" : "c " + f) + bPart;
        }
        if (t.equals("bowled"))        return b.isEmpty() ? "bowled" : "b " + b;
        if (t.equals("lbw"))           return "lbw" + bPart;
        if (t.startsWith("stumped"))   return (f.isEmpty() ? "st" : "st " + f) + bPart;
        if (t.startsWith("hit wicket")) return "hit wicket" + bPart;
        if (t.startsWith("run out"))   return f.isEmpty() ? "run out" : "run out (" + f + ")";
        if (t.isEmpty() || t.equals("out")) return "out";
        return t;   // obstructing the field, handled the ball, timed out ...
    }

    /** Wide/No-ball penalty ও re-ball নিয়ম এই বলে প্রয়োগ করা। */
    private void applyMatchRules(BallEvent event, boolean isWd, boolean isNb) {
        if (isWd) {
            event.penalty = matchData.getWideRuns();
            if (!matchData.isReballWide()) event.isLegalBall = true;   // re-ball বন্ধ → ওভারের বল হিসেবে গণ্য
        } else if (isNb) {
            event.penalty = matchData.getNoBallRuns();
            if (!matchData.isReballNoBall()) event.isLegalBall = true;
        }
    }

    private void recordWicketEvent(Intent data, String outBat, boolean isStrikerOut, String dismissalType, int completedRuns) {
        boolean isWd = cbWide.isChecked();
        boolean isNb = cbNoBall.isChecked();
        boolean isBye = cbByes.isChecked();
        boolean isLb = cbLegByes.isChecked();
        boolean isExtra = isWd || isNb || isBye || isLb;
        String extraType = isWd ? "WD" : (isNb ? "NB" : (isBye ? "BYE" : (isLb ? "LB" : "")));
        int totalRunsForBall = completedRuns + (isWd ? matchData.getWideRuns() : (isNb ? matchData.getNoBallRuns() : 0));

        // batsmanName = যে বলটা খেলেছে (striker); আউট হওয়া জন Fall of Wickets-এ থাকে
        BallEvent event = new BallEvent(totalRunsForBall, true, isExtra, extraType,
                false, isStrikerOut, matchData.currentBowlerName, strikerName);
        if (isNb && (isBye || isLb)) event.nbRunType = isBye ? "BYE" : "LB";
        applyMatchRules(event, isWd, isNb);

        // ICC: বোলারের উইকেট শুধু Bowled, Caught, LBW, Stumped, Hit wicket-এ।
        // Run out, Obstructing the field, Hit the ball twice ইত্যাদি বোলারের নামে যায় না।
        String dt = dismissalType == null ? "" : dismissalType.toLowerCase(java.util.Locale.ROOT);
        event.creditBowlerForWicket = dt.startsWith("caught") || dt.startsWith("catch") || dt.equals("bowled")
                || dt.equals("lbw") || dt.startsWith("stumped") || dt.startsWith("hit wicket");

        matchData.addEvent(event);
    }

    private void showInningsBreakDialog() {
        syncTeamRosters(true);   // ইনিংসে আসা সব ব্যাটার/বোলার দলে যোগ

        String chasingTeam = matchData.teamBattingSecond;
        String battingTeam = matchData.teamBattingFirst;
        int target         = matchData.totalRuns + 1;
        int totalOversInt  = 20;
        try { totalOversInt = Integer.parseInt(matchData.totalOvers); } catch (NumberFormatException ignored) {}
        int balls = totalOversInt * 6;
        double rrr = totalOversInt > 0 ? (double) target / totalOversInt : 0.0;

        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(false);

        LinearLayout root = mdCard();
        root.addView(mdBadge(R.drawable.ic_ui_cricket, 0xFF2563EB));
        root.addView(mdTag("INNINGS BREAK", 0xFF1D4ED8, 0xFFDBEAFE));
        root.addView(mdTitle("1st Innings Complete"));

        // Score block
        LinearLayout scoreBox = new LinearLayout(this);
        scoreBox.setOrientation(LinearLayout.VERTICAL);
        scoreBox.setGravity(Gravity.CENTER);
        scoreBox.setBackground(mdRound(0xFFF8FAFC, 16, 0xFFE2E8F0));
        scoreBox.setPadding(dp(16), dp(14), dp(16), dp(14));
        scoreBox.addView(mdText(battingTeam, 14, 0xFF64748B, true));
        TextView tvScore = mdText(matchData.totalRuns + "/" + matchData.totalWickets, 38, 0xFF0F172A, true);
        tvScore.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        scoreBox.addView(tvScore);
        scoreBox.addView(mdText(oversOnly(matchData.getOversString()) + " overs", 13, 0xFF64748B, false));
        LinearLayout.LayoutParams sbLp = mdFull();
        sbLp.setMargins(0, dp(18), 0, 0);
        root.addView(scoreBox, sbLp);

        // Target / Req. rate tiles
        LinearLayout tiles = new LinearLayout(this);
        tiles.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tLp = mdFull();
        tLp.setMargins(0, dp(12), 0, 0);
        root.addView(tiles, tLp);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        l1.setMargins(0, 0, dp(6), 0);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        l2.setMargins(dp(6), 0, 0, 0);
        tiles.addView(mdStatTile(R.drawable.ic_ui_target, "Target", String.valueOf(target), 0xFFD97706, 0xFFFFFBEB), l1);
        tiles.addView(mdStatTile(R.drawable.ic_ui_trending, "Req. rate", String.format(java.util.Locale.US, "%.2f", rrr), 0xFF2563EB, 0xFFEFF6FF), l2);

        TextView tvChase = mdText(chasingTeam + " need " + target + " runs from " + balls + " balls", 14, 0xFF475569, false);
        tvChase.setPadding(0, dp(14), 0, 0);
        root.addView(tvChase, mdFull());

        TextView btnStart = mdButton("Start 2nd Innings", R.drawable.ic_ui_play_solid, true);
        btnStart.setOnClickListener(v -> {
            dialog.dismiss();
            Intent i = new Intent(MainActivity.this, PlayerSelectionActivity.class);
            i.putExtra("IS_SECOND_INNINGS", true);
            i.putExtra("BATTING_TEAM", matchData.teamBattingSecond);
            i.putExtra("BOWLING_TEAM", matchData.teamBattingFirst);
            startActivityForResult(i, REQUEST_CODE_SECOND_INNINGS);
        });
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        bLp.setMargins(0, dp(20), 0, 0);
        root.addView(btnStart, bLp);

        // ভুল করে শেষ বল দিলে — ইনিংসে ফিরে গিয়ে ঠিক করা
        TextView btnUndoLast = mdButton("Undo last ball", R.drawable.ic_ui_history, false);
        btnUndoLast.setOnClickListener(v -> { dialog.dismiss(); performUndo(); });
        LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        uLp.setMargins(0, dp(10), 0, 0);
        root.addView(btnUndoLast, uLp);

        mdShow(dialog, root);
    }

    // ── Modern dialog helpers (innings break / match result) ───────────────
    private GradientDrawable mdRound(int color, int radiusDp, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) g.setStroke(dp(1), strokeColor);
        return g;
    }

    private LinearLayout.LayoutParams mdFull() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout mdCard() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackground(mdRound(0xFFFFFFFF, 24, 0));       // background আগে
        root.setPadding(dp(22), dp(24), dp(22), dp(20));      // padding পরে
        return root;
    }

    private View mdBadge(int icon, int color) {
        android.widget.FrameLayout b = UiIcons.badge(this, icon, color, 60, 30, 18);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(60), dp(60));
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        b.setLayoutParams(lp);
        return b;
    }

    private View mdTag(String text, int fg, int bg) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(10);
        t.setLetterSpacing(0.12f);
        t.setTypeface(null, Typeface.BOLD);
        t.setTextColor(fg);
        t.setBackground(mdRound(bg, 20, 0));
        t.setPadding(dp(10), dp(3), dp(10), dp(3));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.setMargins(0, dp(14), 0, 0);
        t.setLayoutParams(lp);
        return t;
    }

    private View mdTitle(String text) {
        TextView t = mdText(text, 21, 0xFF0F172A, true);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setPadding(0, dp(8), 0, 0);
        t.setLayoutParams(mdFull());
        return t;
    }

    private TextView mdText(String text, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private LinearLayout mdStatTile(int icon, String label, String value, int color, int bg) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setBackground(mdRound(bg, 14, 0));
        box.setPadding(dp(10), dp(12), dp(10), dp(12));
        TextView tl = mdText("", 12, color, true);
        UiIcons.setInline(tl, icon, color, 14, label);
        box.addView(tl);
        TextView tv = mdText(value, 24, color, true);
        tv.setPadding(0, dp(2), 0, 0);
        box.addView(tv);
        return box;
    }

    private TextView mdButton(String text, int icon, boolean primary) {
        TextView b = mdText("", 15, primary ? Color.WHITE : 0xFF334155, true);
        UiIcons.setInline(b, icon, primary ? Color.WHITE : 0xFF334155, 16, text);
        b.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(primary ? 0x33FFFFFF : 0x1A0F172A),
                mdRound(primary ? 0xFF2563EB : 0xFFF1F5F9, 14, 0), null));
        b.setClickable(true);
        return b;
    }

    private void mdShow(Dialog d, View root) {
        d.setContentView(root);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.88f), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    /** "x.y / 20" → "x.y" */
    private static String oversOnly(String overs) {
        if (overs == null) return "0.0";
        String o = overs.trim();
        int slash = o.indexOf('/');
        if (slash > 0) o = o.substring(0, slash).trim();
        return o.isEmpty() ? "0.0" : o;
    }

    private LinearLayout mdTeamTile(String team, String score, String overs, boolean winner) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setBackground(mdRound(winner ? 0xFFEFF6FF : 0xFFF8FAFC, 16, winner ? 0xFF93C5FD : 0xFFE2E8F0));
        box.setPadding(dp(10), dp(12), dp(10), dp(12));
        TextView tTeam = mdText(team, 13, winner ? 0xFF1D4ED8 : 0xFF64748B, true);
        tTeam.setSingleLine(true);
        tTeam.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if (winner) UiIcons.setInline(tTeam, R.drawable.ic_ui_crown, 0xFFF59E0B, 13, team);
        box.addView(tTeam);
        TextView tScore = mdText(score, 24, 0xFF0F172A, true);
        tScore.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tScore.setPadding(0, dp(4), 0, 0);
        box.addView(tScore);
        box.addView(mdText(overs + " ov", 12, 0xFF64748B, false));
        return box;
    }

    // Helper: small info block card
    private LinearLayout makeInfoBlock(String label, String value, String textColor, String bgColor) {
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setGravity(Gravity.CENTER);
        block.setPadding(dp(10), dp(12), dp(10), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(bgColor));
        bg.setCornerRadius(dp(12));
        block.setBackground(bg);

        TextView tvLabel = new TextView(this);
        tvLabel.setText(label);
        tvLabel.setTextSize(11);
        tvLabel.setTextColor(Color.parseColor(textColor));
        tvLabel.setTypeface(null, Typeface.BOLD);
        tvLabel.setGravity(Gravity.CENTER);
        block.addView(tvLabel);

        TextView tvValue = new TextView(this);
        tvValue.setText(value);
        tvValue.setTextSize(22);
        tvValue.setTypeface(null, Typeface.BOLD);
        tvValue.setTextColor(Color.parseColor(textColor));
        tvValue.setGravity(Gravity.CENTER);
        block.addView(tvValue);

        return block;
    }

    // 🔥 UPDATED: Match Result Dialog triggering Automation
    // 🔥 UPDATED: Match Result Dialog — Modern Custom UI

    // ═════════════════════════════════════════════════════════════════════
    //  TEST MATCH — ICC Test playing conditions
    // ═════════════════════════════════════════════════════════════════════
    private static String ordinal(int n) {
        switch (n) { case 1: return "1st"; case 2: return "2nd"; case 3: return "3rd"; default: return n + "th"; }
    }

    private void testAfterBallChecks() {
        TestMatch tm = matchData.test;
        int n = tm.currentNumber();
        boolean allOut = matchData.totalWickets >= matchData.maxWickets();
        if (n == 4 && tm.target > 0 && matchData.totalRuns >= tm.target) {
            int left = matchData.maxWickets() - matchData.totalWickets;
            showMatchResultDialog(matchData.getBattingTeamName() + " won by " + left + (left == 1 ? " wicket!" : " wickets!"));
            return;
        }
        if (allOut) {
            String res = testResultIfOver(false);
            if (res != null) showMatchResultDialog(res);
            else showTestInningsBreak(false);
        } else if (matchData.isOverFinished) {
            setScoringButtonsEnabled(false);
            launchNewBowlerActivity();
        }
    }

    /** চলতি ইনিংস শেষ হলে ম্যাচের ফল নির্ধারিত হয় কিনা (null = এখনো চলবে)। */
    private String testResultIfOver(boolean declared) {
        TestMatch tm = matchData.test;
        int n = tm.currentNumber();
        String bat = matchData.getBattingTeamName();
        String bowl = tm.other(bat);
        int batTotal = tm.totalOf(bat) + matchData.totalRuns;
        int bowlTotal = tm.totalOf(bowl);
        if (n == 3 && tm.inningsCount(bat) == 1 && batTotal < bowlTotal) {
            // follow-on দল দুই ইনিংস মিলিয়েও পিছিয়ে → ইনিংস ব্যবধানে জয়
            int m = bowlTotal - batTotal;
            return bowl + " won by an innings and " + m + (m == 1 ? " run!" : " runs!");
        }
        if (n == 4) {
            if (batTotal == bowlTotal && !declared) return "Match Tied!";
            if (batTotal < bowlTotal) {
                if (declared) return "Match Drawn!";
                int m = bowlTotal - batTotal;
                return bowl + " won by " + m + (m == 1 ? " run!" : " runs!");
            }
        }
        return null;
    }

    private void showTestOptions() {
        TestMatch tm = matchData.test;
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = mdCard();
        root.addView(mdBadge(R.drawable.ic_ui_sliders, 0xFF2563EB));
        root.addView(mdTag("TEST MATCH", 0xFF1D4ED8, 0xFFDBEAFE));
        root.addView(mdTitle("Day " + tm.dayNumber(matchData.ballsBowled) + " · " + ordinal(tm.currentNumber()) + " innings"));
        TextView info = mdText(tm.teamA + "  " + tm.scoreLine(tm.teamA, matchData.getBattingTeamName(), matchData.totalRuns, matchData.totalWickets)
                + "\n" + tm.teamB + "  " + tm.scoreLine(tm.teamB, matchData.getBattingTeamName(), matchData.totalRuns, matchData.totalWickets)
                + "\n" + tm.days + "-day match · " + tm.oversPerDay + " overs per day", 13, 0xFF475569, false);
        info.setPadding(0, dp(12), 0, dp(6));
        root.addView(info, mdFull());

        TextView btnDeclare = mdButton("Declare innings", R.drawable.ic_ui_check_circle, true);
        btnDeclare.setOnClickListener(v -> {
            d.dismiss();
            new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("Declare innings?")
                    .setMessage(matchData.getBattingTeamName() + " " + matchData.totalRuns + "/" + matchData.totalWickets + " declared")
                    .setPositiveButton("Declare", (x, y) -> {
                        String res = testResultIfOver(true);
                        if (res != null) showMatchResultDialog(res);
                        else showTestInningsBreak(true);
                    })
                    .setNegativeButton("Cancel", null).show();
        });
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        b1.setMargins(0, dp(14), 0, 0);
        root.addView(btnDeclare, b1);

        TextView btnCard = mdButton("Full scorecard", R.drawable.ic_ui_clipboard, false);
        btnCard.setOnClickListener(v -> {
            d.dismiss();
            Intent ti = new Intent(MainActivity.this, TestScorecardActivity.class);
            ti.putExtra("MATCH_DATA", matchData);
            startActivity(ti);
        });
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        b2.setMargins(0, dp(10), 0, 0);
        root.addView(btnCard, b2);

        TextView btnDraw = mdButton("End match — Draw", R.drawable.ic_ui_users, false);
        btnDraw.setOnClickListener(v -> {
            d.dismiss();
            new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("End as a draw?")
                    .setMessage("সময় শেষ (stumps on final day) — ম্যাচটি ড্র হিসেবে শেষ হবে।")
                    .setPositiveButton("Draw", (x, y) -> showMatchResultDialog("Match Drawn!"))
                    .setNegativeButton("Cancel", null).show();
        });
        LinearLayout.LayoutParams b3 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        b3.setMargins(0, dp(10), 0, 0);
        root.addView(btnDraw, b3);

        TextView btnClose = mdButton("Close", R.drawable.ic_ui_arrow_left, false);
        btnClose.setOnClickListener(v -> d.dismiss());
        root.addView(btnClose, b3);
        mdShow(d, root);
    }

    /** ইনিংস বিরতি (অল-আউট বা ঘোষণা) — follow-on সহ পরের ইনিংস বাছাই। */
    private void showTestInningsBreak(boolean declared) {
        syncTeamRosters(true);
        TestMatch tm = matchData.test;
        int n = tm.currentNumber();
        String bat = matchData.getBattingTeamName();
        String bowl = tm.other(bat);
        pendingTestDeclared = declared;

        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(false);
        LinearLayout root = mdCard();
        root.addView(mdBadge(R.drawable.ic_ui_cricket, 0xFF2563EB));
        root.addView(mdTag(declared ? "INNINGS DECLARED" : "ALL OUT", 0xFF1D4ED8, 0xFFDBEAFE));
        root.addView(mdTitle(ordinal(n) + " Innings Complete"));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setBackground(mdRound(0xFFF8FAFC, 16, 0xFFE2E8F0));
        box.setPadding(dp(16), dp(14), dp(16), dp(14));
        box.addView(mdText(bat, 14, 0xFF64748B, true));
        TextView sc = mdText(matchData.totalRuns + (declared ? "/" + matchData.totalWickets + "d" : ""), 36, 0xFF0F172A, true);
        sc.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        box.addView(sc);
        box.addView(mdText(oversOnly(matchData.getOversString()) + " overs", 13, 0xFF64748B, false));
        LinearLayout.LayoutParams bl = mdFull();
        bl.setMargins(0, dp(16), 0, 0);
        root.addView(box, bl);

        int batTotal = tm.totalOf(bat) + matchData.totalRuns;
        int bowlTotal = tm.totalOf(bowl);
        String situation;
        boolean followOnOption = false;
        if (n == 1) {
            situation = bowl + " to bat";
        } else if (n == 2) {
            int lead = bowlTotal - batTotal;   // bowl = প্রথমে ব্যাট করা দল
            if (lead >= tm.followOnMargin()) {
                followOnOption = true;
                situation = bowl + " lead by " + lead + " runs — follow-on available (" + tm.followOnMargin() + "+ lead)";
            } else situation = lead >= 0 ? bowl + " lead by " + lead + " runs" : bat + " lead by " + (-lead) + " runs";
        } else {
            // n == 3 → ৪র্থ ইনিংসের টার্গেট
            int target = batTotal - bowlTotal + 1;
            situation = bowl + " need " + target + " runs to win";
        }
        TextView tvS = mdText(situation, 14, 0xFF475569, false);
        tvS.setPadding(0, dp(14), 0, 0);
        root.addView(tvS, mdFull());

        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        bLp.setMargins(0, dp(18), 0, 0);
        if (followOnOption) {
            TextView btnFo = mdButton("Enforce follow-on (" + bat + " bat)", R.drawable.ic_ui_bolt, true);
            btnFo.setOnClickListener(v -> { dialog.dismiss(); requestTestOpeners(bat, true); });
            root.addView(btnFo, bLp);
            TextView btnBat = mdButton(bowl + " bat again", R.drawable.ic_ui_play_solid, false);
            btnBat.setOnClickListener(v -> { dialog.dismiss(); requestTestOpeners(bowl, false); });
            LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
            l2.setMargins(0, dp(10), 0, 0);
            root.addView(btnBat, l2);
        } else {
            TextView btnStart = mdButton("Start " + ordinal(n + 1) + " Innings", R.drawable.ic_ui_play_solid, true);
            btnStart.setOnClickListener(v -> { dialog.dismiss(); requestTestOpeners(bowl, false); });
            root.addView(btnStart, bLp);
        }

        TextView btnUndo = mdButton(declared ? "Cancel declaration" : "Undo last ball", R.drawable.ic_ui_history, false);
        btnUndo.setOnClickListener(v -> {
            dialog.dismiss();
            if (!declared) performUndo();
            else setScoringButtonsEnabled(true);
        });
        LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        uLp.setMargins(0, dp(10), 0, 0);
        root.addView(btnUndo, uLp);
        mdShow(dialog, root);
    }

    private void requestTestOpeners(String nextBat, boolean followOn) {
        pendingTestBatting = nextBat;
        pendingTestFollowOn = followOn;
        Intent i = new Intent(MainActivity.this, PlayerSelectionActivity.class);
        i.putExtra("IS_SECOND_INNINGS", true);
        i.putExtra("BATTING_TEAM", nextBat);
        i.putExtra("BOWLING_TEAM", matchData.test.other(nextBat));
        i.putExtra("BUTTON_LABEL", "Start " + ordinal(matchData.test.currentNumber() + 1) + " Innings");
        startActivityForResult(i, REQUEST_CODE_TEST_INNINGS);
    }

    private void startNextTestInnings(String s, String ns, String b) {
        TestMatch tm = matchData.test;
        if (pendingTestBatting == null) return;
        TestMatch.Innings done = matchData.archiveTestInnings(pendingTestDeclared);
        tm.innings.add(done);
        if (pendingTestFollowOn) tm.followOnEnforced = true;
        int n = tm.innings.size();
        String nextBat = pendingTestBatting;
        matchData.resetForTestInnings(nextBat);
        if (n == 3) {
            // ৪র্থ ইনিংসের টার্গেট
            tm.target = tm.totalOf(tm.other(nextBat)) - tm.totalOf(nextBat) + 1;
        }
        matchData.switchBowler(b);
        strikerName = s; nonStrikerName = ns;
        matchData.strikerName = s; matchData.nonStrikerName = ns;
        tvStrikerName.setText(s + " *");
        tvNonStrikerName.setText(ns);
        tvBowlerName.setText(b);
        pendingTestBatting = null;
        pendingTestDeclared = false;
        if (pendingTestFollowOn) Toast.makeText(this, nextBat + " follow on", Toast.LENGTH_LONG).show();
        pendingTestFollowOn = false;
        setScoringButtonsEnabled(true);
        updateScoreboardDisplay();
        DataManager.saveMatchToHistory(this, matchData);
        Toast.makeText(this, ordinal(n + 1) + " Innings Started!", Toast.LENGTH_SHORT).show();
    }

    private void showMatchResultDialog(String message) {
        // 🔥 BUG FIX: matchStatus এ directly message লিখলে onPause() "Completed" check fail করত।
        // তাই matchStatus = message রাখা হচ্ছে (won/Tied contain check onPause এ আছে)।
        matchData.matchStatus = message;
        if (matchData.isTest() && !matchData.test.finished) {
            // শেষ ইনিংস জমা — undo করলে revertMatchCompletion() আবার সরিয়ে দেয়
            matchData.test.innings.add(matchData.archiveTestInnings(false));
            matchData.test.finished = true;
            matchData.test.result = message;
        }
        DataManager.saveMatchToHistory(this, matchData);
        saveMatchDataToProfiles();
        updateTournamentAutomation();
        // 🔥 LIVE SCORE: Match শেষ হলে Firebase-এ result push করুন
        LiveScoreManager.getInstance().pushMatchResult(matchData, message);

        // ☁️ SUPABASE: Match history server এ save করা হচ্ছে
        // tournament_id নেওয়া হচ্ছে SharedPreferences থেকে
        android.content.SharedPreferences tourPrefs =
                getSharedPreferences("TournamentData", MODE_PRIVATE);
        String supabaseTournamentId = tourPrefs.getString("SUPABASE_TOURNAMENT_ID", "");
        if (!supabaseTournamentId.isEmpty()) {
            matchData.tournamentName = tourPrefs.getString("TOURNAMENT_NAME", "");
        }
        FirebaseSync.saveMatchHistory(matchData, message);

        syncTeamRosters(true);   // ম্যাচে আসা সব খেলোয়াড় দলে যোগ (Teams-এ দেখা যাবে)

        final Dialog resultDialog = new Dialog(this);
        resultDialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        resultDialog.setCancelable(false);

        boolean isTied = message != null && (message.toLowerCase(java.util.Locale.ROOT).contains("tie")
                || message.toLowerCase(java.util.Locale.ROOT).contains("drawn"));
        String result = message == null ? "" : message.trim();
        if (result.endsWith("!")) result = result.substring(0, result.length() - 1);

        LinearLayout root = mdCard();
        root.addView(mdBadge(isTied ? R.drawable.ic_ui_users : R.drawable.ic_ui_trophy, isTied ? 0xFF7C3AED : 0xFFD97706));
        root.addView(mdTag(isTied ? (message.toLowerCase(java.util.Locale.ROOT).contains("drawn") ? "MATCH DRAWN" : "MATCH TIED") : "MATCH COMPLETE", isTied ? 0xFF6D28D9 : 0xFFB45309, isTied ? 0xFFEDE9FE : 0xFFFEF3C7));
        root.addView(mdTitle(result));

        String t1 = matchData.teamBattingFirst, t2 = matchData.teamBattingSecond;
        String low = result.toLowerCase(java.util.Locale.ROOT);
        boolean w1 = t1 != null && low.startsWith(t1.toLowerCase(java.util.Locale.ROOT) + " won");
        boolean w2 = t2 != null && low.startsWith(t2.toLowerCase(java.util.Locale.ROOT) + " won");

        LinearLayout tiles = new LinearLayout(this);
        tiles.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tLp = mdFull();
        tLp.setMargins(0, dp(18), 0, 0);
        root.addView(tiles, tLp);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        l1.setMargins(0, 0, dp(6), 0);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        l2.setMargins(dp(6), 0, 0, 0);
        if (matchData.isTest()) {
            TestMatch tm = matchData.test;
            tiles.addView(mdTeamTile(tm.teamA, tm.scoreLine(tm.teamA, "", 0, 0), "Test · " + tm.days + " days", w1), l1);
            tiles.addView(mdTeamTile(tm.teamB, tm.scoreLine(tm.teamB, "", 0, 0), "Test · " + tm.days + " days", w2), l2);
        } else {
        tiles.addView(mdTeamTile(t1, matchData.scoreInn1, oversOnly(matchData.oversInn1), w1), l1);
        tiles.addView(mdTeamTile(t2, matchData.getScoreString(), oversOnly(matchData.getOversString()), w2), l2);
        }

        TextView tvSaved = mdText("", 13, 0xFF64748B, false);
        UiIcons.setInline(tvSaved, R.drawable.ic_ui_check_circle, 0xFF16A34A, 15, "Saved to match history");
        tvSaved.setPadding(0, dp(14), 0, 0);
        root.addView(tvSaved, mdFull());

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams aLp = mdFull();
        aLp.setMargins(0, dp(20), 0, 0);
        root.addView(actions, aLp);

        TextView btnShare = mdButton("Share", R.drawable.ic_ui_share, false);
        btnShare.setOnClickListener(v -> MatchShareManager.showShareDialog(MainActivity.this, matchData));
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, dp(52), 1f);
        sLp.setMargins(0, 0, dp(6), 0);
        actions.addView(btnShare, sLp);

        TextView btnDone = mdButton("Done", R.drawable.ic_ui_check, true);
        btnDone.setOnClickListener(v -> {
            // Clear live match progress from Room on match completion
            com.cricketscorez.proapp.room.LiveMatchProgressRepository.clearMatchProgress(MainActivity.this, matchData.matchId);
            // 🔥 LIVE SCORE: Match শেষে Done চাপলে LiveScoreManager cleanup করুন
            LiveScoreManager.getInstance().cleanup();
            resultDialog.dismiss();
            finish();
        });
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(0, dp(52), 1.3f);
        dLp.setMargins(dp(6), 0, 0, 0);
        actions.addView(btnDone, dLp);

        TextView btnUndoLast = mdButton("Undo last ball", R.drawable.ic_ui_history, false);
        btnUndoLast.setOnClickListener(v -> {
            resultDialog.dismiss();
            revertMatchCompletion();
            performUndo();
            if (matchData.matchStatus == null || matchData.matchStatus.toLowerCase(java.util.Locale.ROOT).contains("won")
                    || matchData.matchStatus.toLowerCase(java.util.Locale.ROOT).contains("tie")
                    || matchData.matchStatus.toLowerCase(java.util.Locale.ROOT).contains("drawn")) {
                matchData.matchStatus = "Incomplete";
            }
            DataManager.saveMatchToHistory(MainActivity.this, matchData);
        });
        LinearLayout.LayoutParams uLp = mdFull();
        uLp.height = dp(48);
        uLp.setMargins(0, dp(10), 0, 0);
        root.addView(btnUndoLast, uLp);

        mdShow(resultDialog, root);
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  Team roster sync — ম্যাচে যারা ব্যাট/বল করেছে, সবাই দলের তালিকায় যোগ হয়
    //  (আগে শুধু ২ ওপেনার আর প্রথম বোলার যোগ হতো)
    // ─────────────────────────────────────────────────────────────────────────
    private static String cleanPlayerName(String raw) {
        if (raw == null) return "";
        String n = raw.split("\n", 2)[0].replace("*", "").trim();
        if (n.contains("(")) n = n.substring(0, n.indexOf("(")).trim();
        return n;
    }

    private void addNames(java.util.LinkedHashSet<String> set, java.util.List<String[]> rows) {
        if (rows == null) return;
        for (String[] r : rows) {
            if (r == null || r.length == 0) continue;
            String n = cleanPlayerName(r[0]);
            if (!n.isEmpty() && !n.equalsIgnoreCase("Bowler") && !n.equalsIgnoreCase("Batsman")) set.add(n);
        }
    }

    private void mergeRoster(String team, java.util.Collection<String> names, boolean pushCloud) {
        if (team == null || team.trim().isEmpty() || names.isEmpty()) return;
        ArrayList<String> roster = DataManager.getPlayers(this, team);
        if (roster == null) roster = new ArrayList<>();
        boolean changed = false;
        for (String n : names) {
            boolean exists = false;
            for (String r : roster) if (r != null && r.trim().equalsIgnoreCase(n)) { exists = true; break; }
            if (!exists) { roster.add(n); changed = true; }
        }
        if (changed) {
            DataManager.saveTeam(this, team, roster);
            if (pushCloud) FirebaseSync.upsertTeam(team, roster);
        }
    }

    /** batting-first দল = ১ম ইনিংসের ব্যাটার + ২য় ইনিংসের বোলার; উল্টোটা অন্য দলের। */
    private void syncTeamRosters(boolean pushCloud) {
        if (matchData == null) return;
        try {
            java.util.LinkedHashSet<String> first = new java.util.LinkedHashSet<>();
            java.util.LinkedHashSet<String> second = new java.util.LinkedHashSet<>();
            if (matchData.isSecondInnings) {
                addNames(first, matchData.batsmanHistoryInn1);
                addNames(second, matchData.bowlerHistoryInn1);
                addNames(second, matchData.getAllBattingStats());
                addNames(first, matchData.getAllBowlingStats());
            } else {
                addNames(first, matchData.getAllBattingStats());
                addNames(second, matchData.getAllBowlingStats());
            }
            mergeRoster(matchData.teamBattingFirst, first, pushCloud);
            mergeRoster(matchData.teamBattingSecond, second, pushCloud);
        } catch (Exception ignored) { /* রোস্টার সিঙ্ক ব্যর্থ হলেও স্কোরিং চলবে */ }
    }

    /**
     * ম্যাচ শেষে খেলোয়াড়দের প্রোফাইলে রান/উইকেট যোগ।
     * আগে এখানে matchData-তে striker/non-striker ও বোলারকে আবার যোগ করা হতো — ফলে scorecard,
     * Player Ranking ও Man of the Match-এ নট-আউট ব্যাটারের রান দুবার গোনা হতো, আর প্রোফাইলে নট-আউটকে
     * আউট ধরা হতো। এখন matchData বদলায় না; আর একই ম্যাচ (Undo করে) আবার শেষ হলে আগের যোগ বিয়োগ করে নেয়।
     */
    private void saveMatchDataToProfiles() {
        DataManager.revertProfileContribution(this, matchData.matchId);
        JSONArray recBat = new JSONArray(), recBowl = new JSONArray();

        ArrayList<String[]> allBatsmen = new ArrayList<>();
        ArrayList<String[]> allBowlers = new ArrayList<>();
        if (matchData.isTest()) {
            for (TestMatch.Innings in : matchData.test.innings) { allBatsmen.addAll(in.batsmen); allBowlers.addAll(in.bowlers); }
            if (!matchData.test.finished) { allBatsmen.addAll(matchData.getAllBattingStats()); allBowlers.addAll(matchData.getAllBowlingStats()); }
        } else {
        if (matchData.isSecondInnings && matchData.batsmanHistoryInn1 != null) allBatsmen.addAll(matchData.batsmanHistoryInn1);
        allBatsmen.addAll(matchData.getAllBattingStats());
        if (matchData.isSecondInnings && matchData.bowlerHistoryInn1 != null) allBowlers.addAll(matchData.bowlerHistoryInn1);
        allBowlers.addAll(matchData.getAllBowlingStats());
        }
        java.util.HashSet<String> countedBat = new java.util.HashSet<>();

        for (String[] bat : allBatsmen) {
            try {
                String name = cleanPlayerName(bat[0]);
                if (name.isEmpty() || name.equalsIgnoreCase("Striker") || name.equalsIgnoreCase("Non-Striker")) continue;
                int runs = Integer.parseInt(bat[1].trim());
                int balls = Integer.parseInt(bat[2].trim());
                int fours = Integer.parseInt(bat[3].trim());
                int sixes = Integer.parseInt(bat[4].trim());
                boolean isOut = !bat[0].contains("*") && !bat[0].contains("Not Out") && !bat[0].contains("(Ret Hurt)");
                boolean firstTime = countedBat.add(name.toLowerCase(java.util.Locale.ROOT));
                DataManager.updateBatting(this, name, runs, balls, fours, sixes, isOut, firstTime);
                recBat.put(new JSONArray().put(name).put(runs).put(balls).put(fours).put(sixes).put(isOut ? 1 : 0).put(firstTime ? 1 : 0));
            } catch (Exception ignored) {}
        }


        for (String[] bowl : allBowlers) {
            try {
                String name = bowl[0].replace("*", "").trim();
                if (name.isEmpty() || name.equalsIgnoreCase("Bowler")) continue;
                double overs = 0.0;
                try { overs = Double.parseDouble(bowl[1]); } catch (Exception ignored) {}
                int maidens = Integer.parseInt(bowl[2].trim());
                int runs = Integer.parseInt(bowl[3].trim());
                int wickets = Integer.parseInt(bowl[4].trim());
                DataManager.updateBowling(this, name, overs, maidens, runs, wickets);
                recBowl.put(new JSONArray().put(name).put(overs).put(maidens).put(runs).put(wickets));
            } catch (Exception ignored) {}
        }
        try {
            JSONObject rec = new JSONObject();
            rec.put("bat", recBat);
            rec.put("bowl", recBowl);
            DataManager.recordProfileContribution(this, matchData.matchId, rec);
        } catch (Exception ignored) {}
        Toast.makeText(this, "Profiles Updated!", Toast.LENGTH_SHORT).show();
    }

    private int dp(int val) { return Math.round(val * getResources().getDisplayMetrics().density); }

    /** এক ধাপ Undo — বল, উইকেট, এক্সট্রা, swap, retire, penalty, বোলার বদল, ইনিংস বদল সব। সীমা নেই। */
    private void performUndo() {
        if (!matchData.canUndo()) {
            Toast.makeText(this, "Nothing to undo.", Toast.LENGTH_SHORT).show();
            return;
        }
        matchData.undoLastEvent();
        strikerName = matchData.strikerName;
        nonStrikerName = matchData.nonStrikerName;
        tvStrikerName.setText(strikerName + " *");
        tvNonStrikerName.setText(nonStrikerName);
        tvBowlerName.setText(matchData.currentBowlerName);
        cbWide.setChecked(false); cbNoBall.setChecked(false); cbByes.setChecked(false); cbLegByes.setChecked(false); cbWicket.setChecked(false);
        setScoringButtonsEnabled(true);
        updateScoreboardDisplay();
        updateThisOverDisplay();
        DataManager.saveMatchToHistory(this, matchData);
        LiveScoreManager.getInstance().pushUndoUpdate(matchData, strikerName, nonStrikerName);
        int remaining = matchData.getUndoCount();
        Toast.makeText(MainActivity.this, "Undone (" + remaining + " more available)", Toast.LENGTH_SHORT).show();
    }

    /**
     * শেষ হওয়া ম্যাচ Undo করলে: প্রোফাইল, টুর্নামেন্ট ফলাফল, র‍্যাংকিং ও পরের নকআউট স্লট থেকে
     * এই ম্যাচের যোগ সরিয়ে নেওয়া — আবার শেষ হলে নতুন করে যোগ হবে।
     */
    private void revertMatchCompletion() {
        DataManager.revertProfileContribution(this, matchData.matchId);
        if (matchData.isTest() && matchData.test.finished) {
            TestMatch tm = matchData.test;
            if (!tm.innings.isEmpty()) tm.innings.remove(tm.innings.size() - 1);
            tm.finished = false;
            tm.result = "";
        }
        if (!matchData.isTournamentMatch || matchData.tournamentMatchId == null || matchData.tournamentMatchId.isEmpty()) return;
        String id = matchData.tournamentMatchId;
        String winner = determineWinner();
        try {
            SharedPreferences rp = getSharedPreferences("TournamentResult", MODE_PRIVATE);
            JSONObject all = new JSONObject(rp.getString("RESULT_DATA", "{}"));
            JSONObject r = all.optJSONObject(id);
            if (r != null) {
                if (r.optBoolean("mom_manual", false) && !r.optString("mom", "").isEmpty()) {
                    JSONObject keep = new JSONObject();
                    keep.put("mom", r.optString("mom"));
                    keep.put("mom_manual", true);
                    all.put(id, keep);
                } else all.remove(id);
                rp.edit().putString("RESULT_DATA", all.toString()).apply();
            }
        } catch (Exception ignored) {}
        try {
            SharedPreferences rk = getSharedPreferences("TournamentRankings", MODE_PRIVATE);
            JSONObject contrib = new JSONObject(rk.getString("MATCH_CONTRIB", "{}"));
            JSONObject prev = contrib.optJSONObject(id);
            if (prev != null) {
                JSONObject bat = new JSONObject(rk.getString("BATSMAN_STATS", "{}"));
                JSONObject bowl = new JSONObject(rk.getString("BOWLER_STATS", "{}"));
                mergeStats(bat, prev.optJSONObject("bat"), -1);
                mergeStats(bowl, prev.optJSONObject("bowl"), -1);
                contrib.remove(id);
                rk.edit().putString("MATCH_CONTRIB", contrib.toString())
                        .putString("BATSMAN_STATS", bat.toString())
                        .putString("BOWLER_STATS", bowl.toString()).apply();
            }
        } catch (Exception ignored) {}
        // QF/SF-এর বিজয়ীকে পরের পর্যায় থেকে সরানো
        if (winner != null && (id.startsWith("QFMatch_") || id.startsWith("SFMatch_"))) {
            try {
                SharedPreferences tp = getSharedPreferences("TournamentData", MODE_PRIVATE);
                JSONObject main = new JSONObject(tp.getString("ALL_DATA", "{}"));
                java.util.List<String> teams = FixturesActivity.canonicalTeams(main);
                int wi = teams.indexOf(winner);
                JSONArray next = main.optJSONArray(id.startsWith("QFMatch_") ? "MatchesSF" : "MatchesFinal");
                if (wi > 0 && next != null) {
                    for (int k = 0; k < next.length(); k++) {
                        JSONObject m = next.getJSONObject(k);
                        for (int side = 1; side <= 2; side++) {
                            if (m.optInt("team" + side + "_idx", 0) == wi) { m.put("team" + side + "_idx", 0); m.put("team" + side, ""); }
                        }
                    }
                    tp.edit().putString("ALL_DATA", main.toString()).apply();
                }
            } catch (Exception ignored) {}
        }
    }

    private void showPremiumUndoDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dpToPx(24), dpToPx(32), dpToPx(24), dpToPx(24));
        container.setGravity(Gravity.CENTER_HORIZONTAL);

        GradientDrawable bgShape = new GradientDrawable();
        bgShape.setColor(Color.WHITE);
        bgShape.setCornerRadius(dpToPx(20));
        container.setBackground(bgShape);

        container.addView(UiIcons.badge(this, R.drawable.ic_ui_history, Color.parseColor("#2563EB"), 60, 28, 18));

        TextView title = new TextView(this);
        title.setText("Confirm Undo");
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Color.parseColor("#1E293B"));
        title.setPadding(0, dpToPx(16), 0, dpToPx(8));
        title.setGravity(Gravity.CENTER);
        container.addView(title);

        TextView message = new TextView(this);
        int count = matchData.getUndoCount();
        message.setText("Undo the last action? " + count + " " + (count == 1 ? "step" : "steps") + " can be undone (balls, wickets, extras, swaps, retirements, penalties, bowler changes).");
        message.setTextSize(13);
        message.setTextColor(Color.parseColor("#64748B"));
        message.setGravity(Gravity.CENTER);
        message.setPadding(0, 0, 0, dpToPx(24));
        container.addView(message);

        LinearLayout btnLayout = new LinearLayout(this);
        btnLayout.setOrientation(LinearLayout.HORIZONTAL);

        Button btnCancel = new Button(this);
        btnCancel.setText("Cancel");
        btnCancel.setTextColor(Color.parseColor("#475569"));
        btnCancel.setBackgroundColor(Color.TRANSPARENT);
        btnCancel.setAllCaps(false);
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(0, dpToPx(48), 1.0f);
        cancelParams.setMargins(0, 0, dpToPx(8), 0);
        btnCancel.setLayoutParams(cancelParams);
        btnCancel.setOnClickListener(v -> dialog.dismiss());

        Button btnUndoAction = new Button(this);
        btnUndoAction.setText("Undo");
        btnUndoAction.setTextColor(Color.WHITE);
        btnUndoAction.setAllCaps(false);
        GradientDrawable undoBg = new GradientDrawable();
        undoBg.setColor(Color.parseColor("#EF4444"));
        undoBg.setCornerRadius(dpToPx(12));
        btnUndoAction.setBackground(undoBg);
        LinearLayout.LayoutParams undoParams = new LinearLayout.LayoutParams(0, dpToPx(48), 1.0f);
        btnUndoAction.setLayoutParams(undoParams);

        btnUndoAction.setOnClickListener(v -> {
            dialog.dismiss();
            performUndo();
        });

        btnLayout.addView(btnCancel);
        btnLayout.addView(btnUndoAction);
        container.addView(btnLayout);

        dialog.setContentView(container);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout((int)(getResources().getDisplayMetrics().widthPixels * 0.85), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private void showPremiumRetireDialog() {
    final Dialog dialog = new Dialog(this);
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
    
    LinearLayout container = new LinearLayout(this);
    container.setOrientation(LinearLayout.VERTICAL);
    container.setPadding(40, 40, 40, 40);
    
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(Color.WHITE);
    bg.setCornerRadius(40);
    container.setBackground(bg);

    TextView title = new TextView(this);
    title.setText("Retire Batsman");
    title.setTextSize(20);
    title.setTypeface(null, Typeface.BOLD);
    title.setPadding(0, 0, 0, 20);
    container.addView(title);

    // ✅ FIX: কে retire হবে তা user select করতে পারবে
    TextView tvWho = new TextView(this);
    tvWho.setText("Who is retiring?");
    tvWho.setTextSize(13);
    tvWho.setTextColor(Color.GRAY);
    tvWho.setPadding(0, 0, 0, 8);
    container.addView(tvWho);

    // Striker / Non-Striker toggle
    final boolean[] retireStriker = {true}; // default: striker retire হবে
    LinearLayout toggleRow = new LinearLayout(this);
    toggleRow.setOrientation(LinearLayout.HORIZONTAL);
    toggleRow.setPadding(0, 0, 0, 20);

    Button btnPickStriker = new Button(this);
    btnPickStriker.setText(strikerName + " *");
    btnPickStriker.setAllCaps(false);
    btnPickStriker.setTextSize(12);
    LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(0, 90, 1f);
    toggleParams.setMargins(0, 0, 8, 0);
    btnPickStriker.setLayoutParams(toggleParams);
    btnPickStriker.setBackgroundColor(Color.parseColor("#10B981")); // selected by default
    btnPickStriker.setTextColor(Color.WHITE);

    Button btnPickNonStriker = new Button(this);
    btnPickNonStriker.setText(nonStrikerName);
    btnPickNonStriker.setAllCaps(false);
    btnPickNonStriker.setTextSize(12);
    btnPickNonStriker.setLayoutParams(new LinearLayout.LayoutParams(0, 90, 1f));
    btnPickNonStriker.setBackgroundColor(Color.LTGRAY);
    btnPickNonStriker.setTextColor(Color.BLACK);

    btnPickStriker.setOnClickListener(v -> {
        retireStriker[0] = true;
        btnPickStriker.setBackgroundColor(Color.parseColor("#10B981"));
        btnPickStriker.setTextColor(Color.WHITE);
        btnPickNonStriker.setBackgroundColor(Color.LTGRAY);
        btnPickNonStriker.setTextColor(Color.BLACK);
    });
    btnPickNonStriker.setOnClickListener(v -> {
        retireStriker[0] = false;
        btnPickNonStriker.setBackgroundColor(Color.parseColor("#10B981"));
        btnPickNonStriker.setTextColor(Color.WHITE);
        btnPickStriker.setBackgroundColor(Color.LTGRAY);
        btnPickStriker.setTextColor(Color.BLACK);
    });
    toggleRow.addView(btnPickStriker);
    toggleRow.addView(btnPickNonStriker);
    container.addView(toggleRow);

    final EditText etNewPlayer = new EditText(this);
    etNewPlayer.setHint("Enter New Batsman Name");
    etNewPlayer.setPadding(20, 30, 20, 30);
    GradientDrawable etBg = new GradientDrawable();
    etBg.setStroke(2, Color.LTGRAY);
    etBg.setCornerRadius(15);
    etNewPlayer.setBackground(etBg);
    container.addView(etNewPlayer);

    LinearLayout btnRow = new LinearLayout(this);
    btnRow.setPadding(0, 30, 0, 0);

    Button btnHurt = new Button(this);
    btnHurt.setText("Retired Hurt");
    btnHurt.setBackgroundColor(Color.parseColor("#F59E0B"));
    btnHurt.setTextColor(Color.WHITE);
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, 110, 1f);
    p.setMargins(0, 0, 10, 0);
    btnHurt.setLayoutParams(p);
    btnHurt.setOnClickListener(v -> {
        String name = etNewPlayer.getText().toString().trim();
        if (name.isEmpty()) { Toast.makeText(this, "Enter new batsman name", Toast.LENGTH_SHORT).show(); return; }

        // ✅ FIX: আসল retire logic — isHurt=true (wicket count বাড়ে না)
        if (name.equalsIgnoreCase(retireStriker[0] ? strikerName : nonStrikerName)) {
            Toast.makeText(this, "Enter the incoming batter's name, not the one retiring", Toast.LENGTH_SHORT).show(); return;
        }
        if (invalidIncomingBatter(name, retireStriker[0] ? nonStrikerName : strikerName)) return;
        dialog.dismiss();
        if (retireStriker[0]) {
            matchData.retireStriker(true);
            strikerName = name;
            matchData.strikerName = name;
            matchData.resetStrikerStats();
            tvStrikerName.setText(name + " *");
        } else {
            // Non-striker retire
            matchData.retireNonStriker(true);
            nonStrikerName = name;
            matchData.nonStrikerName = name;
            matchData.resetNonStrikerStats();
            tvNonStrikerName.setText(name);
        }
        restoreRetiredHurt(name);
        updateScoreboardDisplay();
        Toast.makeText(this, name + " is in — Retired Hurt recorded", Toast.LENGTH_SHORT).show();
    });

    Button btnOut = new Button(this);
    btnOut.setText("Retired Out");
    btnOut.setBackgroundColor(Color.parseColor("#EF4444"));
    btnOut.setTextColor(Color.WHITE);
    btnOut.setLayoutParams(new LinearLayout.LayoutParams(0, 110, 1f));
    btnOut.setOnClickListener(v -> {
        String name = etNewPlayer.getText().toString().trim();
        if (name.isEmpty()) { Toast.makeText(this, "Enter new batsman name", Toast.LENGTH_SHORT).show(); return; }

        // ✅ FIX: আসল retire logic — isHurt=false (wicket count বাড়ে)
        if (name.equalsIgnoreCase(retireStriker[0] ? strikerName : nonStrikerName)) {
            Toast.makeText(this, "Enter the incoming batter's name, not the one retiring", Toast.LENGTH_SHORT).show(); return;
        }
        if (invalidIncomingBatter(name, retireStriker[0] ? nonStrikerName : strikerName)) return;
        dialog.dismiss();
        if (retireStriker[0]) {
            matchData.retireStriker(false);
            strikerName = name;
            matchData.strikerName = name;
            matchData.resetStrikerStats();
            tvStrikerName.setText(name + " *");
        } else {
            // Non-striker retire
            matchData.retireNonStriker(false);
            nonStrikerName = name;
            matchData.nonStrikerName = name;
            matchData.resetNonStrikerStats();
            tvNonStrikerName.setText(name);
        }
        restoreRetiredHurt(name);
        updateScoreboardDisplay();
        afterBallChecks();   // Retired out শেষ উইকেট হলে ইনিংস/ম্যাচ শেষ
        Toast.makeText(this, name + " is in — Retired Out recorded", Toast.LENGTH_SHORT).show();
    });

    btnRow.addView(btnHurt);
    btnRow.addView(btnOut);
    container.addView(btnRow);

    // Cancel button
    Button btnCancel = new Button(this);
    btnCancel.setText("Cancel");
    btnCancel.setAllCaps(false);
    btnCancel.setBackgroundColor(Color.TRANSPARENT);
    btnCancel.setTextColor(Color.GRAY);
    LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    cancelParams.setMargins(0, 10, 0, 0);
    btnCancel.setLayoutParams(cancelParams);
    btnCancel.setOnClickListener(v -> dialog.dismiss());
    container.addView(btnCancel);

    dialog.setContentView(container);
    if (dialog.getWindow() != null) {
        dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
    }
    dialog.show();
}

    private void showPremiumPenaltyDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dpToPx(24), dpToPx(28), dpToPx(24), dpToPx(24));
        container.setGravity(Gravity.CENTER_HORIZONTAL);

        GradientDrawable bgShape = new GradientDrawable();
        bgShape.setColor(Color.WHITE);
        bgShape.setCornerRadius(dpToPx(20));
        container.setBackground(bgShape);

        TextView title = new TextView(this);
        title.setText("⚠️ Penalty Runs");
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Color.parseColor("#1E293B"));
        title.setPadding(0, 0, 0, dpToPx(8));
        container.addView(title);

        TextView message = new TextView(this);
        message.setText("Award 5 penalty runs to:");
        message.setTextSize(14);
        message.setTextColor(Color.parseColor("#64748B"));
        message.setPadding(0, 0, 0, dpToPx(24));
        container.addView(message);

        Button btnBatting = new Button(this);
        btnBatting.setText("+5 to Batting Team");
        btnBatting.setTextColor(Color.WHITE);
        btnBatting.setAllCaps(false);
        GradientDrawable batBg = new GradientDrawable();
        batBg.setColor(Color.parseColor("#10B981"));
        batBg.setCornerRadius(dpToPx(12));
        btnBatting.setBackground(batBg);
        LinearLayout.LayoutParams batParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(48));
        batParams.setMargins(0, 0, 0, dpToPx(12));
        btnBatting.setLayoutParams(batParams);
        btnBatting.setOnClickListener(v -> {
            dialog.dismiss();
            matchData.addPenaltyRuns(5);
            updateScoreboardDisplay();
            Toast.makeText(MainActivity.this, "5 Penalty runs awarded to Batting Team", Toast.LENGTH_SHORT).show();
            afterBallChecks();   // পেনাল্টিতে টার্গেট পূরণ হলে ম্যাচ শেষ
        });
        container.addView(btnBatting);

        Button btnBowling = new Button(this);
        btnBowling.setText("+5 to Bowling Team");
        btnBowling.setTextColor(Color.WHITE);
        btnBowling.setAllCaps(false);
        GradientDrawable bowlBg = new GradientDrawable();
        bowlBg.setColor(Color.parseColor("#3B82F6"));
        bowlBg.setCornerRadius(dpToPx(12));
        btnBowling.setBackground(bowlBg);
        LinearLayout.LayoutParams bowlParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(48));
        bowlParams.setMargins(0, 0, 0, dpToPx(16));
        btnBowling.setLayoutParams(bowlParams);
        btnBowling.setOnClickListener(v -> {
            dialog.dismiss();
            // ✅ FIX: আগে এই বাটন শুধু Toast দেখাতো, কোনো রান যোগ হতো না।
            // বোলিং টিম যদি আগেই ব্যাট করে থাকে (২য় ইনিংস চলছে) তাদের
            // ১ম ইনিংসের স্কোর/টার্গেটে সরাসরি যোগ হবে। এখনো ব্যাট না করলে
            // রানটা জমা থাকবে এবং তাদের ইনিংস শুরু হলে স্কোরে যোগ হবে।
            matchData.addPenaltyRunsToBowlingTeam(5);
            updateScoreboardDisplay();
            String msg = matchData.isSecondInnings
                    ? "5 Penalty runs added to " + matchData.teamBattingFirst + "'s total"
                    : "5 Penalty runs will be added to " + matchData.teamBattingSecond + "'s total when their innings begins";
            Toast.makeText(MainActivity.this, msg, Toast.LENGTH_LONG).show();
        });
        container.addView(btnBowling);

        TextView btnCancel = new TextView(this);
        btnCancel.setText("Cancel");
        btnCancel.setTextColor(Color.parseColor("#64748B"));
        btnCancel.setTextSize(16);
        btnCancel.setGravity(Gravity.CENTER);
        btnCancel.setPadding(0, dpToPx(8), 0, 0);
        btnCancel.setOnClickListener(v -> dialog.dismiss());
        container.addView(btnCancel);

        dialog.setContentView(container);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout((int)(getResources().getDisplayMetrics().widthPixels * 0.85), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private void showPremiumInjuredDialog() {
    final Dialog dialog = new Dialog(this);
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
    
    LinearLayout container = new LinearLayout(this);
    container.setOrientation(LinearLayout.VERTICAL);
    container.setPadding(40, 40, 40, 40);
    
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(Color.WHITE);
    bg.setCornerRadius(40);
    container.setBackground(bg);

    TextView title = new TextView(this);
    title.setText("Change Bowler (Injured)");
    title.setTextSize(18);
    title.setTypeface(null, Typeface.BOLD);
    title.setPadding(0, 0, 0, 20);
    container.addView(title);

    final EditText etNewBowler = new EditText(this);
    etNewBowler.setHint("Enter New Bowler Name");
    etNewBowler.setPadding(20, 30, 20, 30);
    GradientDrawable etBg = new GradientDrawable();
    etBg.setStroke(2, Color.LTGRAY);
    etBg.setCornerRadius(15);
    etNewBowler.setBackground(etBg);
    container.addView(etNewBowler);

    Button btnConfirm = new Button(this);
    btnConfirm.setText("Replace Bowler");
    btnConfirm.setTextColor(Color.WHITE);
    GradientDrawable bBg = new GradientDrawable();
    bBg.setColor(Color.parseColor("#6366F1"));
    bBg.setCornerRadius(15);
    btnConfirm.setBackground(bBg);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 110);
    lp.setMargins(0, 30, 0, 0);
    btnConfirm.setLayoutParams(lp);
    btnConfirm.setOnClickListener(v -> {
        String name = etNewBowler.getText().toString().trim();
        if(name.isEmpty()) { Toast.makeText(this, "Enter name", Toast.LENGTH_SHORT).show(); return; }
        if (name.equalsIgnoreCase(matchData.currentBowlerName)) {
            Toast.makeText(this, "Cannot select the injured bowler again", Toast.LENGTH_SHORT).show();
            return;
        }

        // ✅ FIX: আগে এখানে কোনো লজিকই ছিল না ("TODO" ছিল) — বোলার
        // ইনজুরড হলে বাস্তবে কিছুই বদলাতো না। এখন over মাঝপথে থামিয়ে
        // (strike/over সংখ্যা অপরিবর্তিত রেখে) নতুন বোলার সেট করা হচ্ছে।
        matchData.replaceBowlerMidOver(name);
        tvBowlerName.setText(name);
        updateScoreboardDisplay();
        updateThisOverDisplay();
        Toast.makeText(this, name + " is now bowling (replaced injured bowler)", Toast.LENGTH_SHORT).show();

        dialog.dismiss();
    });
    container.addView(btnConfirm);

    dialog.setContentView(container);
    if (dialog.getWindow() != null) {
        dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
    }
    dialog.show();
}


    /** Retired hurt ব্যাটার আবার নামলে তার আগের রান/বল/৪/৬ থেকে ইনিংস চলবে (ICC Law 25.4)। */
    private void restoreRetiredHurt(String name) {
        if (name == null) return;
        int[] st = matchData.resumeRetiredHurt(name);
        if (st == null) return;
        if (name.equals(matchData.strikerName)) {
            matchData.strikerRuns = st[0]; matchData.strikerBalls = st[1]; matchData.striker4s = st[2]; matchData.striker6s = st[3];
        } else if (name.equals(matchData.nonStrikerName)) {
            matchData.nonStrikerRuns = st[0]; matchData.nonStrikerBalls = st[1]; matchData.nonStriker4s = st[2]; matchData.nonStriker6s = st[3];
        }
        Toast.makeText(this, name + " resumes the innings on " + st[0] + " (" + st[1] + ")", Toast.LENGTH_LONG).show();
    }

    /** নতুন ব্যাটারের নাম ঠিক আছে কিনা: এখন ক্রিজে থাকা বা আগে আউট হওয়া কেউ নয়। */
    private boolean invalidIncomingBatter(String name, String stayingBatter) {
        if (name.equalsIgnoreCase(stayingBatter)) {
            Toast.makeText(this, name + " is already batting", Toast.LENGTH_SHORT).show();
            return true;
        }
        if (matchData.isAlreadyOut(name)) {
            Toast.makeText(this, name + " is already out in this innings", Toast.LENGTH_SHORT).show();
            return true;
        }
        return false;
    }

    private void swapBatsmenNames() {
        String temp = strikerName; strikerName = nonStrikerName; nonStrikerName = temp;
        tvStrikerName.setText(strikerName + " *"); tvNonStrikerName.setText(nonStrikerName);
    }

    private void setScoringButtonsEnabled(boolean enabled) {
        for (Button button : runButtons) if (button != null) button.setEnabled(enabled);
        cbWide.setEnabled(enabled); cbNoBall.setEnabled(enabled); cbByes.setEnabled(enabled); cbLegByes.setEnabled(enabled); cbWicket.setEnabled(enabled); 
        btnUndo.setEnabled(enabled); btnSwap.setEnabled(enabled); btnPenalty.setEnabled(enabled); btnRetire.setEnabled(enabled); btnInjured.setEnabled(enabled);
    }

    private void updateScoreboardDisplay() {
        if (matchData.isTest()) {
            TestMatch tm = matchData.test;
            int n = tm.currentNumber();
            String bat = matchData.getBattingTeamName();
            tvBattingTeam.setText("Day " + tm.dayNumber(matchData.ballsBowled) + " · " + ordinal(n) + " Innings");
            tvRRR.setVisibility(View.GONE);
            String eq;
            if (n == 1) eq = "";
            else if (tm.target > 0) {
                int need = tm.target - matchData.totalRuns;
                eq = need <= 0 ? "Target reached" : bat + " need " + need + " runs to win (" + (matchData.maxWickets() - matchData.totalWickets) + " wkts left)";
            } else {
                int diff = tm.totalOf(bat) + matchData.totalRuns - tm.totalOf(tm.other(bat));
                eq = diff < 0 ? bat + " trail by " + (-diff) + " runs" : diff == 0 ? "Scores level" : bat + " lead by " + diff + " runs";
            }
            tvMatchEquation.setText(eq);
            tvMatchEquation.setVisibility(eq.isEmpty() ? View.GONE : View.VISIBLE);
        } else if (matchData.isSecondInnings) {
            tvBattingTeam.setText("2nd Innings");
            int runsNeeded = matchData.targetRuns - matchData.totalRuns;
            int totalBalls = Integer.parseInt(matchData.totalOvers) * 6;
            int ballsRemaining = totalBalls - matchData.ballsBowled;
            double rrr = (ballsRemaining > 0) ? (runsNeeded * 6.0) / ballsRemaining : 0.0;
            if(rrr < 0) rrr = 0.0;
            tvRRR.setText("RRR: " + String.format("%.2f", rrr)); tvRRR.setVisibility(View.VISIBLE);
            tvMatchEquation.setText(runsNeeded <= 0 ? "Match Won!" : ballsRemaining <= 0 ? "Match Lost/Tied" : "Need " + runsNeeded + " runs in " + ballsRemaining + " balls");
            tvMatchEquation.setVisibility(View.VISIBLE);
        } else {
            tvBattingTeam.setText("1st Innings"); tvRRR.setVisibility(View.GONE); tvMatchEquation.setVisibility(View.GONE);
        }

        tvTotalScore.setText(matchData.getBattingTeamName() + "  " + matchData.getScoreString());
        tvOvers.setText("(" + matchData.getOversString() + ")");
        tvExtrasDetail.setText(matchData.getExtrasString());
        tvPartnership.setText(matchData.getPartnershipString());
        // ✅ FIX #1: Show Run Rate setting অনুযায়ী CRR দেখানো বা লুকানো হচ্ছে।
        SharedPreferences appPrefs = getSharedPreferences("AppSettings", MODE_PRIVATE);
        boolean showRunRate = appPrefs.getBoolean("SHOW_RUN_RATE", true);
        tvCRR.setText("CRR: " + matchData.getCRR());
        tvCRR.setVisibility(showRunRate ? View.VISIBLE : View.GONE);
        tvStrikerRuns.setText(String.valueOf(matchData.strikerRuns)); tvStrikerBalls.setText(String.valueOf(matchData.strikerBalls)); tvStriker4s.setText(String.valueOf(matchData.striker4s)); tvStriker6s.setText(String.valueOf(matchData.striker6s)); tvStrikerSR.setText(matchData.getStrikerSR());
        tvNonStrikerRuns.setText(String.valueOf(matchData.nonStrikerRuns)); tvNonStrikerBalls.setText(String.valueOf(matchData.nonStrikerBalls)); tvNonStriker4s.setText(String.valueOf(matchData.nonStriker4s)); tvNonStriker6s.setText(String.valueOf(matchData.nonStriker6s)); tvNonStrikerSR.setText(matchData.getNonStrikerSR());
        tvBowlerOvers.setText(matchData.getBowlerFigures()); tvBowlerMaidens.setText(String.valueOf(matchData.currentBowlerMaidens)); tvBowlerRuns.setText(String.valueOf(matchData.bowlerRuns)); tvBowlerWickets.setText(String.valueOf(matchData.bowlerWickets)); tvBowlerER.setText(matchData.getBowlerER());
        updateThisOverDisplay();

        // 💾 Room Database Auto-Save: Save ball-by-ball progress asynchronously on every score update
        com.cricketscorez.proapp.room.LiveMatchProgressRepository.autoSave(this, matchData);
    }

    private void updateThisOverDisplay() {
        layoutThisOver.removeAllViews();
        int legalBallCount = 0;
        for (BallEvent event : matchData.currentOverBalls) {
            // 6টি legal ball এর পর আর ball count হবে না
            if (legalBallCount >= 6) break;
            TextView ballView = new TextView(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dpToPx(35), dpToPx(35));
            params.setMargins(0, 0, dpToPx(6), 0);
            ballView.setLayoutParams(params);
            ballView.setGravity(Gravity.CENTER);
            ballView.setTextSize(12);
            // ডট বলে "0"; W, W+1, W+wd, wd+2, nb+4, nb+1b, 2lb …
            String text = BallFeed.chip(event);
            int bgRes = R.drawable.bg_circle_green;
            int textColor = Color.parseColor("#00796B");
            if (event.isWicket) {
                textColor = Color.RED;
            } else if (event.isExtra) {
                textColor = Color.parseColor("#B45309");
            } else if (event.runs == 0) {
                textColor = Color.GRAY;
            } else if (event.runs == 4 || event.runs == 6) {
                bgRes = R.drawable.bg_circle_green_solid; textColor = Color.WHITE;
            }
            ballView.setTextSize(text.length() > 3 ? 9 : text.length() > 2 ? 10 : 12);
            ballView.setBackgroundResource(bgRes);
            ballView.setTextColor(textColor);
            ballView.setText(text);
            layoutThisOver.addView(ballView);
            if (event.isLegalBall) legalBallCount++;
        }
    }

        private int dpToPx(int dp) { return Math.round((float) dp * getResources().getDisplayMetrics().density); }
    private void setRunButtonListeners() { 
        runButtons[0]=findViewById(R.id.btnRun0); runButtons[1]=findViewById(R.id.btnRun1); runButtons[2]=findViewById(R.id.btnRun2); 
        runButtons[3]=findViewById(R.id.btnRun3); runButtons[4]=findViewById(R.id.btnRun4); runButtons[5]=findViewById(R.id.btnRun5); runButtons[6]=findViewById(R.id.btnRun6); 
        for(int i=0; i<runButtons.length; i++) { 
            final int r=i; 
            if(runButtons[i]!=null) 
                runButtons[i].setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { recordScoringEvent(r); } }); 
        } 
    }
    // ── নিজস্ব MySQL সার্ভারে লাইভ স্কোর আপডেট করার মেথড ───────────────────────
    private void syncScoreToServer() {
        ApiInterface apiInterface = ApiClient.getClient().create(ApiInterface.class);

        // আপনার কোড অনুযায়ী বর্তমান ডাটা থেকে ভ্যালুগুলো নেওয়া হচ্ছে
        // Match ID হিসেবে বর্তমানে একটি ডামি "1" ব্যবহার করা হচ্ছে। 
        // আপনি ফিক্সচার থেকে প্রাপ্ত আইডি এখানে ডায়নামিকভাবে পাঠাতে পারেন।
        String matchId = "1"; 
        
        int runs = matchData.totalRuns;
        int wickets = matchData.totalWickets;
        String overs = tvOvers.getText().toString().replace("Overs: ", "").trim();
        int target = matchData.targetRuns;
        int innings = matchData.isSecondInnings ? 2 : 1;
        String status = "Live";

        apiInterface.updateLiveScore(matchId, runs, wickets, overs, target, innings, status)
            .enqueue(new Callback<Void>() {
                @Override
                public void onResponse(Call<Void> call, Response<Void> response) {
                    if (response.isSuccessful()) {
                        Log.d("LIVE_SYNC", "Score updated on server!");
                    }
                }

                @Override
                public void onFailure(Call<Void> call, Throwable t) {
                    Log.e("LIVE_ERROR", "Sync failed: " + t.getMessage());
                }
            });
    }
}
