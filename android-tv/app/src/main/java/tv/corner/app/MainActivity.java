package tv.corner.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.inputmethod.InputMethodManager;
import android.view.View;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.widget.ImageView;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class MainActivity extends Activity {
    private static final int PAGE = 40;

    private Store store;
    private List<Channel> channels = new ArrayList<Channel>();
    private List<Channel> episodes = null;
    private String title = "";
    private String section = "live";
    private String selectedGroup = "All";
    private int panelLimit = PAGE;
    private int seriesStep;
    private Channel openSeries;
    private String seasonName = "";
    private String focusId = "";
    private boolean restoreFocus;
    private boolean panelOpen;
    private final Map<String, String> focusByPlace = new HashMap<String, String>();
    private final Map<String, String> lastGroup = new HashMap<String, String>();
    private Map<String, List<Channel>> currentTree = new LinkedHashMap<String, List<Channel>>();
    private boolean loading;
    private boolean searchGroupOnly = true;
    private long favAt;
    private long skipClickUntil;
    private String previewUrl = "";
    private Channel previewChannel;
    private MediaPlayer previewPlayer;

    private View browse;
    private View connect;
    private View home;
    private View split;
    private LinearLayout groups;
    private LinearLayout panel;
    private TextView status;
    private TextView serverTitle;
    private TextView connectError;
    private EditText search;
    private String keyMode = "en";
    private LinearLayout keys;
    private EditText serverField;
    private EditText userField;
    private EditText passField;
    private EditText m3uField;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        store = Store.load(this);
        browse = findViewById(R.id.browse);
        connect = findViewById(R.id.connect);
        home = findViewById(R.id.home);
        split = findViewById(R.id.split);
        groups = findViewById(R.id.groups);
        panel = findViewById(R.id.panel);
        status = findViewById(R.id.status);
        serverTitle = findViewById(R.id.server_title);
        connectError = findViewById(R.id.connect_error);
        search = findViewById(R.id.search);
        keys = findViewById(R.id.keys);
        search.setInputType(android.text.InputType.TYPE_NULL);
        search.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showKeys();
            }
        });
        search.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                hideIme();
                if (hasFocus && keys.getVisibility() != View.VISIBLE) showKeys();
            }
        });
        serverField = findViewById(R.id.server);
        userField = findViewById(R.id.username);
        passField = findViewById(R.id.password);
        m3uField = findViewById(R.id.m3u);
        serverField.setText(store.server);
        userField.setText(store.username);
        passField.setText(store.password);
        m3uField.setText(store.m3u);

        findViewById(R.id.connect_xtream).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                store.kind = "xtream";
                store.server = text(serverField);
                store.username = text(userField);
                store.password = text(passField);
                store.save(MainActivity.this);
                showHome();
            }
        });
        findViewById(R.id.connect_m3u).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                store.kind = "m3u";
                store.m3u = text(m3uField);
                store.save(MainActivity.this);
                showHome();
            }
        });
        findViewById(R.id.open_server).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showConnect();
            }
        });
        findViewById(R.id.refresh).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (split.getVisibility() == View.VISIBLE && !"fav".equals(section)) openSection(section, true);
            }
        });
        findViewById(R.id.open_live).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSection("live", false);
            }
        });
        findViewById(R.id.open_movies).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSection("vod", false);
            }
        });
        findViewById(R.id.open_series).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSection("series", false);
            }
        });
        findViewById(R.id.open_favs).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openFavorites();
            }
        });
        findViewById(R.id.read_usb).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tryUsb(false);
            }
        });
        findViewById(R.id.search_scope).setVisibility(View.GONE);
        search.setHint("Search. Results stay visible.");
        findViewById(R.id.preview_full).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (previewChannel != null) play(previewChannel);
            }
        });
        SurfaceView video = findViewById(R.id.preview_video);
        video.getHolder().addCallback(new SurfaceHolder.Callback() {
            @Override
            public void surfaceCreated(SurfaceHolder holder) {
                if (previewPlayer != null) previewPlayer.setDisplay(holder);
            }

            @Override
            public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {}

            @Override
            public void surfaceDestroyed(SurfaceHolder holder) {
                if (previewPlayer != null) previewPlayer.setDisplay(null);
            }
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                search.removeCallbacks(runSearch);
                search.postDelayed(runSearch, 0);
            }
        });

        tryUsb(true);
    }

    private final Runnable runSearch = new Runnable() {
        @Override
        public void run() {
            if (loading || split.getVisibility() != View.VISIBLE) return;
            panelLimit = PAGE;
            if (text(search).length() == 0) {
                panelOpen = false;
                closePanel();
                return;
            }
            panelOpen = true;
            showCurrentPanel();
        }
    };

    private void tryUsb(final boolean automatic) {
        if (!automatic) connectError.setText("Looking for tvcorner.txt…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final java.io.File file = UsbConfig.find();
                    if (file == null) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (!automatic) {
                                    connectError.setText("Could not find tvcorner.txt. Put it on the USB stick and try again.");
                                    showConnect();
                                } else if (store.saved()) {
                                    showHome();
                                } else {
                                    showConnect();
                                }
                            }
                        });
                        return;
                    }
                    final String text = UsbConfig.read(file);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                UsbConfig.apply(store, text);
                                serverField.setText(store.server);
                                userField.setText(store.username);
                                passField.setText(store.password);
                                m3uField.setText(store.m3u);
                                store.save(MainActivity.this);
                                showHome();
                            } catch (Exception error) {
                                connectError.setText(error.getMessage());
                                showConnect();
                            }
                        }
                    });
                } catch (final Exception error) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            connectError.setText(error.getMessage() == null ? "Could not read the USB stick" : error.getMessage());
                            if (!automatic || !store.saved()) showConnect();
                            else showHome();
                        }
                    });
                }
            }
        }).start();
    }

    private void showConnect() {
        connect.setVisibility(View.VISIBLE);
        browse.setVisibility(View.GONE);
        serverField.requestFocus();
    }

    private void showHome() {
        connect.setVisibility(View.GONE);
        browse.setVisibility(View.VISIBLE);
        home.setVisibility(View.VISIBLE);
        split.setVisibility(View.GONE);
        serverTitle.setText("TV Corner");
        findViewById(R.id.open_live).requestFocus();
        hideKeys();
    }

    private void openSection(final String next, final boolean force) {
        if (loading) return;
        loading = true;
        section = next;
        episodes = null;
        seriesStep = 0;
        panelOpen = false;
        selectedGroup = "All";
        panelLimit = PAGE;
        search.setText("");
        connect.setVisibility(View.GONE);
        browse.setVisibility(View.VISIBLE);
        home.setVisibility(View.GONE);
        split.setVisibility(View.VISIBLE);
        groups.removeAllViews();
        panel.removeAllViews();
        status.setTextColor(0xFF9AA396);
        status.setText(force ? "Refreshing…" : "Loading…");
        serverTitle.setText(sectionTitle(next));
        final Store snapshot = store;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final Catalog catalog = Catalog.loadSection(MainActivity.this, snapshot, next, force);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            loading = false;
                            channels = catalog.channels;
                            title = catalog.title;
                            serverTitle.setText(sectionTitle(next));
                            status.setText(catalog.truncated ? "Showing the first 5,000." : "");
                            if (lastGroup.containsKey(section)) selectedGroup = lastGroup.get(section);
                            renderGroups();
                            focusGroup(selectedGroup);
                        }
                    });
                } catch (final Exception error) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            loading = false;
                            status.setTextColor(0xFFE07A6A);
                            status.setText(error.getMessage() == null ? "Could not reach the server" : error.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    private void openFavorites() {
        section = "fav";
        episodes = null;
        selectedGroup = "Favorites";
        panelLimit = PAGE;
        connect.setVisibility(View.GONE);
        browse.setVisibility(View.VISIBLE);
        home.setVisibility(View.GONE);
        split.setVisibility(View.VISIBLE);
        groups.removeAllViews();
        panel.removeAllViews();
        serverTitle.setText("Favorites");
        status.setText("Loading favorites…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Channel> all = new ArrayList<Channel>();
                all.addAll(Catalog.cached(MainActivity.this, "live"));
                all.addAll(Catalog.cached(MainActivity.this, "vod"));
                all.addAll(Catalog.cached(MainActivity.this, "series"));
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        channels = all;
                        status.setText("");
                        renderGroups();
                    }
                });
            }
        }).start();
    }

    private void renderGroups() {
        groups.removeAllViews();
        findViewById(R.id.preview).setVisibility("live".equals(section) && seriesStep == 0 ? View.VISIBLE : View.GONE);
        final Map<String, List<Channel>> tree = new LinkedHashMap<String, List<Channel>>();
        List<Channel> watching = new ArrayList<Channel>();
        if ("fav".equals(section)) {
            watching.addAll(History.list(this, "live"));
            watching.addAll(History.list(this, "vod"));
            watching.addAll(History.list(this, "series"));
        } else {
            watching.addAll(History.list(this, section));
        }
        if (!watching.isEmpty()) tree.put("Continue watching", watching);
        List<Channel> favoriteChannels = new ArrayList<Channel>();
        Set<String> favs = Store.favs(this);
        for (Channel channel : channels) {
            if (favs.contains(channel.id)) favoriteChannels.add(channel);
        }
        if (!favoriteChannels.isEmpty() || "fav".equals(section)) tree.put("Favorites", favoriteChannels);
        if (!"fav".equals(section)) {
            tree.put("All", new ArrayList<Channel>(channels));
            for (Channel channel : channels) {
                if (tree.containsKey(channel.group)) continue;
                tree.put(channel.group, new ArrayList<Channel>());
            }
            for (Channel channel : channels) {
                List<Channel> list = tree.get(channel.group);
                if (list != null && list != tree.get("All")) list.add(channel);
            }
        }
        if (tree.isEmpty()) {
            panel.removeAllViews();
            status.setText("Nothing in this section.");
            return;
        }
        if (!tree.containsKey(selectedGroup)) {
            selectedGroup = tree.containsKey("All") ? "All" : tree.keySet().iterator().next();
        }
        currentTree = tree;
        if (!sameGroups(tree)) buildGroupViews(tree);
        else paintGroupViews();
        if ("live".equals(section) && seriesStep == 0 && panelOpen) fitPreview();
        if (panelOpen || seriesStep > 0 || text(search).length() > 0) showCurrentPanel();
        else closePanel();
    }

    private boolean sameGroups(Map<String, List<Channel>> tree) {
        if (groups.getChildCount() != tree.size()) return false;
        int index = 0;
        for (String name : tree.keySet()) {
            Object tag = groups.getChildAt(index).getTag();
            if (tag == null || !name.equals(tag)) return false;
            index++;
        }
        return true;
    }

    private void buildGroupViews(final Map<String, List<Channel>> tree) {
        groups.removeAllViews();
        for (final String name : tree.keySet()) {
            final int count = tree.get(name).size();
            final TextView item = rowLabel(name + "    " + count, name.equals(selectedGroup));
            item.setId(View.generateViewId());
            item.setTag(name);
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    chooseGroup(name, true);
                }
            });
            item.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    if (hasFocus && !name.equals(selectedGroup) && text(search).length() == 0) {
                        selectedGroup = name;
                        panelOpen = false;
                        seriesStep = 0;
                        episodes = null;
                        hideKeys();
                        paintGroupViews();
                        closePanel();
                    } else if (hasFocus) {
                        hideKeys();
                    }
                    if (hasFocus) item.setTextColor(0xFFFFFFFF);
                    else paintGroupViews();
                }
            });
            groups.addView(item);
        }
    }

    private void chooseGroup(String name, boolean moveToPanel) {
        if (!name.equals(selectedGroup)) {
            episodes = null;
            seriesStep = 0;
            panelLimit = PAGE;
        }
        selectedGroup = name;
        lastGroup.put(section, name);
        panelOpen = true;
        focusId = focusByPlace.containsKey(placeKey()) ? focusByPlace.get(placeKey()) : "";
        paintGroupViews();
        showCurrentPanel();
        if (moveToPanel) focusSaved();
    }

    private void paintGroupViews() {
        for (int i = 0; i < groups.getChildCount(); i++) {
            View child = groups.getChildAt(i);
            if (!(child instanceof TextView)) continue;
            TextView item = (TextView) child;
            boolean selected = item.getTag() != null && item.getTag().equals(selectedGroup);
            item.setActivated(selected);
            if (!item.hasFocus()) item.setTextColor(selected ? 0xFFFFFFFF : 0xFF8E98AB);
        }
    }

    private void showCurrentPanel() {
        TextView heading = findViewById(R.id.panel_title);
        heading.setText(crumb());
        int shown = 0;
        if (seriesStep == 1) {
            renderSeasons();
            shown = panel.getChildCount();
        } else if (seriesStep == 2) {
            List<Channel> list = new ArrayList<Channel>();
            if (episodes != null) {
                for (Channel episode : episodes) {
                    if (seasonName.equals(episode.group)) list.add(episode);
                }
            }
            list = filter(list);
            renderPanel(list);
            shown = list.size();
        } else {
            List<Channel> list = text(search).length() > 0 ? filter(channels) : filter(currentTree.get(selectedGroup));
            renderPanel(list);
            shown = list.size();
        }
        status.setTextColor(0xFF8E98AB);
        if (text(search).length() > 0) {
            status.setText(shown + " matches in the whole list. Showing " + Math.min(panelLimit, shown) + ".");
        } else {
            status.setText(shown == 0 ? emptyHint() : shown + "  ·  " + actionHint());
        }
        wireFocus();
        if (restoreFocus) {
            restoreFocus = false;
            focusSaved();
        }
    }

    private void wireFocus() {
        TextView group = null;
        for (int i = 0; i < groups.getChildCount(); i++) {
            View child = groups.getChildAt(i);
            if (child.getTag() != null && child.getTag().equals(selectedGroup)) group = (TextView) child;
        }
        if (group == null) return;
        View first = panel.getChildCount() == 0 ? null : panel.getChildAt(0);
        View key = firstKey();
        if (first != null && first.getId() == View.NO_ID) first.setId(View.generateViewId());
        if (first != null) group.setNextFocusRightId(first.getId());
        if (keys.getVisibility() == View.VISIBLE && key != null) {
            search.setNextFocusDownId(key.getId());
            key.setNextFocusUpId(search.getId());
        } else if (first != null) {
            search.setNextFocusDownId(first.getId());
        }
        if (keys.getVisibility() == View.VISIBLE && key != null && first != null) {
            View last = lastKey();
            if (last != null) last.setNextFocusDownId(first.getId());
        }
        if (first == null) return;
        first.setNextFocusUpId(keys.getVisibility() == View.VISIBLE && key != null ? key.getId() : search.getId());
        int back = group.getId();
        int previewId = findViewById(R.id.preview).getVisibility() == View.VISIBLE ? R.id.preview_full : View.NO_ID;
        for (int i = 0; i < panel.getChildCount(); i++) {
            View row = panel.getChildAt(i);
            if (row.getId() == View.NO_ID) row.setId(View.generateViewId());
            row.setNextFocusLeftId(back);
            if (previewId != View.NO_ID) row.setNextFocusRightId(previewId);
            else row.setNextFocusRightId(row.getId());
        }
        if (previewId != View.NO_ID) findViewById(R.id.preview_full).setNextFocusLeftId(first.getId());
    }

    private void showKeys() {
        hideIme();
        keys.setVisibility(View.VISIBLE);
        fillKeys();
        View first = firstKey();
        if (first != null) first.requestFocus();
    }

    private void hideKeys() {
        if (keys == null) return;
        keys.setVisibility(View.GONE);
    }

    private void hideIme() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null && search != null) imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
    }

    private View firstKey() {
        for (int r = 0; r < keys.getChildCount(); r++) {
            View row = keys.getChildAt(r);
            if (row instanceof LinearLayout && ((LinearLayout) row).getChildCount() > 0) {
                return ((LinearLayout) row).getChildAt(0);
            }
        }
        return null;
    }

    private View lastKey() {
        for (int r = keys.getChildCount() - 1; r >= 0; r--) {
            View row = keys.getChildAt(r);
            if (row instanceof LinearLayout && ((LinearLayout) row).getChildCount() > 0) {
                LinearLayout line = (LinearLayout) row;
                return line.getChildAt(line.getChildCount() - 1);
            }
        }
        return null;
    }

    private void fillKeys() {
        keys.removeAllViews();
        String[] rows;
        if ("num".equals(keyMode)) rows = new String[] { "1234567890" };
        else if ("ar".equals(keyMode)) rows = new String[] { "ضصثقفغعهخحج", "شسيبلاتنمكط", "ذدظزوةىرؤءئ" };
        else rows = new String[] { "abcdefghi", "jklmnopqr", "stuvwxyz" };
        TextView[][] grid = new TextView[rows.length + 1][];
        for (int r = 0; r < rows.length; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            grid[r] = new TextView[rows[r].length()];
            for (int c = 0; c < rows[r].length(); c++) {
                String letter = String.valueOf(rows[r].charAt(c));
                TextView key = key(letter, letter);
                row.addView(key);
                grid[r][c] = key;
            }
            keys.addView(row);
        }
        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.HORIZONTAL);
        TextView space = key("space", " ");
        TextView del = key("delete", "del");
        TextView clear = key("clear", "clear");
        TextView lang = key("en".equals(keyMode) ? "ع" : "ar".equals(keyMode) ? "123" : "abc", "lang");
        tools.addView(space);
        tools.addView(del);
        tools.addView(clear);
        tools.addView(lang);
        keys.addView(tools);
        grid[rows.length] = new TextView[] { space, del, clear, lang };
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[r].length; c++) {
                TextView key = grid[r][c];
                if (c > 0) key.setNextFocusLeftId(grid[r][c - 1].getId());
                if (c + 1 < grid[r].length) key.setNextFocusRightId(grid[r][c + 1].getId());
                if (r > 0) key.setNextFocusUpId(grid[r - 1][Math.min(c, grid[r - 1].length - 1)].getId());
                else key.setNextFocusUpId(search.getId());
                if (r + 1 < grid.length) key.setNextFocusDownId(grid[r + 1][Math.min(c, grid[r + 1].length - 1)].getId());
            }
        }
    }

    private TextView key(String label, final String value) {
        TextView key = new TextView(this);
        key.setId(View.generateViewId());
        key.setText(label);
        key.setGravity(android.view.Gravity.CENTER);
        key.setTextColor(0xFFF4F7FB);
        key.setTextSize(14);
        key.setMinHeight(dp(32));
        key.setFocusable(true);
        key.setClickable(true);
        key.setBackgroundResource(R.drawable.row_bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(34), "space".equals(label) ? 2 : 1);
        lp.leftMargin = dp(2);
        lp.rightMargin = dp(2);
        lp.topMargin = dp(2);
        lp.bottomMargin = dp(2);
        key.setLayoutParams(lp);
        key.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String current = text(search);
                if ("del".equals(value)) {
                    if (current.length() > 0) search.setText(current.substring(0, current.length() - 1));
                } else if ("clear".equals(value)) {
                    search.setText("");
                } else if ("lang".equals(value)) {
                    keyMode = "en".equals(keyMode) ? "ar" : "ar".equals(keyMode) ? "num" : "en";
                    fillKeys();
                    View first = firstKey();
                    if (first != null) first.requestFocus();
                } else {
                    search.setText(current + value);
                }
            }
        });
        return key;
    }

    private void closePanel() {
        panel.removeAllViews();
        TextView heading = findViewById(R.id.panel_title);
        heading.setText(sectionTitle(section) + "   ·   " + selectedGroup);
        status.setTextColor(0xFF8E98AB);
        status.setText("Press OK to open this group.");
    }

    private List<Channel> filter(List<Channel> source) {
        if (source == null) return new ArrayList<Channel>();
        String needle = Organize.fold(text(search));
        if (needle.length() == 0) return source;
        List<Channel> base = seriesStep == 2 && episodes != null ? episodes : channels;
        List<Channel> out = new ArrayList<Channel>();
        for (Channel channel : base) {
            if (Organize.matches(channel.name, needle)) out.add(channel);
        }
        return out;
    }

    private void renderSeasons() {
        panel.removeAllViews();
        Map<String, Integer> seasons = new LinkedHashMap<String, Integer>();
        if (episodes != null) {
            for (Channel episode : episodes) {
                Integer count = seasons.get(episode.group);
                seasons.put(episode.group, count == null ? 1 : count + 1);
            }
        }
        status.setTextColor(0xFF8E98AB);
        if (episodes == null || episodes.isEmpty()) status.setText("");
        for (final String season : seasons.keySet()) {
            TextView item = rowLabel(season + "    " + seasons.get(season), false);
            item.setTag("season:" + season);
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    focusByPlace.put(placeKey(), "season:" + season);
                    seriesStep = 2;
                    seasonName = season;
                    panelLimit = PAGE;
                    focusId = focusByPlace.containsKey(placeKey()) ? focusByPlace.get(placeKey()) : "";
                    restoreFocus = true;
                    showCurrentPanel();
                }
            });
            item.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    if (hasFocus) {
                        focusId = "season:" + season;
                        focusByPlace.put(placeKey(), focusId);
                    }
                }
            });
            panel.addView(item);
        }
    }

    private void renderPanel(List<Channel> source) {
        panel.removeAllViews();
        List<Channel> list = source == null ? new ArrayList<Channel>() : source;
        if (list.isEmpty()) {
            return;
        }
        int count = Math.min(panelLimit, list.size());
        for (int i = 0; i < count; i++) {
            panel.addView(itemRow(list.get(i)));
        }
        if (list.size() > count) {
            TextView more = rowLabel("More    " + (list.size() - count), false);
            more.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    panelLimit += PAGE;
                    showCurrentPanel();
                }
            });
            panel.addView(more);
        }
    }

    private LinearLayout itemRow(final Channel channel) {
        final boolean poster = !channel.id.startsWith("live:");
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(poster ? 96 : 52));
        row.setPadding(dp(6), dp(4), dp(6), dp(4));
        row.setBackgroundResource(R.drawable.row_bg);
        row.setFocusable(true);
        row.setClickable(true);
        ImageView thumb = new ImageView(this);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumb.setBackgroundColor(0xFF18263A);
        int tw = poster ? 68 : 40;
        int th = poster ? 96 : 40;
        LinearLayout.LayoutParams thumbLp = new LinearLayout.LayoutParams(dp(tw), dp(th));
        thumbLp.rightMargin = dp(10);
        thumb.setLayoutParams(thumbLp);
        if (channel.icon.length() > 0 && text(search).length() == 0) Thumbs.load(thumb, channel.icon);
        row.addView(thumb);
        final TextView star = new TextView(this);
        star.setText(store.isFav(this, workId(channel)) ? "★" : "☆");
        star.setTextSize(18);
        star.setTextColor(0xFFE2B340);
        star.setGravity(android.view.Gravity.CENTER);
        star.setMinWidth(dp(36));
        star.setMinHeight(dp(36));
        star.setFocusable(false);
        star.setClickable(false);
        TextView name = new TextView(this);
        name.setText(channel.name);
        name.setTextSize(16);
        name.setTextColor(0xFFF4F1E6);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        lp.leftMargin = dp(8);
        lp.rightMargin = dp(8);
        name.setLayoutParams(lp);
        row.setTag(channel);
        row.setLongClickable(true);
        row.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                favoriteWork(channel);
                return true;
            }
        });
        row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (!hasFocus) return;
                focusId = channel.id;
                focusByPlace.put(placeKey(), channel.id);
            }
        });
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (android.os.SystemClock.uptimeMillis() < skipClickUntil) return;
                if (channel.id.startsWith("series:")) {
                    openEpisodes(channel);
                    return;
                }
                if ("live".equals(section) && channel.url.length() > 0) {
                    if (channel.url.equals(previewUrl)) play(channel);
                    else startPreview(channel);
                    return;
                }
                play(channel);
            }
        });
        row.addView(name);
        row.addView(star);
        return row;
    }

    private TextView rowLabel(String label, boolean selected) {
        TextView item = new TextView(this);
        item.setText(label);
        item.setTextSize(15);
        item.setTextColor(selected ? 0xFFFFFFFF : 0xFF8E98AB);
        item.setGravity(android.view.Gravity.LEFT | android.view.Gravity.CENTER_VERTICAL);
        item.setMinHeight(dp(44));
        item.setPadding(dp(12), dp(8), dp(12), dp(8));
        item.setFocusable(true);
        item.setClickable(true);
        item.setActivated(selected);
        item.setSingleLine(true);
        item.setEllipsize(TextUtils.TruncateAt.END);
        item.setBackgroundResource(R.drawable.row_bg);
        return item;
    }

    private void fitPreview() {
        final SurfaceView video = findViewById(R.id.preview_video);
        video.post(new Runnable() {
            @Override
            public void run() {
                int width = video.getWidth();
                if (width <= 0) return;
                int height = width * 9 / 16;
                if (video.getLayoutParams().height != height) {
                    video.getLayoutParams().height = height;
                    video.requestLayout();
                }
            }
        });
    }

    private void play(Channel channel) {
        String sec = channel.id.startsWith("vod:") ? "vod" : channel.id.startsWith("live:") ? "live" : "series";
        releasePreview();
        History.remember(this, sec, channel, History.position(this, channel.id));
        Intent intent = new Intent(this, PlayerActivity.class);
        intent.putExtra("url", channel.url);
        intent.putExtra("name", channel.name);
        intent.putExtra("id", channel.id);
        intent.putExtra("section", sec);
        intent.putExtra("icon", channel.icon);
        intent.putExtra("position", History.position(this, channel.id));
        startActivity(intent);
    }

    private void startPreview(final Channel channel) {
        releasePreview();
        previewChannel = channel;
        previewUrl = channel.url;
        TextView label = findViewById(R.id.preview_name);
        label.setText(channel.name);
        releasePreview();
        previewPlayer = new MediaPlayer();
        previewPlayer.setAudioStreamType(AudioManager.STREAM_MUSIC);
        SurfaceView video = findViewById(R.id.preview_video);
        if (video.getHolder().getSurface() != null) previewPlayer.setDisplay(video.getHolder());
        previewPlayer.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override
            public void onPrepared(MediaPlayer mp) {
                mp.start();
            }
        });
        previewPlayer.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override
            public boolean onError(MediaPlayer mp, int what, int extra) {
                label.setText("Preview failed. Press again for full screen.");
                return true;
            }
        });
        try {
            Map<String, String> headers = new LinkedHashMap<String, String>();
            headers.put("User-Agent", Net.AGENTS[0]);
            previewPlayer.setDataSource(this, Uri.parse(channel.url), headers);
            previewPlayer.prepareAsync();
        } catch (Exception error) {
            label.setText("Preview failed.");
        }
    }

    private void releasePreview() {
        if (previewPlayer == null) return;
        try {
            previewPlayer.reset();
        } catch (Exception ignored) {
        }
        previewPlayer.release();
        previewPlayer = null;
    }

    private void openEpisodes(final Channel series) {
        status.setText("Loading seasons…");
        final String seriesId = series.id.substring("series:".length());
        final Store snapshot = store;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<Channel> found = Catalog.seriesEpisodes(snapshot, seriesId);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            focusByPlace.put(placeKey(), series.id);
                            episodes = found;
                            openSeries = series;
                            seriesStep = 1;
                            focusId = focusByPlace.containsKey(placeKey()) ? focusByPlace.get(placeKey()) : "";
                            restoreFocus = focusId.length() > 0;
                            status.setText(series.name);
                            showCurrentPanel();
                        }
                    });
                } catch (final Exception error) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            status.setTextColor(0xFFE07A6A);
                            status.setText(error.getMessage() == null ? "Could not open this series" : error.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    private String crumb() {
        String where = sectionTitle(section);
        if (seriesStep == 2 && openSeries != null) return where + "   ·   " + openSeries.name + "   ·   " + seasonName;
        if (seriesStep == 1 && openSeries != null) return where + "   ·   " + openSeries.name;
        return where + "   ·   " + selectedGroup;
    }

    private String actionHint() {
        if (seriesStep == 2) return "OK plays. Hold OK to save the series.";
        if (seriesStep == 1) return "OK opens the season. Hold OK to save the series.";
        if ("series".equals(section)) return "OK opens seasons. Hold OK to save the series.";
        if ("vod".equals(section)) return "OK plays. Hold OK to save the movie.";
        if ("live".equals(section)) return "OK previews. Again for full screen. Hold OK to save.";
        return "OK opens. Hold OK to save the title.";
    }

    private String emptyHint() {
        if ("Favorites".equals(selectedGroup) || "fav".equals(section)) return "No favorites yet. Hold OK on a title to save it.";
        if (text(search).length() > 0) return "No match.";
        return "Nothing in this group.";
    }

    private String labelFor(String id) {
        if (openSeries != null && id.equals(openSeries.id)) return openSeries.name;
        for (Channel channel : channels) {
            if (id.equals(channel.id)) return channel.name;
        }
        return "this title";
    }

    private void toast(final String text) {
        final TextView view = findViewById(R.id.toast);
        view.setText(text);
        view.setVisibility(View.VISIBLE);
        view.removeCallbacks(hideToast);
        view.postDelayed(hideToast, 1600);
    }

    private final Runnable hideToast = new Runnable() {
        @Override
        public void run() {
            TextView view = findViewById(R.id.toast);
            if (view != null) view.setVisibility(View.GONE);
        }
    };

    private String placeKey() {
        if (seriesStep == 2 && openSeries != null) return "episodes:" + openSeries.id + ":" + seasonName;
        if (seriesStep == 1 && openSeries != null) return "seasons:" + openSeries.id;
        return section + ":" + selectedGroup;
    }

    private String workId(Channel channel) {
        if (channel.id.startsWith("episode:") && openSeries != null) return openSeries.id;
        return channel.id;
    }

    private void favoriteWork(Channel channel) {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - favAt < 700) return;
        favAt = now;
        skipClickUntil = now + 700;
        String id = workId(channel);
        store.toggleFav(this, id);
        toast(store.isFav(this, id) ? "Saved " + labelFor(id) : "Removed from favorites");
        if ("Favorites".equals(selectedGroup) || "fav".equals(section)) renderGroups();
        else refreshStars();
    }

    private void refreshStars() {
        for (int i = 0; i < panel.getChildCount(); i++) {
            View row = panel.getChildAt(i);
            if (!(row instanceof android.view.ViewGroup) || !(row.getTag() instanceof Channel)) continue;
            Channel channel = (Channel) row.getTag();
            String mark = store.isFav(this, workId(channel)) ? "★" : "☆";
            android.view.ViewGroup box = (android.view.ViewGroup) row;
            for (int j = 0; j < box.getChildCount(); j++) {
                View child = box.getChildAt(j);
                if (child instanceof TextView) {
                    String text = ((TextView) child).getText().toString();
                    if ("★".equals(text) || "☆".equals(text)) ((TextView) child).setText(mark);
                }
            }
        }
    }

    private void focusSaved() {
        View match = null;
        for (int i = 0; i < panel.getChildCount(); i++) {
            View child = panel.getChildAt(i);
            Object tag = child.getTag();
            if (tag instanceof Channel && focusId.equals(((Channel) tag).id)) match = child;
            else if (tag instanceof String && focusId.equals(tag)) match = child;
        }
        if (match == null && focusId.length() == 0 && panel.getChildCount() > 0) match = panel.getChildAt(0);
        if (match == null) return;
        match.requestFocus();
        final View target = match;
        target.post(new Runnable() {
            @Override
            public void run() {
                android.view.ViewParent parent = target.getParent();
                while (parent != null && !(parent instanceof android.widget.ScrollView)) parent = parent.getParent();
                if (parent instanceof android.widget.ScrollView) ((android.widget.ScrollView) parent).smoothScrollTo(0, target.getTop());
            }
        });
    }

    private void focusGroup(String name) {
        for (int i = 0; i < groups.getChildCount(); i++) {
            View child = groups.getChildAt(i);
            if (name.equals(child.getTag())) {
                child.requestFocus();
                return;
            }
        }
    }

    private static boolean isInside(View parent, View child) {
        android.view.ViewParent cursor = child.getParent();
        while (cursor != null) {
            if (cursor == parent) return true;
            cursor = cursor.getParent();
        }
        return false;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if ((keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) && event.getRepeatCount() == 6) {
            View focus = getCurrentFocus();
            if (focus != null && focus.getTag() instanceof Channel) {
                favoriteWork((Channel) focus.getTag());
                return true;
            }
        }
        if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_BOOKMARK || keyCode == KeyEvent.KEYCODE_PROG_RED) {
            View focus = getCurrentFocus();
            if (focus != null && focus.getTag() instanceof Channel) {
                Channel channel = (Channel) focus.getTag();
                favoriteWork(channel);
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void onBackPressed() {
        if (connect.getVisibility() == View.VISIBLE) {
            if (store.saved()) showHome();
            else super.onBackPressed();
            return;
        }
        View focus = getCurrentFocus();
        if (keys.getVisibility() == View.VISIBLE) {
            hideKeys();
            search.requestFocus();
            return;
        }
        if (text(search).length() > 0) {
            search.setText("");
            return;
        }
        if (seriesStep == 2) {
            seriesStep = 1;
            focusId = "season:" + seasonName;
            restoreFocus = true;
            showCurrentPanel();
            return;
        }
        if (seriesStep == 1 || episodes != null) {
            String backId = openSeries == null ? "" : openSeries.id;
            episodes = null;
            seriesStep = 0;
            focusId = backId;
            restoreFocus = true;
            showCurrentPanel();
            return;
        }
        if (panelOpen && seriesStep == 0 && focus != null && isInside(panel, focus)) {
            panelOpen = false;
            closePanel();
            focusGroup(selectedGroup);
            return;
        }
        if (split.getVisibility() == View.VISIBLE) {
            lastGroup.put(section, selectedGroup);
            releasePreview();
            showHome();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onStop() {
        releasePreview();
        super.onStop();
    }

    private static String sectionTitle(String section) {
        if ("vod".equals(section)) return "Movies";
        if ("series".equals(section)) return "Series";
        if ("fav".equals(section)) return "Favorites";
        return "Live TV";
    }

    private Button button(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(0xFF121611);
        button.setTextSize(16);
        button.setAllCaps(false);
        button.setBackgroundResource(R.drawable.button_bg);
        button.setFocusable(true);
        button.setMinHeight(dp(48));
        button.setPadding(dp(16), dp(8), dp(16), dp(8));
        return button;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static String text(EditText field) {
        return field.getText() == null ? "" : field.getText().toString().trim();
    }
}
