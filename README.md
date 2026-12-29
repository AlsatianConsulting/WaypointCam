# WaypointCam

<a href="https://play.google.com/store/apps/details?id=dev.alsatianconsulting.waypointcam"><img src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" alt="Get it on Google Play" height="80"></a>

WaypointCam is an Android 14+ camera app from Alsatian Consulting for field capture with geospatial context. It captures photos and videos with a live telemetry HUD (heading, pitch, yaw, roll, zoom, time, coordinates), geotagged EXIF metadata, waypoint management with OpenStreetMap, and point export in CSV, KML, and KMZ formats. The app supports LAT/LON, UTM, and MGRS coordinate systems throughout.

## What It Does

### Core Functionality

- **Photo capture**: JPEG output with EXIF GPS metadata and HUD text overlay embedded in the saved image.
- **Video capture**: records video with the HUD overlay burned into frames and location metadata appended.
- **Live telemetry HUD**: heading with cardinal direction, pitch, yaw, roll, zoom, timestamp (configurable time zone), and coordinates in the active display format.
- **Coordinate systems**: LAT/LON, UTM, and MGRS throughout — HUD display, waypoint input, editing, and exports.
- **Waypoint management**: add/edit waypoints by long press on the map, coordinate input (any supported format), current GPS location, or address lookup. Camera media points are indexed alongside waypoints.
- **OpenStreetMap map view**: live blue-dot location, waypoint flags, and camera media markers. Long press creates a waypoint; marker tap opens details.
- **Point export**: CSV, KML, and KMZ. KML/KMZ preserve waypoint/media grouping, view-fan direction geometry from capture heading, and icon styling.
- **Waypoint/media import**: import point data into the map view.

### Modes

**Photo mode**: capture geotagged JPEGs with HUD overlay. Flash cycles Off/Auto/On. Waypoint overlays on viewfinder show projected waypoints with name and distance; off-screen hints appear when waypoints are outside the field of view.

**Video mode**: record video with live-updating HUD overlay burned into frames. Mic toggle for audio. Torch control when the camera supports continuous torch.

**Map mode**: OpenStreetMap-based view for waypoint and media management. Waypoint input panel supports LAT/LON, UTM, MGRS, and Address chips. Export dialog provides CSV, KML, and KMZ options.

### Import, Export, and Data Handling

- **Export formats**: CSV, KML, KMZ from Map > Output Points. KML/KMZ include view-fan direction geometry and icon differentiation between waypoints and media points.
- **Import**: import point data into the map layer.
- **Photo output**: JPEG in the user-selected save folder (default `DCIM/WaypointCam`). EXIF GPS metadata embedded when location is available.
- **Video output**: saved to the user-selected folder. Location metadata appended; HUD burned into frames.
- **App settings**: stored locally via Android DataStore.
- **No cloud upload**: all data stays on device except map tile retrieval via osmdroid (OpenStreetMap tiles).

### Maps, Sensors, and Platform Features

| Feature | Details |
|---|---|
| Camera | CameraX (core, camera2, lifecycle, video, view, effects) |
| Location | Google Play Services Location APIs; fine and coarse location |
| Map tiles | osmdroid / OpenStreetMap |
| Coordinate math | LAT/LON, UTM, MGRS conversion |
| EXIF | `androidx.exifinterface` |
| Settings | `androidx.datastore:datastore-preferences` |

Permissions:

