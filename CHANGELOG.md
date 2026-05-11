# Changelog

## 1.0.2 - 2026-05-11
- Security hardening: XXE/path-traversal/zip-bomb protection on KML/KMZ import, `allowBackup` disabled, code minification enabled, cleartext network traffic blocked, CSV injection prevention.
- Fixed KML XXE hardening compatibility across XML parser implementations.
- Added KML test coverage for DOCTYPE rejection and valid parse.
- Added app privacy policy and Google Play listing assets.
- Signed release APK: `release_artifacts/WaypointCam-release-master-signed-20260511T193051Z-v102.apk`

## 1.0.1 - 2026-03-13
- Bumped app version to `1.0.1` (`versionCode 2`).
- Finalized release blocker validation on Pixel 5 with mode-switch stress and crash-log scans.
- Generated and validated signed release bundle:
  - `release_artifacts/WaypointCam-release-signed-20260313-v101.aab`
- Refreshed in-repo wiki with updated screenshots and full screen/control documentation.
- Updated release report and README with current artifact and evidence paths.

## 1.0.0 - 2026-03-12
- Initial 1.0 release candidate feature set.
