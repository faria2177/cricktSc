package com.cricketscorez.proapp;

import java.io.Serializable;
import java.util.ArrayList;

/**
 * Test match — প্রতিটি দল দুই ইনিংস, ওভারের সীমা নেই।
 * শেষ হওয়া ইনিংসগুলো এখানে জমা থাকে; চলতি ইনিংস MatchData-তেই স্কোর হয়।
 *
 * ICC নিয়ম:
 *  - Follow-on (Law 14): প্রথম ইনিংসে পিছিয়ে থাকা দল ৫ দিনের ম্যাচে ২০০, ৩-৪ দিনে ১৫০,
 *    ২ দিনে ১০০, ১ দিনে ৭৫ রানে পিছিয়ে থাকলে প্রথমে ব্যাট করা দল তাদের আবার ব্যাট করাতে পারে।
 *  - Declaration (Law 15): ব্যাটিং দল যেকোনো সময় ইনিংস ঘোষণা করতে পারে।
 *  - ফল: innings ও runs-এ জয়, runs-এ জয়, wickets-এ জয়, tie, draw।
 */
public class TestMatch implements Serializable {
    private static final long serialVersionUID = 1L;

    public static class Innings implements Serializable {
        private static final long serialVersionUID = 1L;
        public String batting = "", bowling = "";
        public int runs, wkts, balls;
        public boolean declared, allOut, followOn;
        public ArrayList<String[]> batsmen = new ArrayList<>();
        public ArrayList<String[]> bowlers = new ArrayList<>();
        public ArrayList<String> fow = new ArrayList<>();
        public ArrayList<BallEvent> ballEvents = new ArrayList<>();
        public String extras = "";
        public int extrasTotal;

        public String oversText() { return (balls / 6) + "." + (balls % 6); }

        /** যেমন 350, 210/5d, 180 (f/o) */
        public String scoreText() {
            String s = allOut ? String.valueOf(runs) : runs + "/" + wkts;
            if (declared) s += "d";
            return s;
        }
    }

    public int days = 5, oversPerDay = 90;
    public String teamA = "", teamB = "";       // teamA = প্রথমে ব্যাট করা দল
    public ArrayList<Innings> innings = new ArrayList<>();   // শেষ হওয়া ইনিংস
    public int target = 0;                        // ৪র্থ ইনিংসের টার্গেট (০ = এখনো নয়)
    public String result = "";
    public boolean finished = false;
    public boolean followOnEnforced = false;

    public TestMatch() {}

    public TestMatch(int days, int oversPerDay, String teamA, String teamB) {
        this.days = days;
        this.oversPerDay = oversPerDay;
        this.teamA = teamA;
        this.teamB = teamB;
    }

    public int followOnMargin() {
        if (days >= 5) return 200;
        if (days >= 3) return 150;
        if (days == 2) return 100;
        return 75;
    }

    /** এখন কততম ইনিংস চলছে (১–৪)। */
    public int currentNumber() { return innings.size() + 1; }

    public int totalOf(String team) {
        int t = 0;
        for (Innings i : innings) if (i.batting.equals(team)) t += i.runs;
        return t;
    }

    public int inningsCount(String team) {
        int n = 0;
        for (Innings i : innings) if (i.batting.equals(team)) n++;
        return n;
    }

    public String other(String team) { return team.equals(teamA) ? teamB : teamA; }

    /** "350 & 210/5d" — চলতি ইনিংস থাকলে (currentBat দল) সেটাও যোগ। */
    public String scoreLine(String team, String currentBat, int curRuns, int curWkts) {
        StringBuilder sb = new StringBuilder();
        for (Innings i : innings) {
            if (!i.batting.equals(team)) continue;
            if (sb.length() > 0) sb.append(" & ");
            sb.append(i.scoreText());
        }
        if (!finished && team.equals(currentBat)) {
            if (sb.length() > 0) sb.append(" & ");
            sb.append(curRuns).append("/").append(curWkts);
        }
        return sb.length() == 0 ? "Yet to bat" : sb.toString();
    }

    /** কোন দিন চলছে (মোট বল ÷ দিনের ওভার)। */
    public int dayNumber(int currentBalls) {
        int balls = currentBalls;
        for (Innings i : innings) balls += i.balls;
        int perDay = Math.max(1, oversPerDay) * 6;
        return Math.min(days, balls / perDay + 1);
    }
}
