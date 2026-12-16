package com.worldstream.tv;

import java.net.URI;

final class ShuttlePolicy {
  static final String HOME = "https://shuttletv.pk/";

  static boolean allowed(String url) {
    if (url == null) return false;
    try {
      URI u = URI.create(url);
      String authority = u.getRawAuthority();
      if (!"https".equalsIgnoreCase(u.getScheme()) || authority == null) return false;
      return authority.equalsIgnoreCase("shuttletv.pk")
          || authority.equalsIgnoreCase("www.shuttletv.pk")
          || authority.equalsIgnoreCase("shuttletv.pk:443")
          || authority.equalsIgnoreCase("www.shuttletv.pk:443");
    } catch (IllegalArgumentException badUrl) {
      return false;
    }
  }

  static int backSteps(String[] history, int current) {
    for (int i = current - 1; i >= 0; i--) if (allowed(history[i])) return current - i;
    return 0;
  }

  static final int TAP = 13;

  static float distance(long heldMs, long deltaMs) {
    if (heldMs <= 120 || deltaMs <= 0) return 0;
    long elapsed = Math.min(40, Math.min(heldMs - 120, deltaMs));
    float dpPerSecond = 260f + Math.min(1f, (heldMs - 120) / 480f) * 630f;
    return elapsed * dpPerSecond / 1000f;
  }

  static boolean unnecessary(String host) {
    if (host == null) return false;
    return host.equals("doubleclick.net")
        || host.endsWith(".doubleclick.net")
        || host.equals("google-analytics.com")
        || host.endsWith(".google-analytics.com")
        || host.equals("googlesyndication.com")
        || host.endsWith(".googlesyndication.com")
        || host.equals("static.cloudflareinsights.com")
        || host.equals("www.googletagmanager.com");
  }

  static boolean directMedia(String url) {
    if (url == null || url.length() > 4096) return false;
    try {
      URI u = URI.create(url);
      String host = u.getHost();
      if (!"https".equalsIgnoreCase(u.getScheme())
          || host == null
          || u.getUserInfo() != null
          || (u.getPort() != -1 && u.getPort() != 443)
          || u.getFragment() != null) return false;
      if (!host.matches("(?i)([a-z0-9-]+\\.)+[a-z]{2,63}")
          || host.matches("(?i).*\\.(local|internal|lan|localhost|home|test|invalid)"))
        return false;
      return u.getPath().matches("(?i).+\\.(mp4|webm|m3u8|mpd|m4v)");
    } catch (IllegalArgumentException bad) {
      return false;
    }
  }

  static boolean watch(String url) {
    return url != null
        && url.matches(
            "https://shuttletv\\.pk/watch/[1-9][0-9]{0,9}(?:\\?s=(?:0|[1-9][0-9]{0,3})&e=[1-9][0-9]{0,3})?");
  }

  static boolean stable(String url) {
    return directMedia(url) && !url.contains("?") && url.matches("(?i).+\\.(mp4|m3u8)");
  }
}