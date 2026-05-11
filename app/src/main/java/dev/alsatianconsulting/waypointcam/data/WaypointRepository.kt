package dev.alsatianconsulting.waypointcam.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.waypointStore by preferencesDataStore(name = "waypointcam_waypoints")

class WaypointRepository(private val context: Context) {

    private object Keys {
        val WAYPOINTS_JSON = stringPreferencesKey("waypoints_json")
        val PHOTO_POINTS_JSON = stringPreferencesKey("photo_points_json")
    }

    val waypointFlow: Flow<List<Waypoint>> = context.waypointStore.data.map {
        parseWaypoints(it[Keys.WAYPOINTS_JSON])
    }

    val photoPointsFlow: Flow<List<PhotoPoint>> = context.waypointStore.data.map {
        parsePhotoPoints(it[Keys.PHOTO_POINTS_JSON])
    }

    suspend fun addWaypoint(waypoint: Waypoint) {
        val updated = waypointFlowValue() + waypoint
        writeWaypoints(updated)
    }

    suspend fun addWaypoints(waypoints: List<Waypoint>) {
        if (waypoints.isEmpty()) return
        val updated = waypointFlowValue() + waypoints
        writeWaypoints(updated.distinctBy { it.id })
    }

    suspend fun replaceWaypoints(waypoints: List<Waypoint>) {
        writeWaypoints(waypoints)
    }

    suspend fun renameWaypoint(waypointId: String, newLabel: String) {
        val trimmed = newLabel.trim()
        if (trimmed.isBlank()) return
        val updated = waypointFlowValue().map { waypoint ->
            if (waypoint.id == waypointId) {
                waypoint.copy(label = trimmed)
            } else {
                waypoint
            }
        }
        writeWaypoints(updated)
    }

    suspend fun updateWaypoint(waypointId: String, newLabel: String, lat: Double, lon: Double) {
        val trimmed = newLabel.trim()
        if (trimmed.isBlank()) return
        if (!lat.isFinite() || !lon.isFinite()) return
        val updated = waypointFlowValue().map { waypoint ->
            if (waypoint.id == waypointId) {
                waypoint.copy(label = trimmed, lat = lat, lon = lon)
            } else {
                waypoint
            }
        }
        writeWaypoints(updated)
    }

    suspend fun deleteWaypoint(waypointId: String) {
        val updated = waypointFlowValue().filterNot { it.id == waypointId }
        writeWaypoints(updated)
    }

    suspend fun clearWaypoints() {
        writeWaypoints(emptyList())
    }

    suspend fun addPhotoPoint(photoPoint: PhotoPoint) {
        val updated = photoPointsFlowValue() + photoPoint
        writePhotoPoints(updated)
    }

    suspend fun replacePhotoPoints(photoPoints: List<PhotoPoint>) {
        writePhotoPoints(photoPoints)
    }

    suspend fun deletePhotoPoint(photoPointId: String) {
        val updated = photoPointsFlowValue().filterNot { it.id == photoPointId }
        writePhotoPoints(updated)
    }

    private suspend fun waypointFlowValue(): List<Waypoint> {
        return context.waypointStore.data.map {
            parseWaypoints(it[Keys.WAYPOINTS_JSON])
        }.first()
    }

    private suspend fun photoPointsFlowValue(): List<PhotoPoint> {
        return context.waypointStore.data.map {
            parsePhotoPoints(it[Keys.PHOTO_POINTS_JSON])
        }.first()
    }

    private suspend fun writeWaypoints(waypoints: List<Waypoint>) {
        context.waypointStore.edit {
            it[Keys.WAYPOINTS_JSON] = JSONArray().apply {
                waypoints.forEach { wp ->
                    put(
                        JSONObject()
                            .put("id", wp.id)
                            .put("label", wp.label)
                            .put("lat", wp.lat)
                            .put("lon", wp.lon)
                            .put("source", wp.source)
                            .put("createdAt", wp.createdAt)
                    )
                }
            }.toString()
        }
    }

    private suspend fun writePhotoPoints(photoPoints: List<PhotoPoint>) {
        context.waypointStore.edit {
            it[Keys.PHOTO_POINTS_JSON] = JSONArray().apply {
                photoPoints.forEach { p ->
                    put(
                        JSONObject()
                            .put("id", p.id)
                            .put("uri", p.uri)
                            .put("label", p.label)
                            .put("lat", p.lat)
                            .put("lon", p.lon)
                            .put("headingDeg", p.headingDeg)
                            .put("createdAt", p.createdAt)
                            .put("mediaType", p.mediaType.name)
                    )
                }
            }.toString()
        }
    }

    private fun parseWaypoints(json: String?): List<Waypoint> {
        if (json.isNullOrBlank()) return emptyList()
        val arr = runCatching { JSONArray(json) }.getOrElse { return emptyList() }
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    Waypoint(
                        id = obj.optString("id", "wp_$i"),
                        label = obj.optString("label", "Waypoint ${i + 1}"),
                        lat = obj.optDouble("lat", Double.NaN),
                        lon = obj.optDouble("lon", Double.NaN),
                        source = obj.optString("source", "manual"),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        }.filter { it.lat.isFinite() && it.lon.isFinite() }
    }

    private fun parsePhotoPoints(json: String?): List<PhotoPoint> {
        if (json.isNullOrBlank()) return emptyList()
        val arr = runCatching { JSONArray(json) }.getOrElse { return emptyList() }
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    PhotoPoint(
                        id = obj.optString("id", "photo_$i"),
                        uri = obj.optString("uri", ""),
                        label = obj.optString("label", "Photo ${i + 1}"),
                        lat = obj.optDouble("lat", Double.NaN),
                        lon = obj.optDouble("lon", Double.NaN),
                        headingDeg = obj.optDouble("headingDeg", 0.0),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        mediaType = runCatching {
                            MediaPointType.valueOf(
                                obj.optString("mediaType", MediaPointType.PHOTO.name)
                            )
                        }.getOrDefault(MediaPointType.PHOTO)
                    )
                )
            }
        }.filter { it.lat.isFinite() && it.lon.isFinite() && it.uri.isNotBlank() }
    }
}
