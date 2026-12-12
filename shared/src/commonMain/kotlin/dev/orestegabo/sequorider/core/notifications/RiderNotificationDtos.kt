package dev.orestegabo.sequorider.core.notifications

import dev.orestegabo.sequorider.model.RiderNotification
import dev.orestegabo.sequorider.model.RiderNotificationEventType
import dev.orestegabo.sequorider.model.RiderNotificationMissionTarget
import dev.orestegabo.sequorider.model.RiderNotificationPreference
import dev.orestegabo.sequorider.model.RiderNotificationPreferenceEventType
import dev.orestegabo.sequorider.model.RiderNotificationSeverity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

internal const val SequoRiderAppFamily = "SEQUO_RIDER"

@Serializable
data class RegisterRiderFcmTokenRequestDto(
    val deviceId: String,
    val fcmToken: String,
    val appFamily: String = SequoRiderAppFamily,
    val platform: String,
    val appVersion: String? = null,
    val locale: String? = null,
    val timezone: String? = null,
)

@Serializable
data class RiderDeviceFcmTokenResponseDto(
    val id: String,
    val deviceId: String,
    val appFamily: String,
    val platform: String,
    val status: String,
    val appVersion: String? = null,
    val locale: String? = null,
    val timezone: String? = null,
    val lastSeenAt: String? = null,
)

@Serializable
data class RiderNotificationMessageDto(
    val id: String,
    val eventId: String,
    val recipientUserId: String,
    val appFamily: String,
    val eventType: String,
    val severity: String,
    val title: String,
    val body: String,
    val actionUrl: String? = null,
    val payload: String? = null,
    val readAt: String? = null,
    val archivedAt: String? = null,
    val createdAt: String,
    val deliveries: List<RiderNotificationDeliveryDto>? = null,
)

@Serializable
data class RiderNotificationDeliveryDto(val channel: String)

@Serializable
data class SaveRiderNotificationPreferenceRequestDto(
    val eventType: String,
    val pushEnabled: Boolean,
    val inAppEnabled: Boolean,
    val smsEnabled: Boolean,
    val quietHoursStart: String? = null,
    val quietHoursEnd: String? = null,
)

@Serializable
data class RiderNotificationPreferenceDto(
    val id: String? = null,
    val appFamily: String = SequoRiderAppFamily,
    val eventType: String = "ALL",
    val pushEnabled: Boolean = true,
    val inAppEnabled: Boolean = true,
    val smsEnabled: Boolean = false,
    val quietHoursStart: String? = null,
    val quietHoursEnd: String? = null,
)

fun RiderNotificationMessageDto.toDomain(): RiderNotification =
    RiderNotification(
        id = id,
        eventId = eventId,
        appFamily = appFamily,
        eventType = eventType.toRiderNotificationEventType(),
        severity = severity.toRiderNotificationSeverity(),
        title = title,
        body = body,
        actionUrl = actionUrl,
        readAt = readAt,
        archivedAt = archivedAt,
        createdAt = createdAt,
        missionTarget = missionTarget(),
        deliveredInApp = deliveries?.any { it.channel == "IN_APP" } ?: true,
    )

private val riderMissionLink = Regex("sequo://rider/missions/([A-Za-z0-9][A-Za-z0-9._:-]{0,127})")

private fun RiderNotificationMessageDto.missionTarget(): RiderNotificationMissionTarget? {
    if (appFamily != SequoRiderAppFamily) return null
    val missionId = actionUrl?.let(riderMissionLink::matchEntire)?.groupValues?.get(1) ?: return null
    val details = payload?.let { runCatching { Json.parseToJsonElement(it) as? JsonObject }.getOrNull() } ?: return null
    val suppliedId = details["missionId"] as? JsonPrimitive ?: return null
    if (!suppliedId.isString || suppliedId.content != missionId) return null
    return when (eventType.toRiderNotificationEventType()) {
        RiderNotificationEventType.RIDER_MISSION_OFFERED -> {
            val attempt = (details["offerAttempt"] as? JsonPrimitive)?.longOrNull?.takeIf { it > 0 } ?: return null
            RiderNotificationMissionTarget(missionId, attempt)
        }
        RiderNotificationEventType.RIDER_MISSION_UPDATED,
        RiderNotificationEventType.DELIVERY_PROBLEM_REPORTED -> RiderNotificationMissionTarget(missionId)
        else -> null
    }
}

fun RiderNotificationPreferenceDto.toDomain(): RiderNotificationPreference =
    RiderNotificationPreference(
        id = id,
        appFamily = appFamily,
        eventType = eventType.toRiderNotificationPreferenceEventType(),
        pushEnabled = pushEnabled,
        inAppEnabled = inAppEnabled,
        smsEnabled = smsEnabled,
        quietHoursStart = quietHoursStart,
        quietHoursEnd = quietHoursEnd,
    )

fun RiderNotificationPreference.toDto(): SaveRiderNotificationPreferenceRequestDto =
    SaveRiderNotificationPreferenceRequestDto(
        eventType = eventType.name,
        pushEnabled = pushEnabled,
        inAppEnabled = inAppEnabled,
        smsEnabled = smsEnabled,
        quietHoursStart = quietHoursStart,
        quietHoursEnd = quietHoursEnd,
    )

private fun String.toRiderNotificationEventType(): RiderNotificationEventType =
    runCatching { RiderNotificationEventType.valueOf(uppercase()) }
        .getOrDefault(RiderNotificationEventType.OTHER)

private fun String.toRiderNotificationSeverity(): RiderNotificationSeverity =
    runCatching { RiderNotificationSeverity.valueOf(uppercase()) }
        .getOrDefault(RiderNotificationSeverity.INFO)

private fun String.toRiderNotificationPreferenceEventType(): RiderNotificationPreferenceEventType =
    runCatching { RiderNotificationPreferenceEventType.valueOf(uppercase()) }
        .getOrDefault(RiderNotificationPreferenceEventType.ALL)
