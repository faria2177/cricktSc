package com.cricketscorez.proapp;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.cricketscorez.proapp.fcm.FcmScoreNotifier;
import java.util.ArrayList;

public class HomeActivity extends Activity {

    // Views
    private SwipeRefreshLayout swipeRefreshHome;
    private ScrollView rootScrollView;
    private TextView tvAppTitle, tvGreeting;
    private ImageView ivThemeIcon;
    // Modern dashboard extras
    private TextView tvHeroChip, tvSubStartNewMatch, tvSectionActions, tvRecentLabel, tvFooterHint;
    private TextView tvSubTournament, tvSubTeams, tvSubHistory, tvSubMatchSetting;
    private View heroPlayCircle, badgeTournament, badgeTeams, badgeHistory, badgeMatchSetting, badgeRecent;
    private ImageView ivRecentShare;
    private View btnTheme, btnAbout, btnShare;

    // Main Menu Pill Buttons
    private View btnStartNewMatch, btnTournament, btnTeams, btnHistory, btnMatchSetting;
    private TextView tvTitleStartNewMatch, tvTitleTournament, tvTitleTeams, tvTitleHistory, tvTitleMatchSetting;

    // Recent Match card (Minimal / Discrete)
    private View cardRecentMatch, btnRecentShare;
    private TextView tvRecentTeams, tvRecentScore, tvRecentResult;

    private MatchData latestMatchData = null;

