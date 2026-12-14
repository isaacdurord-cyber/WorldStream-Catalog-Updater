package com.worldstream.tv;

import static org.junit.Assert.*;

import java.io.IOException;
import org.json.*;
import org.junit.Test;

public class ReleaseTest {
  private JSONObject release() throws Exception {
    JSONObject asset =
        new JSONObject()
            .put("name", "WorldStreamTV-20201.apk")
            .put("digest", "sha256:" + "00".repeat(32))
            .put("size", 100)
            .put(
                "browser_download_url",
                "https://github.com/"
                    + Release.REPO
                    + "/releases/download/tv-20201/WorldStreamTV-20201.apk");
    return new JSONObject().put("tag_name", "tv-20201").put("assets", new JSONArray().put(asset));
  }

  @Test
  public void updateIsNewer() throws Exception {
    assertEquals(20201, Release.parse(release().toString(), 20200).code);
  }

  @Test
  public void noDowngradeOrReinstall() throws Exception {
    assertNull(Release.parse(release().toString(), 20201));
    assertNull(Release.parse(release().toString(), 20300));
  }

  @Test
  public void skipsUnpublishedBuilds() throws Exception {
    for (String k : new String[] {"draft", "prerelease"})
      assertNull(Release.parse(release().put(k, true).toString(), 20200));
  }

  @Test
  public void refusesWrongRepoOrCode() throws Exception {
    String s = release().toString();
    assertThrows(
        IOException.class, () -> Release.parse(s.replace(Release.REPO, "another/repo"), 20200));
    assertThrows(
        IOException.class, () -> Release.parse(s.replace("20201.apk", "20202.apk"), 20200));
  }

  @Test
  public void rejectsBadMetadata() throws Exception {
    for (String k : new String[] {"size", "digest", "browser_download_url"}) {
      JSONObject j = release();
      j.getJSONArray("assets").getJSONObject(0).remove(k);
      assertThrows(IOException.class, () -> Release.parse(j.toString(), 20200));
    }
  }

  @Test
  public void verifiesDownloadedBytes() throws Exception {
    Release r = Release.parse(release().toString(), 20200);
    assertTrue(r.matches(100, new byte[32]));
    assertFalse(r.matches(99, new byte[32]));
    byte[] wrong = new byte[32];
    wrong[9] = 1;
    assertFalse(r.matches(100, wrong));
  }
}
