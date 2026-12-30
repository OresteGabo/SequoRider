package dev.orestegabo.sequorider.ui.payout

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.orestegabo.sequorider.core.network.SequoApiException
import dev.orestegabo.sequorider.core.network.riderAccessDenied
import dev.orestegabo.sequorider.core.network.riderRequest
import dev.orestegabo.sequorider.core.payout.RiderPayoutRepository
import dev.orestegabo.sequorider.feature.settings.RiderSupportDialog
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.model.PayoutHistoryItem
import dev.orestegabo.sequorider.model.RiderPayoutAccount
import dev.orestegabo.sequorider.model.RiderPayoutAccountState
import dev.orestegabo.sequorider.ui.navigation.RiderBackHandler
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.launch

@OptIn(ExperimentalUuidApi::class)
@Composable
internal fun MobileMoneyFlow(
    repository: RiderPayoutRepository,
    offline: Boolean,
    onClose: () -> Unit,
    onProfile: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    var reload by remember(repository) { mutableStateOf(0) }
    var read by remember(repository, reload, offline) { mutableStateOf<Result<RiderPayoutAccountState>?>(null) }
    var editing by remember(repository) { mutableStateOf(false) }
    var initial by remember(repository) { mutableStateOf<RiderPayoutAccount?>(null) }
    var submitting by remember(repository) { mutableStateOf(false) }
    var failure by remember(repository) { mutableStateOf<Throwable?>(null) }
    var attempt by remember(repository) { mutableStateOf<Pair<MobileMoneyDraft, String>?>(null) }
    var supportOpen by remember(repository) { mutableStateOf(false) }
    var historyOpen by remember(repository) { mutableStateOf(false) }
    val state = read?.getOrNull()

    LaunchedEffect(lifecycle, repository, reload, offline) {
        if (!offline) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                if (!editing) {
                    read = null
                    read = riderRequest { repository.account() }
                }
            }
        }
    }

    fun closeForm() {
        editing = false
        initial = null
        attempt = null
        failure = null
    }

    fun goBack() {
        if (editing) {
            closeForm()
            reload++
        } else {
            onClose()
        }
    }

    RiderBackHandler(enabled = !submitting && !supportOpen && !historyOpen, onBack = ::goBack)
    if (editing) {
        val submitError = failure?.let { problem ->
            when {
                riderAccessDenied(problem) -> appText(RiderText.PayoutAccessDenied)
                (problem as? SequoApiException)?.statusCode == 400 -> earningsText(
                    "Check the number and account holder name, then try again.",
                    "Vérifiez le numéro et le nom du titulaire, puis réessayez.",
                )
                else -> earningsText(
                    "We couldn’t confirm your request. Try again or go back to check its status.",
                    "Nous n’avons pas pu confirmer votre demande. Réessayez ou revenez en arrière pour consulter son statut.",
                )
            }
        }
        MobileMoneyForm(
            initial = initial,
            busy = submitting,
            canSubmit = !offline,
            error = if (offline) appText(RiderText.PayoutNoConnection) else submitError,
            onChange = { failure = null },
            onBack = ::goBack,
            onSupport = { supportOpen = true },
            onSubmit = { draft ->
                if (!offline && !submitting) {
                    val idempotencyKey = attempt?.takeIf { it.first == draft }?.second
                        ?: Uuid.random().toString().also { attempt = draft to it }
                    submitting = true
                    failure = null
                    scope.launch {
                        try {
                            riderRequest {
                                repository.submitAccount(
                                    provider = draft.provider,
                                    phoneNumber = draft.phoneNumber,
                                    accountHolderName = draft.accountHolderName,
                                    idempotencyKey = idempotencyKey,
                                )
                            }.onSuccess {
                                read = Result.success(it)
                                closeForm()
                            }.onFailure { failure = it }
                        } finally {
                            submitting = false
                        }
                    }
                }
            },
            modifier = modifier,
        )
    } else {
        MobileMoneyScreen(
            state = state,
            loading = read == null && !offline,
            error = when {
                offline -> appText(RiderText.PayoutNoConnection)
                read?.exceptionOrNull()?.let(::riderAccessDenied) == true -> appText(RiderText.PayoutAccessDenied)
                read?.isFailure == true -> earningsText(
                    "Couldn’t load your Mobile Money account. Try again shortly.",
                    "Impossible de charger votre compte Mobile Money. Réessayez dans un instant.",
                )
                else -> null
            },
            onRetry = { reload++ },
            onEdit = {
                initial = state?.latestRequest ?: state?.verifiedAccount
                editing = true
            },
            onClose = onClose,
            onProfile = onProfile,
            onSupport = { supportOpen = true },
            onEarningsRecords = { historyOpen = true },
            modifier = modifier,
        )
    }
    if (supportOpen) RiderSupportDialog(onClose = { supportOpen = false })
    if (historyOpen) RiderEarningsRecords(repository, offline, onDismiss = { historyOpen = false })
}

@Composable
internal fun RiderEarningsRecords(
    repository: RiderPayoutRepository,
    offline: Boolean,
    onDismiss: () -> Unit,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var retry by remember(repository) { mutableStateOf(0) }
    var result by remember(repository, retry, offline) { mutableStateOf<Result<List<PayoutHistoryItem>>?>(null) }
    LaunchedEffect(lifecycle, repository, retry, offline) {
        if (!offline) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                result = null
                result = riderRequest { repository.history() }
            }
        }
    }
    RiderEarningsLedger(
        records = result?.getOrNull().orEmpty().recordedPayEntries().distinctBy { it.id },
        onDismiss = onDismiss,
        isLoading = result == null && !offline,
        readError = when {
            offline -> RiderText.PayoutNoConnection
            result?.exceptionOrNull()?.let(::riderAccessDenied) == true -> RiderText.PayoutAccessDenied
            result?.isFailure == true -> RiderText.PayoutOffline
            else -> null
        },
        onRetry = { retry++ },
    )
}
