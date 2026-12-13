package com.cricketscorez.proapp;

import org.json.JSONObject;

/**
 * টুর্নামেন্ট ফলাফল (RESULT_DATA) ম্যাচের সাথে মেলানো।
 * ফলাফল ম্যাচের নম্বর (GroupMatch_0 …) ধরে রাখা হয়; ফিক্সচার নতুন করে বানালে বা দল বদলালে
 * পুরোনো ফলাফল ভুল ম্যাচে বসে যেত (যেমন "jff vs miud"-এর নিচে "bhjh won")।
 * ফলাফলে দলের নাম থাকলে এখন সেগুলো ফিক্সচারের দলের সাথে মিললেই ফলাফল গণ্য হয়।
 */
public final class TourResults {

    private TourResults() {}

    /** r এই দুই দলের ম্যাচের ফলাফল কিনা (দলের নাম না থাকলে — পুরোনো/হাতে লেখা — মেনে নেওয়া হয়)। */
    public static boolean belongsTo(JSONObject r, String t1, String t2) {
        if (r == null) return false;
        String a = r.optString("team1", "").trim(), b = r.optString("team2", "").trim();
        if (a.isEmpty() || b.isEmpty()) return true;
        if (!usable(t1) || !usable(t2)) return false;
        return (a.equalsIgnoreCase(t1) && b.equalsIgnoreCase(t2)) || (a.equalsIgnoreCase(t2) && b.equalsIgnoreCase(t1));
    }

    /** খেলা হয়েছে এবং এই দুই দলেরই ফলাফল। */
    public static boolean playedBy(JSONObject r, String t1, String t2) {
        return KnockoutEngine.played(r) && belongsTo(r, t1, t2);
    }

    private static boolean usable(String t) { return t != null && !t.trim().isEmpty() && !t.equalsIgnoreCase("TBD"); }
}
