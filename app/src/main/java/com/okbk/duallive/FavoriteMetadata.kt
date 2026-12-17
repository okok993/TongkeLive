package com.okbk.duallive

import org.json.JSONArray
import org.json.JSONObject

data class FavoriteRoom(
    val id: String,
    val platform: String,
    val room: String,
    val label: String,
    val streamerName: String? = null,
    val streamTitle: String? = null
) {
    internal fun withMetadata(metadata: RoomMetadata) = copy(
        streamerName = metadata.streamerName ?: streamerName,
        streamTitle = metadata.streamTitle ?: streamTitle
    )
}

internal data class RoomMetadata(val streamerName: String? = null, val streamTitle: String? = null)

internal fun JSONObject.text(key: String): String? =
    (opt(key) as? String)?.trim()?.takeUnless { it.isEmpty() || it.equals("null", ignoreCase = true) }

internal object FavoriteJson {
    fun decode(raw: String): List<FavoriteRoom> {
        if (raw.isBlank()) return emptyList()
        return try {
            val entries = JSONArray(raw)
            (0 until entries.length()).mapNotNull { index ->
                val entry = entries.optJSONObject(index) ?: return@mapNotNull null
                val id = entry.text("id") ?: return@mapNotNull null
                val platform = entry.text("platform") ?: return@mapNotNull null
                val room = entry.text("room") ?: return@mapNotNull null
                val label = entry.text("label") ?: room
                // Older builds overwrote the fallback label with a possibly truncated title. Never
                // infer an anchor name from it (some historical titles even join nickname and title).
                val fallbackLabel = favoriteFallbackLabel(room)
                val migratedTitle = if (!entry.has("streamTitle") && platform != Platform.DIRECT.name) {
                    label.takeUnless { it == room || it == fallbackLabel }
                } else null
                FavoriteRoom(id, platform, room, label, entry.text("streamerName"), entry.text("streamTitle") ?: migratedTitle)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encode(favorites: List<FavoriteRoom>): String = JSONArray().apply {
        for (favorite in favorites) put(JSONObject()
            .put("id", favorite.id).put("platform", favorite.platform).put("room", favorite.room)
            .put("label", favorite.label).put("streamerName", favorite.streamerName ?: JSONObject.NULL)
            .put("streamTitle", favorite.streamTitle ?: JSONObject.NULL))
    }.toString()
}

internal fun favoriteFallbackLabel(room: String): String = if (room.length > 18) room.take(18) + "…" else room
