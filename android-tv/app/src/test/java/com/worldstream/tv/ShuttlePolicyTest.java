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
  public void remoteAcceleratesAndCaps() {
    assertTrue(ShuttlePolicy.stride(0) < ShuttlePolicy.stride(4));
    assertEquals(ShuttlePolicy.stride(10), ShuttlePolicy.stride(120));
  }
}