package com.cricketscorez.proapp;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * ========================================================
 *  CloudSync — Gmail (Firebase Auth) অ্যাকাউন্ট-ভিত্তিক ব্যাকআপ ও রিস্টোর
 *
 *  ফোনের সব ডেটা (SharedPreferences) Firebase Realtime Database-এ
 *  প্রতিটি ইউজারের নিজস্ব জায়গায় রাখা হয়:
 *
 *    users/{uid}/backup/{prefFile}/{encodedKey} = { t: type, v: value }
 *    users/{uid}/backup_meta = { updatedAt, device, appVersion }
 *
 *  - ডেটা বদলালে ৫ সেকেন্ড পর নিজে থেকে ব্যাকআপ হয় (debounce)।
 *  - নতুন ফোনে/রিইনস্টলের পর একই Gmail দিয়ে লগইন করলে রিস্টোর হয়।
 *  - লগইন/পাসওয়ার্ড (secure prefs) কখনো ক্লাউডে যায় না।
 *
 *  Firebase Rules (Realtime Database → Rules):
 *    "users": { "$uid": { ".read": "auth != null && auth.uid === $uid",
 *                         ".write": "auth != null && auth.uid === $uid" } }
 * ========================================================
 */
public final class CloudSync {

    /** যে SharedPreferences ফাইলগুলো ব্যাকআপ হবে। */
    public static final String[] SYNCED_PREFS = {
            "CricketScorezDB",       // টিম, খেলোয়াড়, ম্যাচ সেটআপ
            "MatchHistoryDB",        // ম্যাচ হিস্ট্রি
            "MatchHistory",
            "TournamentData",
            "TournamentFixtures",
            "TournamentRankings",
            "TournamentResult",
            "TournamentSettings",
            "AppSettings",
            "AppTheme",
            "MatchRules"            // Advanced match settings
    };

    /** লোকাল মেটা (ক্লাউডে যায় না)। */
    private static final String META_PREF = "CloudSyncMeta";
    private static final String KEY_LAST_SYNC = "last_sync_ms";
    private static final String KEY_CHECKED_UID = "checked_uid";

    private static final long DEBOUNCE_MS = 5000;

    public interface Callback { void onDone(boolean success, String message); }
    public interface RestoreDecision {
        /** লোকাল ও ক্লাউড দুই জায়গাতেই ডেটা থাকলে ইউজারকে জিজ্ঞেস করার জন্য। */
        void ask(long cloudUpdatedAt, Runnable useCloud, Runnable keepLocal);
    }

    private static final Handler HANDLER = new Handler(Looper.getMainLooper());
    private static final Set<String> pendingPrefs = new HashSet<>();
    private static final List<SharedPreferences.OnSharedPreferenceChangeListener> LISTENERS = new ArrayList<>();
    private static boolean listening = false;
    private static boolean suppress = false;
    private static Context appCtx;

    private CloudSync() {}

    // ─────────────────────────────────────────────────────────────────────
    //  Helpers
    // ─────────────────────────────────────────────────────────────────────
    private static FirebaseUser user() {
        try { return FirebaseAuth.getInstance().getCurrentUser(); } catch (Exception e) { return null; }
    }

    public static boolean isSignedIn() { return user() != null; }

    private static DatabaseReference userRoot(String uid) {
        return FirebaseDatabase.getInstance().getReference("users").child(uid);
    }

    /** Firebase key-এ . $ # [ ] / নিষিদ্ধ — percent-encode করা হয়। */
    static String encodeKey(String k) {
        StringBuilder sb = new StringBuilder();
        for (char c : k.toCharArray()) {
            if (c == '.' || c == '$' || c == '#' || c == '[' || c == ']' || c == '/' || c == '%' || c < 0x20 || c == 0x7F) {
                sb.append('%').append(String.format("%02X", (int) c & 0xFF));
            } else sb.append(c);
        }
        String s = sb.toString();
        return s.isEmpty() ? "%00" : s;
    }

