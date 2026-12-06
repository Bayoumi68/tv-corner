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
import java.util.Collections;
import java.util.Comparator;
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
    private int seriesToken;
    private final Map<String, Integer> limitByPlace = new HashMap<String, Integer>();
    private final Map<String, String> focusByPlace = new HashMap<String, String>();
    private final Map<String, String> lastGroup = new HashMap<String, String>();
    private Map<String, List<Channel>> currentTree = new LinkedHashMap<String, List<Channel>>();
    private int sortMode;
    private boolean resumeOnHome = true;
    private boolean loading;
    private boolean searchGroupOnly = true;
    private long favAt;
    private long skipClickUntil;
    private String previewUrl = "";
    private int detailToken;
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
    private View searchBox;
    private View caret;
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
        searchBox = findViewById(R.id.search_box);
        caret = findViewById(R.id.search_caret);
        keys = findViewById(R.id.keys);
        search.setInputType(android.text.InputType.TYPE_NULL);
        searchBox.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showKeys();
            }
        });
        searchBox.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                hideIme();
                placeCaret();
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
        findViewById(R.id.open_search).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (split.getVisibility() != View.VISIBLE) {
                    toast("Open a section first");
                    return;
                }
                searchBox.requestFocus();
                showKeys();
            }
        });
        findViewById(R.id.sort_order).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sortMode = (sortMode + 1) % 3;
                String label = sortMode == 1 ? "Year" : sortMode == 2 ? "Rating" : "Server";
                ((Button) v).setText(label);
                if (split.getVisibility() == View.VISIBLE) showCurrentPanel();
            }
        });
        findViewById(R.id.clear_cache).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Catalog.clearCache(MainActivity.this);
                channels = new ArrayList<Channel>();
                toast("Saved lists cleared");
                if (split.getVisibility() == View.VISIBLE && !"fav".equals(section) && section.length() > 0) openSection(section, true);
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
        search.setHint("Search");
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
                placeCaret();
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
        if (resumeOnHome) {
            resumeOnHome = false;
            Channel last = History.last(this);
            if (last != null && last.url.length() > 0) play(last);
        }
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
        status.setText(force ? "Refreshing…" : "Loading " + sectionTitle(next) + "…");
        serverTitle.setText(sectionTitle(next));
        final Store snapshot = store;
        final String label = sectionTitle(next);
        new Thread(new Runnable() {
            @Override
            public void run() {
                Catalog.setProgress(new Catalog.Progress() {
                    private long shownAt;
                    @Override
                    public void onProgress(final long read, final long total) {
                        long now = android.os.SystemClock.uptimeMillis();
                        if (now - shownAt < 500 && read != total) return;
                        shownAt = now;
                        final String line = total > 0
                                ? label + "  " + (read * 100 / total) + "%"
                                : label + "  " + (read / (1024 * 1024)) + " MB";
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (loading) status.setText(line);
                            }
                        });
                    }
                });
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
                } finally {
                    Catalog.setProgress(null);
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
        findViewById(R.id.preview).setVisibility(View.VISIBLE);
        findViewById(R.id.preview_video).setVisibility("live".equals(section) && seriesStep == 0 ? View.VISIBLE : View.GONE);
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
        if (!favoriteChannels.isEmpty() && "fav".equals(section)) {
            List<Channel> liveFavs = new ArrayList<Channel>();
            List<Channel> movieFavs = new ArrayList<Channel>();
            List<Channel> seriesFavs = new ArrayList<Channel>();
            for (Channel channel : favoriteChannels) {
                if (channel.id.startsWith("live:")) liveFavs.add(channel);
                else if (channel.id.startsWith("vod:")) movieFavs.add(channel);
                else seriesFavs.add(channel);
            }
            if (!liveFavs.isEmpty()) tree.put("Live TV", liveFavs);
            if (!movieFavs.isEmpty()) tree.put("Movies", movieFavs);
            if (!seriesFavs.isEmpty()) tree.put("Series", seriesFavs);
        } else if (!favoriteChannels.isEmpty()) {
            tree.put("Favorites", favoriteChannels);
        } else if ("fav".equals(section)) {
            tree.put("Favorites", favoriteChannels);
        }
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
                    if (hasFocus && seriesStep == 0 && !name.equals(selectedGroup) && text(search).length() == 0) {
                        selectedGroup = name;
                        panelOpen = false;
                        paintGroupViews();
                        closePanel();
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
            seriesToken++;
            episodes = null;
            seriesStep = 0;
            openSeries = null;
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
            list = arrange(list);
            renderPanel(list);
            shown = list.size();
        }
        paintSearchHint();
        status.setTextColor(0xFF8E98AB);
        if (text(search).length() > 0) {
            String where = seriesStep == 2 ? "this season" : seriesStep == 1 ? "these seasons" : "the whole list";
            status.setText(shown + " matches in " + where + ". Showing " + Math.min(panelLimit, shown) + ".");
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
            searchBox.setNextFocusDownId(key.getId());
        } else if (first != null) {
            searchBox.setNextFocusDownId(first.getId());
        }
        if (first == null) return;
        first.setNextFocusUpId(searchBox.getId());
        int back = group.getId();
        int previewId = View.NO_ID;
        if (findViewById(R.id.preview).getVisibility() == View.VISIBLE) {
            previewId = findViewById(R.id.preview_story).getVisibility() == View.VISIBLE ? R.id.preview_story : R.id.preview_full;
        }
        for (int i = 0; i < panel.getChildCount(); i++) {
            View row = panel.getChildAt(i);
            if (row.getId() == View.NO_ID) row.setId(View.generateViewId());
            row.setNextFocusLeftId(seriesStep > 0 ? row.getId() : back);
            if (previewId != View.NO_ID) row.setNextFocusRightId(previewId);
            else row.setNextFocusRightId(row.getId());
        }
        if (previewId != View.NO_ID) {
            findViewById(previewId).setNextFocusLeftId(first.getId());
            if (previewId == R.id.preview_story) findViewById(R.id.preview_story).setNextFocusDownId(R.id.preview_full);
        }
    }

    private void showKeys() {
        hideIme();
        keys.setVisibility(View.VISIBLE);
        fillKeys();
        View first = firstKey();
        if (first != null) first.requestFocus();
        searchBox.setActivated(true);
        placeCaret();
    }

    private void hideKeys() {
        if (keys == null) return;
        keys.setVisibility(View.GONE);
        if (searchBox != null) searchBox.setActivated(false);
        placeCaret();
    }

    private void placeCaret() {
        if (caret == null || searchBox == null) return;
        boolean show = searchBox.hasFocus() || keys.getVisibility() == View.VISIBLE;
        caret.setVisibility(show ? View.VISIBLE : View.GONE);
        search.setHint(show ? "" : "Search");
        if (!show) {
            caret.removeCallbacks(blinkCaret);
            caret.setAlpha(1f);
            return;
        }
        caret.post(new Runnable() {
            @Override
            public void run() {
                int limit = searchBox.getWidth() - dp(32);
                if (limit > 0) search.setMaxWidth(limit);
                caret.setTranslationX(0);
                caret.setAlpha(1f);
                caret.removeCallbacks(blinkCaret);
                caret.postDelayed(blinkCaret, 500);
            }
        });
    }

    private final Runnable blinkCaret = new Runnable() {
        @Override
        public void run() {
            if (caret.getVisibility() != View.VISIBLE) return;
            caret.setAlpha(caret.getAlpha() < 0.5f ? 1f : 0f);
            caret.postDelayed(this, 500);
        }
    };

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
                else key.setNextFocusLeftId(key.getId());
                if (c + 1 < grid[r].length) key.setNextFocusRightId(grid[r][c + 1].getId());
                else key.setNextFocusRightId(key.getId());
                if (r > 0) key.setNextFocusUpId(grid[r - 1][Math.min(c, grid[r - 1].length - 1)].getId());
                else key.setNextFocusUpId(key.getId());
                if (r + 1 < grid.length) key.setNextFocusDownId(grid[r + 1][Math.min(c, grid[r + 1].length - 1)].getId());
                else key.setNextFocusDownId(key.getId());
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
                String current = raw(search);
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
            if (text(search).length() > 0 && !Organize.matches(season, Organize.fold(text(search)))) continue;
            TextView item = rowLabel(season + "    " + seasons.get(season), false);
            item.setTag("season:" + season);
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    focusByPlace.put(placeKey(), "season:" + season);
                    String leaving = placeKey();
                    limitByPlace.put(leaving, panelLimit);
                    seriesStep = 2;
                    seasonName = season;
                    Integer savedLimit = limitByPlace.get(placeKey());
                    panelLimit = savedLimit == null ? PAGE : savedLimit.intValue();
                    focusId = focusByPlace.containsKey(placeKey()) ? focusByPlace.get(placeKey()) : "";
                    restoreFocus = true;
                    panelOpen = true;
                    showCurrentPanel();
                }
            });
            item.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    if (hasFocus) {
                        focusId = "season:" + season;
                        focusByPlace.put(placeKey(), focusId);
                        if (openSeries != null) showFacts(openSeries);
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
                    limitByPlace.put(placeKey(), panelLimit);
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
        TextView meta = new TextView(this);
        String metaText = metaLine(channel);
        meta.setText(metaText);
        meta.setTextSize(13);
        meta.setTextColor(0xFF8E98AB);
        meta.setVisibility(metaText.length() == 0 ? View.GONE : View.VISIBLE);
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        words.addView(name);
        words.addView(meta);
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
                showFacts(channel);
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
        row.addView(words);
        if ("fav".equals(section)) {
            final TextView remove = rowLabel("Remove", false);
            remove.setMinWidth(dp(88));
            remove.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (store.isFav(MainActivity.this, workId(channel))) favoriteWork(channel);
                }
            });
            row.addView(remove);
        }
        row.addView(star);
        return row;
    }

    private String metaLine(Channel channel) {
        String year = channel.date.length() >= 4 ? channel.date.substring(0, 4) : channel.date;
        if (!year.matches("\\d{4}")) year = "";
        String rating = channel.rating;
        if (year.length() == 0) return rating;
        if (rating.length() == 0) return year;
        return year + "   ·   " + rating;
    }

    private List<Channel> arrange(List<Channel> list) {
        if (list == null || sortMode == 0) return list;
        List<Channel> copy = new ArrayList<Channel>(list);
        Collections.sort(copy, new Comparator<Channel>() {
            @Override
            public int compare(Channel a, Channel b) {
                if (sortMode == 1) return yearOf(b).compareTo(yearOf(a));
                return ratingOf(b).compareTo(ratingOf(a));
            }
        });
        return copy;
    }

    private String yearOf(Channel channel) {
        return channel.date.length() >= 4 ? channel.date.substring(0, 4) : "";
    }

    private Float ratingOf(Channel channel) {
        try {
            return Float.valueOf(channel.rating);
        } catch (Exception ignored) {
            return Float.valueOf(0f);
        }
    }

    private void paintSearchHint() {
        if (seriesStep == 2) search.setHint("Search this season");
        else if (seriesStep == 1) search.setHint("Search seasons");
        else if ("vod".equals(section)) search.setHint("Search all movies");
        else if ("series".equals(section)) search.setHint("Search all series");
        else if ("fav".equals(section)) search.setHint("Search favorites");
        else search.setHint("Search all channels");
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

    private void showFacts(final Channel channel) {
        final int token = ++detailToken;
        boolean live = channel.id.startsWith("live:");
        boolean canAsk = (live || channel.id.startsWith("vod:") || channel.id.startsWith("series:")) && !"m3u".equals(store.kind);
        boolean complete = live ? channel.factsLoaded : (channel.plot.length() > 0 && channel.cast.length() > 0 && channel.date.length() > 0);
        if (complete) channel.factsLoaded = true;
        boolean waiting = canAsk && !channel.factsLoaded;
        bindFacts(channel, waiting);
        if (!waiting) return;
        final Store snapshot = store;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (channel.id.startsWith("live:")) {
                        String guide = Catalog.guide(snapshot, channel.id);
                        if (guide.length() > 0) channel.plot = guide;
                    } else {
                        Catalog.fillFacts(snapshot, channel);
                    }
                } catch (Exception ignored) {
                }
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (token != detailToken) return;
                        channel.factsLoaded = true;
                        bindFacts(channel, false);
                    }
                });
            }
        }).start();
    }

    private void bindFacts(Channel channel, boolean waiting) {
        findViewById(R.id.preview).setVisibility(View.VISIBLE);
        boolean live = channel.id.startsWith("live:");
        findViewById(R.id.preview_video).setVisibility(live ? View.VISIBLE : View.GONE);
        ImageView poster = findViewById(R.id.preview_poster);
        poster.setVisibility(live ? View.GONE : View.VISIBLE);
        if (!live) Thumbs.load(poster, channel.icon);
        TextView name = findViewById(R.id.preview_name);
        name.setText(channel.name);
        TextView date = findViewById(R.id.preview_date);
        date.setText(channel.date);
        date.setVisibility(channel.date.length() == 0 ? View.GONE : View.VISIBLE);
        TextView cast = findViewById(R.id.preview_cast);
        cast.setText(channel.cast.length() == 0 ? "" : "Cast  " + channel.cast);
        cast.setVisibility(channel.cast.length() == 0 ? View.GONE : View.VISIBLE);
        String story = channel.plot;
        if (story.length() == 0 && channel.id.startsWith("episode:") && openSeries != null) story = openSeries.plot;
        TextView plot = findViewById(R.id.preview_plot);
        if (waiting && story.length() == 0) plot.setText(channel.id.startsWith("live:") ? "Loading the guide…" : "Loading details…");
        else if (story.length() == 0 && (channel.id.startsWith("vod:") || channel.id.startsWith("series:") || channel.id.startsWith("episode:"))) {
            plot.setText("No plot from the server.");
        } else {
            plot.setText(story);
        }
        findViewById(R.id.preview_full).setVisibility(channel.url.length() > 0 ? View.VISIBLE : View.GONE);
        if (live) fitPreview();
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
        int position = History.position(this, channel.id);
        Channel last = History.last(this);
        if (position == 0 && last != null && channel.id.equals(last.id)) position = History.lastPosition(this);
        Intent intent = new Intent(this, PlayerActivity.class);
        intent.putExtra("url", channel.url);
        intent.putExtra("name", channel.name);
        intent.putExtra("id", channel.id);
        intent.putExtra("section", sec);
        intent.putExtra("icon", channel.icon);
        intent.putExtra("position", position);
        ArrayList<String> ids = new ArrayList<String>();
        ArrayList<String> names = new ArrayList<String>();
        ArrayList<String> urls = new ArrayList<String>();
        ArrayList<String> icons = new ArrayList<String>();
        int at = 0;
        for (Channel item : queueFor(channel)) {
            if (item.url == null || item.url.length() == 0) continue;
            if (item.id.equals(channel.id)) at = ids.size();
            ids.add(item.id);
            names.add(item.name);
            urls.add(item.url);
            icons.add(item.icon == null ? "" : item.icon);
        }
        intent.putStringArrayListExtra("ids", ids);
        intent.putStringArrayListExtra("names", names);
        intent.putStringArrayListExtra("urls", urls);
        intent.putStringArrayListExtra("icons", icons);
        intent.putExtra("index", at);
        startActivity(intent);
    }

    private List<Channel> queueFor(Channel channel) {
        List<Channel> queue = new ArrayList<Channel>();
        if (channel.id.startsWith("episode:") && episodes != null) {
            queue.addAll(episodes);
            return queue;
        }
        List<Channel> group = currentTree.get(selectedGroup);
        if (group == null || group.isEmpty()) {
            queue.add(channel);
            return queue;
        }
        int at = 0;
        for (int i = 0; i < group.size(); i++) {
            if (group.get(i).id.equals(channel.id)) at = i;
        }
        int from = Math.max(0, at - 30);
        int to = Math.min(group.size(), at + 31);
        queue.addAll(group.subList(from, to));
        return queue;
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
        final int token = ++seriesToken;
        final String leaving = placeKey();
        final int leavingLimit = panelLimit;
        focusByPlace.put(leaving, series.id);
        limitByPlace.put(leaving, leavingLimit);
        final String seriesId = series.id.startsWith("series:") ? series.id.substring("series:".length()) : series.id;
        final Store snapshot = store;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<Channel> found = Catalog.seriesEpisodes(snapshot, seriesId);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (token != seriesToken) return;
                            episodes = found;
                            openSeries = series;
                            seriesStep = 1;
                            seasonName = "";
                            Integer savedLimit = limitByPlace.get(placeKey());
                            panelLimit = savedLimit == null ? PAGE : savedLimit.intValue();
                            String savedFocus = focusByPlace.get(placeKey());
                            focusId = savedFocus == null ? "" : savedFocus;
                            restoreFocus = true;
                            panelOpen = true;
                            status.setText(series.name);
                            showCurrentPanel();
                        }
                    });
                } catch (final Exception error) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (token != seriesToken) return;
                            status.setTextColor(0xFFE07A6A);
                            status.setText(error.getMessage() == null ? "Could not open this series" : error.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    private boolean backOneLevel() {
        if (seriesStep == 2 && openSeries != null) {
            if (focusId.length() > 0) focusByPlace.put(placeKey(), focusId);
            limitByPlace.put(placeKey(), panelLimit);
            seriesStep = 1;
            Integer savedLimit = limitByPlace.get(placeKey());
            panelLimit = savedLimit == null ? PAGE : savedLimit.intValue();
            String savedFocus = focusByPlace.get(placeKey());
            focusId = savedFocus == null ? "season:" + seasonName : savedFocus;
            restoreFocus = true;
            panelOpen = true;
            showCurrentPanel();
            return true;
        }
        if (seriesStep == 1 && openSeries != null) {
            String seriesId = openSeries.id;
            if (focusId.length() > 0) focusByPlace.put(placeKey(), focusId);
            limitByPlace.put(placeKey(), panelLimit);
            seriesToken++;
            seriesStep = 0;
            episodes = null;
            openSeries = null;
            seasonName = "";
            Integer savedLimit = limitByPlace.get(placeKey());
            panelLimit = savedLimit == null ? PAGE : savedLimit.intValue();
            focusId = seriesId;
            reveal(seriesId);
            restoreFocus = true;
            panelOpen = true;
            showCurrentPanel();
            return true;
        }
        return false;
    }

    private void reveal(String id) {
        List<Channel> list = text(search).length() > 0 ? filter(channels) : currentTree.get(selectedGroup);
        if (list == null) return;
        for (int i = 0; i < list.size(); i++) {
            if (id.equals(list.get(i).id) && i >= panelLimit) panelLimit = ((i / PAGE) + 1) * PAGE;
        }
    }

    private String crumb() {
        String where = sectionTitle(section);
        if (seriesStep == 2 && openSeries != null) return where + "   ·   " + openSeries.name + "   ·   " + seasonName;
        if (seriesStep == 1 && openSeries != null) return where + "   ·   " + openSeries.name;
        return where + "   ·   " + selectedGroup;
    }

    private String actionHint() {
        if (seriesStep == 2) return "OK plays this episode. Left or Back returns to the seasons.";
        if (seriesStep == 1) return "OK opens this season. Left or Back returns to the series.";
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
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN && keys.getVisibility() == View.VISIBLE) {
            int direction = 0;
            if (event.getKeyCode() == KeyEvent.KEYCODE_DPAD_LEFT) direction = View.FOCUS_LEFT;
            else if (event.getKeyCode() == KeyEvent.KEYCODE_DPAD_RIGHT) direction = View.FOCUS_RIGHT;
            else if (event.getKeyCode() == KeyEvent.KEYCODE_DPAD_UP) direction = View.FOCUS_UP;
            else if (event.getKeyCode() == KeyEvent.KEYCODE_DPAD_DOWN) direction = View.FOCUS_DOWN;
            View focus = getCurrentFocus();
            if (direction != 0 && focus != null && isInside(keys, focus)) {
                View next = focus.focusSearch(direction);
                if (next == null || !isInside(keys, next)) return true;
            }
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN
                && event.getKeyCode() == KeyEvent.KEYCODE_DPAD_LEFT
                && seriesStep > 0) {
            View focus = getCurrentFocus();
            if (focus != null && isInside(panel, focus)) {
                backOneLevel();
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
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
            focusGroup(selectedGroup);
            return;
        }
        if (text(search).length() > 0 && seriesStep == 0) {
            search.setText("");
            return;
        }
        if (backOneLevel()) return;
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

    private static String raw(EditText field) {
        return field.getText() == null ? "" : field.getText().toString();
    }

    private static String text(EditText field) {
        return field.getText() == null ? "" : field.getText().toString().trim();
    }
}
