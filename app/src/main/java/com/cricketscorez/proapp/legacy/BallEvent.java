package com.cricketscorez.proapp.legacy;

import java.io.ObjectStreamException;
import java.io.Serializable;

/**
 * v2.3-এর আগের BallEvent-এর হুবহু কাঠামো (penalty ঘর ছাড়া)।
 * পুরোনো সেভ করা ম্যাচ পড়ার সময় CompatObjectInputStream এই ক্লাস ব্যবহার করে,
 * তারপর readResolve() দিয়ে বর্তমান com.cricketscorez.proapp.BallEvent-এ রূপান্তর হয়।
 * ⚠️ ঘর, ঘরের নাম বা ধরন বদলাবেন না।
 */
public class BallEvent implements Serializable {
    private static final long serialVersionUID = -5185955409933163179L;

    public int runs;
    public boolean isWicket;
    public boolean isExtra;
    public String extraType;
    public boolean needsStrikeChange;
    public boolean isLegalBall;
    public boolean isStrikerOut;
    public boolean completedMaidenOver;
    public boolean creditBowlerForWicket;
    public String bowlerName;
    public String batsmanName;

    private Object readResolve() throws ObjectStreamException {
        com.cricketscorez.proapp.BallEvent e = new com.cricketscorez.proapp.BallEvent(
                runs, isWicket, isExtra, extraType, needsStrikeChange, isStrikerOut, bowlerName, batsmanName);
        e.isLegalBall = isLegalBall;
        e.completedMaidenOver = completedMaidenOver;
        e.creditBowlerForWicket = creditBowlerForWicket;
        return e;
    }
}
