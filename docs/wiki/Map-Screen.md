# Map Screen

Map mode uses OpenStreetMap and provides waypoint/media management.

![Map Main](./screenshots/map_main.png)

## Map Area
- Blue dot: current device location.
- Waypoint flags: user/imported waypoints.
- Camera markers: captured media points.
- Long press on the map: creates a waypoint at pressed location.
- Marker tap: opens marker details (name/location/media details where available).

## Waypoint Input Section
Fields and controls:
- `Waypoint name`: text label for the next waypoint.
- Coordinate input chips:
  - `LAT/LON`
  - `UTM`
  - `MGRS`
  - `Address`
- Location input box updates format based on selected chip.
- `Add`: adds waypoint from entered value.
- `Add Current`: adds waypoint at current GPS location.

## Action Buttons
- `Import Points`: import point data.
- `Output Points`: open export dialog.
- `Clear Waypoints`: remove user/imported waypoints.
- `Clear Media`: remove indexed media entries from map list.

## Export Dialog
From `Output Points`, choose format:
- `CSV`
- `KML`
- `KMZ`

Then select `Export`.

![Map Export Dialog](./screenshots/map_export_dialog.png)

## Zoom Controls
The map supports standard zoom controls.

![Map Zoom Controls](./screenshots/map_zoom_controls.png)

## Editing Existing Waypoints
When editing is active, the panel switches to edit state:
- Rename waypoint
- Edit location in currently selected coordinate format
- Save / Cancel / Remove actions

## Bottom Mode Bar
Same global navigation as camera:
- `Photo`
- `Video`
- `Map`
