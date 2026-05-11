# Camera Screen

The camera screen is the main capture interface. The bottom mode bar switches between `Photo`, `Video`, and `Map`.

![Camera Photo](./screenshots/camera_photo.png)

## Top Bar Controls
Left to right:
- `Switch Camera` (camera arrows): toggles rear/front lens.
- `Flash/Torch` (lightning):
  - Photo: cycles flash `Off`, `Auto`, `On`.
  - Video: controls continuous torch when supported.
- `Waypoint Toggle` (pin): shows/hides waypoint overlays on the viewfinder.
- `Advanced Controls` (sliders): opens the camera controls sheet.
- `Settings` (gear): opens Settings.

Video mode adds:
- `Mic` toggle for recording audio.

## Center Overlay
- `Reticle (+)`: center aiming marker.
- `Waypoint cards`: projected waypoints with name and distance when enabled.
- Off-screen direction hints (`<` and `>`) appear if waypoints are outside the field of view.

## HUD Card (Bottom Left)
Live telemetry block:
- Heading with cardinal direction
- Pitch / Yaw / Roll
- Zoom
- Timestamp (using app time zone setting)
- Coordinates in active display format (`LAT/LON`, `UTM`, or `MGRS`)

## Capture Controls
- `Shutter` (center bottom):
  - Photo mode: captures JPEG with embedded HUD text box.
  - Video mode: starts/stops recording and writes HUD overlay into video frames.
- `Recent preview` (bottom right in video mode and after capture): opens latest media in system viewer.
- `Mode bar` (bottom): `Photo`, `Video`, `Map`.

## Photo Behavior
- JPEG output with EXIF location metadata when location is available.
- HUD text box is embedded onto the saved image.

## Video Behavior
- Video includes live-updating HUD overlay burned into frames.
- Video receives location metadata when available.
- Resolution/FPS fallbacks are checked and surfaced via save messages.

## Additional Screenshots
### Video idle
![Camera Video Idle](./screenshots/camera_video_idle.png)

### Video recording
![Camera Video Recording](./screenshots/camera_video_recording.png)
