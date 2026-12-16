package com.worldstream.tv;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.os.*;
import android.view.*;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.exoplayer.*;
import androidx.media3.ui.PlayerView;
import java.util.*;
import org.json.JSONArray;

@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
public final class WatchActivity extends Activity implements Player.Listener {
  private ExoPlayer player;
  private PlayerView view;
  private TextView cover;
  private boolean strict, approved, started, blocked, sized, retried, frame;
  private String key;
  private final Handler clock = new Handler(Looper.getMainLooper());
  private final Runnable timeout =
      () -> fail("The stream did not start. It may be offline or restricted in your region.");

  @Override
  public void onCreate(Bundle b) {
    super.onCreate(b);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    strict = getIntent().getBooleanExtra("live", true);
    key = getIntent().getStringExtra("key");
    FrameLayout root = new FrameLayout(this);
    view = new PlayerView(this);
    view.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);
    root.addView(view);
    cover = new TextView(this);
    cover.setGravity(Gravity.CENTER);
    cover.setTextSize(20);
    cover.setTextColor(Color.WHITE);
    cover.setBackgroundColor(0xff070d1b);
    root.addView(cover, new FrameLayout.LayoutParams(-1, -1));
    setContentView(root);
    view.requestFocus();
  }

  @Override
  protected void onStart() {
    super.onStart();
    if (player == null && !blocked) open();
  }

  private void open() {
    approved = !strict;
    sized = false;
    frame = false;
    cover.setVisibility(View.VISIBLE);
    cover.setText(strict ? "Checking for Full HD…" : "Opening video…");
    player =
        new ExoPlayer.Builder(
                this, new DefaultRenderersFactory(this).setEnableDecoderFallback(true))
            .build();
    if (getIntent().hasExtra("webPosition")) {
      String[] preferred = TvAudio.preferences(TvAudio.support(this));
      if (preferred.length > 0)
        player.setTrackSelectionParameters(
            player
                .getTrackSelectionParameters()
                .buildUpon()
                .setPreferredAudioMimeTypes(preferred)
                .build());
    }
    view.setPlayer(player);
    if (strict) player.setVolume(0f);
    player.addListener(this);
    player.setMediaItem(MediaItem.fromUri(getIntent().getStringExtra("url")));
    if (getIntent().hasExtra("webPosition"))
      player.seekTo(getIntent().getLongExtra("webPosition", 0L));
    else if (!strict) player.seekTo(prefs().getLong("seek:" + key, 0L));
    player.prepare();
    if (!strict) player.play();
    clock.postDelayed(timeout, 30000);
  }

  // A minimum-size preference alone can fall back to a lower rendition in Media3.
  // Prepare paused, bind only supported Full HD variants, then check decoded dimensions.
  @Override
  public void onTracksChanged(Tracks tracks) {
    if (!strict || blocked || player == null || tracks.isEmpty()) return;
    Tracks.Group best = null;
    List<Integer> eligible = null;
    boolean selected = false, bad = false;
    for (Tracks.Group g : tracks.getGroups()) {
      if (g.getType() != C.TRACK_TYPE_VIDEO) continue;
      List<Integer> ok = new ArrayList<>();
      for (int n = 0; n < g.length; n++) {
        Format f = g.getTrackFormat(n);
        boolean valid = g.isTrackSupported(n) && Catalog.full(f.width, f.height);
        if (valid) ok.add(n);
        if (g.isTrackSelected(n)) {
          selected = true;
          if (!valid) bad = true;
        }
      }
      if (!ok.isEmpty() && (best == null || g.isSelected())) {
        best = g;
        eligible = ok;
      }
    }
    if (best == null) {
      fail("No supported 1920 × 1080 or higher track was found. Try another source.");
      return;
    }
    TrackSelectionOverride desired =
        new TrackSelectionOverride(best.getMediaTrackGroup(), eligible);
    if (!desired.equals(
        player.getTrackSelectionParameters().overrides.get(desired.mediaTrackGroup))) {
      approved = false;
      player.pause();
      cover.setVisibility(View.VISIBLE);
      player.setTrackSelectionParameters(
          player.getTrackSelectionParameters().buildUpon().setOverrideForType(desired).build());
    }
    if (bad && approved) {
      fail("The selected track dropped below Full HD.");
      return;
    }
    if (selected && !bad && !approved) {
      approved = true;
      player.play();
      reveal();
    }
  }

  @Override
  public void onVideoSizeChanged(VideoSize s) {
    if (!strict || blocked || player == null) return;
    if (!Catalog.full(s.width, s.height)) {
      sized = false;
      cover.setVisibility(View.VISIBLE);
      if (approved && (s.width > 0 || s.height > 0))
        fail("Video dropped below Full HD. Playback stopped.");
      return;
    }
    sized = true;
    reveal();
  }

  @Override
  public void onRenderedFirstFrame() {
    frame = true;
    reveal();
  }

  private void reveal() {
    if (blocked || !frame || !approved || (strict && !sized)) return;
    cover.setVisibility(View.GONE);
    player.setVolume(1f);
    clock.removeCallbacks(timeout);
    if (started || key == null || key.isEmpty()) return;
    started = true;
    List<String> ids = history(prefs());
    ids.remove(key);
    ids.add(0, key);
    prefs()
        .edit()
        .putString("history", new JSONArray(ids.subList(0, Math.min(30, ids.size()))).toString())
        .apply();
  }

  static List<String> history(SharedPreferences p) {
    List<String> ids = new ArrayList<>();
    try {
      JSONArray a = new JSONArray(p.getString("history", "[]"));
      for (int i = 0; i < a.length(); i++) ids.add(a.getString(i));
    } catch (Exception ignored) {
    }
    return ids;
  }

  private SharedPreferences prefs() {
    return getSharedPreferences("ws", MODE_PRIVATE);
  }

  @Override
  public void onPlayerError(PlaybackException err) {
    if (blocked || player == null) return;
    if (strict
        && !retried
        && (err.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW
            || err.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT)) {
      retried = true;
      release();
      open();
      return;
    }
    fail(
        "This source could not play. Check your connection and access.\n" + err.getErrorCodeName());
  }

  private void fail(String msg) {
    if (blocked || player == null || isFinishing()) return;
    if (!strict && !started && !isFinishing()) {
      ArrayList<String> alternatives = getIntent().getStringArrayListExtra("backups");
      if (alternatives != null && !alternatives.isEmpty()) {
        String next = alternatives.remove(0);
        if (ShuttlePolicy.stable(next)) {
          release();
          getIntent().putExtra("url", next).putStringArrayListExtra("backups", alternatives);
          Toast.makeText(this, "Trying the next verified source…", Toast.LENGTH_SHORT).show();
          open();
          return;
        }
      }
      String page = getIntent().getStringExtra("watchPage");
      if (ShuttlePolicy.watch(page)) {
        blocked = true;
        startActivity(
            new Intent(this, ShuttleActivity.class)
                .putExtra("watchPage", page)
                .putExtra("key", key)
                .putExtra("webOnly", true));
        finish();
        return;
      }
    }
    blocked = true;
    player.pause();
    cover.setVisibility(View.VISIBLE);
    cover.setText("");
    clock.removeCallbacks(timeout);
    new AlertDialog.Builder(this)
        .setTitle("Playback unavailable")
        .setMessage(msg)
        .setPositiveButton("Back", (d, w) -> finish())
        .setOnCancelListener(d -> finish())
        .show();
  }

  private void release() {
    clock.removeCallbacks(timeout);
    if (player == null) return;
    if (!strict && started && key != null) {
      long pos = player.getCurrentPosition();
      if (player.getPlaybackState() == Player.STATE_ENDED) pos = 0;
      prefs().edit().putLong("seek:" + key, pos).apply();
    }
    player.removeListener(this);
    view.setPlayer(null);
    player.release();
    player = null;
  }

  @Override
  protected void onStop() {
    release();
    super.onStop();
  }
}