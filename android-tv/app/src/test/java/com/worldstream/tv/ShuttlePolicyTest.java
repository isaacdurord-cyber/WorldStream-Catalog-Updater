package com.worldstream.tv;

import static org.junit.Assert.*;

import org.junit.Test;

public class ShuttlePolicyTest {
  @Test
  public void sitePages() {
    assertTrue(ShuttlePolicy.allowed(ShuttlePolicy.HOME));
    assertTrue(ShuttlePolicy.allowed("https://WWW.shuttletv.pk:443/watch?q=one%20two#movies"));
  }

  @Test
  public void blockEscapes() {
    for (String url :
        new String[] {
          "http://shuttletv.pk",
          "intent://shuttletv.pk",
          "https://shuttletv.pk.evil.example/",
          "https://shuttletv.pk@evil.example",
          "https://fake@shuttletv.pk",
          "https://shuttletv.pk:8080",
          "https://shuttletv.pk\\@evil.example/",
          "file:///foo",
          "javascript:alert(1)",
          "data:text/html,abc",
          "//shuttletv.pk",
          "https://ads.example",
          "https://shuttletv%2epk",
          "",
          null
        }) assertFalse(url, ShuttlePolicy.allowed(url));
  }

  @Test
  public void safeHistory() {
    String[] h = {
      "about:blank", ShuttlePolicy.HOME, "https://outside.example/", "https://shuttletv.pk/search"
    };
    assertEquals(0, ShuttlePolicy.backSteps(h, 1));
    assertEquals(2, ShuttlePolicy.backSteps(h, 3));
    assertEquals(0, ShuttlePolicy.backSteps(new String[0], -1));
  }

  @Test
  public void heldMotionIsBounded() {
    assertEquals(0f, ShuttlePolicy.distance(100, 16), 0f);
    assertTrue(ShuttlePolicy.distance(200, 16) < ShuttlePolicy.distance(700, 16));
    assertEquals(ShuttlePolicy.distance(800, 40), ShuttlePolicy.distance(800, 700), .001f);
    assertEquals(0f, ShuttlePolicy.distance(800, 0), 0f);
  }

  @Test
  public void fastRemoteWorksWithoutKeyRepeats() {
    float pos = ShuttlePolicy.TAP;
    for (int t = 16; t <= 1000; t += 16) pos += ShuttlePolicy.distance(t, 16);
    assertTrue(pos > 540 && pos < 800);
  }

  @Test
  public void skipTrackersOnly() {
    assertTrue(ShuttlePolicy.unnecessary("ads.doubleclick.net"));
    assertTrue(ShuttlePolicy.unnecessary("www.google-analytics.com"));
    for (String h :
        new String[] {
          null,
          "shuttletv.pk",
          "video.example.com",
          "media-doubleclick.net",
          "doubleclick.net.cdn.example",
          "challenges.cloudflare.com"
        }) assertFalse(ShuttlePolicy.unnecessary(h));
  }

  @Test
  public void onlyPublicHttpsVideo() {
    assertTrue(ShuttlePolicy.directMedia("https://cdn.example.org/movie.MP4"));
    assertTrue(ShuttlePolicy.directMedia("https://cdn.example.org/movie.m3u8?v=1"));
    for (String bad :
        new String[] {
          null,
          "",
          "blob:https://shuttletv.pk/id",
          "https://127.0.0.1/a.mp4",
          "https://foo.local/a.mp4",
          "file:///a.mp4",
          "http://cdn.example.org/a.mp4",
          "https://user@host.example.org/a.mp4",
          "https://host.example.org/a.html"
        }) assertFalse(bad, ShuttlePolicy.directMedia(bad));
  }

  @Test
  public void supportedAudioOnly() {
    assertArrayEquals(
        new String[] {"audio/eac3-joc", "audio/eac3", "audio/ac3"}, TvAudio.preferences(7));
    assertEquals(0, TvAudio.preferences(0).length);
    assertArrayEquals(new String[] {"audio/ac3"}, TvAudio.preferences(1));
  }

  @Test
  public void watchLinksHaveExactOriginAndPath() {
    assertTrue(ShuttlePolicy.watch("https://shuttletv.pk/watch/2691?s=1&e=1"));
    assertTrue(ShuttlePolicy.watch("https://shuttletv.pk/watch/1"));
    for (String u :
        new String[] {
          null,
          "",
          "http://shuttletv.pk/watch/5",
          "https://shuttletv.pk.evil.org/watch/1",
          "https://shuttletv.pk/watch/1?foo=2",
          "https://shuttletv.pk/watch/1?s=1",
          "https://shuttletv.pk/watch/1?s=1&e=0",
          "https://shuttletv.pk/watch/1?e=2&s=1",
          "https://shuttletv.pk/watch/1#x"
        }) assertFalse(u, ShuttlePolicy.watch(u));
  }

  @Test
  public void webOnlyEntriesNeverGoToMedia3() throws Exception {
    org.json.JSONObject r =
        new org.json.JSONObject()
            .put("title", "Pilot")
            .put("type", "episode")
            .put("watch_page", "https://shuttletv.pk/watch/2691?s=1&e=1")
            .put("playable", false);
    org.json.JSONObject body =
        new org.json.JSONObject().put("items", new org.json.JSONArray().put(r));
    Catalog.Item i = Catalog.feed(body.toString()).get(0);
    assertEquals("", i.url);
    assertEquals("Show", i.kind);
    assertTrue(ShuttlePolicy.watch(i.watchPage));
    r.put("type", "movie");
    assertTrue(Catalog.feed(body.toString()).isEmpty());
    r.put("type", "episode").put("watch_page", "https://external.example/watch/12");
    assertTrue(Catalog.feed(body.toString()).isEmpty());
  }

  @Test
  public void stableDirectSourcesGetSafeBackups() throws Exception {
    org.json.JSONObject row =
        new org.json.JSONObject()
            .put("title", "Sample")
            .put("type", "movie")
            .put("watch_page", "https://shuttletv.pk/watch/12")
            .put("playable", true)
            .put("playback_url", "https://cdn.example.org/video.m3u8")
            .put(
                "backups",
                new org.json.JSONArray()
                    .put("https://cdn.example.org/other.mp4")
                    .put("file:///video.mp4")
                    .put("https://cdn.example.org/temp.mp4?token=123"));
    Catalog.Item i =
        Catalog.feed(
                new org.json.JSONObject()
                    .put("items", new org.json.JSONArray().put(row))
                    .toString())
            .get(0);
    assertEquals("Movie", i.kind);
    assertEquals("https://cdn.example.org/video.m3u8", i.url);
    assertEquals(1, i.backups.size());
  }
}