package com.cricketscorez.proapp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * এক ইনিংসের বল-বাই-বল তথ্য সাজানো: ওভার ভাগ, প্রতি বলের পরে স্কোর, ব্যাটারের রান (বল),
 * বোলারের ফিগার, উইকেটের ধরন — Ball by Ball ও Overs দুই পর্দাই এটা ব্যবহার করে।
 */
public final class BallFeed {

    private BallFeed() {}

    public static class Ball {
        public BallEvent e;
        public String label;          // যেমন "4.3"
        public int scoreR, scoreW;    // এই বলের পরে দলের স্কোর
        public int batRuns;           // ব্যাট থেকে আসা রান
        public String batter = "", bowler = "";
        public int batterRuns, batterBalls;   // এই বলের পরে ব্যাটারের মোট
        public String outName = "", dismissal = "";
        public int wicketNo;          // কততম উইকেট (০ = উইকেট নয়)
    }

    public static class Over {
        public int number;            // ১ থেকে শুরু
        public final List<Ball> balls = new ArrayList<>();
        public String bowler = "";
        public int runs, wkts, legal;
        public int endR, endW;
        public String bowlerFigures = "";   // ওভার শেষে বোলারের মোট: 2-0-14-1
        public boolean maiden;
        public final List<String> batters = new ArrayList<>();
        public boolean complete() { return legal >= 6; }
    }

    public static class Innings {
        public String team = "";
        public final List<Over> overs = new ArrayList<>();
        public int runs, wkts, legal, fours, sixes, extras, dots;
        public String oversText() { return (legal / 6) + "." + (legal % 6); }
        public double runRate() { return legal > 0 ? runs * 6.0 / legal : 0; }
        public boolean isEmpty() { return overs.isEmpty(); }
    }

    private static final Pattern FOW = Pattern.compile("\\((.*),\\s*[^,]*\\)\\s*$");

    private static String clean(String raw) {
        if (raw == null) return "";
        String n = raw.split("\n", 2)[0].replace("*", "").trim();
        if (n.contains("(")) n = n.substring(0, n.indexOf("(")).trim();
        return n;
    }

    private static int penalty(BallEvent e) {
        try { return e.getPenalty(); } catch (Exception x) { return 1; }
    }

