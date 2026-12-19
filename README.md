# TV Corner

TV Corner is an IPTV player for old Android TVs. It is built for a remote, a weak processor, and a small amount of memory. The interface stays in English. Live TV, movies, and series come from an Xtream Codes server or an M3U playlist.

The installable app is in [`android-tv`](android-tv). It targets Android 4.4 (API 19) and up, and it appears both in the normal launcher and on the Android TV launcher. It also works on phones by touch, in portrait and landscape.

Download the latest APK from the [Releases page](https://github.com/Bayoumi68/tv-corner/releases/latest).

## Screenshots

These are from the 3.20 build on a 720p television emulator. The list is a local sample with made-up names.

<p>
<img src="docs/screenshots/connect.png" width="420" alt="Connect screen">
<img src="docs/screenshots/home.png" width="420" alt="Home screen">
</p>

Sign in, and the home screen. The version sits in the bottom-right corner.

<p>
<img src="docs/screenshots/live-groups.png" width="420" alt="Live TV groups">
<img src="docs/screenshots/live-channels.png" width="420" alt="Channel rows">
</p>

Live TV groups, then the channel rows with their logos.

<p>
<img src="docs/screenshots/search-keyboard.png" width="420" alt="On-screen keyboard">
<img src="docs/screenshots/favorites.png" width="420" alt="Favorites">
</p>

The on-screen keyboard, and Favorites. This sample pass did not leave a title saved, so the favorites list is empty.

## On a phone

On a phone the same app switches to touch: tap to open, the phone's own keyboard for search, and a player that keeps the video's real shape. The television look and remote control stay as they are.

<p>
<img src="docs/screenshots/phone/portrait-home.png" width="200" alt="Phone home, portrait">
<img src="docs/screenshots/phone/portrait-channels.png" width="200" alt="Phone channels, portrait">
<img src="docs/screenshots/phone/portrait-player.png" width="200" alt="Phone player, portrait">
</p>
<p>
<img src="docs/screenshots/phone/landscape-channels.png" width="620" alt="Phone channels, landscape">
</p>

## What you can do

- Open **Live TV**, **Movies**, **Series**, or **Favorites** from the first screen.
- Move through groups without loading their contents. Press **OK** on a group and only that group is drawn.
- See the channel logo or the movie and series poster beside the name, when the server sends one.
- Search the whole list, not only the rows already on screen. Several words must all match, so `bein sport` finds a channel even when it is far down the list.
- Type on a small keyboard inside the app. The television's own keyboard is not used, so the results stay visible while each letter updates the list. English, Arabic, and digits are included.
- Save a favorite with a long press on **OK**. A favorite is the channel, the movie, or the whole series, never a single episode.
- Go back one step at a time. The previous group, season, or title stays selected.
- Resume something from **Continue watching**.
- Play with Android's own player, which is light enough for these sets. A live stream that fails as `.m3u8` is tried again as `.ts`.

Each section is saved on the device after the first download. Opening Live TV again does not pull the full catalog unless you refresh.

## Remote

| Key | Action |
| --- | --- |
| Up, down, left, right | Move between groups, titles, and keys |
| OK | Open a group, play, or open a series |
| Hold OK | Add or remove the title from favorites |
| Back | Close the keyboard, leave a season, or return to the previous screen |

## Sign in

You can type the server, username, and password on the television, or let the app read them from a USB stick.

Put a text file named `tvcorner.txt` in the root of the stick. A ready-made sample is [`sample/tvcorner.txt`](sample/tvcorner.txt). Replace the example values before you use it. The app also looks for `tv-corner.txt` and `server.txt`.

Key and value form:

```
server=example.com:8080
username=your_username
password=your_password
```

Three plain lines, in this order, work as well:

```
example.com:8080
your_username
your_password
```

Arabic keys are accepted: `سيرفر`, `مستخدم`, and `كلمة المرور`. For a playlist instead of a login, use one line:

```
m3u=http://example.com/playlist.m3u
```

Nothing in the sample file is a real account. Do not commit a filled-in copy.

## Build the APK

You need a Java 17 JDK, Android SDK 34, and Gradle 8.2.

```bash
export ANDROID_HOME=/path/to/android-sdk
cd android-tv
./gradlew assembleDebug
```

The debug package is written to `android-tv/app/build/outputs/apk/debug/app-debug.apk`. The application id is `tv.corner.app`. Current version: 3.23 (version code 44).

Debug builds, including the CI artifact, are signed with `android-tv/debug.keystore` (alias `androiddebugkey`, store and key password `android`). JAR (v1) signing stays on for Android 4.4. A copy installed from an older certificate, including the published 3.18 APK, has to be removed once. After that, later debug builds update in place.

The player is the platform `MediaPlayer`. ExoPlayer is intentionally not used, because it is too heavy for the sets this app is meant for.

## Repository map

| Path | What it is |
| --- | --- |
| `android-tv/` | The Android TV and phone app |
| `sample/tvcorner.txt` | Example login file for a USB stick |
| `src/` | A browser preview of the layout, with sample titles only |

The browser preview does not connect to your server and does not replace the APK.

## Limits

- The first open of a section still has to download that section once.
- Very large sections are kept up to 5,000 titles, then shown in pages of 40.
- Pictures are skipped while a search is in progress, so typing stays light.
- Playback depends on the stream the server returns. A 403 or a codec the television cannot decode cannot be fixed in the app.
