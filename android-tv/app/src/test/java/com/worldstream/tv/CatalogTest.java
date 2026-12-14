package com.worldstream.tv;

import static com.worldstream.tv.Catalog.*;
import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;

public class CatalogTest {
  private String entry(String name, String url) {
    return "#EXTINF:-1 group-title=\"Sports\"," + name + "\r\n" + url + "\r\n";
  }

  private final String url = "https://example.org/test.m3u8";

  private List<Item> sample() {
    return directory(entry("Canal Águila (1080p)", url) + entry("News (2160p)", url + "?2"), "DO");
  }

  @Test
  public void rejectsLowAndUnknownVideo() {
    assertFalse(full(1280, 720));
    assertFalse(full(-1, -1));
    assertFalse(full(1920, 800));
    assertFalse(full(1440, 1080));
    assertTrue(full(1920, 1080));
    assertTrue(full(3840, 2160));
  }

  @Test
  public void onlyExplicitHd() {
    for (String bad : new String[] {"(720p)", "(1080i)", "FHD", "1080p", "(480p)", ""})
      assertTrue(directory(entry("Station " + bad, url), "US").isEmpty());
    assertEquals(2, sample().size());
  }

  @Test
  public void removesDuplicatesAndInsecureUrls() {
    String body = entry("TV (1080p)", url);
    assertEquals(
        1, directory(body + body + entry("Low (1080p)", "http://example.org/stream"), "US").size());
    assertFalse(safe("https://user:pass@example.org/feed"));
    assertFalse(safe("file:///tmp/show"));
  }

  @Test
  public void commentsAndCommas() {
    String body = entry("Canal, Uno (1080p) [Geo-blocked]", "#comment\n" + url);
    assertEquals("Canal, Uno [Geo-blocked]", directory(body, "DO").get(0).name);
  }

  @Test
  public void accentSearch() {
    assertEquals(1, select(sample(), 8, " AGUILA ", Collections.emptyList()).size());
  }

  @Test
  public void favoritesAndHistory() {
    List<Item> a = sample();
    assertEquals(1, select(a, 6, "", Collections.singleton(a.get(0).key)).size());
    assertSame(a.get(1), select(a, 7, "", Arrays.asList(a.get(1).key, a.get(0).key)).get(0));
  }

  @Test
  public void countryAndSport() {
    assertEquals(0, select(sample(), 1, "", Collections.emptyList()).size());
    assertEquals(2, select(sample(), 2, "", Collections.emptyList()).size());
    assertEquals(2, select(sample(), 3, "", Collections.emptyList()).size());
  }

  @Test
  public void providerLinksExternal() {
    for (Item i : providers()) {
      assertTrue(i.external());
      assertTrue(safe(i.url));
    }
  }

  @Test
  public void metadataIsNotPlayable() throws Exception {
    assertTrue(
        feed("{\"items\":[{\"type\":\"movie\",\"title\":\"A\",\"playable\":false,\"playback_url\":null}]}")
            .isEmpty());
  }

  @Test
  public void liveEventsNeedSportAndLeague() throws Exception {
    String row =
        "{\"title\":\"Final\",\"playable\":true,\"type\":\"event\",\"playback_url\":\""
            + url
            + "\"";
    List<Item> a =
        feed("{\"items\":[" + row + "}," + row + ",\"sport\":\"Baseball\",\"league\":\"LIDOM\"}]}");
    assertEquals(1, a.size());
    assertTrue(a.get(0).live());
    assertEquals(1, select(a, 8, "lidom", Collections.emptyList()).size());
  }
}
