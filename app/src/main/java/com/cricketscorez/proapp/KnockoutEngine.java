package com.cricketscorez.proapp;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * KnockoutEngine — Tournament knockout অটোমেশন (Results স্ক্রিন ও ম্যাচ শেষে দুই জায়গা থেকেই চলে)।
 * খালি (TBD) স্লট পূরণ করে; আগে থেকে বসানো দল (bye) মুছে না।
 */
public final class KnockoutEngine {
    private KnockoutEngine() {}

    /** অ্যাপে খেলা টুর্নামেন্ট ম্যাচ শেষে ডাকা হয়। */
    public static void runFromSavedResults(Context ctx) {
        try {
            SharedPreferences rp = ctx.getSharedPreferences("TournamentResult", Context.MODE_PRIVATE);
            run(ctx, new JSONObject(rp.getString("RESULT_DATA", "{}")));
        } catch (Exception ignored) {}
    }

    private static int getRuns(String scoreStr) {
        try { return Integer.parseInt(scoreStr.split("/")[0].replaceAll("[^0-9]", "")); }
        catch (Exception e) { return 0; }
    }

    static class Stat implements Comparable<Stat> {
        String name; int pts = 0; int diff = 0;
        Stat(String n) { name = n; }
        @Override public int compareTo(Stat o) { return o.pts != this.pts ? o.pts - this.pts : o.diff - this.diff; }
    }

    public static void run(Context ctx, JSONObject resultData) throws Exception {
        SharedPreferences tournamentPrefs = ctx.getSharedPreferences("TournamentData", Context.MODE_PRIVATE);
        String data = tournamentPrefs.getString("ALL_DATA", "");
        if (data.isEmpty()) return;
        JSONObject mainObj = new JSONObject(data);
        List<String> allTeams = FixturesActivity.canonicalTeams(mainObj);

        JSONArray qf = mainObj.optJSONArray("MatchesQF");
        JSONArray sf = mainObj.optJSONArray("MatchesSF");
        JSONArray fin = mainObj.optJSONArray("MatchesFinal");

        // ── 1) Group stage → প্রথম knockout পর্যায় ─────────────────────
        JSONArray groupMatches = mainObj.optJSONArray("MatchesGroup");
        JSONArray groups = mainObj.optJSONArray("DynamicGroups");
        if (groupMatches != null && groupMatches.length() > 0 && groups != null && groups.length() > 0) {
            boolean allDone = true;
            for (int i = 0; i < groupMatches.length(); i++) if (!played(resultData.optJSONObject("GroupMatch_" + i))) { allDone = false; break; }

            JSONArray target = (qf != null && qf.length() > 0) ? qf : (sf != null && sf.length() > 0) ? sf : fin;
            if (allDone && target != null && target.length() > 0 && isAllEmpty(target)) {
                List<List<String>> ranked = new ArrayList<>();
                for (int g = 0; g < groups.length(); g++) {
                    JSONArray teamsArr = groups.getJSONObject(g).optJSONArray("teams");
                    List<Stat> st = new ArrayList<>();
                    if (teamsArr != null) for (int t = 0; t < teamsArr.length(); t++) st.add(new Stat(teamsArr.getString(t)));
                    for (int i = 0; i < groupMatches.length(); i++) {
                        JSONObject r = resultData.optJSONObject("GroupMatch_" + i);
                        if (!played(r)) continue;
                        String n1 = teamAt(allTeams, groupMatches.getJSONObject(i).optInt("team1_idx", 0));
                        String n2 = teamAt(allTeams, groupMatches.getJSONObject(i).optInt("team2_idx", 0));
                        int s1 = getRuns(r.optString("s1", "0")), s2 = getRuns(r.optString("s2", "0"));
                        String w = winnerFromText(r.optString("txt", ""), n1, n2, s1, s2);
                        for (Stat ts : st) {
                            if (ts.name.equals(n1)) { ts.diff += s1 - s2; if (w == null) ts.pts += 1; else if (w.equals(n1)) ts.pts += 2; }
                            if (ts.name.equals(n2)) { ts.diff += s2 - s1; if (w == null) ts.pts += 1; else if (w.equals(n2)) ts.pts += 2; }
                        }
                    }
                    Collections.sort(st);
                    List<String> names = new ArrayList<>();
                    for (Stat ts : st) names.add(ts.name);
                    ranked.add(names);
                }

                int slots = target.length() * 2;
                List<String[]> pairs = new ArrayList<>();
                if (ranked.size() == 1) {
                    // এক গ্রুপ: শীর্ষ N → 1vN, 2v(N-1) ...
                    List<String> top = ranked.get(0).subList(0, Math.min(slots, ranked.get(0).size()));
                    for (int i = 0; i < top.size() / 2; i++) pairs.add(new String[]{top.get(i), top.get(top.size() - 1 - i)});
                } else {
                    // একাধিক গ্রুপ: পাশাপাশি গ্রুপ জোড়া — A1 v B2, B1 v A2
                    for (int g = 0; g + 1 < ranked.size(); g += 2) {
                        List<String> A = ranked.get(g), B = ranked.get(g + 1);
                        if (A.size() > 0 && B.size() > 1) pairs.add(new String[]{A.get(0), B.get(1)});
                        if (B.size() > 0 && A.size() > 1) pairs.add(new String[]{B.get(0), A.get(1)});
                    }
                    if (ranked.size() % 2 == 1) {   // বিজোড় গ্রুপ: শেষ গ্রুপের শীর্ষ ২
                        List<String> L = ranked.get(ranked.size() - 1);
                        if (L.size() > 1) pairs.add(new String[]{L.get(0), L.get(1)});
                    }
                }
                for (int i = 0; i < pairs.size() && i < target.length(); i++) {
                    JSONObject m = target.getJSONObject(i);
                    m.put("team1_idx", Math.max(0, allTeams.indexOf(pairs.get(i)[0])));
                    m.put("team2_idx", Math.max(0, allTeams.indexOf(pairs.get(i)[1])));
                }
            }
        }

        // ── 2) QF বিজয়ী → SF-এর খালি স্লট;  SF বিজয়ী → Final ─────────────
        if (qf != null && sf != null) advanceWinners(allTeams, qf, "QFMatch_", sf, resultData);
        if (sf != null && fin != null) advanceWinners(allTeams, sf, "SFMatch_", fin, resultData);

        FixturesActivity.reindexMatches(mainObj, allTeams, null, null);
        tournamentPrefs.edit().putString("ALL_DATA", mainObj.toString()).apply();
    }

