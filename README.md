# Navy TV

Android TV IPTV player in the style of the Thamer Navy Blue Enigma2 skin.

- Kotlin + Jetpack Compose (TV-first D-pad focus), Media3 ExoPlayer
- M3U/M3U8 playlists with groups, logos and numbering
- XMLTV guide (plain or gzip, detected by magic bytes), now/next, descriptions
- Guide matching without tvg-id: manual mapping, then exact id, then strict normalized name equality
- One ExoPlayer instance shared by preview and fullscreen, released when the app leaves the foreground
- Real stream values only: resolution, frame rate, video/audio codec, bitrate, buffer health. No SNR/AGC/BER.
- EPG can be switched off; the layout reflows and no "no information" cards are shown
- Six accent colours

The playlist URL and any provider credentials are entered on the TV and stored in the app's own
SharedPreferences. Nothing is hard-coded in the repository.

## Build

```
gradle :app:assembleDebug
```

APK lands in `app/build/outputs/apk/debug/app-debug.apk`.

## Install on the TV

1. Enable developer mode and USB/network debugging on the Android TV box.
2. `adb connect <tv-ip>:5555` then `adb install -r app-debug.apk`
   (or copy the APK with a file manager / "Send files to TV" app and open it).


## Credits

Design and visual assets are inspired by the **Thamer Navy Blue** Enigma2 skin by **Thamer Rahem**
(https://github.com/thamerrahem7-cyber/THAMER7). The designer is credited in the app's Settings screen.
See CREDITS.md: the image assets are the designer's work and need permission if this app is ever
distributed to anyone else. The fonts are SIL Open Font License.
