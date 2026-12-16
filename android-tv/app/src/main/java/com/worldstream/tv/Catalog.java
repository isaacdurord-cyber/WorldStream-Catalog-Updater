package com.worldstream.tv;

import java.net.URI;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;
import org.json.*;

final class Catalog {
  private static final Pattern HD =
      Pattern.compile("\\((1080|1440|2160|4320)p\\)", Pattern.CASE_INSENSITIVE);
  private static final Pattern GROUP = Pattern.compile("group-title=\"([^\"]*)\"");
  private static final Pattern LOGO = Pattern.compile("tvg-logo=\"([^\"]*)\"");

  static boolean full(int w, int h) {
    return w >= 1920 && h >= 1080;
  }

  static String norm(String s) {
    return Normalizer.normalize(s, Normalizer.Form.NFD)
        .replaceAll("\\p{M}+", "")
        .toLowerCase(Locale.ROOT)
        .trim();
  }

  static boolean safe(String s) {
    try {
      URI u = new URI(s);
      return "https".equalsIgnoreCase(u.getScheme())
          && u.getHost() != null
          && u.getUserInfo() == null;
    } catch (Exception e) {
      return false;
    }
  }

  static class Item {
    final String kind, name, group, url, icon, key, search;

    String watchPage = "";
    final ArrayList<String> backups = new ArrayList<>();

    Item(String k, String n, String g, String u, String i) {
      kind = k;
      name = n;
      group = g;
      url = u;
      icon = safe(i) ? i : "";
      key = k + "|" + n + "|" + g;
      search = norm(n + " " + g + " " + k);
    }

    boolean live() {
      return kind.equals("US") || kind.equals("DO") || kind.equals("Event") || kind.equals("Live");
    }

    boolean external() {
      return kind.startsWith("Open");
    }

    boolean sports() {
      return kind.equals("Event")
          || kind.equals("Open sport")
          || group.toLowerCase(Locale.ROOT).contains("sports");
    }

    String label() {
      return kind.equals("US")
          ? "USA"
          : kind.equals("DO") ? "Dominican Republic" : external() ? "Provider" : kind;
    }
  }

  static String attr(Pattern p, String s) {
    Matcher m = p.matcher(s);
    return m.find() ? m.group(1) : "";
  }

  static List<Item> directory(String body, String code) {
    Map<String, Item> map = new LinkedHashMap<>();
    String meta = "";
    for (String line : body.split("\n")) {
      line = line.trim();
      if (line.startsWith("#EXTINF:")) {
        meta = line;
        continue;
      }
      if (line.isEmpty() || line.startsWith("#")) continue;
      String desc = meta;
      meta = "";
      int idx = desc.indexOf("\",");
      if (idx < 0) idx = desc.indexOf(',') - 1;
      if (idx < 0 || !safe(line)) continue;
      String title = desc.substring(idx + 2).trim();
      if (!HD.matcher(title).find()) continue;
      String name = HD.matcher(title).replaceFirst("").replaceAll(" +", " ").trim();
      String group = attr(GROUP, desc);
      if (name.isEmpty()) continue;
      Item it = new Item(code, name, group.isEmpty() ? "General" : group, line, attr(LOGO, desc));
      if (!map.containsKey(it.key)) map.put(it.key, it);
    }
    return new ArrayList<>(map.values());
  }

  static List<Item> providers() {
    return new ArrayList<>(
        Arrays.asList(
            new Item(
                "Open sport",
                "MLB.TV",
                "Baseball  ·  MLB  ·  Games",
                "https://www.mlb.com/live-stream-games",
                ""),
            new Item(
                "Open sport",
                "NBA",
                "Basketball  ·  NBA  ·  Games",
                "https://www.nba.com/watch",
                ""),
            new Item(
                "Open sport",
                "NFL+",
                "Football  ·  NFL  ·  Games",
                "https://www.nfl.com/plus/",
                ""),
            new Item("Open movie", "Tubi", "Movies", "https://tubitv.com/movies", ""),
            new Item("Open movie", "Plex", "Movies", "https://www.plex.tv/watch-free/", ""),
            new Item("Open show", "Tubi", "TV shows", "https://tubitv.com/tv-shows", "")));
  }

  static List<Item> feed(String body) throws JSONException {
    JSONArray rows = new JSONObject(body).getJSONArray("items");
    List<Item> out = new ArrayList<>();
    for (int i = 0; i < rows.length() && out.size() < 2000; i++) {
      JSONObject o = rows.optJSONObject(i);
      if (o == null) continue;
      String page = o.optString("watch_page", ""),
          type = o.optString("type"),
          name = o.optString("title", "").trim();
      if (name.isEmpty()) continue;
      if (!page.isEmpty()) {
        if (!ShuttlePolicy.watch(page) || !(page.contains("?") ? "episode" : "movie").equals(type))
          continue;
        String direct = o.optBoolean("playable", false) ? o.optString("playback_url", "") : "";
        if (!ShuttlePolicy.stable(direct)) direct = "";
        Item item =
            new Item(type.equals("episode") ? "Show" : "Movie", name, "ShuttleTV", direct, "");
        item.watchPage = page;
        JSONArray backups = o.optJSONArray("backups");
        if (!direct.isEmpty() && backups != null)
          for (int b = 0; b < Math.min(4, backups.length()); b++) {
            String url = backups.optString(b, "");
            if (ShuttlePolicy.stable(url) && !direct.equals(url) && !item.backups.contains(url))
              item.backups.add(url);
          }
        out.add(item);
        continue;
      }
      String url = o.optString("playback_url", "");
      if (!o.optBoolean("playable", false) || !safe(url)) continue;
      String group = o.optString("genre", ""), k;
      switch (type) {
        case "event":
          String sport = o.optString("sport", "").trim(), league = o.optString("league", "").trim();
          if (sport.isEmpty() || league.isEmpty()) continue;
          group = sport + "  ·  " + league + "  ·  " + o.optString("time", "Live");
          k = "Event";
          break;
        case "channel":
          k = "Live";
          break;
        case "movie":
          k = "Movie";
          break;
        case "series":
        case "episode":
          k = "Show";
          break;
        default:
          continue;
      }
      out.add(new Item(k, name, group, url, o.optString("poster", "")));
    }
    return out;
  }

  static List<Item> select(List<Item> items, int tab, String query, Collection<String> saved) {
    List<Item> result = new ArrayList<>();
    String q = norm(query);
    for (Item i : items) {
      boolean keep =
          switch (tab) {
            case 1 -> i.kind.equals("US");
            case 2 -> i.kind.equals("DO");
            case 3 -> i.sports();
            case 4 -> i.kind.equals("Movie") || i.kind.equals("Open movie");
            case 5 -> i.kind.equals("Show") || i.kind.equals("Open show");
            case 6, 7 -> saved.contains(i.key);
            case 8 -> q.isEmpty() || i.search.contains(q);
            case 9 -> i.kind.equals("Live");
            default -> false;
          };
      if (keep) result.add(i);
    }
    if (tab == 7) {
      List<String> order = new ArrayList<>(saved);
      Collections.sort(
          result, (a, b) -> Integer.compare(order.indexOf(a.key), order.indexOf(b.key)));
    }
    return result;
  }
}