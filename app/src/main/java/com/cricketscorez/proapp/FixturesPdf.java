package com.cricketscorez.proapp;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.text.TextPaint;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Fixtures PDF — টুর্নামেন্ট শিডিউলের মতো লেআউট:
 *  সবুজ শিরোনাম ব্যানার → "TOURNAMENT GROUPS & TEAMS" টেবিল → "FORMAT BREAKDOWN" →
 *  "STAGE 1: GROUP STAGE SCHEDULE" (তারিখ, সময়, ম্যাচ, গ্রুপ, দুই দল (A1 vs A4), অবস্থা) →
 *  "STAGE 2: KNOCKOUT STAGE SCHEDULE" (পর্যায়, তারিখ, সময়, ম্যাচ ID, দল / Group A 1st vs …, Winner → SF1)।
 *  প্রয়োজনে একাধিক পৃষ্ঠা।
 */
public final class FixturesPdf {

    private static final int W = 595, H = 842, M = 30;
    private static final int GREEN = Color.parseColor("#00A651");
    private static final int GREEN_LIGHT = Color.parseColor("#92D050");
    private static final int NAVY = Color.parseColor("#1F3864");
    private static final int NAVY_TEXT = Color.parseColor("#1F3B73");
    private static final int BORDER = Color.parseColor("#7F8C9A");
    private static final int ALT = Color.parseColor("#F5F8FC");

    private final Context ctx;
    private final PdfDocument doc = new PdfDocument();
    private PdfDocument.Page page;
    private Canvas c;
    private int pageNo = 0;
    private float y;
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean alignLeftAll = false;

    private FixturesPdf(Context ctx) {
        this.ctx = ctx;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(0.7f);
        stroke.setColor(BORDER);
    }

    /** null = কোনো ফিক্সচার নেই। */
    public static PdfDocument build(Context ctx) {
        try { return new FixturesPdf(ctx).make(); }
        catch (Exception e) { e.printStackTrace(); return null; }
    }

    // ── data ─────────────────────────────────────────────────────────────
    private JSONObject data, results;
    private List<String> teams;
    private final List<String> groupNames = new ArrayList<>();
    private final List<List<String>> groupTeams = new ArrayList<>();

    private String team(int idx) { return idx > 0 && idx < teams.size() ? teams.get(idx) : ""; }

    /** দলের কোড, যেমন A1 (গ্রুপের অক্ষর + ক্রম)। */
    private String code(String t) {
        for (int g = 0; g < groupTeams.size(); g++) {
            int i = groupTeams.get(g).indexOf(t);
            if (i >= 0) return letter(g) + (i + 1);
        }
        return "";
    }

    private String letter(int g) {
        String n = groupNames.get(g);
        String last = n.trim().isEmpty() ? "" : n.trim().substring(n.trim().length() - 1);
        return last.matches("[A-Za-z0-9]") ? last.toUpperCase(Locale.ROOT) : String.valueOf((char) ('A' + g));
    }

    private String groupOf(String a, String b) {
        for (int g = 0; g < groupTeams.size(); g++)
            if (groupTeams.get(g).contains(a) && groupTeams.get(g).contains(b)) return groupNames.get(g);
        return "";
    }

