# WaypointCam

WaypointCam is an Android 14+ camera app for field capture with geospatial context.

## Highlights
- Coordinate systems: `LAT/LON`, `UTM`, and `MGRS`.
- Photo + video capture with live telemetry HUD (heading, pitch, yaw, roll, zoom, time, coordinates).
- Location-appended media:
  - Photos: EXIF geotag + HUD overlay embedded in saved JPEG.
  - Videos: location metadata + HUD overlay rendered into output frames.
- Map workflow with OpenStreetMap:
  - Add/edit waypoints by long press, coordinate input, current location, or address mode.
  - View media markers alongside waypoints.
  - Import and clear waypoint/media sets.
- Point export formats: `CSV`, `KML`, and `KMZ`.
  - KML/KMZ preserve waypoint/media grouping and view-fan direction geometry.

## Package / Platform
- Application ID: `dev.alsatianconsulting.waypointcam`
- Min SDK: `34` (Android 14)
- Target SDK: `36`

## Build
```bash
./gradlew assembleDebug
```

Release bundle build:
```bash
./gradlew bundleRelease
```

## Signed Release Artifact (1.0.1)
Primary signed bundle:
- `release_artifacts/WaypointCam-release-signed-20260313-v101.aab`
- SHA-256: `release_artifacts/WaypointCam-release-signed-20260313-v101.aab.sha256`
- Verify report: `release_artifacts/WaypointCam-release-signed-20260313-v101.aab.verify.txt`

Convenience latest copy:
- `release_artifacts/WaypointCam-release-signed.aab`

Signer:
- `CN=WaypointCam Upload, OU=ALSATIAN, O=Alsatian Consulting, L=Raleigh, ST=NC, C=US`

Keystore used:
- `release_artifacts/waypointcam-upload-20260313.jks`

## Documentation / Wiki
- `docs/wiki/Home.md`
- `docs/wiki/Camera-Screen.md`
- `docs/wiki/Map-Screen.md`
- `docs/wiki/Settings-Screen.md`
- `docs/wiki/Exports-and-Metadata.md`
- `docs/PRIVACY_POLICY.md`
- `continuity/README.md`

## Release Blocker Report and Evidence
- Report: `RELEASE_BLOCKER_TEST_REPORT.md`
- Primary blocker run: `device_screens/release_blocker_20260313T044922Z`
- Store/listing screenshots: `device_screens/google_play_listing_20260313T045354Z`
