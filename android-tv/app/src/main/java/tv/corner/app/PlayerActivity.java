package tv.corner.app;

import android.app.Activity;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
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
    private View controls;
    private boolean fillFrame;
    private TextView fitButton;
    private SurfaceHolder holder;
    private int index;
    private boolean listBuilt;
    private View listPanel;
    private TextView message;
    private View nextCard;
    private TextView nextLabel;
    private int nextSeconds;
    private TextView pauseButton;
    private boolean paused;
    private int playIndex;
    private MediaPlayer player;
    private boolean ready;
    private int resumeAt;
    private View resumePanel;
    private boolean scrubbing;
    private SeekBar seek;
    private boolean started;
    private TextView timeView;
    private boolean timedOut;
    private TextView titleView;
    private long watchStarted;
    private int watchedMs;
    private int pendingSeek = -1;
    private String channelName = "";
    private final List<String[]> tries = new ArrayList();
    private String channelId = "";
    private String sectionKey = "live";
    private String icon = "";
    private String playingUrl = "";
    private String failReason = "Could not open this video";
    private final ArrayList<String> ids = new ArrayList<>();
    private final ArrayList<String> names = new ArrayList<>();
    private final ArrayList<String> urls = new ArrayList<>();
    private final ArrayList<String> icons = new ArrayList<>();
    private final Handler handler = new Handler();
    private final Runnable giveUp = new Runnable() {
        @Override
        public void run() {
            if (!PlayerActivity.this.ready) {
                PlayerActivity.this.timedOut = true;
                PlayerActivity.this.openNext();
            }
        }
    };
    private final Runnable hideBar = new Runnable() {
        @Override
        public void run() {
            if (PlayerActivity.this.controls != null && PlayerActivity.this.ready) {
                PlayerActivity.this.controls.setVisibility(8);
            }
        }
    };
    private final Runnable applySeek = new Runnable() {
        @Override
        public void run() {
            int target = PlayerActivity.this.pendingSeek;
            PlayerActivity.this.pendingSeek = -1;
            PlayerActivity.this.scrubbing = false;
            if (target >= 0 && PlayerActivity.this.player != null && PlayerActivity.this.ready && !PlayerActivity.this.channelId.startsWith("live:")) {
                try {
                    PlayerActivity.this.player.seekTo(target);
                } catch (Exception e) {
                    PlayerActivity.this.note("Cannot move in this video");
                }
            }
        }
    };
    private final Runnable clock = new Runnable() {
        @Override
        public void run() {
            PlayerActivity.this.paintTime();
            if (PlayerActivity.this.controls.getVisibility() == 0) {
                PlayerActivity.this.handler.postDelayed(this, 1000L);
            }
        }
    };
    private final Runnable nextTick = new Runnable() {
        @Override
        public void run() {
            PlayerActivity.this.nextSeconds -= 1;
            if (PlayerActivity.this.nextSeconds <= 0) {
                PlayerActivity.this.nextCard.setVisibility(8);
                PlayerActivity.this.stepItem(1);
            } else {
                PlayerActivity.this.paintNext();
                PlayerActivity.this.handler.postDelayed(this, 1000L);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);
        this.message = (TextView) findViewById(R.id.player_message);
        this.controls = findViewById(R.id.player_controls);
        this.titleView = (TextView) findViewById(R.id.player_title);
        this.timeView = (TextView) findViewById(R.id.player_time);
        this.pauseButton = (TextView) findViewById(R.id.player_pause);
        this.seek = (SeekBar) findViewById(R.id.player_seek);
        this.seek.setMax(1000);
        this.seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int duration;
                if (fromUser && (duration = PlayerActivity.this.durationMs()) > 0) {
                    PlayerActivity.this.scrubbing = true;
                    PlayerActivity.this.pendingSeek = (int) ((duration * progress) / 1000);
                    PlayerActivity.this.timeView.setText(PlayerActivity.clock(PlayerActivity.this.pendingSeek) + "  /  " + PlayerActivity.clock(duration));
                    PlayerActivity.this.handler.removeCallbacks(PlayerActivity.this.applySeek);
                    PlayerActivity.this.handler.postDelayed(PlayerActivity.this.applySeek, 220L);
                    PlayerActivity.this.handler.removeCallbacks(PlayerActivity.this.hideBar);
                    PlayerActivity.this.handler.postDelayed(PlayerActivity.this.hideBar, 5000L);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
                PlayerActivity.this.scrubbing = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                PlayerActivity.this.handler.removeCallbacks(PlayerActivity.this.applySeek);
                PlayerActivity.this.applySeek.run();
            }
        });
        this.seek.setNextFocusDownId(R.id.player_pause);
        findViewById(R.id.player_prev).setNextFocusUpId(R.id.player_seek);
        findViewById(R.id.player_back).setNextFocusUpId(R.id.player_seek);
        findViewById(R.id.player_pause).setNextFocusUpId(R.id.player_seek);
        findViewById(R.id.player_restart).setNextFocusUpId(R.id.player_seek);
        findViewById(R.id.player_fwd).setNextFocusUpId(R.id.player_seek);
        findViewById(R.id.player_next).setNextFocusUpId(R.id.player_seek);
        findViewById(R.id.player_list_open).setNextFocusUpId(R.id.player_seek);
        findViewById(R.id.player_fit).setNextFocusUpId(R.id.player_seek);
        this.listPanel = findViewById(R.id.player_list);
        this.resumePanel = findViewById(R.id.player_resume);
        this.nextCard = findViewById(R.id.player_nextcard);
        this.nextLabel = (TextView) findViewById(R.id.next_label);
        this.fitButton = (TextView) findViewById(R.id.player_fit);
        readQueue();
        String url = getIntent().getStringExtra("url");
        String name = getIntent().getStringExtra("name");
        if (name != null) {
            this.channelName = name;
        }
        this.channelId = getIntent().getStringExtra("id");
        if (this.channelId == null) {
            this.channelId = "";
        }
        String section = getIntent().getStringExtra("section");
        if (section != null && section.length() > 0) {
            this.sectionKey = section;
        }
        String poster = getIntent().getStringExtra("icon");
        if (poster != null) {
            this.icon = poster;
        }
        this.resumeAt = getIntent().getIntExtra("position", 0);
        this.titleView.setText(this.channelName);
        wire(R.id.player_prev, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerActivity.this.stepItem(-1);
            }
        });
        wire(R.id.player_back, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerActivity.this.seekBy(-10000);
            }
        });
        wire(R.id.player_pause, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerActivity.this.toggle();
            }
        });
        wire(R.id.player_restart, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerActivity.this.restart();
            }
        });
        wire(R.id.player_fwd, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerActivity.this.seekBy(PlayerActivity.SKIP);
            }
        });
        wire(R.id.player_next, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerActivity.this.stepItem(1);
            }
        });
        wire(R.id.player_list_open, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerActivity.this.showList();
            }
        });
        wire(R.id.player_fit, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerActivity.this.toggleFit();
            }
        });
        wire(R.id.resume_continue, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerActivity.this.chooseResume(true);
            }
        });
        wire(R.id.resume_start, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerActivity.this.chooseResume(false);
            }
        });
        wire(R.id.next_play, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerActivity.this.cancelNext();
                PlayerActivity.this.stepItem(1);
            }
        });
        wire(R.id.next_stay, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerActivity.this.cancelNext();
            }
        });
        if (url == null || url.length() == 0) {
            this.message.setText("Missing stream");
            return;
        }
        queueTries(url);
        SurfaceView video = (SurfaceView) findViewById(R.id.video);
        this.holder = video.getHolder();
        this.holder.addCallback(this);
        this.message.setText("Opening…");
    }

    private void readQueue() {
        ArrayList<String> extraIds = getIntent().getStringArrayListExtra("ids");
        ArrayList<String> extraNames = getIntent().getStringArrayListExtra("names");
        ArrayList<String> extraUrls = getIntent().getStringArrayListExtra("urls");
        ArrayList<String> extraIcons = getIntent().getStringArrayListExtra("icons");
        if (extraIds == null || extraUrls == null || extraIds.size() != extraUrls.size()) {
            return;
        }
        this.ids.addAll(extraIds);
        this.urls.addAll(extraUrls);
        if (extraNames != null) {
            this.names.addAll(extraNames);
        }
        if (extraIcons != null) {
            this.icons.addAll(extraIcons);
        }
        this.playIndex = getIntent().getIntExtra("index", 0);
        if (this.playIndex < 0 || this.playIndex >= this.ids.size()) {
            this.playIndex = 0;
        }
    }

    private void wire(int id, View.OnClickListener listener) {
        findViewById(id).setOnClickListener(listener);
    }

    @Override
    public void surfaceCreated(SurfaceHolder surfaceHolder) {
        this.holder = surfaceHolder;
        if (this.player != null) {
            this.player.setDisplay(this.holder);
        }
        if (!this.started) {
            this.started = true;
            openNext();
        }
    }

    @Override
    public void surfaceChanged(SurfaceHolder surfaceHolder, int format, int width, int height) {
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder surfaceHolder) {
        if (this.player != null) {
            this.player.setDisplay(null);
        }
    }

    private void queueTries(String url) {
        this.tries.clear();
        this.index = 0;
        List<String> found = new ArrayList<>();
        if (url.contains("/live/") && url.endsWith(".m3u8")) {
            found.add(url.substring(0, url.length() - 5) + ".ts");
        }
        found.add(url);
        for (String candidate : found) {
            for (String agent : Net.AGENTS) {
                this.tries.add(new String[]{candidate, agent});
            }
        }
    }

    public void openNext() {
        this.handler.removeCallbacks(this.giveUp);
        releasePlayer();
        this.ready = false;
        this.paused = false;
        if (this.index >= this.tries.size()) {
            this.message.setText(this.timedOut ? "The server took too long to start the video" : this.failReason);
            this.message.setVisibility(0);
            return;
        }
        this.timedOut = false;
        final String[] attempt = this.tries.get(this.index);
        this.index++;
        this.message.setText("Opening…");
        this.message.setVisibility(0);
        this.player = new MediaPlayer();
        this.player.setAudioStreamType(3);
        this.player.setScreenOnWhilePlaying(true);
        if (this.holder != null) {
            this.player.setDisplay(this.holder);
        }
        this.player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override
            public void onPrepared(MediaPlayer mp) {
                int i;
                PlayerActivity.this.ready = true;
                PlayerActivity.this.playingUrl = attempt[0];
                PlayerActivity.this.handler.removeCallbacks(PlayerActivity.this.giveUp);
                PlayerActivity.this.message.setVisibility(8);
                try {
                    if (PlayerActivity.this.fillFrame) {
                        i = 2;
                    } else {
                        i = 1;
                    }
                    mp.setVideoScalingMode(i);
                } catch (Exception e) {
                }
                if (PlayerActivity.this.resumeAt <= 20000 || PlayerActivity.this.channelId.startsWith("live:")) {
                    PlayerActivity.this.resumeAt = 0;
                    mp.start();
                    PlayerActivity.this.markPlaying();
                    PlayerActivity.this.paused = false;
                    PlayerActivity.this.paintPause();
                } else {
                    PlayerActivity.this.paused = true;
                    PlayerActivity.this.paintPause();
                    TextView label = (TextView) PlayerActivity.this.findViewById(R.id.resume_label);
                    label.setText("Continue from " + PlayerActivity.clock(PlayerActivity.this.resumeAt) + "?");
                    PlayerActivity.this.resumePanel.setVisibility(0);
                    PlayerActivity.this.findViewById(R.id.resume_continue).requestFocus();
                }
                if (PlayerActivity.this.channelId.startsWith("live:")) {
                    PlayerActivity.this.loadGuide();
                }
            }
        });
        this.player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            @Override
            public void onCompletion(MediaPlayer mp) {
                PlayerActivity.this.markPaused();
                PlayerActivity.this.paused = true;
                PlayerActivity.this.paintPause();
                if (!PlayerActivity.this.channelId.startsWith("live:") && PlayerActivity.this.playIndex + 1 < PlayerActivity.this.ids.size()) {
                    PlayerActivity.this.offerNext();
                }
            }
        });
        this.player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override
            public boolean onError(MediaPlayer mp, int what, int extra) {
                String str;
                PlayerActivity.this.timedOut = false;
                PlayerActivity playerActivity = PlayerActivity.this;
                if (what == -1010) {
                    str = "This TV cannot play this video";
                } else {
                    str = "The server did not send a playable stream";
                }
                playerActivity.failReason = str;
                PlayerActivity.this.handler.post(new Runnable() {
                    @Override
                    public void run() {
                        PlayerActivity.this.openNext();
                    }
                });
                return true;
            }
        });
        try {
            String target = Net.cleanUrl(attempt[0]);
            if (target == null) {
                throw new Exception("unsupported");
            }
            Map<String, String> headers = new HashMap<>();
            headers.put("User-Agent", attempt[1]);
            this.player.setDataSource(this, Uri.parse(target), headers);
            this.player.prepareAsync();
            this.handler.postDelayed(this.giveUp, 20000L);
        } catch (Exception e) {
            this.failReason = "This TV cannot open that link";
            openNext();
        }
    }

    public void restart() {
        cancelNext();
        this.resumeAt = 0;
        if (!this.channelId.startsWith("live:") && this.player != null && this.ready) {
            try {
                this.player.seekTo(0);
                this.player.start();
                this.paused = false;
                markPlaying();
                paintPause();
                paintTime();
                showBar(R.id.player_restart);
                return;
            } catch (Exception e) {
            }
        }
        String url = this.playingUrl;
        if (url.length() == 0 && getIntent().getStringExtra("url") != null) {
            url = getIntent().getStringExtra("url");
        }
        if (url.length() == 0) {
            return;
        }
        queueTries(url);
        openNext();
        showBar(R.id.player_restart);
    }

    public void toggle() {
        if (this.player == null || !this.ready) {
            return;
        }
        try {
            if (!this.paused && this.player.isPlaying()) {
                this.player.pause();
                this.paused = true;
                markPaused();
                paintPause();
                showBar(R.id.player_pause);
            }
            this.player.start();
            this.paused = false;
            markPlaying();
            paintPause();
            showBar(R.id.player_pause);
        } catch (Exception e) {
        }
    }

    public void seekBy(int delta) {
        if (this.channelId.startsWith("live:")) {
            note("Live");
            return;
        }
        if (this.player == null || !this.ready) {
            return;
        }
        try {
            int duration = this.player.getDuration();
            int target = this.player.getCurrentPosition() + delta;
            if (target < 0) {
                target = 0;
            }
            if (duration > 0 && target > duration - 1500) {
                target = Math.max(0, duration - 1500);
            }
            this.player.seekTo(target);
            note(clock(target) + (delta < 0 ? "  -10s" : "  +10s"));
        } catch (Exception e) {
            note("Cannot move in this video");
        }
        showBar(R.id.player_seek);
    }

    public void stepItem(int delta) {
        int next = this.playIndex + delta;
        if (this.ids.isEmpty() || next < 0 || next >= this.ids.size()) {
            note(delta < 0 ? "No previous episode" : "No next episode");
            showBar(delta < 0 ? R.id.player_prev : R.id.player_next);
            return;
        }
        remember();
        this.playIndex = next;
        this.channelId = this.ids.get(next);
        this.channelName = next < this.names.size() ? this.names.get(next) : "";
        this.icon = next < this.icons.size() ? this.icons.get(next) : "";
        String url = this.urls.get(next);
        if (this.channelId.startsWith("live:")) {
            this.sectionKey = "live";
        } else if (this.channelId.startsWith("vod:")) {
            this.sectionKey = "vod";
        } else {
            this.sectionKey = "series";
        }
        this.titleView.setText(this.channelName);
        this.resumeAt = 0;
        queueTries(url);
        this.listBuilt = false;
        openNext();
        showBar(delta < 0 ? R.id.player_prev : R.id.player_next);
    }

    private void showBar(int focusId) {
        this.controls.setVisibility(0);
        this.titleView.setText(this.channelName);
        paintPause();
        paintTime();
        this.handler.removeCallbacks(this.hideBar);
        this.handler.removeCallbacks(this.clock);
        this.handler.post(this.clock);
        this.handler.postDelayed(this.hideBar, 5000L);
        View focus = findViewById(focusId);
        if (focus != null) {
            focus.requestFocus();
        }
    }

    public void paintPause() {
        this.pauseButton.setText(this.paused ? "Play" : "Pause");
    }

    public void paintTime() {
        if (this.channelId.startsWith("live:")) {
            this.seek.setVisibility(8);
            String shown = this.timeView.getText() == null ? "" : this.timeView.getText().toString();
            if (shown.startsWith("Now") || shown.startsWith("Next")) {
                return;
            }
            this.timeView.setText("Live");
            return;
        }
        this.seek.setVisibility(0);
        int position = this.pendingSeek >= 0 ? this.pendingSeek : 0;
        int duration = durationMs();
        if (this.pendingSeek < 0) {
            try {
                if (this.player != null && this.ready) {
                    position = this.player.getCurrentPosition();
                }
            } catch (Exception e) {
            }
        }
        this.timeView.setText(duration > 0 ? clock(position) + "  /  " + clock(duration) : clock(position));
        if (!this.scrubbing && this.pendingSeek < 0 && duration > 0) {
            int step = (int) Math.max(8L, Math.min(30L, 10000000 / duration));
            this.seek.setKeyProgressIncrement(step);
            this.seek.setProgress((int) Math.min(1000L, (position * 1000) / duration));
        }
    }

    public int durationMs() {
        try {
            if (this.player != null && this.ready) {
                return Math.max(0, this.player.getDuration());
            }
        } catch (Exception e) {
        }
        return 0;
    }

    public void note(String text) {
        this.message.setText(text);
        this.message.setVisibility(0);
        this.handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (PlayerActivity.this.ready && !"Opening…".equals(String.valueOf(PlayerActivity.this.message.getText()))) {
                    PlayerActivity.this.message.setVisibility(8);
                }
            }
        }, 1200L);
    }

    public static String clock(int ms) {
        int total = Math.max(0, ms / 1000);
        int hour = total / 3600;
        int minute = (total % 3600) / 60;
        int second = total % 60;
        return hour > 0 ? hour + ":" + pad(minute) + ":" + pad(second) : minute + ":" + pad(second);
    }

    private static String pad(int value) {
        return value < 10 ? "0" + value : String.valueOf(value);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == 4) {
            if (this.nextCard.getVisibility() == 0) {
                cancelNext();
                return true;
            }
            if (this.listPanel.getVisibility() == 0) {
                this.listPanel.setVisibility(8);
                return true;
            }
            if (this.resumePanel.getVisibility() == 0) {
                finish();
                return true;
            }
            if (this.controls.getVisibility() == 0) {
                this.controls.setVisibility(8);
                this.handler.removeCallbacks(this.hideBar);
                return true;
            }
            finish();
            return true;
        }
        boolean bar = this.controls.getVisibility() == 0;
        if (this.listPanel.getVisibility() == 0 && (keyCode == 21 || keyCode == 22)) {
            return true;
        }
        if (!bar && (keyCode == 82 || keyCode == 174)) {
            showList();
            return true;
        }
        if (!bar && (keyCode == 23 || keyCode == 66 || keyCode == 85)) {
            toggle();
            return true;
        }
        if (!bar && (keyCode == 21 || keyCode == 89)) {
            seekBy(-10000);
            return true;
        }
        if (!bar && (keyCode == 22 || keyCode == 90)) {
            seekBy(SKIP);
            return true;
        }
        if (!bar && keyCode == 19) {
            showBar(this.seek.getVisibility() == 0 ? R.id.player_seek : R.id.player_prev);
            return true;
        }
        if (!bar && keyCode == 88) {
            showBar(R.id.player_prev);
            return true;
        }
        if (!bar && (keyCode == 20 || keyCode == 87)) {
            showBar(R.id.player_next);
            return true;
        }
        if (this.listPanel.getVisibility() == 0 && (keyCode == 21 || keyCode == 22)) {
            return true;
        }
        if (bar && keyCode == 85) {
            toggle();
            return true;
        }
        if (bar) {
            this.handler.removeCallbacks(this.hideBar);
            this.handler.postDelayed(this.hideBar, 5000L);
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (this.player != null && this.ready && !this.paused) {
            try {
                if (this.player.isPlaying()) {
                    this.player.pause();
                }
            } catch (Exception e) {
            }
            markPaused();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (this.player != null && this.ready && !this.paused && this.resumePanel.getVisibility() != 0) {
            try {
                this.player.start();
                markPlaying();
            } catch (Exception e) {
            }
        }
    }

    @Override
    protected void onDestroy() {
        remember();
        this.handler.removeCallbacks(this.giveUp);
        this.handler.removeCallbacks(this.hideBar);
        this.handler.removeCallbacks(this.clock);
        this.handler.removeCallbacks(this.nextTick);
        releasePlayer();
        super.onDestroy();
    }

    private void remember() {
        markPaused();
        if (this.channelId.length() == 0) {
            return;
        }
        int position = 0;
        int duration = 0;
        try {
            if (this.player != null && this.ready) {
                position = this.player.getCurrentPosition();
                duration = this.player.getDuration();
            }
        } catch (Exception e) {
        }
        String url = this.playingUrl;
        History.watched(this, this.sectionKey, new Channel(this.channelId, this.channelName, "", (url.length() != 0 || getIntent().getStringExtra("url") == null) ? url : getIntent().getStringExtra("url"), 0, this.icon), position, duration, this.watchedMs);
    }

    public void markPlaying() {
        if (this.watchStarted == 0) {
            this.watchStarted = SystemClock.elapsedRealtime();
        }
    }

    public void markPaused() {
        if (this.watchStarted == 0) {
            return;
        }
        this.watchedMs += (int) (SystemClock.elapsedRealtime() - this.watchStarted);
        this.watchStarted = 0L;
    }

    public void chooseResume(boolean keep) {
        this.resumePanel.setVisibility(8);
        if (this.player == null) {
            return;
        }
        try {
            this.player.seekTo(keep ? this.resumeAt : 0);
            this.player.start();
            this.resumeAt = 0;
            this.paused = false;
            markPlaying();
            paintPause();
        } catch (Exception e) {
        }
    }

    public void toggleFit() {
        this.fillFrame = !this.fillFrame;
        this.fitButton.setText(this.fillFrame ? "Fit" : "Fill");
        if (this.player != null && this.ready) {
            try {
                this.player.setVideoScalingMode(this.fillFrame ? 2 : 1);
            } catch (Exception e) {
            }
        }
    }

    public void offerNext() {
        this.nextSeconds = 8;
        this.nextCard.setVisibility(0);
        paintNext();
        findViewById(R.id.next_stay).requestFocus();
        this.handler.removeCallbacks(this.nextTick);
        this.handler.postDelayed(this.nextTick, 1000L);
    }

    public void paintNext() {
        String name = this.playIndex + 1 < this.names.size() ? this.names.get(this.playIndex + 1) : "the next episode";
        this.nextLabel.setText("Next in " + this.nextSeconds + "s\n" + name);
    }

    public void cancelNext() {
        this.handler.removeCallbacks(this.nextTick);
        this.nextCard.setVisibility(8);
    }

    public void showList() {
        if (!this.listBuilt) {
            buildList();
        }
        this.listPanel.setVisibility(0);
        this.controls.setVisibility(8);
        this.handler.removeCallbacks(this.hideBar);
    }

    private void buildList() {
        LinearLayout rows = (LinearLayout) findViewById(R.id.player_list_rows);
        rows.removeAllViews();
        String heading = this.channelId.startsWith("episode:") ? "Episodes" : this.channelId.startsWith("vod:") ? "Movies" : "Channels";
        ((TextView) findViewById(R.id.player_list_title)).setText(heading);
        View current = null;
        int i = 0;
        while (i < this.ids.size()) {
            final int at = i;
            TextView item = new TextView(this);
            item.setText(i < this.names.size() ? this.names.get(i) : "Untitled");
            item.setTextColor(i == this.playIndex ? -1 : -3813152);
            item.setTextSize(16.0f);
            item.setMinHeight(Math.round(getResources().getDisplayMetrics().density * 48.0f));
            item.setGravity(16);
            item.setPadding(18, 10, 18, 10);
            item.setFocusable(true);
            item.setClickable(true);
            item.setBackgroundResource(R.drawable.row_bg);
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    PlayerActivity.this.listPanel.setVisibility(8);
                    if (at != PlayerActivity.this.playIndex) {
                        PlayerActivity.this.stepItem(at - PlayerActivity.this.playIndex);
                    }
                }
            });
            rows.addView(item);
            if (i == this.playIndex) {
                current = item;
            }
            i++;
        }
        this.listBuilt = true;
        if (current != null) {
            current.requestFocus();
        }
    }

    public void loadGuide() {
        final Store snapshot = Store.load(this);
        final String id = this.channelId;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String guide = Catalog.guide(snapshot, id);
                if (guide.length() == 0) {
                    return;
                }
                PlayerActivity.this.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (id.equals(PlayerActivity.this.channelId)) {
                            PlayerActivity.this.timeView.setText(guide);
                        }
                    }
                });
            }
        }).start();
    }

    private void releasePlayer() {
        MediaPlayer old = this.player;
        this.player = null;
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
}