    private static String teamAt(List<String> allTeams, int idx) { return (idx > 0 && idx < allTeams.size()) ? allTeams.get(idx) : ""; }

    private static boolean isAllEmpty(JSONArray arr) {
        for (int i = 0; i < arr.length(); i++) {
            JSONObject m = arr.optJSONObject(i);
            if (m != null && (m.optInt("team1_idx", 0) > 0 || m.optInt("team2_idx", 0) > 0)) return false;
        }
        return true;
    }

    /** ম্যাচের ফলাফল আছে কিনা (শুধু Man of the Match থাকলে খেলা হয়নি ধরা হয়)। */
    static boolean played(JSONObject r) {
        return r != null && (!r.optString("s1", "").trim().isEmpty()
                || !r.optString("s2", "").trim().isEmpty() || !r.optString("txt", "").trim().isEmpty());
    }

    /** ফলাফলের লেখা থেকে বিজয়ী; tie হলে null। */
    private static String winnerFromText(String txt, String n1, String n2, int s1, int s2) {
        if (txt != null && txt.contains(" won ")) return txt.substring(0, txt.indexOf(" won ")).trim();
        if (txt != null && txt.toLowerCase().contains("tie")) return null;
        if (s1 == s2) return null;
        return s1 > s2 ? n1 : n2;
    }

    private static void advanceWinners(List<String> allTeams, JSONArray from, String prefix, JSONArray to, JSONObject results) throws Exception {
        for (int i = 0; i < from.length(); i++) {
            JSONObject r = results.optJSONObject(prefix + i);
            if (!played(r)) continue;
            JSONObject m = from.getJSONObject(i);
            String n1 = teamAt(allTeams, m.optInt("team1_idx", 0)), n2 = teamAt(allTeams, m.optInt("team2_idx", 0));
            String w = winnerFromText(r.optString("txt", ""), n1, n2,
                    getRuns(r.optString("s1", "0")), getRuns(r.optString("s2", "0")));
            if (w == null || w.isEmpty()) continue;
            int wi = allTeams.indexOf(w);
            if (wi <= 0) continue;
            boolean already = false;
            for (int k = 0; k < to.length(); k++) {
                JSONObject t = to.getJSONObject(k);
                if (t.optInt("team1_idx", 0) == wi || t.optInt("team2_idx", 0) == wi) { already = true; break; }
            }
            if (already) continue;
            // প্রথম খালি স্লট (match0.team1, match0.team2, match1.team1 ...)
            outer:
            for (int k = 0; k < to.length(); k++) {
                JSONObject t = to.getJSONObject(k);
                for (String side : new String[]{"team1_idx", "team2_idx"}) {
                    if (t.optInt(side, 0) == 0) { t.put(side, wi); break outer; }
                }
            }
        }
    }

}
