package com.worldstream.tv;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Build;
import java.util.ArrayList;
import java.util.List;

final class TvAudio {
  static final int AC3 = 1, PLUS = 2, JOC = 4, PCM = 8;

  private static AudioAttributes media() {
    return new AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
        .build();
  }

  private static boolean direct(Context c, int format) {
    if (Build.VERSION.SDK_INT < 29) return false;
    try {
      AudioFormat f =
          new AudioFormat.Builder()
              .setSampleRate(48000)
              .setChannelMask(AudioFormat.CHANNEL_OUT_5POINT1)
              .setEncoding(format)
              .build();
      if (Build.VERSION.SDK_INT >= 33)
        return AudioManager.getDirectPlaybackSupport(f, media())
            != AudioManager.DIRECT_PLAYBACK_NOT_SUPPORTED;
      return AudioTrack.isDirectPlaybackSupported(f, media());
    } catch (RuntimeException unsupported) {
      return false;
    }
  }

  static int support(Context c) {
    if (Build.VERSION.SDK_INT < 29) return 0;
    return (direct(c, AudioFormat.ENCODING_AC3) ? AC3 : 0)
        | (direct(c, AudioFormat.ENCODING_E_AC3) ? PLUS : 0)
        | (direct(c, AudioFormat.ENCODING_E_AC3_JOC) ? JOC : 0)
        | (direct(c, AudioFormat.ENCODING_PCM_16BIT) ? PCM : 0);
  }

  static String label(int flags) {
    List<String> formats = new ArrayList<>();
    if ((flags & JOC) != 0) formats.add("Dolby Atmos (DD+ JOC)");
    if ((flags & PLUS) != 0) formats.add("Dolby Digital Plus 5.1");
    if ((flags & AC3) != 0) formats.add("Dolby Digital 5.1");
    if ((flags & PCM) != 0) formats.add("PCM 5.1");
    return formats.isEmpty()
        ? "No direct surround format confirmed"
        : android.text.TextUtils.join(", ", formats);
  }

  static String[] preferences(int flags) {
    List<String> formats = new ArrayList<>();
    if ((flags & JOC) != 0) formats.add("audio/eac3-joc");
    if ((flags & PLUS) != 0) formats.add("audio/eac3");
    if ((flags & AC3) != 0) formats.add("audio/ac3");
    return formats.toArray(new String[0]);
  }
}