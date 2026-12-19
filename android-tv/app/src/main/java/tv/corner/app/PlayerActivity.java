package tv.corner.app;

import android.app.Activity;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.view.KeyEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PlayerActivity extends Activity implements SurfaceHolder.Callback {
    private static final int SKIP = 10000;

    private MediaPlayer player;
    private SurfaceHolder holder;
    private TextView message;
    private View controls;
    private TextView titleView;
    private TextView timeView;
    private TextView pauseButton;
    private SeekBar seek;
    private int pendingSeek = -1;
    private boolean scrubbing;
    private String channelName = "";
    private final List<String[]> tries = new ArrayList<String[]>();
    private int index;
    private String channelId = "";
    private String sectionKey = "live";
    private String icon = "";
    private String playingUrl = "";
    private int resumeAt;
    private boolean started;
    private boolean ready;
    private boolean paused;
    private boolean fillFrame;
    private int watchedMs;
    private long watchStarted;
    private boolean remembered;
    private String failReason = "Could not open this video";
    private boolean timedOut;
    private boolean began;
    private int reconnects;
    private int nextSeconds;
    private boolean listBuilt;
    private View listPanel;
    private View resumePanel;
    private View nextCard;
    private TextView nextLabel;
    private TextView fitButton;
    private boolean phone;
    private final ArrayList<String> ids = new ArrayList<String>();
    private final ArrayList<String> names = new ArrayList<String>();
    private final ArrayList<String> urls = new ArrayList<String>();
    private final ArrayList<String> icons = new ArrayList<String>();
    private int playIndex;
    private final Handler handler = new Handler();
    private final Runnable giveUp = new Runnable() {
        @Override
        public void run() {
            if (!ready) {
                timedOut = true;
                openNext();
            }
        }
    };
    private int stalls;
    // Buffering that never ends: reopen the stream where it stopped instead of hanging.
    private final Runnable stall = new Runnable() {
        @Override
        public void run() {
            if (player == null || isFinishing()) return;
            if (stalls >= 3) {
                message.setText("The connection is too slow. Use Restart to try again.");
                message.setVisibility(View.VISIBLE);
                return;
            }
            stalls += 1;
            if (!channelId.startsWith("live:")) {
                try {
                    int at = player.getCurrentPosition();
                    if (at > 0) resumeAt = at;
                } catch (Exception ignored) {
                }
            }
            reconnects = Math.max(reconnects, 1);
            message.setText("Reconnecting…");
            message.setVisibility(View.VISIBLE);
            if (index > 0) index -= 1;
            openNext();
        }
    };
    private final Runnable hideBar = new Runnable() {
        @Override
        public void run() {
            if (controls != null && ready) {
                controls.setVisibility(View.GONE);
                if (phone && phoneBack != null) phoneBack.setVisibility(View.GONE);
            }
        }
    };
    private final Runnable applySeek = new Runnable() {
        @Override
        public void run() {
            int target = pendingSeek;
            pendingSeek = -1;
            scrubbing = false;
            if (target < 0 || player == null || !ready || channelId.startsWith("live:")) return;
            try {
                player.seekTo(target);
            } catch (Exception ignored) {
                note("Cannot move in this video");
            }
        }
    };
    private final Runnable clock = new Runnable() {
        @Override
        public void run() {
            paintTime();
            if (controls.getVisibility() == View.VISIBLE) handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        phone = PhoneMode.isPhone(this);
        setContentView(R.layout.activity_player);
        message = findViewById(R.id.player_message);
        controls = findViewById(R.id.player_controls);
        titleView = findViewById(R.id.player_title);
        timeView = findViewById(R.id.player_time);
        pauseButton = findViewById(R.id.player_pause);
        seek = findViewById(R.id.player_seek);
        seek.setMax(1000);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser) return;
                int duration = durationMs();
                if (duration <= 0) return;
                scrubbing = true;
                pendingSeek = (int) ((long) duration * progress / 1000L);
                timeView.setText(clock(pendingSeek) + "  /  " + clock(duration));
                handler.removeCallbacks(applySeek);
                handler.postDelayed(applySeek, 220);
                handler.removeCallbacks(hideBar);
                handler.postDelayed(hideBar, 5000);
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
                scrubbing = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                handler.removeCallbacks(applySeek);
                applySeek.run();
            }
        });
        seek.setNextFocusDownId(R.id.player_pause);
        findViewById(R.id.player_prev).setNextFocusUpId(R.id.player_seek);
        findViewById(R.id.player_back).setNextFocusUpId(R.id.player_seek);
        findViewById(R.id.player_pause).setNextFocusUpId(R.id.player_seek);
        findViewById(R.id.player_restart).setNextFocusUpId(R.id.player_seek);
        findViewById(R.id.player_fwd).setNextFocusUpId(R.id.player_seek);
        findViewById(R.id.player_next).setNextFocusUpId(R.id.player_seek);
        findViewById(R.id.player_list_open).setNextFocusUpId(R.id.player_seek);
        findViewById(R.id.player_fit).setNextFocusUpId(R.id.player_seek);
        listPanel = findViewById(R.id.player_list);
        resumePanel = findViewById(R.id.player_resume);
        nextCard = findViewById(R.id.player_nextcard);
        nextLabel = findViewById(R.id.next_label);
        fitButton = findViewById(R.id.player_fit);
        readQueue();
        String url = getIntent().getStringExtra("url");
        String name = getIntent().getStringExtra("name");
        if (name != null) channelName = name;
        channelId = getIntent().getStringExtra("id");
        if (channelId == null) channelId = "";
        String section = getIntent().getStringExtra("section");
        if (section != null && section.length() > 0) sectionKey = section;
        String poster = getIntent().getStringExtra("icon");
        if (poster != null) icon = poster;
        resumeAt = getIntent().getIntExtra("position", 0);
        titleView.setText(channelName);
        wire(R.id.player_prev, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stepItem(-1);
            }
        });
        wire(R.id.player_back, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                seekBy(-SKIP);
            }
        });
        wire(R.id.player_pause, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggle();
            }
        });
        wire(R.id.player_restart, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                restart();
            }
        });
        wire(R.id.player_fwd, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                seekBy(SKIP);
            }
        });
        wire(R.id.player_next, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stepItem(1);
            }
        });
        wire(R.id.player_list_open, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showList();
            }
        });
        wire(R.id.player_fit, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleFit();
            }
        });
        wire(R.id.resume_continue, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                chooseResume(true);
            }
        });
        wire(R.id.resume_start, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                chooseResume(false);
            }
        });
        wire(R.id.next_play, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cancelNext();
                stepItem(1);
            }
        });
        wire(R.id.next_stay, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cancelNext();
            }
        });
        if (phone) setupPhoneTouch();
        if (url == null || url.length() == 0) {
            message.setText("Missing stream");
            return;
        }
        queueTries(url);
        SurfaceView video = findViewById(R.id.video);
        holder = video.getHolder();
        holder.addCallback(this);
        message.setText("Opening…");
    }

    /** Phone only: a tap on the picture shows or hides the controls, and a Back button leaves the player. */
    private void setupPhoneTouch() {
        final View video = findViewById(R.id.video);
        video.setClickable(true);
        video.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listPanel.getVisibility() == View.VISIBLE) {
                    listPanel.setVisibility(View.GONE);
                    return;
                }
                if (nextCard.getVisibility() == View.VISIBLE || resumePanel.getVisibility() == View.VISIBLE) return;
                if (controls.getVisibility() == View.VISIBLE) {
                    controls.setVisibility(View.GONE);
                    handler.removeCallbacks(hideBar);
                } else {
                    showBar(0);
                }
            }
        });
        android.widget.FrameLayout root = (android.widget.FrameLayout) controls.getParent();
        float density = getResources().getDisplayMetrics().density;
        TextView back = new TextView(this);
        back.setText("‹  Back");
        back.setTextColor(0xFFF4F1E6);
        back.setTextSize(16);
        back.setGravity(android.view.Gravity.CENTER);
        back.setBackgroundResource(R.drawable.row_bg);
        back.setPadding(Math.round(14 * density), 0, Math.round(14 * density), 0);
        back.setClickable(true);
        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT, Math.round(44 * density));
        lp.gravity = android.view.Gravity.TOP | android.view.Gravity.LEFT;
        lp.leftMargin = Math.round(12 * density);
        lp.topMargin = Math.round(12 * density);
        back.setLayoutParams(lp);
        back.setVisibility(View.GONE);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        root.addView(back);
        phoneBack = back;
        layoutPhoneControls();
    }

    private final int[] phoneButtons = new int[] {
            R.id.player_list_open, R.id.player_prev, R.id.player_back, R.id.player_pause,
            R.id.player_restart, R.id.player_fwd, R.id.player_next, R.id.player_fit };

    /** Phone only: keep the control labels on one line. Portrait gets two rows of four buttons. */
    private void layoutPhoneControls() {
        if (!phone) return;
        float density = getResources().getDisplayMetrics().density;
        boolean portrait = getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT;
        View pause = findViewById(R.id.player_pause);
        if (!(pause.getParent() instanceof LinearLayout)) return;
        LinearLayout row = (LinearLayout) pause.getParent();
        if (phoneSecondRow == null) {
            phoneSecondRow = new LinearLayout(this);
            phoneSecondRow.setOrientation(LinearLayout.HORIZONTAL);
            phoneSecondRow.setGravity(android.view.Gravity.CENTER);
            phoneSecondRow.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }
        for (int i = 0; i < phoneButtons.length; i++) {
            TextView button = findViewById(phoneButtons[i]);
            button.setSingleLine(true);
            button.setTextSize(portrait ? 14 : 15);
            button.setPadding(0, 0, 0, 0);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) button.getLayoutParams();
            int margin = Math.round((portrait ? 3 : 4) * density);
            lp.setMargins(margin, margin, margin, margin);
            button.setLayoutParams(lp);
            boolean second = portrait && i >= 4;
            LinearLayout want = second ? phoneSecondRow : row;
            if (button.getParent() != want) {
                ((LinearLayout) button.getParent()).removeView(button);
                if (second) {
                    want.addView(button);
                } else {
                    // put it back in order among the first-row buttons
                    int at = 0;
                    for (int j = 0; j < i; j++) {
                        View earlier = findViewById(phoneButtons[j]);
                        if (earlier.getParent() == row) at = row.indexOfChild(earlier) + 1;
                    }
                    row.addView(button, at);
                }
            }
        }
        android.view.ViewGroup box = (android.view.ViewGroup) row.getParent();
        if (portrait) {
            if (phoneSecondRow.getParent() == null) box.addView(phoneSecondRow, box.indexOfChild(row) + 1);
        } else if (phoneSecondRow.getParent() != null) {
            box.removeView(phoneSecondRow);
        }
        int screen = getResources().getDisplayMetrics().widthPixels;
        View list = findViewById(R.id.player_list);
        if (list.getLayoutParams().width > screen) list.getLayoutParams().width = screen;
        View resume = findViewById(R.id.player_resume);
        int maxCard = screen - Math.round(32 * density);
        if (resume.getLayoutParams().width > maxCard) resume.getLayoutParams().width = maxCard;
        View next = findViewById(R.id.player_nextcard);
        if (next.getLayoutParams().width > maxCard) next.getLayoutParams().width = maxCard;
        list.requestLayout();
    }

    private LinearLayout phoneSecondRow;

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (phone) layoutPhoneControls();
        if (phone) {
            final View video = findViewById(R.id.video);
            if (video != null) video.post(new Runnable() {
                @Override
                public void run() {
                    fitPhoneVideo();
                }
            });
        }
    }

    private int phoneVideoWidth;
    private int phoneVideoHeight;

    /**
     * Phone only: keep the video's real aspect ratio (letterbox, centered) instead of
     * stretching it to the screen, in portrait and landscape. TV keeps the full-screen surface.
     */
    private void fitPhoneVideo() {
        if (!phone) return;
        final View video = findViewById(R.id.video);
        if (video == null || !(video.getParent() instanceof View)) return;
        View parent = (View) video.getParent();
        int pw = parent.getWidth();
        int ph = parent.getHeight();
        if (pw <= 0 || ph <= 0) return;
        int vw = phoneVideoWidth;
        int vh = phoneVideoHeight;
        if (fillFrame && vw > 0 && vh > 0) {
            // Fill: keep aspect, crop the overflow.
            float scale = Math.max(pw / (float) vw, ph / (float) vh);
            vw = Math.round(vw * scale);
            vh = Math.round(vh * scale);
        } else if (vw > 0 && vh > 0) {
            float scale = Math.min(pw / (float) vw, ph / (float) vh);
            vw = Math.round(vw * scale);
            vh = Math.round(vh * scale);
        } else {
            return;
        }
        android.widget.FrameLayout.LayoutParams lp = (android.widget.FrameLayout.LayoutParams) video.getLayoutParams();
        if (lp.width != vw || lp.height != vh || lp.gravity != android.view.Gravity.CENTER) {
            lp.width = vw;
            lp.height = vh;
            lp.gravity = android.view.Gravity.CENTER;
            video.setLayoutParams(lp);
        }
    }

    private View phoneBack;

    private void readQueue() {
        ArrayList<String> extraIds = getIntent().getStringArrayListExtra("ids");
        ArrayList<String> extraNames = getIntent().getStringArrayListExtra("names");
        ArrayList<String> extraUrls = getIntent().getStringArrayListExtra("urls");
        ArrayList<String> extraIcons = getIntent().getStringArrayListExtra("icons");
        if (extraIds == null || extraUrls == null || extraIds.size() != extraUrls.size()) return;
        ids.addAll(extraIds);
        urls.addAll(extraUrls);
        if (extraNames != null) names.addAll(extraNames);
        if (extraIcons != null) icons.addAll(extraIcons);
        playIndex = getIntent().getIntExtra("index", 0);
        if (playIndex < 0 || playIndex >= ids.size()) playIndex = 0;
    }

    private void wire(int id, View.OnClickListener listener) {
        findViewById(id).setOnClickListener(listener);
    }

    @Override
    public void surfaceCreated(SurfaceHolder surfaceHolder) {
        holder = surfaceHolder;
        if (player != null) player.setDisplay(holder);
        if (!started) {
            started = true;
            openNext();
        }
    }

    @Override
    public void surfaceChanged(SurfaceHolder surfaceHolder, int format, int width, int height) {
        if (phone) fitPhoneVideo();
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder surfaceHolder) {
        if (player != null) player.setDisplay(null);
    }

    private void queueTries(String url) {
        tries.clear();
        index = 0;
        began = false;
        reconnects = 0;
        stalls = 0;
        String primary = url;
        String fallback = null;
        if (url.contains("/live/") && url.endsWith(".m3u8")) {
            fallback = url.substring(0, url.length() - 5) + ".ts";
        } else if (url.contains("/live/") && url.endsWith(".ts")) {
            primary = url.substring(0, url.length() - 3) + ".m3u8";
            fallback = url;
        }
        tries.add(new String[] { primary, Net.AGENTS[0] });
        if (fallback != null) tries.add(new String[] { fallback, Net.AGENTS[0] });
    }

    private void openNext() {
        handler.removeCallbacks(giveUp);
        handler.removeCallbacks(stall);
        releasePlayer();
        ready = false;
        paused = false;
        if (index >= tries.size()) {
            message.setText(timedOut ? "The server took too long to start the video" : failReason);
            message.setVisibility(View.VISIBLE);
            return;
        }
        timedOut = false;
        final String[] attempt = tries.get(index);
        index += 1;
        message.setText("Opening…");
        message.setVisibility(View.VISIBLE);
        player = new MediaPlayer();
        player.setAudioStreamType(AudioManager.STREAM_MUSIC);
        player.setScreenOnWhilePlaying(true);
        if (holder != null) player.setDisplay(holder);
        player.setOnVideoSizeChangedListener(new MediaPlayer.OnVideoSizeChangedListener() {
            @Override
            public void onVideoSizeChanged(MediaPlayer mp, int width, int height) {
                if (!phone || width <= 0 || height <= 0) return;
                phoneVideoWidth = width;
                phoneVideoHeight = height;
                fitPhoneVideo();
            }
        });
        player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override
            public void onPrepared(MediaPlayer mp) {
                ready = true;
                began = true;
                playingUrl = attempt[0];
                handler.removeCallbacks(giveUp);
                message.setVisibility(View.GONE);
                try {
                    mp.setVideoScalingMode(fillFrame
                            ? MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
                            : MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT);
                } catch (Exception ignored) {
                }
                if (resumeAt > 20000 && reconnects == 0 && !channelId.startsWith("live:")) {
                    paused = true;
                    paintPause();
                    TextView label = findViewById(R.id.resume_label);
                    label.setText("Continue from " + clock(resumeAt) + "?");
                    resumePanel.setVisibility(View.VISIBLE);
                    findViewById(R.id.resume_continue).requestFocus();
                } else {
                    int keep = resumeAt;
                    if (reconnects == 0) resumeAt = 0;
                    if (reconnects > 0 && keep > 0 && !channelId.startsWith("live:")) {
                        try {
                            mp.seekTo(keep);
                        } catch (Exception ignored) {
                        }
                    }
                    mp.start();
                    markPlaying();
                    paused = false;
                    paintPause();
                }
                if (channelId.startsWith("live:")) loadGuide();
            }
        });
        player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            @Override
            public void onCompletion(MediaPlayer mp) {
                markPaused();
                paused = true;
                paintPause();
                if (!channelId.startsWith("live:") && playIndex + 1 < ids.size()) offerNext();
            }
        });
        player.setOnInfoListener(new MediaPlayer.OnInfoListener() {
            @Override
            public boolean onInfo(MediaPlayer mp, int what, int extra) {
                if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) {
                    began = true;
                    message.setText("Buffering…");
                    message.setVisibility(View.VISIBLE);
                    handler.removeCallbacks(stall);
                    handler.postDelayed(stall, 20000);
                } else if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END) {
                    began = true;
                    handler.removeCallbacks(stall);
                    if (ready) message.setVisibility(View.GONE);
                }
                return false;
            }
        });
        player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override
            public boolean onError(MediaPlayer mp, int what, int extra) {
                timedOut = false;
                failReason = what == MediaPlayer.MEDIA_ERROR_UNSUPPORTED
                        ? "This TV cannot play this video"
                        : "The server did not send a playable stream";
                if (began && reconnects < 2) {
                    reconnects += 1;
                    if (!channelId.startsWith("live:")) {
                        try {
                            if (player != null) resumeAt = player.getCurrentPosition();
                        } catch (Exception ignored) {
                        }
                    }
                    handler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            if (index > 0) index -= 1;
                            openNext();
                        }
                    }, 1200L * reconnects);
                    return true;
                }
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        openNext();
                    }
                });
                return true;
            }
        });
        try {
            String target = Net.cleanUrl(attempt[0]);
            if (target == null) throw new Exception("unsupported");
            Map<String, String> headers = new HashMap<String, String>();
            headers.put("User-Agent", attempt[1]);
            player.setDataSource(this, Uri.parse(target), headers);
            player.prepareAsync();
            handler.postDelayed(giveUp, 12000);
        } catch (Exception error) {
            failReason = "This TV cannot open that link";
            openNext();
        }
    }

    private void restart() {
        cancelNext();
        resumeAt = 0;
        if (!channelId.startsWith("live:") && player != null && ready) {
            try {
                player.seekTo(0);
                player.start();
                paused = false;
                markPlaying();
                paintPause();
                paintTime();
                showBar(R.id.player_restart);
                return;
            } catch (Exception ignored) {
            }
        }
        String url = playingUrl;
        if (url.length() == 0 && getIntent().getStringExtra("url") != null) url = getIntent().getStringExtra("url");
        if (url.length() == 0) return;
        queueTries(url);
        openNext();
        showBar(R.id.player_restart);
    }

    private void toggle() {
        if (player == null || !ready) return;
        try {
            if (paused || !player.isPlaying()) {
                player.start();
                paused = false;
                markPlaying();
            } else {
                player.pause();
                paused = true;
                markPaused();
            }
        } catch (Exception ignored) {
            return;
        }
        paintPause();
        showBar(R.id.player_pause);
    }

    private void seekBy(int delta) {
        if (channelId.startsWith("live:")) {
            note("Live");
            return;
        }
        if (player == null || !ready) return;
        try {
            int duration = player.getDuration();
            int target = player.getCurrentPosition() + delta;
            if (target < 0) target = 0;
            if (duration > 0 && target > duration - 1500) target = Math.max(0, duration - 1500);
            player.seekTo(target);
            note(clock(target) + (delta < 0 ? "  -10s" : "  +10s"));
        } catch (Exception ignored) {
            note("Cannot move in this video");
        }
        showBar(delta < 0 ? R.id.player_seek : R.id.player_seek);
    }

    private void stepItem(int delta) {
        int next = playIndex + delta;
        if (ids.isEmpty() || next < 0 || next >= ids.size()) {
            note(delta < 0 ? "No previous episode" : "No next episode");
            showBar(delta < 0 ? R.id.player_prev : R.id.player_next);
            return;
        }
        remember();
        playIndex = next;
        channelId = ids.get(next);
        channelName = next < names.size() ? names.get(next) : "";
        icon = next < icons.size() ? icons.get(next) : "";
        String url = urls.get(next);
        if (channelId.startsWith("live:")) sectionKey = "live";
        else if (channelId.startsWith("vod:")) sectionKey = "vod";
        else sectionKey = "series";
        titleView.setText(channelName);
        resumeAt = 0;
        queueTries(url);
        listBuilt = false;
        openNext();
        showBar(delta < 0 ? R.id.player_prev : R.id.player_next);
    }

    private void showBar(int focusId) {
        controls.setVisibility(View.VISIBLE);
        if (phone && phoneBack != null) phoneBack.setVisibility(View.VISIBLE);
        titleView.setText(channelName);
        paintPause();
        paintTime();
        handler.removeCallbacks(hideBar);
        handler.removeCallbacks(clock);
        handler.post(clock);
        handler.postDelayed(hideBar, 5000);
        View focus = findViewById(focusId);
        if (focus != null) focus.requestFocus();
    }

    private void paintPause() {
        pauseButton.setText(paused ? "Play" : "Pause");
    }

    private void paintTime() {
        if (channelId.startsWith("live:")) {
            seek.setVisibility(View.GONE);
            String shown = timeView.getText() == null ? "" : timeView.getText().toString();
            if (!shown.startsWith("Now") && !shown.startsWith("Next")) timeView.setText("Live");
            return;
        }
        seek.setVisibility(View.VISIBLE);
        int position = pendingSeek >= 0 ? pendingSeek : 0;
        int duration = durationMs();
        if (pendingSeek < 0) {
            try {
                if (player != null && ready) position = player.getCurrentPosition();
            } catch (Exception ignored) {
            }
        }
        timeView.setText(duration > 0 ? clock(position) + "  /  " + clock(duration) : clock(position));
        if (!scrubbing && pendingSeek < 0 && duration > 0) {
            int step = (int) Math.max(8L, Math.min(30L, 10000L * 1000L / duration));
            seek.setKeyProgressIncrement(step);
            seek.setProgress((int) Math.min(1000L, (long) position * 1000L / duration));
        }
    }

    private int durationMs() {
        try {
            if (player != null && ready) return Math.max(0, player.getDuration());
        } catch (Exception ignored) {
        }
        return 0;
    }

    private void note(String text) {
        message.setText(text);
        message.setVisibility(View.VISIBLE);
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (ready && !"Opening…".equals(String.valueOf(message.getText()))) message.setVisibility(View.GONE);
            }
        }, 1200);
    }

    private static String clock(int ms) {
        int total = Math.max(0, ms / 1000);
        int hour = total / 3600;
        int minute = (total % 3600) / 60;
        int second = total % 60;
        if (hour > 0) return hour + ":" + pad(minute) + ":" + pad(second);
        return minute + ":" + pad(second);
    }

    private static String pad(int value) {
        return value < 10 ? "0" + value : String.valueOf(value);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (nextCard.getVisibility() == View.VISIBLE) {
                cancelNext();
                return true;
            }
            if (listPanel.getVisibility() == View.VISIBLE) {
                listPanel.setVisibility(View.GONE);
                return true;
            }
            if (resumePanel.getVisibility() == View.VISIBLE) {
                finish();
                return true;
            }
            if (controls.getVisibility() == View.VISIBLE) {
                controls.setVisibility(View.GONE);
                if (phone && phoneBack != null) phoneBack.setVisibility(View.GONE);
                handler.removeCallbacks(hideBar);
                return true;
            }
            finish();
            return true;
        }
        boolean bar = controls.getVisibility() == View.VISIBLE;
        if (listPanel.getVisibility() == View.VISIBLE && (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT)) {
            return true;
        }
        if (!bar && (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_BOOKMARK)) {
            showList();
            return true;
        }
        if (!bar && (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)) {
            toggle();
            return true;
        }
        if (!bar && (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_MEDIA_REWIND)) {
            seekBy(-SKIP);
            return true;
        }
        if (!bar && (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT || keyCode == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)) {
            seekBy(SKIP);
            return true;
        }
        if (!bar && keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            showBar(seek.getVisibility() == View.VISIBLE ? R.id.player_seek : R.id.player_prev);
            return true;
        }
        if (!bar && keyCode == KeyEvent.KEYCODE_MEDIA_PREVIOUS) {
            showBar(R.id.player_prev);
            return true;
        }
        if (!bar && (keyCode == KeyEvent.KEYCODE_DPAD_DOWN || keyCode == KeyEvent.KEYCODE_MEDIA_NEXT)) {
            showBar(R.id.player_next);
            return true;
        }
        if (listPanel.getVisibility() == View.VISIBLE && (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT)) {
            return true;
        }
        if (bar && (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)) {
            toggle();
            return true;
        }
        if (bar) {
            handler.removeCallbacks(hideBar);
            handler.postDelayed(hideBar, 5000);
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (isFinishing() && !remembered) {
            remembered = true;
            remember();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (player != null && ready && !paused) {
            try {
                if (player.isPlaying()) player.pause();
            } catch (Exception ignored) {
            }
            markPaused();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (player != null && ready && !paused && resumePanel.getVisibility() != View.VISIBLE) {
            try {
                player.start();
                markPlaying();
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    protected void onDestroy() {
        if (!remembered) remember();
        handler.removeCallbacks(giveUp);
        handler.removeCallbacks(hideBar);
        handler.removeCallbacks(clock);
        handler.removeCallbacks(nextTick);
        handler.removeCallbacks(stall);
        releasePlayer();
        super.onDestroy();
    }

    private void remember() {
        markPaused();
        if (channelId.length() == 0) return;
        int position = 0;
        int duration = 0;
        try {
            if (player != null && ready) {
                position = player.getCurrentPosition();
                duration = player.getDuration();
            }
        } catch (Exception ignored) {
        }
        String url = playingUrl;
        if (url.length() == 0 && getIntent().getStringExtra("url") != null) url = getIntent().getStringExtra("url");
        Channel item = new Channel(channelId, channelName, "", url, 0, icon);
        if (channelId.startsWith("episode:")) {
            String series = getIntent().getStringExtra("series");
            item.series = series == null ? "" : series;
        }
        History.watched(this, sectionKey, item, position, duration, watchedMs);
    }

    private void markPlaying() {
        if (watchStarted == 0) watchStarted = android.os.SystemClock.elapsedRealtime();
    }

    private void markPaused() {
        if (watchStarted == 0) return;
        watchedMs += (int) (android.os.SystemClock.elapsedRealtime() - watchStarted);
        watchStarted = 0;
    }

    private void chooseResume(boolean keep) {
        resumePanel.setVisibility(View.GONE);
        if (player == null) return;
        try {
            player.seekTo(keep ? resumeAt : 0);
            player.start();
        } catch (Exception ignored) {
            return;
        }
        resumeAt = 0;
        paused = false;
        markPlaying();
        paintPause();
    }

    private void toggleFit() {
        fillFrame = !fillFrame;
        fitButton.setText(fillFrame ? "Fit" : "Fill");
        if (phone) fitPhoneVideo();
        if (player != null && ready) {
            try {
                player.setVideoScalingMode(fillFrame
                        ? MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
                        : MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT);
            } catch (Exception ignored) {
            }
        }
    }

    private void offerNext() {
        nextSeconds = 8;
        nextCard.setVisibility(View.VISIBLE);
        paintNext();
        findViewById(R.id.next_stay).requestFocus();
        handler.removeCallbacks(nextTick);
        handler.postDelayed(nextTick, 1000);
    }

    private void paintNext() {
        String name = playIndex + 1 < names.size() ? names.get(playIndex + 1) : "the next episode";
        nextLabel.setText("Next in " + nextSeconds + "s\n" + name);
    }

    private void cancelNext() {
        handler.removeCallbacks(nextTick);
        nextCard.setVisibility(View.GONE);
    }

    private final Runnable nextTick = new Runnable() {
        @Override
        public void run() {
            nextSeconds -= 1;
            if (nextSeconds <= 0) {
                nextCard.setVisibility(View.GONE);
                stepItem(1);
                return;
            }
            paintNext();
            handler.postDelayed(this, 1000);
        }
    };

    private void showList() {
        if (!listBuilt) buildList();
        listPanel.setVisibility(View.VISIBLE);
        controls.setVisibility(View.GONE);
        if (phone && phoneBack != null) phoneBack.setVisibility(View.GONE);
        handler.removeCallbacks(hideBar);
    }

    private void buildList() {
        LinearLayout rows = findViewById(R.id.player_list_rows);
        rows.removeAllViews();
        String heading = channelId.startsWith("episode:") ? "Episodes" : channelId.startsWith("vod:") ? "Movies" : "Channels";
        ((TextView) findViewById(R.id.player_list_title)).setText(heading);
        View current = null;
        for (int i = 0; i < ids.size(); i++) {
            final int at = i;
            TextView item = new TextView(PlayerActivity.this);
            item.setText(i < names.size() ? names.get(i) : "Untitled");
            item.setTextColor(i == playIndex ? 0xFFFFFFFF : 0xFFC5D0E0);
            item.setTextSize(16);
            item.setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
            item.setGravity(android.view.Gravity.CENTER_VERTICAL);
            item.setPadding(18, 10, 18, 10);
            item.setFocusable(true);
            item.setClickable(true);
            item.setBackgroundResource(R.drawable.row_bg);
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    listPanel.setVisibility(View.GONE);
                    if (at != playIndex) stepItem(at - playIndex);
                }
            });
            rows.addView(item);
            if (i == playIndex) current = item;
        }
        listBuilt = true;
        if (current != null) current.requestFocus();
    }

    private void loadGuide() {
        final Store snapshot = Store.load(this);
        final String id = channelId;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String guide = Catalog.guide(snapshot, id);
                if (guide.length() == 0) return;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (id.equals(channelId)) timeView.setText(guide);
                    }
                });
            }
        }).start();
    }

    private void releasePlayer() {
        handler.removeCallbacks(stall);
        final MediaPlayer old = player;
        player = null;
        if (old == null) return;
        try {
            old.setOnPreparedListener(null);
            old.setOnErrorListener(null);
            old.setOnCompletionListener(null);
            old.setOnInfoListener(null);
            old.setOnVideoSizeChangedListener(null);
            old.setDisplay(null);
        } catch (Exception ignored) {
        }
        // Releasing a player stuck on a slow stream can block for a long time,
        // so do it off the main thread to keep the remote responsive.
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    old.release();
                } catch (Exception ignored) {
                }
            }
        }).start();
    }
}