| Permission | Purpose |
|---|---|
| `CAMERA` | Photo and video capture |
| `RECORD_AUDIO` | Video with audio |
| `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | GPS geotag and HUD coordinates |
| `INTERNET` / `ACCESS_NETWORK_STATE` | OpenStreetMap tile retrieval |
| `READ_MEDIA_IMAGES` / `READ_MEDIA_VIDEO` | Media access for import/select |

## How It Does It

### Architecture

Primary platform/framework: Android 14+ / Kotlin / Jetpack Compose / CameraX / Gradle.

**Key components**:
- `MainActivity` — single-activity entry point with `fullSensor` screen orientation and configuration-change handling.
- Jetpack Compose UI with bottom mode bar: Photo, Video, Map.
- CameraX pipeline for photo and video capture; HUD overlay is rendered into frames at capture time.
- `osmdroid` for OpenStreetMap map rendering; `play-services-location` for GPS.
- `exifinterface` for writing EXIF GPS metadata to saved JPEGs.
- `datastore-preferences` for persistent settings (coordinate format, time zone mode, save folder).

**Third-party dependencies**:
- `androidx.camera:camera-*:1.5.0`
- `com.google.android.gms:play-services-location:21.3.0`
- `org.osmdroid:osmdroid-android:6.1.20`
- `androidx.exifinterface:exifinterface:1.4.1`
- `androidx.datastore:datastore-preferences:1.1.1`

### Processing Logic

- **HUD overlay**: telemetry values (heading, pitch, yaw, roll, zoom, timestamp, coordinates) are read from sensors and GPS at capture time and embedded as a HUD text box in the saved image (photo) or rendered into video frames (video).
- **EXIF geotag**: location metadata is written to the JPEG EXIF block when a GPS fix is available.
- **KML/KMZ export**: waypoints and media points are grouped separately. View-fan direction geometry is derived from the media capture heading. KMZ is a zipped KML bundle with embedded icons. XXE/path-traversal/zip-bomb protection is applied on KML/KMZ import.
- **Coordinate conversion**: LAT/LON, UTM, and MGRS conversions are handled internally; the active format is applied throughout the UI, HUD, and exports.

### Launch Modes

#### Normal Launch

Open the installed WaypointCam app from the Android launcher.

#### Development Launch

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

#### CLI / Headless / Service Mode

Not applicable. WaypointCam is an Android UI app.

## How to Install

### Prerequisites

- Android 14+ device (min SDK 34), targeting Android 16 (SDK 36)
- Camera hardware (`android.hardware.camera.any` required)
- GPS and compass hardware (optional; features degrade gracefully without them)
- For building from source: Android Studio, JDK 17, Android SDK with API 36

### Recommended Installation

Install the pre-built APK or AAB from the GitHub releases page:

```bash
adb install -r WaypointCam-release.apk
```

Or sideload the APK directly on the device. Signed release artifacts are in `release_artifacts/`.

### Manual Installation

```bash
git clone https://github.com/AlsatianConsulting/WaypointCam.git
cd WaypointCam

# Debug build
./gradlew assembleDebug

# Install on connected device
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Files to Edit or Create

| File | Purpose |
|---|---|
| `local.properties` | Set `sdk.dir=` to your Android SDK path |
| `~/Documents/dev/keys/waypointcam-signing.properties` | Release signing; do not commit |

`waypointcam-signing.properties` format:

```properties
storeFile=/path/to/keystore.jks
storePassword=...
keyAlias=...
keyPassword=...
```

The build reads this path from `System.getProperty("user.home") + "/Documents/dev/keys/waypointcam-signing.properties"`.

### Additional Install Modes

#### Signed Release Build (APK)

```bash
./gradlew assembleRelease
```

Output: `app/build/outputs/apk/release/app-release.apk`

#### Signed Release Bundle (Play Store AAB)

```bash
./gradlew bundleRelease
```

Output: `app/build/outputs/bundle/release/app-release.aab`

#### Offline Install

All library dependencies are fetched from Maven Central at build time. After an initial build, the Gradle cache can be used offline. Map tiles require network access at runtime via osmdroid.

## How to Use It

### First Run

1. Launch WaypointCam. The camera screen opens in Photo mode.
2. Grant Camera, Location, and (if prompted) Microphone permissions.
3. Confirm the HUD card in the bottom-left shows heading, coordinates, and timestamp. If coordinates are not yet available, the GPS is still acquiring a fix.
4. Tap the shutter button to capture a photo with HUD overlay and EXIF geotag.

### Common Workflows

1. **Capture a geotagged photo**: confirm HUD is showing a GPS fix, frame the subject, tap the shutter. The JPEG is saved to the configured folder with EXIF GPS metadata and HUD overlay.
2. **Record a geotagged video**: switch to Video mode, tap the shutter to start, tap again to stop. The video includes the live HUD overlay burned into frames.
3. **Add a waypoint**: switch to Map mode. Long press on the map to add at that location, or use the waypoint input panel (LAT/LON, UTM, MGRS, or Address chip).
4. **Export points**: on the Map screen, tap `Output Points`, choose CSV, KML, or KMZ, and tap Export.
5. **Change coordinate format or save folder**: open Settings (gear icon) from the camera screen.

### Usage Examples

