# WaypointCam 1.0.2 — Release Notes

**Date:** 2026-05-11
**Version code:** 3
**Package:** `dev.alsatianconsulting.waypointcam`

## What's new

### Security hardening
- Disabled `allowBackup` to prevent unauthorized data extraction via ADB backup.
- Enabled full code/resource minification and shrinking in release builds.
- Added network security config restricting cleartext traffic.
- Hardened KML/KMZ import against XXE injection, path traversal, and zip-bomb payloads.
- Prevented CSV injection in exported waypoint files.

### KML parser fixes
- Resolved an XXE-hardening incompatibility that affected some XML parser configurations.
- Extended test coverage to validate DOCTYPE rejection and well-formed KML parsing.

### Documentation
- Added app privacy policy.
- Added Google Play store listing text and graphics assets.

## Release artifact

| File | SHA-256 |
|------|---------|
| `WaypointCam-release-master-signed-20260511T193051Z-v102.apk` | `1cb4f7630adf63a59109aa6828bbaf6cc7f566a145cdf75240b9771b95ea784d` |

Signing verified with APK Signature Scheme v2 (1 signer).
Keystore: `~/Documents/dev/keys/master-android-signing.jks` — alias `master`
