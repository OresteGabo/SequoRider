package dev.orestegabo.sequorider.core.payout

import dev.orestegabo.sequorider.model.DemoRiderData
import dev.orestegabo.sequorider.model.PayoutHistoryItem
import dev.orestegabo.sequorider.model.PayoutSummary
import dev.orestegabo.sequorider.model.PayoutStatus
import dev.orestegabo.sequorider.model.RiderPayoutAccountProvider
import dev.orestegabo.sequorider.model.RiderPayoutAccountState

interface RiderPayoutRepository {
    suspend fun summary(): PayoutSummary
    suspend fun history(): List<PayoutHistoryItem>
    suspend fun account(): RiderPayoutAccountState
    suspend fun submitAccount(
        provider: RiderPayoutAccountProvider,
        phoneNumber: String,
        accountHolderName: String,
        idempotencyKey: String,
    ): RiderPayoutAccountState
    fun close() {}
}

class DemoPayoutRepository : RiderPayoutRepository {
    override suspend fun summary(): PayoutSummary = DemoRiderData.payoutSummary
    override suspend fun history(): List<PayoutHistoryItem> = DemoRiderData.payoutHistory
    override suspend fun account(): RiderPayoutAccountState = RiderPayoutAccountState()

    override suspend fun submitAccount(
        provider: RiderPayoutAccountProvider,
        phoneNumber: String,
        accountHolderName: String,
        idempotencyKey: String,
    ): RiderPayoutAccountState = error("Receiving account changes require a signed-in rider.")
}

fun safePayoutFallbackSummary(): PayoutSummary =
    PayoutSummary(
        availableCfa = 0,
        pendingReviewCfa = 0,
        onHoldCfa = 0,
        lastPayoutCfa = 0,
        status = PayoutStatus.NotApplicable,
        payable = false,
        message = "Payout data is temporarily unavailable.",
    )
