package com.worldstream.tv;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import androidx.core.content.FileProvider;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;

public final class MainActivity extends Activity {
  static final int INK = 0xff070c18, MINT = 0xff62f1d2, TEXT = 0xfff4f7ff, SUB = 0xffabbcd2;
  static final String[] TITLES = {
    "Home",
    "Worldwide channels",
    "Dominican Republic",
    "Sports",
    "Movies",
    "TV shows",
    "My list",
    "Recently watched",
    "Search",
    "My channels",
    "Settings"
  };
  final Map<String, List<Catalog.Item>> sources = new LinkedHashMap<>();
  final Map<String, String> state = new HashMap<>();
  final List<Catalog.Item> all = new ArrayList<>();
  final List<Catalog.Item> visible = new ArrayList<>();
  final List<View> nav = new ArrayList<>();
  Library library;
  SharedPreferences prefs;
  LinearLayout body;
  TextView status;
  GridView grid;
  EditText search;
  FrameLayout stage;
  Cards cards;
  boolean checking, resumed;
  int page, generation;
  File pending;
  String query = "";
  String countryFilter = "*", categoryFilter = "";

  boolean isPreview() {
    return getPackageName().endsWith(".preview");
  }

  @Override
  public void onCreate(Bundle b) {
    super.onCreate(b);
    prefs = getSharedPreferences("ws", MODE_PRIVATE);
    library = new Library(this);
    if (b != null) {
      query = b.getString("query", "");
      countryFilter = b.getString("countryFilter", "*");
      categoryFilter = b.getString("categoryFilter", "");
      page = b.getInt("page");
    }
    show(page);
    refresh(false);
  }

