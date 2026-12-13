package com.cricketscorez.proapp;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Man of the Match — অটো (পারফরম্যান্স পয়েন্ট দিয়ে) বা ম্যানুয়াল (নিজে বেছে নেওয়া)।
 *
 * পয়েন্ট (MVP) হিসাব — Player Ranking-এর "Top MVP"-ও একই সূত্র ব্যবহার করে:
 *   ব্যাটিং : প্রতি রান ১, প্রতি চার +১, প্রতি ছয় +২, ৩০+ রানে +৪, ৫০+ রানে +৮, ১০০+ রানে +১৬,
 *            ১০+ বলে স্ট্রাইক রেট ১৫০+ হলে +৪
 *   বোলিং  : প্রতি উইকেট ২৫, প্রতি মেডেন ৮, ৩ উইকেটে +৪, ৫ উইকেটে +৮,
 *            ২+ ওভারে ইকোনমি ৬-এর নিচে +২, ৫-এর নিচে +৪
 *   অটো পছন্দে জয়ী দলের খেলোয়াড় সমান পয়েন্টে এগিয়ে থাকে এবং +১০ বোনাস পায়।
 *
 * সংরক্ষণ: SharedPreferences "ManOfMatch" → key = ম্যাচের matchId।
 * টুর্নামেন্ট ম্যাচ হলে নামটা TournamentResult → RESULT_DATA[tournamentMatchId].mom-এও লেখা হয়।
 */
public final class ManOfMatch {

    private ManOfMatch() {}

    public static final String PREF = "ManOfMatch";

    public static class Perf implements Comparable<Perf> {
        public String name, team = "";
        public int runs, balls, fours, sixes, wkts, maidens, runsConceded, ballsBowled;
        public boolean batted, bowled;
        public int points;
        public boolean manual;

        public String line() {
            StringBuilder sb = new StringBuilder();
            if (batted) sb.append(runs).append(" (").append(balls).append(")");
            if (bowled && (ballsBowled > 0 || wkts > 0)) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(wkts).append("/").append(runsConceded)
                  .append(" (").append(ballsBowled / 6).append(".").append(ballsBowled % 6).append(")");
            }
            return sb.toString();
        }

