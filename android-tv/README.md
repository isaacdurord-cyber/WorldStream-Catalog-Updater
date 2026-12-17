# WorldStream TV 2.2.6 (release candidate)

WorldStream TV is the production package com.worldstream.tv, build 20206. It targets Android-based television devices running API 23 or higher. For a first installation, use WorldStreamTV-20206.apk. After publication, on 2.2.5 choose Settings → Check for updates to install this patch in place. Keep WorldStream Preview installed until your catalog works in the new app. The two packages have separate data. If Android refuses to replace a legacy app with a different signature, keep its data and check which package is installed before uninstalling anything.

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

- Choose Live TV → Worldwide to browse the full IPTV-org index at https://iptv-org.github.io/iptv/index.m3u. Filter by country and category, use the Dominican Republic shortcut, or choose My channels for the existing private Telegram feed. Country is derived from the playlist metadata; unidentified stations appear under Unknown country. The global list is cached for six hours and Settings → Refresh directories fetches it again. Offline cached listings still need a connection for playback.
- Select a card with OK to open its details. Hold OK to save or remove it. My list also contains History. History tracks the last 30 catalog videos that reached a first video frame. External providers and one-off links are excluded. Search matches titles, categories, sports and leagues, ignoring case and accents.
- Sports shows catalog events by sport and league, official league links and sports directory entries. The league links open their own schedules. WorldStream does not infer a live game from a station name.
- Movies and TV shows include links to official provider pages. Your TV needs a compatible link handler, app or browser. Geographic, account and subscription requirements can apply. Quality and watch history inside an external service are controlled by that service.
- Settings can open one authorized HTTPS stream or connect a provider catalog. Only use sources you have permission to watch. Public directory inclusion does not establish permission.

## Playback quality

The worldwide directory imports HTTPS entries regardless of their advertised resolution, including entries without a quality label. HTTP-only links remain excluded under the existing HTTPS-only network policy. Duplicate station names within a country and category are combined, retaining up to eight alternate stream URLs for startup fallback. The US/DO channel key format is preserved when country metadata matches; older saved entries that no longer exist in the new directory cannot be played.

Media3 selects supported video tracks automatically, with no minimum resolution or decoded-size rejection. Live playback uses the live edge instead of saved seek positions. Movies, private catalogs and the software update system remain separate. A listing is not proof of availability or authorization: geo restrictions, downtime, incompatible formats, and authentication may prevent playback. Use only streams you have permission to watch.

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

Before a release, test the D-pad, search and Back flow, a 480p-only stream, a 720p-only stream, unlabeled channels, mixed 720/1080 adaptive HLS, a working Full HD stream, country/category filters, existing US/DO favorites, audio sync, channel changes, sleep and wake, offline refresh, restart persistence and a signed update on each target device. Unit tests do not replace these checks.

## Publishing from GitHub

The WorldStream TV workflow runs tests, lint and builds for both variants on relevant pushes to main and pull requests. Only a matching release approval on main can publish an APK. Pull requests cannot sign or publish.

1. Bump versionCode and versionName together in android-tv/app/build.gradle. This candidate is 2.2.6 with code 20206.
2. Build, test and sign the release locally on the signing PC using the original WorldStream certificate. Keep the private key and password out of this repository.
3. With approval to release, upload the signed bytes as a Git blob to this repository. Set android-tv/approved-release.json to its blob ID, the file's SHA-256 digest, version, numeric code and notes. Push to main. The temporary blob must be available until publication. If it expires, upload the same signed bytes before rerunning the workflow.
4. GitHub checks the rebuilt version, file hash, package, certificate and version progression. It then publishes a release tagged tv-<versionCode> with asset WorldStreamTV-<versionCode>.apk and its checksum. Never replace existing release assets. The app reads the latest release. Re-run the workflow from Actions if a transient error prevents publication.

Release certificate SHA-256 fingerprint

    abea9d5f598cd148398f313aaee74cc8a83c90206fbf506ac622efaac9401273

The source ZIP contains no production private key, bot token or personal catalog. Android Studio defaults to Preview for local development. The production updater is enabled in release builds only.

## Optional manual release from Windows without Codex

1. Review and merge the source changes to main after GitHub Actions passes. Open that revision of android-tv in Android Studio.
2. Use Build → Generate Signed Bundle / APK → APK → release. Select the exact existing production keystore and alias on your computer. Never create a new key for this app update. Do not send the keystore, passwords, account credentials, or private Telegram address to anyone.
3. Verify a signed update on your TV without uninstalling 2.2.5, including saved favorites, Telegram entries and adaptive playback.
4. Install GitHub CLI if needed and sign in locally with `gh auth login`. Run the helper in PowerShell from android-tv (substitute your signed APK path):

   ```powershell
   .\Publish-WorldStream.ps1 -Apk "C:\path\to\app-release.apk"
   ```

   This validates the APK, signing fingerprint and source version, without publishing. If it passes, run again with `-Publish` and confirm. The helper submits approval metadata to main using your GitHub login; Actions verifies the signed APK and publishes the new release. It does not bypass the existing certificate check. Watch the existing WorldStream TV workflow in GitHub Actions. Check for updates on the TV once the new release appears.


## Automatic signing and publication (Windows one-time setup)

The owner can enable automatic release signing without uploading credentials to chat. Install GitHub CLI from https://cli.github.com/ and make sure Android Studio's Java installation (keytool.exe) is available. Download the current Android project or clone the repository, open PowerShell in its android-tv directory, and run:

```powershell
.\Setup-WorldStream-AutoSigning.ps1
```

The helper finds potential release keystores in common local project folders, asks for the original alias and passwords privately, and verifies the public certificate fingerprint before saving any credentials. You can optionally provide `-Keystore "C:\path\to\production.jks"` and `-Alias "your-alias"`. Do not choose debug.keystore.

It creates or checks the `worldstream-signing` GitHub Actions environment and its exact main-only deployment branch rule, then stores the key and passwords in environment secrets and enables the repository variable WS_AUTO_SIGNING_READY. No credentials are committed or printed. GitHub Actions verifies the production package before signing and again before publication. Separate runners build, sign, and release; the signing runner does not check out or execute project source.

After setup, the helper starts the existing workflow on main. The approved 2.2.6 release will be built, signed, checked, and published if all checks pass. The TV still checks for updates normally.

For future approved releases: update versionCode/versionName in app/build.gradle and set android-tv/approved-release.json to the matching code/version, `"signing": "github-actions"`, and release notes. Merge reviewed changes into main. The workflow signs only matching, newer versions and never replaces existing release assets. The older externally signed blob mode remains available by omitting signing (or setting it to external) and providing the blob/checksum.

**Security:** GitHub Actions secrets can be used by trusted workflows on main; protect that branch from untrusted writers and carefully review workflow changes. Automatic release signing does not require a manual approval for each version; configure an environment reviewer if you prefer that safeguard. Maintain a secure offline backup of the original keystore. To disable cloud signing, delete the WS_AUTO_SIGNING_READY repository variable and all four worldstream-signing environment secrets. Do not delete the original local key.
