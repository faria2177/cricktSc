package com.cricketscorez.proapp;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * Man of the Match — দেখানোর চিপ (row) এবং বেছে নেওয়ার ডায়ালগ।
 * Match History ও Tournament Result দুই জায়গাতেই ব্যবহার হয়।
 */
public final class MomDialog {

    private MomDialog() {}

    public static final int GOLD = Color.parseColor("#B45309");
    private static final int INK = Color.parseColor("#0F172A");
    private static final int MUTED = Color.parseColor("#64748B");

    private static int dp(Activity a, float v) { return Math.round(v * a.getResources().getDisplayMetrics().density); }

    private static GradientDrawable round(int color, float r, int strokeColor, Activity a) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(a, r));
        if (strokeColor != 0) d.setStroke(dp(a, 1), strokeColor);
        return d;
    }

    /**
     * কার্ডে বসানোর মতো Man of the Match সারি।
     * name খালি হলে "Add Man of the Match" দেখায়। পুরো সারিতে চাপলে onClick।
     */
    public static LinearLayout row(Activity a, String name, String sub, boolean manual, View.OnClickListener onClick) {
        boolean empty = name == null || name.trim().isEmpty();
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(round(Color.parseColor(empty ? "#F8FAFC" : "#FFFBEB"), 12,
                Color.parseColor(empty ? "#E2E8F0" : "#FDE68A"), a));
        row.setPadding(dp(a, 10), dp(a, 8), dp(a, 10), dp(a, 8));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(onClick);

        View badge = UiIcons.badge(a, R.drawable.ic_ui_crown, empty ? MUTED : GOLD, 32, 16, 10);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(a, 32), dp(a, 32));
        blp.setMarginEnd(dp(a, 10));
        row.addView(badge, blp);

        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView label = new TextView(a);
        label.setText("MAN OF THE MATCH");
        label.setTextSize(9.5f);
        label.setLetterSpacing(0.08f);
        label.setTypeface(null, Typeface.BOLD);
        label.setTextColor(empty ? MUTED : GOLD);
        col.addView(label);
        TextView tvName = new TextView(a);
        tvName.setText(empty ? "Tap to add" : name);
        tvName.setTextSize(14);
        tvName.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvName.setTextColor(empty ? MUTED : INK);
        tvName.setSingleLine(true);
        tvName.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(tvName);
        if (!empty && sub != null && !sub.isEmpty()) {
            TextView tvSub = new TextView(a);
            tvSub.setText(sub);
            tvSub.setTextSize(11);
            tvSub.setTextColor(MUTED);
            tvSub.setSingleLine(true);
            tvSub.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(tvSub);
        }
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (!empty) {
            TextView chip = new TextView(a);
            chip.setText(manual ? "Manual" : "Auto");
            chip.setTextSize(10);
            chip.setTypeface(null, Typeface.BOLD);
            chip.setTextColor(manual ? Color.parseColor("#6D28D9") : Color.parseColor("#1D4ED8"));
            chip.setBackground(round(Color.parseColor(manual ? "#EDE9FE" : "#DBEAFE"), 20, 0, a));
            chip.setPadding(dp(a, 8), dp(a, 3), dp(a, 8), dp(a, 3));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.setMarginEnd(dp(a, 6));
            row.addView(chip, clp);
        }
        row.addView(UiIcons.image(a, empty ? R.drawable.ic_ui_plus : R.drawable.ic_ui_edit, MUTED, 16));
        return row;
    }

    public interface OnPicked { void onPicked(); }

    /**
     * বেছে নেওয়ার ডায়ালগ।
     * @param m              অ্যাপে স্কোর করা ম্যাচ (না থাকলে null — তখন শুধু নাম লেখা যায়)
     * @param tournamentId   টুর্নামেন্ট ম্যাচ হলে তার id (হাতে লেখা ফলাফলের জন্য), নইলে null
     * @param current        এখনকার নাম (দেখানোর জন্য)
     */
    public static void show(Activity a, MatchData m, String tournamentId, String current, OnPicked done) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(round(Color.WHITE, 22, 0, a));
        root.setPadding(dp(a, 20), dp(a, 22), dp(a, 20), dp(a, 16));

        root.addView(UiIcons.badge(a, R.drawable.ic_ui_crown, GOLD, 56, 28, 18));
        TextView title = new TextView(a);
        title.setText("Man of the Match");
        title.setTextSize(19);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(INK);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(a, 10), 0, dp(a, 2));
        root.addView(title, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView sub = new TextView(a);
        String teams = m != null ? (safe(m.team1Name) + " vs " + safe(m.team2Name)) : "";
        sub.setText(m != null ? teams + "  ·  pick top performer or choose manually" : "Type the player's name");
        sub.setTextSize(12);
        sub.setTextColor(MUTED);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, 0, 0, dp(a, 14));
        root.addView(sub, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);

        if (m != null) {
            List<ManOfMatch.Perf> cands = ManOfMatch.candidates(m);
            ManOfMatch.Perf auto = cands.isEmpty() || cands.get(0).points <= 0 ? null : cands.get(0);
            boolean manualNow = ManOfMatch.isManual(a, m);

            // Auto option
            LinearLayout autoCard = new LinearLayout(a);
            autoCard.setOrientation(LinearLayout.HORIZONTAL);
            autoCard.setGravity(Gravity.CENTER_VERTICAL);
            autoCard.setBackground(round(Color.parseColor(manualNow ? "#F8FAFC" : "#EFF6FF"), 14,
                    Color.parseColor(manualNow ? "#E2E8F0" : "#93C5FD"), a));
            autoCard.setPadding(dp(a, 12), dp(a, 10), dp(a, 12), dp(a, 10));
            View ab = UiIcons.badge(a, R.drawable.ic_ui_sparkles, Color.parseColor("#2563EB"), 34, 18, 10);
            LinearLayout.LayoutParams ablp = new LinearLayout.LayoutParams(dp(a, 34), dp(a, 34));
            ablp.setMarginEnd(dp(a, 10));
            autoCard.addView(ab, ablp);
            LinearLayout ac = new LinearLayout(a);
            ac.setOrientation(LinearLayout.VERTICAL);
            TextView at = new TextView(a);
            at.setText("Auto pick" + (manualNow ? "" : "  ✓"));
            at.setTextSize(13);
            at.setTypeface(null, Typeface.BOLD);
            at.setTextColor(Color.parseColor("#1D4ED8"));
            ac.addView(at);
            TextView as = new TextView(a);
            as.setText(auto == null ? "Not enough data yet" : auto.name + "  ·  " + auto.line() + "  ·  " + auto.points + " pts");
            as.setTextSize(12);
            as.setTextColor(MUTED);
            ac.addView(as);
            autoCard.addView(ac, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            autoCard.setOnClickListener(v -> {
                ManOfMatch.useAuto(a, m);
                d.dismiss();
                if (done != null) done.onPicked();
            });
            list.addView(autoCard, lp(a, 0, 0, 0, 12));

            TextView hdr = new TextView(a);
            hdr.setText("OR CHOOSE A PLAYER");
            hdr.setTextSize(10.5f);
            hdr.setLetterSpacing(0.08f);
            hdr.setTypeface(null, Typeface.BOLD);
            hdr.setTextColor(MUTED);
            list.addView(hdr, lp(a, 2, 0, 0, 8));

            int shown = 0;
            for (ManOfMatch.Perf p : cands) {
                if (shown++ >= 14) break;
                boolean sel = manualNow && current != null && p.name.equalsIgnoreCase(current);
                list.addView(playerRow(a, p, sel, v -> {
                    ManOfMatch.saveManual(a, m, p.name, p.team);
                    d.dismiss();
                    if (done != null) done.onPicked();
                }), lp(a, 0, 0, 0, 6));
            }
        }

        // Type a name
        TextView hdr2 = new TextView(a);
        hdr2.setText(m != null ? "OR TYPE A NAME" : "PLAYER NAME");
        hdr2.setTextSize(10.5f);
        hdr2.setLetterSpacing(0.08f);
        hdr2.setTypeface(null, Typeface.BOLD);
        hdr2.setTextColor(MUTED);
        list.addView(hdr2, lp(a, 2, 8, 0, 8));
        EditText et = new EditText(a);
        et.setHint("e.g. Shakib");
        et.setSingleLine(true);
        et.setTextSize(14);
        et.setTextColor(INK);
        et.setHintTextColor(Color.parseColor("#94A3B8"));
        et.setBackground(round(Color.parseColor("#F8FAFC"), 12, Color.parseColor("#E2E8F0"), a));
        et.setPadding(dp(a, 12), 0, dp(a, 12), 0);
        if (current != null && (m == null || ManOfMatch.isManual(a, m))) et.setText(current);
        list.addView(et, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 46)));

        ScrollView sv = new ScrollView(a);
        sv.addView(list);
        root.addView(sv, m != null
                ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
                : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Buttons
        LinearLayout btns = new LinearLayout(a);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setPadding(0, dp(a, 14), 0, 0);
        TextView cancel = button(a, m == null && current != null && !current.isEmpty() ? "Remove" : "Cancel", false);
        TextView save = button(a, "Save", true);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, dp(a, 46), 1f);
        l1.setMarginEnd(dp(a, 10));
        btns.addView(cancel, l1);
        btns.addView(save, new LinearLayout.LayoutParams(0, dp(a, 46), 1f));
        root.addView(btns);

        cancel.setOnClickListener(v -> {
            if (m == null && tournamentId != null && current != null && !current.isEmpty()) {
                ManOfMatch.setTournamentMom(a, tournamentId, "", true);
                if (done != null) done.onPicked();
            }
            d.dismiss();
        });
        save.setOnClickListener(v -> {
            String name = et.getText().toString().trim();
            if (name.isEmpty()) { Toast.makeText(a, "Enter a player name", Toast.LENGTH_SHORT).show(); return; }
            if (m != null) {
                String team = "";
                for (ManOfMatch.Perf p : ManOfMatch.candidates(m)) if (p.name.equalsIgnoreCase(name)) { team = p.team; name = p.name; }
                ManOfMatch.saveManual(a, m, name, team);
            } else if (tournamentId != null) {
                ManOfMatch.setTournamentMom(a, tournamentId, name, true);
            }
            d.dismiss();
            if (done != null) done.onPicked();
        });

        d.setContentView(root);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int h = m != null ? (int) (a.getResources().getDisplayMetrics().heightPixels * 0.82f) : ViewGroup.LayoutParams.WRAP_CONTENT;
            d.getWindow().setLayout((int) (a.getResources().getDisplayMetrics().widthPixels * 0.9f), h);
        }
        d.show();
    }

    private static View playerRow(Activity a, ManOfMatch.Perf p, boolean selected, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(round(Color.parseColor(selected ? "#FFFBEB" : "#FFFFFF"), 12,
                Color.parseColor(selected ? "#FCD34D" : "#E2E8F0"), a));
        row.setPadding(dp(a, 10), dp(a, 8), dp(a, 10), dp(a, 8));
        row.setOnClickListener(click);

        TextView av = new TextView(a);
        av.setText(p.name.substring(0, 1).toUpperCase());
        av.setTextSize(13);
        av.setTypeface(null, Typeface.BOLD);
        av.setTextColor(Color.parseColor("#334155"));
        av.setGravity(Gravity.CENTER);
        av.setBackground(round(Color.parseColor("#F1F5F9"), 16, 0, a));
        LinearLayout.LayoutParams avlp = new LinearLayout.LayoutParams(dp(a, 32), dp(a, 32));
        avlp.setMarginEnd(dp(a, 10));
        row.addView(av, avlp);

        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView n = new TextView(a);
        n.setText(p.name);
        n.setTextSize(13.5f);
        n.setTypeface(null, Typeface.BOLD);
        n.setTextColor(INK);
        n.setSingleLine(true);
        n.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(n);
        TextView s = new TextView(a);
        String line = p.line();
        s.setText((p.team.isEmpty() ? "" : p.team + "  ·  ") + (line.isEmpty() ? "—" : line));
        s.setTextSize(11);
        s.setTextColor(MUTED);
        s.setSingleLine(true);
        s.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(s);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView pts = new TextView(a);
        pts.setText(p.points + " pts");
        pts.setTextSize(11);
        pts.setTypeface(null, Typeface.BOLD);
        pts.setTextColor(GOLD);
        pts.setBackground(round(Color.parseColor("#FEF3C7"), 20, 0, a));
        pts.setPadding(dp(a, 8), dp(a, 3), dp(a, 8), dp(a, 3));
        row.addView(pts);
        return row;
    }

    private static TextView button(Activity a, String text, boolean primary) {
        TextView b = new TextView(a);
        b.setText(text);
        b.setGravity(Gravity.CENTER);
        b.setTextSize(14);
        b.setTypeface(null, Typeface.BOLD);
        b.setTextColor(primary ? Color.WHITE : Color.parseColor("#334155"));
        b.setBackground(round(Color.parseColor(primary ? "#2563EB" : "#F1F5F9"), 12, 0, a));
        b.setClickable(true);
        return b;
    }

    private static LinearLayout.LayoutParams lp(Activity a, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(dp(a, l), dp(a, t), dp(a, r), dp(a, b));
        return p;
    }

    private static String safe(String s) { return s == null ? "" : s; }
}
