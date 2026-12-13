package com.cricketscorez.proapp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import org.json.JSONException;
import org.json.JSONObject;

// ── Retrofit Imports ──────────────────────────────────────────────
import com.cricketscorez.proapp.api.ApiClient;
import com.cricketscorez.proapp.api.ApiInterface;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PlayerProfileActivity extends Activity {

    private String playerName;
    private String teamName; // সার্ভারে আপডেট করার জন্য টিমের নাম প্রয়োজন

    private TextView tvName, tvRole, tvProfileInitial;
    private ImageView ivProfileImage;
    private FrameLayout layoutPhotoContainer;
    private GridLayout gridStats;
    private Button tabBat, tabBowl, tabField;

    private JSONObject stats;

    private static final int REQUEST_PLAYER_PHOTO = 101;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player_profile);

        playerName = getIntent().getStringExtra("PLAYER_NAME");
        teamName = getIntent().getStringExtra("TEAM_NAME"); 
        if (teamName == null) teamName = "Unknown Team";

        tvName = (TextView) findViewById(R.id.tvProfileName);
        tvRole = (TextView) findViewById(R.id.tvProfileRole);
        tvProfileInitial = (TextView) findViewById(R.id.tvProfileInitial);
        ivProfileImage = (ImageView) findViewById(R.id.ivPlayerProfileImage);
        layoutPhotoContainer = (FrameLayout) findViewById(R.id.layoutPhotoContainer);
        gridStats = (GridLayout) findViewById(R.id.gridStats);

        tabBat = (Button) findViewById(R.id.tabBatting);
        tabBowl = (Button) findViewById(R.id.tabBowling);
        tabField = (Button) findViewById(R.id.tabFielding);

        ImageView btnBack = (ImageView) findViewById(R.id.btnBackProfile);

        tvName.setText(playerName);
        String roleTxt = DataManager.getPlayerRole(this, playerName);
        if (roleTxt == null || roleTxt.trim().isEmpty()) tvRole.setVisibility(View.GONE);
        else tvRole.setText(roleTxt.replace("WK", "Keeper"));

        if (playerName != null && !playerName.trim().isEmpty()) {
            tvProfileInitial.setText(playerName.trim().substring(0, 1).toUpperCase());
        }

        // Load Player Photo
        loadPlayerPhoto();

        boolean isViewerMode = getIntent().getBooleanExtra("IS_VIEWER_MODE", false);

        View cameraBadge = findViewById(R.id.btnCameraBadge);
        View avatarBox = findViewById(R.id.profileAvatarBox);
        if (avatarBox != null) avatarBox.setClipToOutline(true);
        if (isViewerMode) {
            View be = findViewById(R.id.btnEditStats);
            if (be != null) be.setVisibility(View.GONE);
            View hint = findViewById(R.id.tvProfileHint);
            if (hint != null) hint.setVisibility(View.GONE);
            if (cameraBadge != null) cameraBadge.setVisibility(View.GONE);
            if (layoutPhotoContainer != null) {
                layoutPhotoContainer.setClickable(false);
                layoutPhotoContainer.setFocusable(false);
            }
        } else {
            if (cameraBadge != null) cameraBadge.setVisibility(View.VISIBLE);
            // Photo Upload / Change Click
            if (layoutPhotoContainer != null) {
                layoutPhotoContainer.setOnClickListener(v -> showPhotoOptionsDialog());
            }
        }

        DataManager.ensurePlayerStats(this, playerName);
        stats = DataManager.getPlayerStats(this, playerName);

        btnBack.setOnClickListener(v -> finish());

        if (!isViewerMode) {
            // ★ অ্যাডমিন ট্রিক: প্লেয়ারের নামের ওপর চেপে ধরে রাখলে এডিট ফর্ম আসবে
            tvName.setOnLongClickListener(v -> {
                showEditStatsDialog();
                return true;
            });
            View btnEdit = findViewById(R.id.btnEditStats);
            if (btnEdit != null) btnEdit.setOnClickListener(v -> showEditStatsDialog());
        }

        tabBat.setOnClickListener(v -> {
            loadBattingStats();
            highlightTab(tabBat);
        });

        tabBowl.setOnClickListener(v -> {
            loadBowlingStats();
            highlightTab(tabBowl);
        });

        tabField.setOnClickListener(v -> {
            loadFieldingStats();
            highlightTab(tabField);
        });

        loadBattingStats();
        highlightTab(tabBat);
        buildHighlights();
    }

    /** উপরে ৩টি মূল পরিসংখ্যান: Matches · Runs · Wickets */
    private void buildHighlights() {
        LinearLayout row = findViewById(R.id.layoutHighlights);
        if (row == null || stats == null) return;
        row.removeAllViews();
        String[][] items = {
            {"Matches", String.valueOf(stats.optInt("matches", 0)), "#2563EB"},
            {"Runs",    String.valueOf(stats.optInt("runs", 0)),    "#16A34A"},
            {"Wickets", String.valueOf(stats.optInt("wickets", 0)), "#DC2626"},
        };
        float d = getResources().getDisplayMetrics().density;
        for (int i = 0; i < items.length; i++) {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER);
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setColor(Color.WHITE);
            bg.setCornerRadius(14 * d);
            bg.setStroke((int) d, Color.parseColor("#E2E8F0"));
            box.setBackground(bg);
            box.setPadding(0, (int) (10 * d), 0, (int) (10 * d));
            TextView v = new TextView(this);
            v.setText(items[i][1]);
            v.setTextSize(20);
            v.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            v.setTextColor(Color.parseColor(items[i][2]));
            v.setGravity(Gravity.CENTER);
            box.addView(v, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            TextView l = new TextView(this);
            l.setText(items[i][0]);
            l.setTextSize(11);
            l.setTextColor(Color.parseColor("#64748B"));
            l.setGravity(Gravity.CENTER);
            box.addView(l, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(i == 0 ? 0 : (int) (5 * d), 0, i == items.length - 1 ? 0 : (int) (5 * d), 0);
            row.addView(box, lp);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        stats = DataManager.getPlayerStats(this, playerName);
        loadBattingStats();
        highlightTab(tabBat);
        buildHighlights();
        loadPlayerPhoto();
    }

    private void loadPlayerPhoto() {
        ImageStorageHelper.loadPlayerPhotoInto(this, playerName, ivProfileImage, tvProfileInitial);
    }

    private void showPhotoOptionsDialog() {
        String existingPhoto = ImageStorageHelper.getPlayerPhotoPath(this, playerName);
        String[] options;
        if (existingPhoto != null) {
            options = new String[]{"🖼️ Choose from Gallery", "🗑️ Remove Photo", "Cancel"};
        } else {
            options = new String[]{"🖼️ Choose from Gallery", "Cancel"};
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("👤 Player Photo - " + playerName);
        builder.setItems(options, (dialog, which) -> {
            if (which == 0) {
                openGalleryPicker();
            } else if (which == 1 && existingPhoto != null) {
                ImageStorageHelper.deletePlayerPhoto(this, playerName);
                loadPlayerPhoto();
                Toast.makeText(this, "Photo removed", Toast.LENGTH_SHORT).show();
            } else {
                dialog.dismiss();
            }
        });
        builder.show();
    }

    private void openGalleryPicker() {
        try {
            android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);
            startActivityForResult(android.content.Intent.createChooser(intent, "Select Player Photo"), REQUEST_PLAYER_PHOTO);
        } catch (Exception e) {
            try {
                android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_PICK, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                startActivityForResult(intent, REQUEST_PLAYER_PHOTO);
            } catch (Exception ex) {
                Toast.makeText(this, "Could not open gallery", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_PLAYER_PHOTO && resultCode == RESULT_OK && data != null && data.getData() != null) {
            android.net.Uri selectedUri = data.getData();
            String savedPath = ImageStorageHelper.savePlayerPhoto(this, playerName, selectedUri);
            if (savedPath != null) {
                loadPlayerPhoto();
                Toast.makeText(this, "✅ Player photo saved successfully!", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Failed to save image. Please try another.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  Edit Stats — আধুনিক ফর্ম: Batting / Bowling / Fielding ট্যাব, দুই কলামের ঘর
    // ─────────────────────────────────────────────────────────────────────────
    private static final String[][] EDIT_BAT = {
            {"matches", "Matches"}, {"innings", "Innings"}, {"runs", "Runs"}, {"balls", "Balls faced"},
            {"best_score", "Highest score"}, {"not_outs", "Not outs"}, {"fours", "Fours"}, {"sixes", "Sixes"},
            {"30s", "30s"}, {"50s", "50s"}, {"100s", "100s"}, {"ducks", "Ducks"}};
    private static final String[][] EDIT_BOWL = {
            {"bowl_innings", "Innings"}, {"overs", "Overs"}, {"maidens", "Maidens"}, {"bowl_runs", "Runs conceded"},
            {"wickets", "Wickets"}, {"4w", "4 wickets"}, {"5w", "5 wickets"}};
    private static final String[][] EDIT_FIELD = {
            {"catches", "Catches"}, {"stumpings", "Stumpings"}, {"runouts", "Run outs"}};

    private void showEditStatsDialog() {
        final android.app.Dialog d = new android.app.Dialog(this);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(roundBg(Color.WHITE, 22, 0));
        root.setPadding(dpx(18), dpx(18), dpx(18), dpx(14));

        // header
        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        android.view.View badge = UiIcons.badge(this, R.drawable.ic_ui_edit, Color.parseColor("#2563EB"), 42, 20, 13);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dpx(42), dpx(42));
        bl.setMarginEnd(dpx(12));
        hdr.addView(badge, bl);
        LinearLayout hc = new LinearLayout(this);
        hc.setOrientation(LinearLayout.VERTICAL);
        TextView ht = new TextView(this);
        ht.setText("Edit stats");
        ht.setTextSize(18);
        ht.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        ht.setTextColor(Color.parseColor("#0F172A"));
        hc.addView(ht);
        TextView hs = new TextView(this);
        hs.setText(playerName + " · career totals");
        hs.setTextSize(12.5f);
        hs.setTextColor(Color.parseColor("#64748B"));
        hc.addView(hs);
        hdr.addView(hc, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(hdr);

        // segmented tabs
        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        seg.setBackground(roundBg(Color.parseColor("#F1F5F9"), 12, 0));
        seg.setPadding(dpx(3), dpx(3), dpx(3), dpx(3));
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sl.topMargin = dpx(16);
        root.addView(seg, sl);

        final java.util.Map<String, EditText> fields = new java.util.LinkedHashMap<>();
        final LinearLayout[] pages = {gridPage(EDIT_BAT, fields), gridPage(EDIT_BOWL, fields), gridPage(EDIT_FIELD, fields)};
        final TextView[] tabs = new TextView[3];
        String[] names = {"Batting", "Bowling", "Fielding"};
        int[] icons = {R.drawable.ic_ui_cricket, R.drawable.ic_ui_target, R.drawable.ic_ui_shield};
        final Runnable[] sel = new Runnable[1];
        final int[] cur = {0};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView t = new TextView(this);
            t.setText(names[i]);
            t.setTag(icons[i]);
            t.setGravity(Gravity.CENTER);
            t.setTextSize(13);
            t.setTypeface(null, Typeface.BOLD);
            t.setPadding(0, dpx(9), 0, dpx(9));
            t.setOnClickListener(v -> { cur[0] = idx; sel[0].run(); });
            tabs[i] = t;
            seg.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }

        android.widget.FrameLayout holder = new android.widget.FrameLayout(this);
        for (LinearLayout p : pages) holder.addView(p);
        ScrollView sv = new ScrollView(this);
        sv.addView(holder);
        LinearLayout.LayoutParams svl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        svl.topMargin = dpx(12);
        root.addView(sv, svl);

        sel[0] = () -> {
            for (int i = 0; i < 3; i++) {
                boolean on = i == cur[0];
                pages[i].setVisibility(on ? android.view.View.VISIBLE : android.view.View.GONE);
                tabs[i].setTextColor(on ? Color.parseColor("#1D4ED8") : Color.parseColor("#64748B"));
                tabs[i].setBackground(on ? roundBg(Color.WHITE, 10, 0) : null);
                tabs[i].setElevation(on ? dpx(1) : 0);
                UiIcons.setStart(tabs[i], (Integer) tabs[i].getTag(), on ? Color.parseColor("#1D4ED8") : Color.parseColor("#94A3B8"), 14, 5);
            }
        };
        sel[0].run();

        // buttons
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dpx(14), 0, 0);
        TextView cancel = new TextView(this);
        cancel.setText("Cancel");
        cancel.setGravity(Gravity.CENTER);
        cancel.setTextSize(14.5f);
        cancel.setTypeface(null, Typeface.BOLD);
        cancel.setTextColor(Color.parseColor("#334155"));
        cancel.setBackground(roundBg(Color.parseColor("#F1F5F9"), 14, 0));
        LinearLayout.LayoutParams c1 = new LinearLayout.LayoutParams(0, dpx(48), 1f);
        c1.setMarginEnd(dpx(10));
        row.addView(cancel, c1);
        TextView save = new TextView(this);
        save.setGravity(Gravity.CENTER);
        save.setTextSize(14.5f);
        save.setTypeface(null, Typeface.BOLD);
        save.setTextColor(Color.WHITE);
        save.setBackground(roundBg(Color.parseColor("#2563EB"), 14, 0));
        UiIcons.setInline(save, R.drawable.ic_ui_check, Color.WHITE, 16, "Save stats");
        row.addView(save, new LinearLayout.LayoutParams(0, dpx(48), 1.5f));
        root.addView(row);

        cancel.setOnClickListener(v -> d.dismiss());
        save.setOnClickListener(v -> {
            try {
                for (java.util.Map.Entry<String, EditText> e : fields.entrySet()) {
                    String txt = e.getValue().getText().toString().trim();
                    if ("overs".equals(e.getKey())) {
                        double ov = txt.isEmpty() ? 0 : Double.parseDouble(txt);
                        int balls = (int) Math.round((ov - Math.floor(ov)) * 10);
                        if (balls > 5) { Toast.makeText(this, "Overs: balls part must be 0–5 (e.g. 12.4)", Toast.LENGTH_LONG).show(); return; }
                        stats.put("overs", ov);
                    } else {
                        stats.put(e.getKey(), txt.isEmpty() ? 0 : Integer.parseInt(txt));
                    }
                }
                if (stats.optInt("innings", 0) > stats.optInt("matches", 0) && stats.optInt("matches", 0) > 0) {
                    Toast.makeText(this, "Innings can't be more than matches", Toast.LENGTH_LONG).show();
                    return;
                }
                DataManager.savePlayerStats(this, playerName, stats);
                updateStatsToMySql(stats);
                loadBattingStats();
                highlightTab(tabBat);
                d.dismiss();
                Toast.makeText(this, "Stats updated", Toast.LENGTH_SHORT).show();
            } catch (Exception ex) {
                Toast.makeText(this, "Please enter valid numbers", Toast.LENGTH_SHORT).show();
            }
        });

        d.setContentView(root);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.92f),
                    (int) (getResources().getDisplayMetrics().heightPixels * 0.78f));
            d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        d.show();
    }

    /** দুই কলামে ঘর: ছোট লেবেল + বড় সংখ্যা। */
    private LinearLayout gridPage(String[][] spec, java.util.Map<String, EditText> fields) {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = null;
        for (int i = 0; i < spec.length; i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i > 0) rl.topMargin = dpx(10);
                page.addView(row, rl);
            }
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setBackground(roundBg(Color.parseColor("#F8FAFC"), 14, Color.parseColor("#E2E8F0")));
            cell.setPadding(dpx(12), dpx(9), dpx(12), dpx(6));
            TextView lab = new TextView(this);
            lab.setText(spec[i][1].toUpperCase(java.util.Locale.ROOT));
            lab.setTextSize(10.5f);
            lab.setLetterSpacing(0.06f);
            lab.setTypeface(null, Typeface.BOLD);
            lab.setTextColor(Color.parseColor("#64748B"));
            cell.addView(lab);
            EditText et = new EditText(this);
            String key = spec[i][0];
            String val = "overs".equals(key) ? trimNum(stats.optDouble("overs", 0)) : String.valueOf(stats.optInt(key, 0));
            et.setText(val);
            et.setTextSize(20);
            et.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            et.setTextColor(Color.parseColor("#0F172A"));
            et.setBackground(null);
            et.setPadding(0, dpx(2), 0, dpx(2));
            et.setSingleLine(true);
            et.setSelectAllOnFocus(true);
            et.setInputType("overs".equals(key)
                    ? android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
                    : android.text.InputType.TYPE_CLASS_NUMBER);
            cell.addView(et);
            fields.put(key, et);
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i % 2 == 1) cl.setMarginStart(dpx(10));
            row.addView(cell, cl);
        }
        if (spec.length % 2 == 1 && row != null) row.addView(new android.view.View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        return page;
    }

    private static String trimNum(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(Math.round(v * 10) / 10.0);
    }

    private android.graphics.drawable.GradientDrawable roundBg(int color, float r, int stroke) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dpx(r));
        if (stroke != 0) g.setStroke(dpx(1), stroke);
        return g;
    }

    private int dpx(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    // ─────────────────────────────────────────────────────────────────────────
    //  MySQL সার্ভারে Player Stats আপডেট করার মেথড (Retrofit)
    // ─────────────────────────────────────────────────────────────────────────
    private void updateStatsToMySql(JSONObject updatedStats) {
        ApiInterface apiInterface = ApiClient.getClient().create(ApiInterface.class);

        int matches = updatedStats.optInt("matches", 0);
        int innings = updatedStats.optInt("innings", 0);
        int runs = updatedStats.optInt("runs", 0);
        int ballsFaced = updatedStats.optInt("balls", 0);
        int highestScore = updatedStats.optInt("best_score", 0);
        int fifties = updatedStats.optInt("50s", 0);
        int hundreds = updatedStats.optInt("100s", 0);
        
        int wickets = updatedStats.optInt("wickets", 0);
        double overs = updatedStats.optDouble("overs", 0);
        int ballsBowled = (int) (overs * 6); // ওভারকে বলে কনভার্ট করা হলো
        int runsConceded = updatedStats.optInt("bowl_runs", 0);
        int maidens = updatedStats.optInt("maidens", 0);
        
        int catches = updatedStats.optInt("catches", 0);
        int stumpings = updatedStats.optInt("stumpings", 0);
        int runOuts = updatedStats.optInt("runouts", 0);

        // API Call
        apiInterface.updatePlayerStats(
            teamName, playerName, matches, innings, runs, ballsFaced, highestScore,
            fifties, hundreds, 0, 0, wickets, ballsBowled, runsConceded, maidens, 
            catches, stumpings, runOuts
        ).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if(response.isSuccessful()){
                    Log.d("MYSQL_STATS", "Player stats successfully synced to your server!");
                }
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Log.e("MYSQL_ERROR", "Failed to sync stats: " + t.getMessage());
            }
        });
    }

    /* ================= TAB UI ================= */

    private void highlightTab(Button active) {
        resetTab(tabBat);
        resetTab(tabBowl);
        resetTab(tabField);
        active.setBackgroundResource(R.drawable.bg_segment_on);
        active.setTextColor(Color.parseColor("#0F172A"));
    }

    private void resetTab(Button btn) {
        btn.setBackgroundColor(Color.TRANSPARENT);
        btn.setTextColor(Color.parseColor("#64748B"));
    }

    /* ================= STAT CARD (compact 3-column tile) ================= */

    private void addStatCard(String title, String value) {
        float d = getResources().getDisplayMetrics().density;
        LinearLayout card = new LinearLayout(this);
        GridLayout.LayoutParams params = new GridLayout.LayoutParams();
        params.width = 0;
        params.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        params.setMargins((int) (4 * d), (int) (4 * d), (int) (4 * d), (int) (4 * d));
        card.setLayoutParams(params);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(12 * d);
        bg.setStroke((int) d, Color.parseColor("#E2E8F0"));
        card.setBackground(bg);
        card.setPadding((int) (6 * d), (int) (10 * d), (int) (6 * d), (int) (10 * d));

        TextView tvValue = new TextView(this);
        tvValue.setText(value);
        tvValue.setTextSize(17);
        tvValue.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvValue.setTextColor(Color.parseColor("#0F172A"));
        tvValue.setGravity(Gravity.CENTER);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextSize(11);
        tvTitle.setTextColor(Color.parseColor("#64748B"));
        tvTitle.setGravity(Gravity.CENTER);
        tvTitle.setPadding(0, (int) (2 * d), 0, 0);

        card.addView(tvValue);
        card.addView(tvTitle);
        gridStats.addView(card);
    }

    /* ================= BATTING ================= */

    private void loadBattingStats() {
        gridStats.removeAllViews();

        int matches = stats.optInt("matches", 0);
        int innings = stats.optInt("innings", 0);
        int runs = stats.optInt("runs", 0);
        int balls = stats.optInt("balls", 0);
        int notOut = stats.optInt("not_outs", 0);
        int outs = innings - notOut;

        double avg = outs > 0 ? (double) runs / outs : runs;
        double sr = balls > 0 ? ((double) runs / balls) * 100 : 0;

        addStatCard("Matches", String.valueOf(matches));
        addStatCard("Innings", String.valueOf(innings));
        addStatCard("Runs", String.valueOf(runs));
        addStatCard("Not Out", String.valueOf(notOut));
        addStatCard("Best", String.valueOf(stats.optInt("best_score", 0)));
        addStatCard("Average", String.format("%.2f", avg));
        addStatCard("Strike Rate", String.format("%.2f", sr));
        addStatCard("4s", String.valueOf(stats.optInt("fours", 0)));
        addStatCard("6s", String.valueOf(stats.optInt("sixes", 0)));
        addStatCard("30s", String.valueOf(stats.optInt("30s", 0)));
        addStatCard("50s", String.valueOf(stats.optInt("50s", 0)));
        addStatCard("100s", String.valueOf(stats.optInt("100s", 0)));
        addStatCard("Ducks", String.valueOf(stats.optInt("ducks", 0)));
    }

    /* ================= BOWLING ================= */

    private void loadBowlingStats() {
        gridStats.removeAllViews();

        int wickets = stats.optInt("wickets", 0);
        int runs = stats.optInt("bowl_runs", 0);
        double overs = stats.optDouble("overs", 0);

        double econ = overs > 0 ? runs / overs : 0;
        double avg = wickets > 0 ? (double) runs / wickets : 0;

        addStatCard("Matches", String.valueOf(stats.optInt("matches", 0)));
        addStatCard("Innings", String.valueOf(stats.optInt("bowl_innings", 0)));
        addStatCard("Overs", String.format("%.1f", overs));
        addStatCard("Maidens", String.valueOf(stats.optInt("maidens", 0)));
        addStatCard("Wickets", String.valueOf(wickets));
        addStatCard("Runs", String.valueOf(runs));
        addStatCard("Average", String.format("%.2f", avg));
        addStatCard("Economy", String.format("%.2f", econ));
        addStatCard("4 Wkts", String.valueOf(stats.optInt("4w", 0)));
        addStatCard("5 Wkts", String.valueOf(stats.optInt("5w", 0)));
    }

    /* ================= FIELDING ================= */

    private void loadFieldingStats() {
        gridStats.removeAllViews();

        addStatCard("Matches", String.valueOf(stats.optInt("matches", 0)));
        addStatCard("Catches", String.valueOf(stats.optInt("catches", 0)));
        addStatCard("Run Outs", String.valueOf(stats.optInt("runouts", 0)));
        addStatCard("Stumpings", String.valueOf(stats.optInt("stumpings", 0)));
    }
}
