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
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PlayerActivity extends Activity implements SurfaceHolder.Callback {
    private MediaPlayer player;
    private SurfaceHolder holder;
    private TextView message;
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
    private final Handler handler = new Handler();
    private final Runnable giveUp = new Runnable() {
        @Override
        public void run() {
            if (!ready) openNext();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);
        message = findViewById(R.id.player_message);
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
        if (url == null || url.length() == 0) {
            message.setText("Missing stream");
            return;
        }
        List<String> urls = new ArrayList<String>();
        if (url.contains("/live/") && url.endsWith(".m3u8")) {
            urls.add(url.substring(0, url.length() - 5) + ".ts");
        }
        urls.add(url);
        for (String candidate : urls) {
            for (String agent : Net.AGENTS) {
                tries.add(new String[] { candidate, agent });
            }
        }
        SurfaceView video = findViewById(R.id.video);
        holder = video.getHolder();
        holder.addCallback(this);
        message.setText("Opening…");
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
    public void surfaceChanged(SurfaceHolder surfaceHolder, int format, int width, int height) {}

    @Override
    public void surfaceDestroyed(SurfaceHolder surfaceHolder) {
        if (player != null) player.setDisplay(null);
    }

    private void openNext() {
        handler.removeCallbacks(giveUp);
        releasePlayer();
        ready = false;
        if (index >= tries.size()) {
            message.setText(channelName.length() == 0 ? "Could not open this channel." : "Could not open " + channelName);
            message.setVisibility(View.VISIBLE);
            return;
        }
        final String[] attempt = tries.get(index);
        index += 1;
        message.setText("Opening…");
        message.setVisibility(View.VISIBLE);
        player = new MediaPlayer();
        player.setAudioStreamType(AudioManager.STREAM_MUSIC);
        player.setScreenOnWhilePlaying(true);
        if (holder != null) player.setDisplay(holder);
        player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override
            public void onPrepared(MediaPlayer mp) {
                ready = true;
                playingUrl = attempt[0];
                handler.removeCallbacks(giveUp);
                message.setVisibility(View.GONE);
                if (resumeAt > 8000 && !channelId.startsWith("live:")) mp.seekTo(resumeAt);
                mp.start();
            }
        });
        player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override
            public boolean onError(MediaPlayer mp, int what, int extra) {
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
            Map<String, String> headers = new HashMap<String, String>();
            headers.put("User-Agent", attempt[1]);
            player.setDataSource(this, Uri.parse(attempt[0]), headers);
            player.prepareAsync();
            handler.postDelayed(giveUp, 20000);
        } catch (Exception error) {
            openNext();
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            finish();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (player != null && player.isPlaying()) player.pause();
    }

    @Override
    protected void onDestroy() {
        remember();
        handler.removeCallbacks(giveUp);
        releasePlayer();
        super.onDestroy();
    }

    private void remember() {
        if (channelId.length() == 0) return;
        int position = resumeAt;
        try {
            if (player != null && ready) position = player.getCurrentPosition();
        } catch (Exception ignored) {
        }
        String url = playingUrl;
        if (url.length() == 0 && getIntent().getStringExtra("url") != null) url = getIntent().getStringExtra("url");
        History.remember(this, sectionKey, new Channel(channelId, channelName, "", url, 0, icon), position);
    }

    private void releasePlayer() {
        if (player == null) return;
        try {
            player.reset();
        } catch (Exception ignored) {
        }
        player.release();
        player = null;
    }
}
