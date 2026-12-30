package dev.orestegabo.sequorider.ui.payout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.ui.components.RiderActionButton
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.ui.components.RiderCard
import dev.orestegabo.sequorider.model.RiderPayoutAccount
import dev.orestegabo.sequorider.model.RiderPayoutAccountProvider
import dev.orestegabo.sequorider.model.normalizeRiderPayoutPhone

internal data class MobileMoneyDraft(
    val provider: RiderPayoutAccountProvider,
    val phoneNumber: String,
    val accountHolderName: String,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MobileMoneyForm(
    initial: RiderPayoutAccount?,
    busy: Boolean,
    canSubmit: Boolean,
    error: String?,
    onChange: () -> Unit,
    onBack: () -> Unit,
    onSupport: () -> Unit,
    onSubmit: (MobileMoneyDraft) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    var provider by remember(initial) { mutableStateOf(initial?.provider) }
    var number by remember(initial) { mutableStateOf(initial?.phoneNumber?.removePrefix("+228").orEmpty()) }
    var holder by remember(initial) { mutableStateOf(initial?.accountHolderName.orEmpty()) }
    val normalized = normalizeRiderPayoutPhone(number)
    val selected = provider
    val draft = if (selected != null && normalized != null && holder.isNotBlank()) {
        MobileMoneyDraft(selected, normalized, holder.trim())
    } else {
        null
    }
    Surface(modifier.fillMaxSize(), color = colors.background) {
        Column(Modifier.fillMaxSize().imePadding()) {
            MobileMoneyHeader(
                title = earningsText("Verify payout account", "Vérifier le compte Mobile Money"),
                subtitle = null,
                onBack = onBack,
                onSupport = onSupport,
                enabled = !busy,
            )
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = SequoDesign.ScreenGutter, vertical = SequoDesign.SectionGap),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RiderCard {
                    Column(Modifier.fillMaxWidth().padding(SequoDesign.CardPadding), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                        Column {
                            Text(
                                earningsText("Mobile Money provider", "Opérateur Mobile Money"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RiderPayoutAccountProvider.entries.forEach { option ->
                                    FilterChip(
                                        selected = provider == option,
                                        enabled = !busy,
                                        onClick = {
                                            provider = option
                                            onChange()
                                        },
                                        label = { Text(option.mobileMoneyLabel()) },
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = number,
                            onValueChange = { input ->
                                number = input.take(38)
                                onChange()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(earningsText("Receiving number", "Numéro de réception")) },
                            prefix = { if (!number.trimStart().startsWith("+")) Text("+228 ") },
                            supportingText = { Text(earningsText("8 digits from Togo", "8 chiffres du Togo")) },
                            singleLine = true,
                            enabled = !busy,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
                        )
                        OutlinedTextField(
                            value = holder,
                            onValueChange = {
                                holder = it.take(160)
                                onChange()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(earningsText("Registered holder name", "Nom du titulaire")) },
                            singleLine = true,
                            enabled = !busy,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                        )
                    }
                }
                MobileMoneyNameRule()
                if (error != null) {
                    Text(
                        error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = colors.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
            RiderActionButton(
                onClick = {
                    if (draft != null) {
                        focus.clearFocus()
                        onSubmit(draft)
                    }
                },
                enabled = draft != null && !busy && canSubmit,
                modifier = Modifier.fillMaxWidth().padding(horizontal = SequoDesign.ScreenGutter, vertical = 9.dp),
            ) {
                Text(
                    if (busy) earningsText("Submitting…", "Envoi en cours…")
                    else earningsText("Submit for verification", "Envoyer pour vérification"),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
