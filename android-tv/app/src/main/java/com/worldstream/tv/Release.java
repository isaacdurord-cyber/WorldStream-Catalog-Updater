package com.worldstream.tv;

import java.io.IOException;
import java.security.MessageDigest;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

final class Release {
  static final String REPO = "isaacdurord-cyber/WorldStream-Catalog-Updater";
  static final String LATEST = "https://api.github.com/repos/" + REPO + "/releases/latest";
  static final long LIMIT = 200000000L;
  final int code;
  final long size;
  final String url, hash, notes;

  private Release(int code, long size, String url, String hash, String notes) {
    this.code = code;
    this.size = size;
    this.url = url;
    this.hash = hash;
    this.notes = notes;
  }

  static Release parse(String raw, int installed) throws Exception {
    JSONObject json = new JSONObject(raw);
    if (json.optBoolean("draft") || json.optBoolean("prerelease")) return null;
    String tag = json.getString("tag_name");
    if (!tag.matches("tv-[1-9][0-9]{0,8}")) throw new IOException("Unexpected release");
    int code = Integer.parseInt(tag.substring(3));
    if (code <= installed) return null;
    String name = "WorldStreamTV-" + code + ".apk";
    String url = "https://github.com/" + REPO + "/releases/download/" + tag + "/" + name;
    JSONArray assets = json.getJSONArray("assets");
    for (int i = 0; i < assets.length(); i++) {
      JSONObject asset = assets.getJSONObject(i);
      if (!name.equals(asset.optString("name"))) continue;
      String digest = asset.optString("digest", "").toLowerCase(Locale.ROOT);
      long size = asset.optLong("size", 0L);
      if (!url.equals(asset.optString("browser_download_url"))
          || size <= 0
          || size > LIMIT
          || !digest.matches("sha256:[0-9a-f]{64}")) throw new IOException("Invalid APK metadata");
      return new Release(code, size, url, digest.substring(7), json.optString("body", "").trim());
    }
    throw new IOException("Missing APK");
  }

  boolean matches(long received, byte[] actual) {
    if (received != size || actual.length != 32) return false;
    byte[] expected = new byte[32];
    for (int i = 0; i < 32; i++)
      expected[i] = (byte) Integer.parseInt(hash.substring(2 * i, 2 * i + 2), 16);
    return MessageDigest.isEqual(expected, actual);
  }
}
