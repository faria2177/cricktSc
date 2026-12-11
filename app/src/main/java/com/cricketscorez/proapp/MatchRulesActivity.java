package com.cricketscorez.proapp;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/**
 * MatchRulesActivity — "Match Settings" (New Match → Overs-এর নিচে)।
 * Players per team, No ball (re-ball + runs), Wide (re-ball + runs)।
 * Save করলে MatchRules-এ সংরক্ষণ হয় এবং নতুন ম্যাচে প্রয়োগ হয়।
 */
public class MatchRulesActivity extends Activity {

    private int players, nbRuns, wdRuns;
    private TextView tvPlayers, tvNb, tvWd, tvPlayersHint;
    private Switch swNb, swWd;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_match_rules);
        getWindow().setStatusBarColor(Color.parseColor("#1E3A8A"));

        players = MatchRules.players(this);
        nbRuns  = MatchRules.noBallRuns(this);
        wdRuns  = MatchRules.wideRuns(this);

        tvPlayers     = findViewById(R.id.playersValue);
        tvNb          = findViewById(R.id.nbRunsValue);
        tvWd          = findViewById(R.id.wdRunsValue);
        tvPlayersHint = findViewById(R.id.tvPlayersHint);
        swNb          = findViewById(R.id.swNbReball);
        swWd          = findViewById(R.id.swWdReball);
        swNb.setChecked(MatchRules.noBallReball(this));
        swWd.setChecked(MatchRules.wideReball(this));

        findViewById(R.id.playersMinus).setOnClickListener(v -> { players = clamp(players - 1, MatchRules.MIN_PLAYERS, MatchRules.MAX_PLAYERS); render(); });
        findViewById(R.id.playersPlus).setOnClickListener(v  -> { players = clamp(players + 1, MatchRules.MIN_PLAYERS, MatchRules.MAX_PLAYERS); render(); });
        findViewById(R.id.nbRunsMinus).setOnClickListener(v -> { nbRuns = clamp(nbRuns - 1, MatchRules.MIN_EXTRA_RUNS, MatchRules.MAX_EXTRA_RUNS); render(); });
        findViewById(R.id.nbRunsPlus).setOnClickListener(v  -> { nbRuns = clamp(nbRuns + 1, MatchRules.MIN_EXTRA_RUNS, MatchRules.MAX_EXTRA_RUNS); render(); });
        findViewById(R.id.wdRunsMinus).setOnClickListener(v -> { wdRuns = clamp(wdRuns - 1, MatchRules.MIN_EXTRA_RUNS, MatchRules.MAX_EXTRA_RUNS); render(); });
        findViewById(R.id.wdRunsPlus).setOnClickListener(v  -> { wdRuns = clamp(wdRuns + 1, MatchRules.MIN_EXTRA_RUNS, MatchRules.MAX_EXTRA_RUNS); render(); });

        findViewById(R.id.btnRulesBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnRulesSave).setOnClickListener(v -> {
            MatchRules.save(this, players, nbRuns, swNb.isChecked(), wdRuns, swWd.isChecked());
            Toast.makeText(this, "Match settings saved", Toast.LENGTH_SHORT).show();
            setResult(RESULT_OK);
            finish();
        });
        render();
    }

    private static int clamp(int v, int min, int max) { return Math.max(min, Math.min(max, v)); }

    private void render() {
        tvPlayers.setText(String.valueOf(players));
        tvNb.setText(String.valueOf(nbRuns));
        tvWd.setText(String.valueOf(wdRuns));
        int wk = Math.max(1, players - 1);
        tvPlayersHint.setText("All out after " + wk + (wk == 1 ? " wicket" : " wickets"));
    }
}
