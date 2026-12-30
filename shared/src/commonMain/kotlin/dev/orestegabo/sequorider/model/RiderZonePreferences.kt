package dev.orestegabo.sequorider.model

import kotlinx.serialization.Serializable

@Serializable
data class RiderDeliveryZone(val id: String, val name: String, val neighborhoods: List<String>)

@Serializable
data class RiderZonePreferences(
    val zones: List<RiderDeliveryZone>,
    val disabledZoneIds: Set<String>,
    val version: Long,
) {
    init {
        require(version >= 0L) { "Zone preference version must be non-negative." }
        val knownZoneIds = zones.mapTo(mutableSetOf()) { it.id }
        require(knownZoneIds.size == zones.size && zones.none { it.id.isBlank() || it.name.isBlank() }) {
            "Each delivery zone needs a unique identifier and a name."
        }
        require(knownZoneIds.containsAll(disabledZoneIds)) { "Zone preferences reference an unavailable delivery zone." }
    }
}