```
Camera screen -> HUD shows heading + coordinates -> tap shutter -> JPEG saved to DCIM/WaypointCam
Camera screen -> switch to Video -> tap shutter -> recording starts -> tap again -> video saved
Map screen -> long press -> waypoint added -> tap Output Points -> select KMZ -> Export
Settings -> Coordinate Display -> MGRS -> HUD and waypoint input switch to MGRS format
Settings -> Choose Folder -> select output directory for saved media
```

## Configuration

| Setting | Location | Description | Default |
|---|---|---|---|
| Coordinate Display | Settings | LAT LON, UTM, or MGRS | LAT LON |
| System of Measurement | Settings | Metric or Imperial | Metric |
| Viewfinder Reticle | Settings | Show/hide center crosshair | On |
| Photo Format | Settings | JPEG | JPEG |
| Video Codec | Settings | AUTO, H264, or H265 | AUTO |
| Video Resolution | Settings | Modes supported by active camera | Camera default |
| Video Frame Rate | Settings | FPS modes for selected resolution | Camera default |
| Save Folder | Settings > Choose Folder | Output path for photos and videos | DCIM/WaypointCam |
| App Time Zone | Settings | System (device local) or GMT/Zulu | System |

## Data Storage and Exports

| Data | Location | Notes |
|---|---|---|
| Captured photos | User-selected folder (default `DCIM/WaypointCam`) | JPEG with EXIF GPS and HUD overlay |
| Captured videos | User-selected folder | MP4 with HUD overlay and location metadata |
| Waypoints and media index | App-private storage (DataStore) | Local only; cleared by app or uninstall |
| App settings | App-private DataStore | Coordinate format, time zone, save folder |
| Map tiles | Cached by osmdroid (app-private) | Retrieved from OpenStreetMap at runtime |

Export files (CSV, KML, KMZ) are written to the user-selected save folder or system-default location at export time.

`allowBackup="false"` in the manifest disables OS backup of app data.

## Screenshots

