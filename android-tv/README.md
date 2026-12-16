# WorldStream TV 2.2.5

WorldStream TV is the production package com.worldstream.tv, build 20205. It targets Android-based television devices running API 23 or higher. For a first installation, use WorldStreamTV-20205.apk. On 2.2.4 choose Settings → Check for updates to install this patch in place. Keep WorldStream Preview installed until your catalog works in the new app. The two packages have separate data. If Android refuses to replace a legacy app with a different signature, keep its data and check which package is installed before uninstalling anything.

## Telegram watch links

Paste a clean HTTPS ShuttleTV watch URL in your paired private bot. Use /check followed by a space and the URL to test without saving. A movie uses /watch/ID. An episode uses /watch/ID?s=1&e=1. Use /show My Series S01E01 | URL or /movie My Title | URL to set a custom name. If the site sends a generic title, the bot uses the numeric ID. On the TV choose Settings → Refresh directories, select Movies or TV Shows, and open the title. Playback begins only after you choose Play.

If the page publishes stable direct MP4 or HLS sources, the bot checks a bounded sample, ranks working choices by advertised resolution and keeps backups. The native player tries the next verified source if startup fails. For web-only entries the app opens the exact page, where the provider controls access, quality, and availability. Hold OK and select Servers to pick among the embedded player's visible options. If the provider prompts you, choose Continue or Start over first. If the menu is unavailable, use the cloud icon in the player. A server label does not guarantee that a stream is available. Use only media you have permission to watch.

## Watching on ShuttleTV

Select Movies → Watch on ShuttleTV. Use the top row to enter the page, search, reload, or access playback. The D-pad moves the pointer. Hold a direction to accelerate or scroll at the edge. Use Channel Up or Down or the Page keys to jump through a long list. OK taps a link or player control. Menu or a long press on OK opens the toolbar. Back closes fullscreen, then moves through page history and returns to Movies.

Hold Down at the edge of the screen or press Channel Down to scroll within movie details. Hold OK and choose Audio for the formats Android reports. The browser prefers exposed, labeled surround tracks in the same language. For compatible direct HTTPS videos, choose TV player to try native playback at the current position. The website controls embedded players, subtitles and available tracks. Confirm the actual audio format on your receiver.

Only the HTTPS ShuttleTV site can open in the main window. Third-party players may load inside the page. External destinations and new windows are blocked. Use the site's own controls with the pointer if a player ignores media keys. Web playback depends on the provider, network and installed WebView. Web titles do not enter WorldStream's local watch history.

## Connect Telegram

Send /tv in the private chat with your paired bot. In WorldStream TV, choose Settings → Configure provider catalog and save the private address. Refresh directories after catalog changes. Keep your address private. The Telegram bot changes the catalog, while app updates come from GitHub Releases.

## Software updates

Settings → Check for updates performs an immediate check. The production app checks the latest GitHub release on entering the foreground when six hours have elapsed since a successful check. A newer version prompts you to download. Android may require permission to install from WorldStream TV and asks you to confirm the installation. The app checks the asset URL, release number, file size, SHA-256 hash, package name, version and signing certificate. Favorites, watch history and settings stay in the same production package when installed as an update.

## Using the app

- Choose Live TV and switch between USA and Dominican Rep. The app fetches the iptv-org country directories over HTTPS and caches them locally for six hours. Settings can refresh both. Offline cached listings still need a connection for playback.
- Select a card with OK to open its details. Hold OK to save or remove it. My list also contains History. History tracks the last 30 catalog videos that reached a first video frame. External providers and one-off links are excluded. Search matches titles, categories, sports and leagues, ignoring case and accents.
- Sports shows catalog events by sport and league, official league links and sports directory entries. The league links open their own schedules. WorldStream does not infer a live game from a station name.
- Movies and TV shows include links to official provider pages. Your TV needs a compatible link handler, app or browser. Geographic, account and subscription requirements can apply. Quality and watch history inside an external service are controlled by that service.
- Settings can open one authorized HTTPS stream or connect a provider catalog. Only use sources you have permission to watch. Public directory inclusion does not establish permission.

