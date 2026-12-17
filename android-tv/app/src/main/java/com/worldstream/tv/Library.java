package com.worldstream.tv;

import android.content.*;
import android.graphics.*;
import android.util.LruCache;
import android.widget.ImageView;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

final class Library {
  interface Callback {
    void loaded(String id, List<Catalog.Item> items, String status);
  }

  private final File cache;
  private final ExecutorService data = Executors.newFixedThreadPool(3);
  private final ThreadPoolExecutor pics =
      new ThreadPoolExecutor(
          3,
          3,
          15,
          TimeUnit.SECONDS,
          new ArrayBlockingQueue<>(20),
          new ThreadPoolExecutor.DiscardOldestPolicy());
  private final LruCache<String, Bitmap> logos =
      new LruCache<String, Bitmap>(6 * 1024 * 1024) {
        protected int sizeOf(String k, Bitmap b) {
          return b.getByteCount();
        }
      };

  Library(Context ctx) {
    cache = ctx.getCacheDir();
  }

  private static byte[] read(InputStream s, int limit) throws IOException {
    try (InputStream in = s;
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      byte[] buf = new byte[16384];
      int n;
      while ((n = in.read(buf)) != -1) {
        if (out.size() + n > limit) throw new IOException("Oversized response");
        out.write(buf, 0, n);
      }
      return out.toByteArray();
    }
  }

  private static byte[] download(String url, int limit) throws IOException {
    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
    c.setConnectTimeout(6500);
    c.setReadTimeout(9000);
    c.setRequestProperty("User-Agent", "WorldStreamTV/2.2.6");
    try {
      return read(c.getInputStream(), limit);
    } finally {
      c.disconnect();
    }
  }

  void load(String id, String url, boolean force, Callback cb) {
    data.execute(
        () -> {
          File file = new File(cache, "channels-" + id);
          boolean directory = !id.equals("feed");
          int limit = directory ? 24000000 : 12000000;
          List<Catalog.Item> saved = null;
          if (directory && file.exists()) {
            try {
              saved =
                  Catalog.directory(
                      new String(read(new FileInputStream(file), limit), "UTF-8"), id);
              if (!saved.isEmpty()
                  && !force
                  && System.currentTimeMillis() - file.lastModified() < 21600000) {
                cb.loaded(id, saved, "");
                return;
              }
            } catch (Exception ignored) {
            }
          }
          try {
            byte[] bytes = download(url, limit);
            String body = new String(bytes, "UTF-8");
            List<Catalog.Item> found = directory ? Catalog.directory(body, id) : Catalog.feed(body);
            if (directory && found.isEmpty()) throw new IOException();
            if (directory) {
              try (FileOutputStream f = new FileOutputStream(file)) {
                f.write(bytes);
              } catch (IOException ignored) {
              }
            }
            cb.loaded(id, found, "");
          } catch (Exception e) {
            boolean old = saved != null && !saved.isEmpty();
            cb.loaded(
                id,
                old ? saved : new ArrayList<>(),
                old ? "Saved list • refresh failed" : "Could not load • retry in Settings");
          }
        });
  }

  void icon(ImageView v, String url) {
    v.setImageDrawable(null);
    v.setTag(url);
    if (url.isEmpty()) return;
    Bitmap cached = logos.get(url);
    if (cached != null) {
      v.setImageBitmap(cached);
      return;
    }
    pics.execute(
        () -> {
          if (!url.equals(v.getTag())) return;
          try {
            byte[] b = download(url, 1200000);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(b, 0, b.length, o);
            o.inJustDecodeBounds = false;
            o.inSampleSize = 1;
            while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 300) o.inSampleSize *= 2;
            Bitmap bm = BitmapFactory.decodeByteArray(b, 0, b.length, o);
            if (bm != null) {
              logos.put(url, bm);
              v.post(
                  () -> {
                    if (url.equals(v.getTag())) v.setImageBitmap(bm);
                  });
            }
          } catch (Exception ignored) {
          }
        });
  }

  void close() {
    data.shutdownNow();
    pics.shutdownNow();
  }
}
