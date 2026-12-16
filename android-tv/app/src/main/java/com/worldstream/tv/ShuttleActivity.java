package com.worldstream.tv;

import android.app.*;
import android.content.DialogInterface;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.view.inputmethod.*;
import android.webkit.*;
import android.widget.*;
import org.json.JSONObject;

public final class ShuttleActivity extends Activity {
  private WebView web;
  private FrameLayout root, stage;
  private LinearLayout bar;
  private View cursor, browse, custom;
  private WebChromeClient.CustomViewCallback callback;
  private TextView notice;
  private ProgressBar progress;
  private boolean toolbar, expanded, held, failed;
  private float x, y;
  private final Runnable hide = () -> cursor.setVisibility(View.INVISIBLE);
  private final Runnable longOk =
      () -> {
        held = true;
        tools();
      };

  private int dp(int n) {
    return Math.round(getResources().getDisplayMetrics().density * n);
  }

  @Override
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    root = new FrameLayout(this);
    root.setBackgroundColor(0xff070c18);
    setContentView(root);
    try {
      web = new WebView(this);
    } catch (RuntimeException missing) {
      new AlertDialog.Builder(this)
          .setTitle("Web browser unavailable")
          .setMessage("Update the system WebView on this TV to use ShuttleTV.")
          .setPositiveButton("Movies", (d, w) -> finish())
          .setOnCancelListener(d -> finish())
          .show();
      return;
    }
    LinearLayout column = new LinearLayout(this);
    column.setOrientation(LinearLayout.VERTICAL);
    root.addView(column, -1, -1);
    bar = new LinearLayout(this);
    bar.setGravity(Gravity.CENTER);
    bar.setPadding(dp(8), dp(5), dp(8), dp(5));
    column.addView(bar, -1, dp(46));
    browse = button("Browse", this::page);
    button("Search", this::search);
    button("Play / Pause", () -> media(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
    button("Fullscreen", this::fullscreen);
    button("Servers", this::servers);
    button("Audio", this::audio);
    button(
        "Reload",
        () -> {
          page();
          web.loadUrl(ShuttlePolicy.allowed(web.getUrl()) ? web.getUrl() : ShuttlePolicy.HOME);
        });
    button("Movies", this::finish);
    stage = new FrameLayout(this);
    column.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1));
    stage.addView(web, -1, -1);
    progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
    stage.addView(progress, -1, dp(4));
    notice = new TextView(this);
    notice.setBackgroundColor(0xec101d30);
    notice.setTextColor(Color.WHITE);
    notice.setTextSize(14);
    notice.setGravity(Gravity.CENTER);
    notice.setPadding(dp(12), dp(8), dp(12), dp(8));
    stage.addView(
        notice, new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
    cursor = new View(this);
    GradientDrawable ring = new GradientDrawable();
    ring.setShape(GradientDrawable.OVAL);
    ring.setColor(0x994ffcd7);
    ring.setStroke(dp(2), Color.WHITE);

    cursor.setBackground(ring);
    stage.addView(cursor, dp(19), dp(19));
    web.setBackgroundColor(0xff070c18);
    WebSettings s = web.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(true);
    s.setAllowFileAccess(false);
    s.setAllowContentAccess(false);
    s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
    s.setSupportMultipleWindows(true);
    s.setJavaScriptCanOpenWindowsAutomatically(false);
    s.setMediaPlaybackRequiresUserGesture(true);
    s.setUseWideViewPort(true);
    s.setLoadWithOverviewMode(true);
    web.setWebViewClient(new Client());
    web.setWebChromeClient(new Chrome());
    web.setDownloadListener((url, ua, cd, mime, len) -> hint("Downloads are blocked"));

    stage.addOnLayoutChangeListener(
        (v, l, t, r, b, ol, ot, or, ob) -> {
          if (r - l != or - ol || b - t != ob - ot) {
            x = (r - l) / 2f;
            y = (b - t) / 2f;
            if (!toolbar) point();
          }
        });
    tools();
    try {
      if (androidx.webkit.WebViewFeature.isFeatureSupported(
          androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT)) {
        androidx.webkit.WebViewCompat.addDocumentStartJavaScript(
            web, ServerPicker.FRAME, java.util.Collections.singleton("https://cinesrc.st"));
        frameSupport = true;
      }
    } catch (RuntimeException unsupported) {
      frameSupport = false;
    }
    String watch = getIntent().getStringExtra("watchPage");
    boolean imported = ShuttlePolicy.watch(watch);
    if (imported && !getIntent().getBooleanExtra("webOnly", false)) requested = watch;
    web.loadUrl(imported ? watch : ShuttlePolicy.HOME);
    root.postDelayed(
        () -> {
          if (web != null && !failed && progress.getVisibility() == View.VISIBLE)
            hint("Still connecting to ShuttleTV…   •   Back returns to Movies");
        },
        7000);
  }