## Full HD policy

Directory entries must have HTTPS links and explicit 1080p, 1440p, 2160p or 4320p labels. Duplicates are filtered by country, title and category. The list is a set of candidates. Region restrictions, downtime, authentication and stale labels can prevent playback.

For native live channels and events, the player starts behind a cover, limits selected video tracks to supported variants at least 1920 pixels wide and 1080 pixels high, and checks actual video size. It can reject streams with unknown dimensions, including some valid single-variant feeds. A source without a compatible track will fail. Slow connections can buffer. The size check cannot prove native capture quality, distinguish every interlaced feed or detect upstream upscaling. It does not force an external provider or an on-demand movie to play in Full HD.

## Authorized catalog

Use Settings → Configure provider catalog. The app reads the configured HTTPS JSON on launch and refresh. The address is stored in private app preferences. Keep credentials, signing material and private URLs out of public files. Avoid secrets in the catalog address. To disconnect, save a blank address.

The example below illustrates field names using non-working example URLs. Provide direct HLS, DASH or MP4 media URLs. Use one item per episode with a unique title. Event times are display text supplied by the provider. Keep the event feed current. The importer takes up to 2,000 playable entries and accepts up to 12 MB. It skips metadata-only rows. No DRM license exchange or subscription login is implemented.

```json
{
  "items": [
    {"type":"event","title":"Final","sport":"Baseball","league":"Local league","time":"8 PM ET","playable":true,"playback_url":"https://example.org/final.m3u8"},
    {"type":"channel","title":"My station","genre":"News","playable":true,"playback_url":"https://example.org/live.m3u8"},
    {"type":"movie","title":"My film","genre":"Drama","playable":true,"playback_url":"https://example.org/film.mp4"},
    {"type":"episode","title":"Series · S01 E01","genre":"Documentary","playable":true,"playback_url":"https://example.org/ep1.mpd"}
  ]
}
```

## Build and check

Use JDK 17 for Gradle, Android SDK 35, Build Tools 34.0.0 and the included Gradle wrapper. On Windows, extract into a short directory. Use these commands from android-tv.

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

Find the preview at app/build/outputs/apk/debug/app-debug.apk. Android Studio may default to Java 25, which caused this version of Android lint to fail on this PC. Select a JDK 17 Gradle JVM.

Before a release, test the D-pad, search and Back flow, a 720-only rejection, mixed 720/1080 adaptive HLS, a working Full HD stream, audio sync, channel changes, sleep and wake, offline refresh, restart persistence and a signed update on each target device. Unit tests do not replace these checks.

## Publishing from GitHub

The WorldStream TV workflow runs tests, lint and builds for both variants on relevant pushes to main and pull requests. Only a matching release approval on main can publish an APK. Pull requests cannot publish.

1. Bump versionCode and versionName together in android-tv/app/build.gradle. For example, the next patch after 2.2.5 could be 2.2.6 with code 20206.
2. Build, test and sign the release locally on the signing PC using the original WorldStream certificate. Keep the private key and password out of this repository.
3. With approval to release, upload the signed bytes as a Git blob to this repository. Set android-tv/approved-release.json to its blob ID, the file's SHA-256 digest, version, numeric code and notes. Push to main. The temporary blob must be available until publication. If it expires, upload the same signed bytes before rerunning the workflow.
4. GitHub checks the rebuilt version, file hash, package, certificate and version progression. It then publishes a release tagged tv-<versionCode> with asset WorldStreamTV-<versionCode>.apk and its checksum. Never replace existing release assets. The app reads the latest release. Re-run the workflow from Actions if a transient error prevents publication.

Release certificate SHA-256 fingerprint

    abea9d5f598cd148398f313aaee74cc8a83c90206fbf506ac622efaac9401273

The source ZIP contains no production private key, bot token or personal catalog. Android Studio defaults to Preview for local development. The production updater is enabled in release builds only.