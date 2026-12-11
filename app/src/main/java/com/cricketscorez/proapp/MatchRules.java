package com.cricketscorez.proapp;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * MatchRules — নতুন ম্যাচের Advanced settings (players per team, no ball, wide)।
 * SharedPreferences "MatchRules"-এ থাকে, তাই শেষবারের সেটিংস পরের ম্যাচেও মনে থাকে।
 * ম্যাচ শুরু হলে MatchData-তে কপি হয় — ফলে চলমান/রিজিউম করা ম্যাচ নিজের নিয়মেই চলে।
 */
public final class MatchRules {

    public static final String PREF = "MatchRules";
    public static final String K_PLAYERS = "players_per_team";
    public static final String K_NB_RUNS = "no_ball_runs";
    public static final String K_NB_REBALL = "no_ball_reball";
    public static final String K_WD_RUNS = "wide_runs";
    public static final String K_WD_REBALL = "wide_reball";

    public static final int MIN_PLAYERS = 2, MAX_PLAYERS = 15;
    public static final int MIN_EXTRA_RUNS = 0, MAX_EXTRA_RUNS = 5;

    private MatchRules() {}

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static int players(Context c)     { return p(c).getInt(K_PLAYERS, 11); }
    public static int noBallRuns(Context c)  { return p(c).getInt(K_NB_RUNS, 1); }
    public static boolean noBallReball(Context c) { return p(c).getBoolean(K_NB_REBALL, true); }
    public static int wideRuns(Context c)    { return p(c).getInt(K_WD_RUNS, 1); }
    public static boolean wideReball(Context c)   { return p(c).getBoolean(K_WD_REBALL, true); }

    public static void save(Context c, int players, int nbRuns, boolean nbReball, int wdRuns, boolean wdReball) {
        p(c).edit()
                .putInt(K_PLAYERS, players)
                .putInt(K_NB_RUNS, nbRuns)
                .putBoolean(K_NB_REBALL, nbReball)
                .putInt(K_WD_RUNS, wdRuns)
                .putBoolean(K_WD_REBALL, wdReball)
                .apply();
    }

    /** নতুন ম্যাচ শুরুর সময় MatchData-তে নিয়ম কপি করা। */
    public static void applyTo(Context c, MatchData md) {
        if (md == null) return;
        md.rulePlayersPerTeam = players(c);
        md.ruleNoBallRuns = noBallRuns(c);
        md.ruleReballNoBall = noBallReball(c);
        md.ruleWideRuns = wideRuns(c);
        md.ruleReballWide = wideReball(c);
    }

    private static String runs(int n) { return n + (n == 1 ? " run" : " runs"); }

    /** New Match স্ক্রিনে দেখানোর এক লাইনের সারাংশ। */
    public static String summary(Context c) {
        return players(c) + " players · NB " + runs(noBallRuns(c)) + (noBallReball(c) ? " + re-ball" : "")
                + " · Wide " + runs(wideRuns(c)) + (wideReball(c) ? " + re-ball" : "");
    }
}