  private View button(String label, Runnable op) {
    TextView v = new TextView(this);
    v.setText(label);
    v.setTextSize(13);
    v.setGravity(Gravity.CENTER);
    v.setTextColor(Color.WHITE);
    v.setFocusable(true);
    v.setClickable(true);
    v.setOnFocusChangeListener(
        (view, on) -> {
          GradientDrawable bg = new GradientDrawable();
          bg.setCornerRadius(dp(8));
          bg.setColor(on ? 0xff51e9c8 : 0xff16243a);
          v.setBackground(bg);
          v.setTextColor(on ? 0xff070c18 : Color.WHITE);
        });
    v.setOnClickListener(view -> op.run());
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
    p.setMargins(dp(3), 0, dp(3), 0);
    bar.addView(v, p);
    return v;
  }

  private void hint(String message) {
    if (failed) return;
    notice.setText(message);
    notice.setVisibility(View.VISIBLE);
    notice.removeCallbacks(dismiss);
    notice.postDelayed(dismiss, 4200);
  }

  private final Runnable dismiss =
      () -> {
        if (!failed) notice.setVisibility(View.GONE);
      };

  private void error(String message) {
    failed = true;
    progress.setVisibility(View.GONE);
    notice.setText(message);
    notice.setVisibility(View.VISIBLE);
    tools();
  }

  private void hideKeyboard() {
    if (web != null)
      ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
          .hideSoftInputFromWindow(web.getWindowToken(), 0);
  }

  private void tools() {
    stopMoving();
    cancelScroll();
    hideKeyboard();
    toolbar = true;
    bar.setVisibility(View.VISIBLE);
    cursor.setVisibility(View.INVISIBLE);
    browse.requestFocus();
    hint("Hold Down to scroll   •   OK selects   •   Hold OK for controls");
  }

  private void page() {
    stopMoving();
    toolbar = false;
    bar.setVisibility(View.GONE);
    (custom == null ? web : custom).requestFocus();
    point();
  }

  private void point() {
    cursor.setX(x - dp(9));
    cursor.setY(y - dp(9));
    cursor.setVisibility(View.VISIBLE);
    if (direction == 0) {
      cursor.removeCallbacks(hide);
      cursor.postDelayed(hide, 3000);
    }
  }

  private final class Client extends WebViewClient {
    @Override
    public boolean shouldOverrideUrlLoading(WebView v, String url) {
      return block(url);
    }

    @Override
    public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
      if (!r.isForMainFrame())
        return !"https".equalsIgnoreCase(r.getUrl().getScheme())
            && !"about".equals(r.getUrl().getScheme())
            && !"blob".equals(r.getUrl().getScheme());
      return block(r.getUrl().toString());
    }

    private boolean block(String url) {
      if (ShuttlePolicy.allowed(url)) return false;
      hint("External link blocked");
      return true;
    }

