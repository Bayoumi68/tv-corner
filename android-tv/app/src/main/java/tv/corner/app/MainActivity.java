package tv.corner.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Rect;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class MainActivity extends Activity {
    private static final int PAGE = 40;
    private View browse;
    private View caret;
    private boolean confirmRemove;
    private View connect;
    private TextView connectError;
    private int detailToken;
    private long favAt;
    private LinearLayout fileList;
    private TextView filePathView;
    private View filePick;
    private TextView fileStatus;
    private LinearLayout groups;
    private View home;
    private LinearLayout keys;
    private boolean loading;
    private EditText m3uField;
    private Channel openSeries;
    private LinearLayout panel;
    private boolean panelOpen;
    private EditText passField;
    private boolean pickFiltering;
    private File pickFolder;
    private boolean pickFromManage;
    private int pickToken;
    private Channel previewChannel;
    private boolean previewHold;
    private MediaPlayer previewPlayer;
    private boolean restoreFocus;
    private int screenBeforeServer;
    private EditText search;
    private View searchBox;
    private int seriesStep;
    private int seriesToken;
    private EditText serverField;
    private TextView serverTitle;
    private long skipClickUntil;
    private int sortMode;
    private View split;
    private TextView status;
    private Store store;
    private EditText userField;
    private List<Channel> channels = new ArrayList();
    private List<Channel> episodes = null;
    private String title = "";
    private String section = "live";
    private String selectedGroup = "All";
    private int panelLimit = PAGE;
    private String seasonName = "";
    private String focusId = "";
    private final Map<String, Integer> limitByPlace = new HashMap();
    private final Map<String, String> focusByPlace = new HashMap();
    private final Map<String, String> lastGroup = new HashMap();
    private Map<String, List<Channel>> currentTree = new LinkedHashMap();
    private boolean searchGroupOnly = true;
    private String previewUrl = "";
    private String keyMode = "en";
    private String pickMode = "";
    private String pickQuery = "";
    private String managedPath = "";
    private String pickReturnPath = "";
    private final Runnable runSearch = new Runnable() {
        @Override
        public void run() {
            if (!MainActivity.this.loading && MainActivity.this.split.getVisibility() == 0) {
                MainActivity.this.panelLimit = MainActivity.PAGE;
                if (MainActivity.text(MainActivity.this.search).length() == 0) {
                    MainActivity.this.panelOpen = false;
                    MainActivity.this.closePanel();
                } else {
                    MainActivity.this.panelOpen = true;
                    MainActivity.this.showCurrentPanel();
                }
            }
        }
    };
    private final Runnable blinkCaret = new Runnable() {
        @Override
        public void run() {
            if (MainActivity.this.caret.getVisibility() != 0) {
                return;
            }
            MainActivity.this.caret.setAlpha(MainActivity.this.caret.getAlpha() < 0.5f ? 1.0f : 0.0f);
            MainActivity.this.caret.postDelayed(this, 500L);
        }
    };
    private final Runnable hideToast = new Runnable() {
        @Override
        public void run() {
            TextView view = (TextView) MainActivity.this.findViewById(R.id.toast);
            if (view != null) {
                view.setVisibility(8);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        this.store = Store.load(this);
        this.browse = findViewById(R.id.browse);
        this.connect = findViewById(R.id.connect);
        this.home = findViewById(R.id.home);
        this.split = findViewById(R.id.split);
        this.groups = (LinearLayout) findViewById(R.id.groups);
        this.panel = (LinearLayout) findViewById(R.id.panel);
        this.status = (TextView) findViewById(R.id.status);
        this.serverTitle = (TextView) findViewById(R.id.server_title);
        this.connectError = (TextView) findViewById(R.id.connect_error);
        this.search = (EditText) findViewById(R.id.search);
        this.searchBox = findViewById(R.id.search_box);
        this.caret = findViewById(R.id.search_caret);
        this.keys = (LinearLayout) findViewById(R.id.keys);
        this.search.setInputType(0);
        this.searchBox.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MainActivity.this.showKeys();
            }
        });
        this.searchBox.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                MainActivity.this.hideIme();
                MainActivity.this.placeCaret();
            }
        });
        this.serverField = (EditText) findViewById(R.id.server);
        this.userField = (EditText) findViewById(R.id.username);
        this.passField = (EditText) findViewById(R.id.password);
        this.m3uField = (EditText) findViewById(R.id.m3u);
        this.serverField.setText(this.store.server);
        this.userField.setText(this.store.username);
        this.passField.setText(this.store.password);
        this.m3uField.setText(this.store.m3u);
        findViewById(R.id.connect_xtream).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MainActivity.this.store.kind = "xtream";
                MainActivity.this.store.server = MainActivity.text(MainActivity.this.serverField);
                MainActivity.this.store.username = MainActivity.text(MainActivity.this.userField);
                MainActivity.this.store.password = MainActivity.text(MainActivity.this.passField);
                MainActivity.this.store.save(MainActivity.this);
                MainActivity.this.showHome();
            }
        });
        findViewById(R.id.connect_m3u).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MainActivity.this.store.kind = "m3u";
                MainActivity.this.store.m3u = MainActivity.text(MainActivity.this.m3uField);
                MainActivity.this.store.save(MainActivity.this);
                MainActivity.this.showHome();
            }
        });
        findViewById(R.id.open_server).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MainActivity.this.showConnect();
            }
        });
        findViewById(R.id.home_server).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MainActivity.this.showConnect();
            }
        });
        findViewById(R.id.add_playlist).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!"live".equals(MainActivity.this.section) || MainActivity.this.split.getVisibility() != 0) {
                    MainActivity.this.toast("Open Live TV first");
                } else {
                    MainActivity.this.openPicker("manage");
                }
            }
        });
        findViewById(R.id.refresh).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (MainActivity.this.split.getVisibility() == 0 && !"fav".equals(MainActivity.this.section)) {
                    MainActivity.this.openSection(MainActivity.this.section, true);
                }
            }
        });
        findViewById(R.id.open_search).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (MainActivity.this.split.getVisibility() != 0) {
                    MainActivity.this.toast("Open a section first");
                } else {
                    MainActivity.this.searchBox.requestFocus();
                    MainActivity.this.showKeys();
                }
            }
        });
        findViewById(R.id.sort_order).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String label;
                MainActivity.this.sortMode = (MainActivity.this.sortMode + 1) % 3;
                if (MainActivity.this.sortMode == 1) {
                    label = "Year";
                } else {
                    label = MainActivity.this.sortMode == 2 ? "Rating" : "Server";
                }
                ((Button) v).setText(label);
                if (MainActivity.this.split.getVisibility() == 0) {
                    MainActivity.this.showCurrentPanel();
                }
            }
        });
        findViewById(R.id.clear_cache).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Catalog.clearCache(MainActivity.this);
                MainActivity.this.channels = new ArrayList();
                MainActivity.this.toast("Saved lists cleared");
                if (MainActivity.this.split.getVisibility() == 0 && !"fav".equals(MainActivity.this.section) && MainActivity.this.section.length() > 0) {
                    MainActivity.this.openSection(MainActivity.this.section, true);
                }
            }
        });
        findViewById(R.id.open_live).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MainActivity.this.openSection("live", false);
            }
        });
        findViewById(R.id.open_movies).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MainActivity.this.openSection("vod", false);
            }
        });
        findViewById(R.id.open_series).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MainActivity.this.openSection("series", false);
            }
        });
        findViewById(R.id.open_favs).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MainActivity.this.openFavorites();
            }
        });
        findViewById(R.id.read_usb).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MainActivity.this.tryUsb(false);
            }
        });
        this.filePick = findViewById(R.id.file_pick);
        this.fileList = (LinearLayout) findViewById(R.id.file_pick_list);
        this.filePathView = (TextView) findViewById(R.id.file_pick_path);
        this.fileStatus = (TextView) findViewById(R.id.file_pick_status);
        findViewById(R.id.file_pick_up).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MainActivity.this.pickerUp();
            }
        });
        findViewById(R.id.file_pick_find).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MainActivity.this.togglePickKeys();
            }
        });
        findViewById(R.id.file_pick_add).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MainActivity.this.pickFromManage = true;
                MainActivity.this.pickMode = "group";
                MainActivity.this.pickFolder = null;
                MainActivity.this.pickQuery = "";
                MainActivity.this.confirmRemove = false;
                MainActivity.this.showPicker();
            }
        });
        findViewById(R.id.file_pick_update).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MainActivity.this.refreshManaged();
            }
        });
        findViewById(R.id.file_pick_delete).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MainActivity.this.deleteManaged();
            }
        });
        findViewById(R.id.pick_login).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MainActivity.this.openPicker("login");
            }
        });
        findViewById(R.id.pick_m3u).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MainActivity.this.openPicker("m3u");
            }
        });
        findViewById(R.id.search_scope).setVisibility(8);
        this.search.setHint("Search");
        findViewById(R.id.preview_full).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (MainActivity.this.previewChannel != null) {
                    MainActivity.this.play(MainActivity.this.previewChannel);
                }
            }
        });
        SurfaceView video = (SurfaceView) findViewById(R.id.preview_video);
        video.getHolder().addCallback(new SurfaceHolder.Callback() {
            @Override
            public void surfaceCreated(SurfaceHolder holder) {
                if (MainActivity.this.previewPlayer != null) {
                    MainActivity.this.previewPlayer.setDisplay(holder);
                }
            }

            @Override
            public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            }

            @Override
            public void surfaceDestroyed(SurfaceHolder holder) {
                if (MainActivity.this.previewPlayer != null) {
                    MainActivity.this.previewPlayer.setDisplay(null);
                }
            }
        });
        this.search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                MainActivity.this.search.removeCallbacks(MainActivity.this.runSearch);
                MainActivity.this.search.postDelayed(MainActivity.this.runSearch, 0L);
                MainActivity.this.placeCaret();
            }
        });
        tryUsb(true);
    }

    public void tryUsb(final boolean automatic) {
        if (!automatic) {
            this.connectError.setText("Looking for tvcorner.txt…");
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    File file = UsbConfig.find();
                    if (file == null) {
                        MainActivity.this.runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (!automatic) {
                                    MainActivity.this.connectError.setText("Could not find tvcorner.txt. Put it on the USB stick and try again.");
                                    MainActivity.this.showConnect();
                                } else if (MainActivity.this.store.saved()) {
                                    MainActivity.this.showHome();
                                } else {
                                    MainActivity.this.showConnect();
                                }
                            }
                        });
                    } else {
                        final String text = UsbConfig.read(file);
                        MainActivity.this.runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                try {
                                    UsbConfig.apply(MainActivity.this.store, text);
                                    MainActivity.this.serverField.setText(MainActivity.this.store.server);
                                    MainActivity.this.userField.setText(MainActivity.this.store.username);
                                    MainActivity.this.passField.setText(MainActivity.this.store.password);
                                    MainActivity.this.m3uField.setText(MainActivity.this.store.m3u);
                                    MainActivity.this.store.save(MainActivity.this);
                                    MainActivity.this.showHome();
                                } catch (Exception error) {
                                    MainActivity.this.connectError.setText(error.getMessage());
                                    MainActivity.this.showConnect();
                                }
                            }
                        });
                    }
                } catch (Exception error) {
                    MainActivity.this.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            MainActivity.this.connectError.setText(error.getMessage() == null ? "Could not read the USB stick" : error.getMessage());
                            if (!automatic || !MainActivity.this.store.saved()) {
                                MainActivity.this.showConnect();
                            } else {
                                MainActivity.this.showHome();
                            }
                        }
                    });
                }
            }
        }).start();
    }

    public void openPicker(String mode) {
        this.pickMode = mode;
        this.pickFolder = null;
        this.pickQuery = "";
        this.pickFromManage = false;
        this.confirmRemove = false;
        this.filePick.setVisibility(0);
        this.filePick.bringToFront();
        lockBehind(true);
        holdPickerFocus();
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission("android.permission.READ_EXTERNAL_STORAGE") != 0) {
            this.fileStatus.setText("Allow storage access, then the folders will appear.");
            requestPermissions(new String[]{"android.permission.READ_EXTERNAL_STORAGE"}, 21);
        } else if (!"manage".equals(mode)) {
            showPicker();
        } else {
            showManager();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == 21 && this.filePick.getVisibility() == 0) {
            if (!"manage".equals(this.pickMode)) {
                showPicker();
            } else {
                showManager();
            }
        }
    }

    public void showManager() {
        this.pickMode = "manage";
        hidePickKeys();
        ((TextView) findViewById(R.id.file_pick_title)).setText("Playlist groups");
        this.filePathView.setText("Extra groups only. The main server stays.");
        browseTools(false);
        ((Button) findViewById(R.id.file_pick_delete)).setText("Delete");
        this.fileList.removeAllViews();
        if (this.store.playlists.isEmpty()) {
            this.fileList.addView(pickerRow("No playlist groups yet. Press Add.", null));
            this.fileStatus.setText("Add reads a file from the USB stick.");
            this.managedPath = "";
            chainPicker(findViewById(R.id.file_pick_add));
            return;
        }
        for (final String path : this.store.playlists) {
            TextView row = pickerRow(Catalog.playlistTitle(path) + "\n" + path, null);
            row.setFocusable(true);
            row.setClickable(true);
            row.setTag(path);
            row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    if (hasFocus) {
                        if (!path.equals(MainActivity.this.managedPath)) {
                            MainActivity.this.confirmRemove = false;
                        }
                        MainActivity.this.managedPath = path;
                        ((Button) MainActivity.this.findViewById(R.id.file_pick_delete)).setText("Delete");
                    }
                }
            });
            this.fileList.addView(row);
        }
        this.fileStatus.setText(this.store.playlists.size() + " groups. Update reads the file again. Delete removes the group.");
        if (this.fileList.getChildAt(0) != null) {
            chainPicker(this.fileList.getChildAt(0));
        } else {
            chainPicker(findViewById(R.id.file_pick_add));
        }
    }

    public void showPicker() {
        final int token = this.pickToken + 1;
        this.pickToken = token;
        final File folder = this.pickFolder;
        final String query = this.pickQuery.toLowerCase(Locale.US);
        this.filePathView.setText(folder == null ? "Storage and USB" : folder.getAbsolutePath());
        ((TextView) findViewById(R.id.file_pick_title)).setText("group".equals(this.pickMode) ? "Choose a playlist" : "login".equals(this.pickMode) ? "Choose the login file" : "Choose the M3U file");
        browseTools(true);
        this.fileStatus.setText(query.length() == 0 ? "Reading folders…" : "Find: " + this.pickQuery);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<File> rows = new ArrayList<>();
                boolean stuck = false;
                if (folder == null) {
                    rows.addAll(UsbConfig.roots());
                } else {
                    File[] kids = UsbConfig.listFiles(folder);
                    if (kids == null) {
                        stuck = true;
                    } else {
                        for (File kid : kids) {
                            if (!kid.getName().startsWith(".") && ((kid.isDirectory() || kid.isFile()) && (query.length() <= 0 || kid.getName().toLowerCase(Locale.US).contains(query)))) {
                                rows.add(kid);
                            }
                        }
                    }
                }
                final boolean unreadable = stuck;
                Collections.sort(rows, new Comparator<File>() {
                    @Override
                    public int compare(File a, File b) {
                        int rankA;
                        int rankB = 1;
                        if (a.isDirectory()) {
                            rankA = 0;
                        } else {
                            rankA = MainActivity.this.playlistFile(a) ? 1 : 2;
                        }
                        if (b.isDirectory()) {
                            rankB = 0;
                        } else if (!MainActivity.this.playlistFile(b)) {
                            rankB = 2;
                        }
                        return rankA != rankB ? rankA - rankB : a.getName().compareToIgnoreCase(b.getName());
                    }
                });
                MainActivity.this.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (token == MainActivity.this.pickToken && MainActivity.this.filePick.getVisibility() == 0 && !"manage".equals(MainActivity.this.pickMode)) {
                            MainActivity.this.fileList.removeAllViews();
                            if (MainActivity.this.pickFiltering) {
                                MainActivity.this.fileStatus.setText("Find: " + MainActivity.this.pickQuery);
                            } else if (unreadable) {
                                MainActivity.this.fileStatus.setText("This folder did not answer. Press Back.");
                            } else {
                                MainActivity.this.fileStatus.setText(rows.size() + (folder == null ? " places. OK opens a folder." : " items. OK opens. Back goes up."));
                            }
                            if (rows.isEmpty()) {
                                MainActivity.this.fileList.addView(MainActivity.this.pickerRow(folder == null ? "No storage found. Connect the USB stick." : unreadable ? "Cannot read this folder." : "Nothing in this folder.", null));
                            }
                            View focus = null;
                            Iterator it = rows.iterator();
                            while (true) {
                                if (!it.hasNext()) {
                                    break;
                                }
                                File file = (File) it.next();
                                View row = MainActivity.this.pickerRow(MainActivity.this.pickerLabel(file, folder == null), file);
                                MainActivity.this.fileList.addView(row);
                                if (file.getAbsolutePath().equals(MainActivity.this.pickReturnPath)) {
                                    focus = row;
                                } else if (focus == null) {
                                    focus = row;
                                }
                            }
                            if (focus == null && MainActivity.this.fileList.getChildCount() > 0) {
                                focus = MainActivity.this.fileList.getChildAt(0);
                            }
                            MainActivity.this.chainPicker(MainActivity.this.pickFiltering ? null : focus);
                        }
                    }
                });
            }
        }).start();
    }

    private void browseTools(boolean browsing) {
        findViewById(R.id.file_pick_up).setVisibility(browsing ? 0 : 8);
        findViewById(R.id.file_pick_find).setVisibility(browsing ? 0 : 8);
        findViewById(R.id.file_pick_add).setVisibility(browsing ? 8 : 0);
        findViewById(R.id.file_pick_update).setVisibility(browsing ? 8 : 0);
        findViewById(R.id.file_pick_delete).setVisibility(browsing ? 8 : 0);
    }

    public boolean playlistFile(File file) {
        String name = file.getName().toLowerCase(Locale.US);
        return name.endsWith(".m3u") || name.endsWith(".m3u8") || name.endsWith(".txt");
    }

    public String pickerLabel(File file, boolean root) {
        if (root) {
            return file.getName() + "\n" + file.getAbsolutePath();
        }
        if (file.isDirectory()) {
            return "Folder    " + file.getName();
        }
        String size = fileSize(file.length());
        return playlistFile(file) ? "Playlist    " + file.getName() + "    " + size : "File    " + file.getName() + "    " + size;
    }

    private String fileSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1048576) {
            return (bytes / 1024) + " KB";
        }
        Locale locale = Locale.US;
        double d = bytes;
        Double.isNaN(d);
        return String.format(locale, "%.1f MB", Double.valueOf(d / 1048576.0d));
    }

    private boolean pickAccepts(File file) {
        String name = file.getName().toLowerCase(Locale.US);
        if ("m3u".equals(this.pickMode)) {
            return name.endsWith(".m3u") || name.endsWith(".m3u8");
        }
        return file.isFile();
    }

    private String pickerLabel(File file) {
        return file.isDirectory() ? file.getName() + "    folder" : file.getName();
    }

    public TextView pickerRow(String label, final File file) {
        TextView row = new TextView(this);
        row.setText(label);
        row.setTextSize(16.0f);
        row.setTextColor(label.startsWith("Playlist") ? -1588614 : label.startsWith("File") ? -6642794 : -722949);
        row.setMaxLines(3);
        row.setMinHeight(dp(48));
        row.setGravity(16);
        row.setPadding(dp(12), dp(8), dp(12), dp(8));
        row.setBackgroundResource(R.drawable.row_bg);
        row.setId(View.generateViewId());
        row.setFocusable(true);
        row.setClickable(file != null);
        row.setNextFocusLeftId(row.getId());
        row.setNextFocusRightId(row.getId());
        row.setNextFocusUpId(row.getId());
        row.setNextFocusDownId(row.getId());
        if (file != null) {
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (file.isDirectory()) {
                        MainActivity.this.pickReturnPath = "";
                        MainActivity.this.pickFolder = file;
                        MainActivity.this.pickQuery = "";
                        MainActivity.this.hidePickKeys();
                        MainActivity.this.showPicker();
                        return;
                    }
                    MainActivity.this.choosePicked(file);
                }
            });
        }
        return row;
    }

    public void choosePicked(final File file) {
        this.connectError.setText("Reading " + file.getName() + "…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!"group".equals(MainActivity.this.pickMode) && !"m3u".equals(MainActivity.this.pickMode)) {
                        final String body = UsbConfig.read(file);
                        MainActivity.this.runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                String str;
                                try {
                                    UsbConfig.apply(MainActivity.this.store, body);
                                    MainActivity.this.serverField.setText(MainActivity.this.store.server);
                                    MainActivity.this.userField.setText(MainActivity.this.store.username);
                                    MainActivity.this.passField.setText(MainActivity.this.store.password);
                                    MainActivity.this.m3uField.setText(MainActivity.this.store.m3u);
                                    MainActivity.this.store.save(MainActivity.this);
                                    MainActivity.this.closePicker();
                                    TextView textView = MainActivity.this.connectError;
                                    if ("m3u".equals(MainActivity.this.store.kind)) {
                                        str = "Playlist loaded from the file. Press Open playlist.";
                                    } else {
                                        str = "Login loaded. Press Connect.";
                                    }
                                    textView.setText(str);
                                } catch (Exception error) {
                                    MainActivity.this.connectError.setText(error.getMessage());
                                }
                            }
                        });
                        return;
                    }
                    final String path = file.getAbsolutePath();
                    if ("group".equals(MainActivity.this.pickMode)) {
                        Catalog.loadM3u(path);
                    }
                    MainActivity.this.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            StringBuilder sb;
                            String str;
                            if ("group".equals(MainActivity.this.pickMode)) {
                                boolean had = MainActivity.this.store.upsertPlaylist(MainActivity.this, path);
                                String name = Catalog.playlistTitle(path);
                                MainActivity.this.lastGroup.put("live", name);
                                MainActivity.this.closePicker();
                                MainActivity mainActivity = MainActivity.this;
                                if (had) {
                                    sb = new StringBuilder();
                                    str = "Updated ";
                                } else {
                                    sb = new StringBuilder();
                                    str = "Added ";
                                }
                                mainActivity.toast(sb.append(str).append(name).toString());
                                MainActivity.this.openSection("live", true);
                                return;
                            }
                            MainActivity.this.store.kind = "m3u";
                            MainActivity.this.store.m3u = path;
                            MainActivity.this.m3uField.setText(path);
                            MainActivity.this.store.save(MainActivity.this);
                            MainActivity.this.closePicker();
                            MainActivity.this.connectError.setText("Playlist selected. Press Open playlist.");
                        }
                    });
                } catch (Exception error) {
                    MainActivity.this.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            String message = error.getMessage() == null ? "Could not read that file" : error.getMessage();
                            MainActivity.this.fileStatus.setText(message);
                            MainActivity.this.connectError.setText(message);
                        }
                    });
                }
            }
        }).start();
    }

    public void closePicker() {
        this.pickToken++;
        hidePickKeys();
        lockBehind(false);
        this.filePick.setVisibility(8);
        View playlists = findViewById(R.id.add_playlist);
        if (playlists.getVisibility() != 0) {
            if ("group".equals(this.pickMode) || "manage".equals(this.pickMode)) {
                return;
            }
            findViewById("login".equals(this.pickMode) ? R.id.pick_login : R.id.pick_m3u).requestFocus();
            return;
        }
        playlists.requestFocus();
    }

    private boolean pickerBack() {
        if (this.filePick.getVisibility() != 0) {
            return false;
        }
        View keysBox = findViewById(R.id.file_pick_keys);
        if (keysBox.getVisibility() == 0) {
            hidePickKeys();
            return true;
        }
        if (this.pickQuery.length() > 0 && !"manage".equals(this.pickMode)) {
            this.pickQuery = "";
            showPicker();
            return true;
        }
        if ("manage".equals(this.pickMode)) {
            closePicker();
            return true;
        }
        if (this.pickFolder != null) {
            pickerUp();
            return true;
        }
        if (this.pickFromManage) {
            showManager();
            return true;
        }
        closePicker();
        return true;
    }

    public void pickerUp() {
        if (this.pickFolder == null) {
            if (!this.pickFromManage) {
                this.fileStatus.setText("Already at the top. Back leaves the browser.");
                return;
            } else {
                showManager();
                return;
            }
        }
        this.pickReturnPath = this.pickFolder.getAbsolutePath();
        File parent = this.pickFolder.getParentFile();
        boolean root = false;
        for (File place : UsbConfig.roots()) {
            if (place.getAbsolutePath().equals(this.pickFolder.getAbsolutePath())) {
                root = true;
            }
        }
        this.pickFolder = root ? null : parent;
        this.pickQuery = "";
        hidePickKeys();
        showPicker();
    }

    public void togglePickKeys() {
        LinearLayout box = (LinearLayout) findViewById(R.id.file_pick_keys);
        if (box.getVisibility() == 0) {
            hidePickKeys();
            return;
        }
        this.pickFiltering = true;
        if (box.getChildCount() == 0) {
            box.addView(pickKeyRow("abcdefghij"));
            box.addView(pickKeyRow("klmnopqrst"));
            box.addView(pickKeyRow("uvwxyz"));
            LinearLayout tools = new LinearLayout(this);
            tools.setOrientation(0);
            tools.addView(key("space", " "));
            tools.addView(key("del", "del"));
            tools.addView(key("OK", "ok"));
            box.addView(tools);
        }
        box.setVisibility(0);
        this.fileStatus.setText(this.pickQuery.length() == 0 ? "Type to filter this folder. OK closes the keyboard." : "Find: " + this.pickQuery);
        if ((box.getChildAt(0) instanceof ViewGroup) && ((ViewGroup) box.getChildAt(0)).getChildCount() > 0) {
            ((ViewGroup) box.getChildAt(0)).getChildAt(0).requestFocus();
        }
    }

    private LinearLayout pickKeyRow(String letters) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(0);
        for (int i = 0; i < letters.length(); i++) {
            String letter = String.valueOf(letters.charAt(i));
            row.addView(key(letter, letter));
        }
        return row;
    }

    public void hidePickKeys() {
        boolean restore = this.pickFiltering && this.filePick.getVisibility() == 0;
        this.pickFiltering = false;
        View box = findViewById(R.id.file_pick_keys);
        if (box != null) {
            box.setVisibility(8);
        }
        if (!restore || this.fileList.getChildCount() <= 0) {
            return;
        }
        chainPicker(this.fileList.getChildAt(0));
    }

    private void lockBehind(boolean lock) {
        int mode = lock ? 393216 : 262144;
        if (this.browse instanceof ViewGroup) {
            ((ViewGroup) this.browse).setDescendantFocusability(mode);
        }
        if (this.connect instanceof ViewGroup) {
            ((ViewGroup) this.connect).setDescendantFocusability(mode);
        }
    }

    private void holdPickerFocus() {
        int[] ids = {R.id.file_pick_up, R.id.file_pick_find, R.id.file_pick_add, R.id.file_pick_update, R.id.file_pick_delete};
        for (int i : ids) {
            View button = findViewById(i);
            button.setNextFocusUpId(button.getId());
        }
    }

    public void chainPicker(final View landing) {
        View up = findViewById("manage".equals(this.pickMode) ? R.id.file_pick_add : R.id.file_pick_up);
        int count = this.fileList.getChildCount();
        int i = 0;
        while (i < count) {
            View row = this.fileList.getChildAt(i);
            if (row.getId() == -1) {
                row.setId(View.generateViewId());
            }
            View above = i == 0 ? up : this.fileList.getChildAt(i - 1);
            View below = i + 1 < count ? this.fileList.getChildAt(i + 1) : row;
            if (above.getId() == -1) {
                above.setId(View.generateViewId());
            }
            row.setNextFocusUpId(above.getId());
            row.setNextFocusDownId(below.getId());
            row.setNextFocusLeftId(row.getId());
            row.setNextFocusRightId(row.getId());
            i++;
        }
        int i2 = up.getVisibility();
        if (i2 == 0 && count > 0) {
            up.setNextFocusDownId(this.fileList.getChildAt(0).getId());
        }
        if (landing == null) {
            return;
        }
        landing.post(new Runnable() {
            @Override
            public void run() {
                if (MainActivity.this.filePick.getVisibility() != 0) {
                    return;
                }
                landing.requestFocus();
                landing.requestRectangleOnScreen(new Rect(0, 0, landing.getWidth(), landing.getHeight()), true);
            }
        });
    }

    public void refreshManaged() {
        final String path = selectedPlaylist();
        if (path.length() == 0) {
            this.fileStatus.setText("Select a playlist group first.");
        } else {
            this.fileStatus.setText("Reading " + Catalog.playlistTitle(path) + "…");
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        Catalog.loadM3u(path);
                        MainActivity.this.runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                MainActivity.this.lastGroup.put("live", Catalog.playlistTitle(path));
                                MainActivity.this.toast("Updated " + Catalog.playlistTitle(path));
                                MainActivity.this.openSection("live", true);
                                MainActivity.this.showManager();
                            }
                        });
                    } catch (Exception error) {
                        MainActivity.this.runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                MainActivity.this.fileStatus.setText(error.getMessage() == null ? "Could not read that playlist" : error.getMessage());
                            }
                        });
                    }
                }
            }).start();
        }
    }

    public void deleteManaged() {
        String path = selectedPlaylist();
        if (path.length() == 0) {
            this.fileStatus.setText("Select a playlist group first.");
            return;
        }
        if (!this.confirmRemove || !path.equals(this.managedPath)) {
            this.confirmRemove = true;
            this.managedPath = path;
            ((Button) findViewById(R.id.file_pick_delete)).setText("Delete now");
            this.fileStatus.setText("Delete " + Catalog.playlistTitle(path) + "? Press Delete now. The server is not touched.");
            return;
        }
        this.confirmRemove = false;
        this.store.removePlaylist(this, path);
        this.managedPath = "";
        toast("Removed " + Catalog.playlistTitle(path));
        this.lastGroup.put("live", "All");
        openSection("live", true);
        showManager();
    }

    private String selectedPlaylist() {
        View focus = getCurrentFocus();
        return (focus == null || !(focus.getTag() instanceof String)) ? this.managedPath == null ? "" : this.managedPath : (String) focus.getTag();
    }

    public void showConnect() {
        if (this.connect.getVisibility() != 0) {
            this.screenBeforeServer = this.split.getVisibility() == 0 ? 2 : this.browse.getVisibility() == 0 ? 1 : 0;
        }
        this.connect.setVisibility(0);
        this.browse.setVisibility(8);
        this.filePick.setVisibility(8);
        lockBehind(false);
        this.serverField.requestFocus();
    }

    public void showHome() {
        this.connect.setVisibility(8);
        this.browse.setVisibility(0);
        this.home.setVisibility(0);
        this.split.setVisibility(8);
        findViewById(R.id.toolbar).setVisibility(8);
        findViewById(R.id.add_playlist).setVisibility(8);
        ((StarField) findViewById(R.id.stars)).setRunning(true);
        this.serverTitle.setText("TV Corner");
        findViewById(R.id.open_live).requestFocus();
        hideKeys();
    }

    public void openSection(String next, boolean force) {
        if (this.loading) {
            return;
        }
        this.loading = true;
        this.section = next;
        this.episodes = null;
        this.seriesStep = 0;
        this.panelOpen = false;
        this.selectedGroup = "All";
        this.panelLimit = PAGE;
        this.search.setText("");
        this.connect.setVisibility(8);
        this.browse.setVisibility(0);
        this.home.setVisibility(8);
        this.split.setVisibility(0);
        findViewById(R.id.toolbar).setVisibility(0);
        findViewById(R.id.add_playlist).setVisibility("live".equals(next) ? 0 : 8);
        ((StarField) findViewById(R.id.stars)).setRunning(false);
        this.groups.removeAllViews();
        this.panel.removeAllViews();
        this.status.setTextColor(-6642794);
        this.status.setText(force ? "Refreshing…" : "Loading " + sectionTitle(next) + "…");
        this.serverTitle.setText(sectionTitle(next));
        Store snapshot = this.store;
        String label = sectionTitle(next);
        new Thread(new AnonymousClass35(label, snapshot, next, force)).start();
    }

    class AnonymousClass35 implements Runnable {
        final boolean val$force;
        final String val$label;
        final String val$next;
        final Store val$snapshot;

        AnonymousClass35(String str, Store store, String str2, boolean z) {
            this.val$label = str;
            this.val$snapshot = store;
            this.val$next = str2;
            this.val$force = z;
        }

        @Override
        public void run() {
            Catalog.setProgress(new Catalog.Progress() {
                private long shownAt;

                @Override
                public void onProgress(long read, long total) {
                    final String line;
                    long now = SystemClock.uptimeMillis();
                    if (now - this.shownAt >= 500 || read == total) {
                        this.shownAt = now;
                        if (total > 0) {
                            line = AnonymousClass35.this.val$label + "  " + ((100 * read) / total) + "%";
                        } else {
                            line = AnonymousClass35.this.val$label + "  " + (read / 1048576) + " MB";
                        }
                        MainActivity.this.runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (MainActivity.this.loading) {
                                    MainActivity.this.status.setText(line);
                                }
                            }
                        });
                    }
                }
            });
            try {
                try {
                    final Catalog catalog = Catalog.loadSection(MainActivity.this, this.val$snapshot, this.val$next, this.val$force);
                    MainActivity.this.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            MainActivity.this.loading = false;
                            MainActivity.this.channels = catalog.channels;
                            MainActivity.this.title = catalog.title;
                            MainActivity.this.serverTitle.setText(MainActivity.sectionTitle(AnonymousClass35.this.val$next));
                            MainActivity.this.status.setText(catalog.truncated ? "Showing the first 5,000." : "");
                            if (MainActivity.this.lastGroup.containsKey(MainActivity.this.section)) {
                                MainActivity.this.selectedGroup = (String) MainActivity.this.lastGroup.get(MainActivity.this.section);
                            }
                            MainActivity.this.renderGroups();
                            MainActivity.this.focusGroup(MainActivity.this.selectedGroup);
                        }
                    });
                } catch (Exception error) {
                    MainActivity.this.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            MainActivity.this.loading = false;
                            MainActivity.this.status.setTextColor(-2065814);
                            MainActivity.this.status.setText(error.getMessage() == null ? "Could not reach the server" : error.getMessage());
                        }
                    });
                }
            } finally {
                Catalog.setProgress(null);
            }
        }
    }

    public void openFavorites() {
        this.section = "fav";
        this.episodes = null;
        this.selectedGroup = "Favorites";
        this.panelLimit = PAGE;
        this.connect.setVisibility(8);
        this.browse.setVisibility(0);
        this.home.setVisibility(8);
        this.split.setVisibility(0);
        findViewById(R.id.toolbar).setVisibility(0);
        ((StarField) findViewById(R.id.stars)).setRunning(false);
        this.groups.removeAllViews();
        this.panel.removeAllViews();
        this.serverTitle.setText("Favorites");
        findViewById(R.id.add_playlist).setVisibility(8);
        this.status.setText("Loading favorites…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Channel> all = new ArrayList<>();
                all.addAll(Catalog.cached(MainActivity.this, "live"));
                all.addAll(Catalog.cached(MainActivity.this, "vod"));
                all.addAll(Catalog.cached(MainActivity.this, "series"));
                MainActivity.this.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        MainActivity.this.channels = all;
                        MainActivity.this.status.setText("");
                        MainActivity.this.renderGroups();
                    }
                });
            }
        }).start();
    }

    public void renderGroups() {
        this.groups.removeAllViews();
        findViewById(R.id.preview).setVisibility(0);
        findViewById(R.id.preview_video).setVisibility(("live".equals(this.section) && this.seriesStep == 0) ? 0 : 8);
        Map<String, List<Channel>> tree = new LinkedHashMap<>();
        List<Channel> watching = new ArrayList<>();
        if ("fav".equals(this.section)) {
            watching.addAll(History.list(this, "live"));
            watching.addAll(History.list(this, "vod"));
            watching.addAll(History.list(this, "series"));
        } else {
            watching.addAll(History.list(this, this.section));
        }
        if (!watching.isEmpty()) {
            tree.put("Continue watching", watching);
        }
        List<Channel> favoriteChannels = new ArrayList<>();
        Set<String> favs = Store.favs(this);
        for (Channel channel : this.channels) {
            if (favs.contains(channel.id)) {
                favoriteChannels.add(channel);
            }
        }
        if (!favoriteChannels.isEmpty() && "fav".equals(this.section)) {
            List<Channel> liveFavs = new ArrayList<>();
            List<Channel> movieFavs = new ArrayList<>();
            List<Channel> seriesFavs = new ArrayList<>();
            for (Channel channel2 : favoriteChannels) {
                if (channel2.id.startsWith("live:")) {
                    liveFavs.add(channel2);
                } else if (channel2.id.startsWith("vod:")) {
                    movieFavs.add(channel2);
                } else {
                    seriesFavs.add(channel2);
                }
            }
            if (!liveFavs.isEmpty()) {
                tree.put("Live TV", liveFavs);
            }
            if (!movieFavs.isEmpty()) {
                tree.put("Movies", movieFavs);
            }
            if (!seriesFavs.isEmpty()) {
                tree.put("Series", seriesFavs);
            }
        } else if (!favoriteChannels.isEmpty()) {
            tree.put("Favorites", favoriteChannels);
        } else if ("fav".equals(this.section)) {
            tree.put("Favorites", favoriteChannels);
        }
        if (!"fav".equals(this.section)) {
            tree.put("All", new ArrayList<>(this.channels));
            for (Channel channel3 : this.channels) {
                if (!tree.containsKey(channel3.group)) {
                    tree.put(channel3.group, new ArrayList<>());
                }
            }
            for (Channel channel4 : this.channels) {
                List<Channel> list = tree.get(channel4.group);
                if (list != null && list != tree.get("All")) {
                    list.add(channel4);
                }
            }
        }
        if (tree.isEmpty()) {
            this.panel.removeAllViews();
            this.status.setText("Nothing in this section.");
            return;
        }
        if (!tree.containsKey(this.selectedGroup)) {
            this.selectedGroup = tree.containsKey("All") ? "All" : tree.keySet().iterator().next();
        }
        this.currentTree = tree;
        if (sameGroups(tree)) {
            paintGroupViews();
        } else {
            buildGroupViews(tree);
        }
        if ("live".equals(this.section) && this.seriesStep == 0 && this.panelOpen) {
            fitPreview();
        }
        if (this.panelOpen || this.seriesStep > 0 || text(this.search).length() > 0) {
            showCurrentPanel();
        } else {
            closePanel();
        }
    }

    private boolean sameGroups(Map<String, List<Channel>> tree) {
        if (this.groups.getChildCount() != tree.size()) {
            return false;
        }
        int index = 0;
        for (String name : tree.keySet()) {
            Object tag = this.groups.getChildAt(index).getTag();
            if (tag == null || !name.equals(tag)) {
                return false;
            }
            index++;
        }
        return true;
    }

    private void buildGroupViews(Map<String, List<Channel>> tree) {
        this.groups.removeAllViews();
        for (final String name : tree.keySet()) {
            int count = tree.get(name).size();
            final TextView item = rowLabel(name + "    " + count, name.equals(this.selectedGroup));
            item.setId(View.generateViewId());
            item.setTag(name);
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    MainActivity.this.chooseGroup(name, true);
                }
            });
            item.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    if (hasFocus && MainActivity.this.seriesStep == 0 && !name.equals(MainActivity.this.selectedGroup) && MainActivity.text(MainActivity.this.search).length() == 0) {
                        MainActivity.this.selectedGroup = name;
                        MainActivity.this.panelOpen = false;
                        MainActivity.this.paintGroupViews();
                        MainActivity.this.closePanel();
                    }
                    if (!hasFocus) {
                        MainActivity.this.paintGroupViews();
                    } else {
                        item.setTextColor(-1);
                    }
                }
            });
            this.groups.addView(item);
        }
    }

    public void chooseGroup(String name, boolean moveToPanel) {
        if (!name.equals(this.selectedGroup)) {
            this.seriesToken++;
            this.episodes = null;
            this.seriesStep = 0;
            this.openSeries = null;
            this.panelLimit = PAGE;
        }
        this.selectedGroup = name;
        this.lastGroup.put(this.section, name);
        this.panelOpen = true;
        this.focusId = this.focusByPlace.containsKey(placeKey()) ? this.focusByPlace.get(placeKey()) : "";
        paintGroupViews();
        showCurrentPanel();
        if (moveToPanel) {
            focusSaved();
        }
    }

    public void paintGroupViews() {
        for (int i = 0; i < this.groups.getChildCount(); i++) {
            View child = this.groups.getChildAt(i);
            if (child instanceof TextView) {
                TextView item = (TextView) child;
                boolean selected = item.getTag() != null && item.getTag().equals(this.selectedGroup);
                item.setActivated(selected);
                if (!item.hasFocus()) {
                    item.setTextColor(selected ? -1 : -7432021);
                }
            }
        }
    }

    public void showCurrentPanel() {
        int shown;
        TextView heading = (TextView) findViewById(R.id.panel_title);
        heading.setText(crumb());
        if (this.seriesStep == 1) {
            renderSeasons();
            shown = this.panel.getChildCount();
        } else if (this.seriesStep == 2) {
            List<Channel> list = new ArrayList<>();
            if (this.episodes != null) {
                for (Channel episode : this.episodes) {
                    if (this.seasonName.equals(episode.group)) {
                        list.add(episode);
                    }
                }
            }
            List<Channel> list2 = filter(list);
            renderPanel(list2);
            shown = list2.size();
        } else {
            List<Channel> list3 = arrange(filter(text(this.search).length() > 0 ? this.channels : this.currentTree.get(this.selectedGroup)));
            renderPanel(list3);
            shown = list3.size();
        }
        paintSearchHint();
        this.status.setTextColor(-7432021);
        if (text(this.search).length() > 0) {
            String where = this.seriesStep == 2 ? "this season" : this.seriesStep == 1 ? "these seasons" : "the whole list";
            this.status.setText(shown + " matches in " + where + ". Showing " + Math.min(this.panelLimit, shown) + ".");
        } else {
            this.status.setText(shown == 0 ? emptyHint() : shown + "  ·  " + actionHint());
        }
        wireFocus();
        if (this.restoreFocus) {
            this.restoreFocus = false;
            focusSaved();
        }
    }

    private void wireFocus() {
        TextView group = null;
        for (int i = 0; i < this.groups.getChildCount(); i++) {
            View child = this.groups.getChildAt(i);
            if (child.getTag() != null && child.getTag().equals(this.selectedGroup)) {
                group = (TextView) child;
            }
        }
        if (group == null) {
            return;
        }
        View first = this.panel.getChildCount() == 0 ? null : this.panel.getChildAt(0);
        View key = firstKey();
        if (first != null && first.getId() == -1) {
            first.setId(View.generateViewId());
        }
        if (first != null) {
            group.setNextFocusRightId(first.getId());
        }
        if (this.keys.getVisibility() == 0 && key != null) {
            this.searchBox.setNextFocusDownId(key.getId());
        } else if (first != null) {
            this.searchBox.setNextFocusDownId(first.getId());
        }
        if (first == null) {
            return;
        }
        first.setNextFocusUpId(this.searchBox.getId());
        int back = group.getId();
        int previewId = -1;
        if (findViewById(R.id.preview).getVisibility() == 0) {
            previewId = findViewById(R.id.preview_story).getVisibility() == 0 ? R.id.preview_story : R.id.preview_full;
        }
        for (int i2 = 0; i2 < this.panel.getChildCount(); i2++) {
            View row = this.panel.getChildAt(i2);
            if (row.getId() == -1) {
                row.setId(View.generateViewId());
            }
            row.setNextFocusLeftId(this.seriesStep > 0 ? row.getId() : back);
            if (previewId != -1) {
                row.setNextFocusRightId(previewId);
            } else {
                row.setNextFocusRightId(row.getId());
            }
        }
        if (previewId != -1) {
            findViewById(previewId).setNextFocusLeftId(first.getId());
            if (previewId == R.id.preview_story) {
                findViewById(R.id.preview_story).setNextFocusDownId(R.id.preview_full);
            }
        }
    }

    public void showKeys() {
        hideIme();
        this.keys.setVisibility(0);
        fillKeys();
        View first = firstKey();
        if (first != null) {
            first.requestFocus();
        }
        this.searchBox.setActivated(true);
        placeCaret();
    }

    private void hideKeys() {
        if (this.keys == null) {
            return;
        }
        this.keys.setVisibility(8);
        if (this.searchBox != null) {
            this.searchBox.setActivated(false);
        }
        placeCaret();
    }

    public void placeCaret() {
        if (this.caret == null || this.searchBox == null) {
            return;
        }
        boolean show = this.searchBox.hasFocus() || this.keys.getVisibility() == 0;
        this.caret.setVisibility(show ? 0 : 8);
        this.search.setHint(show ? "" : "Search");
        if (!show) {
            this.caret.removeCallbacks(this.blinkCaret);
            this.caret.setAlpha(1.0f);
        } else {
            this.caret.post(new Runnable() {
                @Override
                public void run() {
                    int limit = MainActivity.this.searchBox.getWidth() - MainActivity.this.dp(32);
                    if (limit > 0) {
                        MainActivity.this.search.setMaxWidth(limit);
                    }
                    MainActivity.this.caret.setTranslationX(0.0f);
                    MainActivity.this.caret.setAlpha(1.0f);
                    MainActivity.this.caret.removeCallbacks(MainActivity.this.blinkCaret);
                    MainActivity.this.caret.postDelayed(MainActivity.this.blinkCaret, 500L);
                }
            });
        }
    }

    public void hideIme() {
        InputMethodManager imm = (InputMethodManager) getSystemService("input_method");
        if (imm == null || this.search == null) {
            return;
        }
        imm.hideSoftInputFromWindow(this.search.getWindowToken(), 0);
    }

    public View firstKey() {
        for (int r = 0; r < this.keys.getChildCount(); r++) {
            View row = this.keys.getChildAt(r);
            if ((row instanceof LinearLayout) && ((LinearLayout) row).getChildCount() > 0) {
                return ((LinearLayout) row).getChildAt(0);
            }
        }
        return null;
    }

    private View lastKey() {
        for (int r = this.keys.getChildCount() - 1; r >= 0; r--) {
            View row = this.keys.getChildAt(r);
            if ((row instanceof LinearLayout) && ((LinearLayout) row).getChildCount() > 0) {
                LinearLayout line = (LinearLayout) row;
                return line.getChildAt(line.getChildCount() - 1);
            }
        }
        return null;
    }

    public void fillKeys() {
        String[] rows;
        this.keys.removeAllViews();
        if ("num".equals(this.keyMode)) {
            rows = new String[]{"1234567890"};
        } else {
            rows = "ar".equals(this.keyMode) ? new String[]{"ضصثقفغعهخحج", "شسيبلاتنمكط", "ذدظزوةىرؤءئ"} : new String[]{"abcdefghi", "jklmnopqr", "stuvwxyz"};
        }
        TextView[][] grid = new TextView[rows.length + 1][];
        for (int r = 0; r < rows.length; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(0);
            grid[r] = new TextView[rows[r].length()];
            for (int c = 0; c < rows[r].length(); c++) {
                String letter = String.valueOf(rows[r].charAt(c));
                TextView key = key(letter, letter);
                row.addView(key);
                grid[r][c] = key;
            }
            this.keys.addView(row);
        }
        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(0);
        TextView space = key("space", " ");
        TextView del = key("delete", "del");
        TextView clear = key("clear", "clear");
        TextView lang = key("en".equals(this.keyMode) ? "ع" : "ar".equals(this.keyMode) ? "123" : "abc", "lang");
        tools.addView(space);
        tools.addView(del);
        tools.addView(clear);
        tools.addView(lang);
        this.keys.addView(tools);
        grid[rows.length] = new TextView[]{space, del, clear, lang};
        for (int r2 = 0; r2 < grid.length; r2++) {
            for (int c2 = 0; c2 < grid[r2].length; c2++) {
                TextView key2 = grid[r2][c2];
                if (c2 > 0) {
                    key2.setNextFocusLeftId(grid[r2][c2 - 1].getId());
                } else {
                    key2.setNextFocusLeftId(key2.getId());
                }
                if (c2 + 1 < grid[r2].length) {
                    key2.setNextFocusRightId(grid[r2][c2 + 1].getId());
                } else {
                    key2.setNextFocusRightId(key2.getId());
                }
                if (r2 > 0) {
                    key2.setNextFocusUpId(grid[r2 - 1][Math.min(c2, grid[r2 - 1].length - 1)].getId());
                } else {
                    key2.setNextFocusUpId(key2.getId());
                }
                if (r2 + 1 < grid.length) {
                    key2.setNextFocusDownId(grid[r2 + 1][Math.min(c2, grid[r2 + 1].length - 1)].getId());
                } else {
                    key2.setNextFocusDownId(key2.getId());
                }
            }
        }
    }

    private TextView key(String label, final String value) {
        TextView key = new TextView(this);
        key.setId(View.generateViewId());
        key.setText(label);
        key.setGravity(17);
        key.setTextColor(-722949);
        key.setTextSize(14.0f);
        key.setMinHeight(dp(32));
        key.setFocusable(true);
        key.setClickable(true);
        key.setBackgroundResource(R.drawable.row_bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(34), "space".equals(label) ? 2.0f : 1.0f);
        lp.leftMargin = dp(2);
        lp.rightMargin = dp(2);
        lp.topMargin = dp(2);
        lp.bottomMargin = dp(2);
        key.setLayoutParams(lp);
        key.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!MainActivity.this.pickFiltering || MainActivity.this.filePick.getVisibility() != 0) {
                    String current = MainActivity.raw(MainActivity.this.search);
                    if ("del".equals(value)) {
                        if (current.length() > 0) {
                            MainActivity.this.search.setText(current.substring(0, current.length() - 1));
                            return;
                        }
                        return;
                    }
                    if ("clear".equals(value)) {
                        MainActivity.this.search.setText("");
                        return;
                    }
                    if (!"lang".equals(value)) {
                        MainActivity.this.search.setText(current + value);
                        return;
                    }
                    MainActivity mainActivity = MainActivity.this;
                    String str = "en";
                    if ("en".equals(MainActivity.this.keyMode)) {
                        str = "ar";
                    } else if ("ar".equals(MainActivity.this.keyMode)) {
                        str = "num";
                    }
                    mainActivity.keyMode = str;
                    MainActivity.this.fillKeys();
                    View first = MainActivity.this.firstKey();
                    if (first != null) {
                        first.requestFocus();
                        return;
                    }
                    return;
                }
                if ("del".equals(value)) {
                    if (MainActivity.this.pickQuery.length() > 0) {
                        MainActivity.this.pickQuery = MainActivity.this.pickQuery.substring(0, MainActivity.this.pickQuery.length() - 1);
                    }
                } else if ("ok".equals(value)) {
                    MainActivity.this.hidePickKeys();
                    return;
                } else {
                    MainActivity.this.pickQuery += value;
                }
                MainActivity.this.showPicker();
            }
        });
        return key;
    }

    public void closePanel() {
        this.panel.removeAllViews();
        TextView heading = (TextView) findViewById(R.id.panel_title);
        heading.setText(sectionTitle(this.section) + "   ·   " + this.selectedGroup);
        this.status.setTextColor(-7432021);
        this.status.setText("Press OK to open this group.");
    }

    private List<Channel> filter(List<Channel> source) {
        if (source == null) {
            return new ArrayList();
        }
        String needle = Organize.fold(text(this.search));
        if (needle.length() == 0) {
            return source;
        }
        List<Channel> base = (this.seriesStep != 2 || this.episodes == null) ? this.channels : this.episodes;
        List<Channel> out = new ArrayList<>();
        for (Channel channel : base) {
            if (Organize.matches(channel.name, needle)) {
                out.add(channel);
            }
        }
        return out;
    }

    private void renderSeasons() {
        this.panel.removeAllViews();
        Map<String, Integer> seasons = new LinkedHashMap<>();
        if (this.episodes != null) {
            for (Channel episode : this.episodes) {
                Integer count = seasons.get(episode.group);
                String str = episode.group;
                int i = 1;
                if (count != null) {
                    i = 1 + count.intValue();
                }
                seasons.put(str, Integer.valueOf(i));
            }
        }
        this.status.setTextColor(-7432021);
        if (this.episodes == null || this.episodes.isEmpty()) {
            this.status.setText("");
        }
        for (final String season : seasons.keySet()) {
            if (text(this.search).length() <= 0 || Organize.matches(season, Organize.fold(text(this.search)))) {
                TextView item = rowLabel(season + "    " + seasons.get(season), false);
                item.setTag("season:" + season);
                item.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        MainActivity.this.focusByPlace.put(MainActivity.this.placeKey(), "season:" + season);
                        String leaving = MainActivity.this.placeKey();
                        MainActivity.this.limitByPlace.put(leaving, Integer.valueOf(MainActivity.this.panelLimit));
                        MainActivity.this.seriesStep = 2;
                        MainActivity.this.seasonName = season;
                        Integer savedLimit = (Integer) MainActivity.this.limitByPlace.get(MainActivity.this.placeKey());
                        MainActivity.this.panelLimit = savedLimit == null ? MainActivity.PAGE : savedLimit.intValue();
                        MainActivity.this.focusId = MainActivity.this.focusByPlace.containsKey(MainActivity.this.placeKey()) ? (String) MainActivity.this.focusByPlace.get(MainActivity.this.placeKey()) : "";
                        MainActivity.this.restoreFocus = true;
                        MainActivity.this.panelOpen = true;
                        MainActivity.this.showCurrentPanel();
                    }
                });
                item.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                    @Override
                    public void onFocusChange(View v, boolean hasFocus) {
                        if (hasFocus) {
                            MainActivity.this.focusId = "season:" + season;
                            MainActivity.this.focusByPlace.put(MainActivity.this.placeKey(), MainActivity.this.focusId);
                            if (MainActivity.this.openSeries != null) {
                                MainActivity.this.showFacts(MainActivity.this.openSeries);
                            }
                        }
                    }
                });
                this.panel.addView(item);
            }
        }
    }

    private void renderPanel(List<Channel> source) {
        this.panel.removeAllViews();
        List<Channel> list = source == null ? new ArrayList<>() : source;
        if (list.isEmpty()) {
            return;
        }
        int count = Math.min(this.panelLimit, list.size());
        for (int i = 0; i < count; i++) {
            this.panel.addView(itemRow(list.get(i)));
        }
        int i2 = list.size();
        if (i2 > count) {
            TextView more = rowLabel("More    " + (list.size() - count), false);
            more.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    MainActivity.this.panelLimit += MainActivity.PAGE;
                    MainActivity.this.limitByPlace.put(MainActivity.this.placeKey(), Integer.valueOf(MainActivity.this.panelLimit));
                    MainActivity.this.showCurrentPanel();
                }
            });
            this.panel.addView(more);
        }
    }

    private LinearLayout itemRow(final Channel channel) {
        boolean poster = !channel.id.startsWith("live:");
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(0);
        linearLayout.setGravity(16);
        linearLayout.setMinimumHeight(dp(poster ? 96 : 52));
        linearLayout.setPadding(dp(6), dp(4), dp(6), dp(4));
        linearLayout.setBackgroundResource(R.drawable.row_bg);
        linearLayout.setFocusable(true);
        linearLayout.setClickable(true);
        ImageView thumb = new ImageView(this);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumb.setBackgroundColor(-15194566);
        int tw = poster ? 68 : PAGE;
        int th = poster ? 96 : PAGE;
        LinearLayout.LayoutParams thumbLp = new LinearLayout.LayoutParams(dp(tw), dp(th));
        thumbLp.rightMargin = dp(10);
        thumb.setLayoutParams(thumbLp);
        if (channel.icon.length() > 0 && text(this.search).length() == 0) {
            Thumbs.load(thumb, channel.icon);
        }
        linearLayout.addView(thumb);
        TextView star = new TextView(this);
        star.setText(this.store.isFav(this, workId(channel)) ? "★" : "☆");
        star.setTextSize(18.0f);
        star.setTextColor(-1920192);
        star.setGravity(17);
        star.setMinWidth(dp(36));
        star.setMinHeight(dp(36));
        star.setFocusable(false);
        star.setClickable(false);
        TextView name = new TextView(this);
        name.setText(channel.name);
        name.setTextSize(16.0f);
        name.setTextColor(-724506);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        TextView meta = new TextView(this);
        String metaText = metaLine(channel);
        meta.setText(metaText);
        meta.setTextSize(13.0f);
        meta.setTextColor(-7432021);
        meta.setVisibility(metaText.length() == 0 ? 8 : 0);
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(1);
        words.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1.0f));
        words.addView(name);
        words.addView(meta);
        linearLayout.setTag(channel);
        linearLayout.setLongClickable(true);
        linearLayout.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                MainActivity.this.favoriteWork(channel);
                return true;
            }
        });
        linearLayout.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    MainActivity.this.focusId = channel.id;
                    MainActivity.this.focusByPlace.put(MainActivity.this.placeKey(), channel.id);
                    MainActivity.this.showFacts(channel);
                }
            }
        });
        linearLayout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (SystemClock.uptimeMillis() < MainActivity.this.skipClickUntil) {
                    return;
                }
                if (channel.id.startsWith("series:")) {
                    MainActivity.this.openEpisodes(channel);
                    return;
                }
                if (!"live".equals(MainActivity.this.section) || channel.url.length() <= 0) {
                    MainActivity.this.play(channel);
                    return;
                }
                if (channel.id.startsWith("extra:") || channel.id.startsWith("m3u:")) {
                    MainActivity.this.play(channel);
                } else if (channel.url.equals(MainActivity.this.previewUrl)) {
                    MainActivity.this.play(channel);
                } else {
                    MainActivity.this.startPreview(channel);
                }
            }
        });
        linearLayout.addView(words);
        if ("fav".equals(this.section)) {
            TextView remove = rowLabel("Remove", false);
            remove.setMinWidth(dp(88));
            remove.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (MainActivity.this.store.isFav(MainActivity.this, MainActivity.this.workId(channel))) {
                        MainActivity.this.favoriteWork(channel);
                    }
                }
            });
            linearLayout.addView(remove);
        }
        linearLayout.addView(star);
        return linearLayout;
    }

    private String metaLine(Channel channel) {
        String year = channel.date.length() >= 4 ? channel.date.substring(0, 4) : channel.date;
        if (!year.matches("\\d{4}")) {
            year = "";
        }
        String rating = channel.rating;
        return year.length() == 0 ? rating : rating.length() == 0 ? year : year + "   ·   " + rating;
    }

    private List<Channel> arrange(List<Channel> list) {
        if (list == null || this.sortMode == 0) {
            return list;
        }
        List<Channel> copy = new ArrayList<>(list);
        Collections.sort(copy, new Comparator<Channel>() {
            @Override
            public int compare(Channel a, Channel b) {
                return MainActivity.this.sortMode == 1 ? MainActivity.this.yearOf(b).compareTo(MainActivity.this.yearOf(a)) : MainActivity.this.ratingOf(b).compareTo(MainActivity.this.ratingOf(a));
            }
        });
        return copy;
    }

    public String yearOf(Channel channel) {
        return channel.date.length() >= 4 ? channel.date.substring(0, 4) : "";
    }

    public Float ratingOf(Channel channel) {
        try {
            return Float.valueOf(channel.rating);
        } catch (Exception e) {
            return Float.valueOf(0.0f);
        }
    }

    private void paintSearchHint() {
        if (this.seriesStep != 2) {
            if (this.seriesStep != 1) {
                if (!"vod".equals(this.section)) {
                    if (!"series".equals(this.section)) {
                        if (!"fav".equals(this.section)) {
                            this.search.setHint("Search all channels");
                            return;
                        } else {
                            this.search.setHint("Search favorites");
                            return;
                        }
                    }
                    this.search.setHint("Search all series");
                    return;
                }
                this.search.setHint("Search all movies");
                return;
            }
            this.search.setHint("Search seasons");
            return;
        }
        this.search.setHint("Search this season");
    }

    private TextView rowLabel(String label, boolean selected) {
        TextView item = new TextView(this);
        item.setText(label);
        item.setTextSize(15.0f);
        item.setTextColor(selected ? -1 : -7432021);
        item.setGravity(19);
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

    public void showFacts(final Channel channel) {
        final int token = this.detailToken + 1;
        this.detailToken = token;
        boolean live = channel.id.startsWith("live:");
        boolean canAsk = (live || channel.id.startsWith("vod:") || channel.id.startsWith("series:")) && !"m3u".equals(this.store.kind);
        boolean complete = live ? channel.factsLoaded : channel.plot.length() > 0 && channel.cast.length() > 0 && channel.date.length() > 0;
        if (complete) {
            channel.factsLoaded = true;
        }
        boolean waiting = canAsk && !channel.factsLoaded;
        bindFacts(channel, waiting);
        if (waiting) {
            final Store snapshot = this.store;
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (channel.id.startsWith("live:")) {
                            String guide = Catalog.guide(snapshot, channel.id);
                            if (guide.length() > 0) {
                                channel.plot = guide;
                            }
                        } else {
                            Catalog.fillFacts(snapshot, channel);
                        }
                    } catch (Exception e) {
                    }
                    MainActivity.this.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (token != MainActivity.this.detailToken) {
                                return;
                            }
                            channel.factsLoaded = true;
                            MainActivity.this.bindFacts(channel, false);
                        }
                    });
                }
            }).start();
        }
    }

    public void bindFacts(Channel channel, boolean waiting) {
        findViewById(R.id.preview).setVisibility(0);
        boolean live = channel.id.startsWith("live:");
        boolean hold = live && this.previewHold && channel == this.previewChannel;
        findViewById(R.id.preview_video).setVisibility((!live || hold) ? 8 : 0);
        ImageView poster = (ImageView) findViewById(R.id.preview_poster);
        poster.setVisibility((!live || hold) ? 0 : 8);
        if (!live || hold) {
            Thumbs.load(poster, channel.icon);
        }
        TextView name = (TextView) findViewById(R.id.preview_name);
        name.setText(channel.name);
        TextView date = (TextView) findViewById(R.id.preview_date);
        date.setText(channel.date);
        date.setVisibility(channel.date.length() == 0 ? 8 : 0);
        TextView cast = (TextView) findViewById(R.id.preview_cast);
        cast.setText(channel.cast.length() == 0 ? "" : "Cast  " + channel.cast);
        cast.setVisibility(channel.cast.length() == 0 ? 8 : 0);
        String story = channel.plot;
        if (story.length() == 0 && channel.id.startsWith("episode:") && this.openSeries != null) {
            story = this.openSeries.plot;
        }
        TextView plot = (TextView) findViewById(R.id.preview_plot);
        if (waiting && story.length() == 0) {
            plot.setText(channel.id.startsWith("live:") ? "Loading the guide…" : "Loading details…");
        } else if (story.length() == 0 && (channel.id.startsWith("vod:") || channel.id.startsWith("series:") || channel.id.startsWith("episode:"))) {
            plot.setText("No plot from the server.");
        } else {
            plot.setText(story);
        }
        findViewById(R.id.preview_full).setVisibility(channel.url.length() <= 0 ? 8 : 0);
        if (live) {
            fitPreview();
        }
    }

    private void fitPreview() {
        final SurfaceView video = (SurfaceView) findViewById(R.id.preview_video);
        video.post(new Runnable() {
            @Override
            public void run() {
                int width = video.getWidth();
                if (width <= 0) {
                    return;
                }
                ViewGroup.LayoutParams lp = video.getLayoutParams();
                int height = (width * 9) / 16;
                if (lp.width != -1 || lp.height != height) {
                    lp.width = -1;
                    lp.height = height;
                    video.setLayoutParams(lp);
                }
            }
        });
    }

    public void play(Channel channel) {
        String url = Net.cleanUrl(channel.url);
        if (url == null) {
            toast("This TV cannot open that link");
            return;
        }
        int i = 0;
        boolean playlist = channel.id.startsWith("extra:") || channel.id.startsWith("m3u:");
        String sec = channel.id.startsWith("vod:") ? "vod" : (channel.id.startsWith("series:") || channel.id.startsWith("episode:")) ? "series" : "live";
        releasePreview();
        int position = History.position(this, channel.id);
        Channel last = History.last(this);
        if (position == 0 && last != null && channel.id.equals(last.id)) {
            position = History.lastPosition(this);
        }
        Intent intent = new Intent(this, (Class<?>) PlayerActivity.class);
        intent.putExtra("url", url);
        intent.putExtra("name", channel.name);
        intent.putExtra("id", channel.id);
        intent.putExtra("section", sec);
        intent.putExtra("icon", channel.icon);
        if (!playlist && !"live".equals(sec)) {
            i = position;
        }
        intent.putExtra("position", i);
        ArrayList<String> ids = new ArrayList<>();
        ArrayList<String> names = new ArrayList<>();
        ArrayList<String> urls = new ArrayList<>();
        ArrayList<String> icons = new ArrayList<>();
        int at = 0;
        List<Channel> queue = queueFor(channel);
        if (channel.id.startsWith("extra:") || channel.id.startsWith("m3u:")) {
            List<Channel> queue2 = new ArrayList<>();
            queue2.add(channel);
            queue = queue2;
        }
        Iterator<Channel> it = queue.iterator();
        while (it.hasNext()) {
            Channel item = it.next();
            String itemUrl = Net.cleanUrl(item.url);
            if (itemUrl != null) {
                Iterator<Channel> it2 = it;
                boolean playlist2 = playlist;
                if (item.id.equals(channel.id)) {
                    at = ids.size();
                }
                ids.add(item.id);
                names.add(item.name);
                urls.add(itemUrl);
                icons.add(item.icon == null ? "" : item.icon);
                it = it2;
                playlist = playlist2;
            }
        }
        if (ids.isEmpty()) {
            toast("This TV cannot open that link");
            return;
        }
        intent.putStringArrayListExtra("ids", ids);
        intent.putStringArrayListExtra("names", names);
        intent.putStringArrayListExtra("urls", urls);
        intent.putStringArrayListExtra("icons", icons);
        intent.putExtra("index", at);
        try {
            startActivity(intent);
        } catch (Exception e) {
            toast("Could not open the player");
        }
    }

    private List<Channel> queueFor(Channel channel) {
        List<Channel> queue = new ArrayList<>();
        if (channel.id.startsWith("episode:") && this.episodes != null) {
            queue.addAll(this.episodes);
            return queue;
        }
        List<Channel> group = this.currentTree.get(this.selectedGroup);
        if (group == null || group.isEmpty()) {
            queue.add(channel);
            return queue;
        }
        int at = 0;
        for (int i = 0; i < group.size(); i++) {
            if (group.get(i).id.equals(channel.id)) {
                at = i;
            }
        }
        int i2 = at - 30;
        int from = Math.max(0, i2);
        int to = Math.min(group.size(), at + 31);
        queue.addAll(group.subList(from, to));
        return queue;
    }

    public void startPreview(final Channel channel) {
        releasePreview();
        String url = Net.cleanUrl(channel.url);
        if (url == null) {
            toast("This TV cannot open that link");
            return;
        }
        this.previewChannel = channel;
        this.previewUrl = url;
        this.previewHold = false;
        final TextView label = (TextView) findViewById(R.id.preview_name);
        label.setText(channel.name);
        findViewById(R.id.preview_video).setVisibility(0);
        findViewById(R.id.preview_poster).setVisibility(8);
        this.previewPlayer = new MediaPlayer();
        this.previewPlayer.setAudioStreamType(3);
        SurfaceView video = (SurfaceView) findViewById(R.id.preview_video);
        fitPreview();
        if (video.getHolder().getSurface() != null) {
            this.previewPlayer.setDisplay(video.getHolder());
        }
        this.previewPlayer.setOnVideoSizeChangedListener(new MediaPlayer.OnVideoSizeChangedListener() {
            @Override
            public void onVideoSizeChanged(MediaPlayer mp, int width, int height) {
                if (width >= 1280 || height >= 720) {
                    MainActivity.this.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (channel == MainActivity.this.previewChannel) {
                                MainActivity.this.holdPreviewStill(channel);
                            }
                        }
                    });
                }
            }
        });
        this.previewPlayer.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override
            public void onPrepared(MediaPlayer mp) {
                try {
                    mp.setVideoScalingMode(1);
                    mp.start();
                } catch (Exception e) {
                    label.setText("Preview failed. Press again for full screen.");
                }
            }
        });
        this.previewPlayer.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override
            public boolean onError(MediaPlayer mp, int what, int extra) {
                label.setText("Preview failed. Press again for full screen.");
                return true;
            }
        });
        try {
            Map<String, String> headers = new LinkedHashMap<>();
            headers.put("User-Agent", Net.AGENTS[0]);
            this.previewPlayer.setDataSource(this, Uri.parse(url), headers);
            this.previewPlayer.prepareAsync();
        } catch (Exception e) {
            releasePreview();
            label.setText("Preview failed. Press again for full screen.");
        }
    }

    public void holdPreviewStill(Channel channel) {
        MediaPlayer old = this.previewPlayer;
        this.previewPlayer = null;
        this.previewHold = true;
        if (old != null) {
            try {
                old.setOnPreparedListener(null);
                old.setOnErrorListener(null);
                old.setOnCompletionListener(null);
                old.setOnVideoSizeChangedListener(null);
                old.setDisplay(null);
            } catch (Exception e) {
            }
            try {
                old.release();
            } catch (Exception e2) {
            }
        }
        if (this.previewChannel != channel) {
            return;
        }
        findViewById(R.id.preview_video).setVisibility(8);
        ImageView poster = (ImageView) findViewById(R.id.preview_poster);
        poster.setVisibility(0);
        Thumbs.load(poster, channel.icon);
        ((TextView) findViewById(R.id.preview_name)).setText(channel.name + "  ·  press again for full screen");
    }

    private void releasePreview() {
        MediaPlayer old = this.previewPlayer;
        this.previewPlayer = null;
        this.previewUrl = "";
        this.previewHold = false;
        if (old == null) {
            return;
        }
        try {
            old.setOnPreparedListener(null);
            old.setOnErrorListener(null);
            old.setOnCompletionListener(null);
            old.setDisplay(null);
        } catch (Exception e) {
        }
        try {
            old.release();
        } catch (Exception e2) {
        }
    }

    public void openEpisodes(final Channel series) {
        this.status.setText("Loading seasons…");
        final int token = this.seriesToken + 1;
        this.seriesToken = token;
        String leaving = placeKey();
        int leavingLimit = this.panelLimit;
        this.focusByPlace.put(leaving, series.id);
        this.limitByPlace.put(leaving, Integer.valueOf(leavingLimit));
        final String seriesId = series.id.startsWith("series:") ? series.id.substring("series:".length()) : series.id;
        final Store snapshot = this.store;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<Channel> found = Catalog.seriesEpisodes(snapshot, seriesId);
                    MainActivity.this.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (token != MainActivity.this.seriesToken) {
                                return;
                            }
                            MainActivity.this.episodes = found;
                            MainActivity.this.openSeries = series;
                            MainActivity.this.seriesStep = 1;
                            MainActivity.this.seasonName = "";
                            Integer savedLimit = (Integer) MainActivity.this.limitByPlace.get(MainActivity.this.placeKey());
                            MainActivity.this.panelLimit = savedLimit == null ? MainActivity.PAGE : savedLimit.intValue();
                            String savedFocus = (String) MainActivity.this.focusByPlace.get(MainActivity.this.placeKey());
                            MainActivity.this.focusId = savedFocus != null ? savedFocus : "";
                            MainActivity.this.restoreFocus = true;
                            MainActivity.this.panelOpen = true;
                            MainActivity.this.status.setText(series.name);
                            MainActivity.this.showCurrentPanel();
                        }
                    });
                } catch (Exception error) {
                    MainActivity.this.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (token != MainActivity.this.seriesToken) {
                                return;
                            }
                            MainActivity.this.status.setTextColor(-2065814);
                            MainActivity.this.status.setText(error.getMessage() == null ? "Could not open this series" : error.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    private boolean backOneLevel() {
        int i = this.seriesStep;
        int i2 = PAGE;
        if (i == 2 && this.openSeries != null) {
            if (this.focusId.length() > 0) {
                this.focusByPlace.put(placeKey(), this.focusId);
            }
            this.limitByPlace.put(placeKey(), Integer.valueOf(this.panelLimit));
            this.seriesStep = 1;
            Integer savedLimit = this.limitByPlace.get(placeKey());
            if (savedLimit != null) {
                i2 = savedLimit.intValue();
            }
            this.panelLimit = i2;
            String savedFocus = this.focusByPlace.get(placeKey());
            this.focusId = savedFocus == null ? "season:" + this.seasonName : savedFocus;
            this.restoreFocus = true;
            this.panelOpen = true;
            showCurrentPanel();
            return true;
        }
        if (this.seriesStep != 1 || this.openSeries == null) {
            return false;
        }
        String seriesId = this.openSeries.id;
        if (this.focusId.length() > 0) {
            this.focusByPlace.put(placeKey(), this.focusId);
        }
        this.limitByPlace.put(placeKey(), Integer.valueOf(this.panelLimit));
        this.seriesToken++;
        this.seriesStep = 0;
        this.episodes = null;
        this.openSeries = null;
        this.seasonName = "";
        Integer savedLimit2 = this.limitByPlace.get(placeKey());
        if (savedLimit2 != null) {
            i2 = savedLimit2.intValue();
        }
        this.panelLimit = i2;
        this.focusId = seriesId;
        reveal(seriesId);
        this.restoreFocus = true;
        this.panelOpen = true;
        showCurrentPanel();
        return true;
    }

    private void reveal(String id) {
        List<Channel> list = text(this.search).length() > 0 ? filter(this.channels) : this.currentTree.get(this.selectedGroup);
        if (list == null) {
            return;
        }
        for (int i = 0; i < list.size(); i++) {
            if (id.equals(list.get(i).id) && i >= this.panelLimit) {
                this.panelLimit = ((i / PAGE) + 1) * PAGE;
            }
        }
    }

    private String crumb() {
        String where = sectionTitle(this.section);
        return (this.seriesStep != 2 || this.openSeries == null) ? (this.seriesStep != 1 || this.openSeries == null) ? where + "   ·   " + this.selectedGroup : where + "   ·   " + this.openSeries.name : where + "   ·   " + this.openSeries.name + "   ·   " + this.seasonName;
    }

    private String actionHint() {
        return this.seriesStep == 2 ? "OK plays this episode. Left or Back returns to the seasons." : this.seriesStep == 1 ? "OK opens this season. Left or Back returns to the series." : "series".equals(this.section) ? "OK opens seasons. Hold OK to save the series." : "vod".equals(this.section) ? "OK plays. Hold OK to save the movie." : "live".equals(this.section) ? "OK previews. Again for full screen. Hold OK to save." : "OK opens. Hold OK to save the title.";
    }

    private String emptyHint() {
        if ("Favorites".equals(this.selectedGroup) || "fav".equals(this.section)) {
            return "No favorites yet. Hold OK on a title to save it.";
        }
        return text(this.search).length() > 0 ? "No match." : "Nothing in this group.";
    }

    private String labelFor(String id) {
        if (this.openSeries != null && id.equals(this.openSeries.id)) {
            return this.openSeries.name;
        }
        for (Channel channel : this.channels) {
            if (id.equals(channel.id)) {
                return channel.name;
            }
        }
        return "this title";
    }

    public void toast(String text) {
        TextView view = (TextView) findViewById(R.id.toast);
        view.setText(text);
        view.setVisibility(0);
        view.removeCallbacks(this.hideToast);
        view.postDelayed(this.hideToast, 1600L);
    }

    public String placeKey() {
        return (this.seriesStep != 2 || this.openSeries == null) ? (this.seriesStep != 1 || this.openSeries == null) ? this.section + ":" + this.selectedGroup : "seasons:" + this.openSeries.id : "episodes:" + this.openSeries.id + ":" + this.seasonName;
    }

    public String workId(Channel channel) {
        return (!channel.id.startsWith("episode:") || this.openSeries == null) ? channel.id : this.openSeries.id;
    }

    public void favoriteWork(Channel channel) {
        long now = SystemClock.uptimeMillis();
        if (now - this.favAt < 700) {
            return;
        }
        this.favAt = now;
        this.skipClickUntil = 700 + now;
        String id = workId(channel);
        this.store.toggleFav(this, id);
        toast(this.store.isFav(this, id) ? "Saved " + labelFor(id) : "Removed from favorites");
        if ("Favorites".equals(this.selectedGroup) || "fav".equals(this.section)) {
            renderGroups();
        } else {
            refreshStars();
        }
    }

    private void refreshStars() {
        for (int i = 0; i < this.panel.getChildCount(); i++) {
            View row = this.panel.getChildAt(i);
            if ((row instanceof ViewGroup) && (row.getTag() instanceof Channel)) {
                Channel channel = (Channel) row.getTag();
                String mark = this.store.isFav(this, workId(channel)) ? "★" : "☆";
                ViewGroup box = (ViewGroup) row;
                for (int j = 0; j < box.getChildCount(); j++) {
                    View child = box.getChildAt(j);
                    if (child instanceof TextView) {
                        String text = ((TextView) child).getText().toString();
                        if ("★".equals(text) || "☆".equals(text)) {
                            ((TextView) child).setText(mark);
                        }
                    }
                }
            }
        }
    }

    private void focusSaved() {
        View match = null;
        for (int i = 0; i < this.panel.getChildCount(); i++) {
            View child = this.panel.getChildAt(i);
            Object tag = child.getTag();
            if ((tag instanceof Channel) && this.focusId.equals(((Channel) tag).id)) {
                match = child;
            } else if ((tag instanceof String) && this.focusId.equals(tag)) {
                match = child;
            }
        }
        if (match == null && this.focusId.length() == 0 && this.panel.getChildCount() > 0) {
            match = this.panel.getChildAt(0);
        }
        if (match == null) {
            return;
        }
        match.requestFocus();
        final View target = match;
        target.post(new Runnable() {
            @Override
            public void run() {
                ViewParent parent = target.getParent();
                while (parent != null && !(parent instanceof ScrollView)) {
                    parent = parent.getParent();
                }
                if (parent instanceof ScrollView) {
                    ((ScrollView) parent).smoothScrollTo(0, target.getTop());
                }
            }
        });
    }

    public void focusGroup(String name) {
        for (int i = 0; i < this.groups.getChildCount(); i++) {
            View child = this.groups.getChildAt(i);
            if (name.equals(child.getTag())) {
                child.requestFocus();
                return;
            }
        }
    }

    private static boolean isInside(View parent, View child) {
        for (ViewParent cursor = child.getParent(); cursor != null; cursor = cursor.getParent()) {
            if (cursor == parent) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        View focus;
        View next;
        if (event.getAction() == 0 && this.keys.getVisibility() == 0) {
            int direction = 0;
            if (event.getKeyCode() == 21) {
                direction = 17;
            } else if (event.getKeyCode() == 22) {
                direction = 66;
            } else if (event.getKeyCode() == 19) {
                direction = 33;
            } else if (event.getKeyCode() == 20) {
                direction = 130;
            }
            View focus2 = getCurrentFocus();
            if (direction != 0 && focus2 != null && isInside(this.keys, focus2) && ((next = focus2.focusSearch(direction)) == null || !isInside(this.keys, next))) {
                return true;
            }
        }
        int direction2 = event.getAction();
        if (direction2 == 0 && event.getKeyCode() == 21 && this.seriesStep > 0 && (focus = getCurrentFocus()) != null && isInside(this.panel, focus)) {
            backOneLevel();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        View focus;
        View focus2;
        if ((keyCode == 23 || keyCode == 66) && event.getRepeatCount() == 6 && (focus = getCurrentFocus()) != null && (focus.getTag() instanceof Channel)) {
            favoriteWork((Channel) focus.getTag());
            return true;
        }
        if ((keyCode == 82 || keyCode == 174 || keyCode == 183) && (focus2 = getCurrentFocus()) != null && (focus2.getTag() instanceof Channel)) {
            Channel channel = (Channel) focus2.getTag();
            favoriteWork(channel);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void onBackPressed() {
        if (pickerBack()) {
            return;
        }
        if (this.connect.getVisibility() == 0) {
            if (this.screenBeforeServer == 2) {
                this.connect.setVisibility(8);
                this.filePick.setVisibility(8);
                this.browse.setVisibility(0);
                this.home.setVisibility(8);
                this.split.setVisibility(0);
                findViewById(R.id.toolbar).setVisibility(0);
                findViewById(R.id.add_playlist).setVisibility("live".equals(this.section) ? 0 : 8);
                ((StarField) findViewById(R.id.stars)).setRunning(false);
                focusGroup(this.selectedGroup);
                return;
            }
            if (this.screenBeforeServer == 1 || this.store.saved()) {
                showHome();
                return;
            } else {
                super.onBackPressed();
                return;
            }
        }
        View focus = getCurrentFocus();
        if (this.keys.getVisibility() == 0) {
            hideKeys();
            focusGroup(this.selectedGroup);
            return;
        }
        if (text(this.search).length() > 0 && this.seriesStep == 0) {
            this.search.setText("");
            return;
        }
        if (backOneLevel()) {
            return;
        }
        if (this.panelOpen && this.seriesStep == 0 && focus != null && isInside(this.panel, focus)) {
            this.panelOpen = false;
            closePanel();
            focusGroup(this.selectedGroup);
        } else {
            if (this.split.getVisibility() == 0) {
                this.lastGroup.put(this.section, this.selectedGroup);
                releasePreview();
                showHome();
                return;
            }
            super.onBackPressed();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (this.home.getVisibility() == 0) {
            ((StarField) findViewById(R.id.stars)).setRunning(true);
        }
    }

    @Override
    protected void onStop() {
        ((StarField) findViewById(R.id.stars)).setRunning(false);
        releasePreview();
        super.onStop();
    }

    public static String sectionTitle(String section) {
        return "vod".equals(section) ? "Movies" : "series".equals(section) ? "Series" : "fav".equals(section) ? "Favorites" : "Live TV";
    }

    private Button button(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(-15591919);
        button.setTextSize(16.0f);
        button.setAllCaps(false);
        button.setBackgroundResource(R.drawable.button_bg);
        button.setFocusable(true);
        button.setMinHeight(dp(48));
        button.setPadding(dp(16), dp(8), dp(16), dp(8));
        return button;
    }

    public int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    public static String raw(EditText field) {
        return field.getText() == null ? "" : field.getText().toString();
    }

    public static String text(EditText field) {
        return field.getText() == null ? "" : field.getText().toString().trim();
    }
}