  @Override
  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    b.putInt("page", page);
    b.putString("query", query);
    b.putString("countryFilter", countryFilter);
    b.putString("categoryFilter", categoryFilter);
  }

  int dp(int v) {
    return Math.round(getResources().getDisplayMetrics().density * v);
  }

  LinearLayout row(boolean vertical) {
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
    l.setGravity(vertical ? Gravity.START : Gravity.CENTER_VERTICAL);
    return l;
  }

  TextView text(String s, int size, int color, boolean bold) {
    TextView t = new TextView(this);
    t.setText(s);
    t.setTextSize(size);
    t.setTextColor(color);
    t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
    t.setMaxLines(1);
    t.setEllipsize(TextUtils.TruncateAt.END);
    t.setGravity(Gravity.CENTER_VERTICAL);
    return t;
  }

  GradientDrawable shape(int a, int b, int border) {
    GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] {a, b});
    d.setCornerRadius(dp(8));
    d.setStroke(dp(2), border);
    return d;
  }

  LinearLayout.LayoutParams span(int height) {
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(height), 1);
    p.setMargins(dp(4), dp(4), dp(4), dp(4));
    return p;
  }

  TextView action(String label, Runnable fn, boolean selected) {
    TextView t = text(label, 14, TEXT, true);
    t.setFocusable(true);
    t.setClickable(true);
    t.setGravity(Gravity.CENTER);
    t.setPadding(dp(12), 0, dp(12), 0);
    t.setOnClickListener(v -> fn.run());
    View.OnFocusChangeListener style =
        (v, f) -> {
          int bg = f ? MINT : selected ? 0xff20314a : 0x00000000;
          t.setBackground(shape(bg, bg, 0));
          t.setTextColor(f ? INK : selected ? MINT : TEXT);
        };
    t.setOnFocusChangeListener(style);
    style.onFocusChange(t, false);
    return t;
  }

  void show(int tab) {
    if (search != null)
      ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
          .hideSoftInputFromWindow(search.getWindowToken(), 0);
    page = tab;
    status = null;
    cards = null;
    grid = null;
    search = null;
    nav.clear();
    stage = new FrameLayout(this);
    stage.setBackgroundColor(INK);
    if (tab == 0) {
      ImageView hero = new ImageView(this);
      hero.setImageResource(R.drawable.hero);
      hero.setScaleType(ImageView.ScaleType.CENTER_CROP);
      stage.addView(hero, new FrameLayout.LayoutParams(-1, dp(372)));
      View shade = new View(this);
      shade.setBackground(
          new GradientDrawable(
              GradientDrawable.Orientation.TOP_BOTTOM,
              new int[] {0xb4070c18, 0x05070c18, 0x08070c18, INK}));
      stage.addView(shade, new FrameLayout.LayoutParams(-1, dp(375)));
    }
    body = row(true);
    body.setPadding(dp(36), dp(16), dp(36), dp(22));
    stage.addView(body, new FrameLayout.LayoutParams(-1, -1));
    LinearLayout top = row(false);
    TextView logo = text("▶  WORLDSTREAM", 16, MINT, true);
    logo.setLetterSpacing(.055f);
    top.addView(logo, new LinearLayout.LayoutParams(0, -1, 1));
    int[] links = {0, 1, 3, 4, 5, 6, 8, 10};
    for (int n : links) {
      boolean active = n == tab || (n == 1 && (tab == 2 || tab == 9)) || (n == 6 && tab == 7);
      TextView t = action(n == 1 ? "Live TV" : TITLES[n], () -> show(n), active);
      top.addView(t, -2, dp(36));
      nav.add(t);
    }
    body.addView(top, -1, dp(48));
    setContentView(stage);
    if (tab == 0) home();
    else if (tab == 10) settings();
    else browse();
  }

  void home() {
    body.addView(new Space(this), new LinearLayout.LayoutParams(-1, 0, 1));
    TextView tag = text("THE SPORTS DESK", 12, MINT, true);
    tag.setLetterSpacing(.22f);
    body.addView(tag, -1, dp(24));
    TextView title = text("Game night", 51, TEXT, true);
    title.setTypeface(Typeface.DEFAULT_BOLD);
    title.setLetterSpacing(-.045f);
    body.addView(title, -1, dp(68));
    body.addView(
        text("Explore live channels and official league schedules.", 16, TEXT, false), -1, dp(28));
    LinearLayout ctas = row(false);
    TextView first = action("▶   Explore sports", () -> show(3), true);
    ctas.addView(first, dp(166), dp(41));
    ctas.addView(new Space(this), dp(12), 1);
    ctas.addView(action("Browse live TV", () -> show(1), true), dp(154), dp(41));
    body.addView(ctas, -1, dp(68));
    first.requestFocus();
    body.addView(new Space(this), new LinearLayout.LayoutParams(-1, 0, 1));
    body.addView(text("Quick access", 20, TEXT, true), -1, dp(39));
    LinearLayout rail = row(false);
    int[] targets = {1, 2, 6, 7, 8};
    String[] small = {"LIVE   /   WORLD", "LIVE   /   DO", "LIBRARY", "HISTORY", "DISCOVER"};
    String[] big = {"Worldwide TV", "Dominican Rep.", "My list", "Watch again", "Search"};
    int[] colors = {0xff254678, 0xff125054, 0xff413264, 0xff583448, 0xff243951};
    for (int i = 0; i < targets.length; i++) {
      int k = i;
      LinearLayout tile = row(true);
      tile.setFocusable(true);
      tile.setClickable(true);
      tile.setGravity(Gravity.CENTER_VERTICAL);
      tile.setPadding(dp(14), 0, dp(8), 0);
      tile.addView(text(small[i], 11, MINT, true), -1, dp(24));
      tile.addView(text(big[i], 17, TEXT, true), -1, dp(29));
      tile.setOnClickListener(v -> show(targets[k]));
      tile.setBackground(shape(colors[k], 0xff111c32, 0));
      tile.setOnFocusChangeListener(
          (v, f) -> {
            v.setBackground(shape(colors[k], 0xff111c32, f ? MINT : 0));
            v.animate().scaleX(f ? 1.035f : 1).scaleY(f ? 1.035f : 1).setDuration(100).start();
          });
      rail.addView(tile, span(95));
    }
    body.addView(rail, -1, dp(106));
    status = text("", 12, SUB, false);
    body.addView(status, -1, dp(30));
    update();
  }

  void settings() {
    body.addView(text("Settings", 30, TEXT, true), -1, dp(64));
    body.addView(
        text(
            "WorldStream "
                + versionName()
                + "  •  Build "
                + installedVersion()
                + (isPreview() ? "  •  Preview" : "")
                + "     /     Adaptive video quality",
            15,
            SUB,
            false),
        -1,
        dp(34));
    ScrollView s = new ScrollView(this);
    LinearLayout list = row(true);
    s.addView(list);
    body.addView(s, new LinearLayout.LayoutParams(-1, 0, 1));
    String[] labels = {
      "Refresh directories",
      "Open an authorized HTTPS stream",
      "Configure provider catalog",
      "Check for updates",
      "Clear watch history"
    };
    Runnable[] acts = {
      () -> {
        refresh(true);
        toast("Refreshing channels…");
      },
      () -> address(false),
      () -> address(true),
      () -> check(true),
      this::clearHistory
    };
    for (int n = 0; n < labels.length; n++) {
      TextView t = action(labels[n], acts[n], true);
      LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(385), dp(43));
      p.topMargin = dp(8);
      list.addView(t, p);
      if (n == 0) t.requestFocus();
    }
    status = text("", 13, SUB, false);
    list.addView(status, -1, dp(36));
    update();
  }

  void clearHistory() {
    new AlertDialog.Builder(this)
        .setTitle("Clear history and resume points?")
        .setPositiveButton(
            "Clear",
            (d, w) -> {
              SharedPreferences.Editor e = prefs.edit().remove("history");
              for (String k : prefs.getAll().keySet()) if (k.startsWith("seek:")) e.remove(k);
              e.apply();
              toast("History cleared");
            })
        .setNegativeButton("Cancel", null)
        .show();
  }

  void address(boolean feed) {
    EditText field = new EditText(this);
    field.setSingleLine();
    field.setHint("https://…");
    field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
    if (feed) field.setText(prefs.getString("feed", ""));
    new AlertDialog.Builder(this)
        .setTitle(feed ? "Authorized JSON catalog" : "Authorized stream")
        .setMessage(
            feed
                ? "Use an HTTPS URL without passwords. Leave blank to disconnect."
                : "Use a direct HTTPS media link you have permission to watch.")
        .setView(field)
        .setNegativeButton("Cancel", null)
        .setPositiveButton(
            feed ? "Save" : "Play",
            (d, w) -> {
              String u = field.getText().toString().trim();
              if (!Catalog.safe(u) && !(feed && u.isEmpty())) {
                toast("Enter a valid HTTPS address.");
                return;
              }
              if (feed) {
                prefs.edit().putString("feed", u).apply();
                refresh(true);
              } else play(new Catalog.Item("Live", "Direct stream", "", u, ""), false);
            })
        .show();
  }

  void refresh(boolean force) {
    int g = ++generation;
    sources.clear();
    state.clear();
    sources.put("providers", Catalog.providers());
    Library.Callback callback =
        (id, list, msg) ->
            runOnUiThread(
                () -> {
                  if (g != generation || isDestroyed()) return;
                  sources.put(id, list);
                  state.put(id, msg);
                  merge();
                });
    String feed = prefs.getString("feed", "");
    for (String id : new String[] {"World", "feed"}) {
      boolean custom = id.equals("feed");
      if (custom && feed.isEmpty()) continue;
      state.put(id, "Loading…");
      sources.put(id, new ArrayList<>());
      library.load(
          id,
          custom
              ? feed
              : "https://iptv-org.github.io/iptv/index.m3u",
          force,
          callback);
    }
    merge();
  }

  void merge() {
    all.clear();
    for (List<Catalog.Item> block : sources.values()) all.addAll(block);
    update();
  }

  String info(String id) {
    String s = state.get(id);
    return (s == null || s.isEmpty())
        ? String.valueOf(sources.containsKey(id) ? sources.get(id).size() : 0)
        : s;
  }

  void browse() {
    LinearLayout header = row(false);
    header.addView(text(TITLES[page], 26, TEXT, true), new LinearLayout.LayoutParams(0, -1, 1));
    TextView shuttle = null;
    if (page == 4) {
      shuttle =
          action(
              "Watch on ShuttleTV",
              () -> startActivity(new Intent(this, ShuttleActivity.class)),
              true);
      header.addView(shuttle, -2, dp(40));
    } else if (page == 1 || page == 2 || page == 9) {
      header.addView(action("Worldwide", () -> show(1), page == 1), -2, dp(36));
      header.addView(action("Dominican Rep.", () -> show(2), page == 2), -2, dp(36));
      header.addView(action("My channels", () -> show(9), page == 9), -2, dp(36));
    } else if (page == 6 || page == 7) {
      header.addView(action("Saved", () -> show(6), page == 6), -2, dp(36));
      header.addView(action("History", () -> show(7), page == 7), -2, dp(36));
    }
    body.addView(header, -1, dp(60));
    if (page == 1) {
      LinearLayout filters = row(false);
      filters.addView(action(countryFilter.equals("*") ? "All countries" : Catalog.countryName(countryFilter),
          () -> pickFilter(true), !countryFilter.equals("*")), -2, dp(36));
      filters.addView(action(categoryFilter.isEmpty() ? "All categories" : categoryFilter,
          () -> pickFilter(false), !categoryFilter.isEmpty()), -2, dp(36));
      if (!countryFilter.equals("*") || !categoryFilter.isEmpty())
        filters.addView(action("Reset filters", () -> {
          countryFilter = "*";
          categoryFilter = "";
          show(1);
        }, false), -2, dp(36));
      body.addView(filters, -1, dp(42));
    }
    if (page == 8) {
      search = new EditText(this);
      search.setSingleLine();
      search.setHint("Find a channel, sport, league, event or title");
      search.setText(query);
      search.setSelection(query.length());
      search.setTextSize(17);
      search.setTextColor(TEXT);
      search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
      search.addTextChangedListener(
          new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            public void onTextChanged(CharSequence s, int a, int b, int c) {
              query = s.toString();
              update();
              grid.setSelection(0);
            }

            public void afterTextChanged(Editable e) {}
          });
      search.setOnEditorActionListener(
          (v, id, e) -> {
            ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(v.getWindowToken(), 0);
            grid.requestFocus();
            return true;
          });
      body.addView(search, -1, dp(48));
    }
    status = text("", 13, SUB, false);
    body.addView(status, -1, dp(34));
    grid = new GridView(this);
    grid.setNumColumns(4);
    grid.setVerticalSpacing(dp(10));
    grid.setHorizontalSpacing(dp(10));
    grid.setSelector(new ColorDrawable(0));
    grid.setVerticalScrollBarEnabled(false);
    cards = new Cards();
    grid.setAdapter(cards);
    grid.setOnItemClickListener((p, v, i, id) -> detail(visible.get(i)));
    grid.setOnItemLongClickListener(
        (p, v, i, id) -> {
          toggle(visible.get(i));
          return true;
        });
    body.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
    update();
    if (shuttle != null) shuttle.requestFocus();
    else if (search != null) search.requestFocus();
    else if (!visible.isEmpty()) grid.requestFocus();
    else if (!header.requestFocus()) nav.get(0).requestFocus();
  }

  void pickFilter(boolean country) {
    List<String> values = new ArrayList<>();
    if (country) {
      Set<String> codes = new HashSet<>();
      for (Catalog.Item item : all)
        if (item.directoryChannel()) codes.add(item.country);
      values.addAll(codes);
      Collections.sort(values, (a, b) -> Catalog.countryName(a).compareToIgnoreCase(Catalog.countryName(b)));
      values.add(0, "*");
    } else {
      Set<String> groups = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
      for (Catalog.Item item : all)
        if (item.directoryChannel())
          for (String group : item.group.split(";"))
            if (!group.trim().isEmpty()) groups.add(group.trim());
      values.addAll(groups);
      values.add(0, "");
    }
    String[] titles = new String[values.size()];
    for (int i = 0; i < values.size(); i++)
      titles[i] = i == 0 ? (country ? "All countries" : "All categories")
          : country ? Catalog.countryName(values.get(i)) : values.get(i);
    new AlertDialog.Builder(this)
        .setTitle(country ? "Filter by country" : "Filter by category")
        .setSingleChoiceItems(titles, values.indexOf(country ? countryFilter : categoryFilter),
            (dialog, position) -> {
              if (country) countryFilter = values.get(position);
              else categoryFilter = values.get(position);
              dialog.dismiss();
              show(1);
            })
        .setNegativeButton("Cancel", null)
        .show();
  }

  Set<String> favorites() {
    return new HashSet<>(prefs.getStringSet("saved", Collections.emptySet()));
  }

  String sportsOrder(Catalog.Item i) {
    return i.kind.equals("Event") ? "0" + i.group : i.external() ? "1" + i.group : "2" + i.name;
  }

  void update() {
    if (status == null) return;
    if (page == 0 || page == 10) {
      status.setText(
          "Worldwide channels     •     "
              + info("World")
              + (state.containsKey("feed") ? "     /     Catalog  " + info("feed") : "")
              + "     •     Adaptive playback");
      return;
    }
    if (cards == null) return;
    String prev =
        grid.getSelectedItemPosition() >= 0 && grid.getSelectedItemPosition() < visible.size()
            ? visible.get(grid.getSelectedItemPosition()).key
            : null;
    visible.clear();
    visible.addAll(
        Catalog.select(all, page, query, page == 7 ? WatchActivity.history(prefs) : favorites()));
    if (page == 1) {
      for (Iterator<Catalog.Item> it = visible.iterator(); it.hasNext();) {
        Catalog.Item item = it.next();
        if ((!countryFilter.equals("*") && !item.country.equals(countryFilter))
            || !Catalog.categoryMatches(item, categoryFilter)) it.remove();
      }
    }
    if (page == 3)
      Collections.sort(visible, (a, b) -> sportsOrder(a).compareToIgnoreCase(sportsOrder(b)));
    cards.notifyDataSetChanged();
    if (prev != null)
      for (int n = 0; n < visible.size(); n++)
        if (visible.get(n).key.equals(prev)) {
          grid.setSelection(n);
          break;
        }
    String hint = "Select for details    •    Hold OK to save";
    if (page == 1 || page == 2)
      hint = "All available resolutions    •    Hold OK to save";
    if (page >= 3 && page <= 5)
      hint = "Provider links open externally. Access and quality depend on the provider.";
    if (page == 4) hint = "ShuttleTV opens here    •    Provider cards open externally";
    if (visible.isEmpty()) {
      hint =
          switch (page) {
            case 6 -> "Hold OK on a channel or title to save it here.";
            case 7 -> "Videos you play in WorldStream will appear here.";
            case 8 -> "No matching titles. Try another search.";
            case 9 -> "Add a channel catalog in Settings.";
            default -> "No matching channels available.";
          };
    }
    if (page == 1 || page == 2) {
      String s = state.get("World");
      if (s != null && !s.isEmpty()) hint = s;
    } else if (state.containsValue("Loading…")) hint += "    •    Loading…";
    status.setText(visible.size() + "    /    " + hint);
  }

  class Cards extends BaseAdapter {
    public int getCount() {
      return visible.size();
    }

    public Object getItem(int i) {
      return visible.get(i);
    }

    public long getItemId(int i) {
      return i;
    }

    public View getView(int i, View recycled, ViewGroup parent) {
      LinearLayout cell = (LinearLayout) recycled;
      if (cell == null) {
        cell = row(true);
        cell.setLayoutParams(new AbsListView.LayoutParams(-1, dp(126)));
        cell.setPadding(dp(13), dp(10), dp(12), dp(9));
        LinearLayout top = row(false);
        top.addView(text("", 12, MINT, true), new LinearLayout.LayoutParams(0, -1, 1));
        ImageView logo = new ImageView(MainActivity.this);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        top.addView(logo, dp(52), dp(32));
        cell.addView(top, -1, dp(34));
        TextView title = text("", 17, TEXT, true);
        title.setMaxLines(2);
        cell.addView(title, -1, dp(49));
        cell.addView(text("", 12, SUB, false), -1, dp(23));
        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[] {android.R.attr.state_selected}, shape(0xff274569, 0xff1a2846, MINT));
        bg.addState(new int[] {android.R.attr.state_pressed}, shape(0xff284966, 0xff203553, MINT));
        bg.addState(new int[] {}, shape(0xff192844, 0xff101a2d, 0));
        cell.setBackground(bg);
      }
      Catalog.Item item = visible.get(i);
      LinearLayout top = (LinearLayout) cell.getChildAt(0);
      ((TextView) top.getChildAt(0))
          .setText((favorites().contains(item.key) ? "★   " : "") + item.label());
      library.icon((ImageView) top.getChildAt(1), item.icon);
      ((TextView) cell.getChildAt(1)).setText(item.name);
      ((TextView) cell.getChildAt(2)).setText(item.group);
      return cell;
    }
  }

  void toggle(Catalog.Item item) {
    Set<String> f = favorites();
    boolean added = f.add(item.key);
    if (!added) f.remove(item.key);
    prefs.edit().putStringSet("saved", f).apply();
    toast(added ? "Saved to My list" : "Removed from My list");
    update();
  }

  void detail(Catalog.Item item) {
    String msg =
        item.group
            + "\n\n"
            + (item.external()
                ? "Opens the official provider. An app, browser or subscription may be required."
                : item.live()
                    ? "Plays at an available supported resolution. Only watch sources you’re authorized to access."
                    : "Plays in WorldStream.");
    if (!item.watchPage.isEmpty())
      msg =
          item.url.isEmpty()
              ? "Opens this title in ShuttleTV. Hold OK and choose Servers to switch sources."
              : "Verified direct source • "
                  + item.backups.size()
                  + " backup(s). ShuttleTV is available if the player cannot start.";
    new AlertDialog.Builder(this)
        .setTitle(item.name)
        .setMessage(msg)
        .setPositiveButton(item.external() ? "Open provider" : "Play", (d, w) -> play(item, true))
        .setNeutralButton(
            favorites().contains(item.key) ? "Remove" : "Save", (d, w) -> toggle(item))
        .setNegativeButton("Back", null)
        .show();
  }

  void play(Catalog.Item item, boolean remember) {
    if (!item.watchPage.isEmpty() && item.url.isEmpty()) {
      startActivity(
          new Intent(this, ShuttleActivity.class)
              .putExtra("watchPage", item.watchPage)
              .putExtra("key", item.key));
      return;
    }
    if (item.external()) {
      try {
        startActivity(
            new Intent(Intent.ACTION_VIEW, Uri.parse(item.url))
                .addCategory(Intent.CATEGORY_BROWSABLE));
      } catch (Exception e) {
        new AlertDialog.Builder(this)
            .setTitle("Open with a browser or provider app")
            .setMessage(item.url)
            .setPositiveButton("Close", null)
            .show();
      }
    } else
      startActivity(
          new Intent(this, WatchActivity.class)
              .putExtra("url", item.url)
              .putExtra("watchPage", item.watchPage)
              .putStringArrayListExtra("backups", item.backups)
              .putExtra("live", item.live())
              .putExtra("key", remember ? item.key : ""));
  }

  @Override
  public void onBackPressed() {
    if (page != 0) show(0);
    else super.onBackPressed();
  }

  @Override
  protected void onResume() {
    super.onResume();
    resumed = true;
    if (!isPreview() && System.currentTimeMillis() - prefs.getLong("checked", 0) > 21600000L)
      check(false);
    update();
  }

  @Override
  protected void onPause() {
    resumed = false;
    super.onPause();
  }

  @Override
  protected void onDestroy() {
    library.close();
    super.onDestroy();
  }

  String read(String url) throws Exception {
    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
    c.setConnectTimeout(15000);
    c.setReadTimeout(20000);
    c.setRequestProperty("User-Agent", "WorldStreamTV");
    try {
      if (c.getResponseCode() == 404) return "";
      return readResponse(c);
    } finally {
      c.disconnect();
    }
  }

  String readResponse(HttpURLConnection c) throws Exception {
    try (InputStream in = c.getInputStream();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      byte[] b = new byte[8192];
      int n;
      while ((n = in.read(b)) != -1) {
        out.write(b, 0, n);
        if (out.size() > 12000000) throw new IOException("Response too large");
      }
      return out.toString("UTF-8");
    }
  }

  String versionName() {
    try {
      return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
    } catch (Exception e) {
      return "";
    }
  }

  int installedVersion() {
    try {
      return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
    } catch (Exception e) {
      return Integer.MAX_VALUE;
    }
  }

  void toast(String s) {
    Toast.makeText(this, s, Toast.LENGTH_LONG).show();
  }

  void check(boolean manual) {
    if (isPreview()) {
      if (manual) toast("Preview build. Signed updates are available in the release app.");
      return;
    }
    if (checking) return;
    checking = true;
    if (manual) toast("Checking for updates…");
    new Thread(
            () -> {
              try {
                String raw = read(Release.LATEST);
                Release next = raw.isEmpty() ? null : Release.parse(raw, installedVersion());
                runOnUiThread(
                    () -> {
                      checking = false;
                      if (isFinishing() || isDestroyed()) return;
                      if (!resumed) return;
                      prefs.edit().putLong("checked", System.currentTimeMillis()).apply();
                      if (next == null) {
                        if (manual)
                          toast(
                              "WorldStream TV "
                                  + versionName()
                                  + " (build "
                                  + installedVersion()
                                  + ") is up to date.");
                        return;
                      }
                      new AlertDialog.Builder(this)
                          .setTitle("Update available")
                          .setMessage(
                              "Installed "
                                  + versionName()
                                  + "  •  New build "
                                  + next.code
                                  + "\n"
                                  + next.notes)
                          .setPositiveButton("Download", (d, w) -> download(next))
                          .setNegativeButton("Later", null)
                          .show();
                    });
              } catch (Exception e) {
                runOnUiThread(
                    () -> {
                      checking = false;
                      if (isFinishing() || isDestroyed()) return;
                      if (manual) toast("Update check unavailable. Try again later.");
                    });
              }
            })
        .start();
  }

  void download(Release next) {
    if (checking) return;
    checking = true;
    pending = null;
    toast("Downloading update…");
    new Thread(
            () -> {
              File f = null;
              try {
                int code = next.code;
                java.security.MessageDigest digest =
                    java.security.MessageDigest.getInstance("SHA-256");
                long total = 0;
                File dir = new File(getCacheDir(), "updates");
                dir.mkdirs();
                f = new File(dir, "update.apk");
                HttpURLConnection c = (HttpURLConnection) new URL(next.url).openConnection();
                c.setRequestProperty("User-Agent", "WorldStreamTV");
                c.setConnectTimeout(15000);
                c.setReadTimeout(30000);
                try (InputStream in = c.getInputStream();
                    FileOutputStream out = new FileOutputStream(f)) {
                  byte[] b = new byte[16384];
                  int n;

                  while ((n = in.read(b)) != -1) {
                    total += n;
                    if (total > next.size) throw new IOException("APK too large");
                    digest.update(b, 0, n);
                    out.write(b, 0, n);
                  }
                } finally {
                  c.disconnect();
                }
                if (!next.matches(total, digest.digest()))
                  throw new IOException("APK download mismatch");
                PackageManager pm = getPackageManager();
                PackageInfo p =
                    pm.getPackageArchiveInfo(f.getPath(), PackageManager.GET_SIGNATURES);
                PackageInfo current =
                    pm.getPackageInfo(getPackageName(), PackageManager.GET_SIGNATURES);
                if (p == null
                    || !getPackageName().equals(p.packageName)
                    || p.versionCode != code
                    || p.versionCode <= current.versionCode
                    || p.signatures == null
                    || p.signatures.length == 0
                    || !Arrays.equals(p.signatures, current.signatures))
                  throw new IOException("Package/signature mismatch");
                final File ready = f;
                runOnUiThread(
                    () -> {
                      checking = false;
                      if (isFinishing() || isDestroyed()) return;
                      pending = ready;
                      install();
                    });
              } catch (Exception e) {
                if (f != null) f.delete();
                runOnUiThread(
                    () -> {
                      checking = false;
                      if (isFinishing() || isDestroyed()) return;
                      toast("Update failed verification or download.");
                    });
              }
            })
        .start();
  }

  void install() {
    if (pending == null || !pending.isFile()) return;
    if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
      new AlertDialog.Builder(this)
          .setTitle("Allow app updates")
          .setMessage("Allow WorldStream TV to install updates, then return to the app.")
          .setPositiveButton(
              "Settings",
              (d, w) -> {
                try {
                  startActivityForResult(
                      new Intent(
                          Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                          Uri.parse("package:" + getPackageName())),
                      7);
                } catch (Exception ex) {
                  toast("Enable installation permission in device settings.");
                }
              })
          .setNegativeButton("Cancel", null)
          .show();
      return;
    }
    Intent i = new Intent(Intent.ACTION_VIEW);
    i.setDataAndType(
        FileProvider.getUriForFile(this, getPackageName() + ".updates", pending),
        "application/vnd.android.package-archive");
    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    try {
      startActivity(i);
    } catch (Exception e) {
      toast("Installer unavailable.");
    }
  }

  @Override
  protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (request == 7
        && Build.VERSION.SDK_INT >= 26
        && getPackageManager().canRequestPackageInstalls()) install();
  }
}
