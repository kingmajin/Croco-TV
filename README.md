# 🐊 Croco TV

Croco TV is an Android TV app for browsing and watching live TV channels from an IPTV API. It is shared as a learning project for anyone interested in Android TV development.

> **For educational purposes only.** Please read the [Disclaimer](#disclaimer).

## Screenshots

### Home
![Home screen with categories and channel grid](screenshots/home.png)

### Channel details
![Channel details with Watch and Add to favorites](screenshots/channel-details.png)

### Live playback
![Live TV playing full screen](screenshots/player.png)

## Features

- Live TV streaming from an IPTV source
- Channel categories: Entertainment, News, Sports, Movies, Kids, Music, Regional and more
- Channel search
- Favorites and Recently Watched
- Channel details screen with one-click playback
- Saved channel list shown when a refresh fails, with a Retry button
- Layout designed for TV screens

## Tech stack

| Area | Library |
|---|---|
| UI | Jetpack Compose (BOM 2026.09.00), Compose for TV (`tv-material` 1.1.0) |
| Playback | Media3 ExoPlayer 1.11.1 (with HLS and DASH), libVLC 3.7.0 |
| State | AndroidX Lifecycle ViewModel and Runtime Compose 2.10.0 |
| Local storage | Jetpack DataStore (Preferences) 1.3.0 |

**App ID:** `com.as_tech.crocotv` · **Version:** 1.0.3 · **Min SDK:** 24 · **Target SDK:** 37

## Getting started

### Requirements

- A recent version of Android Studio that supports Android SDK 37
- JDK 17 or newer (bundled with Android Studio)
- An Android TV device or emulator running Android 7.0 (API 24) or newer
- An internet connection

### Build and run

1. Clone the repository:
   ```bash
   git clone https://github.com/<your-username>/croco-tv.git
   ```
2. Open the project in Android Studio and let Gradle sync.
3. Select your Android TV device or emulator.
4. Click **Run**.

To build a debug APK from the command line (use `gradlew.bat` on Windows):

```bash
./gradlew assembleDebug
```

APKs are created in `app/build/outputs/apk/debug/`, one for each CPU type: `arm64-v8a`, `armeabi-v7a`, `x86` and `x86_64`. No universal APK is built, so install the one that matches your device.

## Usage

1. Pick a category from the sidebar, or use the search box.
2. Select a channel to open its details.
3. Press **Watch** to start the stream, or **Add to favorites** to save it.

Navigate with the D-pad on your TV remote.

## Channel source

Channel data comes from a third-party IPTV API: `<API name and link>`.

Streams are provided by third parties, so some may be offline, region-restricted or changed without notice.

## Contributing

Contributions that improve the app or its learning value are welcome. Fork the repository, create a branch and open a pull request.

## Disclaimer

- Croco TV does not host, store or distribute any video content. It only plays streams listed by the third-party source.
- All channel names, logos and broadcasts belong to their respective owners.
- This project is not affiliated with or endorsed by any broadcaster or channel.
- You are responsible for making sure your use complies with the laws where you live and the terms of the content providers.
- Rights holders who want content removed can open an issue in this repository. Streams hosted elsewhere must also be taken up with their host.

## License

The source code is released under the [MIT License](LICENSE). The license does not cover any streams, logos or other third-party content. Third-party libraries keep their own licenses; libVLC is distributed under the LGPL 2.1 or later.