    public static Innings build(String team, List<BallEvent> events, List<String> fow, List<String[]> batting) {
        Innings inn = new Innings();
        inn.team = team == null ? "" : team;
        if (events == null || events.isEmpty()) return inn;

        // উইকেট নং → আউট হওয়া ব্যাটার (Fall of Wickets থেকে)
        List<String> outNames = new ArrayList<>();
        if (fow != null) {
            for (String f : fow) {
                Matcher m = FOW.matcher(f == null ? "" : f);
                outNames.add(m.find() ? clean(m.group(1)) : "");
            }
        }
        // ব্যাটার → আউটের ধরন (স্কোরকার্ডের নামের নিচের লাইন)
        Map<String, String> dism = new HashMap<>();
        if (batting != null) {
            for (String[] r : batting) {
                if (r == null || r.length == 0 || r[0] == null) continue;
                String[] parts = r[0].split("\n", 2);
                if (parts.length > 1) dism.put(clean(parts[0]).toLowerCase(Locale.ROOT), parts[1].trim());
            }
        }

        Map<String, int[]> bat = new HashMap<>();    // runs, balls
        Map<String, int[]> bowl = new HashMap<>();   // legal balls, runs, wkts, maidens
        Over cur = null;
        int legalInOver = 0;
        for (BallEvent e : events) {
            if (e == null) continue;
            if (cur == null) {
                cur = new Over();
                cur.number = inn.overs.size() + 1;
                inn.overs.add(cur);
                legalInOver = 0;
            }
            Ball b = new Ball();
            b.e = e;
            b.label = (cur.number - 1) + "." + Math.min(6, legalInOver + 1);
            b.batter = e.batsmanName == null ? "" : clean(e.batsmanName);
            b.bowler = e.bowlerName == null ? "" : clean(e.bowlerName);
            if (cur.bowler.isEmpty()) cur.bowler = b.bowler;
            if (!b.batter.isEmpty() && !cur.batters.contains(b.batter)) cur.batters.add(b.batter);

            String et = e.extraType == null ? "" : e.extraType;
            boolean wd = e.isExtra && "WD".equals(et), nb = e.isExtra && "NB".equals(et);
            boolean bye = e.isExtra && ("BYE".equals(et) || "LB".equals(et));
            b.batRuns = e.batRuns();

            inn.runs += e.runs;
            cur.runs += e.runs;
            if (e.isExtra) inn.extras += e.runs - b.batRuns;
            if (!e.isExtra && e.runs == 0 && e.isLegalBall) inn.dots++;
            if (b.batRuns == 4) inn.fours++;
            if (b.batRuns == 6) inn.sixes++;

            // ব্যাটার
            if (!b.batter.isEmpty()) {
                int[] s = bat.get(b.batter);
                if (s == null) { s = new int[2]; bat.put(b.batter, s); }
                s[0] += b.batRuns;
                if (!wd) s[1]++;
                b.batterRuns = s[0];
                b.batterBalls = s[1];
            }
            // বোলার
            if (!b.bowler.isEmpty()) {
                int[] s = bowl.get(b.bowler);
                if (s == null) { s = new int[4]; bowl.put(b.bowler, s); }
                if (e.isLegalBall) s[0]++;
                s[1] += MatchData.bowlerConceded(e);
                if (e.isWicket && e.creditBowlerForWicket) s[2]++;
            }

            if (e.isWicket) {
                inn.wkts++;
                cur.wkts++;
                b.wicketNo = inn.wkts;
                String out = inn.wkts - 1 < outNames.size() ? outNames.get(inn.wkts - 1) : "";
                if (out.isEmpty()) out = e.isStrikerOut ? b.batter : "";
                b.outName = out;
                String d = dism.get(out.toLowerCase(Locale.ROOT));
                b.dismissal = d == null ? "" : d;
            }
            b.scoreR = inn.runs;
            b.scoreW = inn.wkts;
            cur.balls.add(b);

            if (e.isLegalBall) { legalInOver++; cur.legal++; inn.legal++; }
            if (legalInOver >= 6) {
                finishOver(cur, inn, bowl);
                cur = null;
            }
        }
        if (cur != null) finishOver(cur, inn, bowl);
        return inn;
    }

    private static void finishOver(Over o, Innings inn, Map<String, int[]> bowl) {
        o.endR = inn.runs;
        o.endW = inn.wkts;
        int conceded = 0;
        for (Ball b : o.balls) conceded += MatchData.bowlerConceded(b.e);
        o.maiden = o.complete() && conceded == 0;
        int[] s = bowl.get(o.bowler);
        if (s != null) {
            if (o.maiden) s[3]++;
            o.bowlerFigures = (s[0] / 6) + (s[0] % 6 > 0 ? "." + (s[0] % 6) : "") + "-" + s[3] + "-" + s[1] + "-" + s[2];
        }
    }

    // ── লেখা ─────────────────────────────────────────────────────────────
    /** বলের ছোট চিহ্ন: •, 1, 4, 6, W, wd, nb+4, 2lb … */
    public static String chip(BallEvent e) {
        String et = e.extraType == null ? "" : e.extraType;
        if (e.isWicket) {
            if (e.isExtra && "WD".equals(et)) return "W+wd";
            if (e.isExtra && "NB".equals(et)) return "W+nb";
            return e.runs > 0 ? "W+" + e.runs : "W";
        }
        if (e.isExtra) {
            int b = e.runs - penalty(e);
            switch (et) {
                case "WD": return b > 0 ? "wd+" + b : "wd";
                case "NB":
                    if (e.isNoBallByes()) return "nb+" + b + ("LB".equals(e.nbRunType) ? "lb" : "b");
                    return b > 0 ? "nb+" + b : "nb";
                case "BYE": return e.runs + "b";
                case "LB": return e.runs + "lb";
                default: return e.runs + "e";
            }
        }
        return String.valueOf(e.runs);   // ডট বলে "0"
    }

