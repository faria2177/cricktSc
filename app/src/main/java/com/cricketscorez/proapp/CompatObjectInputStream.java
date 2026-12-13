package com.cricketscorez.proapp;

import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectStreamClass;

/**
 * সেভ করা ম্যাচ পড়ার ObjectInputStream — পুরোনো (v2.3-এর আগের) BallEvent
 * legacy.BallEvent দিয়ে পড়ে নতুন ক্লাসে রূপান্তর করে, যাতে Match History হারিয়ে না যায়।
 */
public class CompatObjectInputStream extends ObjectInputStream {
    private static final long LEGACY_BALL_EVENT_UID = -5185955409933163179L;

    public CompatObjectInputStream(InputStream in) throws IOException { super(in); }

    @Override
    protected Class<?> resolveClass(ObjectStreamClass desc) throws IOException, ClassNotFoundException {
        if ("com.cricketscorez.proapp.BallEvent".equals(desc.getName())
                && desc.getSerialVersionUID() == LEGACY_BALL_EVENT_UID) {
            return com.cricketscorez.proapp.legacy.BallEvent.class;
        }
        return super.resolveClass(desc);
    }
}