    static String decodeKey(String k) {
        if ("%00".equals(k)) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < k.length(); i++) {
            char c = k.charAt(i);
            if (c == '%' && i + 2 < k.length()) {
                try { sb.append((char) Integer.parseInt(k.substring(i + 1, i + 3), 16)); i += 2; continue; }
                catch (NumberFormatException ignored) {}
            }
            sb.append(c);
        }
        return sb.toString();
    }

    private static Map<String, Object> encodePrefs(SharedPreferences p) {
        Map<String, Object> out = new HashMap<>();
        for (Map.Entry<String, ?> e : p.getAll().entrySet()) {
            Object v = e.getValue();
            if (v == null) continue;
            Map<String, Object> cell = new HashMap<>();
            if (v instanceof String)       { cell.put("t", "s");  cell.put("v", v); }
            else if (v instanceof Integer) { cell.put("t", "i");  cell.put("v", ((Integer) v).longValue()); }
            else if (v instanceof Long)    { cell.put("t", "l");  cell.put("v", v); }
            else if (v instanceof Float)   { cell.put("t", "f");  cell.put("v", String.valueOf(v)); }
            else if (v instanceof Boolean) { cell.put("t", "b");  cell.put("v", v); }
            else if (v instanceof Set)     {
                List<String> list = new ArrayList<>();
                for (Object o : (Set<?>) v) list.add(String.valueOf(o));
                cell.put("t", "ss"); cell.put("v", list);
            } else continue;
            out.put(encodeKey(e.getKey()), cell);
        }
        return out;
    }

    private static void writePrefs(SharedPreferences p, DataSnapshot snap) {
        SharedPreferences.Editor ed = p.edit().clear();
        for (DataSnapshot cell : snap.getChildren()) {
            String key = decodeKey(cell.getKey());
            String t = cell.child("t").getValue(String.class);
            DataSnapshot v = cell.child("v");
            if (t == null || !v.exists()) continue;
            try {
                switch (t) {
                    case "s": ed.putString(key, v.getValue(String.class)); break;
                    case "i": { Long n = v.getValue(Long.class); if (n != null) ed.putInt(key, n.intValue()); break; }
                    case "l": { Long n = v.getValue(Long.class); if (n != null) ed.putLong(key, n); break; }
                    case "f": { Object o = v.getValue(); if (o != null) ed.putFloat(key, Float.parseFloat(String.valueOf(o))); break; }
                    case "b": { Boolean b = v.getValue(Boolean.class); if (b != null) ed.putBoolean(key, b); break; }
                    case "ss": {
                        Set<String> set = new HashSet<>();
                        for (DataSnapshot it : v.getChildren()) {
                            String s = it.getValue(String.class);
                            if (s != null) set.add(s);
                        }
                        ed.putStringSet(key, set);
                        break;
                    }
                }
            } catch (Exception ignored) { /* একটি key নষ্ট হলে বাকিগুলো চলবে */ }
        }
        ed.commit();
    }

    static boolean hasLocalData(Context c) {
        // ম্যাচ/টিম/টুর্নামেন্ট ডেটা আছে কিনা (Settings/Theme বাদে)
        for (String name : SYNCED_PREFS) {
            if ("AppSettings".equals(name) || "AppTheme".equals(name)) continue;
            if (!c.getSharedPreferences(name, Context.MODE_PRIVATE).getAll().isEmpty()) return true;
        }
        return false;
    }

    private static void markSynced(Context c) {
        c.getSharedPreferences(META_PREF, Context.MODE_PRIVATE).edit()
                .putLong(KEY_LAST_SYNC, System.currentTimeMillis()).apply();
    }

    public static long lastSyncTime(Context c) {
        return c.getSharedPreferences(META_PREF, Context.MODE_PRIVATE).getLong(KEY_LAST_SYNC, 0);
    }

    // ─────────────────────────────────────────────────────────────────────
    //  Backup
    // ─────────────────────────────────────────────────────────────────────
    /** সব ফাইল একসাথে ব্যাকআপ। */
    public static void backupAll(Context ctx, Callback cb) {
        backupPrefs(ctx, java.util.Arrays.asList(SYNCED_PREFS), cb);
    }

    private static void backupPrefs(Context ctx, java.util.Collection<String> names, Callback cb) {
        FirebaseUser u = user();
        final Context c = ctx.getApplicationContext();
        if (u == null) { if (cb != null) cb.onDone(false, "Not signed in"); return; }
        Map<String, Object> updates = new HashMap<>();
        for (String name : names) {
            updates.put("backup/" + name, encodePrefs(c.getSharedPreferences(name, Context.MODE_PRIVATE)));
        }
        Map<String, Object> meta = new HashMap<>();
        meta.put("updatedAt", ServerValue.TIMESTAMP);
        meta.put("device", Build.MANUFACTURER + " " + Build.MODEL);
        String ver = "";
        try { ver = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Exception ignored) {}
        meta.put("appVersion", ver);
        updates.put("backup_meta", meta);
        try {
            userRoot(u.getUid()).updateChildren(updates).addOnCompleteListener(task -> {
                if (task.isSuccessful()) markSynced(c);
                if (cb != null) cb.onDone(task.isSuccessful(), task.isSuccessful()
                        ? "Backup complete"
                        : "Backup failed: " + (task.getException() != null ? task.getException().getMessage() : ""));
            });
        } catch (Exception e) {
            if (cb != null) cb.onDone(false, "Backup failed: " + e.getMessage());
        }
    }

    private static final Runnable FLUSH = () -> {
        if (appCtx == null || pendingPrefs.isEmpty()) return;
        List<String> names = new ArrayList<>(pendingPrefs);
        pendingPrefs.clear();
        backupPrefs(appCtx, names, null);
    };

    /** ডেটা বদলালে নিজে থেকে ব্যাকআপ — একবার চালু করলেই হয় (Home থেকে)। */
    public static void startAutoBackup(Context ctx) {
        appCtx = ctx.getApplicationContext();
        if (listening) return;
        listening = true;
        for (final String name : SYNCED_PREFS) {
            SharedPreferences.OnSharedPreferenceChangeListener l = (prefs, key) -> {
                if (suppress || !isSignedIn() || !isBackupEnabled(appCtx)) return;
                pendingPrefs.add(name);
                HANDLER.removeCallbacks(FLUSH);
                HANDLER.postDelayed(FLUSH, DEBOUNCE_MS);
            };
            LISTENERS.add(l); // strong reference — না হলে GC listener মুছে দেয়
            appCtx.getSharedPreferences(name, Context.MODE_PRIVATE).registerOnSharedPreferenceChangeListener(l);
        }
    }

    // ─────────────────────────────────────────────────────────────────────
    //  Restore
    // ─────────────────────────────────────────────────────────────────────
    /** ক্লাউড থেকে সব ডেটা ফোনে নামানো (ফোনের বর্তমান ডেটা বদলে যাবে)। */
    public static void restore(Context ctx, Callback cb) {
        FirebaseUser u = user();
        final Context c = ctx.getApplicationContext();
        if (u == null) { if (cb != null) cb.onDone(false, "Not signed in"); return; }
        try {
            userRoot(u.getUid()).child("backup").get().addOnCompleteListener(task -> {
                if (!task.isSuccessful() || task.getResult() == null) {
                    if (cb != null) cb.onDone(false, "Restore failed: " +
                            (task.getException() != null ? task.getException().getMessage() : ""));
                    return;
                }
                DataSnapshot all = task.getResult();
                if (!all.exists()) { if (cb != null) cb.onDone(false, "No cloud backup found"); return; }
                suppress = true;
                try {
                    for (String name : SYNCED_PREFS) {
                        DataSnapshot s = all.child(name);
                        if (s.exists()) writePrefs(c.getSharedPreferences(name, Context.MODE_PRIVATE), s);
                    }
                } finally {
                    suppress = false;
                }
                markSynced(c);
                if (cb != null) cb.onDone(true, "Your data has been restored from the cloud");
            });
        } catch (Exception e) {
            if (cb != null) cb.onDone(false, "Restore failed: " + e.getMessage());
        }
    }

    /**
     * লগইনের পর একবার (প্রতি অ্যাকাউন্টে) চালানো হয়:
     *  - ক্লাউডে ব্যাকআপ আছে, ফোন খালি → নিজে থেকে রিস্টোর
     *  - দুই জায়গাতেই ডেটা → decision.ask() দিয়ে ইউজারকে জিজ্ঞেস
     *  - ক্লাউড খালি → ফোনের ডেটা ব্যাকআপ
     *  onRestored: রিস্টোর হলে UI রিফ্রেশের জন্য।
     */
    public static void checkOnLogin(Context ctx, RestoreDecision decision, Callback onRestored) {
        FirebaseUser u = user();
        final Context c = ctx.getApplicationContext();
        if (u == null) return;
        final String uid = u.getUid();
        final SharedPreferences meta = c.getSharedPreferences(META_PREF, Context.MODE_PRIVATE);
        if (uid.equals(meta.getString(KEY_CHECKED_UID, null))) return; // এই অ্যাকাউন্টে আগেই দেখা হয়েছে

        try {
            userRoot(uid).child("backup_meta").child("updatedAt").get().addOnCompleteListener(task -> {
                if (!task.isSuccessful()) return; // নেটওয়ার্ক নেই — পরের বার আবার চেষ্টা
                Long cloudAt = task.getResult() != null ? task.getResult().getValue(Long.class) : null;
                Runnable done = () -> meta.edit().putString(KEY_CHECKED_UID, uid).apply();

                if (cloudAt == null) {                 // ক্লাউড খালি → ফোনের ডেটা আপলোড
                    backupAll(c, null);
                    done.run();
                } else if (!hasLocalData(c)) {         // ফোন খালি → রিস্টোর
                    restore(c, (ok, msg) -> { if (ok) done.run(); if (onRestored != null) onRestored.onDone(ok, msg); });
                } else {                               // দুই জায়গাতেই ডেটা → জিজ্ঞেস
                    decision.ask(cloudAt,
                            () -> restore(c, (ok, msg) -> { if (ok) done.run(); if (onRestored != null) onRestored.onDone(ok, msg); }),
                            () -> { backupAll(c, null); done.run(); });
                }
            });
        } catch (Exception ignored) {}
    }

    /** অটো-ব্যাকআপ চালু কিনা (সাইন-ইনের সময় "Not now" বাছলে বন্ধ; "Backup now" চাপলে আবার চালু)। */
    public static boolean isBackupEnabled(Context c) {
        return c.getApplicationContext().getSharedPreferences(META_PREF, Context.MODE_PRIVATE).getBoolean("backup_enabled", true);
    }

    public static void setBackupEnabled(Context c, boolean on) {
        c.getApplicationContext().getSharedPreferences(META_PREF, Context.MODE_PRIVATE).edit().putBoolean("backup_enabled", on).apply();
    }

    /** ক্লাউডে ব্যাকআপ আছে কিনা: cb(ok, updatedAt বা null)। */
    public interface Peek { void onResult(boolean ok, Long updatedAt); }

    public static void peekBackup(Peek cb) {
        FirebaseUser u = user();
        if (u == null) { cb.onResult(false, null); return; }
        try {
            userRoot(u.getUid()).child("backup_meta").child("updatedAt").get().addOnCompleteListener(task -> {
                if (!task.isSuccessful()) { cb.onResult(false, null); return; }
                Long at = task.getResult() != null ? task.getResult().getValue(Long.class) : null;
                cb.onResult(true, at);
            });
        } catch (Exception e) { cb.onResult(false, null); }
    }

    /** এই অ্যাকাউন্টের রিস্টোর-চেক হয়ে গেছে (Home আর জিজ্ঞেস করবে না)। */
    public static void markChecked(Context ctx) {
        FirebaseUser u = user();
        if (u == null) return;
        ctx.getApplicationContext().getSharedPreferences(META_PREF, Context.MODE_PRIVATE)
                .edit().putString(KEY_CHECKED_UID, u.getUid()).apply();
    }

    /** Sign out-এর সময়: পরের লগইনে আবার চেক হবে। */
    public static void onSignOut(Context ctx) {
        HANDLER.removeCallbacks(FLUSH);
        pendingPrefs.clear();
        ctx.getApplicationContext().getSharedPreferences(META_PREF, Context.MODE_PRIVATE)
                .edit().remove(KEY_CHECKED_UID).apply();
    }
}
