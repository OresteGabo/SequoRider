package dev.orestegabo.sequorider.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.orestegabo.sequorider.core.application.RiderApplicationApi
import dev.orestegabo.sequorider.core.application.RiderApplicationReply
import dev.orestegabo.sequorider.core.application.RiderApplicationRequest
import dev.orestegabo.sequorider.core.application.RiderApplicationResponse
import dev.orestegabo.sequorider.core.application.RiderVerificationMethod
import dev.orestegabo.sequorider.core.application.RiderVerificationMethodRequest
import dev.orestegabo.sequorider.core.auth.AuthApiClient
import dev.orestegabo.sequorider.core.auth.AuthApiException
import dev.orestegabo.sequorider.core.auth.AuthRepository
import dev.orestegabo.sequorider.core.auth.AuthUserMessage
import dev.orestegabo.sequorider.core.auth.CurrentUser
import dev.orestegabo.sequorider.core.auth.hasRiderAccess
import dev.orestegabo.sequorider.core.auth.GoogleSignInFailureReason
import dev.orestegabo.sequorider.core.auth.GoogleSignInResult
import dev.orestegabo.sequorider.core.auth.SecureSessionCache
import dev.orestegabo.sequorider.core.auth.rememberAuthDeviceId
import dev.orestegabo.sequorider.core.auth.rememberAuthSessionStore
import dev.orestegabo.sequorider.core.auth.rememberSecureTokenStorage
import dev.orestegabo.sequorider.core.missions.DemoMissionRepository
import dev.orestegabo.sequorider.core.missions.RiderDeliveryOutbox
import dev.orestegabo.sequorider.core.missions.RiderOfflineAction
import dev.orestegabo.sequorider.core.missions.RiderOfflineActionKind
import dev.orestegabo.sequorider.core.missions.RiderOfflineActionPhase
import dev.orestegabo.sequorider.core.missions.RiderOfflineInput
import dev.orestegabo.sequorider.core.missions.RiderOfflineSyncResult
import dev.orestegabo.sequorider.core.missions.matchesRecordedReport
import dev.orestegabo.sequorider.core.missions.offlineAction
import dev.orestegabo.sequorider.core.missions.rememberRiderOfflineActionStore
import dev.orestegabo.sequorider.core.missions.syncOfflineAction
import dev.orestegabo.sequorider.core.missions.NetworkRiderMissionRepository
import dev.orestegabo.sequorider.core.missions.RiderMissionApiClient
import dev.orestegabo.sequorider.core.missions.RiderMissionApiException
import dev.orestegabo.sequorider.core.missions.RiderDeliveryUnconfirmedException
import dev.orestegabo.sequorider.core.missions.RiderRelayDepositUnconfirmedException
import dev.orestegabo.sequorider.core.missions.RiderProblemReportResult
import dev.orestegabo.sequorider.core.missions.RiderProblemUnconfirmedException
import dev.orestegabo.sequorider.core.missions.RiderOfferAcceptance
import dev.orestegabo.sequorider.core.missions.RiderPickupUnconfirmedException
import dev.orestegabo.sequorider.core.missions.matchesRouteScope
import dev.orestegabo.sequorider.core.missions.routeSummaryFor
import dev.orestegabo.sequorider.core.missions.acceptWithReadback
import dev.orestegabo.sequorider.core.missions.completePickupWithReadback
import dev.orestegabo.sequorider.core.missions.completeCustomerDeliveryWithReadback
import dev.orestegabo.sequorider.core.missions.completeRelayDepositWithReadback
import dev.orestegabo.sequorider.core.missions.fieldProblemReport
import dev.orestegabo.sequorider.core.missions.reportProblemWithReadback
import dev.orestegabo.sequorider.core.missions.confirmsAcceptance
import dev.orestegabo.sequorider.core.missions.expectedMerchantPickupCount
import dev.orestegabo.sequorider.core.notifications.DemoRiderNotificationsRepository
import dev.orestegabo.sequorider.core.notifications.NetworkRiderNotificationsRepository
import dev.orestegabo.sequorider.core.notifications.RiderNotificationsApiClient
import dev.orestegabo.sequorider.core.notifications.RiderNotificationsRepository
import dev.orestegabo.sequorider.core.notifications.inboxMayHaveUnreadNotifications
import dev.orestegabo.sequorider.core.payout.DemoPayoutRepository
import dev.orestegabo.sequorider.core.payout.NetworkRiderPayoutRepository
import dev.orestegabo.sequorider.core.payout.RiderPayoutApiClient
import dev.orestegabo.sequorider.core.zones.RiderZonePreferencesApiClient
import dev.orestegabo.sequorider.core.network.NetworkConfig
import dev.orestegabo.sequorider.core.network.SequoApiException
import dev.orestegabo.sequorider.core.network.RiderActionNeedsRetryException
import dev.orestegabo.sequorider.core.network.defaultNetworkJson
import dev.orestegabo.sequorider.model.PayoutSummary
import dev.orestegabo.sequorider.feature.auth.ReturningRider
import dev.orestegabo.sequorider.feature.auth.RiderApplicantDraft
import dev.orestegabo.sequorider.feature.auth.RiderApplicantProgress
import dev.orestegabo.sequorider.feature.auth.RiderApplicantReplyProblem
import dev.orestegabo.sequorider.feature.auth.RiderApplicantScreen
import dev.orestegabo.sequorider.feature.auth.RiderApplicantStage
import dev.orestegabo.sequorider.feature.auth.RiderAuthScreen
import dev.orestegabo.sequorider.feature.auth.rememberRiderSignInHint
import dev.orestegabo.sequorider.feature.settings.AccountSettingsScreen
import dev.orestegabo.sequorider.feature.settings.RiderSupportDialog
import dev.orestegabo.sequorider.feature.settings.rememberRiderLanguagePreferences
import dev.orestegabo.sequorider.feature.settings.AppLanguage
import dev.orestegabo.sequorider.feature.settings.LocalAppLanguage
import dev.orestegabo.sequorider.feature.settings.LocalRiderNavigation
import dev.orestegabo.sequorider.feature.settings.RiderDisplaySettingsScreen
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.feature.settings.missionModeText
import dev.orestegabo.sequorider.feature.settings.workStatusText
import dev.orestegabo.sequorider.model.DemoRiderData
import dev.orestegabo.sequorider.model.MissionDestinationType
import dev.orestegabo.sequorider.model.MissionServiceType
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.ProofRequirement
import dev.orestegabo.sequorider.model.PayoutHistoryItem
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.RiderProblemDraft
import dev.orestegabo.sequorider.model.RiderProblemReceipt
import dev.orestegabo.sequorider.model.RiderProblemReason
import dev.orestegabo.sequorider.model.RiderProblemReport
import dev.orestegabo.sequorider.model.RiderReleasedAssignment
import dev.orestegabo.sequorider.model.RiderNotification
import dev.orestegabo.sequorider.model.RiderNotificationPreference
import dev.orestegabo.sequorider.model.RiderNotificationPreferenceEventType
import dev.orestegabo.sequorider.model.RiderSection
import dev.orestegabo.sequorider.model.RiderWorkAvailability
import dev.orestegabo.sequorider.model.RiderWorkBlockReason
import dev.orestegabo.sequorider.model.isInProgress
import dev.orestegabo.sequorider.model.hasRecordedRelayDeposit
import dev.orestegabo.sequorider.ui.chrome.RiderBottomBar
import dev.orestegabo.sequorider.ui.chrome.RiderBottomBarAppearance
import dev.orestegabo.sequorider.ui.chrome.RiderHomeTopBar
import dev.orestegabo.sequorider.ui.chrome.RiderTopBar
import dev.orestegabo.sequorider.ui.chrome.RiderWorkspaceMenu
import dev.orestegabo.sequorider.ui.chrome.RiderWorkspaceTopBar
import dev.orestegabo.sequorider.ui.chrome.label
import dev.orestegabo.sequorider.ui.history.HistoryScreen
import dev.orestegabo.sequorider.ui.history.historyEntries
import dev.orestegabo.sequorider.ui.home.RiderHomeScreen
import dev.orestegabo.sequorider.ui.home.RiderHomeStatus
import dev.orestegabo.sequorider.ui.home.riderHomeOverview
import dev.orestegabo.sequorider.ui.missions.CoursesTab
import dev.orestegabo.sequorider.ui.missions.CoursesTabs
import dev.orestegabo.sequorider.ui.missions.MissionOfferScreen
import dev.orestegabo.sequorider.ui.missions.MissionsScreen
import dev.orestegabo.sequorider.ui.navigation.RiderBackHandler
import dev.orestegabo.sequorider.ui.notifications.RiderNotificationsScreen
import dev.orestegabo.sequorider.ui.navigation.riderBackDestination
import dev.orestegabo.sequorider.ui.navigation.pilot.RiderOfflinePilotScreen
import dev.orestegabo.sequorider.ui.payout.MobileMoneyFlow
import dev.orestegabo.sequorider.ui.payout.PayoutScreen
import dev.orestegabo.sequorider.ui.payout.RiderEarningsRecords
import dev.orestegabo.sequorider.ui.payout.RiderWithdrawalScreen
import dev.orestegabo.sequorider.ui.payout.RiderWithdrawalStatusScreen
import dev.orestegabo.sequorider.ui.route.ActiveRouteScreen
import dev.orestegabo.sequorider.ui.route.HomeDeliveryProofScreen
import dev.orestegabo.sequorider.ui.route.HomeDeliveryProofDraft
import dev.orestegabo.sequorider.ui.route.IncidentReportScreen
import dev.orestegabo.sequorider.ui.route.RiderRoadsideIncidentScreen
import dev.orestegabo.sequorider.ui.route.RiderOfflineOperationKind
import dev.orestegabo.sequorider.ui.route.RiderOfflineProofStatus
import dev.orestegabo.sequorider.ui.route.RiderOfflineRouteUi
import dev.orestegabo.sequorider.ui.route.riderMissionStep
import dev.orestegabo.sequorider.ui.route.problemReasons
import dev.orestegabo.sequorider.ui.zones.RiderDeliveryZonesFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.isActive
import dev.orestegabo.sequorider.core.network.riderWorkspaceScope
import dev.orestegabo.sequorider.core.network.riderRequest
import dev.orestegabo.sequorider.core.network.riderAccessDenied
import dev.orestegabo.sequorider.core.auth.DevelopmentRiderAccess
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import dev.orestegabo.sequorider.platform.rememberRiderActiveMissionStore
import dev.orestegabo.sequorider.platform.rememberRiderConnectivity
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalMaterial3Api::class, ExperimentalUuidApi::class)
@Composable
fun SequoRiderShell(
    onGoogleSignIn: suspend () -> GoogleSignInResult,
    onGoogleSignOut: suspend () -> Unit,
    modifier: Modifier = Modifier,
) {
    var currentSection by remember { mutableStateOf(RiderSection.Home) }
    val activeMissionStore = rememberRiderActiveMissionStore()
    val offlineActionStore = rememberRiderOfflineActionStore()
    val connectivity = rememberRiderConnectivity()
    val navigationOptions = LocalRiderNavigation.current.options
    val languagePreferences = rememberRiderLanguagePreferences()
    var language by remember(languagePreferences) { mutableStateOf(languagePreferences.load()) }
    val deviceId = rememberAuthDeviceId()
    val sessionStore = rememberAuthSessionStore()
    val secureTokenStorage = rememberSecureTokenStorage()
    val signInHint = rememberRiderSignInHint()
    var returningRider by remember(signInHint) { mutableStateOf<ReturningRider?>(null) }
    val authRepository = remember(deviceId, sessionStore, secureTokenStorage) {
        AuthRepository(
            authApiClient = AuthApiClient(deviceIdProvider = { deviceId }),
            sessionStore = sessionStore,
            secureSessionCache = SecureSessionCache(secureTokenStorage),
        )
    }
    DisposableEffect(authRepository) { onDispose(authRepository::close) }
    val scope = rememberCoroutineScope()
    var signedInUser by remember { mutableStateOf<CurrentUser?>(null) }
    var sessionOriginToken by remember { mutableStateOf<String?>(null) }
    var useLocalDemo by remember { mutableStateOf(false) }
    val courierWorkspace = useLocalDemo || signedInUser?.hasRiderAccess() == true
    val applicantUser = signedInUser?.takeUnless { courierWorkspace }
    val profile = if (useLocalDemo) DemoRiderData.profile.copy(availability = null) else dev.orestegabo.sequorider.model.RiderProfile(
        riderId = signedInUser?.id.orEmpty(),
        publicReference = signedInUser?.publicReference,
        displayName = signedInUser?.displayName.orEmpty(),
        fleetClass = null, availability = null, serviceZone = "", payoutProvider = null, kycApproved = null,
    )
    val riderSession = remember(authRepository, sessionOriginToken) { authRepository.requestSession(sessionOriginToken) }
    val applicationApi = remember(riderSession) { RiderApplicationApi(riderSession) }
    DisposableEffect(applicationApi) { onDispose(applicationApi::close) }
    var applicantProgress by remember(riderSession) { mutableStateOf<RiderApplicantProgress?>(null) }
    var applicantRefreshing by remember(riderSession) { mutableStateOf(false) }
    var applicantSubmitting by remember(riderSession) { mutableStateOf(false) }
    var applicantError by remember(riderSession) { mutableStateOf<RiderText?>(null) }
    var applicantVisitProblem by remember(riderSession) { mutableStateOf<RiderText?>(null) }
    var applicantReplyId by remember(riderSession) { mutableStateOf<String?>(null) }
    var applicantReplyFailure by remember(riderSession) { mutableStateOf<Pair<String, RiderApplicantReplyProblem>?>(null) }
    val missionRepository = remember(signedInUser, riderSession, useLocalDemo) {
        if (!useLocalDemo) {
            NetworkRiderMissionRepository(
                RiderMissionApiClient(riderSession),
            )
        } else {
            DemoMissionRepository()
        }
    }
    val payoutRepository = remember(signedInUser, riderSession, useLocalDemo) {
        if (!useLocalDemo) {
            NetworkRiderPayoutRepository(
                RiderPayoutApiClient(riderSession),
            )
        } else {
            DemoPayoutRepository()
        }
    }
    val notificationsRepository: RiderNotificationsRepository = remember(signedInUser, riderSession, useLocalDemo) {
        if (!useLocalDemo) {
            NetworkRiderNotificationsRepository(
                RiderNotificationsApiClient(riderSession),
            )
        } else {
            DemoRiderNotificationsRepository(DemoRiderData.notifications)
        }
    }
    val zonePreferencesApi = remember(riderSession, useLocalDemo) {
        if (useLocalDemo) null else RiderZonePreferencesApiClient(riderSession)
    }
    DisposableEffect(zonePreferencesApi) { onDispose { zonePreferencesApi?.close() } }
    val workspaceScope = remember(missionRepository, payoutRepository, notificationsRepository) { riderWorkspaceScope(scope) }
    DisposableEffect(workspaceScope) {
        onDispose {
            workspaceScope.cancel()
            missionRepository.close()
            payoutRepository.close()
            notificationsRepository.close()
        }
    }
    var missions by remember(signedInUser?.id, useLocalDemo) { mutableStateOf(if (useLocalDemo) DemoRiderData.missions else emptyList<RiderMission>()) }
    var workAvailability by remember(missionRepository) { mutableStateOf<RiderWorkAvailability?>(null) }
    var availabilityWriteInProgress by remember(missionRepository) { mutableStateOf(false) }
    var availabilityWriteFailed by remember(missionRepository) { mutableStateOf(false) }
    var availabilityRevision by remember(missionRepository) { mutableStateOf(0) }
    var offerOrigin by remember(missionRepository) { mutableStateOf(RiderSection.Missions) }
    var lastPresentedOffer by remember(missionRepository) { mutableStateOf<OfferSelection?>(null) }
    var expiredOffer by remember(missionRepository) { mutableStateOf<OfferSelection?>(null) }
    var historyOrigin by remember(missionRepository) { mutableStateOf(RiderSection.Home) }
    var zonesOpen by remember(missionRepository) { mutableStateOf(false) }
    var displaySettingsOpen by remember(missionRepository) { mutableStateOf(false) }
    var offlinePilotOpen by remember { mutableStateOf(false) }
    var homeSupportOpen by remember(missionRepository) { mutableStateOf(false) }
    var roadsideHelpOpen by remember(missionRepository) { mutableStateOf(false) }
    var coursesTab by remember(signedInUser?.id, useLocalDemo) { mutableStateOf(CoursesTab.InProgress) }
    var missionRefreshJob by remember(missionRepository) { mutableStateOf<Job?>(null) }
    var missionsLoading by remember(signedInUser?.id, useLocalDemo) { mutableStateOf(false) }
    var missionsAccessDenied by remember(signedInUser?.id, useLocalDemo) { mutableStateOf(false) }
    var missionsOffline by remember(signedInUser?.id, useLocalDemo) { mutableStateOf(false) }
    var networkAvailable by remember(missionRepository) { mutableStateOf<Boolean?>(null) }
    var missionListConfirmed by remember(missionRepository) { mutableStateOf(useLocalDemo) }
    var missionActionInProgressId by remember(signedInUser?.id, useLocalDemo) { mutableStateOf<String?>(null) }
    var missionActionError by remember(signedInUser?.id, useLocalDemo) { mutableStateOf<RiderText?>(null) }
    var missionActionStatus by remember(missionRepository) { mutableStateOf<RiderText?>(null) }
    var selectedMissionId by remember(missionRepository, activeMissionStore) {
        mutableStateOf(signedInUser?.id?.takeUnless { useLocalDemo }?.let(activeMissionStore::read))
    }
    var selectedOffer by remember(missionRepository) { mutableStateOf<OfferSelection?>(null) }
    var declinedOffer by remember(missionRepository) { mutableStateOf<DeclinedOffer?>(null) }
    var pendingAcceptance by remember(missionRepository) { mutableStateOf<OfferAcceptanceAttempt?>(null) }
    var pendingCancellation by remember(missionRepository) { mutableStateOf<MissionCancellationAttempt?>(null) }
    var trackedProblem by remember(missionRepository) { mutableStateOf<TrackedProblem?>(null) }
    var releasedAssignment by remember(missionRepository) { mutableStateOf<RiderReleasedAssignment?>(null) }
    val offlineOutbox = remember(missionRepository, offlineActionStore) {
        signedInUser?.id?.takeIf { !useLocalDemo && courierWorkspace }
            ?.let { RiderDeliveryOutbox(it, offlineActionStore) }
    }
    var offlineLastRoute by remember(missionRepository) { mutableStateOf<LastConfirmedRiderRoute?>(null) }
    var offlineFailure by remember(missionRepository) { mutableStateOf<Pair<String, RiderText>?>(null) }
    var offlineManualRetry by remember(missionRepository) { mutableStateOf<String?>(null) }
    var offlineCorrection by remember(missionRepository) { mutableStateOf<String?>(null) }
    var offlineQueueLoadFailed by remember(missionRepository) { mutableStateOf(false) }
    var offlineRetryRevision by remember(missionRepository) { mutableStateOf(0) }
    var deliveryProof by remember(missionRepository) { mutableStateOf<DeliveryProofVisit?>(null) }
    val proofDraft = remember(deliveryProof?.missionId, deliveryProof?.courierId, deliveryProof?.pickupAt) {
        HomeDeliveryProofDraft()
    }
    var incidentVisit by remember(missionRepository) { mutableStateOf<IncidentReportVisit?>(null) }
    var detailRetry by remember(missionRepository) { mutableStateOf(0) }
    var detailReadNeedsRetry by remember(missionRepository) { mutableStateOf(false) }
    var payoutSummary by remember(signedInUser?.id, useLocalDemo) { mutableStateOf<PayoutSummary?>(if (useLocalDemo) DemoRiderData.payoutSummary else null) }
    var payoutHistory by remember(signedInUser?.id, useLocalDemo) { mutableStateOf(if (useLocalDemo) DemoRiderData.payoutHistory else emptyList<PayoutHistoryItem>()) }
    var payoutLoading by remember(signedInUser?.id, useLocalDemo) { mutableStateOf(false) }
    var payoutOffline by remember(signedInUser?.id, useLocalDemo) { mutableStateOf(false) }
    var payoutAccessDenied by remember(signedInUser?.id, useLocalDemo) { mutableStateOf(false) }
    var payoutRefresh by remember(signedInUser?.id, useLocalDemo) { mutableStateOf(0) }
    var withdrawalOpen by remember(payoutRepository) { mutableStateOf(false) }
    var mobileMoneyOpen by remember(payoutRepository) { mutableStateOf(false) }
    var notifications by remember(signedInUser?.id, useLocalDemo) { mutableStateOf(if (useLocalDemo) DemoRiderData.notifications else emptyList<RiderNotification>()) }
    var notificationPreference by remember(signedInUser?.id, useLocalDemo) { mutableStateOf(RiderNotificationPreference()) }
    var notificationRefreshJob by remember(notificationsRepository) { mutableStateOf<Job?>(null) }
    var notificationPreferenceLoaded by remember(notificationsRepository) { mutableStateOf(false) }
    var notificationWriteInProgress by remember(notificationsRepository) { mutableStateOf(false) }
    var notificationsLoading by remember(signedInUser?.id, useLocalDemo) { mutableStateOf(false) }
    var notificationsAccessDenied by remember(signedInUser?.id, useLocalDemo) { mutableStateOf(false) }
    var notificationsOffline by remember(signedInUser?.id, useLocalDemo) { mutableStateOf(false) }
    var notificationActionFailed by remember(signedInUser?.id, useLocalDemo) { mutableStateOf(false) }
    var notificationPreferenceSaved by remember(signedInUser?.id, useLocalDemo) { mutableStateOf(false) }
    var includeArchivedNotifications by remember(signedInUser?.id, useLocalDemo) { mutableStateOf(false) }
    var inboxOpen by remember(notificationsRepository) { mutableStateOf(false) }
    var authLoading by remember(authRepository) { mutableStateOf(true) }
    var authError by remember { mutableStateOf<RiderText?>(null) }
    var canRetrySavedSession by remember { mutableStateOf(false) }
    var fixtureAccess by remember(authRepository) { mutableStateOf(DevelopmentRiderAccess()) }

    fun exitAccount() {
        if (useLocalDemo) {
            useLocalDemo = false
            currentSection = RiderSection.Home
            return
        }
        if (authLoading) return

        authLoading = true
        authError = null
        canRetrySavedSession = false
        val signOutFromGoogle = signedInUser?.provider.equals("GOOGLE", ignoreCase = true)
        workspaceScope.cancel()
        offlineOutbox?.clearInputs()
        signedInUser = null
        sessionOriginToken = null
        currentSection = RiderSection.Home
        scope.launch {
            try {
                riderRequest { offlineOutbox?.clear() }
                riderRequest { authRepository.logout() }
                    .onFailure { authError = RiderText.AuthSignOutFailed }
                if (signOutFromGoogle) riderRequest { onGoogleSignOut() }
            } finally {
                authLoading = false
            }
        }
    }

    suspend fun openRiderWorkspace(user: CurrentUser) {
        val origin = authRepository.workspaceOrigin(user.id)
            ?: throw AuthApiException(401, AuthUserMessage.SessionRestoreFailed)
        currentCoroutineContext().ensureActive()
        sessionOriginToken = origin
        currentSection = if (user.hasRiderAccess() && activeMissionStore.read(user.id) != null) {
            RiderSection.ActiveRoute
        } else {
            RiderSection.Home
        }
        signedInUser = user
        canRetrySavedSession = false
    }

    fun refreshApplication(openWorkspace: Boolean = false) {
        if (applicantUser == null || applicantRefreshing || applicantSubmitting) return
        applicantRefreshing = true
        if (applicantProgress != null) applicantError = null
        workspaceScope.launch {
            try {
                riderRequest {
                    val status = applicationApi.status()
                    applicantProgress = status.toProgress()
                    applicantError = null
                    applicantReplyFailure = null
                    applicantVisitProblem = null
                    if (openWorkspace && status.canAccessRiderWorkspace) {
                        val user = authRepository.restoreSavedSession()
                        if (user?.hasRiderAccess() == true) openRiderWorkspace(user)
                        else applicantError = RiderText.ApplicantSignInAgain
                    }
                }.onFailure { applicantError = applicantStatusError(it) }
            } finally {
                applicantRefreshing = false
            }
        }
    }

    fun submitApplication(draft: RiderApplicantDraft) {
        if (applicantUser == null || applicantRefreshing || applicantSubmitting ||
            applicantProgress?.stage != RiderApplicantStage.NEW
        ) return
        applicantSubmitting = true
        applicantError = null
        workspaceScope.launch {
            try {
                val request = RiderApplicationRequest(
                    displayName = draft.displayName,
                    firstName = draft.firstName,
                    lastName = draft.lastName,
                    vehicleType = draft.vehicleType.name,
                    acknowledged = draft.acknowledged,
                )
                val submission = riderRequest { applicationApi.submit(request).toProgress() }
                submission.onSuccess { applicantProgress = it }.onFailure { error ->
                    applicantError = when (applicantStatusCode(error)) {
                        400, 422 -> RiderText.ApplicantCheckDetails
                        401, 403 -> RiderText.ApplicantSignInAgain
                        404, 405 -> RiderText.ApplicantServiceUnavailable
                        429 -> RiderText.ApplicantTryLater
                        else -> {
                            // Recover a saved application when the POST may have succeeded before its response was lost.
                            val observed = riderRequest { applicationApi.status().toProgress() }.getOrNull()
                            if (observed != null && (observed.stage != RiderApplicantStage.NEW || !observed.contactAvailable)) {
                                applicantProgress = observed
                                null
                            } else if (applicantStatusCode(error) in 500..599) {
                                RiderText.ApplicantServiceUnavailable
                            } else {
                                RiderText.ApplicantSubmitUnconfirmed
                            }
                        }
                    }
                }
            } finally {
                applicantSubmitting = false
            }
        }
    }

    fun changeVerificationMethod(siteId: String?) {
        val progress = applicantProgress ?: return
        val updatedAt = progress.updatedAt ?: return
        if (applicantUser == null || applicantRefreshing || applicantSubmitting ||
            progress.stage != RiderApplicantStage.PENDING || progress.inPersonVisit?.verifiedAt != null
        ) return
        val request = RiderVerificationMethodRequest(
            method = if (siteId == null) RiderVerificationMethod.IN_APP else RiderVerificationMethod.IN_PERSON,
            siteId = siteId,
            expectedApplicationUpdatedAt = updatedAt,
            idempotencyKey = Uuid.random().toString(),
        )
        applicantSubmitting = true
        applicantVisitProblem = null
        applicantError = null
        workspaceScope.launch {
            try {
                val result = riderRequest { applicationApi.setVerificationMethod(request).toProgress() }
                val errorCode = result.exceptionOrNull()?.let(::applicantStatusCode)
                val latest = result.getOrNull() ?: when (errorCode) {
                    0, 400, 409, 422, in 500..599 -> riderRequest { applicationApi.status().toProgress() }.getOrNull()
                    else -> null
                }
                if (latest != null) {
                    applicantProgress = latest
                    val currentVisit = latest.inPersonVisit
                    val choiceSaved = if (siteId == null) currentVisit == null
                        else currentVisit?.site?.id == siteId && currentVisit.siteAvailable
                    if (latest.stage != RiderApplicantStage.PENDING || choiceSaved) {
                        return@launch
                    }
                }
                applicantVisitProblem = when (errorCode) {
                    401, 403 -> RiderText.ApplicantSignInAgain
                    404, 405 -> RiderText.ApplicantServiceUnavailable
                    429 -> RiderText.ApplicantTryLater
                    400, 409, 422 -> RiderText.ApplicantVisitChanged
                    else -> RiderText.ApplicantVisitUnconfirmed
                }
            } finally {
                applicantSubmitting = false
            }
        }
    }

    fun replyToApplicationRequest(requestId: String, reply: RiderApplicationReply) {
        val progress = applicantProgress
        val request = progress?.reviewRequests?.firstOrNull { it.id == requestId }
        if (applicantUser == null || applicantRefreshing || applicantSubmitting ||
            progress?.stage != RiderApplicantStage.PENDING || request == null || request.respondedAt != null ||
            (request.attachmentRequired && reply.files.isEmpty()) ||
            (request.requiredPhotoKinds.isNotEmpty() && reply.files.size != request.requiredPhotoKinds.size)
        ) return
        applicantSubmitting = true
        applicantReplyId = requestId
        applicantReplyFailure = null
        applicantError = null
        workspaceScope.launch {
            try {
                val submission = riderRequest { applicationApi.respond(requestId, reply).toProgress() }
                val errorCode = submission.exceptionOrNull()?.let(::applicantStatusCode)
                val response = submission.getOrNull()
                val immediateProblem = when (errorCode) {
                    400, 422 -> RiderApplicantReplyProblem.Invalid
                    401, 403 -> RiderApplicantReplyProblem.SignInAgain
                    404, 405 -> RiderApplicantReplyProblem.Unavailable
                    413 -> RiderApplicantReplyProblem.TooLarge
                    415 -> RiderApplicantReplyProblem.Unsupported
                    429 -> RiderApplicantReplyProblem.Wait
                    else -> null
                }
                if (immediateProblem != null) {
                    applicantReplyFailure = requestId to immediateProblem
                    return@launch
                }

                // A failed response can follow a recorded reply. Check the same request before asking for a retry.
                val observed = response?.takeIf { it.recordsReply(requestId) }
                    ?: riderRequest { applicationApi.status().toProgress() }.getOrNull()
                if (observed != null) applicantProgress = observed
                if (observed?.recordsReply(requestId) == true || (observed != null && observed.stage != RiderApplicantStage.PENDING)) {
                    return@launch
                }
                applicantReplyFailure = requestId to if (errorCode == 409) {
                    RiderApplicantReplyProblem.Closed
                } else RiderApplicantReplyProblem.CannotConfirm
            } finally {
                applicantReplyId = null
                applicantSubmitting = false
            }
        }
    }

    suspend fun recordGoogleSignIn(email: String?) {
        returningRider = signInHint.rememberGoogle(email)
    }

    suspend fun restoreRiderWorkspace() {
        authError = null
        try {
            riderRequest {
                val savedUser = authRepository.restoreSavedSession()
                if (savedUser != null) {
                    openRiderWorkspace(savedUser)
                    // Users upgrading with a verified Google session can see the hint when they return.
                    if (returningRider == null && savedUser.provider.equals("GOOGLE", ignoreCase = true)) {
                        recordGoogleSignIn(savedUser.email)
                    }
                }
                canRetrySavedSession = false
            }.onFailure { error ->
                canRetrySavedSession = (error as? AuthApiException)?.statusCode !in setOf(401, 403, 404)
                authError = if (canRetrySavedSession) RiderText.AuthRestoreFailed else userFacingAuthError(error)
            }
        } finally {
            authLoading = false
        }
    }

    LaunchedEffect(authRepository, signInHint) {
        returningRider = signInHint.read()
        restoreRiderWorkspace()
    }

    LaunchedEffect(authRepository, workspaceScope) {
        authRepository.sessionEnd.collect { end ->
            if (end == null || end.originToken != sessionOriginToken) return@collect
            workspaceScope.cancel()
            authError = if (applicantUser != null) RiderText.ApplicantSignInAgain else authMessageText(end.message)
            canRetrySavedSession = false
            signedInUser = null
            sessionOriginToken = null
            currentSection = RiderSection.Home
        }
    }

    LaunchedEffect(authRepository) {
        riderRequest { authRepository.developmentAccess() }.onSuccess { fixtureAccess = it }
    }

    fun missionReadFailed(error: Throwable) {
        missionsOffline = true
        missionsAccessDenied = riderAccessDenied(error)
        if (missionsAccessDenied) {
            missions = emptyList()
            offlineLastRoute = null
            offlineOutbox?.clearInputs()
            deliveryProof = null
            incidentVisit = null
        }
    }

    fun selectActiveRoute(mission: RiderMission) {
        selectedMissionId = mission.id
        if (mission.isInProgress() && !mission.courierId.isNullOrBlank() && !useLocalDemo) {
            signedInUser?.id?.let { activeMissionStore.write(it, mission.id) }
        }
    }

    fun forgetActiveRoute(missionId: String) {
        val accountId = signedInUser?.id?.takeUnless { useLocalDemo } ?: return
        if (activeMissionStore.read(accountId) == missionId) activeMissionStore.write(accountId, null)
    }

    fun openConfirmedAssignment(assignment: RiderMission, attempt: OfferAcceptanceAttempt) {
        if (currentSection == RiderSection.Missions && selectedOffer == attempt.offerSelection) {
            selectActiveRoute(assignment)
            coursesTab = CoursesTab.InProgress
            selectedOffer = null
            missionActionError = null
            currentSection = RiderSection.ActiveRoute
        }
    }

    fun confirmCancellation(attempt: MissionCancellationAttempt) {
        forgetActiveRoute(attempt.missionId)
        val route = if (selectedMissionId != null) {
            missions.firstOrNull { it.id == selectedMissionId && it.isInProgress() }
        } else {
            missions.singleOrNull { it.isInProgress() }
        }
        val routeWasReleased = route?.matchesCancellation(attempt)
            ?: (selectedMissionId == attempt.missionId || selectedMissionId == null)
        if (currentSection == RiderSection.ActiveRoute && routeWasReleased) {
            selectedMissionId = null
            currentSection = RiderSection.Missions
        }
        missions = missions.filterNot { it.matchesCancellation(attempt) }
        pendingCancellation = null
        missionActionError = null
        missionActionStatus = RiderText.MissionCancellationConfirmed
    }

    suspend fun reconcileCancellation() {
        val attempt = pendingCancellation ?: return
        val confirmed = riderRequest {
            missionRepository.hasCancellationReceipt(attempt.missionId, attempt.assignmentAttempt)
        }.getOrNull()
        if (confirmed == true) confirmCancellation(attempt)
    }

    fun closeRecordedIncident(missionId: String) {
        if (incidentVisit?.assignment?.id == missionId) {
            incidentVisit = null
            deliveryProof = null
        }
    }

    fun applyProblemReceipt(tracked: TrackedProblem, receipt: RiderProblemReceipt) {
        if (selectedMissionId != tracked.missionId || trackedProblem?.missionId != tracked.missionId ||
            trackedProblem?.idempotencyKey != tracked.idempotencyKey
        ) return
        if (tracked.unconfirmedDraft?.matchesRecordedReport(receipt.photoAttached, receipt.requestParcelTransfer) == false) return
        trackedProblem = tracked.copy(unconfirmedReport = null)
        closeRecordedIncident(tracked.missionId)
        missionActionError = null
        if (receipt.assignmentReleased) {
            forgetActiveRoute(tracked.missionId)
            releasedAssignment = RiderReleasedAssignment(tracked.reference, receipt.incident)
            missionActionStatus = null
        } else {
            missionActionStatus = RiderText.FieldReportRecorded
        }
    }

    suspend fun reloadMissionList(): List<RiderMission>? =
        riderRequest { missionRepository.listMissions(profile.riderId) }
            .onSuccess { latest ->
                missions = latest
                missionListConfirmed = true
                missionsOffline = networkAvailable == false
                missionsAccessDenied = false
                pendingAcceptance?.let { attempt ->
                    pendingAcceptance = null
                    val assigned = latest.firstOrNull { it.confirmsAcceptance(attempt.missionId) }
                    if (assigned != null) {
                        openConfirmedAssignment(assigned, attempt)
                    } else if (latest.none { it.id == attempt.missionId && it.status == MissionStatus.OFFERED_TO_COURIER }) {
                        missionActionError = RiderText.OfferUnavailable
                    }
                }
                val issue = trackedProblem
                if (issue != null && currentSection == RiderSection.ActiveRoute && selectedMissionId == issue.missionId) {
                    val assigned = latest.firstOrNull { it.id == issue.missionId && it.courierId == issue.courierId }
                    if (assigned != null && releasedAssignment != null) {
                        releasedAssignment = null
                        trackedProblem = null
                    } else if (releasedAssignment == null && (assigned == null || issue.unconfirmedDraft != null)) {
                        riderRequest { missionRepository.getProblemReceipt(issue.missionId, issue.idempotencyKey) }
                            .getOrNull()?.let { applyProblemReceipt(issue, it) }
                    }
                }
            }
            .onFailure(::missionReadFailed)
            .getOrNull()

    suspend fun reloadWorkAvailability() {
        if (availabilityWriteInProgress) return
        val readRevision = availabilityRevision
        val latest = riderRequest { missionRepository.workAvailability() }.getOrNull()
        if (readRevision == availabilityRevision) workAvailability = latest
    }

    fun notificationReadFailed(error: Throwable) {
        notificationsOffline = true
        notificationsAccessDenied = riderAccessDenied(error)
        if (notificationsAccessDenied) {
            notifications = emptyList()
            notificationPreferenceLoaded = false
        }
    }

    fun refreshMissions(showLoading: Boolean = true, requestScope: CoroutineScope = workspaceScope): Job? {
        if (!courierWorkspace || missionActionInProgressId != null) return null
        if (networkAvailable == false) return null
        missionRefreshJob?.takeIf { it.isActive }?.let { return it }

        return requestScope.launch {
            if (showLoading) {
                missionsLoading = true
                missionActionError = pendingCancellation?.let { RiderText.MissionCancellationUnconfirmed }
                missionActionStatus = null
            }
            launch { reloadWorkAvailability() }
            try {
                val latest = reloadMissionList()
                if (latest != null && (showLoading || detailReadNeedsRetry)) detailRetry++
                if (showLoading) reconcileCancellation()
            } finally {
                if (showLoading) missionsLoading = false
            }
        }.also { missionRefreshJob = it }
    }

    fun setOfferAvailability(available: Boolean) {
        if (workAvailability?.canChangeAvailability != true || availabilityWriteInProgress ||
            missionsAccessDenied || networkAvailable == false
        ) return
        if (workAvailability?.availableForOffers == available) return
        availabilityRevision++
        availabilityWriteInProgress = true
        availabilityWriteFailed = false
        workspaceScope.launch {
            try {
                riderRequest { missionRepository.setAvailableForOffers(available) }
                    .onSuccess { workAvailability = it }
                    .onFailure { availabilityWriteFailed = true }
            } finally {
                availabilityWriteInProgress = false
            }
            missionRefreshJob?.join()
            refreshMissions(showLoading = false)
        }
    }

    fun refreshPayout() { payoutRefresh++ }

    fun refreshEarningsAndTrips() {
        availabilityWriteFailed = false
        refreshMissions()
        refreshPayout()
    }

    suspend fun reloadNotificationInbox() {
        notifications = notificationsRepository.inbox(includeArchivedNotifications)
        notificationsOffline = false
        notificationsAccessDenied = false
    }

    fun refreshNotifications(
        showLoading: Boolean = true,
        refreshPreference: Boolean = showLoading,
        requestScope: CoroutineScope = workspaceScope,
    ) {
        if (!courierWorkspace || notificationWriteInProgress || networkAvailable == false) return
        if (!showLoading && notificationRefreshJob?.isActive == true) return
        notificationRefreshJob?.cancel()
        val refresh = requestScope.launch(start = CoroutineStart.LAZY) {
            notificationsLoading = showLoading
            if (showLoading) {
                notificationActionFailed = false
                notificationPreferenceSaved = false
            }
            try {
                riderRequest { reloadNotificationInbox() }.onFailure(::notificationReadFailed)
                if (refreshPreference) {
                    riderRequest { notificationsRepository.effectivePreference(RiderNotificationPreferenceEventType.RIDER_MISSION_OFFERED) }
                        .onSuccess { preference ->
                            notificationPreference = preference
                            notificationPreferenceLoaded = true
                        }
                        .onFailure {
                            notificationPreferenceLoaded = false
                            if (riderAccessDenied(it)) notificationReadFailed(it)
                        }
                }
            } finally {
                if (currentCoroutineContext()[Job] == notificationRefreshJob) notificationsLoading = false
            }
        }
        notificationRefreshJob = refresh
        refresh.start()
    }

    fun replaceNotification(updated: RiderNotification) {
        notifications = notifications.map { if (it.id == updated.id) updated else it }
    }

    fun updateNotifications(action: suspend () -> Unit) {
        if (notificationsAccessDenied || notificationsOffline || notificationsLoading ||
            notificationWriteInProgress || networkAvailable == false
        ) return
        notificationWriteInProgress = true
        notificationRefreshJob?.cancel()
        workspaceScope.launch {
            notificationActionFailed = false
            notificationPreferenceSaved = false
            try {
                riderRequest { action() }.onFailure {
                    notificationActionFailed = true
                    if (riderAccessDenied(it)) notificationReadFailed(it)
                }
            } finally {
                notificationWriteInProgress = false
            }
        }
    }

    fun handleNotificationAction(notification: RiderNotification, action: suspend (String) -> RiderNotification) {
        updateNotifications { replaceNotification(action(notification.id)) }
    }

    fun markAllNotificationsRead() {
        if (!notifications.inboxMayHaveUnreadNotifications()) return
        updateNotifications {
            notificationsRepository.markAllRead()
            reloadNotificationInbox()
        }
    }

    fun saveNotificationPreference(preference: RiderNotificationPreference) {
        if (!notificationPreferenceLoaded) return
        updateNotifications {
            notificationPreference = notificationsRepository.savePreference(preference)
            notificationPreferenceSaved = true
        }
    }

    fun openNotificationMission(notification: RiderNotification) {
        val target = notification.missionTarget ?: return
        if (notifications.none { it.id == notification.id } || notificationsAccessDenied ||
            notificationsOffline || notificationsLoading || notificationWriteInProgress || networkAvailable == false ||
            missionActionInProgressId != null
        ) return
        val offerAttempt = target.offerAttempt
        if (notification.unread) handleNotificationAction(notification, notificationsRepository::markRead)
        inboxOpen = false
        selectedOffer = null
        missionActionError = null
        coursesTab = CoursesTab.InProgress
        currentSection = RiderSection.Missions
        offerOrigin = RiderSection.Missions
        workspaceScope.launch {
            val refresh = refreshMissions()
            refresh?.join()
            currentCoroutineContext().ensureActive()
            if (currentSection != RiderSection.Missions || selectedOffer != null) return@launch
            if (refresh == null || missionsOffline || !missionListConfirmed) {
                missionActionError = if (missionsAccessDenied) RiderText.MissionReadDenied else RiderText.OfflineMissions
            } else if (offerAttempt != null) {
                val selection = OfferSelection(target.missionId, offerAttempt)
                if (missions.any { it.matchesOffer(selection) }) {
                    lastPresentedOffer = selection
                    selectedOffer = selection
                } else missionActionError = RiderText.OfferUnavailable
            } else {
                val route = missions.routeSummaryFor(target.missionId)
                if (route == null) missionActionError = RiderText.RouteNoLongerAvailable
                else {
                    if (trackedProblem?.missionId != route.id || releasedAssignment != null) trackedProblem = null
                    releasedAssignment = null
                    selectActiveRoute(route)
                    currentSection = RiderSection.ActiveRoute
                }
            }
        }
    }

    fun acceptMission(mission: RiderMission) {
        if (missionActionInProgressId != null || missionsOffline || missionsLoading || !missionListConfirmed ||
            mission.status != MissionStatus.OFFERED_TO_COURIER
        ) return
        if (mission.offerTiming?.countdown()?.secondsRemaining == 0L) {
            expiredOffer = OfferSelection(mission.id, mission.offerAttempt)
            return
        }
        val attempt = OfferAcceptanceAttempt(mission.id, selectedOffer)
        missionActionInProgressId = mission.id
        pendingAcceptance = null
        missionRefreshJob?.cancel()
        workspaceScope.launch {
            try {
                missionActionError = null
                missionActionStatus = null
                val outcome = missionRepository.acceptWithReadback(attempt.missionId, mission.offerAttempt)
                launch { reloadWorkAvailability() }
                val latest = reloadMissionList()
                val assigned = if (latest != null) {
                    latest.firstOrNull { it.confirmsAcceptance(attempt.missionId) }
                } else if (!missionsAccessDenied) {
                    (outcome as? RiderOfferAcceptance.Assigned)?.mission
                } else null

                if (assigned != null) {
                    if (latest == null) missions = listOf(assigned) + missions.filterNot { it.id == assigned.id }
                    openConfirmedAssignment(assigned, attempt)
                } else {
                    val rejection = outcome as? RiderOfferAcceptance.NotAssigned
                    val offerAvailable = latest?.any { it.matchesOffer(OfferSelection(mission.id, mission.offerAttempt)) }
                        ?: rejection?.offerAvailable
                    val reason = rejection?.rejection?.let(::missionActionText)?.takeUnless { it == RiderText.MissionActionFailed }
                    if (reason == RiderText.OfferExpired) expiredOffer = OfferSelection(mission.id, mission.offerAttempt)
                    missionActionError = when {
                        reason == RiderText.OfferExpired -> reason
                        offerAvailable == false -> RiderText.OfferUnavailable
                        reason != null -> reason
                        else -> RiderText.OfferAcceptanceUnconfirmed
                    }
                    if (latest == null && !missionsAccessDenied && offerAvailable != false) {
                        pendingAcceptance = attempt
                    }
                }
            } finally {
                missionActionInProgressId = null
            }
        }
    }

    fun declineOffer(mission: RiderMission) {
        val attempt = mission.offerAttempt ?: return
        val selection = OfferSelection(mission.id, attempt)
        if (missionActionInProgressId != null || missionsOffline || missionsLoading || !missionListConfirmed || selectedOffer != selection ||
            missions.none { it.matchesOffer(selection) }) return
        if (mission.offerTiming?.countdown()?.secondsRemaining == 0L) {
            expiredOffer = selection
            return
        }

        missionActionInProgressId = mission.id
        missionRefreshJob?.cancel()
        workspaceScope.launch {
            try {
                missionActionError = null
                missionActionStatus = null
                val response = riderRequest { missionRepository.declineOffer(mission.id, attempt) }
                if (response.isSuccess) {
                    declinedOffer = DeclinedOffer(selection, mission.deliveryOptionId, mission.serviceType)
                    missions = missions.filterNot { it.matchesOffer(selection) }
                }
                launch { reloadWorkAvailability() }
                val latest = reloadMissionList()
                val rejection = response.exceptionOrNull()
                if (rejection != null) {
                    val statusCode = (rejection as? RiderMissionApiException)?.statusCode
                    missionActionError = when {
                        statusCode in setOf(403, 404, 409) || latest?.none { it.matchesOffer(selection) } == true ->
                            RiderText.OfferUnavailable
                        else -> RiderText.DeclineUnconfirmed
                    }
                }
            } finally {
                missionActionInProgressId = null
            }
        }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, applicationApi, applicantUser?.id) {
        if (applicantUser != null) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            refreshApplication()
        }
    }
    LaunchedEffect(lifecycle, missionRepository, profile.riderId, connectivity, courierWorkspace) {
        if (useLocalDemo) {
            refreshNotifications(showLoading = false, refreshPreference = true, requestScope = this)
            refreshMissions(requestScope = this)?.join()
        } else {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                launch {
                    connectivity.collect { available ->
                        val wasAvailable = networkAvailable
                        networkAvailable = available
                        if (!available) {
                            missionsOffline = true
                            notificationsOffline = true
                        } else if (signedInUser == null) {
                            if (canRetrySavedSession && !authLoading) {
                                authLoading = true
                                restoreRiderWorkspace()
                            }
                        } else if (courierWorkspace && (wasAvailable == false || missionsOffline)) {
                            refreshNotifications(showLoading = false, refreshPreference = true, requestScope = this)
                            refreshMissions(requestScope = this)?.join()
                        }
                    }
                }
                if (courierWorkspace) {
                    refreshNotifications(showLoading = false, refreshPreference = true, requestScope = this)
                    refreshMissions(requestScope = this)?.join()
                    while (isActive) {
                        delay(MissionRefreshIntervalMillis)
                        refreshNotifications(showLoading = false, refreshPreference = !notificationPreferenceLoaded, requestScope = this)
                        refreshMissions(showLoading = false, requestScope = this)?.join()
                    }
                }
            }
        }
    }

    val viewingHome = currentSection == RiderSection.Home
    val viewingCourses = currentSection == RiderSection.Missions && selectedOffer == null
    val viewingPayout = currentSection == RiderSection.Payout
    val viewingWithdrawal = viewingPayout && withdrawalOpen && !useLocalDemo
    val viewingProfile = currentSection == RiderSection.Account
    val viewingHistory = currentSection == RiderSection.History || (viewingCourses && coursesTab == CoursesTab.Completed)
    val viewingEarnings = courierWorkspace && (viewingHome || viewingHistory || (viewingPayout && !viewingWithdrawal))
    var activityNow by remember { mutableStateOf(Clock.System.now()) }
    LaunchedEffect(lifecycle, viewingEarnings, signedInUser?.id) {
        if (!viewingEarnings) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                activityNow = Clock.System.now()
                delay(30_000L)
            }
        }
    }
    val payoutNetworkUnavailable = networkAvailable == false
    LaunchedEffect(lifecycle, payoutRepository, payoutRefresh, viewingEarnings, payoutNetworkUnavailable) {
        payoutSummary = null
        payoutHistory = emptyList()
        payoutLoading = false
        payoutOffline = false
        payoutAccessDenied = false
        if (!viewingEarnings) return@LaunchedEffect
        if (payoutNetworkUnavailable && !useLocalDemo) {
            payoutOffline = true
            return@LaunchedEffect
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            payoutLoading = true
            payoutOffline = false
            payoutAccessDenied = false
            try {
                val summary = payoutRepository.summary()
                val history = payoutRepository.history()
                payoutSummary = summary
                payoutHistory = history
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                payoutOffline = true
                payoutAccessDenied = riderAccessDenied(error)
            } finally {
                payoutLoading = false
            }
        }
    }

    val viewingOffer = currentSection == RiderSection.Missions && selectedOffer != null
    val confirmedDecline = declinedOffer?.takeIf { viewingOffer && it.selection == selectedOffer }
    val detailSummary = when {
        missionsAccessDenied -> null
        viewingOffer && !missionsOffline && confirmedDecline == null -> missions.firstOrNull { it.matchesOffer(selectedOffer) }
        currentSection == RiderSection.ActiveRoute -> missions.routeSummaryFor(selectedMissionId)
        else -> null
    }
    LaunchedEffect(currentSection, detailSummary?.id, detailSummary?.status) {
        if (currentSection == RiderSection.ActiveRoute && detailSummary != null &&
            (detailSummary.status == MissionStatus.PROBLEM_REPORTED || detailSummary.incident?.awaitingOperations == true) &&
            trackedProblem?.missionId != detailSummary.id
        ) {
            selectActiveRoute(detailSummary)
            trackedProblem = TrackedProblem(detailSummary.id, detailSummary.courierId, detailSummary.displayReference)
        }
        if (currentSection == RiderSection.ActiveRoute && selectedMissionId == null &&
            detailSummary?.destinationType == MissionDestinationType.SEQUO_CONSOLIDATION &&
            detailSummary.status == MissionStatus.PICKED_UP_FROM_SELLER
        ) {
            // Keep the receipt on screen when the mission leaves the active queue.
            selectActiveRoute(detailSummary)
        }
    }
    val routeReadPaused = missionsLoading || missionsOffline || !missionListConfirmed
    var detailResult by remember(missionRepository, viewingOffer, detailSummary, detailRetry, routeReadPaused) {
        mutableStateOf<Result<RiderMission?>?>(null)
    }
    LaunchedEffect(missionRepository, viewingOffer, detailSummary, detailRetry, routeReadPaused) {
        if (detailSummary != null && !routeReadPaused) {
            detailResult = riderRequest {
                missionRepository.getMission(detailSummary.id)?.takeIf {
                    if (viewingOffer) it.matchesOffer(selectedOffer) else it.matchesRouteScope(detailSummary)
                }
            }
            detailReadNeedsRetry = detailResult?.exceptionOrNull()?.let {
                !riderAccessDenied(it) && (it as? RiderMissionApiException)?.statusCode != 404
            } == true
        } else {
            detailReadNeedsRetry = false
        }
    }
    val detailMission = detailResult?.getOrNull()
    val detailReadFailure = detailResult?.exceptionOrNull()
    val detailMissing = (detailReadFailure as? RiderMissionApiException)?.statusCode == 404
    val detailDenied = detailReadFailure?.let(::riderAccessDenied) == true
    val detailLoading = !missionsOffline && (missionsLoading || !missionListConfirmed || (detailSummary != null && detailResult == null))
    LaunchedEffect(missionRepository, currentSection, detailMission, detailDenied, detailMissing, missionsAccessDenied) {
        if (detailDenied || detailMissing || missionsAccessDenied) {
            offlineLastRoute = null
            offlineOutbox?.clearInputs()
            deliveryProof = null
            incidentVisit = null
        } else if (currentSection == RiderSection.ActiveRoute && detailMission?.isInProgress() == true) {
            offlineLastRoute = LastConfirmedRiderRoute(detailMission, Clock.System.now())
        }
    }
    val routeDisconnected = networkAvailable == false || missionsOffline ||
        (detailReadFailure != null && !detailDenied && !detailMissing)
    val cachedSummary = detailSummary?.takeIf {
        currentSection == RiderSection.ActiveRoute && !missionsAccessDenied && !detailMissing && !detailDenied && routeDisconnected
    }
    val cachedDetail = offlineLastRoute?.takeIf { cachedSummary?.sameOfflineRoute(it.mission) == true }
    val cachedRoute = cachedDetail?.mission ?: cachedSummary
    val waitingForProblemReadback = detailSummary == null && selectedMissionId != null &&
        trackedProblem?.missionId == selectedMissionId && releasedAssignment == null
    val routeReadMessage = when {
        detailDenied -> RiderText.MissionReadDenied
        detailMissing -> RiderText.RouteNoLongerAvailable
        detailReadFailure != null -> RiderText.RouteLoadUnavailable
        detailResult != null && detailMission == null -> RiderText.RouteNoLongerAvailable
        waitingForProblemReadback -> RiderText.FieldUpdateUnconfirmed
        detailSummary == null && selectedMissionId != null -> RiderText.RouteNoLongerAvailable
        detailSummary == null -> RiderText.RouteSelectionRequired
        else -> null
    }
    LaunchedEffect(missionRepository, currentSection, selectedMissionId, detailSummary, detailResult, routeReadPaused) {
        if (currentSection != RiderSection.ActiveRoute || routeReadPaused) return@LaunchedEffect
        val mission = detailMission
        if (mission != null && mission.isInProgress()) {
            selectActiveRoute(mission)
        } else if (detailSummary == null || detailResult?.isSuccess == true || detailDenied || detailMissing) {
            selectedMissionId?.let(::forgetActiveRoute)
        }
    }
    val currentOffer = detailMission?.takeIf { it.matchesOffer(selectedOffer) }
    val offerReadMessage = when {
        confirmedDecline != null -> RiderText.OfferDeclined
        missionsAccessDenied -> RiderText.MissionReadDenied
        selectedOffer != null && selectedOffer == expiredOffer && currentOffer == null -> RiderText.OfferExpired
        missionsOffline -> RiderText.OfflineMissions
        (detailReadFailure as? RiderMissionApiException)?.statusCode in setOf(403, 404) -> RiderText.OfferUnavailable
        detailReadFailure != null -> RiderText.OfferLoadUnavailable
        detailSummary == null || (detailResult != null && currentOffer == null) -> RiderText.OfferUnavailable
        else -> null
    }

    fun refreshDetail() {
        refreshMissions()
    }

    fun canMutateRoute(mission: RiderMission): Boolean = missionActionInProgressId == null && !missionsLoading &&
        !missionsOffline && missionListConfirmed && detailMission == mission

    fun requestOfflineSync() {
        offlineManualRetry = null
        offlineRetryRevision++
        if (!missionsLoading && networkAvailable != false) refreshDetail()
    }

    fun canStageOffline(mission: RiderMission, kind: RiderOfflineActionKind, roadside: Boolean = false): Boolean {
        val outbox = offlineOutbox ?: return false
        if (!outbox.loaded || offlineQueueLoadFailed || missionsAccessDenied || detailDenied ||
            missionActionInProgressId != null || mission.offlineAction(kind, roadside) == null
        ) return false
        val current = if (routeDisconnected) cachedDetail?.mission else detailMission
        if (current != mission) return false
        val existing = outbox.actions.firstOrNull { it.matchesAssignment(mission) }
        return existing == null || (existing.kind == kind && existing.roadside == roadside &&
            existing.phase == RiderOfflineActionPhase.NEEDS_REENTRY)
    }

    fun stageOfflineAction(
        mission: RiderMission,
        kind: RiderOfflineActionKind,
        input: RiderOfflineInput,
        roadside: Boolean = false,
    ) {
        val outbox = offlineOutbox ?: return
        val marker = mission.offlineAction(kind, roadside) ?: return
        if (!canStageOffline(mission, kind, roadside)) return
        missionActionInProgressId = mission.id
        missionActionError = null
        missionActionStatus = null
        offlineFailure = null
        workspaceScope.launch {
            try {
                val staged = riderRequest { outbox.stage(marker, input) }.getOrNull() == true
                if (staged) {
                    offlineCorrection = null
                    offlineRetryRevision++
                    if (kind == RiderOfflineActionKind.INCIDENT) incidentVisit = null
                } else {
                    offlineFailure = mission.id to RiderText.OfflineActionSaveFailed
                }
            } finally {
                missionActionInProgressId = null
            }
        }
    }

    suspend fun syncStagedAction(outbox: RiderDeliveryOutbox, action: RiderOfflineAction) {
        missionActionInProgressId = action.missionId
        var recorded = action
        try {
            missionRefreshJob?.cancelAndJoin()
            val result = missionRepository.syncOfflineAction(action, outbox.input(action)) {
                if (recorded.phase != RiderOfflineActionPhase.MAY_HAVE_BEEN_SENT) {
                    val started = riderRequest {
                        outbox.changePhase(recorded, RiderOfflineActionPhase.MAY_HAVE_BEEN_SENT)
                    }.getOrNull() ?: return@syncOfflineAction false
                    recorded = started
                }
                if (recorded.kind == RiderOfflineActionKind.HOME_DELIVERY) outbox.forgetInput(recorded)
                true
            }
            val currentAssignment = missions.firstOrNull { it.id == recorded.missionId }
            val affectsSelectedRoute = selectedMissionId == recorded.missionId &&
                (currentAssignment == null || recorded.matchesAssignment(currentAssignment))
            when (result) {
                is RiderOfflineSyncResult.Delivered -> {
                    offlineFailure = null
                    missions = missions.replaceMission(result.mission)
                    val visit = deliveryProof
                    if (visit != null && visit.matches(result.mission)) {
                        deliveryProof = visit.copy(confirmed = true)
                    }
                    forgetActiveRoute(recorded.missionId)
                    reloadMissionList()
                    detailRetry++
                    riderRequest { outbox.finish(recorded) }
                }
                is RiderOfflineSyncResult.IncidentRecorded -> {
                    offlineFailure = null
                    when (val completed = result.result) {
                        is RiderProblemReportResult.Active -> {
                            missions = missions.replaceMission(completed.mission)
                            if (affectsSelectedRoute) {
                                closeRecordedIncident(recorded.missionId)
                                missionActionStatus = RiderText.FieldReportRecorded
                            }
                        }
                        is RiderProblemReportResult.Receipt -> {
                            if (affectsSelectedRoute) {
                                val reference = missions.firstOrNull { it.id == recorded.missionId }?.displayReference
                                    ?: offlineLastRoute?.mission?.takeIf { it.id == recorded.missionId }?.displayReference
                                    ?: recorded.missionId
                                val tracked = TrackedProblem(recorded.missionId, recorded.courierId, reference, recorded.idempotencyKey)
                                trackedProblem = tracked
                                applyProblemReceipt(tracked, completed.receipt)
                            }
                        }
                    }
                    reloadMissionList()
                    detailRetry++
                    riderRequest { outbox.finish(recorded) }
                }
                is RiderOfflineSyncResult.Reenter -> {
                    outbox.forgetInput(recorded)
                    val saved = riderRequest {
                        outbox.changePhase(recorded, RiderOfflineActionPhase.NEEDS_REENTRY)
                    }.getOrNull() != null
                    if (!saved) offlineManualRetry = recorded.missionId
                    offlineFailure = when {
                        !saved -> recorded.missionId to RiderText.OfflineActionSaveFailed
                        result.error != null -> recorded.missionId to missionActionText(result.error)
                        else -> null
                    }
                }
                is RiderOfflineSyncResult.RetryManually -> {
                    offlineManualRetry = recorded.missionId
                    offlineFailure = recorded.missionId to missionActionText(result.error)
                }
                is RiderOfflineSyncResult.NoLongerAssigned -> {
                    if (affectsSelectedRoute) {
                        offlineFailure = recorded.missionId to RiderText.OfflineActionAssignmentChanged
                        if (offlineLastRoute?.mission?.let(recorded::matchesAssignment) == true) offlineLastRoute = null
                        if (deliveryProof?.missionId == recorded.missionId) deliveryProof = null
                        if (incidentVisit?.assignment?.id == recorded.missionId) incidentVisit = null
                    }
                    val error = result.error
                    if (error != null && riderAccessDenied(error)) {
                        missionReadFailed(error)
                    } else {
                        reloadMissionList()
                        detailRetry++
                    }
                    riderRequest { outbox.finish(recorded) }
                }
                RiderOfflineSyncResult.MarkerUnavailable -> {
                    offlineManualRetry = recorded.missionId
                    offlineFailure = recorded.missionId to RiderText.OfflineActionSaveFailed
                }
                RiderOfflineSyncResult.Waiting -> Unit
            }
        } finally {
            missionActionInProgressId = null
        }
    }

    LaunchedEffect(offlineOutbox) {
        if (offlineOutbox != null) {
            offlineQueueLoadFailed = riderRequest { offlineOutbox.load() }.isFailure
        }
    }

    val queuedIds = offlineOutbox?.actions.orEmpty().map { it.idempotencyKey }
    LaunchedEffect(offlineOutbox, lifecycle, queuedIds, offlineRetryRevision, offlineQueueLoadFailed) {
        val outbox = offlineOutbox ?: return@LaunchedEffect
        if (queuedIds.isEmpty() && !offlineQueueLoadFailed) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (offlineQueueLoadFailed) {
                delay(1_000)
                offlineQueueLoadFailed = riderRequest { outbox.load() }.isFailure
                if (offlineQueueLoadFailed) return@repeatOnLifecycle
            }
            var lastAttemptAt: Instant? = null
            while (isActive) {
                if (networkAvailable != true) lastAttemptAt = null
                val next = outbox.actions.firstOrNull {
                    it.phase != RiderOfflineActionPhase.NEEDS_REENTRY && it.missionId != offlineManualRetry
                }
                if (next != null && networkAvailable == true && !missionsAccessDenied &&
                    missionActionInProgressId == null && (lastAttemptAt?.let {
                        Clock.System.now().toEpochMilliseconds() - it.toEpochMilliseconds() >= MissionRefreshIntervalMillis
                    } != false)
                ) {
                    lastAttemptAt = Clock.System.now()
                    syncStagedAction(outbox, next)
                }
                delay(750)
            }
        }
    }

    fun cancelMission(mission: RiderMission, reason: String) {
        val assignmentAttempt = mission.assignmentAttempt ?: return
        if (!canMutateRoute(mission) || reason.isBlank() ||
            mission.status != MissionStatus.ACCEPTED_BY_COURIER || mission.pickupAt != null
        ) return

        val attempt = MissionCancellationAttempt(mission.id, assignmentAttempt)
        missionActionInProgressId = mission.id
        pendingCancellation = null
        missionRefreshJob?.cancel()
        workspaceScope.launch {
            try {
                missionActionError = null
                missionActionStatus = null
                val response = riderRequest { missionRepository.cancelAssignment(mission.id, assignmentAttempt, reason) }
                val rejection = response.exceptionOrNull()
                launch { reloadWorkAvailability() }
                if (rejection == null) {
                    confirmCancellation(attempt)
                    reloadMissionList()
                } else {
                    val statusCode = (rejection as? RiderMissionApiException)?.statusCode
                    val uncertain = rejection !is RiderActionNeedsRetryException && (statusCode == null || statusCode == 408 || statusCode >= 500)
                    missionActionError = when {
                        uncertain -> RiderText.MissionCancellationUnconfirmed
                        statusCode == 409 -> RiderText.MissionCancellationUnavailable
                        else -> missionActionText(rejection)
                    }
                    if (uncertain) pendingCancellation = attempt
                    reloadMissionList()
                    reconcileCancellation()
                    detailRetry++
                }
            } finally {
                missionActionInProgressId = null
            }
        }
    }

    fun updateMissionAction(
        mission: RiderMission,
        onConfirmed: (RiderMission) -> Unit = {},
        action: suspend () -> RiderMission,
    ) {
        if (!canMutateRoute(mission) || offlineOutbox?.actions.orEmpty().any { it.matchesAssignment(mission) }) return
        missionActionInProgressId = mission.id
        missionRefreshJob?.cancel()
        workspaceScope.launch {
            try {
                missionActionError = null
                missionActionStatus = null
                riderRequest { action() }
                    .onSuccess { updated ->
                        onConfirmed(updated)
                        missions = missions.replaceMission(updated)
                        selectActiveRoute(updated)
                        launch { reloadWorkAvailability() }
                        reloadMissionList()
                        detailRetry++
                    }
                    .onFailure {
                        missionActionError = missionActionText(it)
                        if (riderAccessDenied(it)) {
                            missionReadFailed(it)
                        } else {
                            reloadMissionList()
                            detailRetry++
                        }
                    }
            } finally {
                missionActionInProgressId = null
            }
        }
    }

    fun reportFieldProblem(mission: RiderMission, draft: RiderProblemDraft, roadside: Boolean = false) {
        val action = mission.offlineAction(RiderOfflineActionKind.INCIDENT, roadside)
        if (offlineOutbox != null && action != null) {
            stageOfflineAction(
                mission, RiderOfflineActionKind.INCIDENT,
                RiderOfflineInput.Incident(mission.fieldProblemReport(draft)),
                roadside = roadside,
            )
            return
        }
        if (!canMutateRoute(mission)) return
        val retry = trackedProblem?.takeIf { it.missionId == mission.id && it.courierId == mission.courierId }
            ?.unconfirmedReport?.takeIf { incidentVisit?.matches(mission) == true }
        val report = retry ?: mission.fieldProblemReport(draft)
        val tracked = TrackedProblem(mission.id, mission.courierId, mission.displayReference, report.idempotencyKey, report)
        selectActiveRoute(mission)
        trackedProblem = tracked
        releasedAssignment = null
        missionActionInProgressId = mission.id
        missionRefreshJob?.cancel()
        workspaceScope.launch {
            try {
                missionActionError = null
                missionActionStatus = null
                riderRequest { missionRepository.reportProblemWithReadback(mission, report) }
                    .onSuccess { result ->
                        when (result) {
                            is RiderProblemReportResult.Active -> {
                                missions = missions.replaceMission(result.mission)
                                if (trackedProblem == tracked) trackedProblem = tracked.copy(unconfirmedReport = null)
                                closeRecordedIncident(mission.id)
                            }
                            is RiderProblemReportResult.Receipt -> applyProblemReceipt(tracked, result.receipt)
                        }
                        reloadMissionList()
                        detailRetry++
                    }
                    .onFailure { error ->
                        if (error !is RiderProblemUnconfirmedException && trackedProblem == tracked) {
                            trackedProblem = tracked.copy(unconfirmedReport = null)
                        }
                        val code = (error as? RiderMissionApiException)?.statusCode
                        missionActionError = when {
                            error is RiderProblemUnconfirmedException -> RiderText.FieldReportUnconfirmed
                            code == 409 -> RiderText.FieldReportRouteChanged
                            code in setOf(413, 415, 422) && report.draft.photo != null -> RiderText.IncidentPhotoRejected
                            else -> missionActionText(error)
                        }
                        if (riderAccessDenied(error)) {
                            missionReadFailed(error)
                        } else {
                            reloadMissionList()
                            detailRetry++
                        }
                    }
            } finally {
                missionActionInProgressId = null
            }
        }
    }

    fun openDeliveryIncident(mission: RiderMission) {
        if ((!canMutateRoute(mission) && !canStageOffline(mission, RiderOfflineActionKind.INCIDENT)) ||
            mission.status != MissionStatus.PICKED_UP_FROM_SELLER || mission.incident?.awaitingOperations == true
        ) return
        val step = riderMissionStep(mission.status, mission.destinationType)
        val reasons = step.problemReasons()
        if (reasons.isEmpty()) return
        if (offlineOutbox != null && mission.offlineAction(RiderOfflineActionKind.INCIDENT) != null &&
            !canStageOffline(mission, RiderOfflineActionKind.INCIDENT)
        ) return
        offlineCorrection = offlineOutbox?.actions?.firstOrNull {
            it.matchesAssignment(mission) && it.kind == RiderOfflineActionKind.INCIDENT &&
                it.phase == RiderOfflineActionPhase.NEEDS_REENTRY
        }?.idempotencyKey
        if (trackedProblem?.takeIf { it.missionId == mission.id }?.unconfirmedReport == null) missionActionError = null
        incidentVisit = IncidentReportVisit(mission, reasons)
    }

    fun openRoadsideIncident() {
        val scopedMission = (if (routeDisconnected) cachedDetail?.mission else detailMission)?.takeUnless {
            currentSection != RiderSection.ActiveRoute || missionsAccessDenied || detailDenied || detailMissing ||
                it.courierId.isNullOrBlank()
        }
        if (scopedMission == null) {
            roadsideHelpOpen = true
            return
        }
        offlineCorrection = offlineOutbox?.actions?.firstOrNull {
            it.matchesAssignment(scopedMission) && it.kind == RiderOfflineActionKind.INCIDENT && it.roadside &&
                it.phase == RiderOfflineActionPhase.NEEDS_REENTRY
        }?.idempotencyKey
        if (trackedProblem?.takeIf { it.missionId == scopedMission.id }?.unconfirmedReport == null) missionActionError = null
        incidentVisit = IncidentReportVisit(scopedMission, emptyList(), roadside = true)
    }

    fun openHomeProof(mission: RiderMission) {
        val courierId = mission.courierId?.takeIf(String::isNotBlank) ?: return
        if ((!canMutateRoute(mission) && !canStageOffline(mission, RiderOfflineActionKind.HOME_DELIVERY)) ||
            mission.destinationType != MissionDestinationType.CUSTOMER_ADDRESS ||
            mission.status != MissionStatus.PICKED_UP_FROM_SELLER
        ) return
        if (offlineOutbox != null && mission.offlineAction(RiderOfflineActionKind.HOME_DELIVERY) != null &&
            !canStageOffline(mission, RiderOfflineActionKind.HOME_DELIVERY)
        ) return
        offlineCorrection = offlineOutbox?.actions?.firstOrNull {
            it.matchesAssignment(mission) && it.kind == RiderOfflineActionKind.HOME_DELIVERY &&
                it.phase == RiderOfflineActionPhase.NEEDS_REENTRY
        }?.idempotencyKey
        missionActionError = null
        deliveryProof = DeliveryProofVisit(mission.id, courierId, mission.pickupAt)
    }

    fun offlineUi(mission: RiderMission?): RiderOfflineRouteUi? {
        if (missionsAccessDenied || detailDenied || detailMissing) return null
        val action = offlineOutbox?.actions.orEmpty().firstOrNull {
            if (mission != null) it.matchesAssignment(mission) else it.missionId == selectedMissionId
        }
        if (!routeDisconnected && action == null && !offlineQueueLoadFailed) return null
        val proofStatus = when {
            action == null -> RiderOfflineProofStatus.None
            action.missionId == missionActionInProgressId -> RiderOfflineProofStatus.Syncing
            action.missionId == offlineManualRetry -> RiderOfflineProofStatus.NeedsAttention
            action.phase == RiderOfflineActionPhase.NEEDS_REENTRY -> RiderOfflineProofStatus.NeedsReentry
            else -> RiderOfflineProofStatus.Pending
        }
        val homeCapture = mission?.let { canStageOffline(it, RiderOfflineActionKind.HOME_DELIVERY) } == true
        val incidentCapture = mission?.let { canStageOffline(it, RiderOfflineActionKind.INCIDENT) } == true
        return RiderOfflineRouteUi(
            lastConfirmedAt = cachedDetail?.at,
            canCaptureHomeProof = homeCapture,
            canQueueIncident = incidentCapture,
            proofStatus = proofStatus,
            onRetrySync = (::requestOfflineSync).takeIf {
                networkAvailable != false && (offlineQueueLoadFailed || (action != null && proofStatus != RiderOfflineProofStatus.NeedsReentry))
            },
            onCorrectProof = when {
                action?.kind == RiderOfflineActionKind.HOME_DELIVERY && homeCapture -> ({ openHomeProof(checkNotNull(mission)) })
                action?.kind == RiderOfflineActionKind.INCIDENT && action.roadside &&
                    mission?.let { canStageOffline(it, RiderOfflineActionKind.INCIDENT, roadside = true) } == true -> ::openRoadsideIncident
                action?.kind == RiderOfflineActionKind.INCIDENT && !action.roadside && incidentCapture ->
                    ({ openDeliveryIncident(checkNotNull(mission)) })
                else -> null
            },
            operationKind = when (action?.kind) {
                RiderOfflineActionKind.HOME_DELIVERY -> RiderOfflineOperationKind.HomeProof
                RiderOfflineActionKind.INCIDENT -> RiderOfflineOperationKind.Incident
                null -> null
            },
        )
    }

    fun changeLanguage(selected: AppLanguage) {
        languagePreferences.save(selected)
        language = selected
    }

    CompositionLocalProvider(LocalAppLanguage provides language) {
        if (offlinePilotOpen) {
            val closePilot = { offlinePilotOpen = false }
            RiderBackHandler(enabled = true, onBack = closePilot)
            RiderOfflinePilotScreen(
                onClose = closePilot,
                backToHome = signedInUser != null || useLocalDemo,
                largerGuidanceText = navigationOptions.largerGuidanceText,
                modifier = modifier,
            )
            return@CompositionLocalProvider
        }

        if (signedInUser == null && !useLocalDemo) {
            Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                RiderAuthScreen(
                    isLoading = authLoading,
                    errorMessage = authError?.let { appText(it, language) },
                    isReturningRider = returningRider != null,
                    lastSignInEmailHint = returningRider?.maskedGoogleEmail,
                    onLanguageChange = ::changeLanguage,
                    onOpenOfflinePilot = { offlinePilotOpen = true },
                    onRetrySavedSession = if (canRetrySavedSession) {
                        {
                            if (!authLoading) {
                                authLoading = true
                                scope.launch { restoreRiderWorkspace() }
                            }
                        }
                    } else null,
                    onGoogleLogin = {
                        if (authLoading) return@RiderAuthScreen
                        authLoading = true
                        authError = null
                        scope.launch {
                            try {
                                val result = riderRequest { onGoogleSignIn() }
                                    .getOrElse { GoogleSignInResult.Failure(GoogleSignInFailureReason.Failed) }
                                when (result) {
                                    is GoogleSignInResult.Success -> {
                                        riderRequest {
                                            val user = authRepository.loginWithGoogle(result.idToken)
                                            openRiderWorkspace(user)
                                            recordGoogleSignIn(user.email)
                                        }.onFailure { error ->
                                            authError = userFacingAuthError(error)
                                            val reason = (error as? AuthApiException)?.userMessage
                                            if (reason == AuthUserMessage.RiderRoleRequired || reason == AuthUserMessage.RiderAccountUnavailable) {
                                                riderRequest { onGoogleSignOut() }
                                            }
                                        }
                                    }
                                    GoogleSignInResult.Cancelled -> Unit
                                    is GoogleSignInResult.Failure -> authError = userFacingGoogleError(result.reason)
                                }
                            } finally {
                                authLoading = false
                            }
                        }
                    },
                    onLocalDemo = if (NetworkConfig.Environment == "LOCAL_FIXTURE") {
                        {
                            if (!authLoading) {
                                currentSection = RiderSection.Home
                                useLocalDemo = true
                                authError = null
                            }
                        }
                    } else null,
                    testAccountsAvailable = authRepository::testAccountsAvailable,
                    onTestAccountLogin = { username, password ->
                        check(!authLoading)
                        authLoading = true
                        authError = null
                        try {
                            openRiderWorkspace(authRepository.loginWithTestAccount(username, password))
                        } finally {
                            authLoading = false
                        }
                    },
                    fixtureAccounts = fixtureAccess.accounts,
                    onFixtureLogin = { accountKey ->
                        if (authLoading) return@RiderAuthScreen
                        authLoading = true
                        authError = null
                        scope.launch {
                            try {
                                riderRequest { openRiderWorkspace(authRepository.loginWithFixture(accountKey)) }
                                    .onFailure { authError = userFacingAuthError(it) }
                            } finally { authLoading = false }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            return@CompositionLocalProvider
        }

        if (applicantUser != null) {
            RiderApplicantScreen(
                accountKey = applicantUser.id,
                initialFirstName = applicantUser.firstName,
                initialLastName = applicantUser.lastName,
                accountContacts = listOfNotNull(applicantUser.email, applicantUser.phoneNumber).filter(String::isNotBlank),
                status = applicantProgress,
                isRefreshing = applicantRefreshing,
                isSubmitting = applicantSubmitting,
                errorMessage = applicantError?.let { appText(it) },
                sendingRequestId = applicantReplyId,
                replyFailure = applicantReplyFailure,
                onSubmit = ::submitApplication,
                onReply = ::replyToApplicationRequest,
                visitProblem = applicantVisitProblem?.let { appText(it) },
                onChangeVerification = ::changeVerificationMethod,
                onClearVisitProblem = {
                    applicantVisitProblem = null
                    applicantError = null
                },
                onRefresh = { refreshApplication() },
                onOpenWorkspace = { refreshApplication(openWorkspace = true) },
                onSignOut = ::exitAccount,
                onLanguageChange = ::changeLanguage,
                modifier = modifier,
            )
            return@CompositionLocalProvider
        }

        val backDestination = if (viewingOffer) offerOrigin else riderBackDestination(currentSection, historyOrigin)
        val showOfferLayout = viewingOffer && confirmedDecline == null
        val focusedHomeDelivery = currentSection == RiderSection.ActiveRoute && detailSummary?.let {
            it.status == MissionStatus.PICKED_UP_FROM_SELLER &&
                it.destinationType == MissionDestinationType.CUSTOMER_ADDRESS &&
                it.incident?.awaitingOperations != true
        } == true
        val showBottomBar = !showOfferLayout && !focusedHomeDelivery
        val focusedOffer = showOfferLayout && currentOffer != null && !detailLoading && offerReadMessage == null
        fun openSection(section: RiderSection) {
            selectedOffer = null
            inboxOpen = false
            zonesOpen = false
            displaySettingsOpen = false
            mobileMoneyOpen = false
            if (section != RiderSection.ActiveRoute) deliveryProof = null
            if (section != RiderSection.Payout) withdrawalOpen = false
            currentSection = section
        }
        fun openHistory() {
            historyOrigin = currentSection
            openSection(RiderSection.History)
        }
        fun openNotifications() {
            inboxOpen = true
            refreshNotifications(refreshPreference = false)
        }
        fun openOffer(mission: RiderMission) {
            missionActionError = null
            offerOrigin = currentSection
            val selection = OfferSelection(mission.id, mission.offerAttempt)
            lastPresentedOffer = selection
            selectedOffer = selection
            currentSection = RiderSection.Missions
        }
        fun openRoute(mission: RiderMission) {
            deliveryProof = null
            missionActionError = null
            if (trackedProblem?.missionId != mission.id || releasedAssignment != null) trackedProblem = null
            releasedAssignment = null
            selectActiveRoute(mission)
            coursesTab = CoursesTab.InProgress
            openSection(RiderSection.ActiveRoute)
        }
        fun homeRoute(): RiderMission? =
            missions.routeSummaryFor(selectedMissionId)?.takeIf(RiderMission::isInProgress)
                ?: missions.firstOrNull(RiderMission::isInProgress)

        fun openActiveRoute() {
            val route = homeRoute()
            if (route != null) {
                openRoute(route)
            } else {
                coursesTab = CoursesTab.InProgress
                openSection(RiderSection.Missions)
            }
        }

        if (inboxOpen) {
            val closeInbox = { inboxOpen = false }
            RiderBackHandler(enabled = true, onBack = closeInbox)
            RiderNotificationsScreen(
                notifications = notifications,
                includeArchived = includeArchivedNotifications,
                isLoading = notificationsLoading,
                isOffline = notificationsOffline || networkAvailable == false,
                isDisconnected = networkAvailable == false,
                accessDenied = notificationsAccessDenied,
                actionInProgress = notificationWriteInProgress || missionActionInProgressId != null,
                actionFailed = notificationActionFailed,
                onBack = closeInbox,
                onMarkAllRead = ::markAllNotificationsRead,
                onRefresh = { refreshNotifications(refreshPreference = false) },
                onToggleArchived = { include ->
                    includeArchivedNotifications = include
                    refreshNotifications(refreshPreference = false)
                },
                onMarkRead = { notification -> handleNotificationAction(notification, notificationsRepository::markRead) },
                onArchive = { notification -> handleNotificationAction(notification, notificationsRepository::archive) },
                onUnarchive = { notification -> handleNotificationAction(notification, notificationsRepository::unarchive) },
                onOpenMission = ::openNotificationMission,
                modifier = modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            )
            return@CompositionLocalProvider
        }

        if (mobileMoneyOpen && !useLocalDemo && (currentSection == RiderSection.Account || viewingWithdrawal)) {
            MobileMoneyFlow(
                repository = payoutRepository,
                offline = payoutNetworkUnavailable,
                onClose = { mobileMoneyOpen = false },
                onProfile = if (currentSection == RiderSection.Account) null else { { openSection(RiderSection.Account) } },
                modifier = modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            )
            return@CompositionLocalProvider
        }

        if (viewingWithdrawal) {
            var statusOpen by remember(payoutRepository) { mutableStateOf(false) }
            var ledgerOpen by remember(payoutRepository) { mutableStateOf(false) }
            var retry by remember(payoutRepository) { mutableStateOf(0) }
            var result by remember(payoutRepository, retry, payoutNetworkUnavailable) { mutableStateOf<Result<PayoutSummary>?>(null) }
            var supportOpen by remember(payoutRepository) { mutableStateOf(false) }
            LaunchedEffect(lifecycle, payoutRepository, retry, payoutNetworkUnavailable) {
                if (!payoutNetworkUnavailable) {
                    lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                        result = null
                        result = riderRequest { payoutRepository.summary() }
                    }
                }
            }
            val error = result?.exceptionOrNull()
            val readError = when {
                payoutNetworkUnavailable -> RiderText.PayoutNoConnection
                error?.let(::riderAccessDenied) == true -> RiderText.PayoutAccessDenied
                error != null -> RiderText.PayoutOffline
                else -> null
            }
            val closeWithdrawal = { withdrawalOpen = false }
            val back = if (statusOpen) {
                { statusOpen = false }
            } else {
                closeWithdrawal
            }
            val loading = result == null && !payoutNetworkUnavailable
            val withdrawalModifier = modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            RiderBackHandler(enabled = !supportOpen && !ledgerOpen, onBack = back)
            if (statusOpen) {
                RiderWithdrawalStatusScreen(
                    summary = result?.getOrNull(),
                    isLoading = loading,
                    readError = readError,
                    onClose = back,
                    onRefresh = { retry++ },
                    onHome = { openSection(RiderSection.Home) },
                    onHistory = { ledgerOpen = true },
                    onSupport = { supportOpen = true },
                    modifier = withdrawalModifier,
                )
            } else {
                RiderWithdrawalScreen(
                    summary = result?.getOrNull(),
                    isLoading = loading,
                    readError = readError,
                    onBack = closeWithdrawal,
                    onRetry = { retry++ },
                    onSupport = { supportOpen = true },
                    onViewStatus = { statusOpen = true },
                    onManageNumber = { mobileMoneyOpen = true },
                    modifier = withdrawalModifier,
                )
            }
            if (ledgerOpen) {
                RiderEarningsRecords(
                    repository = payoutRepository,
                    offline = payoutNetworkUnavailable,
                    onDismiss = { ledgerOpen = false },
                )
            }
            if (supportOpen) RiderSupportDialog(onClose = { supportOpen = false })
            return@CompositionLocalProvider
        }

        if (roadsideHelpOpen) {
            RiderRoadsideIncidentScreen(
                mission = null,
                submitting = false,
                canSend = false,
                canQueue = false,
                problem = null,
                offlineRoute = null,
                onBack = { roadsideHelpOpen = false },
                onSubmit = {},
                modifier = modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            )
            return@CompositionLocalProvider
        }

        val routeForOfflineUi = detailMission ?: cachedRoute
        val offlineRoute = offlineUi(routeForOfflineUi)
        val correctingQueuedAction = offlineCorrection != null && offlineOutbox?.actions.orEmpty().any {
            it.idempotencyKey == offlineCorrection && it.missionId == selectedMissionId &&
                it.phase == RiderOfflineActionPhase.NEEDS_REENTRY
        }
        val formOfflineRoute = if (correctingQueuedAction) offlineRoute?.copy(
            proofStatus = RiderOfflineProofStatus.None,
        ) else offlineRoute
        val routeOfflineError = offlineFailure?.takeIf { it.first == selectedMissionId }?.second
            ?: RiderText.OfflineActionSaveFailed.takeIf { offlineQueueLoadFailed }
        val reportVisit = incidentVisit?.takeIf {
            currentSection == RiderSection.ActiveRoute && it.assignment.id == selectedMissionId
        }
        if (reportVisit != null) {
            val submitting = missionActionInProgressId == reportVisit.assignment.id
            val denied = missionsAccessDenied || detailDenied
            val disconnected = routeDisconnected
            val current = routeForOfflineUi?.takeIf {
                reportVisit.matches(it) && it.incident?.awaitingOperations != true && !denied &&
                    it.status in setOf(MissionStatus.ACCEPTED_BY_COURIER, MissionStatus.PICKED_UP_FROM_SELLER)
            }
            val canQueue = disconnected && current?.let {
                canStageOffline(it, RiderOfflineActionKind.INCIDENT, reportVisit.roadside)
            } == true
            val canSend = !disconnected && current?.let(::canMutateRoute) == true && !detailLoading &&
                (current.offlineAction(RiderOfflineActionKind.INCIDENT, reportVisit.roadside) == null || offlineOutbox == null ||
                    canStageOffline(current, RiderOfflineActionKind.INCIDENT, reportVisit.roadside))
            val retry = trackedProblem?.takeIf {
                it.missionId == reportVisit.assignment.id && it.courierId == reportVisit.assignment.courierId
            }?.unconfirmedDraft
            val problem = when {
                denied -> RiderText.MissionReadDenied
                routeOfflineError != null -> routeOfflineError
                disconnected && !canQueue -> RiderText.OfflineMissions
                missionActionError != null -> missionActionError
                current == null && !detailLoading -> routeReadMessage ?: RiderText.FieldReportRouteChanged
                else -> null
            }
            val onCloseReport: () -> Unit = {
                incidentVisit = null
                missionActionError = null
            }
            val retryRead = (::refreshDetail).takeUnless { denied || submitting || detailLoading }
            val submitReport: (RiderProblemDraft) -> Unit = { draft ->
                if (canSend || canQueue) reportFieldProblem(current, draft, roadside = reportVisit.roadside)
            }
            val reportModifier = modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            key(reportVisit.assignment.id, reportVisit.assignment.courierId, reportVisit.assignment.pickupAt, reportVisit.roadside) {
                if (reportVisit.roadside) {
                    RiderRoadsideIncidentScreen(
                        mission = (current ?: reportVisit.assignment).takeUnless { denied || detailMissing },
                        retryDraft = retry,
                        submitting = submitting,
                        canSend = canSend,
                        canQueue = canQueue,
                        problem = problem,
                        onBack = onCloseReport,
                        onRetryRead = retryRead,
                        onSubmit = submitReport,
                        offlineRoute = formOfflineRoute,
                        modifier = reportModifier,
                    )
                } else {
                    IncidentReportScreen(
                        mission = current ?: reportVisit.assignment,
                        reasons = reportVisit.reasons,
                        retryDraft = retry,
                        submitting = submitting,
                        canSend = canSend,
                        problem = problem,
                        onBack = onCloseReport,
                        onRetryRead = retryRead,
                        onSubmit = submitReport,
                        canQueue = canQueue,
                        offlineRoute = formOfflineRoute,
                        modifier = reportModifier,
                    )
                }
            }
            return@CompositionLocalProvider
        }

        val proofVisit = deliveryProof?.takeIf {
            currentSection == RiderSection.ActiveRoute && it.missionId == selectedMissionId
        }
        if (proofVisit != null) {
            val proofBusy = missionActionInProgressId == proofVisit.missionId
            val proofDenied = missionsAccessDenied || detailDenied
            val proofOffline = routeDisconnected
            val scopedMission = routeForOfflineUi?.takeIf { !proofDenied && proofVisit.matches(it) }
            val proofMission = scopedMission?.takeIf {
                it.status == MissionStatus.PICKED_UP_FROM_SELLER && it.incident?.awaitingOperations != true
            }
            val confirmed = proofVisit.confirmed ||
                (scopedMission?.status == MissionStatus.DELIVERED_TO_CUSTOMER && !scopedMission.deliveredAt.isNullOrBlank())
            val proofError = when {
                confirmed -> null
                proofDenied -> RiderText.MissionReadDenied
                routeOfflineError != null -> routeOfflineError
                missionActionError != null -> missionActionError
                proofMission == null && !detailLoading && !proofOffline -> routeReadMessage ?: RiderText.DeliveryStepChanged
                else -> null
            }
            val canSubmit = !confirmed && !proofOffline && proofMission?.let(::canMutateRoute) == true &&
                (proofMission.offlineAction(RiderOfflineActionKind.HOME_DELIVERY) == null ||
                    offlineOutbox == null || canStageOffline(proofMission, RiderOfflineActionKind.HOME_DELIVERY))
            val canQueue = !confirmed && proofOffline && proofMission?.let {
                canStageOffline(it, RiderOfflineActionKind.HOME_DELIVERY)
            } == true

            fun confirmProof(pin: String, note: String) {
                val mission = proofMission ?: return
                if (!canSubmit && !canQueue) return
                val needsPin = ProofRequirement.DELIVERY_PIN in mission.proofRequirements
                val validPin = pin.takeIf { needsPin && it.length == 6 && it.all { digit -> digit in '0'..'9' } }
                val proofNote = note.trim().takeIf(String::isNotBlank)
                when {
                    needsPin && validPin == null -> missionActionError = RiderText.DeliveryPinRequired
                    !needsPin && proofNote == null -> missionActionError = RiderText.RouteDeliveryProof
                    validPin != null && proofNote?.contains(validPin) == true ->
                        missionActionError = RiderText.DeliveryProofContainsPin
                    offlineOutbox != null && mission.offlineAction(RiderOfflineActionKind.HOME_DELIVERY) != null ->
                        stageOfflineAction(
                            mission, RiderOfflineActionKind.HOME_DELIVERY, RiderOfflineInput.HomeProof(validPin, proofNote),
                        )
                    else -> updateMissionAction(mission, onConfirmed = { updated ->
                        if (deliveryProof == proofVisit && proofVisit.matches(updated) &&
                            updated.status == MissionStatus.DELIVERED_TO_CUSTOMER && !updated.deliveredAt.isNullOrBlank()
                        ) deliveryProof = proofVisit.copy(confirmed = true)
                    }) {
                        missionRepository.completeCustomerDeliveryWithReadback(mission, validPin, proofNote)
                    }
                }
            }

            fun closeProof() {
                if (proofBusy && !confirmed) return
                deliveryProof = null
                missionActionError = null
                if (confirmed) {
                    forgetActiveRoute(proofVisit.missionId)
                    selectedMissionId = null
                    coursesTab = CoursesTab.Completed
                    openSection(RiderSection.Missions)
                }
            }

            RiderBackHandler(enabled = true, onBack = ::closeProof)
            HomeDeliveryProofScreen(
                mission = proofMission,
                actionInProgress = proofBusy,
                isOffline = proofOffline && !proofDenied,
                actionError = proofError,
                isLoading = detailLoading && !proofDenied && !proofOffline,
                canSubmit = canSubmit,
                confirmed = confirmed,
                onBack = ::closeProof,
                onDone = ::closeProof,
                onProblem = { if (canSubmit || canQueue) openDeliveryIncident(proofMission) },
                onRefresh = (::refreshDetail).takeUnless { proofBusy || confirmed || proofDenied },
                onConfirm = ::confirmProof,
                onQueueOfflineProof = (::confirmProof).takeIf { canQueue },
                offlineRoute = formOfflineRoute,
                modifier = modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
                retainedDraft = proofDraft,
            )
            return@CompositionLocalProvider
        }

        if (displaySettingsOpen && viewingProfile) {
            val closeDisplaySettings = { displaySettingsOpen = false }
            RiderBackHandler(enabled = true, onBack = closeDisplaySettings)
            RiderDisplaySettingsScreen(
                language = language,
                onLanguageChange = ::changeLanguage,
                onBack = closeDisplaySettings,
                modifier = modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            )
            return@CompositionLocalProvider
        }
        if (zonesOpen && (viewingHome || viewingProfile)) {
            RiderDeliveryZonesFlow(
                api = zonePreferencesApi,
                offline = networkAvailable == false,
                onBack = { zonesOpen = false },
                onSaved = {
                    missionListConfirmed = false
                    workspaceScope.launch {
                        missionRefreshJob?.join()
                        refreshMissions()
                        refreshNotifications(showLoading = false)
                    }
                },
                modifier = modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            )
            return@CompositionLocalProvider
        }
        val goBack: () -> Unit = { backDestination?.let(::openSection) }
        RiderBackHandler(enabled = backDestination != null, onBack = goBack)
        if (homeSupportOpen) RiderSupportDialog(onClose = { homeSupportOpen = false })

        val colors = MaterialTheme.colorScheme
        val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        val focusManager = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        val hideKeyboard: (() -> Unit)? = if (keyboardVisible) {
            {
                focusManager.clearFocus()
                keyboard?.hide()
            }
        } else null
        val availabilityLabel = when {
            availabilityWriteInProgress -> RiderText.HomeAvailabilityUpdating
            networkAvailable == false -> RiderText.HomeOffline
            missionsAccessDenied || missionsOffline -> RiderText.HomeAvailabilityUnknown
            workAvailability?.reason == RiderWorkBlockReason.PAUSED -> RiderText.WorkUnavailable
            workAvailability?.reason == RiderWorkBlockReason.SELF_PAUSED -> RiderText.HomeOffersPaused
            workAvailability?.canTakeNewWork == true || workAvailability?.reason == RiderWorkBlockReason.AT_CAPACITY -> RiderText.HomeOnline
            workAvailability != null -> RiderText.WorkUnavailable
            else -> RiderText.HomeAvailabilityUnknown
        }
        val canChangeAvailability = workAvailability?.canChangeAvailability == true && !availabilityWriteInProgress &&
            !missionsAccessDenied && !missionsOffline && networkAvailable != false
        val offersEnabled = workAvailability?.availableForOffers ?: (workAvailability?.canTakeNewWork == true)
        val incomingOffer = if (viewingHome && offersEnabled && missionListConfirmed && !missionsLoading &&
            !missionsOffline && !missionsAccessDenied && networkAvailable != false &&
            missionActionInProgressId == null && !zonesOpen && !homeSupportOpen &&
            missions.none(RiderMission::isInProgress)
        ) {
            missions.firstOrNull {
                it.status == MissionStatus.OFFERED_TO_COURIER && it.courierId != null &&
                    it.offerAttempt != null && it.offerExpiresAt != null
            }
        } else null
        LaunchedEffect(lifecycle, incomingOffer?.id, incomingOffer?.offerAttempt) {
            if (incomingOffer != null) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                if (!incomingOffer.matchesOffer(lastPresentedOffer)) openOffer(incomingOffer)
            }
        }
        val confirmedPayoutSummary = payoutSummary.takeUnless { payoutLoading || payoutOffline || payoutAccessDenied }
        val loadHistoryMission: suspend (String) -> RiderMission? = remember(missionRepository) {
            { id -> missionRepository.getMission(id, includeRecipientDetails = false) }
        }
        val courseHistory: @Composable () -> Unit = {
            HistoryScreen(
                missions = missions,
                localMode = useLocalDemo,
                isLoading = missionsLoading || (!missionListConfirmed && !missionsOffline),
                isOffline = missionsOffline,
                accessDenied = missionsAccessDenied,
                payoutHistory = payoutHistory,
                payoutSummary = confirmedPayoutSummary,
                payoutLoading = payoutLoading,
                now = activityNow,
                onRefresh = ::refreshEarningsAndTrips,
                onRetry = ::refreshEarningsAndTrips,
                loadMission = loadHistoryMission,
                onSupport = { homeSupportOpen = true },
                modifier = Modifier.fillMaxSize(),
            )
        }
        val relayDepositRoute = currentSection == RiderSection.ActiveRoute && (detailMission ?: detailSummary)?.let {
            it.hasRecordedRelayDeposit() || (it.status == MissionStatus.PICKED_UP_FROM_SELLER &&
                it.destinationType == MissionDestinationType.RELAY_POINT && it.incident?.awaitingOperations != true)
        } == true
        Scaffold(
            modifier = modifier.fillMaxSize().background(colors.background)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            containerColor = colors.background,
            // The header and navigation own their vertical insets, as in Sequo.
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                val workspaceHeader = viewingCourses || viewingPayout || viewingProfile
                val headerBackground = when {
                    focusedOffer -> Modifier.background(colors.primaryContainer)
                    workspaceHeader -> Modifier.background(colors.surface)
                    else -> Modifier
                }
                Box(headerBackground.statusBarsPadding()) {
                    if (focusedOffer) {
                        Box(Modifier.fillMaxWidth().padding(top = 8.dp))
                    } else if (viewingHome) {
                        RiderHomeTopBar(
                            displayName = profile.displayName,
                            online = offersEnabled,
                            availabilityEnabled = canChangeAvailability,
                            availabilityLabel = appText(availabilityLabel),
                            onAvailabilityChange = ::setOfferAvailability,
                            notificationUnreadCount = notifications.count { it.showsUnreadBadge },
                            onNotifications = ::openNotifications,
                            onAccount = { openSection(RiderSection.Account) },
                            onActiveRoute = ::openActiveRoute,
                            onHistory = ::openHistory,
                            onOfflinePilot = { offlinePilotOpen = true },
                        )
                    } else if (workspaceHeader) {
                        val profileMenu: (@Composable () -> Unit)? = if (viewingProfile) {
                            {
                                RiderWorkspaceMenu(
                                    onActiveRoute = ::openActiveRoute,
                                    onHistory = ::openHistory,
                                    onOfflinePilot = { offlinePilotOpen = true },
                                )
                            }
                        } else null
                        RiderWorkspaceTopBar(
                            title = when {
                                viewingProfile -> RiderText.NavProfile
                                viewingPayout -> RiderText.EarningsTitle
                                else -> RiderText.CoursesTitle
                            },
                            displayName = profile.displayName,
                            online = offersEnabled && !missionsOffline && networkAvailable != false,
                            availabilityEnabled = canChangeAvailability,
                            availabilityLabel = appText(availabilityLabel),
                            onAvailabilityChange = ::setOfferAvailability,
                            notificationUnreadCount = notifications.count { it.showsUnreadBadge },
                            onNotifications = ::openNotifications,
                            onAccount = { openSection(RiderSection.Account) },
                            onHideKeyboard = hideKeyboard,
                            leadingContent = profileMenu,
                            showDivider = viewingProfile,
                        )
                    } else {
                        RiderTopBar(
                            sectionTitle = when {
                                showOfferLayout -> appText(RiderText.OfferNewTitle)
                                relayDepositRoute -> appText(RiderText.RelayRouteDetailsTitle)
                                else -> currentSection.label()
                            },
                            onBack = goBack.takeIf { backDestination != null },
                            backLabel = when (backDestination) {
                                RiderSection.Home -> RiderText.BackToHome
                                RiderSection.Account -> RiderText.BackToProfile
                                else -> RiderText.BackToMissions
                            },
                            missionOffer = showOfferLayout,
                            activeRoute = currentSection == RiderSection.ActiveRoute,
                            history = currentSection == RiderSection.History,
                            notificationUnreadCount = notifications.count { it.showsUnreadBadge },
                            onHideKeyboard = hideKeyboard,
                            onNotifications = ::openNotifications,
                        ) {
                            if (currentSection == RiderSection.ActiveRoute && !keyboardVisible) {
                                TextButton(onClick = ::openRoadsideIncident) {
                                    Text(appText(RiderText.RoadsideSos), color = colors.error)
                                }
                            }
                        }
                    }
                }
            },
            bottomBar = {
                if (!keyboardVisible && showBottomBar) {
                    val appearance = when {
                        currentSection == RiderSection.Home -> RiderBottomBarAppearance.Home
                        confirmedDecline != null -> RiderBottomBarAppearance.Offers
                        relayDepositRoute -> RiderBottomBarAppearance.Sequo
                        currentSection == RiderSection.ActiveRoute -> RiderBottomBarAppearance.SectionPill
                        currentSection == RiderSection.History -> RiderBottomBarAppearance.SectionPill
                        viewingCourses || viewingPayout || viewingProfile -> RiderBottomBarAppearance.Workspace
                        else -> RiderBottomBarAppearance.Standard
                    }
                    RiderBottomBar(
                        currentSection = currentSection,
                        appearance = appearance,
                        onSectionSelected = ::openSection,
                        modifier = Modifier.navigationBarsPadding(),
                    )
                }
            },
        ) { paddingValues ->
            Box(Modifier.fillMaxSize().padding(paddingValues).consumeWindowInsets(paddingValues)) {
                Column(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(listOf(colors.background, colors.background, colors.surfaceContainerLow)),
                    ),
                ) {
                    when (currentSection) {
                        RiderSection.Home -> {
                            val missionListKnown = missionListConfirmed && !missionsAccessDenied && !missionsOffline
                            val overview = remember(missions, missionListKnown, confirmedPayoutSummary, payoutHistory, activityNow) {
                                riderHomeOverview(missions, missionListKnown, confirmedPayoutSummary, payoutHistory, activityNow)
                            }
                            val offer = missions.firstOrNull {
                                it.status == MissionStatus.OFFERED_TO_COURIER && missionListKnown &&
                                    workAvailability?.canTakeNewWork == true && !availabilityWriteInProgress
                            }
                            val route = if (missionListKnown) homeRoute() else null
                            val status = when {
                                missionsAccessDenied -> RiderHomeStatus.AccessDenied
                                networkAvailable == false -> RiderHomeStatus.Offline
                                missionsOffline -> RiderHomeStatus.LoadFailed
                                offer != null -> RiderHomeStatus.OfferAvailable
                                route != null -> RiderHomeStatus.OnRoute
                                missionsLoading || !missionListConfirmed || availabilityWriteInProgress -> RiderHomeStatus.Loading
                                workAvailability?.reason in setOf(RiderWorkBlockReason.PAUSED, RiderWorkBlockReason.SELF_PAUSED) -> RiderHomeStatus.Paused
                                workAvailability?.canTakeNewWork == true -> RiderHomeStatus.Searching
                                workAvailability == null -> RiderHomeStatus.LoadFailed
                                else -> RiderHomeStatus.Unavailable
                            }
                            RiderHomeScreen(
                                metrics = overview.metrics,
                                status = status,
                                zone = profile.serviceZone.takeIf(String::isNotBlank),
                                nextMission = offer ?: route,
                                latestActivity = overview.latestActivity,
                                latestActivityKnown = missionListKnown,
                                onOpenNext = { if (it.status == MissionStatus.OFFERED_TO_COURIER) openOffer(it) else openRoute(it) },
                                onHistory = ::openHistory,
                                onPayout = { openSection(RiderSection.Payout) },
                                onZones = { zonesOpen = true },
                                onSupport = { roadsideHelpOpen = true },
                                onRefresh = {
                                    availabilityWriteFailed = false
                                    refreshMissions()
                                    refreshPayout()
                                },
                                availabilityFeedback = when {
                                    availabilityWriteInProgress -> appText(RiderText.HomeAvailabilityUpdating)
                                    availabilityWriteFailed -> appText(RiderText.HomeAvailabilityError)
                                    status == RiderHomeStatus.Unavailable && workAvailability?.reason != null ->
                                        appText(workAvailability.workStatusText())
                                    workAvailability?.reason == RiderWorkBlockReason.PAUSED ->
                                        appText(RiderText.CourierPausedForOffers)
                                    else -> null
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        RiderSection.Missions -> if (viewingOffer) MissionOfferScreen(
                            mission = currentOffer,
                            isLoading = detailLoading || (confirmedDecline != null && missionsLoading),
                            actionInProgress = missionActionInProgressId != null,
                            statusMessage = offerReadMessage,
                            actionErrorText = missionActionError,
                            onAccept = ::acceptMission,
                            onDecline = ::declineOffer,
                            onRefresh = ::refreshDetail,
                            modifier = Modifier.fillMaxSize().then(if (showBottomBar) Modifier else Modifier.navigationBarsPadding()),
                            declinedOfferType = confirmedDecline?.let {
                                missionModeText(it.deliveryOptionId, it.serviceType.name)
                                    .takeUnless { type -> type == appText(RiderText.NotAvailableYet) }
                            },
                            onBackToMissions = { openSection(RiderSection.Missions) },
                            onDismissOffer = goBack,
                            onOfferExpired = { expiredOffer = selectedOffer },
                        ) else {
                            val counts = remember(missions, missionListConfirmed, missionsAccessDenied) {
                                if (missionListConfirmed && !missionsAccessDenied) {
                                    missions.count { it.isInProgress() } to missions.historyEntries().size
                                } else null
                            }
                            CoursesTabs(
                                selectedTab = coursesTab,
                                activeCount = counts?.first,
                                completedCount = counts?.second,
                                onTabSelected = {
                                    if (coursesTab != it) {
                                        focusManager.clearFocus()
                                        keyboard?.hide()
                                        coursesTab = it
                                    }
                                },
                            )
                            if (availabilityWriteFailed) {
                                Text(
                                    appText(RiderText.HomeAvailabilityError),
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 7.dp)
                                        .semantics { liveRegion = LiveRegionMode.Polite },
                                    color = colors.error,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            Box(Modifier.weight(1f)) {
                                when (coursesTab) {
                                    CoursesTab.InProgress -> MissionsScreen(
                                        missions = missions,
                                        workAvailability = workAvailability,
                                        isListConfirmed = missionListConfirmed,
                                        localMode = useLocalDemo,
                                        isLoading = missionsLoading,
                                        isOffline = missionsOffline,
                                        accessDenied = missionsAccessDenied,
                                        actionInProgressMissionId = missionActionInProgressId,
                                        actionErrorText = missionActionError,
                                        actionStatusText = missionActionStatus,
                                        onRefresh = {
                                            availabilityWriteFailed = false
                                            refreshMissions()
                                        },
                                        onAcceptMission = ::acceptMission,
                                        onOfferClick = ::openOffer,
                                        onRouteClick = ::openRoute,
                                        onHome = { openSection(RiderSection.Home) },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    CoursesTab.Completed -> courseHistory()
                                }
                            }
                        }
                        RiderSection.ActiveRoute -> ActiveRouteScreen(
                            mission = detailMission,
                            cachedRoute = cachedRoute,
                            largerGuidanceText = navigationOptions.largerGuidanceText,
                            actionInProgress = missionActionInProgressId != null,
                            isOffline = routeDisconnected,
                            isLoading = detailLoading && !routeDisconnected,
                            accessDenied = missionsAccessDenied || detailDenied,
                            actionFailed = missionActionError != null || routeOfflineError != null,
                            actionErrorText = routeOfflineError ?: missionActionError,
                            offlineRoute = offlineRoute,
                            actionStatusText = missionActionStatus,
                            retryProblemDraft = trackedProblem?.takeIf { it.missionId == detailMission?.id }?.unconfirmedDraft,
                            releasedAssignment = releasedAssignment,
                            readMessage = routeReadMessage,
                            onRetryRead = when {
                                offlineQueueLoadFailed -> ::requestOfflineSync
                                routeDisconnected || waitingForProblemReadback -> ::refreshDetail
                                else -> null
                            },
                            onRefresh = ::refreshDetail,
                            onMarkPickupDone = { mission, custodyNote, receivedPackageCount ->
                                if (custodyNote.isNotBlank() && mission.status == MissionStatus.ACCEPTED_BY_COURIER &&
                                    receivedPackageCount == mission.expectedMerchantPickupCount()
                                ) {
                                    updateMissionAction(mission) {
                                        missionRepository.completePickupWithReadback(mission, custodyNote, receivedPackageCount)
                                    }
                                }
                            },
                            onOpenDeliveryProof = ::openHomeProof,
                            onConfirmRelayDeposit = { mission, slotCode, proof ->
                                updateMissionAction(mission) {
                                    missionRepository.completeRelayDepositWithReadback(mission, slotCode, proof)
                                }
                            },
                            onReportProblem = { mission, draft -> reportFieldProblem(mission, draft) },
                            onOpenDeliveryIncident = ::openDeliveryIncident,
                            onBackToMissions = {
                                selectedMissionId?.takeUnless { id ->
                                    offlineOutbox?.actions.orEmpty().any { it.missionId == id }
                                }?.let(::forgetActiveRoute)
                                selectedMissionId = null
                                trackedProblem = null
                                releasedAssignment = null
                                missionActionStatus = null
                                if (detailMission?.hasRecordedRelayDeposit() == true) coursesTab = CoursesTab.InProgress
                                currentSection = RiderSection.Missions
                            },
                            onCancelMission = ::cancelMission,
                            modifier = Modifier.fillMaxSize().then(if (showBottomBar) Modifier else Modifier.navigationBarsPadding()),
                        )
                        RiderSection.History -> courseHistory()
                        RiderSection.Payout -> PayoutScreen(
                            summary = payoutSummary,
                            history = payoutHistory,
                            isLoading = payoutLoading,
                            accessDenied = payoutAccessDenied,
                            isDemo = useLocalDemo,
                            isOffline = payoutNetworkUnavailable,
                            readFailed = payoutOffline,
                            onOpenWithdrawal = { withdrawalOpen = true },
                            onRefresh = ::refreshEarningsAndTrips,
                            onRetry = ::refreshEarningsAndTrips,
                            modifier = Modifier.fillMaxSize(),
                            missions = missions,
                            missionListKnown = missionListConfirmed && !missionsOffline && !missionsAccessDenied,
                            availabilityWriteFailed = availabilityWriteFailed,
                            now = activityNow,
                        )
                        RiderSection.Account -> AccountSettingsScreen(
                            profile = profile,
                            account = signedInUser.takeUnless { useLocalDemo },
                            workAvailability = workAvailability,
                            availabilityWriteFailed = availabilityWriteFailed,
                            onHistory = ::openHistory,
                            onZones = { zonesOpen = true },
                            onEarnings = { openSection(RiderSection.Payout) },
                            onMobileMoney = if (useLocalDemo) null else { { mobileMoneyOpen = true } },
                            language = language,
                            onDisplaySettings = { displaySettingsOpen = true },
                            notificationPreference = notificationPreference,
                            notificationsLoading = notificationsLoading,
                            notificationsOffline = notificationsOffline,
                            notificationsAccessDenied = notificationsAccessDenied,
                            notificationActionFailed = notificationActionFailed,
                            notificationPreferenceSaved = notificationPreferenceSaved,
                            notificationPreferenceLoaded = notificationPreferenceLoaded,
                            notificationWriteInProgress = notificationWriteInProgress,
                            onOpenInbox = ::openNotifications,
                            onNotificationsRefresh = { refreshNotifications() },
                            onNotificationPreferenceChange = ::saveNotificationPreference,
                            exitLabel = if (useLocalDemo) RiderText.ExitPreview else RiderText.SignOut,
                            onExitAccount = ::exitAccount,
                            exitEnabled = useLocalDemo || !authLoading,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

private fun applicantStatusCode(error: Throwable): Int = when (error) {
    is SequoApiException -> error.statusCode
    is AuthApiException -> error.statusCode ?: 0
    else -> 0
}

private fun applicantStatusError(error: Throwable): RiderText = when (applicantStatusCode(error)) {
    401, 403 -> RiderText.ApplicantSignInAgain
    404, 405, in 500..599 -> RiderText.ApplicantServiceUnavailable
    429 -> RiderText.ApplicantTryLater
    else -> RiderText.ApplicantLoadFailed
}

private fun RiderApplicationResponse.toProgress(): RiderApplicantProgress =
    RiderApplicantProgress(
        stage = RiderApplicantStage.valueOf(state),
        vehicleType = vehicleType,
        contactAvailable = contactAvailable,
        submittedAt = submittedAt,
        updatedAt = updatedAt,
        decisionMessage = decisionMessage,
        canAccessWorkspace = canAccessRiderWorkspace,
        reviewRequests = reviewRequests,
        verificationSites = verificationSites,
        inPersonVisit = verification?.visit?.takeIf { verification.method == RiderVerificationMethod.IN_PERSON },
        displayName = displayName?.takeIf(String::isNotBlank)
            ?: listOfNotNull(firstName, lastName).map(String::trim).filter(String::isNotEmpty).joinToString(" ").ifBlank { null },
    )

private fun RiderApplicantProgress.recordsReply(requestId: String): Boolean =
    reviewRequests.any { it.id == requestId && it.respondedAt != null }

private const val MissionRefreshIntervalMillis = 20_000L

private data class LastConfirmedRiderRoute(val mission: RiderMission, val at: Instant)

private fun RiderMission.sameOfflineRoute(other: RiderMission): Boolean =
    id == other.id && !courierId.isNullOrBlank() && courierId == other.courierId &&
        assignmentAttempt == other.assignmentAttempt && acceptedAt == other.acceptedAt &&
        pickupAt == other.pickupAt && status == other.status &&
        updatedAt == other.updatedAt && destinationType == other.destinationType && relayPointId == other.relayPointId

private data class DeliveryProofVisit(
    val missionId: String,
    val courierId: String,
    val pickupAt: String?,
    val confirmed: Boolean = false,
) {
    fun matches(mission: RiderMission): Boolean =
        missionId == mission.id && courierId == mission.courierId &&
            (pickupAt == null || pickupAt == mission.pickupAt) &&
            mission.destinationType == MissionDestinationType.CUSTOMER_ADDRESS
}

private data class OfferSelection(val missionId: String, val attempt: Long?)

private data class DeclinedOffer(
    val selection: OfferSelection,
    val deliveryOptionId: String?,
    val serviceType: MissionServiceType,
)

private data class OfferAcceptanceAttempt(val missionId: String, val offerSelection: OfferSelection?)

private data class MissionCancellationAttempt(val missionId: String, val assignmentAttempt: Long)

private fun RiderMission.matchesCancellation(attempt: MissionCancellationAttempt): Boolean =
    id == attempt.missionId && status == MissionStatus.ACCEPTED_BY_COURIER && assignmentAttempt == attempt.assignmentAttempt

private fun RiderMission.matchesOffer(selection: OfferSelection?): Boolean =
    selection != null && id == selection.missionId && status == MissionStatus.OFFERED_TO_COURIER && offerAttempt == selection.attempt

private fun List<RiderMission>.replaceMission(updated: RiderMission): List<RiderMission> =
    map { mission -> if (mission.id == updated.id) updated else mission }

private data class IncidentReportVisit(
    val assignment: RiderMission,
    val reasons: List<RiderProblemReason>,
    val roadside: Boolean = false,
) {
    fun matches(mission: RiderMission): Boolean =
        assignment.id == mission.id && assignment.courierId == mission.courierId &&
            assignment.assignmentAttempt == mission.assignmentAttempt && assignment.acceptedAt == mission.acceptedAt && assignment.pickupAt == mission.pickupAt &&
            assignment.status == mission.status && assignment.destinationType == mission.destinationType &&
            assignment.relayPointId == mission.relayPointId && assignment.currentStop == mission.currentStop
}

private data class TrackedProblem(
    val missionId: String,
    val courierId: String?,
    val reference: String,
    val idempotencyKey: String? = null,
    val unconfirmedReport: RiderProblemReport? = null,
) {
    val unconfirmedDraft: RiderProblemDraft? get() = unconfirmedReport?.draft
}

private fun missionActionText(error: Throwable): RiderText {
    if (error is RiderActionNeedsRetryException) return RiderText.MissionActionRetryAfterRenewal
    if (error is RiderPickupUnconfirmedException) return RiderText.PickupUnconfirmed
    if (error is RiderDeliveryUnconfirmedException) return RiderText.DeliveryUnconfirmed
    if (error is RiderRelayDepositUnconfirmedException) return RiderText.RelayDepositUnconfirmed
    val apiError = error as? RiderMissionApiException
    val code = apiError?.takeIf { it.statusCode in setOf(400, 409) }?.responseBody?.let { body ->
        runCatching {
            val payload = defaultNetworkJson.parseToJsonElement(body) as? JsonObject
            (payload?.get("code") as? JsonPrimitive)?.contentOrNull
        }.getOrNull()
    }
    return when (code) {
        "courier_paused" -> RiderText.CourierPausedForOffers
        "courier_self_paused" -> RiderText.HomeOffersPaused
        "courier_unavailable", "courier_not_found" -> RiderText.WorkAccountUnavailable
        "courier_workforce_unknown" -> RiderText.WorkforceConfirmationRequired
        "courier_vehicle_unknown" -> RiderText.WorkVehicleUnsupported
        "courier_fleet_mismatch" -> RiderText.OfferFleetMismatch
        "offer_expired" -> RiderText.OfferExpired
        "invalid_incident_photo" -> RiderText.IncidentPhotoRejected
        "invalid_problem_reason" -> RiderText.IncidentDetailsRequired
        "offer_unavailable" -> RiderText.OfferUnavailable
        "courier_pickup_zone_disabled" -> RiderText.OfferPickupZoneDisabled
        "courier_capacity_exhausted" -> RiderText.WorkAtCapacity
        "merchant_pickup_not_ready" -> RiderText.MerchantPickupNotReady
        "pickup_assignment_changed" -> RiderText.DeliveryStepChanged
        "pickup_package_count_mismatch" -> RiderText.PickupCountMismatch
        "courier_scope_mismatch" -> RiderText.MissionReadDenied
        "invalid_delivery_pin" -> RiderText.DeliveryPinInvalid
        "delivery_pin_attempts_exhausted" -> RiderText.DeliveryPinAttemptsExhausted
        "delivery_pin_expired" -> RiderText.DeliveryPinExpired
        "delivery_pin_not_found" -> RiderText.DeliveryPinUnavailable
        "delivery_pin_required" -> RiderText.DeliveryPinRequired
        "delivery_proof_contains_pin" -> RiderText.DeliveryProofContainsPin
        "relay_destination_mismatch" -> RiderText.RelayDepositDestinationChanged
        "relay_site_closed" -> RiderText.RelaySiteClosed
        "relay_site_unavailable" -> RiderText.RelaySiteUnavailable
        "relay_order_unavailable" -> RiderText.RelayOrderUnavailable
        "relay_slot_required" -> RiderText.RelaySlotRequired
        "relay_slot_occupied" -> RiderText.RelaySlotOccupied
        "relay_slot_unavailable" -> RiderText.RelaySlotUnavailable
        "relay_deposit_proof_required" -> RiderText.RelayDepositProofRequired
        "relay_deposit_conflict" -> RiderText.RelayDepositConflict
        "incident_route_changed", "incident_assignment_released" -> RiderText.FieldReportRouteChanged
        "invalid_mission_transition", "unsupported_delivery_destination", "idempotency_key_conflict" -> RiderText.DeliveryStepChanged
        else -> RiderText.MissionActionFailed
    }
}

private fun userFacingAuthError(error: Throwable): RiderText = authMessageText((error as? AuthApiException)?.userMessage)

private fun authMessageText(message: AuthUserMessage?): RiderText =
    when (message) {
        AuthUserMessage.TooManyAttempts,
        AuthUserMessage.SocialSignInUnavailable,
        AuthUserMessage.GoogleSignInUnavailable -> RiderText.AuthGoogleUnavailable
        AuthUserMessage.GoogleSignInTemporarilyUnavailable -> RiderText.AuthGoogleNotConfigured
        AuthUserMessage.ProfileLoadFailed -> RiderText.AuthProfileFailed
        AuthUserMessage.SessionRestoreFailed -> RiderText.AuthSessionEnded
        AuthUserMessage.RiderRoleRequired -> RiderText.AuthRiderRequired
        AuthUserMessage.RiderAccountUnavailable -> RiderText.AuthRiderAccountUnavailable
        AuthUserMessage.AccountUsesAnotherMethod -> RiderText.AuthGoogleLinkRequired
        AuthUserMessage.GoogleSignInExpired -> RiderText.AuthGoogleExpired
        AuthUserMessage.GoogleMissingEmail,
        AuthUserMessage.GoogleEmailUnverified -> RiderText.AuthGoogleVerifiedEmailRequired
        AuthUserMessage.GoogleSignInCouldNotVerify,
        null -> RiderText.AuthGoogleFailed
    }

private fun userFacingGoogleError(reason: GoogleSignInFailureReason): RiderText =
    when (reason) {
        GoogleSignInFailureReason.NotConfigured -> RiderText.AuthGoogleNotConfigured
        GoogleSignInFailureReason.Unavailable -> RiderText.AuthGoogleUnavailable
        GoogleSignInFailureReason.Failed,
        GoogleSignInFailureReason.Interrupted,
        GoogleSignInFailureReason.InProgress,
        -> RiderText.AuthGoogleFailed
    }