    private PdfDocument make() throws Exception {
        SharedPreferences tp0 = ctx.getSharedPreferences("TournamentData", Context.MODE_PRIVATE);
        String raw = tp0.getString("ALL_DATA", "");
        if (raw.isEmpty()) return null;
        data = new JSONObject(raw);
        results = new JSONObject(ctx.getSharedPreferences("TournamentResult", Context.MODE_PRIVATE).getString("RESULT_DATA", "{}"));
        teams = FixturesActivity.canonicalTeams(data);
        JSONArray dg = data.optJSONArray("DynamicGroups");
        if (dg != null) {
            for (int g = 0; g < dg.length(); g++) {
                JSONObject go = dg.optJSONObject(g);
                if (go == null) continue;
                groupNames.add(go.optString("name", "Group " + (char) ('A' + g)));
                List<String> l = new ArrayList<>();
                JSONArray ta = go.optJSONArray("teams");
                if (ta != null) for (int i = 0; i < ta.length(); i++) l.add(ta.optString(i));
                groupTeams.add(l);
            }
        }
        String name = tp0.getString("TOURNAMENT_NAME", "");
        if (name == null || name.isEmpty()) name = "Cricket Tournament";
        String overs = tp0.getString("TOTAL_OVERS", "");

        newPage();
        banner(name.toUpperCase(Locale.ROOT), subtitle(overs));

        // ── Groups & teams ──
        if (!groupTeams.isEmpty()) {
            section("TOURNAMENT GROUPS & TEAMS");
            for (int start = 0; start < groupTeams.size(); start += 4) {
                int n = Math.min(4, groupTeams.size() - start);
                float[] cw = new float[n];
                String[] hdr = new String[n];
                int maxRows = 0;
                for (int k = 0; k < n; k++) {
                    cw[k] = 1f;
                    hdr[k] = groupNames.get(start + k);
                    maxRows = Math.max(maxRows, groupTeams.get(start + k).size());
                }
                List<String[]> rows = new ArrayList<>();
                for (int r = 0; r < maxRows; r++) {
                    String[] row = new String[n];
                    for (int k = 0; k < n; k++) {
                        List<String> gt = groupTeams.get(start + k);
                        row[k] = r < gt.size() ? letter(start + k) + (r + 1) + ": " + gt.get(r) : "";
                    }
                    rows.add(row);
                }
                alignLeftAll = true;
                table(hdr, cw, rows, null, false, 8.5f);
                alignLeftAll = false;
                y += 8;
            }
        }

        // ── Format breakdown ──
        String[] keys = {"MatchesGroup", "MatchesQF", "MatchesSF", "MatchesFinal"};
        String[] stage = {"Group Stage", "Quarter-Finals", "Semi-Finals", "Final"};
        String[] prefix = {"GroupMatch_", "QFMatch_", "SFMatch_", "FinalMatch_"};
        List<String[]> fmt = new ArrayList<>();
        for (int k = 0; k < 4; k++) {
            JSONArray a = data.optJSONArray(keys[k]);
            if (a == null || a.length() == 0) continue;
            int played = 0;
            String first = "", last = "";
            for (int i = 0; i < a.length(); i++) {
                JSONObject mm = a.optJSONObject(i);
                if (mm != null && TourResults.playedBy(results.optJSONObject(prefix[k] + i), team(mm.optInt("team1_idx", 0)), team(mm.optInt("team2_idx", 0)))) played++;
                String d = cleanDate(a.optJSONObject(i));
                if (!d.isEmpty()) { if (first.isEmpty()) first = d; last = d; }
            }
            String window = first.isEmpty() ? "TBD" : (first.equals(last) ? first : first + " – " + last);
            fmt.add(new String[]{stage[k] + (overs.isEmpty() ? "" : " (" + overs + " Overs)"),
                    a.length() + (a.length() == 1 ? " match" : " matches"), played + " / " + a.length(), window});
        }
        if (!fmt.isEmpty()) {
            section("FORMAT BREAKDOWN");
            table(new String[]{"Stage & Format", "Matches", "Played", "Date Window"}, new float[]{2.2f, 1f, 0.9f, 2f}, fmt, null, false, 8.5f);
        }

        // ── Stage 1: group schedule ──
        JSONArray grp = data.optJSONArray("MatchesGroup");
        if (grp != null && grp.length() > 0) {
            section("STAGE 1: GROUP STAGE SCHEDULE" + (overs.isEmpty() ? "" : " (" + overs + " OVERS)"));
            List<String[]> rows = new ArrayList<>();
            List<int[]> styles = new ArrayList<>();
            String lastDate = null;
            boolean shade = false;
            int num = 0;
            for (int i = 0; i < grp.length(); i++) {
                JSONObject m = grp.optJSONObject(i);
                if (m == null) continue;
                String a = team(m.optInt("team1_idx", 0)), b = team(m.optInt("team2_idx", 0));
                if (a.isEmpty() && b.isEmpty()) continue;
                num++;
                String date = cleanDate(m);
                if (!date.equals(lastDate)) { shade = !shade; lastDate = date; }
                String ca = code(a), cb = code(b);
                String fixture = nz(a, "TBD") + " vs " + nz(b, "TBD") + (ca.isEmpty() || cb.isEmpty() ? "" : " (" + ca + " vs " + cb + ")");
                JSONObject r = results.optJSONObject("GroupMatch_" + i);
                boolean done = TourResults.playedBy(r, a, b);
                String status = done ? resultLine(r) : "Upcoming";
                rows.add(new String[]{date.isEmpty() ? "TBD" : date, nz(m.optString("time", ""), "—"),
                        String.format(Locale.US, "Match %02d", num), groupOf(a, b), fixture, status});
                styles.add(new int[]{shade ? ALT : Color.WHITE, done ? 1 : 0});
            }
            table(new String[]{"Date", "Time Slot", "Match", "Group", "Fixture (Teams)", "Status / Result"},
                    new float[]{1.25f, 1.05f, 0.8f, 0.8f, 2.6f, 1.6f}, rows, styles, true, 8f);
        }

        // ── Stage 2: knockouts ──
        List<String[]> ko = new ArrayList<>();
        List<int[]> koStyle = new ArrayList<>();
        String[] koStage = {"Quarter-Final", "Semi-Final", "Grand Final"};
        String[] koId = {"QF", "SF", "FINAL"};
        int[] koColor = {Color.parseColor("#C5D9F1"), Color.parseColor("#E4DFEC"), NAVY};
        List<String> firstKoLabels = firstStageLabels();
        boolean firstKoDone = false;
        for (int k = 1; k < 4; k++) {
            JSONArray a = data.optJSONArray(keys[k]);
            if (a == null || a.length() == 0) continue;
            boolean isFirstKo = !firstKoDone;
            firstKoDone = true;
            for (int i = 0; i < a.length(); i++) {
                JSONObject m = a.optJSONObject(i);
                if (m == null) continue;
                String t1 = team(m.optInt("team1_idx", 0)), t2 = team(m.optInt("team2_idx", 0));
                String label1, label2;
                if (isFirstKo && 2 * i + 1 < firstKoLabels.size()) {
                    label1 = firstKoLabels.get(2 * i); label2 = firstKoLabels.get(2 * i + 1);
                } else {
                    String prev = previousId(k, keys);
                    label1 = prev == null ? "TBD" : "Winner " + prev + (2 * i + 1);
                    label2 = prev == null ? "TBD" : "Winner " + prev + (2 * i + 2);
                }
                String fixture = nz(t1, label1) + " vs " + nz(t2, label2);
                String id = k == 3 ? (a.length() > 1 ? "FINAL " + (i + 1) : "FINAL") : koId[k - 1] + " " + (i + 1);
                String st = k == 3 ? koStage[2] : koStage[k - 1] + " " + (i + 1);
                JSONObject r = results.optJSONObject(prefix[k] + i);
                String details;
                boolean koDone = TourResults.playedBy(r, t1, t2);
                if (koDone) details = resultLine(r);
                else if (k == 3) details = "CHAMPION";
                else details = "Winner → " + nextId(k, keys, i);
                String ov = overs.isEmpty() ? "" : " (" + overs + "-O)";
                ko.add(new String[]{st + ov, nz(cleanDate(m), "TBD"), nz(m.optString("time", ""), "—"), id, fixture, details});
                koStyle.add(new int[]{koColor[k - 1], koDone ? 1 : 0, k == 3 ? 1 : 0});
            }
        }
        if (!ko.isEmpty()) {
            section("STAGE 2: KNOCKOUT STAGE SCHEDULE" + (overs.isEmpty() ? "" : " (" + overs + " OVERS)"));
            table(new String[]{"Stage & Overs", "Date / Day", "Time Slot", "Match ID", "Fixture", "Details"},
                    new float[]{1.35f, 1.2f, 1.05f, 0.85f, 2.0f, 1.45f}, ko, koStyle, true, 8f);
            y += 6;
            note("Note: In the Knockout Stage, “1st” and “2nd” refer to the final standings positions within the respective group (Point Table: points → wins → NRR).");
        }

        finishPage();
        return doc;
    }

