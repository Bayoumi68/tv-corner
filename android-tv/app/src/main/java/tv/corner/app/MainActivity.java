package tv.corner.app;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.inputmethod.InputMethodManager;
import android.view.View;
import android.view.ViewGroup;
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
import java.io.File;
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
    private int screenBeforeServer;
    private boolean loading;
    private boolean searchGroupOnly = true;
    private long favAt;
    private long skipClickUntil;
    private String previewUrl = "";
    private int detailToken;
    private Channel previewChannel;
    private boolean previewHold;
    private MediaPlayer previewPlayer;
    private boolean phone;
    private EditText pickFilter;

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
    private View filePick;
    private LinearLayout fileList;
    private TextView filePathView;
    private TextView fileStatus;
    private File pickFolder;
    private String pickMode = "";
    private String pickQuery = "";
    private String managedPath = "";
    private boolean pickFromManage;
    private boolean pickFiltering;
    private String pickReturnPath = "";
    private boolean confirmRemove;
    private int pickToken;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        phone = PhoneMode.isPhone(this);
        if (phone) {
            getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        }
        setContentView(R.layout.activity_main);
        ((TextView) findViewById(R.id.app_version)).setText("v" + BuildConfig.VERSION_NAME);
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
        if (phone) {
            setupPhoneSearch();
        } else {
            search.setInputType(android.text.InputType.TYPE_NULL);
        }
        searchBox.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (phone) openPhoneSearch();
                else showKeys();
            }
        });
        searchBox.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (!phone) hideIme();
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
        findViewById(R.id.home_server).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showConnect();
            }
        });
        findViewById(R.id.add_playlist).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!"live".equals(section) || split.getVisibility() != View.VISIBLE) {
                    toast("Open Live TV first");
                    return;
                }
                openPicker("manage");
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
                if (phone) {
                    openPhoneSearch();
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
        filePick = findViewById(R.id.file_pick);
        fileList = findViewById(R.id.file_pick_list);
        filePathView = findViewById(R.id.file_pick_path);
        fileStatus = findViewById(R.id.file_pick_status);
        findViewById(R.id.file_pick_up).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickerUp();
            }
        });
        findViewById(R.id.file_pick_find).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                togglePickKeys();
            }
        });
        findViewById(R.id.file_pick_add).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickFromManage = true;
                pickMode = "group";
                pickFolder = null;
                pickQuery = "";
                confirmRemove = false;
                showPicker();
            }
        });
        findViewById(R.id.file_pick_update).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refreshManaged();
            }
        });
        findViewById(R.id.file_pick_delete).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                deleteManaged();
            }
        });
        findViewById(R.id.pick_login).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openPicker("login");
            }
        });
        findViewById(R.id.pick_m3u).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openPicker("m3u");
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
                search.postDelayed(runSearch, s.toString().trim().length() == 0 ? 0 : 350);
                placeCaret();
            }
        });

        if (phone) setupPhoneLayout();
        if (phone) makePhoneHomeScrollable();

        tryUsb(true);
    }

    // ---------------------------------------------------------------- phone

    private void setupPhoneSearch() {
        search.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setFocusable(true);
        search.setFocusableInTouchMode(true);
        search.setCursorVisible(true);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
                | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
                | android.view.inputmethod.EditorInfo.IME_FLAG_NO_FULLSCREEN);
        search.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1));
        search.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openPhoneSearch();
            }
        });
        search.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
                        || actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                        || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                    flushSearch();
                    hidePhoneKeyboard(search);
                    if (text(search).length() > 0 && panel.getChildCount() > 0) panel.getChildAt(0).requestFocus();
                    return true;
                }
                return false;
            }
        });
        caret.setVisibility(View.GONE);
    }

    private void openPhoneSearch() {
        if (keys.getVisibility() == View.VISIBLE) hideKeys();
        if (phonePortrait() && split.getVisibility() == View.VISIBLE && !panelOpen && seriesStep == 0
                && text(search).length() == 0) {
            // Portrait groups screen hides the panel (and the search box inside it).
            panelOpen = true;
            showCurrentPanel();
        }
        search.requestFocus();
        search.setSelection(raw(search).length());
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(search, InputMethodManager.SHOW_IMPLICIT);
    }

    private void hidePhoneKeyboard(View view) {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null && view != null) imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
    }

    private boolean phoneKeyboardShown() {
        View root = getWindow().getDecorView();
        android.graphics.Rect visible = new android.graphics.Rect();
        root.getWindowVisibleDisplayFrame(visible);
        int covered = root.getHeight() - visible.bottom;
        return covered > root.getHeight() / 5;
    }

    private void setupPhoneLayout() {
        // Toolbar: drop the repeated "TV Corner" label so the buttons fit.
        View toolbar = findViewById(R.id.toolbar);
        if (toolbar instanceof ViewGroup && ((ViewGroup) toolbar).getChildCount() > 0) {
            ((ViewGroup) toolbar).getChildAt(0).setVisibility(View.GONE);
        }
        serverTitle.setPadding(0, serverTitle.getPaddingTop(), dp(8), serverTitle.getPaddingBottom());
        serverTitle.setSingleLine(true);
        serverTitle.setEllipsize(TextUtils.TruncateAt.END);

        // Connect screen: keep the focused field above the keyboard. A full-screen window
        // does not resize for the keyboard, so pad the form and scroll the field into view.
        if (connect instanceof ViewGroup && ((ViewGroup) connect).getChildCount() > 0) {
            phoneConnectForm = ((ViewGroup) connect).getChildAt(0);
        }
        EditText[] fields = new EditText[] { serverField, userField, passField, m3uField };
        for (EditText field : fields) {
            field.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    if (hasFocus) schedulePhoneFieldScroll();
                }
            });
            field.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    schedulePhoneFieldScroll();
                }
            });
            // Landscape phones otherwise open the keyboard in full-screen extract mode.
            field.setImeOptions(field.getImeOptions()
                    | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
                    | android.view.inputmethod.EditorInfo.IME_FLAG_NO_FULLSCREEN);
        }
        connect.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                if (connect.getVisibility() != View.VISIBLE || phoneConnectForm == null) return;
                int covered = phoneKeyboardCover();
                int pad = dp(24) + covered;
                if (phoneConnectForm.getPaddingBottom() != pad) {
                    phoneConnectForm.setPadding(phoneConnectForm.getPaddingLeft(), phoneConnectForm.getPaddingTop(),
                            phoneConnectForm.getPaddingRight(), pad);
                    if (covered > 0) schedulePhoneFieldScroll();
                }
            }
        });
    }

    private View phoneConnectForm;

    private int phoneKeyboardCover() {
        View root = getWindow().getDecorView();
        android.graphics.Rect visible = new android.graphics.Rect();
        root.getWindowVisibleDisplayFrame(visible);
        int[] at = new int[2];
        root.getLocationOnScreen(at);
        int covered = (at[1] + root.getHeight()) - visible.bottom;
        if (covered > root.getHeight() / 6) return covered;
        // A full-screen window does not report the keyboard in its visible frame, so ask
        // the keyboard itself how tall it is while it is on screen.
        if (!phoneImeShown()) return 0;
        int height = phoneImeHeight();
        return height > root.getHeight() / 6 ? height : 0;
    }

    private boolean phoneImeShown() {
        try {
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            View focus = getCurrentFocus();
            return imm != null && focus instanceof EditText && imm.isActive(focus);
        } catch (Exception error) {
            return false;
        }
    }

    private int phoneImeHeight() {
        try {
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            java.lang.reflect.Method method = imm.getClass().getMethod("getInputMethodWindowVisibleHeight");
            Object value = method.invoke(imm);
            return value instanceof Integer ? (Integer) value : 0;
        } catch (Throwable error) {
            return 0;
        }
    }

    private void schedulePhoneFieldScroll() {
        connect.postDelayed(phoneFieldScroll, 350);
    }

    private final Runnable phoneFieldScroll = new Runnable() {
        @Override
        public void run() {
            View focus = getCurrentFocus();
            if (!(connect instanceof android.widget.ScrollView) || !(focus instanceof EditText) || !isInside(connect, focus)) return;
            int covered = phoneKeyboardCover();
            if (covered <= 0) return;
            android.graphics.Rect visible = new android.graphics.Rect();
            getWindow().getDecorView().getWindowVisibleDisplayFrame(visible);
            int[] at = new int[2];
            focus.getLocationOnScreen(at);
            int fieldBottom = at[1] + focus.getHeight();
            int limit = visible.bottom - dp(12);
            if (fieldBottom > limit) {
                ((android.widget.ScrollView) connect).smoothScrollBy(0, fieldBottom - limit);
            } else if (at[1] < visible.top + dp(8)) {
                ((android.widget.ScrollView) connect).smoothScrollBy(0, at[1] - visible.top - dp(8));
            }
        }
    };

    /**
     * Phone portrait only: while the groups screen is shown the items panel (which holds the
     * status line) is hidden, so repeat loading and error messages under the GROUPS label.
     */
    private void syncPhoneGroupsStatus(boolean groupsShown) {
        if (status == null || groups == null) return;
        if (phoneGroupsStatus == null) {
            if (!groupsShown) return;
            View column = groupsColumn();
            if (!(column instanceof LinearLayout)) return;
            phoneGroupsStatus = new TextView(this);
            phoneGroupsStatus.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15);
            phoneGroupsStatus.setPadding(dp(12), dp(6), dp(12), dp(6));
            ((LinearLayout) column).addView(phoneGroupsStatus, 1, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            status.addTextChangedListener(new android.text.TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(android.text.Editable e) {
                    if (phoneGroupsStatus != null) copyPhoneGroupsStatus();
                }
            });
        }
        copyPhoneGroupsStatus();
        phoneGroupsStatus.setVisibility(groupsShown && phoneGroupsStatus.getText().length() > 0 ? View.VISIBLE : View.GONE);
    }

    private void copyPhoneGroupsStatus() {
        phoneGroupsStatus.setText(status.getText());
        phoneGroupsStatus.setTextColor(status.getCurrentTextColor());
        boolean groupsShown = phonePortrait() && groupsColumn().getVisibility() == View.VISIBLE
                && split.getVisibility() == View.VISIBLE;
        phoneGroupsStatus.setVisibility(groupsShown && phoneGroupsStatus.getText().length() > 0 ? View.VISIBLE : View.GONE);
    }

    private TextView phoneGroupsStatus;

    private boolean phonePortrait() {
        return getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT;
    }

    private View groupsColumn() {
        return (View) groups.getParent().getParent();
    }

    private View panelColumn() {
        return (View) panel.getParent().getParent();
    }

    private static void setColumn(View column, boolean vertical, float weight) {
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) column.getLayoutParams();
        if (vertical) {
            lp.width = LinearLayout.LayoutParams.MATCH_PARENT;
            lp.height = 0;
        } else {
            lp.width = 0;
            lp.height = LinearLayout.LayoutParams.MATCH_PARENT;
        }
        lp.weight = weight;
        column.setLayoutParams(lp);
    }

    /**
     * Phone only. Portrait: the groups are their own full-width screen until a group is
     * opened, then the items fill the width and Back returns to the groups. Landscape:
     * groups and items side by side. The preview column is left out on phones.
     */
    private void applyPhoneBrowseLayout() {
        if (!phone || !(split instanceof LinearLayout)) return;
        LinearLayout splitBox = (LinearLayout) split;
        View groupsCol = groupsColumn();
        View panelCol = panelColumn();
        View previewCol = findViewById(R.id.preview);
        previewCol.setVisibility(View.GONE);
        boolean portrait = phonePortrait();
        boolean searching = text(search).length() > 0;
        boolean itemsShown = panelOpen || seriesStep > 0 || searching;
        syncPhoneGroupsStatus(portrait && !itemsShown);
        if (portrait) {
            splitBox.setOrientation(LinearLayout.VERTICAL);
            setColumn(groupsCol, true, 1f);
            setColumn(panelCol, true, 1f);
            groupsCol.setVisibility(itemsShown ? View.GONE : View.VISIBLE);
            panelCol.setVisibility(itemsShown ? View.VISIBLE : View.GONE);
        } else {
            splitBox.setOrientation(LinearLayout.HORIZONTAL);
            setColumn(groupsCol, false, 3.2f);
            setColumn(panelCol, false, 6.8f);
            groupsCol.setVisibility(View.VISIBLE);
            panelCol.setVisibility(View.VISIBLE);
        }
        panelCol.setPadding(portrait ? 0 : dp(12), panelCol.getPaddingTop(), portrait ? 0 : dp(8), panelCol.getPaddingBottom());
        layoutPhoneToolbar(portrait);
    }

    private void layoutPhoneToolbar(boolean portrait) {
        View toolbar = findViewById(R.id.toolbar);
        if (!(toolbar instanceof LinearLayout)) return;
        LinearLayout bar = (LinearLayout) toolbar;
        if (phoneToolbarRow == null) {
            phoneToolbarRow = new LinearLayout(this);
            phoneToolbarRow.setOrientation(LinearLayout.HORIZONTAL);
            phoneToolbarRow.setGravity(android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.RIGHT);
            phoneToolbarScroll = new android.widget.HorizontalScrollView(this);
            phoneToolbarScroll.setHorizontalScrollBarEnabled(false);
            phoneToolbarScroll.addView(phoneToolbarRow, new android.widget.HorizontalScrollView.LayoutParams(
                    android.widget.HorizontalScrollView.LayoutParams.WRAP_CONTENT, android.widget.HorizontalScrollView.LayoutParams.WRAP_CONTENT));
            List<View> buttons = new ArrayList<View>();
            for (int i = 0; i < bar.getChildCount(); i++) {
                View child = bar.getChildAt(i);
                if (child instanceof Button) buttons.add(child);
            }
            for (View button : buttons) {
                bar.removeView(button);
                phoneToolbarRow.addView(button);
            }
            bar.addView(phoneToolbarScroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }
        ViewGroup parent = (ViewGroup) bar.getParent();
        if (portrait) {
            if (phoneToolbarScroll.getParent() == bar) {
                bar.removeView(phoneToolbarScroll);
                int at = parent.indexOfChild(bar);
                parent.addView(phoneToolbarScroll, at + 1, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                phoneToolbarRow.setPadding(dp(8), dp(4), dp(8), 0);
            }
            phoneToolbarRow.setMinimumWidth(phoneToolbarScroll.getWidth() > 0 ? phoneToolbarScroll.getWidth() : getResources().getDisplayMetrics().widthPixels);
            setPhoneToolbarCompact(true);
        } else {
            if (phoneToolbarScroll.getParent() != bar) {
                ((ViewGroup) phoneToolbarScroll.getParent()).removeView(phoneToolbarScroll);
                bar.addView(phoneToolbarScroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                phoneToolbarRow.setPadding(0, 0, 0, 0);
            }
            phoneToolbarRow.setMinimumWidth(0);
            setPhoneToolbarCompact(false);
        }
        phoneToolbarScroll.setVisibility(bar.getVisibility());
    }

    private LinearLayout phoneToolbarRow;

    private void setPhoneToolbarCompact(boolean compact) {
        if (phoneToolbarRow == null) return;
        for (int i = 0; i < phoneToolbarRow.getChildCount(); i++) {
            View child = phoneToolbarRow.getChildAt(i);
            if (!(child instanceof Button)) continue;
            Button button = (Button) child;
            Integer saved = (Integer) button.getTag(R.id.toolbar);
            if (saved == null) {
                button.setTag(R.id.toolbar, Integer.valueOf(button.getPaddingLeft()));
                saved = Integer.valueOf(button.getPaddingLeft());
            }
            int pad = compact ? dp(9) : saved.intValue();
            button.setPadding(pad, button.getPaddingTop(), pad, button.getPaddingBottom());
            button.setTextSize(compact ? 14 : 15);
            ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) button.getLayoutParams();
            if (compact && mlp.rightMargin > dp(4)) mlp.rightMargin = dp(4);
            button.setLayoutParams(mlp);
        }
        if (compact) {
            phoneToolbarScroll.post(new Runnable() {
                @Override
                public void run() {
                    if (phoneToolbarScroll.getWidth() > 0) phoneToolbarRow.setMinimumWidth(phoneToolbarScroll.getWidth());
                }
            });
        }
    }
    private android.widget.HorizontalScrollView phoneToolbarScroll;

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (!phone) return;
        applyPhoneBrowseLayout();
    }

    /** Phone only: on a short landscape screen the home tiles can be taller than the screen, so let them scroll. */
    private void makePhoneHomeScrollable() {
        View column = home_content();
        if (column == null || !(column.getParent() instanceof android.widget.FrameLayout)) return;
        android.widget.FrameLayout frame = (android.widget.FrameLayout) column.getParent();
        int at = frame.indexOfChild(column);
        frame.removeView(column);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(column, new android.widget.ScrollView.LayoutParams(
                android.widget.ScrollView.LayoutParams.MATCH_PARENT, android.widget.ScrollView.LayoutParams.WRAP_CONTENT));
        frame.addView(scroll, at, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
    }

    private View home_content() {
        if (!(home instanceof ViewGroup)) return null;
        ViewGroup frame = (ViewGroup) home;
        for (int i = 0; i < frame.getChildCount(); i++) {
            View child = frame.getChildAt(i);
            if (child instanceof LinearLayout) return child;
        }
        return null;
    }

    private void setupPhonePickFilter() {
        if (pickFilter != null) return;
        pickFilter = new EditText(this);
        pickFilter.setSingleLine(true);
        pickFilter.setHint("Type to filter this folder");
        pickFilter.setTextColor(0xFFF4F7FB);
        pickFilter.setHintTextColor(0xFF8E98AB);
        pickFilter.setTextSize(16);
        pickFilter.setBackgroundResource(R.drawable.field_bg);
        pickFilter.setPadding(dp(12), dp(6), dp(12), dp(6));
        pickFilter.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        pickFilter.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
                | android.view.inputmethod.EditorInfo.IME_FLAG_NO_FULLSCREEN);
        LinearLayout.LayoutParams filterLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46));
        filterLp.bottomMargin = dp(8);
        pickFilter.setLayoutParams(filterLp);
        pickFilter.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                if (!phone || !pickFiltering) return;
                String next = s.toString();
                if (next.equals(pickQuery)) return;
                pickQuery = next;
                showPicker();
            }
        });
        pickFilter.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                hidePickKeys();
                hidePhoneKeyboard(pickFilter);
                return true;
            }
        });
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

    private boolean usbAutomatic;

    private void tryUsb(final boolean automatic) {
        if (automatic && store.saved()) {
            showHome();
            return;
        }
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            usbAutomatic = automatic;
            if (!automatic) connectError.setText("Allow storage access, then try Read USB again.");
            requestPermissions(new String[] { android.Manifest.permission.READ_EXTERNAL_STORAGE }, 17);
            return;
        }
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

    private void openPicker(String mode) {
        pickMode = mode;
        pickFolder = null;
        pickQuery = "";
        pickFromManage = false;
        confirmRemove = false;
        filePick.setVisibility(View.VISIBLE);
        filePick.bringToFront();
        lockBehind(true);
        holdPickerFocus();
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            fileStatus.setText("Allow storage access, then the folders will appear.");
            requestPermissions(new String[] { android.Manifest.permission.READ_EXTERNAL_STORAGE }, 21);
            return;
        }
        if ("manage".equals(mode)) showManager();
        else showPicker();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == 17) {
            boolean granted = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
            if (granted) tryUsb(usbAutomatic);
            else if (usbAutomatic && store.saved()) showHome();
            else {
                connectError.setText("Storage access was denied, so the USB stick cannot be read.");
                showConnect();
            }
            return;
        }
        if (requestCode == 21 && filePick.getVisibility() == View.VISIBLE) {
            if ("manage".equals(pickMode)) showManager();
            else showPicker();
        }
    }

    private void showManager() {
        pickMode = "manage";
        hidePickKeys();
        ((TextView) findViewById(R.id.file_pick_title)).setText("Playlist groups");
        filePathView.setText("Extra groups only. The main server stays.");
        browseTools(false);
        ((Button) findViewById(R.id.file_pick_delete)).setText("Delete");
        fileList.removeAllViews();
        if (store.playlists.isEmpty()) {
            fileList.addView(pickerRow("No playlist groups yet. Press Add.", null));
            fileStatus.setText("Add reads a file from the USB stick.");
            managedPath = "";
            chainPicker(findViewById(R.id.file_pick_add));
            return;
        }
        for (final String path : store.playlists) {
            TextView row = pickerRow(Catalog.playlistTitle(path) + "\n" + path, null);
            row.setFocusable(true);
            row.setClickable(true);
            row.setTag(path);
            if (phone) {
                row.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (!path.equals(managedPath)) confirmRemove = false;
                        managedPath = path;
                        ((Button) findViewById(R.id.file_pick_delete)).setText("Delete");
                        for (int i = 0; i < fileList.getChildCount(); i++) {
                            fileList.getChildAt(i).setActivated(fileList.getChildAt(i) == v);
                        }
                    }
                });
            }
            row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    if (!hasFocus) return;
                    if (!path.equals(managedPath)) confirmRemove = false;
                    managedPath = path;
                    ((Button) findViewById(R.id.file_pick_delete)).setText("Delete");
                }
            });
            fileList.addView(row);
        }
        fileStatus.setText(store.playlists.size() + " groups. Update reads the file again. Delete removes the group.");
        if (fileList.getChildAt(0) != null) chainPicker(fileList.getChildAt(0));
        else chainPicker(findViewById(R.id.file_pick_add));
    }

    private void showPicker() {
        final int token = ++pickToken;
        final File folder = pickFolder;
        final String query = pickQuery.toLowerCase(java.util.Locale.US);
        filePathView.setText(folder == null ? "Storage and USB" : folder.getAbsolutePath());
        ((TextView) findViewById(R.id.file_pick_title)).setText("group".equals(pickMode) ? "Choose a playlist" : "login".equals(pickMode) ? "Choose the login file" : "Choose the M3U file");
        browseTools(true);
        fileStatus.setText(query.length() == 0 ? "Reading folders…" : "Find: " + pickQuery);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<File> rows = new ArrayList<File>();
                boolean stuck = false;
                if (folder == null) rows.addAll(UsbConfig.roots());
                else {
                    File[] kids = UsbConfig.listFiles(folder);
                    if (kids == null) stuck = true;
                    else {
                        for (File kid : kids) {
                            if (kid.getName().startsWith(".")) continue;
                            if (!kid.isDirectory() && !kid.isFile()) continue;
                            if (query.length() > 0 && !kid.getName().toLowerCase(java.util.Locale.US).contains(query)) continue;
                            rows.add(kid);
                        }
                    }
                }
                final boolean unreadable = stuck;
                java.util.Collections.sort(rows, new java.util.Comparator<File>() {
                    @Override
                    public int compare(File a, File b) {
                        int rankA = a.isDirectory() ? 0 : playlistFile(a) ? 1 : 2;
                        int rankB = b.isDirectory() ? 0 : playlistFile(b) ? 1 : 2;
                        if (rankA != rankB) return rankA - rankB;
                        return a.getName().compareToIgnoreCase(b.getName());
                    }
                });
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (token != pickToken || filePick.getVisibility() != View.VISIBLE || "manage".equals(pickMode)) return;
                        fileList.removeAllViews();
                        if (pickFiltering) fileStatus.setText("Find: " + pickQuery);
                        else if (unreadable) fileStatus.setText("This folder did not answer. Press Back.");
                        else fileStatus.setText(rows.size() + (folder == null ? " places. OK opens a folder." : " items. OK opens. Back goes up."));
                        if (rows.isEmpty()) {
                            fileList.addView(pickerRow(folder == null ? "No storage found. Connect the USB stick." : unreadable ? "Cannot read this folder." : "Nothing in this folder.", null));
                        }
                        View focus = null;
                        for (final File file : rows) {
                            View row = pickerRow(pickerLabel(file, folder == null), file);
                            fileList.addView(row);
                            if (file.getAbsolutePath().equals(pickReturnPath)) focus = row;
                            else if (focus == null) focus = row;
                        }
                        if (focus == null && fileList.getChildCount() > 0) focus = fileList.getChildAt(0);
                        chainPicker(pickFiltering ? null : focus);
                    }
                });
            }
        }).start();
    }

    private void browseTools(boolean browsing) {
        findViewById(R.id.file_pick_up).setVisibility(browsing ? View.VISIBLE : View.GONE);
        findViewById(R.id.file_pick_find).setVisibility(browsing ? View.VISIBLE : View.GONE);
        findViewById(R.id.file_pick_add).setVisibility(browsing ? View.GONE : View.VISIBLE);
        findViewById(R.id.file_pick_update).setVisibility(browsing ? View.GONE : View.VISIBLE);
        findViewById(R.id.file_pick_delete).setVisibility(browsing ? View.GONE : View.VISIBLE);
    }

    private boolean playlistFile(File file) {
        String name = file.getName().toLowerCase(java.util.Locale.US);
        return name.endsWith(".m3u") || name.endsWith(".m3u8") || name.endsWith(".txt");
    }

    private String pickerLabel(File file, boolean root) {
        if (root) return file.getName() + "\n" + file.getAbsolutePath();
        if (file.isDirectory()) return "Folder    " + file.getName();
        String size = fileSize(file.length());
        if (playlistFile(file)) return "Playlist    " + file.getName() + "    " + size;
        return "File    " + file.getName() + "    " + size;
    }

    private String fileSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
        return String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    private boolean pickAccepts(File file) {
        String name = file.getName().toLowerCase(java.util.Locale.US);
        if ("m3u".equals(pickMode)) return name.endsWith(".m3u") || name.endsWith(".m3u8");
        return file.isFile();
    }

    private String pickerLabel(File file) {
        if (file.isDirectory()) return file.getName() + "    folder";
        return file.getName();
    }

    private TextView pickerRow(String label, final File file) {
        TextView row = new TextView(this);
        row.setText(label);
        row.setTextSize(16);
        row.setTextColor(label.startsWith("Playlist") ? 0xFFE7C27A : label.startsWith("File") ? 0xFF9AA396 : 0xFFF4F7FB);
        row.setMaxLines(3);
        row.setMinHeight(dp(48));
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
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
                        pickReturnPath = "";
                        pickFolder = file;
                        pickQuery = "";
                        hidePickKeys();
                        showPicker();
                    } else {
                        choosePicked(file);
                    }
                }
            });
        }
        return row;
    }

    private void choosePicked(final File file) {
        connectError.setText("Reading " + file.getName() + "…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if ("group".equals(pickMode) || "m3u".equals(pickMode)) {
                        final String path = file.getAbsolutePath();
                        if ("group".equals(pickMode)) Catalog.loadM3u(path);
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if ("group".equals(pickMode)) {
                                    boolean had = store.upsertPlaylist(MainActivity.this, path);
                                    String name = Catalog.playlistTitle(path);
                                    lastGroup.put("live", name);
                                    closePicker();
                                    toast(had ? "Updated " + name : "Added " + name);
                                    openSection("live", true);
                                    return;
                                }
                                store.kind = "m3u";
                                store.m3u = path;
                                m3uField.setText(path);
                                store.save(MainActivity.this);
                                closePicker();
                                connectError.setText("Playlist selected. Press Open playlist.");
                            }
                        });
                        return;
                    }
                    final String body = UsbConfig.read(file);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                UsbConfig.apply(store, body);
                                serverField.setText(store.server);
                                userField.setText(store.username);
                                passField.setText(store.password);
                                m3uField.setText(store.m3u);
                                store.save(MainActivity.this);
                                closePicker();
                                connectError.setText("m3u".equals(store.kind)
                                        ? "Playlist loaded from the file. Press Open playlist."
                                        : "Login loaded. Press Connect.");
                            } catch (Exception error) {
                                connectError.setText(error.getMessage());
                            }
                        }
                    });
                } catch (final Exception error) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            String message = error.getMessage() == null ? "Could not read that file" : error.getMessage();
                            fileStatus.setText(message);
                            connectError.setText(message);
                        }
                    });
                }
            }
        }).start();
    }

    private void closePicker() {
        pickToken++;
        hidePickKeys();
        lockBehind(false);
        filePick.setVisibility(View.GONE);
        View playlists = findViewById(R.id.add_playlist);
        if (playlists.getVisibility() == View.VISIBLE) playlists.requestFocus();
        else if (!"group".equals(pickMode) && !"manage".equals(pickMode)) {
            findViewById("login".equals(pickMode) ? R.id.pick_login : R.id.pick_m3u).requestFocus();
        }
    }

    private boolean pickerBack() {
        if (filePick.getVisibility() != View.VISIBLE) return false;
        View keysBox = findViewById(R.id.file_pick_keys);
        if (keysBox.getVisibility() == View.VISIBLE) {
            hidePickKeys();
            return true;
        }
        if (pickQuery.length() > 0 && !"manage".equals(pickMode)) {
            pickQuery = "";
            showPicker();
            return true;
        }
        if ("manage".equals(pickMode)) {
            closePicker();
            return true;
        }
        if (pickFolder != null) {
            pickerUp();
            return true;
        }
        if (pickFromManage) {
            showManager();
            return true;
        }
        closePicker();
        return true;
    }

    private void pickerUp() {
        if (pickFolder == null) {
            if (pickFromManage) showManager();
            else fileStatus.setText("Already at the top. Back leaves the browser.");
            return;
        }
        pickReturnPath = pickFolder.getAbsolutePath();
        File parent = pickFolder.getParentFile();
        boolean root = false;
        for (File place : UsbConfig.roots()) {
            if (place.getAbsolutePath().equals(pickFolder.getAbsolutePath())) root = true;
        }
        pickFolder = root ? null : parent;
        pickQuery = "";
        hidePickKeys();
        showPicker();
    }

    private void togglePickKeys() {
        LinearLayout box = findViewById(R.id.file_pick_keys);
        if (box.getVisibility() == View.VISIBLE) {
            hidePickKeys();
            return;
        }
        pickFiltering = true;
        if (phone) {
            setupPhonePickFilter();
            if (pickFilter.getParent() == null) {
                box.removeAllViews();
                // Above the list, so the keyboard at the bottom never covers the field or the matches.
                ViewGroup pickBox = (ViewGroup) fileList.getParent().getParent().getParent();
                int at = pickBox.indexOfChild((View) fileList.getParent().getParent());
                pickBox.addView(pickFilter, at);
            }
            pickFilter.setVisibility(View.VISIBLE);
            if (!pickQuery.equals(pickFilter.getText().toString())) pickFilter.setText(pickQuery);
            box.setVisibility(View.VISIBLE);
            fileStatus.setText(pickQuery.length() == 0 ? "Type to filter this folder." : "Find: " + pickQuery);
            pickFilter.requestFocus();
            pickFilter.setSelection(pickFilter.getText().length());
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(pickFilter, InputMethodManager.SHOW_IMPLICIT);
            return;
        }
        if (box.getChildCount() == 0) {
            box.addView(pickKeyRow("abcdefghij"));
            box.addView(pickKeyRow("klmnopqrst"));
            box.addView(pickKeyRow("uvwxyz"));
            LinearLayout tools = new LinearLayout(this);
            tools.setOrientation(LinearLayout.HORIZONTAL);
            tools.addView(key("space", " "));
            tools.addView(key("del", "del"));
            tools.addView(key("OK", "ok"));
            box.addView(tools);
        }
        box.setVisibility(View.VISIBLE);
        fileStatus.setText(pickQuery.length() == 0 ? "Type to filter this folder. OK closes the keyboard." : "Find: " + pickQuery);
        if (box.getChildAt(0) instanceof ViewGroup && ((ViewGroup) box.getChildAt(0)).getChildCount() > 0) {
            ((ViewGroup) box.getChildAt(0)).getChildAt(0).requestFocus();
        }
    }

    private LinearLayout pickKeyRow(String letters) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < letters.length(); i++) {
            String letter = String.valueOf(letters.charAt(i));
            row.addView(key(letter, letter));
        }
        return row;
    }

    private void hidePickKeys() {
        boolean restore = pickFiltering && filePick.getVisibility() == View.VISIBLE;
        pickFiltering = false;
        View box = findViewById(R.id.file_pick_keys);
        if (box != null) box.setVisibility(View.GONE);
        if (phone && pickFilter != null) {
            pickFilter.setVisibility(View.GONE);
            hidePhoneKeyboard(pickFilter);
        }
        if (restore && fileList.getChildCount() > 0) chainPicker(fileList.getChildAt(0));
    }

    private void lockBehind(boolean lock) {
        int mode = lock ? ViewGroup.FOCUS_BLOCK_DESCENDANTS : ViewGroup.FOCUS_AFTER_DESCENDANTS;
        if (browse instanceof ViewGroup) ((ViewGroup) browse).setDescendantFocusability(mode);
        if (connect instanceof ViewGroup) ((ViewGroup) connect).setDescendantFocusability(mode);
    }

    private void holdPickerFocus() {
        int[] ids = new int[] { R.id.file_pick_up, R.id.file_pick_find, R.id.file_pick_add, R.id.file_pick_update, R.id.file_pick_delete };
        for (int i = 0; i < ids.length; i++) {
            View button = findViewById(ids[i]);
            button.setNextFocusUpId(button.getId());
        }
    }

    private void chainPicker(final View landing) {
        View up = findViewById("manage".equals(pickMode) ? R.id.file_pick_add : R.id.file_pick_up);
        int count = fileList.getChildCount();
        for (int i = 0; i < count; i++) {
            View row = fileList.getChildAt(i);
            if (row.getId() == View.NO_ID) row.setId(View.generateViewId());
            View above = i == 0 ? up : fileList.getChildAt(i - 1);
            View below = i + 1 < count ? fileList.getChildAt(i + 1) : row;
            if (above.getId() == View.NO_ID) above.setId(View.generateViewId());
            row.setNextFocusUpId(above.getId());
            row.setNextFocusDownId(below.getId());
            row.setNextFocusLeftId(row.getId());
            row.setNextFocusRightId(row.getId());
        }
        if (up.getVisibility() == View.VISIBLE && count > 0) up.setNextFocusDownId(fileList.getChildAt(0).getId());
        if (landing == null) return;
        landing.post(new Runnable() {
            @Override
            public void run() {
                if (filePick.getVisibility() != View.VISIBLE) return;
                landing.requestFocus();
                landing.requestRectangleOnScreen(new android.graphics.Rect(0, 0, landing.getWidth(), landing.getHeight()), true);
            }
        });
    }

    private void refreshManaged() {
        final String path = selectedPlaylist();
        if (path.length() == 0) {
            fileStatus.setText("Select a playlist group first.");
            return;
        }
        fileStatus.setText("Reading " + Catalog.playlistTitle(path) + "…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Catalog.loadM3u(path);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            lastGroup.put("live", Catalog.playlistTitle(path));
                            toast("Updated " + Catalog.playlistTitle(path));
                            openSection("live", true);
                            showManager();
                        }
                    });
                } catch (final Exception error) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            fileStatus.setText(error.getMessage() == null ? "Could not read that playlist" : error.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    private void deleteManaged() {
        final String path = selectedPlaylist();
        if (path.length() == 0) {
            fileStatus.setText("Select a playlist group first.");
            return;
        }
        if (!confirmRemove || !path.equals(managedPath)) {
            confirmRemove = true;
            managedPath = path;
            ((Button) findViewById(R.id.file_pick_delete)).setText("Delete now");
            fileStatus.setText("Delete " + Catalog.playlistTitle(path) + "? Press Delete now. The server is not touched.");
            return;
        }
        confirmRemove = false;
        store.removePlaylist(this, path);
        managedPath = "";
        toast("Removed " + Catalog.playlistTitle(path));
        lastGroup.put("live", "All");
        openSection("live", true);
        showManager();
    }

    private String selectedPlaylist() {
        View focus = getCurrentFocus();
        if (focus != null && focus.getTag() instanceof String) return (String) focus.getTag();
        return managedPath == null ? "" : managedPath;
    }

    private void showConnect() {
        if (connect.getVisibility() != View.VISIBLE) {
            screenBeforeServer = split.getVisibility() == View.VISIBLE ? 2 : browse.getVisibility() == View.VISIBLE ? 1 : 0;
        }
        connect.setVisibility(View.VISIBLE);
        browse.setVisibility(View.GONE);
        filePick.setVisibility(View.GONE);
        lockBehind(false);
        serverField.requestFocus();
    }

    private void showHome() {
        connect.setVisibility(View.GONE);
        browse.setVisibility(View.VISIBLE);
        home.setVisibility(View.VISIBLE);
        split.setVisibility(View.GONE);
        findViewById(R.id.toolbar).setVisibility(View.GONE);
        if (phone && phoneToolbarScroll != null) phoneToolbarScroll.setVisibility(View.GONE);
        findViewById(R.id.add_playlist).setVisibility(View.GONE);
        ((StarField) findViewById(R.id.stars)).setRunning(true);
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
        findViewById(R.id.toolbar).setVisibility(View.VISIBLE);
        if (phone && phoneToolbarScroll != null) phoneToolbarScroll.setVisibility(View.VISIBLE);
        findViewById(R.id.add_playlist).setVisibility("live".equals(next) ? View.VISIBLE : View.GONE);
        ((StarField) findViewById(R.id.stars)).setRunning(false);
        groups.removeAllViews();
        if (phone) applyPhoneBrowseLayout();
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
        findViewById(R.id.toolbar).setVisibility(View.VISIBLE);
        if (phone && phoneToolbarScroll != null) phoneToolbarScroll.setVisibility(View.VISIBLE);
        ((StarField) findViewById(R.id.stars)).setRunning(false);
        groups.removeAllViews();
        panel.removeAllViews();
        serverTitle.setText("Favorites");
        findViewById(R.id.add_playlist).setVisibility(View.GONE);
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
        findViewById(R.id.preview).setVisibility(phone ? View.GONE : View.VISIBLE);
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
            unparkSearchForSeries();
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

    private boolean searchSpansSection() {
        return seriesStep == 0 && text(search).length() > 0;
    }

    private void paintGroupViews() {
        for (int i = 0; i < groups.getChildCount(); i++) {
            View child = groups.getChildAt(i);
            if (!(child instanceof TextView)) continue;
            TextView item = (TextView) child;
            if (item.getTag() instanceof String) {
                List<Channel> members = currentTree.get(item.getTag());
                if (members != null) item.setText(item.getTag() + "    " + members.size());
            }
            boolean selected = item.getTag() != null && item.getTag().equals(selectedGroup) && !searchSpansSection();
            item.setActivated(selected);
            if (!item.hasFocus()) item.setTextColor(selected ? 0xFFFFFFFF : 0xFF8E98AB);
        }
    }

    private void showCurrentPanel() {
        paintGroupViews();
        TextView heading = findViewById(R.id.panel_title);
        heading.setText(crumb());
        int shown = 0;
        if (seriesStep == 1) {
            renderSeasons();
            shown = panel.getChildCount();
            if (shown > 0 && "continue".equals(panel.getChildAt(0).getTag())) shown--;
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
        if (phone) applyPhoneBrowseLayout();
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

    /**
     * A search result was chosen (play, preview, or opening a series/season): put the
     * keyboard away so it does not stay on screen over the list or the preview.
     * The search text and the results stay as they are.
     */
    private String parkedSeriesQuery;
    private boolean seriesQueryParked;

    /** A query that found a series must not filter that series' seasons/episodes. */
    private void parkSearchForSeries() {
        if (seriesQueryParked || text(search).length() == 0) return;
        parkedSeriesQuery = raw(search);
        seriesQueryParked = true;
        search.removeCallbacks(runSearch);
        search.setText("");
        search.removeCallbacks(runSearch);
    }

    private void unparkSearchForSeries() {
        if (!seriesQueryParked) return;
        seriesQueryParked = false;
        String q = parkedSeriesQuery == null ? "" : parkedSeriesQuery;
        parkedSeriesQuery = null;
        search.setText(q);
        search.removeCallbacks(runSearch);
    }

    private void dismissSearchInput() {
        if (keys != null && keys.getVisibility() == View.VISIBLE) hideKeys();
        if (phone) {
            if (search != null && search.hasFocus()) {
                hidePhoneKeyboard(search);
                search.clearFocus();
            }
        }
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

    private boolean isBottomKeyRow(View focus) {
        if (keys.getChildCount() == 0) return false;
        View bottom = keys.getChildAt(keys.getChildCount() - 1);
        return focus == bottom || isInside(bottom, focus);
    }

    private void flushSearch() {
        if (search == null) return;
        search.removeCallbacks(runSearch);
        if (text(search).length() > 0) runSearch.run();
    }

    private void finishKeys() {
        flushSearch();
        hideKeys();
        if (text(search).length() > 0 && panel.getChildCount() > 0) {
            panel.getChildAt(0).requestFocus();
        } else {
            searchBox.requestFocus();
        }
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
        TextView done = key("ar".equals(keyMode) ? "تم" : "Done", "done");
        tools.addView(space);
        tools.addView(del);
        tools.addView(clear);
        tools.addView(lang);
        tools.addView(done);
        keys.addView(tools);
        grid[rows.length] = new TextView[] { space, del, clear, lang, done };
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
                if (pickFiltering && filePick.getVisibility() == View.VISIBLE) {
                    if ("del".equals(value)) {
                        if (pickQuery.length() > 0) pickQuery = pickQuery.substring(0, pickQuery.length() - 1);
                    } else if ("ok".equals(value)) {
                        hidePickKeys();
                        return;
                    } else {
                        pickQuery = pickQuery + value;
                    }
                    showPicker();
                    return;
                }
                String current = raw(search);
                if ("del".equals(value)) {
                    if (current.length() > 0) search.setText(current.substring(0, current.length() - 1));
                } else if ("clear".equals(value)) {
                    search.setText("");
                } else if ("done".equals(value)) {
                    finishKeys();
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
        paintGroupViews();
        panel.removeAllViews();
        TextView heading = findViewById(R.id.panel_title);
        heading.setText(sectionTitle(section) + "   ·   " + selectedGroup);
        status.setTextColor(0xFF8E98AB);
        status.setText(phone ? "Tap a group to open it." : "Press OK to open this group.");
        if (phone) applyPhoneBrowseLayout();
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
        final Channel resume = text(search).length() > 0 ? null : resumeEpisode();
        if (resume != null) {
            int at = History.position(this, resume.id);
            String when = at > 0 ? "    ·    from " + clockText(at) : "";
            String season = resume.group.startsWith("Season ") ? "S" + resume.group.substring(7) + " " : "";
            TextView item = rowLabel("▶  Continue    " + season + resume.name + when, false);
            item.setTag("continue");
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dismissSearchInput();
                    focusByPlace.put(placeKey(), "continue");
                    play(resume);
                }
            });
            item.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    if (hasFocus) {
                        focusId = "continue";
                        focusByPlace.put(placeKey(), focusId);
                        if (openSeries != null) showFacts(openSeries);
                    }
                }
            });
            panel.addView(item);
            if (focusId == null || focusId.length() == 0) focusId = "continue";
        }
        for (final String season : seasons.keySet()) {
            if (text(search).length() > 0 && !Organize.matches(season, Organize.fold(text(search)))) continue;
            TextView item = rowLabel(season + "    " + seasons.get(season), false);
            item.setTag("season:" + season);
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dismissSearchInput();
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

    // The newest episode of the open series in Continue watching, if any.
    private Channel resumeEpisode() {
        if (episodes == null || episodes.isEmpty()) return null;
        for (Channel seen : History.list(this, "series")) {
            for (Channel episode : episodes) {
                if (episode.id.equals(seen.id)) return episode;
            }
        }
        return null;
    }

    private static String clockText(int ms) {
        int total = Math.max(0, ms / 1000);
        int h = total / 3600;
        int m = (total % 3600) / 60;
        int sec = total % 60;
        return h > 0 ? String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, sec) : String.format(java.util.Locale.US, "%d:%02d", m, sec);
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
        if (phone) {
            star.setClickable(true);
            star.setMinWidth(dp(44));
            star.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    favoriteWork(channel);
                }
            });
        }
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
                dismissSearchInput();
                if (channel.id.startsWith("series:")) {
                    openEpisodes(channel);
                    return;
                }
                if (phone && "live".equals(section) && channel.url.length() > 0) {
                    play(channel);
                    return;
                }
                if ("live".equals(section) && channel.url.length() > 0) {
                    if (channel.id.startsWith("extra:") || channel.id.startsWith("m3u:")) {
                        play(channel);
                        return;
                    }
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
        findViewById(R.id.preview).setVisibility(phone ? View.GONE : View.VISIBLE);
        boolean live = channel.id.startsWith("live:");
        boolean hold = live && previewHold && channel == previewChannel;
        findViewById(R.id.preview_video).setVisibility(live && !hold ? View.VISIBLE : View.GONE);
        ImageView poster = findViewById(R.id.preview_poster);
        poster.setVisibility(live && !hold ? View.GONE : View.VISIBLE);
        if (!live || hold) Thumbs.load(poster, channel.icon);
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
                android.view.ViewGroup.LayoutParams lp = video.getLayoutParams();
                int height = width * 9 / 16;
                if (lp.width != android.view.ViewGroup.LayoutParams.MATCH_PARENT || lp.height != height) {
                    lp.width = android.view.ViewGroup.LayoutParams.MATCH_PARENT;
                    lp.height = height;
                    video.setLayoutParams(lp);
                }
            }
        });
    }

    private void play(final Channel channel) {
        // An episode opened from Continue watching or Favorites: load its own
        // series so next/previous walk that series, not the list it came from.
        boolean insideSeries = seriesStep > 0 && openSeries != null && contains(episodes, channel.id);
        String seriesKey = channel.series == null ? "" : channel.series;
        if (seriesKey.length() == 0 && channel.id.startsWith("episode:")) seriesKey = History.seriesOf(this, channel.id);
        if (channel.id.startsWith("episode:") && !insideSeries && seriesKey.length() > 0) {
            channel.series = seriesKey;
            final String seriesId = seriesKey.startsWith("series:") ? seriesKey.substring("series:".length()) : seriesKey;
            final Store snapshot = store;
            status.setText("Loading episodes…");
            new Thread(new Runnable() {
                @Override
                public void run() {
                    List<Channel> found = null;
                    try {
                        found = Catalog.seriesEpisodes(snapshot, seriesId);
                    } catch (Exception ignored) {
                    }
                    final List<Channel> list = found;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            status.setText("");
                            launch(channel, contains(list, channel.id) ? list : null);
                        }
                    });
                }
            }).start();
            return;
        }
        launch(channel, null);
    }

    private static boolean contains(List<Channel> list, String id) {
        if (list == null) return false;
        for (Channel item : list) if (item.id.equals(id)) return true;
        return false;
    }

    private void launch(Channel channel, List<Channel> seriesEpisodes) {
        String url = Net.cleanUrl(channel.url);
        if (url == null) {
            toast("This TV cannot open that link");
            return;
        }
        boolean playlist = channel.id.startsWith("extra:") || channel.id.startsWith("m3u:");
        String sec = channel.id.startsWith("vod:") ? "vod" : channel.id.startsWith("series:") || channel.id.startsWith("episode:") ? "series" : "live";
        releasePreview();
        int position = History.position(this, channel.id);
        Channel last = History.last(this);
        if (position == 0 && last != null && channel.id.equals(last.id)) position = History.lastPosition(this);
        Intent intent = new Intent(this, PlayerActivity.class);
        intent.putExtra("url", url);
        intent.putExtra("name", channel.name);
        intent.putExtra("id", channel.id);
        intent.putExtra("section", sec);
        intent.putExtra("icon", channel.icon);
        String seriesOf = channel.series == null ? "" : channel.series;
        if (channel.id.startsWith("episode:") && seriesStep > 0 && contains(episodes, channel.id) && openSeries != null) seriesOf = openSeries.id;
        if (channel.id.startsWith("episode:")) intent.putExtra("series", seriesOf);
        intent.putExtra("position", playlist || "live".equals(sec) ? 0 : position);
        ArrayList<String> ids = new ArrayList<String>();
        ArrayList<String> names = new ArrayList<String>();
        ArrayList<String> urls = new ArrayList<String>();
        ArrayList<String> icons = new ArrayList<String>();
        int at = 0;
        List<Channel> queue = seriesEpisodes != null ? new ArrayList<Channel>(seriesEpisodes) : queueFor(channel);
        if (channel.id.startsWith("extra:") || channel.id.startsWith("m3u:")) {
            queue = new ArrayList<Channel>();
            queue.add(channel);
        }
        for (Channel item : queue) {
            String itemUrl = Net.cleanUrl(item.url);
            if (itemUrl == null) continue;
            if (item.id.equals(channel.id)) at = ids.size();
            ids.add(item.id);
            names.add(item.name);
            urls.add(itemUrl);
            icons.add(item.icon == null ? "" : item.icon);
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
        } catch (Exception error) {
            toast("Could not open the player");
        }
    }

    // The title's own category in its own section (Movies, Live TV, Series),
    // never Favorites or Continue watching.
    private List<Channel> ownGroup(Channel channel) {
        Channel original = null;
        for (Channel item : channels) {
            if (item.id.equals(channel.id)) {
                original = item;
                break;
            }
        }
        List<Channel> out = new ArrayList<Channel>();
        if (original == null) return out;
        String kind = kindOf(original.id);
        for (Channel item : channels) {
            if (item.group.equals(original.group) && kindOf(item.id).equals(kind)) out.add(item);
        }
        return out;
    }

    private static String kindOf(String id) {
        int colon = id.indexOf(':');
        return colon < 0 ? "" : id.substring(0, colon);
    }

    private List<Channel> queueFor(Channel channel) {
        List<Channel> queue = new ArrayList<Channel>();
        if (channel.id.startsWith("episode:")) {
            if (contains(episodes, channel.id)) queue.addAll(episodes);
            else queue.add(channel);
            return queue;
        }
        List<Channel> group = currentTree.get(selectedGroup);
        boolean special = "Continue watching".equals(selectedGroup) || "Favorites".equals(selectedGroup) || "fav".equals(section)
                || text(search).length() > 0;
        if (special || !contains(group, channel.id)) group = ownGroup(channel);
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
        String url = Net.cleanUrl(channel.url);
        if (url == null) {
            toast("This TV cannot open that link");
            return;
        }
        previewChannel = channel;
        previewUrl = url;
        previewHold = false;
        TextView label = findViewById(R.id.preview_name);
        label.setText(channel.name);
        findViewById(R.id.preview_video).setVisibility(View.VISIBLE);
        findViewById(R.id.preview_poster).setVisibility(View.GONE);
        previewPlayer = new MediaPlayer();
        previewPlayer.setAudioStreamType(AudioManager.STREAM_MUSIC);
        final SurfaceView video = findViewById(R.id.preview_video);
        fitPreview();
        if (video.getHolder().getSurface() != null) previewPlayer.setDisplay(video.getHolder());
        previewPlayer.setOnVideoSizeChangedListener(new MediaPlayer.OnVideoSizeChangedListener() {
            @Override
            public void onVideoSizeChanged(MediaPlayer mp, int width, int height) {
                if (width < 1280 && height < 720) return;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (channel == previewChannel) holdPreviewStill(channel);
                    }
                });
            }
        });
        previewPlayer.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override
            public void onPrepared(MediaPlayer mp) {
                try {
                    mp.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT);
                    mp.start();
                } catch (Exception ignored) {
                    label.setText("Preview failed. Press again for full screen.");
                }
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
            previewPlayer.setDataSource(this, Uri.parse(url), headers);
            previewPlayer.prepareAsync();
        } catch (Exception error) {
            releasePreview();
            label.setText("Preview failed. Press again for full screen.");
        }
    }

    private void holdPreviewStill(Channel channel) {
        MediaPlayer old = previewPlayer;
        previewPlayer = null;
        previewHold = true;
        if (old != null) {
            try {
                old.setOnPreparedListener(null);
                old.setOnErrorListener(null);
                old.setOnCompletionListener(null);
                old.setOnVideoSizeChangedListener(null);
                old.setDisplay(null);
            } catch (Exception ignored) {
            }
            try {
                old.release();
            } catch (Exception ignored) {
            }
        }
        if (previewChannel != channel) return;
        findViewById(R.id.preview_video).setVisibility(View.GONE);
        ImageView poster = findViewById(R.id.preview_poster);
        poster.setVisibility(View.VISIBLE);
        Thumbs.load(poster, channel.icon);
        ((TextView) findViewById(R.id.preview_name)).setText(channel.name + "  ·  press again for full screen");
    }

    private void releasePreview() {
        MediaPlayer old = previewPlayer;
        previewPlayer = null;
        previewUrl = "";
        previewHold = false;
        if (old == null) return;
        try {
            old.setOnPreparedListener(null);
            old.setOnErrorListener(null);
            old.setOnCompletionListener(null);
            old.setDisplay(null);
        } catch (Exception ignored) {
        }
        try {
            old.release();
        } catch (Exception ignored) {
        }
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
                            History.collapse(MainActivity.this, series.id, found);
                            episodes = found;
                            openSeries = series;
                            seriesStep = 1;
                            seasonName = "";
                            parkSearchForSeries();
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
            unparkSearchForSeries();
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
        if (phone) {
            if (seriesStep == 2) return "Tap to play this episode. Back returns to the seasons.";
            if (seriesStep == 1) return "Tap to open this season. Back returns to the series.";
            if ("series".equals(section)) return "Tap to open seasons. Hold or tap ☆ to save.";
            if ("vod".equals(section)) return "Tap to play. Hold or tap ☆ to save.";
            if ("live".equals(section)) return "Tap to play. Hold or tap ☆ to save.";
            return "Tap to open. Hold or tap ☆ to save.";
        }
        if (seriesStep == 2) return "OK plays this episode. Left or Back returns to the seasons.";
        if (seriesStep == 1) return "OK opens this season. Left or Back returns to the series.";
        if ("series".equals(section)) return "OK opens seasons. Hold OK to save the series.";
        if ("vod".equals(section)) return "OK plays. Hold OK to save the movie.";
        if ("live".equals(section)) return "OK previews. Again for full screen. Hold OK to save.";
        return "OK opens. Hold OK to save the title.";
    }

    private String emptyHint() {
        if (phone && ("Favorites".equals(selectedGroup) || "fav".equals(section))) return "No favorites yet. Hold a title or tap ☆ to save it.";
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
            if (direction == View.FOCUS_DOWN && focus != null && isInside(keys, focus) && isBottomKeyRow(focus) && text(search).length() > 0) {
                flushSearch();
                if (panel.getChildCount() > 0) {
                    hideKeys();
                    panel.getChildAt(0).requestFocus();
                    return true;
                }
            }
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
        if (phone && filePick.getVisibility() == View.VISIBLE && pickFiltering) {
            hidePickKeys();
            return;
        }
        if (pickerBack()) return;
        if (phone && split.getVisibility() == View.VISIBLE && search.hasFocus()) {
            flushSearch();
            hidePhoneKeyboard(search);
            search.clearFocus();
            return;
        }
        if (connect.getVisibility() == View.VISIBLE) {
            if (screenBeforeServer == 2) {
                connect.setVisibility(View.GONE);
                filePick.setVisibility(View.GONE);
                browse.setVisibility(View.VISIBLE);
                home.setVisibility(View.GONE);
                split.setVisibility(View.VISIBLE);
                findViewById(R.id.toolbar).setVisibility(View.VISIBLE);
        if (phone && phoneToolbarScroll != null) phoneToolbarScroll.setVisibility(View.VISIBLE);
                findViewById(R.id.add_playlist).setVisibility("live".equals(section) ? View.VISIBLE : View.GONE);
                ((StarField) findViewById(R.id.stars)).setRunning(false);
                focusGroup(selectedGroup);
            } else if (screenBeforeServer == 1 || store.saved()) {
                showHome();
            } else {
                super.onBackPressed();
            }
            return;
        }
        View focus = getCurrentFocus();
        if (keys.getVisibility() == View.VISIBLE) {
            flushSearch();
            hideKeys();
            if (text(search).length() > 0 && panel.getChildCount() > 0) {
                panel.getChildAt(0).requestFocus();
            } else {
                focusGroup(selectedGroup);
            }
            return;
        }
        if (text(search).length() > 0 && seriesStep == 0) {
            if (focus != null && isInside(panel, focus)) {
                searchBox.requestFocus();
                return;
            }
            search.setText("");
            return;
        }
        if (backOneLevel()) return;
        if (phone && phonePortrait() && split.getVisibility() == View.VISIBLE && seriesStep == 0
                && panelOpen && text(search).length() == 0) {
            panelOpen = false;
            closePanel();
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
    protected void onStart() {
        super.onStart();
        if (home.getVisibility() == View.VISIBLE) ((StarField) findViewById(R.id.stars)).setRunning(true);
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        // Back from the player: refresh "Continue watching" right away.
        if (split.getVisibility() == View.VISIBLE && !loading) {
            restoreFocus = true;
            renderGroups();
        }
    }

    @Override
    protected void onStop() {
        ((StarField) findViewById(R.id.stars)).setRunning(false);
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
