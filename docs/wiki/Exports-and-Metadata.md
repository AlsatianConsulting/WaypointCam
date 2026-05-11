# Exports and Metadata

## Coordinate Systems Supported
- `LAT/LON`
- `UTM`
- `MGRS`

These are used for:
- HUD display on camera screen
- Waypoint input/editing on map screen
- Exported point data

## Photo Output
Saved photos include:
- JPEG image output
- Embedded HUD text box on the saved image
- EXIF GPS metadata when location is available
- Orientation telemetry values in HUD text (heading/pitch/yaw/roll/zoom/time/coords)

## Video Output
Saved videos include:
- Rendered HUD text box burned into frames
- Location metadata appended to video media entries
- Camera telemetry values shown in HUD overlay

## Map and Point Export
From `Map -> Output Points`:
- `CSV` export
- `KML` export
- `KMZ` export

Export details:
- Waypoints and photo/media points are exported as separate logical groups.
- KML/KMZ naming uses the WaypointCam export timestamp format.
- KML/KMZ icon styling uses app color theme and camera/waypoint icon differentiation.
- View-fan direction geometry from media capture heading is included in KML/KMZ output.

## Visual References
- Map: ![Map Main](./screenshots/map_main.png)
- Export dialog: ![Map Export Dialog](./screenshots/map_export_dialog.png)