    @Override
    public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
      if (r.isForMainFrame() && !ShuttlePolicy.allowed(r.getUrl().toString()))
        return new WebResourceResponse(
            "text/plain",
            "UTF-8",
            403,
            "Blocked",
            null,
            new java.io.ByteArrayInputStream(new byte[0]));
      if (!r.isForMainFrame() && ShuttlePolicy.unnecessary(r.getUrl().getHost()))
        return new WebResourceResponse(
            "text/plain",
            "UTF-8",
            204,
            "No Content",
            null,
            new java.io.ByteArrayInputStream(new byte[0]));
      return null;
    }

    @Override
    public void onPageCommitVisible(WebView v, String url) {
      installPage();
    }

    @Override
    public void onPageStarted(WebView v, String url, Bitmap icon) {
      if (!ShuttlePolicy.allowed(url)) {
        v.stopLoading();
        error("External page blocked. Press Back to return.");
        return;
      }
      cancelScroll();
      pickerGeneration++;
      searchGeneration++;
      expanded = false;
      failed = false;
      notice.setVisibility(View.GONE);
      progress.setVisibility(View.VISIBLE);
    }

    @Override
    public void onPageFinished(WebView v, String url) {
      installPage();
      if (requested != null) checkPublicVideo(0);
      progress.setVisibility(View.GONE);
      if (!failed && toolbar)
        hint("Hold Down to scroll   •   OK selects   •   Hold OK for controls");
    }

    @Override
    public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
      if (r.isForMainFrame())
        error(
            switch (e.getErrorCode()) {
              case ERROR_HOST_LOOKUP ->
                  "TV could not find shuttletv.pk. Check the network and choose Reload.";
              case ERROR_TIMEOUT -> "ShuttleTV timed out. Choose Reload or Movies.";
              default -> "ShuttleTV is unavailable. Check your connection and choose Reload.";
            });
    }

    @Override
    public void onReceivedHttpError(WebView v, WebResourceRequest r, WebResourceResponse e) {
      if (r.isForMainFrame())
        error("ShuttleTV returned " + e.getStatusCode() + ". Choose Reload or return to Movies.");
    }

    @Override
    public void onReceivedSslError(WebView v, SslErrorHandler h, android.net.http.SslError e) {
      h.cancel();
      if (e.getUrl() != null && e.getUrl().equals(v.getUrl()))
        error("Cannot verify the ShuttleTV connection.");
    }

    @Override
    public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail detail) {
      stage.removeView(v);
      web = null;
      v.destroy();
      finish();
      return true;
    }
  }

  private final class Chrome extends WebChromeClient {
    @Override
    public boolean onCreateWindow(WebView v, boolean dialog, boolean gesture, Message result) {
      return false;
    }

    @Override
    public boolean onJsAlert(WebView v, String u, String m, JsResult r) {
      r.cancel();
      return true;
    }

    @Override
    public boolean onJsConfirm(WebView v, String u, String m, JsResult r) {
      r.cancel();
      return true;
    }

    @Override
    public boolean onJsPrompt(WebView v, String u, String m, String d, JsPromptResult r) {
      r.cancel();
      return true;
    }

    @Override
    public boolean onJsBeforeUnload(WebView v, String u, String m, JsResult r) {
      r.confirm();
      return true;
    }

    @Override
    public void onProgressChanged(WebView v, int n) {
      progress.setProgress(n);
      if (n == 100) progress.setVisibility(View.GONE);
    }

    @Override
    public void onShowCustomView(View v, CustomViewCallback cb) {
      if (custom != null) {
        cb.onCustomViewHidden();
        return;
      }
      custom = v;
      callback = cb;
      stage.addView(v, 1, new FrameLayout.LayoutParams(-1, -1));
      web.setVisibility(View.INVISIBLE);
      expanded = false;
      notice.setVisibility(View.GONE);
      page();
      cursor.setVisibility(View.INVISIBLE);
    }

    @Override
    public void onHideCustomView() {
      exitVideo();
    }
  }

  private void exitVideo() {
    if (custom == null) return;
    stage.removeView(custom);
    custom = null;
    WebChromeClient.CustomViewCallback cb = callback;
    callback = null;
    if (web != null) web.setVisibility(View.VISIBLE);
    cb.onCustomViewHidden();
    if (web != null && !isFinishing()) page();
  }

  private void search() {
    if (custom != null) exitVideo();
    EditText query = new EditText(this);
    query.setSingleLine(true);
    query.setHint("Movie title");
    query.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
    AlertDialog dialog =
        new AlertDialog.Builder(this)
            .setTitle("Search ShuttleTV")
            .setView(query)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Search", (d, w) -> submit(query.getText().toString().trim()))
            .create();
    query.setOnEditorActionListener(
        (v, k, e) -> {
          if (k == EditorInfo.IME_ACTION_SEARCH || k == EditorInfo.IME_ACTION_DONE) {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
            return true;
          }
          return false;
        });
    dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
    dialog.show();
    query.requestFocus();
  }

  private int searchGeneration;

  private void submit(String q) {
    page();
    if (q.isEmpty() || failed || !ShuttlePolicy.allowed(web.getUrl())) return;
    findSearch(JSONObject.quote(q), ++searchGeneration, 0);
  }

  // Use a visible field immediately. Only retry for a panel still opening.
  private void findSearch(String query, int generation, int attempt) {
    if (web == null
        || failed
        || generation != searchGeneration
        || !ShuttlePolicy.allowed(web.getUrl())) return;
    String js =
        "(()=>{let"
            + " i=Array.from(document.querySelectorAll('input:not([disabled])')).find(i=>/search|find|movie|title/i.test([i.type,i.placeholder,i.name,i.getAttribute('aria-label')].join('"
            + " '))&&i.offsetWidth);if(!i){if("
            + (attempt == 0)
            + "){let"
            + " b=Array.from(document.querySelectorAll('button,[role=button],a')).find(b=>/search/i.test([b.title,b.getAttribute('aria-label'),b.textContent,b.className].join('"
            + " '))&&b.offsetWidth);if(b)b.click()}return false;}"
            + "if(!i.form||!i.form.requestSubmit)i.focus();Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set.call(i,"
            + query
            + ");i.dispatchEvent(new Event('input',{bubbles:true}));i.dispatchEvent(new"
            + " Event('change',{bubbles:true}));if(i.form&&i.form.requestSubmit)i.form.requestSubmit();else"
            + " return 'enter';return true})()";
    web.evaluateJavascript(
        js,
        result -> {
          if (web == null || generation != searchGeneration) return;
          if ("false".equals(result) && attempt < 4) {
            web.postDelayed(() -> findSearch(query, generation, attempt + 1), 65L << attempt);
            return;
          }
          if ("\"enter\"".equals(result)) sendKey(KeyEvent.KEYCODE_ENTER);
          else if (!"true".equals(result)) hint("Select the site's search field with OK to type.");
          web.postDelayed(this::hideKeyboard, 150);
        });
  }

  private void sendKey(int code) {
    View v = custom == null ? web : custom;
    v.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
    v.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
  }

  private static final String PLAYER =
      "let v=Array.from(document.querySelectorAll('video')).filter(v=>v.offsetWidth||v===document.fullscreenElement).sort((a,b)=>b.offsetWidth*b.offsetHeight-a.offsetWidth*a.offsetHeight)[0];";

  private void media(int key) {
    page();
    String name =
        switch (key) {
          case KeyEvent.KEYCODE_MEDIA_PLAY -> "play";
          case KeyEvent.KEYCODE_MEDIA_PAUSE, KeyEvent.KEYCODE_MEDIA_STOP -> "pause";
          case KeyEvent.KEYCODE_MEDIA_REWIND -> "back";
          case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> "forward";
          default -> "toggle";
        };
    String command =
        switch (key) {
          case KeyEvent.KEYCODE_MEDIA_PLAY -> "v.play()";
          case KeyEvent.KEYCODE_MEDIA_PAUSE, KeyEvent.KEYCODE_MEDIA_STOP -> "v.pause()";
          case KeyEvent.KEYCODE_MEDIA_REWIND -> "v.currentTime=Math.max(0,v.currentTime-10)";
          case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> "v.currentTime+=10";
          default -> "v.paused?v.play():v.pause()";
        };
    web.evaluateJavascript(
        "(()=>{"
            + PLAYER
            + "if(!v)return !!window.__wsPick && window.__wsPick.media('"
            + name
            + "');"
            + command
            + ";return true})()",
        result -> {
          if (web == null || "true".equals(result)) return;
          sendKey(
              switch (key) {
                case KeyEvent.KEYCODE_MEDIA_REWIND -> KeyEvent.KEYCODE_DPAD_LEFT;
                case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> KeyEvent.KEYCODE_DPAD_RIGHT;
                case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> KeyEvent.KEYCODE_SPACE;
                default -> key;
              });
        });
  }

  private void fullscreen() {
    if (custom != null) {
      exitVideo();
      return;
    }
    page();
    if (expanded) {
      restore();
      return;
    }
    web.evaluateJavascript(
        "(()=>{"
            + PLAYER
            + "let p=v||Array.from(document.querySelectorAll('iframe')).filter(f=>f.offsetWidth>=250).sort((a,b)=>b.offsetHeight*b.offsetWidth-a.offsetHeight*a.offsetWidth)[0];if(!p)return"
            + " false;let"
            + " s=document.createElement('style');s.id='ws-tv-style';s.textContent='html,body{overflow:hidden!important}"
            + " .ws-tv-parent{transform:none!important;filter:none!important;overflow:visible!important;contain:none!important;position:static!important;z-index:auto!important}"
            + " .ws-tv-player{position:fixed!important;inset:0!important;width:100vw!important;height:100vh!important;max-width:none!important;max-height:none!important;z-index:2147483647!important;background:black!important;object-fit:contain!important}';document.head.appendChild(s);for(let"
            + " a=p.parentElement;a;a=a.parentElement)a.classList.add('ws-tv-parent');p.classList.add('ws-tv-player');return"
            + " true})()",
        r -> {
          if (web == null) return;
          expanded = "true".equals(r);
          if (!expanded) hint("Start a movie, then choose Fullscreen.");
        });
  }

  private void restore() {
    expanded = false;
    web.evaluateJavascript(
        "(()=>{let"
            + " s=document.getElementById('ws-tv-style');if(s)s.remove();document.querySelectorAll('.ws-tv-parent,.ws-tv-player').forEach(a=>a.classList.remove('ws-tv-parent','ws-tv-player'))})()",
        null);
  }

  private int audioFlags, scrollEpoch;
  private boolean scrolling, pendingPage;
  private float pendingX, pendingY;

  private String requested;
  private boolean frameSupport, running;
  private int pickerGeneration;

  private void servers() {
    if (!running || web == null) return;
    int generation = ++pickerGeneration;
    installPage();
    if (!frameSupport) {
      page();
      hint("Use the cloud icon in the player to pick a server.");
      return;
    }
    web.evaluateJavascript(
        "!!window.__wsPick && window.__wsPick.list()",
        result -> {
          if (generation != pickerGeneration || !running || web == null) return;
          if ("true".equals(result)) readServers(generation, 0);
          else {
            page();
            hint("Start the web player first, or choose a source using its controls.");
          }
        });
  }

  private void readServers(int generation, int attempt) {
    if (generation != pickerGeneration || !running || web == null) return;
    web.evaluateJavascript(
        "window.__wsPick&&window.__wsPick.names",
        json -> {
          if (generation != pickerGeneration || !running || web == null) return;
          if ((json == null || json.equals("null")) && attempt < 14) {
            web.postDelayed(() -> readServers(generation, attempt + 1), 140);
            return;
          }
          try {
            org.json.JSONArray a = new org.json.JSONArray(json == null ? "[]" : json);
            if (a.length() > 0 && a.length() <= 24) {
              String[] names = new String[a.length()];
              for (int i = 0; i < a.length(); i++) names[i] = a.getString(i);
              new AlertDialog.Builder(this)
                  .setTitle("Streaming servers")
                  .setItems(
                      names,
                      (dialog, index) -> {
                        if (web == null || generation != pickerGeneration) return;
                        web.evaluateJavascript(
                            "window.__wsPick&&window.__wsPick.choose("
                                + JSONObject.quote(names[index])
                                + ")",
                            null);
                        page();
                        hint("Selected " + names[index] + "   •   Hold OK to switch servers");
                      })
                  .setOnCancelListener(
                      d -> {
                        if (web != null)
                          web.evaluateJavascript("window.__wsPick&&window.__wsPick.cancel()", null);
                      })
                  .show();
              return;
            }
          } catch (org.json.JSONException ignored) {
          }
          page();
          hint("Use the player’s cloud icon to select a server.");
        });
  }

  // Only use a public direct video the main document has loaded and decoded.
  // Iframe-only and MediaSource players keep playing in their own controls.
  private void checkPublicVideo(int attempt) {
    if (!running
        || requested == null
        || web == null
        || failed
        || !requested.equals(web.getUrl())
        || attempt > 12) return;
    web.evaluateJavascript(
        "(()=>{"
            + PLAYER
            + "if(!v||v.mediaKeys||v.srcObject||v.readyState<2||!Number.isFinite(v.duration)||v.duration<60)return"
            + " '';return v.currentSrc})()",
        r -> {
          if (web == null || !running || requested == null || !requested.equals(web.getUrl()))
            return;
          String url = "";
          try {
            url = new org.json.JSONArray("[" + r + "]").optString(0, "");
          } catch (org.json.JSONException ignored) {
          }
          if (ShuttlePolicy.stable(url) && hasWindowFocus()) {
            requested = null;
            web.evaluateJavascript(
                "document.querySelectorAll('video').forEach(v=>v.pause())", null);
            startActivity(
                new android.content.Intent(this, WatchActivity.class)
                    .putExtra("url", url)
                    .putExtra("key", getIntent().getStringExtra("key"))
                    .putExtra("live", false)
                    .putExtra("webPosition", 0L));
          } else web.postDelayed(() -> checkPublicVideo(attempt + 1), 1000);
        });
  }

  private void installPage() {
    if (web == null || failed || !ShuttlePolicy.allowed(web.getUrl())) return;
    web.evaluateJavascript(
        ServerPicker.PAGE
            + ";"
            + ShuttlePage.SCRIPT
            + ";if(window.__worldTV)window.__worldTV.setAudio("
            + audioFlags
            + ");",
        null);
  }

  private void audio() {
    if (web == null) return;
    audioFlags = TvAudio.support(this);
    installPage();
    web.evaluateJavascript(
        "(()=>{"
            + PLAYER
            + "if(!v)return null;let a=Array.from(v.audioTracks||[]).find(t=>t.enabled);return"
            + " {track:a?String(a.label||a.language||'').slice(0,65):'',url:v.mediaKeys||v.srcObject?'':v.currentSrc,time:Math.floor(v.currentTime*1000)}})()",
        json -> {
          if (web == null || isFinishing() || !hasWindowFocus()) return;
          JSONObject info;
          try {
            info = new JSONObject(json);
          } catch (Exception bad) {
            info = new JSONObject();
          }
          String label = info.optString("track", "").replaceAll("\\p{Cntrl}", " ");
          String url = info.optString("url", "");
          long start = Math.max(0L, info.optLong("time", 0L));
          boolean direct = ShuttlePolicy.directMedia(url);
          String msg =
              "Android reports  •  "
                  + TvAudio.label(audioFlags)
                  + "\n\n"
                  + (label.isEmpty()
                      ? "The web player does not report its audio track."
                      : ("Web track  •  " + label))
                  + "\n\n"
                  + (direct
                      ? "Try TV player for device-supported surround sound. Web subtitles may not"
                          + " transfer."
                      : "Use the player’s audio menu if available. Embedded players control their"
                          + " own output.")
                  + "\n\nCheck the receiver for the actual signal.";
          AlertDialog.Builder b =
              new AlertDialog.Builder(this)
                  .setTitle("TV audio")
                  .setMessage(msg)
                  .setNegativeButton("Back", null);
          if (direct)
            b.setPositiveButton(
                "TV player",
                (dialog, which) -> {
                  if (web == null) return;
                  web.evaluateJavascript(
                      "document.querySelectorAll('video').forEach(v=>v.pause())", null);
                  startActivity(
                      new android.content.Intent(this, WatchActivity.class)
                          .putExtra("url", url)
                          .putExtra("live", false)
                          .putExtra("webPosition", start));
                });
          b.show();
        });
  }

  // Only one request at a time. Merge direction repeats if the renderer is busy.
  private void scroll(float dx, float dy, boolean byPage) {
    if (web == null || custom != null || expanded) return;
    pendingX += dx;
    pendingY += dy;
    pendingPage |= byPage;
    if (scrolling) return;
    drainScroll();
  }

  private void cancelScroll() {
    scrollEpoch++;
    scrolling = false;
    pendingPage = false;
    pendingX = pendingY = 0;
  }

  private void drainScroll() {
    int w = web.getWidth(), h = web.getHeight();
    if (w <= 0 || h <= 0) {
      cancelScroll();
      return;
    }
    float dx = Math.max(-w, Math.min(w, pendingX)), dy = Math.max(-h, Math.min(h, pendingY));
    boolean byPage = pendingPage;
    int generation = scrollEpoch;
    pendingX = pendingY = 0;
    pendingPage = false;
    scrolling = true;
    web.evaluateJavascript(
        "window.__worldTV?window.__worldTV.scroll("
            + (x / w)
            + ","
            + (y / h)
            + ","
            + (dx / w)
            + ","
            + (dy / h)
            + ","
            + byPage
            + "):null",
        r -> {
          if (web == null || generation != scrollEpoch) return;
          scrolling = false;
          if (!"true".equals(r)) {
            if ("null".equals(r)) web.scrollBy(Math.round(dx), Math.round(dy));
            if (dy < 0
                && !byPage
                && y <= 2
                && !web.canScrollVertically(-1)
                && direction == KeyEvent.KEYCODE_DPAD_UP) {
              tools();
              return;
            }
          }
          if (pendingX != 0 || pendingY != 0) drainScroll();
        });
  }

  private void tap() {
    cancelScroll();
    View target = custom == null ? web : custom;
    long now = SystemClock.uptimeMillis();
    for (int action : new int[] {MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
      MotionEvent e = MotionEvent.obtain(now, SystemClock.uptimeMillis(), action, x, y, 0);
      e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
      target.dispatchTouchEvent(e);
      e.recycle();
    }
    point();
  }

  // Move once for a tap. Drive holds from display frames, independent of the
  // remote's key-repeat delay and frequency. Ignore queued repeats after release.
  private int direction;
  private long pressedAt, lastFrame;
  private float density;
  private final Runnable motion =
      new Runnable() {
        public void run() {
          if (direction == 0 || toolbar || web == null) return;
          long now = SystemClock.uptimeMillis();
          float distance = ShuttlePolicy.distance(now - pressedAt, now - lastFrame);
          lastFrame = now;
          if (distance > 0) move(direction, distance * density);
          if (direction != 0) stage.postOnAnimation(this);
        }
      };

  private void stopMoving() {
    direction = 0;
    if (cursor != null) {
      cursor.removeCallbacks(hide);
      cursor.postDelayed(hide, 3000);
    }
    if (stage != null) stage.removeCallbacks(motion);
  }

  @Override
  public void onWindowFocusChanged(boolean focus) {
    super.onWindowFocusChanged(focus);
    if (!focus) {
      stopMoving();
      if (root != null) root.removeCallbacks(longOk);
    }
  }

  private void beginMove(int k) {
    stopMoving();
    cursor.removeCallbacks(hide);
    direction = k;
    pressedAt = lastFrame = SystemClock.uptimeMillis();
    density = getResources().getDisplayMetrics().density;
    move(k, ShuttlePolicy.TAP * density);
    if (direction != 0) stage.postOnAnimationDelayed(motion, 120);
  }

  private void move(int code, float step) {
    float dx =
        code == KeyEvent.KEYCODE_DPAD_LEFT ? -step : code == KeyEvent.KEYCODE_DPAD_RIGHT ? step : 0;
    float dy =
        code == KeyEvent.KEYCODE_DPAD_UP ? -step : code == KeyEvent.KEYCODE_DPAD_DOWN ? step : 0;
    float nx = x + dx, ny = y + dy;
    x = Math.max(2, Math.min(stage.getWidth() - 2, nx));
    y = Math.max(2, Math.min(stage.getHeight() - 2, ny));
    if (custom == null && !expanded && (y != ny || x != nx)) {
      scroll(dx * 1.25f, dy * 1.25f, false);
    }
    point();
  }

  @Override
  public boolean dispatchKeyEvent(KeyEvent e) {
    if (web == null) return super.dispatchKeyEvent(e);
    int k = e.getKeyCode();
    boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
    boolean first = down && e.getRepeatCount() == 0;
    switch (k) {
      case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
          KeyEvent.KEYCODE_MEDIA_PLAY,
          KeyEvent.KEYCODE_MEDIA_PAUSE,
          KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
          KeyEvent.KEYCODE_MEDIA_REWIND,
          KeyEvent.KEYCODE_MEDIA_STOP:
        if (first) media(k);
        return true;
      case KeyEvent.KEYCODE_PAGE_DOWN,
          KeyEvent.KEYCODE_CHANNEL_DOWN,
          KeyEvent.KEYCODE_PAGE_UP,
          KeyEvent.KEYCODE_CHANNEL_UP:
        if (custom != null || expanded) return super.dispatchKeyEvent(e);
        if (first) {
          stopMoving();
          if (toolbar) page();
          boolean forward = k == KeyEvent.KEYCODE_PAGE_DOWN || k == KeyEvent.KEYCODE_CHANNEL_DOWN;
          scroll(0, web.getHeight() * (forward ? .8f : -.8f), true);
          point();
        }
        return true;
      case KeyEvent.KEYCODE_MENU:
        if (first) {
          if (toolbar) page();
          else tools();
        }
        return true;
      case KeyEvent.KEYCODE_SEARCH:
        if (first) search();
        return true;
      case KeyEvent.KEYCODE_DPAD_LEFT,
          KeyEvent.KEYCODE_DPAD_RIGHT,
          KeyEvent.KEYCODE_DPAD_UP,
          KeyEvent.KEYCODE_DPAD_DOWN:
        if (toolbar) {
          if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (first) {
              int i = Math.max(0, bar.indexOfChild(getCurrentFocus()));
              int next =
                  Math.max(
                      0,
                      Math.min(
                          bar.getChildCount() - 1,
                          i + (k == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1)));
              bar.getChildAt(next).requestFocus();
            }
            return true;
          }
          if (k == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (first) page();
            return true;
          }
          return super.dispatchKeyEvent(e);
        }
        if (first) beginMove(k);
        else if (!down && direction == k) stopMoving();
        return true;
      case KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_NUMPAD_ENTER:
        if (first) stopMoving();
        if (!down && held) {
          held = false;
          return true;
        }
        if (held && down) return true;
        if (toolbar) return super.dispatchKeyEvent(e);
        if (down && e.isLongPress()) {
          root.removeCallbacks(longOk);
          longOk.run();
          return true;
        }
        if (first) {
          held = false;
          root.postDelayed(longOk, ViewConfiguration.getLongPressTimeout());
        }
        if (!down) {
          root.removeCallbacks(longOk);
          if (!e.isCanceled()) tap();
        }
        return true;
      default:
        return super.dispatchKeyEvent(e);
    }
  }

  @Override
  public void onBackPressed() {
    if (web != null) {
      if (custom != null) {
        exitVideo();
        return;
      }
      if (expanded) {
        restore();
        page();
        return;
      }
      WebBackForwardList h = web.copyBackForwardList();
      String[] urls = new String[h.getSize()];
      for (int i = 0; i < urls.length; i++) urls[i] = h.getItemAtIndex(i).getUrl();
      int steps = ShuttlePolicy.backSteps(urls, h.getCurrentIndex());
      if (steps > 0) {
        web.goBackOrForward(-steps);
        page();
        return;
      }
    }
    finish();
  }

  @Override
  protected void onPause() {
    running = false;
    pickerGeneration++;
    stopMoving();
    searchGeneration++;
    root.removeCallbacks(longOk);
    held = false;
    if (web != null) {
      web.evaluateJavascript(
          "document.querySelectorAll('video,audio').forEach(v=>v.pause())", null);
      web.evaluateJavascript("window.__wsPick&&window.__wsPick.media('pause')", null);
      web.onPause();
    }
    cancelScroll();
    super.onPause();
  }

  @Override
  protected void onResume() {
    super.onResume();
    running = true;
    if (web != null) {
      web.onResume();
      audioFlags = TvAudio.support(this);
      installPage();
    }
  }

  @Override
  protected void onDestroy() {
    exitVideo();
    if (web != null) {
      stage.removeView(web);
      web.stopLoading();
      web.setWebChromeClient(null);
      web.destroy();
      web = null;
    }
    super.onDestroy();
  }
}