Screenshots are in `docs/wiki/screenshots/` (captured on Android's emulator, positioned at a public landmark):

### Camera — Photo Mode

![Camera Photo](docs/wiki/screenshots/camera_photo.png)

### Camera — Video Mode (Idle)

![Camera Video Idle](docs/wiki/screenshots/camera_video_idle.png)

### Camera — Video Mode (Recording)

![Camera Video Recording](docs/wiki/screenshots/camera_video_recording.png)

### Map — Main View

![Map Main](docs/wiki/screenshots/map_main.png)

### Map — Export Dialog

![Map Export Dialog](docs/wiki/screenshots/map_export_dialog.png)

### Map — Zoom Controls

![Map Zoom Controls](docs/wiki/screenshots/map_zoom_controls.png)

### Settings — General

![Settings General](docs/wiki/screenshots/settings_general.png)

### Settings — Video and Time Zone

![Settings Video Save Timezone](docs/wiki/screenshots/settings_video_save_timezone.png)

### Folder Picker

![Folder Picker](docs/wiki/screenshots/folder_picker.png)

## About

```text
WaypointCam
Version 1.0.2
(c) Alsatian Consulting, LLC 2026
GitHub: https://github.com/AlsatianConsulting
Website: https://www.alsatian.consulting
```

### Check for Updates

Production GitHub repository must be selected before release wiring or code signing.

## Troubleshooting

### Installer Fails

Run the manual installation steps above. Confirm `ANDROID_HOME` or `sdk.dir` in `local.properties` is set and JDK 17 is on the path.

### App Launches but Does Not Work

- **No GPS fix in HUD**: move outdoors or to an area with clear sky view. The GPS provider indicator in the HUD shows the active source.
- **Camera fails to start**: confirm Camera permission is granted in Android Settings.
- **No map tiles**: confirm network access is available. osmdroid caches tiles; previously loaded areas work offline.
- **Export produces empty file**: confirm at least one waypoint or media point is on the map before exporting.

### Missing Data or Empty Results

- Waypoints are stored in app-private storage. Clearing app data or uninstalling removes them.
- If media markers are missing from the map, they are indexed at capture time; previously captured media is not back-indexed automatically.

### Permission Problems

| Permission | Required for |
|---|---|
| Camera | All photo and video capture |
| Location (Fine) | GPS geotag, HUD coordinates, waypoint at current location |
| Microphone | Video with audio (can be toggled in-app) |
| Media read | Import / select existing media |

Deny or revoke permissions from Android Settings > Apps > WaypointCam > Permissions. Some features will stop working if permissions are denied.

## Testing and Validation

```bash
# Unit tests
./gradlew :app:testDebugUnitTest

# Instrumented tests (requires connected device)
./gradlew :app:connectedAndroidTest

# Debug install smoke test
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

**Release validation (1.0.1, Pixel 5)**:
- Bundletool build and install logs: `device_screens/release_blocker_20260313T044922Z/`
- Crash scan count: `0` (see `14_logcat_scan_count.txt`)
- Full release blocker report: `RELEASE_BLOCKER_TEST_REPORT.md`

**Release artifact SHA-256 (1.0.1 AAB)**:
`7b96f0b7cae5c2766c9427138ebf906e75349f07a546f6fdde74c29deacd4482`

**Release artifact SHA-256 (1.0.2 APK)**:
`release_artifacts/WaypointCam-release-master-signed-20260511T193051Z-v102.apk`

## Project Layout

```text
WaypointCam/
├── README.md
├── CHANGELOG.md
├── LICENSE
├── build.gradle.kts           — root build
├── settings.gradle.kts
├── gradle.properties
├── app/
│   ├── build.gradle.kts       — versionCode=3, versionName=1.0.2, minSdk=34, compileSdk=36
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       └── (Kotlin/Compose source tree)
│           ├── MainActivity.kt
│           └── (camera, map, settings, coordinate, export modules)
└── docs/
    ├── PRIVACY_POLICY.md
    ├── GOOGLE_PLAY_SHORT_DESCRIPTION.md
    ├── GOOGLE_PLAY_FULL_DESCRIPTION.md
    ├── release/
    │   ├── RC_20260313.md
    │   └── PLAY_CONSOLE_RELEASE_NOTES_1.0.1.md
    └── wiki/
        ├── Home.md
        ├── Camera-Screen.md
        ├── Map-Screen.md
        ├── Settings-Screen.md
        ├── Exports-and-Metadata.md
        └── screenshots/
```

## Known Limitations

- **Android 14+ required**: `minSdk = 34`. Older Android versions are not supported.
- **GPS accuracy**: coordinate precision depends on the device GPS and sky visibility. Indoor GPS fixes are typically low accuracy.
- **Map tiles require network**: osmdroid caches tiles locally, but the initial load of an area requires network access.
- **KML/KMZ import security**: import applies XXE/path-traversal/zip-bomb protection. Malformed KML that triggers parser errors is rejected.
- **Video resolution and FPS**: available options depend on the physical camera and device. Not all combinations are available on all devices.
- **No multi-device sync**: waypoints and settings are local only.

## Privacy and Security

See [docs/PRIVACY_POLICY.md](docs/PRIVACY_POLICY.md) for the full policy.

**Summary**:
- WaypointCam is designed to process your data primarily on your device.
- No account required. No backend service stores your media or waypoints.
- Captured media is stored on device storage in the folder you choose.
- Map tiles are retrieved from OpenStreetMap via osmdroid network requests.
- Google Play Services Location APIs are used for device GPS.
- `allowBackup="false"` reduces backup exposure of app data.
- Code minification and cleartext network traffic blocking are enabled in release builds.
- No personal data is sold.

## Release Notes

### Version 1.0.2 (versionCode 3) — 2026-05-11

- Security hardening: XXE/path-traversal/zip-bomb protection on KML/KMZ import, `allowBackup` disabled, code minification enabled, cleartext network traffic blocked, CSV injection prevention.
- Fixed KML XXE hardening compatibility across XML parser implementations.
- Added KML test coverage for DOCTYPE rejection and valid parse.
- Added app privacy policy and Google Play listing assets.
- Signed release APK: `release_artifacts/WaypointCam-release-master-signed-20260511T193051Z-v102.apk`

### Version 1.0.1 (versionCode 2) — 2026-03-13

- Finalized release blocker validation on Pixel 5.
- Generated and validated signed release bundle: `release_artifacts/WaypointCam-release-signed-20260313-v101.aab`
  - SHA-256: `7b96f0b7cae5c2766c9427138ebf906e75349f07a546f6fdde74c29deacd4482`
- Refreshed wiki with updated screenshots and full screen/control documentation.

### Version 1.0.0 (versionCode 1) — 2026-03-12

- Initial 1.0 release candidate feature set.

## License

Copyright (c) Alsatian Consulting, LLC.

Licensed under the Apache License, Version 2.0. See [LICENSE](LICENSE).
