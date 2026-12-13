package com.cricketscorez.proapp;

import java.io.Serializable;

public class BallEvent implements Serializable {
    // ⚠️ নির্দিষ্ট UID — ক্লাসে ঘর যোগ করলেও সেভ করা ম্যাচ পড়া যাবে।
    // এই মান v2.3–v2.8-এ সেভ হওয়া ম্যাচের (penalty ঘরসহ) স্বয়ংক্রিয় UID।
    // তার আগের ম্যাচ legacy.BallEvent দিয়ে পড়া হয় (CompatObjectInputStream)।
    private static final long serialVersionUID = -4564331198864023135L;
    public int runs;
    public boolean isWicket;
    public boolean isExtra;
    public String extraType; // WD, NB, BYE, LB
    public boolean needsStrikeChange;
    public boolean isLegalBall;
    public boolean isStrikerOut; // কে আউট হয়েছে তা জানার জন্য

    // ✅ FIX: এই বলটা যদি ওভারের ৬ষ্ঠ (শেষ) বল হয় এবং সেই ওভারটা maiden হয়,
    // তাহলে true থাকবে — undo করার সময় currentBowlerMaidens সঠিকভাবে
    // কমানোর জন্য এই তথ্য দরকার।
    public boolean completedMaidenOver = false;

    // ✅ FIX: Run Out হলে এটা বোলারের wicket হিসেবে গণ্য হয় না (ক্রিকেট নিয়ম)।
    // Caught/Bowled/Stumped/LBW/Hit Wicket ইত্যাদিতে true থাকবে, Run Out-এ false।
    public boolean creditBowlerForWicket = true;

    // ✅ Match rules: Wide/No-ball-এ কত রান penalty (match settings থেকে)।
    // Integer (nullable) — পুরোনো সেভ করা ম্যাচে না থাকলে ১ ধরা হয়।
    public Integer penalty;

    public int getPenalty() {
        if (penalty != null) return penalty;
        return ("WD".equals(extraType) || "NB".equals(extraType)) ? 1 : 0;
    }

    // ✅ ICC: No-ball-এ ব্যাটে না লেগে দৌড়ে নেওয়া রান — "BYE" বা "LB" (null = ব্যাটের রান)।
    // তখন রানগুলো ব্যাটারের নয়, byes/leg-byes extra; বোলারের নামে শুধু no-ball penalty।
    public String nbRunType;

    public boolean isNoBallByes() {
        return isExtra && "NB".equals(extraType) && ("BYE".equals(nbRunType) || "LB".equals(nbRunType));
    }

    /** ব্যাট থেকে আসা রান (ব্যাটারের স্কোরে যায়)। */
    public int batRuns() {
        if (!isExtra) return runs;
        if ("NB".equals(extraType) && !isNoBallByes()) return Math.max(0, runs - getPenalty());
        return 0;
    }

    // Commentary এর জন্য নাম
    public String bowlerName;
    public String batsmanName;

    public BallEvent(int runs, boolean isWicket, boolean isExtra, String extraType, boolean needsStrikeChange, boolean isStrikerOut, String bowlerName, String batsmanName) {
        this.runs = runs;
        this.isWicket = isWicket;
        this.isExtra = isExtra;
        this.extraType = extraType != null ? extraType : "";
        this.needsStrikeChange = needsStrikeChange;
        this.isStrikerOut = isStrikerOut;
        this.bowlerName = bowlerName;
        this.batsmanName = batsmanName;

        // Legal ball logic: Wide or No Ball is NOT a legal ball (doesn't count in over)
        // Byes/Leg Byes ARE legal balls (count in over)
        if ("WD".equals(this.extraType) || "NB".equals(this.extraType)) {
            this.isLegalBall = false;
        } else {
            this.isLegalBall = true;
        }
    }
}