    /** মোটা শিরোনাম: FOUR, SIX, OUT, WIDE, 2 RUNS … */
    public static String headline(Ball b) {
        BallEvent e = b.e;
        String et = e.extraType == null ? "" : e.extraType;
        if (e.isWicket) return "OUT";
        if (b.batRuns == 6) return "SIX";
        if (b.batRuns == 4) return "FOUR";
        if (e.isExtra) {
            switch (et) {
                case "WD": return e.runs > penalty(e) ? "WIDE +" + (e.runs - penalty(e)) : "WIDE";
                case "NB":
                    if (e.isNoBallByes()) return "NO BALL +" + (e.runs - penalty(e)) + ("LB".equals(e.nbRunType) ? " LB" : " B");
                    return b.batRuns > 0 ? "NO BALL +" + b.batRuns : "NO BALL";
                case "BYE": return e.runs + (e.runs == 1 ? " BYE" : " BYES");
                case "LB": return e.runs + (e.runs == 1 ? " LEG BYE" : " LEG BYES");
                default: return e.runs + " EXTRA";
            }
        }
        if (e.runs == 0) return "DOT";
        return e.runs + (e.runs == 1 ? " RUN" : " RUNS");
    }

    /** পুরো বাক্য: "Rahim to Tamim, FOUR! Driven through the covers …" */
    public static String sentence(Ball b) {
        BallEvent e = b.e;
        String bw = b.bowler.isEmpty() ? "Bowler" : b.bowler;
        String bt = b.batter.isEmpty() ? "Batter" : b.batter;
        String et = e.extraType == null ? "" : e.extraType;
        String lead = bw + " to " + bt + ", ";
        if (e.isWicket) {
            String who = b.outName.isEmpty() ? bt : b.outName;
            StringBuilder sb = new StringBuilder(lead).append("OUT! ").append(who);
            if (!b.dismissal.isEmpty()) sb.append(" ").append(b.dismissal);
            sb.append(".");
            if (e.isExtra && "WD".equals(et)) sb.append(" Off a wide.");
            else if (e.isExtra && "NB".equals(et)) sb.append(" Off a no ball.");
            else if (e.runs > 0) sb.append(" ").append(e.runs).append(e.runs == 1 ? " run" : " runs").append(" completed.");
            return sb.toString();
        }
        if (e.isExtra) {
            int extra = e.runs - b.batRuns;
            switch (et) {
                case "WD": return lead + "wide" + (e.runs > penalty(e) ? ", and they run " + (e.runs - penalty(e)) + " more" : "") + ". " + e.runs + " extra" + (e.runs == 1 ? "" : "s") + " to the total.";
                case "NB":
                    if (e.isNoBallByes()) {
                        int r = e.runs - penalty(e);
                        return lead + "no ball, and " + r + ("LB".equals(e.nbRunType) ? (r == 1 ? " leg bye" : " leg byes") : (r == 1 ? " bye" : " byes")) + ".";
                    }
                    if (b.batRuns == 6) return lead + "no ball, and " + bt + " hits a SIX!";
                    if (b.batRuns == 4) return lead + "no ball, and " + bt + " hits a FOUR!";
                    if (b.batRuns > 0) return lead + "no ball, " + b.batRuns + " off the bat.";
                    return lead + "no ball. " + extra + " extra" + (extra == 1 ? "" : "s") + ".";
                case "BYE": return lead + e.runs + (e.runs == 1 ? " bye" : " byes") + ".";
                case "LB": return lead + e.runs + (e.runs == 1 ? " leg bye" : " leg byes") + ".";
                default: return lead + e.runs + " extras.";
            }
        }
        switch (e.runs) {
            case 0: return lead + "no run.";
            case 1: return lead + "1 run.";
            case 2: return lead + "2 runs.";
            case 3: return lead + "3 runs.";
            case 4: return lead + "FOUR! Boundary for " + bt + ".";
            case 6: return lead + "SIX! Maximum for " + bt + ".";
            default: return lead + e.runs + " runs.";
        }
    }
}