    private String subtitle(String overs) {
        int nTeams = Math.max(0, teams.size() - 1);
        StringBuilder sb = new StringBuilder();
        sb.append(nTeams).append(" TEAMS");
        if (!groupTeams.isEmpty()) sb.append(" | ").append(groupTeams.size()).append(groupTeams.size() == 1 ? " GROUP" : " GROUPS");
        if (!overs.isEmpty()) sb.append(" | ").append(overs).append("-OVER MATCHES");
        sb.append(" | FIXTURES & SCHEDULE");
        return sb.toString();
    }

    private static String nz(String s, String d) { return s == null || s.trim().isEmpty() ? d : s.trim(); }

    private static String cleanDate(JSONObject m) {
        if (m == null) return "";
        String d = m.optString("date", "").trim();
        return d.equalsIgnoreCase("TBD") || d.equalsIgnoreCase("TBC") ? "" : d;
    }

    private static String resultLine(JSONObject r) {
        String txt = r.optString("txt", "").trim();
        if (txt.endsWith("!")) txt = txt.substring(0, txt.length() - 1);
        if (!txt.isEmpty()) return txt;
        return nz(r.optString("s1", ""), "-") + " / " + nz(r.optString("s2", ""), "-");
    }

    private String previousId(int k, String[] keys) {
        for (int p = k - 1; p >= 1; p--) {
            JSONArray a = data.optJSONArray(keys[p]);
            if (a != null && a.length() > 0) return p == 1 ? "QF" : "SF";
        }
        return null;
    }

