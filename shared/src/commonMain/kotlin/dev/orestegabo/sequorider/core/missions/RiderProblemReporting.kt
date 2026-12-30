package dev.orestegabo.sequorider.core.missions

import dev.orestegabo.sequorider.core.network.RiderActionNeedsRetryException
import dev.orestegabo.sequorider.core.network.riderAccessDenied
import dev.orestegabo.sequorider.core.network.riderRequest
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.RiderProblemDraft
import dev.orestegabo.sequorider.model.RiderProblemReceipt
import dev.orestegabo.sequorider.model.RiderProblemReport

internal fun RiderMission.fieldProblemReport(draft: RiderProblemDraft): RiderProblemReport = RiderProblemReport(
    draft = draft.copy(note = draft.note?.trim()?.takeIf(String::isNotBlank)),
    idempotencyKey = "$id-problem-${updatedAt ?: status.name}",
    expectedUpdatedAt = updatedAt,
)

internal sealed interface RiderProblemReportResult {
    data class Active(val mission: RiderMission) : RiderProblemReportResult
    data class Receipt(val receipt: RiderProblemReceipt) : RiderProblemReportResult
}

internal suspend fun RiderMissionRepository.reportProblemWithReadback(
    mission: RiderMission,
    report: RiderProblemReport,
): RiderProblemReportResult {
    val submitted = riderRequest { reportProblem(mission.id, report) }
    submitted.getOrNull()?.takeIf {
        it.id == mission.id && !it.courierId.isNullOrBlank() && it.courierId == mission.courierId && it.status == MissionStatus.PROBLEM_REPORTED
    }?.takeIf {
        report.draft.matchesRecordedReport(it.incident?.photoAttached == true, it.incident?.requestParcelTransfer == true)
    }
        ?.let { return RiderProblemReportResult.Active(it) }

    val receipt = riderRequest { getProblemReceipt(mission.id, report.idempotencyKey) }.getOrNull()
    if (receipt != null && report.draft.matchesRecordedReport(receipt.photoAttached, receipt.requestParcelTransfer)) {
        return RiderProblemReportResult.Receipt(receipt)
    }

    val failure = submitted.exceptionOrNull()
    val statusCode = (failure as? RiderMissionApiException)?.statusCode
    val rejected = statusCode != null && statusCode in 400..499 && statusCode != 408
    if (failure != null && (rejected || riderAccessDenied(failure) || failure is RiderActionNeedsRetryException)) {
        throw failure
    }
    throw RiderProblemUnconfirmedException(failure)
}

internal fun RiderProblemDraft.matchesRecordedReport(photoAttached: Boolean, transferRequested: Boolean): Boolean =
    (photo == null || photoAttached) && (!requestParcelTransfer || transferRequested)

internal class RiderProblemUnconfirmedException(cause: Throwable?) : Exception("The problem report was not confirmed.", cause)
