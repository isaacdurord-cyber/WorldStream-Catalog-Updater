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
  public void acceptsAnyResolutionAndUnlabeledEntries() {
    for (String label : new String[] {"(240p)", "(360p)", "(480p)", "(720p)", "(1080i)", "(1080p)", "(2160p)", ""}) {
      List<Item> rows = directory(entry("Station " + label, url), "World");
      assertEquals(1, rows.size());
      assertEquals("Station", rows.get(0).name);
    }
    assertEquals(2, sample().size());
  }

  @Test
  public void worldwideCountryGroupingAndLegacyFavorites() {
    String body = "#EXTINF:-1 tvg-id=\"News.us@SD\" group-title=\"News;General\",News (480p)\n" + url + "\n"
        + "#EXTINF:-1 tvg-id=\"News.do\" group-title=\"News;General\",News (1080p)\n" + url + "?do\n"
        + "#EXTINF:-1 tvg-id=\"News.jp\" group-title=\"News;General\",News (720p)\n" + url + "?jp\n"
        + "#EXTINF:-1 tvg-id=\"News.fr\" group-title=\"News;General\",News\n" + url + "?fr\n"
        + entry("Unknown", url + "?unknown");
    List<Item> rows = directory(body, "World");
    assertEquals(5, rows.size());
    assertEquals("US|News|News;General", rows.get(0).key);
    assertEquals("DO|News|News;General", rows.get(1).key);
    assertEquals("JP", rows.get(2).country);
    assertEquals("FR", rows.get(3).country);
    assertNotEquals(rows.get(2).key, rows.get(3).key);
    assertEquals("", rows.get(4).country);
    assertTrue(categoryMatches(rows.get(0), "General"));
    assertFalse(categoryMatches(rows.get(0), "Sports"));
    assertEquals(5, select(rows, 1, "", Collections.emptyList()).size());
    assertEquals(1, select(rows, 2, "", Collections.emptyList()).size());
    assertEquals(1, select(rows, 6, "", Collections.singleton("US|News|News;General")).size());
    assertEquals(1, select(rows, 8, "Japan", Collections.emptyList()).size());
  }

  @Test
  public void alternateResolutionsKeepBackupUrls() {
    List<Item> rows = directory(entry("News (720p)", url) + entry("News (480p)", url + "?sd"), "World");
    assertEquals(1, rows.size());
    assertEquals(Collections.singletonList(url + "?sd"), rows.get(0).backups);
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
    assertEquals(2, select(sample(), 1, "", Collections.emptyList()).size());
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
