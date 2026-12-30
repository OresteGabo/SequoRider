package dev.orestegabo.sequorider.model

import kotlinx.serialization.Serializable

data class RiderPayoutAccountState(
    val verifiedAccount: RiderPayoutAccount? = null,
    val latestRequest: RiderPayoutAccount? = null,
)

data class RiderPayoutAccount(
    val id: String,
    val provider: RiderPayoutAccountProvider,
    val phoneNumber: String,
    val accountHolderName: String,
    val status: RiderPayoutAccountStatus,
    val submittedAt: String,
    val reviewedAt: String? = null,
    val reason: String? = null,
)

@Serializable
enum class RiderPayoutAccountProvider {
    YAS_TOGO,
    MOOV_AFRICA,
}

@Serializable
enum class RiderPayoutAccountStatus {
    PENDING,
    VERIFIED,
    REJECTED,
}

fun normalizeRiderPayoutPhone(value: String): String? {
    val digits = value.trim().filterNot { it == ' ' || it == '-' }.removePrefix("+228")
    if (digits.length != 8 || digits.any { it !in '0'..'9' }) return null
    return "+228$digits"
}
