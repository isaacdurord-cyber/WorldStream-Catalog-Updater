package com.worldstream.tv;

import java.net.URI;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;
import org.json.*;

final class Catalog {
  private static final Pattern RESOLUTION =
      Pattern.compile("\\([0-9]{3,4}[pi]\\)", Pattern.CASE_INSENSITIVE);
  private static final Pattern TVG_ID = Pattern.compile("tvg-id=\"([^\"]*)\"");
  private static final Pattern COUNTRY = Pattern.compile("tvg-country=\"([^\"]*)\"");
  private static final Pattern ID_COUNTRY =
      Pattern.compile("\\.([a-z]{2})(?:@[^ ]*)?$", Pattern.CASE_INSENSITIVE);
  private static final Set<String> COUNTRIES =
      new HashSet<>(Arrays.asList(Locale.getISOCountries()));
  private static final Pattern GROUP = Pattern.compile("group-title=\"([^\"]*)\"");
  private static final Pattern LOGO = Pattern.compile("tvg-logo=\"([^\"]*)\"");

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
    final String kind, name, group, url, icon;
    String key, search;

    String watchPage = "";
    String country = "";
    final ArrayList<String> backups = new ArrayList<>();

    Item(String k, String n, String g, String u, String i) {
      kind = k;
      if (k.equals("US") || k.equals("DO")) country = k;
      name = n;
      group = g;
      url = u;
      icon = safe(i) ? i : "";
      key = k + "|" + n + "|" + g;
      search = norm(n + " " + g + " " + k);
    }

    boolean live() {
      return kind.equals("US") || kind.equals("DO") || kind.equals("World") || kind.equals("Event") || kind.equals("Live");
    }

    boolean directoryChannel() {
      return kind.equals("US") || kind.equals("DO") || kind.equals("World");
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
      return directoryChannel() ? countryName(country) : external() ? "Provider" : kind;
    }
  }

  static String attr(Pattern p, String s) {
    Matcher m = p.matcher(s);
    return m.find() ? m.group(1) : "";
  }

  static String countryName(String code) {
    if (code.isEmpty()) return "Unknown country";
    if (code.equals("US")) return "USA";
    return new Locale("", code).getDisplayCountry(Locale.ENGLISH);
  }

  static String countryCode(String meta) {
    String explicit = attr(COUNTRY, meta).trim().toUpperCase(Locale.ROOT);
    if (explicit.equals("UK")) explicit = "GB";
    if (COUNTRIES.contains(explicit)) return explicit;
    Matcher m = ID_COUNTRY.matcher(attr(TVG_ID, meta));
    if (m.find()) {
      String code = m.group(1).toUpperCase(Locale.ROOT);
      if (code.equals("UK")) code = "GB";
      if (COUNTRIES.contains(code)) return code;
    }
    return "";
  }

  // The title starts at the first comma outside quoted M3U attributes.
  static int titleStart(String meta) {
    boolean quoted = false;
    for (int i = 0; i < meta.length(); i++) {
      char c = meta.charAt(i);
      if (c == '"') quoted = !quoted;
      else if (c == ',' && !quoted) return i + 1;
    }
    return -1;
  }

  static List<Item> directory(String body, String code) {
    Map<String, Item> map = new LinkedHashMap<>();
    String meta = "";
    for (String line : body.split("\\n")) {
      line = line.trim();
      if (line.startsWith("#EXTINF:")) {
        meta = line;
        continue;
      }
      if (line.isEmpty() || line.startsWith("#")) continue;
      String desc = meta;
      meta = "";
      int idx = titleStart(desc);
      if (idx < 0 || !safe(line)) continue;
      String name = RESOLUTION.matcher(desc.substring(idx).trim())
          .replaceFirst("").replaceAll(" +", " ").trim();
      String group = attr(GROUP, desc);
      if (name.isEmpty()) continue;
      String country = code.equals("World") ? countryCode(desc) : code;
      // Keep the US/DO key format used by version 2.2.5 favorites and history.
      String kind = country.equals("US") || country.equals("DO") ? country : code;
      Item it = new Item(kind, name, group.isEmpty() ? "General" : group, line, attr(LOGO, desc));
      it.country = country;
      if (kind.equals("World")) it.key += "|" + country;
      it.search = norm(it.name + " " + it.group + " " + it.kind + " " + countryName(country));
      String key = it.key;
      Item prior = map.get(key);
      if (prior == null) map.put(key, it);
      else if (!prior.url.equals(line) && !prior.backups.contains(line)
          && prior.backups.size() < 8) prior.backups.add(line);
    }
    return new ArrayList<>(map.values());
  }

  static boolean categoryMatches(Item item, String category) {
    if (category.isEmpty()) return true;
    for (String group : item.group.split(";"))
      if (group.trim().equalsIgnoreCase(category)) return true;
    return false;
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
            case 1 -> i.directoryChannel();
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
