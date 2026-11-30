package com.hb.gamespace;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.media.AudioManager;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class GamesActivity extends BaseActivity {

    private ListView list;
    private TextView tvCount, tvEmpty;
    private List<String> games = new ArrayList<String>();
    private GameAdapter adapter;

    @Override
    protected int navIndex() {
        return 0;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_games);
        setupNav();

        list = (ListView) findViewById(R.id.gamesList);
        tvCount = (TextView) findViewById(R.id.tvGamesCount);
        tvEmpty = (TextView) findViewById(R.id.tvEmptyGames);
        adapter = new GameAdapter(this, games);
        list.setAdapter(adapter);

        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                String pkg = games.get(position);
                if (!GameStore.launchWithAd(GamesActivity.this, pkg)) toast("Could not open this game.");
            }
        });

        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                final String pkg = games.get(position);
                new AlertDialog.Builder(GamesActivity.this)
                        .setTitle(GameStore.label(GamesActivity.this, pkg))
                        .setItems(new String[]{"Game profile", "Remove from My Games"},
                                new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface d, int which) {
                                        if (which == 0) showProfileDialog(pkg);
                                        else confirmRemove(pkg);
                                    }
                                })
                        .show();
                return true;
            }
        });

        findViewById(R.id.btnAddGame).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAddDialog();
            }
        });

        findViewById(R.id.btnScanGames).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int added = GameStore.scanAndAdd(GamesActivity.this);
                toast(added == 0 ? "No new games found." : "Added " + added + " game(s).");
                reload();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!Prefs.get(this).getBoolean(Prefs.K_SCANNED, false)) {
            GameStore.scanAndAdd(this);
        }
        adapter.resetAnimation();
        reload();
    }

    private void reload() {
        games.clear();
        games.addAll(GameStore.getGames(this));
        adapter.notifyDataSetChanged();
        tvCount.setText(games.size() + (games.size() == 1 ? " game" : " games"));
        tvEmpty.setVisibility(games.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void confirmRemove(final String pkg) {
        new AlertDialog.Builder(this)
                .setTitle("Remove from My Games?")
                .setMessage(GameStore.label(this, pkg) + " stays installed. It is only removed from this list.")
                .setPositiveButton("Remove", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        GameStore.removeGame(GamesActivity.this, pkg);
                        reload();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /** Per-game preferences applied when its session starts and restored when it ends. */
    private void showProfileDialog(final String pkg) {
        final GameProfiles.Profile p = GameProfiles.get(this, pkg);
        final AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), dp(8));

        final Switch swDnd = new Switch(this);
        swDnd.setText("Do Not Disturb while playing");
        swDnd.setChecked(p.dnd);
        box.addView(swDnd);

        final Switch swB = new Switch(this);
        swB.setText("Set brightness");
        swB.setChecked(p.brightness >= 0);
        box.addView(swB);
        final SeekBar sbB = new SeekBar(this);
        sbB.setMax(245);
        sbB.setProgress(p.brightness >= 0 ? p.brightness - 10 : 150);
        box.addView(sbB);

        final Switch swV = new Switch(this);
        swV.setText("Set media volume");
        swV.setChecked(p.mediaVolume >= 0);
        box.addView(swV);
        final SeekBar sbV = new SeekBar(this);
        sbV.setMax(am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        sbV.setProgress(p.mediaVolume >= 0 ? p.mediaVolume : am.getStreamVolume(AudioManager.STREAM_MUSIC));
        box.addView(sbV);

        TextView note = new TextView(this);
        note.setText("Applied when the game starts from HB GAME SPACE, restored when the session ends. "
                + "Do Not Disturb and brightness need their permissions (Settings > Permissions management).");
        note.setTextSize(12f);
        note.setPadding(0, dp(10), 0, 0);
        box.addView(note);

        ScrollView sv = new ScrollView(this);
        sv.addView(box);

        new AlertDialog.Builder(this)
                .setTitle("Game profile")
                .setView(sv)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        GameProfiles.Profile np = new GameProfiles.Profile();
                        np.dnd = swDnd.isChecked();
                        np.brightness = swB.isChecked() ? sbB.getProgress() + 10 : -1;
                        np.mediaVolume = swV.isChecked() ? sbV.getProgress() : -1;
                        GameProfiles.save(GamesActivity.this, pkg, np);
                        toast("Profile saved");
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showAddDialog() {
        List<GameStore.App> all = GameStore.launchableApps(this);
        List<String> have = GameStore.getGames(this);
        final List<GameStore.App> candidates = new ArrayList<GameStore.App>();
        for (int i = 0; i < all.size(); i++) {
            if (!have.contains(all.get(i).pkg)) candidates.add(all.get(i));
        }
        if (candidates.isEmpty()) {
            toast("No other apps to add.");
            return;
        }
        String[] labels = new String[candidates.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = candidates.get(i).label;
        final boolean[] checked = new boolean[labels.length];

        new AlertDialog.Builder(this)
                .setTitle("Add games")
                .setMultiChoiceItems(labels, checked, new DialogInterface.OnMultiChoiceClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which, boolean isChecked) {
                        checked[which] = isChecked;
                    }
                })
                .setPositiveButton("Add", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        int n = 0;
                        for (int i = 0; i < checked.length; i++) {
                            if (checked[i]) {
                                GameStore.addGame(GamesActivity.this, candidates.get(i).pkg);
                                n++;
                            }
                        }
                        toast(n == 0 ? "Nothing selected." : "Added " + n + " game(s).");
                        reload();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