    private String nextId(int k, String[] keys, int i) {
        for (int n = k + 1; n < 4; n++) {
            JSONArray a = data.optJSONArray(keys[n]);
            if (a != null && a.length() > 0) {
                if (n == 3) return a.length() > 1 ? "Final " + (i / 2 + 1) : "Final";
                return "SF" + (i / 2 + 1);
            }
        }
        return "Next round";
    }

    /** প্রথম নকআউট পর্যায়ের জায়গাগুলো — KnockoutEngine-এর নিয়মে (A1 v B2, B1 v A2 …)। */
    private List<String> firstStageLabels() {
        List<String> l = new ArrayList<>();
        int g = groupTeams.size();
        if (g == 0) return l;
        if (g == 1) {
            int n = groupTeams.get(0).size();
            int slots = 0;
            for (String k : new String[]{"MatchesQF", "MatchesSF", "MatchesFinal"}) {
                JSONArray a = data.optJSONArray(k);
                if (a != null && a.length() > 0) { slots = a.length() * 2; break; }
            }
            int top = Math.min(slots, n);
            for (int i = 0; i < top / 2; i++) { l.add(ord(i + 1)); l.add(ord(top - i)); }
            return l;
        }
        for (int i = 0; i + 1 < g; i += 2) {
            String a = groupNames.get(i), b = groupNames.get(i + 1);
            l.add(a + " 1st"); l.add(b + " 2nd");
            l.add(b + " 1st"); l.add(a + " 2nd");
        }
        if (g % 2 == 1) { String L = groupNames.get(g - 1); l.add(L + " 1st"); l.add(L + " 2nd"); }
        return l;
    }

    private static String ord(int n) {
        String s = (n % 100 >= 11 && n % 100 <= 13) ? "th" : n % 10 == 1 ? "st" : n % 10 == 2 ? "nd" : n % 10 == 3 ? "rd" : "th";
        return n + s + " place";
    }