    // ─────────────────────────────────────────────────────────────────────────
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        // Android 13+ notification permission
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(
                    new String[]{"android.permission.POST_NOTIFICATIONS"}, 101);
            }
        }

        bindViews();
        setupListeners();
        setupSwipeRefresh();
        applyThemeToUI();

        // ── Gmail cloud sync: ডেটা বদলালে ব্যাকআপ + লগইনের পর রিস্টোর চেক ──
        // আপডেট চেক হয় প্রতিবার হোমে ফিরলে (CricketScorezApp → onActivityResumed)
        CloudSync.startAutoBackup(this);
        CloudSync.checkOnLogin(this,
                (cloudAt, useCloud, keepLocal) -> {
                    if (isFinishing()) return;
                    String when = new java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault())
                            .format(new java.util.Date(cloudAt));
                    new android.app.AlertDialog.Builder(this)
                            .setTitle("Cloud backup found")
                            .setMessage("Your Google account has a backup from " + when + ", and this phone also has data.\n\n"
                                    + "• Restore from cloud: replace this phone's data with the backup\n"
                                    + "• Keep this phone's data: overwrite the cloud backup")
                            .setCancelable(false)
                            .setPositiveButton("Restore", (d, w) -> useCloud.run())
                            .setNegativeButton("Keep phone data", (d, w) -> keepLocal.run())
                            .show();
                },
                (ok, msg) -> {
                    if (isFinishing()) return;
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                    if (ok) recreate();
                });
    }

    private void bindViews() {
        swipeRefreshHome       = findViewById(R.id.swipeRefreshHome);
        rootScrollView         = findViewById(R.id.rootScrollView);
        tvAppTitle             = findViewById(R.id.tvAppTitle);
        tvGreeting             = findViewById(R.id.tvGreeting);
        btnTheme               = findViewById(R.id.btnTheme);
        ivThemeIcon            = findViewById(R.id.ivThemeIcon);
        tvHeroChip             = findViewById(R.id.tvHeroChip);
        tvSubStartNewMatch     = findViewById(R.id.tvSubStartNewMatch);
        tvSectionActions       = findViewById(R.id.tvSectionActions);
        tvRecentLabel          = findViewById(R.id.tvRecentLabel);
        tvFooterHint           = findViewById(R.id.tvFooterHint);
        tvSubTournament        = findViewById(R.id.tvSubTournament);
        tvSubTeams             = findViewById(R.id.tvSubTeams);
        tvSubHistory           = findViewById(R.id.tvSubHistory);
        tvSubMatchSetting      = findViewById(R.id.tvSubMatchSetting);
        heroPlayCircle         = findViewById(R.id.heroPlayCircle);
        badgeTournament        = findViewById(R.id.badgeTournament);
        badgeTeams             = findViewById(R.id.badgeTeams);
        badgeHistory           = findViewById(R.id.badgeHistory);
        badgeMatchSetting      = findViewById(R.id.badgeMatchSetting);
        badgeRecent            = findViewById(R.id.badgeRecent);
        ivRecentShare          = findViewById(R.id.ivRecentShare);
        btnAbout               = findViewById(R.id.btnAbout);
        btnShare               = findViewById(R.id.btnShare);

        btnStartNewMatch       = findViewById(R.id.btnStartNewMatch);
        tvTitleStartNewMatch   = findViewById(R.id.tvTitleStartNewMatch);

        btnTournament          = findViewById(R.id.btnTournament);
        tvTitleTournament      = findViewById(R.id.tvTitleTournament);

        btnTeams               = findViewById(R.id.btnTeams);
        tvTitleTeams           = findViewById(R.id.tvTitleTeams);

        btnHistory             = findViewById(R.id.btnHistory);
        tvTitleHistory         = findViewById(R.id.tvTitleHistory);

        btnMatchSetting        = findViewById(R.id.btnMatchSetting);
        tvTitleMatchSetting    = findViewById(R.id.tvTitleMatchSetting);

        cardRecentMatch        = findViewById(R.id.cardRecentMatch);
        btnRecentShare         = findViewById(R.id.btnRecentShare);
        tvRecentTeams          = findViewById(R.id.tvRecentTeams);
        tvRecentScore          = findViewById(R.id.tvRecentScore);
        tvRecentResult         = findViewById(R.id.tvRecentResult);
    }

    private void setupSwipeRefresh() {
        if (swipeRefreshHome == null) return;
        swipeRefreshHome.setColorSchemeColors(
                Color.parseColor("#2563EB"),
                Color.parseColor("#10B981"),
                Color.parseColor("#F59E0B")
        );
        swipeRefreshHome.setOnRefreshListener(() -> {
            // Refresh scores and recent match data
            loadRecentMatch();

            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (swipeRefreshHome != null) {
                    swipeRefreshHome.setRefreshing(false);
                }
                Toast.makeText(this, "Match scores refreshed", Toast.LENGTH_SHORT).show();
            }, 800);
        });
    }

    private void setupListeners() {
        // 1. Start New Match
        if (btnStartNewMatch != null) {
            btnStartNewMatch.setOnClickListener(v ->
                startActivity(new Intent(this, MatchSettingsActivity.class)));
        }

        // 2. Tournament
        if (btnTournament != null) {
            btnTournament.setOnClickListener(v ->
                startActivity(new Intent(this, TournamentMenuActivity.class)));
        }

        // 3. Teams
        if (btnTeams != null) {
            btnTeams.setOnClickListener(v ->
                startActivity(new Intent(this, TeamManagerActivity.class)));
        }

        // 4. Match History
        if (btnHistory != null) {
            btnHistory.setOnClickListener(v ->
                startActivity(new Intent(this, MatchHistoryActivity.class)));
        }

        // 4b. Test Match
        View btnTestMatch = findViewById(R.id.btnTestMatch);
        if (btnTestMatch != null) btnTestMatch.setOnClickListener(v -> TestMatchMenu.show(this));

        // 5. Match Setting (Opens App & Match Settings)
        if (btnMatchSetting != null) {
            btnMatchSetting.setOnClickListener(v -> SettingsSheet.show(this));
        }

        // Top Utility Buttons
        if (btnTheme != null) {
            btnTheme.setOnClickListener(v -> showThemeDialog());
        }

        if (btnAbout != null) {
            btnAbout.setOnClickListener(v -> SettingsSheet.show(this));
        }

        // Top Share Button
        if (btnShare != null) {
            btnShare.setOnClickListener(v -> handleShareAction());
        }

        // Quick Share in Recent Match Card
        if (btnRecentShare != null) {
            btnRecentShare.setOnClickListener(v -> handleShareAction());
        }

        // Recent Match Tap
        if (cardRecentMatch != null) {
            cardRecentMatch.setOnClickListener(v -> {
                if (latestMatchData != null) {
                    Intent intent = new Intent(this, ScorecardActivity.class);
                    intent.putExtra("MATCH_DATA", latestMatchData);
                    intent.putExtra("IS_SUMMARY", true);
                    startActivity(intent);
                } else {
                    startActivity(new Intent(this, MatchSettingsActivity.class));
                }
            });
        }
    }

    private void handleShareAction() {
        if (latestMatchData != null) {
            MatchShareManager.showShareDialog(this, latestMatchData);
            return;
        }

        // Try getting latest from match history or active live match
        ArrayList<MatchData> matches = DataManager.getAllMatches(this);
        if (matches != null && !matches.isEmpty()) {
            latestMatchData = matches.get(0);
            MatchShareManager.showShareDialog(this, latestMatchData);
            return;
        }

        // Check if there is an active auto-saved match in Room
        com.cricketscorez.proapp.room.LiveMatchProgressRepository.getLatestActiveMatch(this, new com.cricketscorez.proapp.room.LiveMatchProgressRepository.OnMatchLoadedCallback() {
            @Override
            public void onLoaded(MatchData matchData) {
                latestMatchData = matchData;
                MatchShareManager.showShareDialog(HomeActivity.this, matchData);
            }

            @Override
            public void onNotFound() {
                Toast.makeText(HomeActivity.this, "No match results available to share. Play or start a match first!", Toast.LENGTH_SHORT).show();
            }
        });
    }

    // ─────────────────────────────────────────────────────────────────────────
    // DYNAMIC LIVE THEME APPLICATION
    // ─────────────────────────────────────────────────────────────────────────
    public void applyThemeToUI() {
        ThemeManager.applyStatusBar(this);

        int primaryText   = ThemeManager.getPrimaryTextColor(this);
        int secondaryText = ThemeManager.getSecondaryTextColor(this);
        int mutedText     = ThemeManager.getMutedTextColor(this);
        int accent        = ThemeManager.getAccentColor(this);
        boolean isDark    = ThemeManager.isDarkVariant(this);
        String theme      = ThemeManager.getResolvedTheme(this);

        if (rootScrollView != null) rootScrollView.setBackground(ThemeManager.getCanvasBackground(this));

        // Header
        if (tvAppTitle != null) tvAppTitle.setTextColor(primaryText);
        if (tvGreeting != null) {
            tvGreeting.setText(getGreetingText());
            tvGreeting.setTextColor(mutedText);
        }
        if (ivThemeIcon != null) ivThemeIcon.setImageResource(isDark ? R.drawable.ic_ui_moon : R.drawable.ic_ui_sun);
        styleCircleButton(btnTheme, primaryText);
        styleCircleButton(btnShare, primaryText);
        styleCircleButton(btnAbout, primaryText);
        styleCircleButton(btnRecentShare, primaryText);

        // Hero CTA — theme-tinted gradient
        int[] heroColors;
        switch (theme) {
            case ThemeManager.THEME_NAVY:    heroColors = new int[]{Color.parseColor("#1D4ED8"), Color.parseColor("#0EA5E9")}; break;
            case ThemeManager.THEME_EMERALD: heroColors = new int[]{Color.parseColor("#047857"), Color.parseColor("#14B8A6")}; break;
            case ThemeManager.THEME_LIGHT:   heroColors = new int[]{Color.parseColor("#2563EB"), Color.parseColor("#4F46E5")}; break;
            default:                         heroColors = new int[]{Color.parseColor("#1E40AF"), Color.parseColor("#4338CA")}; break;
        }
        if (btnStartNewMatch != null) {
            GradientDrawable hero = new GradientDrawable(GradientDrawable.Orientation.TL_BR, heroColors);
            hero.setCornerRadius(dp(24));
            btnStartNewMatch.setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(Color.parseColor("#33FFFFFF")), hero, null));
        }
        if (heroPlayCircle != null) {
            GradientDrawable c = new GradientDrawable();
            c.setShape(GradientDrawable.OVAL);
            c.setColor(Color.parseColor("#2EFFFFFF"));
            c.setStroke(dp(1), Color.parseColor("#55FFFFFF"));
            heroPlayCircle.setBackground(c);
        }
        if (tvHeroChip != null) {
            GradientDrawable chip = new GradientDrawable();
            chip.setCornerRadius(dp(20));
            chip.setColor(Color.parseColor("#2EFFFFFF"));
            tvHeroChip.setBackground(chip);
        }

        // Section labels & footer
        if (tvSectionActions != null) tvSectionActions.setTextColor(mutedText);
        if (tvRecentLabel != null)    tvRecentLabel.setTextColor(mutedText);
        if (tvFooterHint != null)     tvFooterHint.setTextColor(mutedText);

        // Quick action tiles
        styleTile(btnTournament,   badgeTournament,   tvTitleTournament,   tvSubTournament,   Color.parseColor("#F59E0B"), primaryText, secondaryText);
        styleTile(btnTeams,        badgeTeams,        tvTitleTeams,        tvSubTeams,        Color.parseColor("#3B82F6"), primaryText, secondaryText);
        styleTile(btnHistory,      badgeHistory,      tvTitleHistory,      tvSubHistory,      Color.parseColor("#8B5CF6"), primaryText, secondaryText);
        styleTile(btnMatchSetting, badgeMatchSetting, tvTitleMatchSetting, tvSubMatchSetting, Color.parseColor("#14B8A6"), primaryText, secondaryText);

        // Recent match card
        if (cardRecentMatch != null) cardRecentMatch.setBackground(ThemeManager.getCardBackground(this, true));
        if (badgeRecent != null)     badgeRecent.setBackground(makeBadge(accent));
        if (tvRecentTeams != null)   tvRecentTeams.setTextColor(primaryText);
        if (tvRecentScore != null)   tvRecentScore.setTextColor(secondaryText);
        if (tvRecentResult != null)  tvRecentResult.setTextColor(accent);
    }

    private void styleTile(View tile, View badge, TextView title, TextView sub, int color, int primaryText, int secondaryText) {
        if (tile != null)  tile.setBackground(ThemeManager.getCardBackground(this, true));
        if (badge != null) badge.setBackground(makeBadge(color));
        if (title != null) title.setTextColor(primaryText);
        if (sub != null)   sub.setTextColor(secondaryText);
    }

    private GradientDrawable makeBadge(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(14));
        g.setColor((color & 0x00FFFFFF) | 0x24000000); // ~14% alpha tint
        return g;
    }

    private void styleCircleButton(View btn, int iconColor) {
        if (btn == null) return;
        Drawable bg = ThemeManager.getCardBackground(this, true);
        if (bg instanceof android.graphics.drawable.RippleDrawable) {
            Drawable inner = ((android.graphics.drawable.RippleDrawable) bg).getDrawable(0);
            if (inner instanceof GradientDrawable) ((GradientDrawable) inner).setCornerRadius(dp(14));
        }
        btn.setBackground(bg);
        if (btn instanceof ViewGroup && ((ViewGroup) btn).getChildCount() > 0
                && ((ViewGroup) btn).getChildAt(0) instanceof ImageView) {
            ((ImageView) ((ViewGroup) btn).getChildAt(0)).setColorFilter(iconColor);
        }
    }

    private String getGreetingText() {
        int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        if (h >= 5 && h < 12)  return "Good morning";
        if (h >= 12 && h < 17) return "Good afternoon";
        if (h >= 17 && h < 21) return "Good evening";
        return "Welcome back";
    }

    // ─────────────────────────────────────────────────────────────────────────
    @Override
    protected void onResume() {
        super.onResume();
        applyThemeToUI();
        loadRecentMatch();
    }

    // ─────────────────────────────────────────────────────────────────────────
    private void loadRecentMatch() {
        if (cardRecentMatch == null) return;
        try {
            ArrayList<MatchData> matches = DataManager.getAllMatches(this);
            if (matches != null && !matches.isEmpty()) {
                latestMatchData = matches.get(0);
                cardRecentMatch.setVisibility(View.VISIBLE);
                if (tvRecentLabel != null) tvRecentLabel.setVisibility(View.VISIBLE);

                if (tvRecentTeams != null) {
                    String t1 = latestMatchData.team1Name != null ? latestMatchData.team1Name : "Team 1";
                    String t2 = latestMatchData.team2Name != null ? latestMatchData.team2Name : "Team 2";
                    tvRecentTeams.setText(t1 + " vs " + t2);
                }

                if (tvRecentScore != null) {
                    String sc1 = latestMatchData.scoreInn1, ov1 = latestMatchData.oversInn1;
                    boolean has1 = sc1 != null && !sc1.trim().isEmpty();
                    if (!has1 && !latestMatchData.isSecondInnings) {
                        // প্রথম ইনিংস চলাকালীন scoreInn1 খালি থাকে — চলমান স্কোর দেখানো
                        sc1 = latestMatchData.getScoreString();
                        ov1 = latestMatchData.getOversString();
                        has1 = sc1 != null && !sc1.trim().isEmpty();
                    }
                    String line = has1
                            ? sc1 + " (" + ((ov1 != null && !ov1.trim().isEmpty()) ? ov1 : "0") + " ov)"
                            : "Not started yet";
                    if (latestMatchData.isSecondInnings) {
                        line += "  •  " + latestMatchData.getScoreString() + " (" + latestMatchData.getOversString() + " ov)";
                    }
                    tvRecentScore.setText(line);
                }

                if (tvRecentResult != null) {
                    if (latestMatchData.matchStatus != null && !latestMatchData.matchStatus.isEmpty()) {
                        tvRecentResult.setText(latestMatchData.matchStatus);
                    } else {
                        tvRecentResult.setText("View scorecard ›");
                    }
                }
            } else {
                latestMatchData = null;
                cardRecentMatch.setVisibility(View.GONE);
                if (tvRecentLabel != null) tvRecentLabel.setVisibility(View.GONE);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // DYNAMIC THEME SELECTOR DIALOG
    // ─────────────────────────────────────────────────────────────────────────
    void showThemeDialog() {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setDimAmount(0.65f);
        }

        boolean isDark = ThemeManager.isDarkVariant(this);
        int dialogBgColor = isDark ? Color.parseColor("#111620") : Color.parseColor("#FFFFFF");
        int dialogBorderColor = isDark ? Color.parseColor("#222C3D") : Color.parseColor("#E2E8F0");
        int headerBgColor = isDark ? Color.parseColor("#17202E") : Color.parseColor("#F8FAFC");
        int textColorPrimary = isDark ? Color.parseColor("#F8FAFC") : Color.parseColor("#0F172A");
        int textColorSecondary = isDark ? Color.parseColor("#94A3B8") : Color.parseColor("#64748B");

        // Root
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable rootBg = new GradientDrawable();
        rootBg.setColor(dialogBgColor);
        rootBg.setCornerRadius(dp(24));
        rootBg.setStroke(dp(1), dialogBorderColor);
        root.setBackground(rootBg);
        root.setClipToOutline(true);

        // ── Header bar ───────────────────────────────────────────
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER);
        header.setPadding(dp(20), dp(20), dp(20), dp(16));
        GradientDrawable hdrBg = new GradientDrawable();
        hdrBg.setColor(headerBgColor);
        hdrBg.setCornerRadii(new float[]{dp(24), dp(24), dp(24), dp(24), 0, 0, 0, 0});
        header.setBackground(hdrBg);

        header.addView(UiIcons.badge(this, R.drawable.ic_ui_palette, Color.parseColor("#8B5CF6"), 52, 26, 16));

        TextView tvHdrTitle = new TextView(this);
        tvHdrTitle.setText("App Theme");
        tvHdrTitle.setTextSize(18);
        tvHdrTitle.setTypeface(null, Typeface.BOLD);
        tvHdrTitle.setTextColor(textColorPrimary);
        tvHdrTitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams htLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        htLp.setMargins(0, dp(4), 0, dp(2));
        tvHdrTitle.setLayoutParams(htLp);
        header.addView(tvHdrTitle);

        TextView tvHdrSub = new TextView(this);
        tvHdrSub.setText("Select your visual preference");
        tvHdrSub.setTextSize(12);
        tvHdrSub.setTextColor(textColorSecondary);
        tvHdrSub.setGravity(Gravity.CENTER);
        header.addView(tvHdrSub);

        root.addView(header);

        // ── Theme options list ─────────────────────────────────────────
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(16), dp(16), dp(12));

        String currentKey = ThemeManager.getSavedTheme(this);

        String[][] themeList = {
            {ThemeManager.THEME_LIGHT,   "sun", "Clean Light (Default)", "Crisp white & pastel sky"},
            {ThemeManager.THEME_DARK,    "moon", "Executive Dark",        "Slate & matte charcoal"},
            {ThemeManager.THEME_EMERALD, "leaf", "Midnight Emerald",      "Deep stadium forest green"},
            {ThemeManager.THEME_NAVY,    "waves", "Royal Navy",            "Executive deep ocean blue"},
            {ThemeManager.THEME_SYSTEM,  "phone", "System Default",        "Clean Light / OS Mode"}
        };

        for (String[] th : themeList) {
            String key = th[0], icon = th[1], title = th[2], sub = th[3];
            boolean isSelected = currentKey.equals(key);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(12), dp(14), dp(12));
            row.setClickable(true);
            row.setFocusable(true);

            GradientDrawable rowBg = new GradientDrawable();
            rowBg.setCornerRadius(dp(14));
            if (isSelected) {
                rowBg.setColor(isDark ? Color.parseColor("#1B2738") : Color.parseColor("#EFF6FF"));
                rowBg.setStroke(dp(2), Color.parseColor("#3B82F6"));
            } else {
                rowBg.setColor(isDark ? Color.parseColor("#161D2A") : Color.parseColor("#F8FAFC"));
                rowBg.setStroke(dp(1), isDark ? Color.parseColor("#222C3D") : Color.parseColor("#E2E8F0"));
            }
            row.setBackground(rowBg);

            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowLp.setMargins(0, 0, 0, dp(8));
            row.setLayoutParams(rowLp);

            // Icon bubble
            LinearLayout iconBubble = new LinearLayout(this);
            iconBubble.setGravity(Gravity.CENTER);
            GradientDrawable ibBg = new GradientDrawable();
            ibBg.setShape(GradientDrawable.OVAL);
            int icoRes, icoColor;
            switch (icon) {
                case "sun":   icoRes = R.drawable.ic_ui_sun;        icoColor = Color.parseColor("#F59E0B"); break;
                case "moon":  icoRes = R.drawable.ic_ui_moon;       icoColor = Color.parseColor("#6366F1"); break;
                case "leaf":  icoRes = R.drawable.ic_ui_leaf;       icoColor = Color.parseColor("#10B981"); break;
                case "waves": icoRes = R.drawable.ic_ui_waves;      icoColor = Color.parseColor("#3B82F6"); break;
                default:      icoRes = R.drawable.ic_ui_smartphone; icoColor = Color.parseColor("#64748B"); break;
            }
            ibBg.setShape(GradientDrawable.RECTANGLE);
            ibBg.setCornerRadius(dp(12));
            ibBg.setColor((icoColor & 0x00FFFFFF) | (isSelected ? 0x38000000 : 0x22000000));
            iconBubble.setBackground(ibBg);
            LinearLayout.LayoutParams ibLp = new LinearLayout.LayoutParams(dp(40), dp(40));
            ibLp.setMargins(0, 0, dp(12), 0);
            iconBubble.setLayoutParams(ibLp);
            iconBubble.addView(UiIcons.image(this, icoRes, icoColor, 20));
            row.addView(iconBubble);

            // Text column
            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView tvTitle = new TextView(this);
            tvTitle.setText(title);
            tvTitle.setTextSize(14);
            tvTitle.setTypeface(null, Typeface.BOLD);
            tvTitle.setTextColor(isSelected ? (isDark ? Color.parseColor("#93C5FD") : Color.parseColor("#1D4ED8")) : textColorPrimary);
            TextView tvSub = new TextView(this);
            tvSub.setText(sub);
            tvSub.setTextSize(11);
            tvSub.setTextColor(textColorSecondary);
            textCol.addView(tvTitle);
            textCol.addView(tvSub);
            row.addView(textCol);

            // Selected checkmark
            if (isSelected) {
                android.widget.FrameLayout checkDot = new android.widget.FrameLayout(this);
                GradientDrawable cdBg = new GradientDrawable();
                cdBg.setShape(GradientDrawable.OVAL);
                cdBg.setColor(Color.parseColor("#2563EB"));
                checkDot.setBackground(cdBg);
                android.widget.FrameLayout.LayoutParams ckLp = new android.widget.FrameLayout.LayoutParams(dp(14), dp(14));
                ckLp.gravity = Gravity.CENTER;
                android.widget.ImageView ivCheck = new android.widget.ImageView(this);
                ivCheck.setImageResource(R.drawable.ic_ui_check);
                ivCheck.setColorFilter(Color.WHITE);
                checkDot.addView(ivCheck, ckLp);
                checkDot.setLayoutParams(new LinearLayout.LayoutParams(dp(24), dp(24)));
                row.addView(checkDot);
            }

            row.setOnClickListener(v -> {
                ThemeManager.setTheme(this, key);
                applyThemeToUI();
                dialog.dismiss();
                Toast.makeText(this, title + " applied", Toast.LENGTH_SHORT).show();
            });

            body.addView(row);
        }

        // Cancel button
        LinearLayout btnCancel = new LinearLayout(this);
        btnCancel.setGravity(Gravity.CENTER);
        btnCancel.setPadding(0, dp(12), 0, dp(12));
        btnCancel.setClickable(true);
        btnCancel.setFocusable(true);
        GradientDrawable cancelBg = new GradientDrawable();
        cancelBg.setColor(isDark ? Color.parseColor("#161D2A") : Color.parseColor("#F1F5F9"));
        cancelBg.setCornerRadius(dp(12));
        cancelBg.setStroke(dp(1), isDark ? Color.parseColor("#222C3D") : Color.parseColor("#CBD5E1"));
        btnCancel.setBackground(cancelBg);
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cancelLp.setMargins(0, dp(4), 0, dp(8));
        btnCancel.setLayoutParams(cancelLp);
        TextView tvCancel = new TextView(this);
        tvCancel.setText("Cancel");
        tvCancel.setTextSize(13);
        tvCancel.setTextColor(textColorSecondary);
        tvCancel.setTypeface(null, Typeface.BOLD);
        btnCancel.addView(tvCancel);
        btnCancel.setOnClickListener(v -> dialog.dismiss());
        body.addView(btnCancel);

        root.addView(body);

        dialog.setContentView(root);
        if (dialog.getWindow() != null) {
            int w = (int)(getResources().getDisplayMetrics().widthPixels * 0.88f);
            dialog.getWindow().setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // ABOUT DIALOG
    // ─────────────────────────────────────────────────────────────────────────
    void showAboutDialog() {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setDimAmount(0.65f);
        }

        boolean isDark = ThemeManager.isDarkVariant(this);
        int dialogBgColor = isDark ? Color.parseColor("#111620") : Color.parseColor("#FFFFFF");
        int dialogBorderColor = isDark ? Color.parseColor("#222C3D") : Color.parseColor("#E2E8F0");
        int textColorPrimary = isDark ? Color.parseColor("#F8FAFC") : Color.parseColor("#0F172A");
        int textColorSecondary = isDark ? Color.parseColor("#94A3B8") : Color.parseColor("#64748B");

        // Root card
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable rootBg = new GradientDrawable();
        rootBg.setColor(dialogBgColor);
        rootBg.setCornerRadius(dp(26));
        rootBg.setStroke(dp(1), dialogBorderColor);
        root.setBackground(rootBg);
        root.setClipToOutline(true);

        // Hero banner
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setGravity(Gravity.CENTER);
        hero.setPadding(dp(24), dp(28), dp(24), dp(20));
        GradientDrawable heroBg = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            isDark ? new int[]{Color.parseColor("#162235"), Color.parseColor("#101724")}
                   : new int[]{Color.parseColor("#EFF6FF"), Color.parseColor("#DBEAFE")});
        heroBg.setCornerRadii(new float[]{dp(26), dp(26), dp(26), dp(26), 0, 0, 0, 0});
        hero.setBackground(heroBg);

        // Logo ring
        LinearLayout logoRing = new LinearLayout(this);
        logoRing.setGravity(Gravity.CENTER);
        GradientDrawable ringBg = new GradientDrawable();
        ringBg.setShape(GradientDrawable.OVAL);
        ringBg.setColor(isDark ? Color.parseColor("#1E293B") : Color.parseColor("#FFFFFF"));
        ringBg.setStroke(dp(2), isDark ? Color.parseColor("#38BDF8") : Color.parseColor("#3B82F6"));
        logoRing.setBackground(ringBg);
        LinearLayout.LayoutParams ringLp = new LinearLayout.LayoutParams(dp(76), dp(76));
        ringLp.gravity = Gravity.CENTER_HORIZONTAL;
        logoRing.setLayoutParams(ringLp);
        logoRing.addView(UiIcons.image(this, R.drawable.ic_ui_cricket,
                isDark ? Color.parseColor("#38BDF8") : Color.parseColor("#2563EB"), 36));
        hero.addView(logoRing);

        // App name
        TextView tvAppName = new TextView(this);
        tvAppName.setText("CricketScorez Pro");
        tvAppName.setTextSize(20);
        tvAppName.setTypeface(null, Typeface.BOLD);
        tvAppName.setTextColor(textColorPrimary);
        tvAppName.setGravity(Gravity.CENTER);
        tvAppName.setLetterSpacing(0.02f);
        LinearLayout.LayoutParams anLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        anLp.setMargins(0, dp(12), 0, dp(4));
        tvAppName.setLayoutParams(anLp);
        hero.addView(tvAppName);

        // PRO badge
        TextView tvBadge = new TextView(this);
        tvBadge.setText("PRO EDITION");
        UiIcons.setStart(tvBadge, R.drawable.ic_ui_crown, Color.parseColor("#10B981"), 12, 6);
        tvBadge.setTextSize(10);
        tvBadge.setTypeface(null, Typeface.BOLD);
        tvBadge.setTextColor(Color.parseColor("#10B981"));
        tvBadge.setLetterSpacing(0.12f);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(isDark ? Color.parseColor("#0F291E") : Color.parseColor("#DCFCE7"));
        badgeBg.setStroke(dp(1), Color.parseColor("#10B981"));
        badgeBg.setCornerRadius(dp(20));
        tvBadge.setBackground(badgeBg);
        tvBadge.setPadding(dp(10), dp(4), dp(10), dp(4));
        LinearLayout.LayoutParams bdgLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bdgLp.setMargins(0, 0, 0, dp(8));
        tvBadge.setLayoutParams(bdgLp);
        hero.addView(tvBadge);

        // Creator info: Created by Md Jahidul Islam, CBD
        TextView tvCreator = new TextView(this);
        tvCreator.setText("Created by Md Jahidul Islam, CBD");
        tvCreator.setTextSize(13);
        tvCreator.setTypeface(null, Typeface.BOLD);
        tvCreator.setTextColor(textColorPrimary);
        tvCreator.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams crLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        crLp.setMargins(0, dp(2), 0, dp(6));
        tvCreator.setLayoutParams(crLp);
        hero.addView(tvCreator);

        root.addView(hero);

        // Close button
        LinearLayout btnClose = new LinearLayout(this);
        btnClose.setGravity(Gravity.CENTER);
        btnClose.setPadding(0, dp(14), 0, dp(14));
        btnClose.setClickable(true);
        btnClose.setFocusable(true);
        GradientDrawable closeBg = new GradientDrawable();
        closeBg.setColor(isDark ? Color.parseColor("#1D4ED8") : Color.parseColor("#2563EB"));
        closeBg.setCornerRadius(dp(14));
        btnClose.setBackground(closeBg);
        LinearLayout.LayoutParams clLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clLp.setMargins(dp(20), dp(16), dp(20), dp(20));
        btnClose.setLayoutParams(clLp);
        TextView tvClose = new TextView(this);
        tvClose.setText("Done");
        tvClose.setTextSize(14);
        tvClose.setTextColor(Color.WHITE);
        tvClose.setTypeface(null, Typeface.BOLD);
        btnClose.addView(tvClose);
        btnClose.setOnClickListener(v -> dialog.dismiss());
        root.addView(btnClose);

        // Version + Check for updates (সবসময়)
        TextView tvUpdate = new TextView(this);
        UiIcons.setInline(tvUpdate, R.drawable.ic_ui_download,
                isDark ? Color.parseColor("#60A5FA") : Color.parseColor("#2563EB"), 16,
                "Check for updates  ·  v" + AppUpdater.installedVersionName(this));
        tvUpdate.setTextSize(13);
        tvUpdate.setTypeface(null, Typeface.BOLD);
        tvUpdate.setTextColor(isDark ? Color.parseColor("#60A5FA") : Color.parseColor("#2563EB"));
        tvUpdate.setGravity(Gravity.CENTER);
        tvUpdate.setPadding(0, dp(4), 0, dp(12));
        tvUpdate.setOnClickListener(v -> { dialog.dismiss(); AppUpdater.manualCheck(this); });
        root.addView(tvUpdate);

        // Signed-in account + Sign out (শুধু লগইন করা থাকলে)
        com.google.firebase.auth.FirebaseUser fbUser = null;
        try { fbUser = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser(); } catch (Exception ignored) {}
        if (fbUser != null) {
            String who = fbUser.getEmail() != null ? fbUser.getEmail()
                    : (fbUser.getDisplayName() != null ? fbUser.getDisplayName() : "Signed in");
            clLp.setMargins(dp(20), dp(16), dp(20), dp(8));
            btnClose.setLayoutParams(clLp);

            TextView tvAccount = new TextView(this);
            long last = CloudSync.lastSyncTime(this);
            String lastTxt = last > 0
                    ? new java.text.SimpleDateFormat("dd MMM, hh:mm a", java.util.Locale.getDefault()).format(new java.util.Date(last))
                    : "Never";
            tvAccount.setText("Signed in as " + who + "\nCloud backup: " + lastTxt);
            tvAccount.setTextSize(12);
            tvAccount.setTextColor(isDark ? Color.parseColor("#94A3B8") : Color.parseColor("#64748B"));
            tvAccount.setGravity(Gravity.CENTER);
            tvAccount.setPadding(dp(20), dp(4), dp(20), 0);
            root.addView(tvAccount);

            TextView tvSignOut = new TextView(this);
            UiIcons.setInline(tvSignOut, R.drawable.ic_ui_logout, Color.parseColor("#DC2626"), 16, "Sign out");
            tvSignOut.setTextSize(14);
            tvSignOut.setTypeface(null, Typeface.BOLD);
            tvSignOut.setTextColor(Color.parseColor("#DC2626"));
            tvSignOut.setGravity(Gravity.CENTER);
            tvSignOut.setPadding(0, dp(10), 0, dp(18));
            tvSignOut.setOnClickListener(v -> {
                dialog.dismiss();
                // শেষ পরিবর্তনগুলো ব্যাকআপ করে তারপর sign out
                // নেট না থাকলে ব্যাকআপের অপেক্ষায় আটকে না থেকে ৪ সেকেন্ড পর sign out
                final java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean(false);
                final Runnable go = () -> { if (!done.getAndSet(true) && !isFinishing()) doSignOut(); };
                CloudSync.backupAll(this, (ok, msg) -> go.run());
                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(go, 4000);
            });
            root.addView(tvSignOut);
            // Backup now — Sign out-এর উপরে
            TextView tvBackup = new TextView(this);
            UiIcons.setInline(tvBackup, R.drawable.ic_ui_upload, isDark ? Color.parseColor("#60A5FA") : Color.parseColor("#2563EB"), 16, "Backup now");
            tvBackup.setTextSize(14);
            tvBackup.setTypeface(null, Typeface.BOLD);
            tvBackup.setTextColor(isDark ? Color.parseColor("#60A5FA") : Color.parseColor("#2563EB"));
            tvBackup.setGravity(Gravity.CENTER);
            tvBackup.setPadding(0, dp(10), 0, 0);
            tvBackup.setOnClickListener(v -> {
                tvBackup.setEnabled(false);
                tvBackup.setText("Backing up…");
                CloudSync.setBackupEnabled(this, true);
                CloudSync.backupAll(this, (ok, msg) -> {
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                    if (dialog.isShowing()) dialog.dismiss();
                });
            });
            root.addView(tvBackup, root.indexOfChild(tvSignOut));
        } else {
            // অতিথি — Google দিয়ে সংযোগ করলে ক্লাউড ব্যাকআপ চালু হয়
            TextView tvSignIn = new TextView(this);
            UiIcons.setInline(tvSignIn, R.drawable.ic_ui_user, isDark ? Color.parseColor("#60A5FA") : Color.parseColor("#2563EB"), 16, "Connect with Google");
            tvSignIn.setTextSize(14);
            tvSignIn.setTypeface(null, Typeface.BOLD);
            tvSignIn.setTextColor(isDark ? Color.parseColor("#60A5FA") : Color.parseColor("#2563EB"));
            tvSignIn.setGravity(Gravity.CENTER);
            tvSignIn.setPadding(0, dp(6), 0, dp(18));
            tvSignIn.setOnClickListener(v -> {
                dialog.dismiss();
                SplashActivity.setGuest(this, false);
                Intent si = new Intent(this, SplashActivity.class);
                si.putExtra(SplashActivity.EXTRA_SIGN_IN, true);
                si.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(si);
                finish();
            });
            root.addView(tvSignIn);
        }

        dialog.setContentView(root);
        if (dialog.getWindow() != null) {
            int w = (int)(getResources().getDisplayMetrics().widthPixels * 0.88f);
            dialog.getWindow().setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    void doSignOut() {
        CloudSync.onSignOut(this);
        try { com.google.firebase.auth.FirebaseAuth.getInstance().signOut(); } catch (Exception ignored) {}
        // Google অ্যাকাউন্ট বাছাইয়ের অবস্থাও রিসেট — পরের বার অন্য অ্যাকাউন্ট বাছা যাবে
        try {
            androidx.credentials.CredentialManager.create(this).clearCredentialStateAsync(
                    new androidx.credentials.ClearCredentialStateRequest(),
                    new android.os.CancellationSignal(),
                    androidx.core.content.ContextCompat.getMainExecutor(this),
                    new androidx.credentials.CredentialManagerCallback<Void, androidx.credentials.exceptions.ClearCredentialException>() {
                        @Override public void onResult(Void r) {}
                        @Override public void onError(androidx.credentials.exceptions.ClearCredentialException e) {}
                    });
        } catch (Exception ignored) {}
        SplashActivity.setGuest(this, false);
        Intent i = new Intent(this, SplashActivity.class);
        i.putExtra(SplashActivity.EXTRA_SIGN_IN, true);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // EXIT CONFIRMATION DIALOG (Are you sure you want to exit?)
    // ─────────────────────────────────────────────────────────────────────────
    @Override
    public void onBackPressed() {
        ExitDialogHelper.show(this);
    }

    private int dp(int value) {
        return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
