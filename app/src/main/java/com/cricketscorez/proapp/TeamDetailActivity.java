package com.cricketscorez.proapp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

// ── Retrofit Imports ──────────────────────────────────────────────
import com.cricketscorez.proapp.api.ApiClient;
import com.cricketscorez.proapp.api.ApiInterface;
import com.cricketscorez.proapp.models.Player;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class TeamDetailActivity extends Activity {

    private TextView           tvTeamName;
    private TextView           tvPlayerCount;
    private LinearLayout       layoutEmpty;
    private ListView           listPlayers;
    private ArrayList<String>  playerList;
    private PlayerAdapter      adapter;
    private String             teamName;
    private int                teamId = 0; // সার্ভার থেকে team_id খোঁজার জন্য

    private static final int   REQUEST_TEAM_PHOTO = 106;
    private ImageView          ivTeamLogo;
    private TextView           tvTeamInitial;
    private TextView           btnChangeLogo;
    private TextView           btnRemoveLogo;

    // Avatar colors — consistent with TeamManagerActivity
    private static final int[] AVATAR_COLORS = {
        0xFF2563EB, 0xFF7C3AED, 0xFFDB2777,
        0xFFEA580C, 0xFF0891B2, 0xFF16A34A,
        0xFF4F46E5, 0xFFCA8A04
    };

    // ─────────────────────────────────────────────────────────────────────────
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        teamName = getIntent().getStringExtra("TEAM_NAME");
        if (teamName == null) teamName = "Team";

        // ── Root layout (built programmatically) ──
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#F1F5F9"));
        root.setFitsSystemWindows(true);
        getWindow().setStatusBarColor(Color.WHITE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        // ── Light header: back · title/subtitle · Add Player ──────────────
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(12), dp(12), dp(16), dp(12));
        header.setBackgroundResource(R.drawable.bg_header_light);

        FrameLayout btnBack = new FrameLayout(this);
        btnBack.setBackgroundResource(R.drawable.bg_action_edit);
        btnBack.setContentDescription("Back");
        ImageView ivBack = new ImageView(this);
        ivBack.setImageResource(R.drawable.ic_ui_arrow_left);
        ivBack.setColorFilter(Color.parseColor("#0F172A"));
        btnBack.addView(ivBack, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        btnBack.setOnClickListener(v -> finish());
        header.addView(btnBack, new LinearLayout.LayoutParams(dp(40), dp(40)));

        LinearLayout titleBlock = new LinearLayout(this);
        titleBlock.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleLp.setMargins(dp(12), 0, dp(8), 0);
        titleBlock.setLayoutParams(titleLp);

        tvTeamName = new TextView(this);
        tvTeamName.setText(teamName);
        tvTeamName.setTextSize(19);
        tvTeamName.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvTeamName.setTextColor(Color.parseColor("#0F172A"));
        tvTeamName.setSingleLine(true);
        tvTeamName.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleBlock.addView(tvTeamName);

        tvPlayerCount = new TextView(this);
        tvPlayerCount.setTextSize(12);
        tvPlayerCount.setTextColor(Color.parseColor("#64748B"));
        titleBlock.addView(tvPlayerCount);
        header.addView(titleBlock);

        TextView fabBtn = new TextView(this);
        UiIcons.setInline(fabBtn, R.drawable.ic_ui_user_plus, Color.WHITE, 17, "Add Player");
        fabBtn.setTextColor(Color.WHITE);
        fabBtn.setTextSize(14);
        fabBtn.setTypeface(null, Typeface.BOLD);
        fabBtn.setGravity(Gravity.CENTER);
        fabBtn.setPadding(dp(12), 0, dp(14), 0);
        fabBtn.setBackgroundResource(R.drawable.bg_btn_primary_pill);
        fabBtn.setOnClickListener(v -> showPlayerDialog(null));
        header.addView(fabBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)));

        root.addView(header);

        // ── Team profile card ─────────────────────────────────────────────
        LinearLayout teamCard = new LinearLayout(this);
        teamCard.setOrientation(LinearLayout.HORIZONTAL);
        teamCard.setGravity(Gravity.CENTER_VERTICAL);
        teamCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        teamCard.setBackgroundResource(R.drawable.bg_team_card);
        LinearLayout.LayoutParams tcLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tcLp.setMargins(dp(16), dp(16), dp(16), dp(4));
        teamCard.setLayoutParams(tcLp);

        // Logo (rounded square) + camera badge
        FrameLayout logoWrap = new FrameLayout(this);
        logoWrap.setLayoutParams(new LinearLayout.LayoutParams(dp(72), dp(72)));

        FrameLayout logoContainer = new FrameLayout(this);
        int colorIdx = Math.abs(teamName.hashCode()) % AVATAR_COLORS.length;
        int teamColor = AVATAR_COLORS[colorIdx];
        GradientDrawable avatarBg = new GradientDrawable();
        avatarBg.setCornerRadius(dp(20));
        avatarBg.setColor((teamColor & 0x00FFFFFF) | 0x22000000);
        logoContainer.setBackground(avatarBg);
        logoContainer.setClipToOutline(true);

        tvTeamInitial = new TextView(this);
        tvTeamInitial.setGravity(Gravity.CENTER);
        tvTeamInitial.setTextSize(26);
        tvTeamInitial.setTypeface(null, Typeface.BOLD);
        tvTeamInitial.setTextColor(teamColor);
        tvTeamInitial.setText(teamName.isEmpty() ? "T" : String.valueOf(teamName.charAt(0)).toUpperCase());
        logoContainer.addView(tvTeamInitial, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ivTeamLogo = new ImageView(this);
        ivTeamLogo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        ivTeamLogo.setVisibility(View.GONE);
        logoContainer.addView(ivTeamLogo, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        logoWrap.addView(logoContainer, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        FrameLayout camBadge = new FrameLayout(this);
        camBadge.setBackgroundResource(R.drawable.bg_camera_badge);
        ImageView ivCam = new ImageView(this);
        ivCam.setImageResource(R.drawable.ic_ui_camera);
        ivCam.setColorFilter(Color.WHITE);
        camBadge.addView(ivCam, new FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER));
        FrameLayout.LayoutParams cbLp = new FrameLayout.LayoutParams(dp(26), dp(26), Gravity.BOTTOM | Gravity.END);
        cbLp.setMargins(0, 0, -dp(4), -dp(4));
        logoWrap.addView(camBadge, cbLp);
        logoWrap.setClipChildren(false);
        logoWrap.setOnClickListener(v -> showTeamPhotoOptionsDialog());
        teamCard.addView(logoWrap);

        LinearLayout infoCol = new LinearLayout(this);
        infoCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        infoLp.setMargins(dp(16), 0, 0, 0);
        infoCol.setLayoutParams(infoLp);

        TextView tvCardTitle = new TextView(this);
        tvCardTitle.setText(teamName);
        tvCardTitle.setTextSize(18);
        tvCardTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvCardTitle.setTextColor(Color.parseColor("#0F172A"));
        tvCardTitle.setMaxLines(2);
        infoCol.addView(tvCardTitle);

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setPadding(0, dp(10), 0, 0);

        btnChangeLogo = new TextView(this);
        btnChangeLogo.setText("Upload Team Photo");
        UiIcons.setStart(btnChangeLogo, R.drawable.ic_ui_image, Color.parseColor("#1D4ED8"), 14, 6);
        btnChangeLogo.setTextSize(12);
        btnChangeLogo.setTypeface(null, Typeface.BOLD);
        btnChangeLogo.setTextColor(Color.parseColor("#1D4ED8"));
        btnChangeLogo.setGravity(Gravity.CENTER_VERTICAL);
        btnChangeLogo.setPadding(dp(10), dp(6), dp(12), dp(6));
        GradientDrawable chBg = new GradientDrawable();
        chBg.setColor(Color.parseColor("#EFF6FF"));
        chBg.setCornerRadius(dp(10));
        btnChangeLogo.setBackground(chBg);
        btnChangeLogo.setOnClickListener(v -> showTeamPhotoOptionsDialog());
        actionRow.addView(btnChangeLogo);

        btnRemoveLogo = new TextView(this);
        btnRemoveLogo.setText("Remove");
        UiIcons.setStart(btnRemoveLogo, R.drawable.ic_ui_trash, Color.parseColor("#DC2626"), 14, 6);
        btnRemoveLogo.setTextSize(12);
        btnRemoveLogo.setTypeface(null, Typeface.BOLD);
        btnRemoveLogo.setTextColor(Color.parseColor("#DC2626"));
        btnRemoveLogo.setGravity(Gravity.CENTER_VERTICAL);
        btnRemoveLogo.setPadding(dp(10), dp(6), dp(12), dp(6));
        GradientDrawable rmBg = new GradientDrawable();
        rmBg.setColor(Color.parseColor("#FEF2F2"));
        rmBg.setCornerRadius(dp(10));
        btnRemoveLogo.setBackground(rmBg);
        LinearLayout.LayoutParams rmLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rmLp.setMargins(dp(8), 0, 0, 0);
        btnRemoveLogo.setLayoutParams(rmLp);
        btnRemoveLogo.setVisibility(View.GONE);
        btnRemoveLogo.setOnClickListener(v -> {
            ImageStorageHelper.deleteTeamLogo(this, teamName);
            loadTeamLogoPreview();
            Toast.makeText(this, "Team photo removed", Toast.LENGTH_SHORT).show();
        });
        actionRow.addView(btnRemoveLogo);

        infoCol.addView(actionRow);
        teamCard.addView(infoCol);
        root.addView(teamCard);

        // ── Section label ─────────────────────────────────────────────────
        TextView tvSquad = new TextView(this);
        tvSquad.setText("SQUAD");
        tvSquad.setTextSize(12);
        tvSquad.setTypeface(null, Typeface.BOLD);
        tvSquad.setLetterSpacing(0.12f);
        tvSquad.setTextColor(Color.parseColor("#64748B"));
        tvSquad.setPadding(dp(20), dp(18), dp(20), dp(6));
        root.addView(tvSquad);

        // ── Empty state ───────────────────────────────────────────────────
        layoutEmpty = new LinearLayout(this);
        layoutEmpty.setOrientation(LinearLayout.VERTICAL);
        layoutEmpty.setGravity(Gravity.CENTER);
        layoutEmpty.setPadding(dp(32), dp(48), dp(32), dp(48));
        layoutEmpty.setVisibility(View.GONE);

        layoutEmpty.addView(UiIcons.badge(this, R.drawable.ic_ui_user_plus, Color.parseColor("#2563EB"), 72, 34, 22));

        TextView emTitle = new TextView(this);
        emTitle.setText("No players yet");
        emTitle.setTextSize(15);
        emTitle.setTypeface(null, Typeface.BOLD);
        emTitle.setTextColor(Color.parseColor("#0F172A"));
        emTitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams emTitleLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        emTitleLp.setMargins(0, dp(10), 0, dp(4));
        emTitle.setLayoutParams(emTitleLp);
        layoutEmpty.addView(emTitle);

        TextView emHint = new TextView(this);
        emHint.setText("Tap \"Add Player\" to build your squad");
        emHint.setTextSize(12);
        emHint.setTextColor(Color.parseColor("#94A3B8"));
        emHint.setGravity(Gravity.CENTER);
        layoutEmpty.addView(emHint);

        root.addView(layoutEmpty, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // ── Player list ───────────────────────────────────────────────────
        listPlayers = new ListView(this);
        listPlayers.setDivider(null);
        listPlayers.setDividerHeight(0);
        listPlayers.setClipToPadding(false);
        listPlayers.setPadding(0, 0, 0, dp(16));
        listPlayers.setOnItemClickListener((parent, view, position, id) -> {
            Intent i = new Intent(TeamDetailActivity.this, PlayerProfileActivity.class);
            i.putExtra("PLAYER_NAME", playerList.get(position));
            i.putExtra("TEAM_NAME",   teamName);
            startActivity(i);
        });
        root.addView(listPlayers, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        loadPlayers();
    }

    // ─────────────────────────────────────────────────────────────────────────
    private void loadPlayers() {
        // ১. লোকাল ডাটাবেস থেকে লোড করা
        playerList = DataManager.getPlayers(this, teamName);
        if (playerList == null) playerList = new ArrayList<>();

        updateUI();

        // ২. MySQL সার্ভার থেকে ডেটা লোড করার মেথড কল
        fetchPlayersFromServer();
    }

    private void updateUI() {
        int pc = playerList.size();
        tvPlayerCount.setText(pc + " player" + (pc != 1 ? "s" : "") + " in squad");
        tvTeamName.setText(teamName);

        loadTeamLogoPreview();

        boolean empty = (pc == 0);
        layoutEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        listPlayers.setVisibility(empty ? View.GONE : View.VISIBLE);

        if (adapter == null) {
            adapter = new PlayerAdapter(this, playerList);
            listPlayers.setAdapter(adapter);
        } else {
            adapter.updateList(playerList);
        }
    }

    private void loadTeamLogoPreview() {
        if (ivTeamLogo == null || tvTeamInitial == null) return;
        String path = ImageStorageHelper.getTeamLogoPath(this, teamName);
        if (path != null) {
            ImageStorageHelper.loadTeamLogoInto(this, teamName, ivTeamLogo, tvTeamInitial);
            if (btnChangeLogo != null) btnChangeLogo.setText("Change Photo");
            if (btnRemoveLogo != null) btnRemoveLogo.setVisibility(View.VISIBLE);
        } else {
            ivTeamLogo.setVisibility(View.GONE);
            tvTeamInitial.setVisibility(View.VISIBLE);
            if (btnChangeLogo != null) btnChangeLogo.setText("Upload Team Photo");
            if (btnRemoveLogo != null) btnRemoveLogo.setVisibility(View.GONE);
        }
    }

    private void showTeamPhotoOptionsDialog() {
        String path = ImageStorageHelper.getTeamLogoPath(this, teamName);
        if (path != null) {
            new AlertDialog.Builder(this)
                .setTitle("Team Photo")
                .setItems(new String[]{"Choose New Photo from Gallery", "Remove Photo", "Cancel"}, (dialog, which) -> {
                    if (which == 0) {
                        openTeamGalleryPicker();
                    } else if (which == 1) {
                        ImageStorageHelper.deleteTeamLogo(this, teamName);
                        loadTeamLogoPreview();
                        Toast.makeText(this, "Team photo removed", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
        } else {
            openTeamGalleryPicker();
        }
    }

    private void openTeamGalleryPicker() {
        try {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            startActivityForResult(intent, REQUEST_TEAM_PHOTO);
        } catch (Exception e) {
            try {
                Intent intent = new Intent(Intent.ACTION_PICK, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                startActivityForResult(intent, REQUEST_TEAM_PHOTO);
            } catch (Exception ex) {
                Toast.makeText(this, "Could not open gallery", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_TEAM_PHOTO && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            String savedPath = ImageStorageHelper.saveTeamLogo(this, teamName, uri);
            if (savedPath != null) {
                loadTeamLogoPreview();
                Toast.makeText(this, "✅ Team photo updated successfully!", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Failed to save photo", Toast.LENGTH_SHORT).show();
            }
        }
    }

    // ── MySQL সার্ভার থেকে প্লেয়ার আনার মেথড ───────────────────────────
    private void fetchPlayersFromServer() {
        ApiInterface apiInterface = ApiClient.getClient().create(ApiInterface.class);
        
        // যেহেতু get_players.php তে team_id লাগে, তাই এটি আপাতত 0 পাঠানো হচ্ছে। 
        // ভবিষ্যতে team_id ঠিকমতো সেভ হলে এখানে পাস করা হবে।
        apiInterface.getPlayers(0).enqueue(new Callback<List<Player>>() {
            @Override
            public void onResponse(Call<List<Player>> call, Response<List<Player>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<Player> serverPlayers = response.body();
                    // যদি সার্ভারে ওই টিমের প্লেয়ার পাওয়া যায়, তবে লিস্ট আপডেট করা যেতে পারে
                    // আপাতত এটি লোকাল ডাটাবেস এর সাথেই কাজ করছে।
                }
            }

            @Override
            public void onFailure(Call<List<Player>> call, Throwable t) {
                Log.e("API_ERROR", "Error fetching players: " + t.getMessage());
            }
        });
    }

    // ── নিজস্ব MySQL সার্ভারে প্লেয়ার ডেটা সেভ করার মেথড ─────────────────
    private void addPlayerToMySql(String playerName, String role) {
        ApiInterface apiInterface = ApiClient.getClient().create(ApiInterface.class);
        apiInterface.addPlayer(teamName, playerName, role).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                Log.d("MYSQL_PLAYER", "Player saved to MySQL");
            }
            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Log.e("MYSQL_ERROR", "Failed to save player: " + t.getMessage());
            }
        });
    }

    // ── নিজস্ব MySQL সার্ভারে প্লেয়ার আপডেট করার মেথড ───────────────────
    private void updatePlayerInMySql(String oldName, String newName) {
        ApiInterface apiInterface = ApiClient.getClient().create(ApiInterface.class);
        apiInterface.updatePlayer(teamName, oldName, newName).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                Log.d("MYSQL_PLAYER", "Player updated on MySQL");
            }
            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Log.e("MYSQL_ERROR", "Failed to update player: " + t.getMessage());
            }
        });
    }

    // ── নিজস্ব MySQL সার্ভার থেকে প্লেয়ার ডিলিট করার মেথড ─────────────────
    private void deletePlayerFromMySql(String playerName) {
        ApiInterface apiInterface = ApiClient.getClient().create(ApiInterface.class);
        apiInterface.deletePlayer(teamName, playerName).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                Log.d("MYSQL_PLAYER", "Player deleted from MySQL");
            }
            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Log.e("MYSQL_ERROR", "Failed to delete player: " + t.getMessage());
            }
        });
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  Add / Edit Player dialog  (uses dialog_add_player.xml)
    // ─────────────────────────────────────────────────────────────────────────
    private void showPlayerDialog(final String oldName) {
        final View dlgView = LayoutInflater.from(this).inflate(R.layout.dialog_add_player, null);

        final TextView tvTitle   = dlgView.findViewById(R.id.tvDialogTitle);
        final EditText etName    = dlgView.findViewById(R.id.etPlayerName);
        final Button   btnSave   = dlgView.findViewById(R.id.btnDialogSave);
        final Button   btnCancel = dlgView.findViewById(R.id.btnDialogCancel);

        final CheckBox cbBat  = dlgView.findViewById(R.id.cbBatsman);
        final CheckBox cbBowl = dlgView.findViewById(R.id.cbBowler);
        final CheckBox cbAll  = dlgView.findViewById(R.id.cbAllRounder);
        final CheckBox cbWK   = dlgView.findViewById(R.id.cbWicketKeeper);
        final CheckBox cbCap  = dlgView.findViewById(R.id.cbCaptain);

        tvTitle.setText(oldName == null ? "Add Player" : "Edit Player");
        ImageView ivDlgIcon = dlgView.findViewById(R.id.ivDialogIcon);
        if (ivDlgIcon != null) ivDlgIcon.setImageResource(oldName == null ? R.drawable.ic_ui_user_plus : R.drawable.ic_ui_edit);
        TextView tvSub = dlgView.findViewById(R.id.tvDialogSubtitle);
        if (tvSub != null) tvSub.setText(oldName == null ? "Add to " + teamName : "Update name or role");
        btnSave.setText(oldName == null ? "Add Player" : "Save Changes");

        if (oldName != null) {
            etName.setText(oldName);
            etName.setSelection(oldName.length());
            String role = DataManager.getPlayerRole(this, oldName);
            if (role != null) {
                if (role.contains("Batsman"))     cbBat.setChecked(true);
                if (role.contains("Bowler"))      cbBowl.setChecked(true);
                if (role.contains("All-Rounder")) cbAll.setChecked(true);
                if (role.contains("WK"))          cbWK.setChecked(true);
                if (role.contains("Captain"))     cbCap.setChecked(true);
            }
        }

        final AlertDialog[] holder = { null };
        holder[0] = new AlertDialog.Builder(this)
                .setView(dlgView)
                .create();
        if (holder[0].getWindow() != null) {
            holder[0].getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        btnSave.setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            if (name.isEmpty()) {
                etName.setError("Player name is required");
                etName.requestFocus();
                return;
            }
            
            // Build role string
            StringBuilder roles = new StringBuilder();
            if (cbBat.isChecked())  roles.append("Batsman, ");
            if (cbBowl.isChecked()) roles.append("Bowler, ");
            if (cbAll.isChecked())  roles.append("All-Rounder, ");
            if (cbWK.isChecked())   roles.append("WK, ");
            if (cbCap.isChecked())  roles.append("Captain, ");
            String finalRole = roles.toString();

            if (oldName != null && !oldName.equals(name)) {
                playerList.remove(oldName);
                // ★ সার্ভারে প্লেয়ারের নাম আপডেট করা
                updatePlayerInMySql(oldName, name);
            } else if (oldName == null) {
                // ★ নতুন প্লেয়ার সার্ভারে সেভ করা
                addPlayerToMySql(name, finalRole);
            }
            
            if (!playerList.contains(name)) playerList.add(name);
            DataManager.saveTeam(this, teamName, playerList);
            DataManager.savePlayerRole(this, name, finalRole);
            DataManager.ensurePlayerStats(this, name);

            // ☁️ SUPABASE Sync
            FirebaseSync.upsertTeam(teamName, playerList);

            Toast.makeText(this,
                oldName == null ? "Player added" : "Player updated",
                Toast.LENGTH_SHORT).show();
            loadPlayers();
            holder[0].dismiss();
        });

        btnCancel.setOnClickListener(v -> holder[0].dismiss());
        holder[0].show();
    }

    // ─────────────────────────────────────────────────────────────────────────
    private int dp(int val) {
        return Math.round(val * getResources().getDisplayMetrics().density);
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  Inner Adapter
    // ─────────────────────────────────────────────────────────────────────────
    public class PlayerAdapter extends BaseAdapter {
        private Context           ctx;
        private ArrayList<String> list;

        public PlayerAdapter(Context ctx, ArrayList<String> list) {
            this.ctx  = ctx;
            this.list = list;
        }

        public void updateList(ArrayList<String> newList) {
            this.list = newList;
            notifyDataSetChanged();
        }

        @Override public int    getCount()         { return list.size(); }
        @Override public Object getItem(int pos)   { return list.get(pos); }
        @Override public long   getItemId(int pos) { return pos; }

        @Override
        public View getView(final int position, View convertView, ViewGroup parent) {
            final String pName = list.get(position);

            View row = LayoutInflater.from(ctx).inflate(R.layout.row_player, parent, false);

            // Avatar — color by hashCode, initial letter or player photo
            TextView tvInitial = row.findViewById(R.id.tvPlayerInitial);
            ImageView ivPhoto  = row.findViewById(R.id.ivPlayerPhoto);

            int colorIdx = Math.abs(pName.hashCode()) % AVATAR_COLORS.length;
            int pColor = AVATAR_COLORS[colorIdx];
            View avatarBox = row.findViewById(R.id.avatarBox);
            GradientDrawable avatarBg = new GradientDrawable();
            avatarBg.setCornerRadius(dp(14));
            avatarBg.setColor((pColor & 0x00FFFFFF) | 0x22000000);
            avatarBox.setBackground(avatarBg);
            avatarBox.setClipToOutline(true);
            tvInitial.setBackground(null);
            tvInitial.setTextColor(pColor);
            tvInitial.setText(pName.isEmpty()
                    ? "P" : String.valueOf(pName.charAt(0)).toUpperCase());

            ImageStorageHelper.loadPlayerPhotoInto(ctx, pName, ivPhoto, tvInitial);

            // Name
            TextView tvName = row.findViewById(R.id.tvPlayerName);
            tvName.setText(pName);

            // Roles: captain → crown icon; first playing role → soft chip; rest → "+N"
            TextView tvRole  = row.findViewById(R.id.tvPlayerRole);
            TextView tvExtra = row.findViewById(R.id.tvPlayerRoleExtra);
            ImageView ivCap  = row.findViewById(R.id.ivCaptain);
            String role = DataManager.getPlayerRole(ctx, pName);
            java.util.List<String> roles = new ArrayList<>();
            boolean isCaptain = false;
            if (role != null) {
                for (String r : role.split(",")) {
                    r = r.trim();
                    if (r.isEmpty()) continue;
                    if (r.contains("Captain")) isCaptain = true; else roles.add(r);
                }
            }
            ivCap.setVisibility(isCaptain ? View.VISIBLE : View.GONE);
            if (!roles.isEmpty()) {
                String primary = roles.get(0);
                int iconRes, fg, bgc;
                if (primary.contains("All-Rounder"))  { iconRes = R.drawable.ic_ui_sparkles; fg = 0xFF7C3AED; bgc = 0xFFF5F3FF; }
                else if (primary.contains("Batsman")) { iconRes = R.drawable.ic_ui_cricket;  fg = 0xFF15803D; bgc = 0xFFF0FDF4; }
                else if (primary.contains("Bowler"))  { iconRes = R.drawable.ic_ui_target;   fg = 0xFFB91C1C; bgc = 0xFFFEF2F2; }
                else if (primary.contains("WK"))      { iconRes = R.drawable.ic_ui_shield;   fg = 0xFF0E7490; bgc = 0xFFECFEFF; primary = "Keeper"; }
                else                                  { iconRes = R.drawable.ic_ui_user;     fg = 0xFF475569; bgc = 0xFFF1F5F9; }
                tvRole.setText(primary);
                tvRole.setTextColor(fg);
                UiIcons.setStart(tvRole, iconRes, fg, 12, 4);
                GradientDrawable rb = new GradientDrawable();
                rb.setColor(bgc);
                rb.setCornerRadius(dp(8));
                tvRole.setBackground(rb);
                tvRole.setVisibility(View.VISIBLE);
                if (roles.size() > 1) {
                    tvExtra.setText("+" + (roles.size() - 1) + " more");
                    tvExtra.setVisibility(View.VISIBLE);
                } else tvExtra.setVisibility(View.GONE);
            } else {
                tvRole.setText(isCaptain ? "Captain" : "No role set");
                tvRole.setTextColor(isCaptain ? 0xFFB45309 : 0xFF94A3B8);
                tvRole.setCompoundDrawables(null, null, null, null);
                GradientDrawable rb = new GradientDrawable();
                rb.setColor(isCaptain ? 0xFFFFFBEB : 0xFFF8FAFC);
                rb.setCornerRadius(dp(8));
                tvRole.setBackground(rb);
                tvRole.setVisibility(View.VISIBLE);
                tvExtra.setVisibility(View.GONE);
            }

            // Open Player Profile on tapping row, name, or initial
            View.OnClickListener openProfileListener = v -> {
                Intent i = new Intent(ctx, PlayerProfileActivity.class);
                i.putExtra("PLAYER_NAME", pName);
                i.putExtra("TEAM_NAME",   teamName);
                ctx.startActivity(i);
            };
            row.setOnClickListener(openProfileListener);
            tvName.setOnClickListener(openProfileListener);
            tvInitial.setOnClickListener(openProfileListener);

            // Edit
            View btnEdit = row.findViewById(R.id.btnEdit);
            btnEdit.setOnClickListener(v -> showPlayerDialog(pName));

            // Delete
            View btnDelete = row.findViewById(R.id.btnDelete);
            btnDelete.setOnClickListener(v ->
                new AlertDialog.Builder(ctx)
                    .setTitle("Remove Player")
                    .setIcon(UiIcons.get(ctx, R.drawable.ic_ui_trash, Color.parseColor("#DC2626"), 24))
                    .setMessage("Remove \"" + pName + "\" from this team?")
                    .setPositiveButton("Remove", (dialog, which) -> {
                        playerList.remove(pName);
                        DataManager.saveTeam(ctx, teamName, playerList);
                        DataManager.deletePlayerData(ctx, pName);
                        FirebaseSync.upsertTeam(teamName, playerList);
                        
                        // ★ সার্ভার থেকে প্লেয়ার ডিলিট করা
                        deletePlayerFromMySql(pName);
                        
                        loadPlayers();
                    })
                    .setNegativeButton("Cancel", null)
                    .show()
            );

            return row;
        }

        private void setRoleBadgeBg(TextView tv, String bgHex, String borderHex) {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.parseColor(bgHex));
            bg.setCornerRadius(dp(20));
            bg.setStroke(dp(1), Color.parseColor(borderHex));
            tv.setBackground(bg);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadPlayers();
    }
}