    // ── drawing ──────────────────────────────────────────────────────────
    private void newPage() {
        pageNo++;
        page = doc.startPage(new PdfDocument.PageInfo.Builder(W, H, pageNo).create());
        c = page.getCanvas();
        y = M;
    }

    private void finishPage() {
        tp.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.ITALIC));
        tp.setTextSize(7.5f);
        tp.setColor(Color.parseColor("#90A4AE"));
        tp.setTextAlign(Paint.Align.CENTER);
        c.drawText("Generated by Cricket ScoreZ Pro  ·  Page " + pageNo, W / 2f, H - 14, tp);
        tp.setTextAlign(Paint.Align.LEFT);
        doc.finishPage(page);
    }

    private void ensure(float h) {
        if (y + h > H - M - 10) { finishPage(); newPage(); }
    }

    private void banner(String title, String sub) {
        float h = 62;
        fill.setColor(GREEN);
        c.drawRect(M, y, W - M, y + h, fill);
        tp.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        tp.setColor(NAVY_TEXT);
        tp.setTextAlign(Paint.Align.CENTER);
        float size = 20;
        tp.setTextSize(size);
        while (tp.measureText(title) > W - 2 * M - 20 && size > 11) { size -= 1; tp.setTextSize(size); }
        c.drawText(title, W / 2f, y + 30, tp);
        tp.setColor(Color.WHITE);
        tp.setTextSize(9.5f);
        c.drawText(sub, W / 2f, y + 49, tp);
        tp.setTextAlign(Paint.Align.LEFT);
        y += h + 18;
    }

    private void section(String title) {
        ensure(60);
        y += 6;
        float h = 20;
        fill.setColor(GREEN_LIGHT);
        c.drawRect(M, y, W - M - 90, y + h, fill);
        tp.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        tp.setTextSize(11);
        tp.setColor(NAVY_TEXT);
        c.drawText(title, M + 6, y + 14, tp);
        y += h + 8;
    }

    private void note(String text) {
        tp.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.ITALIC));
        tp.setTextSize(8);
        tp.setColor(Color.parseColor("#334155"));
        List<String> lines = wrap(text, W - 2 * M);
        ensure(lines.size() * 11 + 4);
        for (String l : lines) { c.drawText(l, M, y + 9, tp); y += 11; }
    }

    private List<String> wrap(String text, float width) {
        List<String> out = new ArrayList<>();
        for (String para : (text == null ? "" : text).split("\n")) {
            String[] words = para.split(" ");
            StringBuilder line = new StringBuilder();
            for (String w : words) {
                String t = line.length() == 0 ? w : line + " " + w;
                if (tp.measureText(t) <= width) { line.setLength(0); line.append(t); }
                else {
                    if (line.length() > 0) out.add(line.toString());
                    String word = w;
                    while (tp.measureText(word) > width && word.length() > 1) {
                        int cut = word.length() - 1;
                        while (cut > 1 && tp.measureText(word.substring(0, cut)) > width) cut--;
                        out.add(word.substring(0, cut));
                        word = word.substring(cut);
                    }
                    line.setLength(0); line.append(word);
                }
            }
            out.add(line.toString());
        }
        return out;
    }

    /**
     * টেবিল। style[i] = {পটভূমি, ফলাফল আছে?(সবুজ লেখা শেষ কলামে), পুরো সারি গাঢ়?}
     * firstColShaded: প্রথম কলামে সারির রং (তারিখ/পর্যায়), বাকিগুলো সাদা।
     */
    private void table(String[] hdr, float[] weights, List<String[]> rows, List<int[]> style, boolean firstColShaded, float fontSize) {
        float total = 0;
        for (float w : weights) total += w;
        float tw = W - 2 * M;
        float[] cw = new float[weights.length];
        for (int i = 0; i < weights.length; i++) cw[i] = tw * weights[i] / total;
        float pad = 4, lh = fontSize + 3;

        // header
        drawHeader(hdr, cw, fontSize);

        for (int r = 0; r < rows.size(); r++) {
            String[] row = rows.get(r);
            int[] st = style == null || r >= style.size() ? null : style.get(r);
            boolean dark = st != null && st.length > 2 && st[2] == 1;
            tp.setTextSize(fontSize);
            tp.setTypeface(Typeface.create(Typeface.SERIF, dark ? Typeface.BOLD : Typeface.NORMAL));
            List<List<String>> cells = new ArrayList<>();
            int maxLines = 1;
            for (int i = 0; i < cw.length; i++) {
                List<String> l = wrap(i < row.length ? row[i] : "", cw[i] - 2 * pad);
                cells.add(l);
                maxLines = Math.max(maxLines, l.size());
            }
            float rh = maxLines * lh + 2 * pad;
            if (y + rh > H - M - 10) { finishPage(); newPage(); drawHeader(hdr, cw, fontSize); }

            float x = M;
            for (int i = 0; i < cw.length; i++) {
                int bg = Color.WHITE;
                if (st != null) {
                    if (dark) bg = st[0];
                    else if (!firstColShaded || i == 0) bg = st[0];
                } else if (r % 2 == 1) bg = ALT;
                fill.setColor(bg);
                c.drawRect(x, y, x + cw[i], y + rh, fill);
                c.drawRect(x, y, x + cw[i], y + rh, stroke);

                boolean resultCol = st != null && st.length > 1 && st[1] == 1 && i == cw.length - 1;
                tp.setColor(dark ? Color.WHITE : resultCol ? Color.parseColor("#15803D") : Color.parseColor("#111827"));
                tp.setTypeface(Typeface.create(Typeface.SERIF, (dark || resultCol || (firstColShaded && i == 0 && st != null && st[0] != Color.WHITE && st[0] != ALT)) ? Typeface.BOLD : Typeface.NORMAL));
                List<String> l = cells.get(i);
                float ty = y + pad + fontSize + (rh - 2 * pad - l.size() * lh) / 2f;
                boolean center = !alignLeftAll && (i != 0 || firstColShaded);
                for (String line : l) {
                    if (center) {
                        tp.setTextAlign(Paint.Align.CENTER);
                        c.drawText(line, x + cw[i] / 2f, ty, tp);
                    } else {
                        tp.setTextAlign(Paint.Align.LEFT);
                        c.drawText(line, x + pad, ty, tp);
                    }
                    ty += lh;
                }
                tp.setTextAlign(Paint.Align.LEFT);
                x += cw[i];
            }
            y += rh;
        }
        y += 6;
    }

    private void drawHeader(String[] hdr, float[] cw, float fontSize) {
        tp.setTextSize(fontSize + 0.5f);
        tp.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        float pad = 4, lh = fontSize + 3.5f;
        int maxLines = 1;
        List<List<String>> cells = new ArrayList<>();
        for (int i = 0; i < cw.length; i++) {
            List<String> l = wrap(hdr[i], cw[i] - 2 * pad);
            cells.add(l);
            maxLines = Math.max(maxLines, l.size());
        }
        float rh = maxLines * lh + 2 * pad + 2;
        ensure(rh + 20);
        float x = M;
        for (int i = 0; i < cw.length; i++) {
            fill.setColor(NAVY);
            c.drawRect(x, y, x + cw[i], y + rh, fill);
            c.drawRect(x, y, x + cw[i], y + rh, stroke);
            tp.setColor(Color.WHITE);
            tp.setTextAlign(Paint.Align.CENTER);
            List<String> l = cells.get(i);
            float ty = y + pad + fontSize + 1 + (rh - 2 * pad - l.size() * lh) / 2f;
            for (String line : l) { c.drawText(line, x + cw[i] / 2f, ty, tp); ty += lh; }
            tp.setTextAlign(Paint.Align.LEFT);
            x += cw[i];
        }
        y += rh;
    }
}
