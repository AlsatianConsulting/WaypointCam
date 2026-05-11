# Keep defaults for MVP.

# ── DataStore / Preferences ──────────────────────────────────────────────────
# DataStore serializes preference keys by name; keep the keys class members.
-keepclassmembers class * {
    @androidx.datastore.preferences.core.* <fields>;
}

# ── Enum classes used for settings serialization ─────────────────────────────
# These enums are round-tripped through their .name string in DataStore;
# obfuscating them would break all persisted user settings on upgrade.
-keepnames enum dev.alsatianconsulting.waypointcam.data.CoordinateFormat
-keepnames enum dev.alsatianconsulting.waypointcam.data.PhotoFormat
-keepnames enum dev.alsatianconsulting.waypointcam.data.VideoCodec
-keepnames enum dev.alsatianconsulting.waypointcam.data.VideoQualitySetting
-keepnames enum dev.alsatianconsulting.waypointcam.data.AppTimeZoneMode
-keepnames enum dev.alsatianconsulting.waypointcam.data.MeasurementSystem
-keepnames enum dev.alsatianconsulting.waypointcam.data.MediaPointType

# ── osmdroid ─────────────────────────────────────────────────────────────────
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**

# ── Google Play Services Location ────────────────────────────────────────────
-keep class com.google.android.gms.location.** { *; }

# ── AndroidX CameraX ─────────────────────────────────────────────────────────
-keep class androidx.camera.** { *; }
-dontwarn androidx.camera.**

# ── ExifInterface ────────────────────────────────────────────────────────────
-keep class androidx.exifinterface.** { *; }

