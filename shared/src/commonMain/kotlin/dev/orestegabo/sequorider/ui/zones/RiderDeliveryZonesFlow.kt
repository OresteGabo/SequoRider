package dev.orestegabo.sequorider.ui.zones

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.orestegabo.sequorider.core.network.SequoApiException
import dev.orestegabo.sequorider.core.network.riderAccessDenied
import dev.orestegabo.sequorider.core.network.riderRequest
import dev.orestegabo.sequorider.core.zones.RiderZonePreferencesApiClient
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.model.RiderZonePreferences
import dev.orestegabo.sequorider.ui.navigation.RiderBackHandler
import kotlinx.coroutines.launch

@Composable
internal fun RiderDeliveryZonesFlow(
    api: RiderZonePreferencesApiClient?,
    offline: Boolean,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var edit by remember(api) { mutableStateOf<ZoneEdit?>(null) }
    var problem by remember(api) { mutableStateOf<Throwable?>(null) }
    var feedback by remember(api) { mutableStateOf<ZoneFeedback?>(null) }
    var loading by remember(api) { mutableStateOf(api != null && !offline) }
    var saving by remember(api) { mutableStateOf(false) }
    var helpOpen by remember { mutableStateOf(false) }
    var reload by remember(api) { mutableStateOf(0) }

    fun applyRead(snapshot: RiderZonePreferences) {
        val existing = edit
        edit = existing?.rebase(snapshot) ?: ZoneEdit(snapshot)
        if (existing?.isDirty == true && existing.snapshot.version != snapshot.version) {
            feedback = ZoneFeedback.REVIEW_CHANGES
        }
    }

    LaunchedEffect(api, offline, reload) {
        if (api == null || offline || saving) {
            loading = false
            return@LaunchedEffect
        }
        loading = true
        problem = null
        try {
            riderRequest { api.preferences() }
                .onSuccess(::applyRead)
                .onFailure { problem = it }
        } finally {
            loading = false
        }
    }

    fun save() {
        val current = edit ?: return
        if (api == null || offline || loading || saving || !current.isDirty) return
        saving = true
        feedback = null
        problem = null
        scope.launch {
            try {
                riderRequest { api.savePreferences(current.disabled, current.snapshot.version) }
                    .onSuccess {
                        edit = ZoneEdit(it)
                        feedback = ZoneFeedback.SAVED
                        onSaved()
                    }
                    .onFailure { error ->
                        when {
                            riderAccessDenied(error) -> problem = error
                            error is SequoApiException && error.statusCode in setOf(400, 409) -> {
                                riderRequest { api.preferences() }.onSuccess { latest ->
                                    applyRead(latest)
                                    feedback = ZoneFeedback.REVIEW_CHANGES
                                }.onFailure { problem = it }
                            }
                            else -> feedback = ZoneFeedback.SAVE_FAILED
                        }
                    }
            } finally {
                saving = false
            }
        }
    }

    val canEdit = api != null && !offline && !loading && !saving && problem == null
    val errorMessage = when {
        offline -> zoneText("You’re offline. Reconnect to save your preferences.", "Vous êtes hors ligne. Reconnectez-vous pour enregistrer vos préférences.")
        problem?.let(::riderAccessDenied) == true ->
            zoneText("Sign in again to manage your delivery zones.", "Reconnectez-vous pour gérer vos zones de livraison.")
        problem != null ->
            zoneText("Couldn’t load your delivery zones. Try again shortly.", "Impossible de charger vos zones de livraison. Réessayez dans un instant.")
        feedback == ZoneFeedback.SAVE_FAILED ->
            zoneText("We couldn’t confirm the save. Your selections are still here. Try saving again.", "L’enregistrement n’a pas pu être confirmé. Vos choix sont conservés. Réessayez.")
        else -> null
    }
    val message = errorMessage ?: when {
        api == null -> zoneText("Sign in as a rider to manage pickup zones.", "Connectez-vous avec un compte livreur pour gérer vos zones de retrait.")
        feedback == ZoneFeedback.SAVED -> zoneText("Preferences saved.", "Préférences enregistrées.")
        feedback == ZoneFeedback.REVIEW_CHANGES ->
            zoneText(
                "The saved preferences or available zones changed. Review your selections before saving.",
                "Les préférences enregistrées ou les zones disponibles ont changé. Vérifiez vos choix avant d’enregistrer.",
            )
        else -> null
    }
    RiderBackHandler(enabled = !helpOpen && !saving, onBack = onBack)
    RiderDeliveryZonesScreen(
        zones = edit?.snapshot?.zones,
        disabledZoneIds = edit?.disabled.orEmpty(),
        canEdit = canEdit,
        canSave = canEdit && edit?.isDirty == true,
        loading = loading,
        saving = saving,
        feedback = message,
        feedbackIsError = errorMessage != null,
        onToggle = { id, enabled ->
            edit = edit?.let {
                it.copy(disabled = if (enabled) it.disabled - id else it.disabled + id)
            }
            feedback = null
        },
        onSave = ::save,
        onBack = onBack,
        onHelp = { helpOpen = true },
        onRetry = if (problem != null && !offline) { { reload++ } } else null,
        modifier = modifier,
    )
    if (helpOpen) {
        AlertDialog(
            onDismissRequest = { helpOpen = false },
            title = { Text(zoneText("How delivery zones work", "Comment fonctionnent les zones de livraison")) },
            text = {
                Text(zoneText(
                    "All listed zones start enabled. Turn off a zone to stop receiving new offers for pickups there. Already accepted deliveries stay in your courses.",
                    "Toutes les zones de la liste sont activées par défaut. Désactivez une zone pour ne plus recevoir de nouvelles offres de retrait dans cette zone. Vos courses déjà acceptées restent accessibles.",
                ))
            },
            confirmButton = { TextButton(onClick = { helpOpen = false }) { Text(appText(RiderText.Dismiss)) } },
        )
    }
}

private data class ZoneEdit(
    val snapshot: RiderZonePreferences,
    val disabled: Set<String> = snapshot.disabledZoneIds,
) {
    val isDirty: Boolean get() = disabled != snapshot.disabledZoneIds

    fun rebase(latest: RiderZonePreferences): ZoneEdit {
        val changed = (disabled - snapshot.disabledZoneIds) + (snapshot.disabledZoneIds - disabled)
        val editedDisabled = disabled.intersect(changed).intersect(latest.zones.map { it.id }.toSet())
        return ZoneEdit(latest, (latest.disabledZoneIds - changed) + editedDisabled)
    }
}

private enum class ZoneFeedback { SAVED, REVIEW_CHANGES, SAVE_FAILED }
