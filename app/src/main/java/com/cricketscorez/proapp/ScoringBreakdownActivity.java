package com.cricketscorez.proapp;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;
import java.util.ArrayList;

public class ScoringBreakdownActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scoring_breakdown);

        // --- ডাটা রিসিভ ---
        ArrayList<Integer> runs1 = getIntent().getIntegerArrayListExtra("INN1_DATA");
        ArrayList<Integer> wkts1 = getIntent().getIntegerArrayListExtra("INN1_WICKET_DATA");
        ArrayList<Integer> runs2 = getIntent().getIntegerArrayListExtra("INN2_DATA");
        ArrayList<Integer> wkts2 = getIntent().getIntegerArrayListExtra("INN2_WICKET_DATA");

        int t1Sixes = getIntent().getIntExtra("T1_SIXES", 0);
        int t1Fours = getIntent().getIntExtra("T1_FOURS", 0);
        int t1Dots = getIntent().getIntExtra("T1_DOTS", 0);
        int t1Extras = getIntent().getIntExtra("T1_EXTRAS", 0);

        int t2Sixes = getIntent().getIntExtra("T2_SIXES", 0);
        int t2Fours = getIntent().getIntExtra("T2_FOURS", 0);
        int t2Dots = getIntent().getIntExtra("T2_DOTS", 0);
        int t2Extras = getIntent().getIntExtra("T2_EXTRAS", 0);

        // --- হেল্পার অবজেক্ট ---
        MatchData helper = new MatchData(null, null, "20");

        // --- ভিউ বাইন্ডিং এবং ডাটা সেট ---
        ((TextView)findViewById(R.id.tvTeam1Name)).setText(getIntent().getStringExtra("TEAM_1"));
        ((TextView)findViewById(R.id.tvTeam2Name)).setText(getIntent().getStringExtra("TEAM_2"));

        // Phase — মোট ওভার অনুযায়ী: Powerplay ≈ প্রথম ৩০% (২০ ওভারে ১-৬, ৫০ ওভারে ১-১০),
        // Final ≈ শেষ ২৫% (২০ ওভারে ১৬-২০), বাকিটা Middle। আগে সবসময় ১-৬/৭-১৫/১৬-২০ ধরা হতো।
        int ov = 20;
        try { ov = Integer.parseInt(getIntent().getStringExtra("TOTAL_OVERS").trim()); } catch (Exception ignored) {}
        if (ov < 1) ov = 20;
        int pp = ov >= 50 ? 10 : Math.max(1, Math.round(ov * 0.3f));
        int fin = ov >= 50 ? 10 : Math.max(1, Math.round(ov * 0.25f));
        if (pp + fin > ov) fin = Math.max(0, ov - pp);
        int midEnd = ov - fin;
        setTextSafely(R.id.tvT1PowerPlay, helper.getPhaseScore(runs1, wkts1, 1, pp));
        setTextSafely(R.id.tvT2PowerPlay, helper.getPhaseScore(runs2, wkts2, 1, pp));

        setTextSafely(R.id.tvT1Middle, midEnd > pp ? helper.getPhaseScore(runs1, wkts1, pp + 1, midEnd) : "-");
        setTextSafely(R.id.tvT2Middle, midEnd > pp ? helper.getPhaseScore(runs2, wkts2, pp + 1, midEnd) : "-");

        setTextSafely(R.id.tvT1Final, fin > 0 ? helper.getPhaseScore(runs1, wkts1, midEnd + 1, ov) : "-");
        setTextSafely(R.id.tvT2Final, fin > 0 ? helper.getPhaseScore(runs2, wkts2, midEnd + 1, ov) : "-");

        // Stats
        setTextSafely(R.id.tvT1Sixes, String.valueOf(t1Sixes));
        setTextSafely(R.id.tvT2Sixes, String.valueOf(t2Sixes));

        setTextSafely(R.id.tvT1Fours, String.valueOf(t1Fours));
        setTextSafely(R.id.tvT2Fours, String.valueOf(t2Fours));

        // Boundary Runs (4*4 + 6*6)
        setTextSafely(R.id.tvT1BoundRuns, String.valueOf(helper.getBoundaryRuns(t1Fours, t1Sixes)));
        setTextSafely(R.id.tvT2BoundRuns, String.valueOf(helper.getBoundaryRuns(t2Fours, t2Sixes)));

        // Dot ball % (মোট বলের সাপেক্ষে ডট বল)
        // আসল বৈধ বলের সংখ্যা (আগে অসম্পূর্ণ ওভারকেও ৬ বল ধরা হতো)
        int balls1 = getIntent().getIntExtra("T1_BALLS", -1);
        int balls2 = getIntent().getIntExtra("T2_BALLS", -1);
        if (balls1 < 0) balls1 = (runs1 != null && runs1.size() > 1) ? (runs1.size() - 1) * 6 : 0;
        if (balls2 < 0) balls2 = (runs2 != null && runs2.size() > 1) ? (runs2.size() - 1) * 6 : 0;
        setTextSafely(R.id.tvT1Dots, helper.getDotBallPercent(t1Dots, balls1));
        setTextSafely(R.id.tvT2Dots, helper.getDotBallPercent(t2Dots, balls2));

        setTextSafely(R.id.tvT1Extras, String.valueOf(t1Extras));
        setTextSafely(R.id.tvT2Extras, String.valueOf(t2Extras));
    }

    private void setTextSafely(int id, String text) {
        TextView tv = findViewById(id);
        if (tv != null) tv.setText(text);
    }
}

