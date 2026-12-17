package com.okbk.duallive

/** One selectable quality returned by the live-room link/API. */
data class StreamQuality(
    val id: String,
    val label: String,
    val note: String? = null,
    val enabled: Boolean = true
)

/** Picks a quality: explicit user choice first, otherwise the global preference. Lists are ordered high → low. */
object QualitySelector {
    fun pick(qualities: List<StreamQuality>, preferredId: String?, preference: String): StreamQuality? {
        if (qualities.isEmpty()) return null
        if (preferredId != null) {
            qualities.firstOrNull { it.id == preferredId && it.enabled }?.let { return it }
        }
        val enabled = qualities.filter { it.enabled }
        if (enabled.isEmpty()) return qualities.firstOrNull()
        return when (preference.uppercase()) {
            "LOW" -> enabled.last()
            "MEDIUM" -> enabled[enabled.size / 2]
            else -> enabled.first()
        }
    }
}