        @Override public int compareTo(Perf o) {
            if (o.points != points) return o.points - points;
            return name.compareToIgnoreCase(o.name);
        }
    }

    // ── পয়েন্টের সূত্র ────────────────────────────────────────────────────
    public static int battingPoints(int runs, int balls, int fours, int sixes) {
        int p = runs + fours + sixes * 2;
        if (runs >= 100) p += 16 + 8 + 4;
        else if (runs >= 50) p += 8 + 4;
        else if (runs >= 30) p += 4;
        if (balls >= 10 && runs * 100.0 / balls >= 150) p += 4;
        return p;
    }

    public static int bowlingPoints(int wkts, int maidens, int runsConceded, int ballsBowled) {
        int p = wkts * 25 + maidens * 8;
        if (wkts >= 5) p += 8 + 4;
        else if (wkts >= 3) p += 4;
        if (ballsBowled >= 12) {
            double eco = runsConceded * 6.0 / ballsBowled;
            if (eco < 5) p += 4; else if (eco < 6) p += 2;
        }
        return p;
    }

    // ── নাম পরিষ্কার ─────────────────────────────────────────────────────
    public static String cleanName(String raw) {
        if (raw == null) return "";
        String n = raw.split("\n", 2)[0].replace("*", "").trim();
        if (n.contains("(")) n = n.substring(0, n.indexOf("(")).trim();
        return n;
    }

    private static int num(String[] a, int i) {
        try { return Integer.parseInt(a[i].trim()); } catch (Exception e) { return 0; }
    }

    private static int oversToBalls(String s) {
        try {
            String[] p = s.trim().split("\\.");
            int o = Integer.parseInt(p[0]);
            int b = p.length > 1 && !p[1].isEmpty() ? Integer.parseInt(p[1].substring(0, 1)) : 0;
            return o * 6 + Math.min(b, 5);
        } catch (Exception e) { return 0; }
    }

    private static Perf perf(Map<String, Perf> map, String rawName, String team) {
        String name = cleanName(rawName);
        if (name.isEmpty() || name.equalsIgnoreCase("Striker") || name.equalsIgnoreCase("Non-Striker")
                || name.equalsIgnoreCase("Bowler")) return null;
        String key = name.toLowerCase(Locale.ROOT);
        Perf p = map.get(key);
        if (p == null) { p = new Perf(); p.name = name; p.team = team == null ? "" : team; map.put(key, p); }
        return p;
    }

    private static void addBat(Map<String, Perf> map, List<String[]> rows, String team) {
        if (rows == null) return;
        for (String[] r : rows) {
            if (r == null || r.length < 5) continue;
            Perf p = perf(map, r[0], team);
            if (p == null) continue;
            p.batted = true;
            p.runs += num(r, 1); p.balls += num(r, 2); p.fours += num(r, 3); p.sixes += num(r, 4);
        }
    }

    private static void addBowl(Map<String, Perf> map, List<String[]> rows, String team) {
        if (rows == null) return;
        for (String[] r : rows) {
            if (r == null || r.length < 5) continue;
            Perf p = perf(map, r[0], team);
            if (p == null) continue;
            p.bowled = true;
            p.ballsBowled += oversToBalls(r[1]); p.maidens += num(r, 2);
            p.runsConceded += num(r, 3); p.wkts += num(r, 4);
        }
    }

    /** ম্যাচের সব খেলোয়াড়ের পারফরম্যান্স, পয়েন্ট অনুযায়ী সাজানো (অটো পছন্দ = প্রথমজন)। */
    public static List<Perf> candidates(MatchData m) {
        Map<String, Perf> map = new LinkedHashMap<>();
        if (m == null) return new ArrayList<>();
        String bat1 = nz(m.teamBattingFirst, m.team1Name);
        String bat2 = nz(m.teamBattingSecond, m.team2Name);
        try {
            if (m.isSecondInnings) {
                addBat(map, m.batsmanHistoryInn1, bat1);
                addBowl(map, m.bowlerHistoryInn1, bat2);
                addBat(map, m.getAllBattingStats(), bat2);
                addBowl(map, m.getAllBowlingStats(), bat1);
            } else {
                addBat(map, m.getAllBattingStats(), bat1);
                addBowl(map, m.getAllBowlingStats(), bat2);
            }
        } catch (Exception ignored) {}

        String winner = winnerOf(m);
        List<Perf> list = new ArrayList<>(map.values());
        for (Perf p : list) {
            p.points = (p.batted ? battingPoints(p.runs, p.balls, p.fours, p.sixes) : 0)
                     + (p.bowled ? bowlingPoints(p.wkts, p.maidens, p.runsConceded, p.ballsBowled) : 0);
            if (winner != null && winner.equalsIgnoreCase(p.team)) p.points += 10;
        }
        Collections.sort(list);
        return list;
    }

    private static String nz(String a, String b) { return a != null && !a.isEmpty() ? a : (b == null ? "" : b); }

    static String winnerOf(MatchData m) {
        String s = m.matchStatus == null ? "" : m.matchStatus;
        int i = s.indexOf(" won");
        return i > 0 ? s.substring(0, i).trim() : null;
    }

    public static Perf auto(MatchData m) {
        List<Perf> l = candidates(m);
        if (l.isEmpty() || l.get(0).points <= 0) return null;
        return l.get(0);
    }

    // ── সংরক্ষণ ─────────────────────────────────────────────────────────
    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREF, Context.MODE_PRIVATE); }

    public static String key(MatchData m) {
        if (m.matchId != null && !m.matchId.isEmpty()) return m.matchId;
        return "x|" + m.tournamentMatchId + "|" + m.matchDate + "|" + m.team1Name + "|" + m.team2Name;
    }

    /** ম্যানুয়াল পছন্দ থাকলে সেটা, না থাকলে অটো। */
    public static Perf get(Context c, MatchData m) {
        if (m == null) return null;
        try {
            String js = prefs(c).getString(key(m), null);
            if (js != null) {
                JSONObject o = new JSONObject(js);
                String name = o.optString("name", "");
                if (!name.isEmpty()) {
                    for (Perf p : candidates(m)) {
                        if (p.name.equalsIgnoreCase(name)) { p.manual = true; return p; }
                    }
                    Perf p = new Perf(); p.name = name; p.team = o.optString("team", ""); p.manual = true;
                    return p;
                }
            }
        } catch (Exception ignored) {}
        return auto(m);
    }

    public static boolean isManual(Context c, MatchData m) {
        return m != null && prefs(c).contains(key(m));
    }

    public static void saveManual(Context c, MatchData m, String name, String team) {
        try {
            JSONObject o = new JSONObject();
            o.put("name", name.trim());
            o.put("team", team == null ? "" : team);
            prefs(c).edit().putString(key(m), o.toString()).apply();
        } catch (Exception ignored) {}
        mirrorToTournament(c, m, name.trim());
    }

    /** ম্যানুয়াল মুছে আবার অটো। */
    public static void useAuto(Context c, MatchData m) {
        prefs(c).edit().remove(key(m)).apply();
        Perf a = auto(m);
        mirrorToTournament(c, m, a == null ? "" : a.name);
    }

    private static void mirrorToTournament(Context c, MatchData m, String name) {
        if (m == null || !m.isTournamentMatch || m.tournamentMatchId == null || m.tournamentMatchId.isEmpty()) return;
        setTournamentMom(c, m.tournamentMatchId, name, isManual(c, m));
    }

    /** TournamentResult-এ সরাসরি (হাতে লেখা ফলাফলের ম্যাচের জন্যও)। */
    public static void setTournamentMom(Context c, String tournamentMatchId, String name, boolean manual) {
        try {
            SharedPreferences rp = c.getSharedPreferences("TournamentResult", Context.MODE_PRIVATE);
            JSONObject all = new JSONObject(rp.getString("RESULT_DATA", "{}"));
            JSONObject r = all.optJSONObject(tournamentMatchId);
            if (r == null) r = new JSONObject();
            if (name == null || name.isEmpty()) { r.remove("mom"); r.remove("mom_manual"); }
            else { r.put("mom", name); r.put("mom_manual", manual); }
            all.put(tournamentMatchId, r);
            rp.edit().putString("RESULT_DATA", all.toString()).apply();
        } catch (Exception ignored) {}
    }

    /**
     * টুর্নামেন্ট ম্যাচটা Match History থেকে (নতুনটা আগে)। t1/t2 দেওয়া থাকলে দুই দলের নাম
     * মিলতে হবে — যাতে আগের কোনো টুর্নামেন্টের একই নম্বরের ম্যাচ ভুল করে না আসে।
     */
    public static MatchData findTournamentMatch(Context c, String tournamentMatchId, String t1, String t2) {
        try { return findIn(DataManager.getAllMatches(c), tournamentMatchId, t1, t2); }
        catch (Exception e) { return null; }
    }

    public static MatchData findIn(List<MatchData> history, String tournamentMatchId, String t1, String t2) {
        try {
            for (MatchData m : history) {
                if (m == null || !m.isTournamentMatch || !tournamentMatchId.equals(m.tournamentMatchId)) continue;
                if (!usable(t1) || !usable(t2)) return m;
                String a = nz(m.team1Name, ""), b = nz(m.team2Name, "");
                if ((a.equalsIgnoreCase(t1) && b.equalsIgnoreCase(t2)) || (a.equalsIgnoreCase(t2) && b.equalsIgnoreCase(t1))) return m;
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static boolean usable(String t) { return t != null && !t.isEmpty() && !t.equalsIgnoreCase("TBD"); }
}
