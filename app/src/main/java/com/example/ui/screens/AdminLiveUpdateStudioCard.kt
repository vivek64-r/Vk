package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppSettings
import com.example.data.model.LiveCardTheme
import com.example.data.model.LiveFeatureFlags
import com.example.data.model.LiveHomeCard
import com.example.data.model.LiveHomeCardAction
import com.example.data.model.LiveUpdateConfigCodec
import com.example.data.model.LiveUpdateEvaluator
import com.example.data.model.LiveUpdateUiState
import com.example.data.model.UserProfile
import com.example.ui.components.BadgeTone
import com.example.ui.components.LiveBundleUpdateDialog
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.VipEmerald
import com.example.ui.viewmodel.AdminViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Admin Control Center card for Instant Live In-App Content & Feature Bundle Updates (No APK Needed).
 * Allows managing dynamic home offers/cards, live feature flags, release notes, live previewing,
 * and pushing one-tap live updates directly to active users.
 */
@Composable
fun AdminLiveUpdateStudioCard(
    settings: AppSettings,
    adminActor: UserProfile,
    adminViewModel: AdminViewModel
) {
    val scope = rememberCoroutineScope()

    var liveUpdateEnabled by remember(settings.liveUpdateEnabled) { mutableStateOf(settings.liveUpdateEnabled) }
    var liveBundleVersionStr by remember(settings.liveBundleVersion) { mutableStateOf(settings.liveBundleVersion.toString()) }
    var liveUpdateTitle by remember(settings.liveUpdateTitle) { mutableStateOf(settings.liveUpdateTitle) }
    var liveUpdateNotes by remember(settings.liveUpdateNotes) { mutableStateOf(settings.liveUpdateNotes) }

    val initialFlags = remember(settings.liveFeatureFlagsJson) { settings.parsedLiveFeatureFlags }
    var showOffersCarousel by remember(initialFlags) { mutableStateOf(initialFlags.showOffersCarousel) }
    var showCustomSpotlight by remember(initialFlags) { mutableStateOf(initialFlags.showCustomSpotlight) }
    var showStoryRewardChart by remember(initialFlags) { mutableStateOf(initialFlags.showStoryRewardChart) }
    var enableLiveContentSync by remember(initialFlags) { mutableStateOf(initialFlags.enableLiveContentSync) }

    var liveCards by remember(settings.liveHomeCardsJson) { mutableStateOf(settings.parsedLiveHomeCards) }
    var editingCard by remember { mutableStateOf<LiveHomeCard?>(null) }
    var showCardDialog by remember { mutableStateOf(false) }

    var showLivePreviewDialog by remember { mutableStateOf(false) }
    var previewUiState by remember { mutableStateOf<LiveUpdateUiState>(LiveUpdateUiState.Idle) }

    fun buildUpdatedSettings(bumpVersionIfNeeded: Boolean, enablePush: Boolean): AppSettings {
        val parsedVer = (liveBundleVersionStr.toIntOrNull() ?: settings.liveBundleVersion).coerceAtLeast(1)
        val finalVer = if (bumpVersionIfNeeded && parsedVer <= settings.liveBundleVersion) {
            settings.liveBundleVersion + 1
        } else {
            parsedVer
        }
        liveBundleVersionStr = finalVer.toString()
        liveUpdateEnabled = enablePush

        val flagsJson = LiveUpdateConfigCodec.encodeFeatureFlags(
            LiveFeatureFlags(
                showOffersCarousel = showOffersCarousel,
                showCustomSpotlight = showCustomSpotlight,
                showStoryRewardChart = showStoryRewardChart,
                showReferralPromo = initialFlags.showReferralPromo,
                enableLiveContentSync = enableLiveContentSync
            )
        )
        val cardsJson = LiveUpdateConfigCodec.encodeHomeCards(liveCards)

        return settings.copy(
            liveBundleVersion = finalVer,
            liveUpdateEnabled = enablePush,
            liveUpdateTitle = liveUpdateTitle.trim().ifBlank { "Live In-App Update Taiyar Hai!" },
            liveUpdateNotes = liveUpdateNotes.trim(),
            liveFeatureFlagsJson = flagsJson,
            liveHomeCardsJson = cardsJson
        )
    }

    SectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = VipEmerald
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Live Update Studio",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Instant · No APK",
                        style = MaterialTheme.typography.labelSmall,
                        color = VipEmerald,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            StatusPill(
                label = if (liveUpdateEnabled) "v${settings.liveBundleVersion} ON" else "v${settings.liveBundleVersion} Off",
                tone = if (liveUpdateEnabled) BadgeTone.SUCCESS else BadgeTone.NEUTRAL
            )
        }

        Spacer(Modifier.height(8.dp))
        StudioSwitchRow("Live Update Popup", liveUpdateEnabled) {
            liveUpdateEnabled = it
        }

        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = liveBundleVersionStr,
                onValueChange = { ch -> liveBundleVersionStr = ch.filter { it.isDigit() }.take(5) },
                label = { Text("Live Bundle Version") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("admin_live_bundle_version_input")
            )
            OutlinedButton(
                onClick = {
                    val next = (liveBundleVersionStr.toIntOrNull() ?: settings.liveBundleVersion) + 1
                    liveBundleVersionStr = next.toString()
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("+1 Bump", fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = liveUpdateTitle,
            onValueChange = { liveUpdateTitle = it.take(120) },
            label = { Text("Live Popup Title") },
            placeholder = { Text("Live In-App Update Taiyar Hai!") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_live_update_title_input")
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = liveUpdateNotes,
            onValueChange = { liveUpdateNotes = it.take(1500) },
            label = { Text("Is Live Update Me Kya Naya Hai") },
            placeholder = { Text("• Naye bonus offers live ho gaye hain\n• Updated earning tasks aur rewards") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_live_update_notes_input")
        )

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Spacer(Modifier.height(8.dp))

        Text(
            text = "Live Feature Flags (Instant ON / OFF)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
        StudioSwitchRow("Show Live Offers Carousel on Home", showOffersCarousel) { showOffersCarousel = it }
        StudioSwitchRow("Show Custom Spotlight Card", showCustomSpotlight) { showCustomSpotlight = it }
        StudioSwitchRow("Show Instagram Reward Chart Pill", showStoryRewardChart) { showStoryRewardChart = it }
        StudioSwitchRow("Enable In-App Live Content Sync", enableLiveContentSync) { enableLiveContentSync = it }

        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Dynamic Offers & Home Cards (${liveCards.size})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(
                onClick = {
                    editingCard = null
                    showCardDialog = true
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("admin_add_live_card_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Card")
            }
        }

        if (liveCards.isEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "No live cards yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                liveCards.forEach { card ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatusPill(
                                        label = card.badgeText.ifBlank { "LIVE" },
                                        tone = if (card.active) BadgeTone.SUCCESS else BadgeTone.NEUTRAL
                                    )
                                    Text(
                                        text = card.themeEnum.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = card.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${card.actionEnum.label} · CTA: ${card.ctaLabel.ifBlank { "Open" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = card.active,
                                onCheckedChange = { checked ->
                                    liveCards = liveCards.map {
                                        if (it.id == card.id) it.copy(active = checked) else it
                                    }
                                }
                            )
                            IconButton(onClick = {
                                editingCard = card
                                showCardDialog = true
                            }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit live card")
                            }
                            IconButton(onClick = {
                                liveCards = liveCards.filterNot { it.id == card.id }
                            }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Delete live card",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    previewUiState = LiveUpdateUiState.Idle
                    showLivePreviewDialog = true
                },
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("admin_live_update_preview_button")
            ) {
                Text("Preview Loader")
            }
            Button(
                onClick = {
                    val updated = buildUpdatedSettings(bumpVersionIfNeeded = true, enablePush = true)
                    adminViewModel.saveGlobalSettings(updated, adminActor)
                },
                colors = ButtonDefaults.buttonColors(containerColor = VipEmerald),
                modifier = Modifier
                    .weight(1.35f)
                    .minimumInteractiveComponentSize()
                    .testTag("admin_live_update_push_button")
            ) {
                Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Push Live Update", fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(6.dp))
        TextButton(
            onClick = {
                val updated = buildUpdatedSettings(bumpVersionIfNeeded = false, enablePush = liveUpdateEnabled)
                adminViewModel.saveGlobalSettings(updated, adminActor)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save Draft Only")
        }
    }

    if (showCardDialog) {
        LiveHomeCardEditorDialog(
            initial = editingCard,
            onDismiss = { showCardDialog = false },
            onSave = { saved ->
                liveCards = if (liveCards.any { it.id == saved.id }) {
                    liveCards.map { if (it.id == saved.id) saved else it }
                } else {
                    (liveCards + saved).take(12)
                }
                showCardDialog = false
            }
        )
    }

    if (showLivePreviewDialog) {
        val previewSettings = buildUpdatedSettings(bumpVersionIfNeeded = false, enablePush = true).let { s ->
            if (s.liveBundleVersion <= settings.liveBundleVersion) {
                s.copy(liveBundleVersion = settings.liveBundleVersion + 1)
            } else s
        }
        LiveBundleUpdateDialog(
            currentAppliedVersion = settings.liveBundleVersion,
            settings = previewSettings,
            uiState = previewUiState,
            isAdminPreview = true,
            onStartLiveUpdate = {
                scope.launch {
                    previewUiState = LiveUpdateUiState.Syncing(0.22f, 0, emptySet(), "Platform config aur feature toggles sync ho rahe hain...")
                    delay(450L)
                    previewUiState = LiveUpdateUiState.Syncing(0.52f, 1, setOf(0), "Naye offers, banners aur custom cards load ho rahe hain...")
                    delay(450L)
                    previewUiState = LiveUpdateUiState.Syncing(0.82f, 2, setOf(0, 1), "Earning tasks, reward rules aur AI knowledge refresh ho raha hai...")
                    delay(450L)
                    previewUiState = LiveUpdateUiState.Syncing(1.0f, 3, setOf(0, 1, 2, 3), "Saare naye updates apply ho gaye!")
                    delay(300L)
                    previewUiState = LiveUpdateUiState.Completed(
                        bundleVersion = previewSettings.liveBundleVersion,
                        summary = "Preview complete! Users ko yahi live loading screen bina screen chhode dikhegi."
                    )
                }
            },
            onDismissLater = {
                previewUiState = LiveUpdateUiState.Idle
                showLivePreviewDialog = false
            },
            onFinishCompleted = {
                previewUiState = LiveUpdateUiState.Idle
                showLivePreviewDialog = false
            }
        )
    }
}

@Composable
private fun StudioSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveHomeCardEditorDialog(
    initial: LiveHomeCard?,
    onDismiss: () -> Unit,
    onSave: (LiveHomeCard) -> Unit
) {
    var title by remember(initial) { mutableStateOf(initial?.title ?: "") }
    var subtitle by remember(initial) { mutableStateOf(initial?.subtitle ?: "") }
    var badge by remember(initial) { mutableStateOf(initial?.badgeText ?: "HOT OFFER") }
    var ctaLabel by remember(initial) { mutableStateOf(initial?.ctaLabel ?: "Explore Now") }
    var selectedAction by remember(initial) { mutableStateOf(initial?.actionEnum ?: LiveHomeCardAction.TASKS) }
    var actionTarget by remember(initial) { mutableStateOf(initial?.actionTarget ?: "") }
    var selectedTheme by remember(initial) { mutableStateOf(initial?.themeEnum ?: LiveCardTheme.GOLD_VIP) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "New Live Offer / Home Card" else "Edit Live Card",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = badge,
                    onValueChange = { badge = it.take(24) },
                    label = { Text("Badge Pill (e.g. HOT OFFER / NEW)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(90); errorMsg = null },
                    label = { Text("Card Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it.take(220) },
                    label = { Text("Short Description") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ctaLabel,
                    onValueChange = { ctaLabel = it.take(28) },
                    label = { Text("Button Text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Button Action", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LiveHomeCardAction.entries.forEach { act ->
                        FilterChip(
                            selected = selectedAction == act,
                            onClick = { selectedAction = act; errorMsg = null },
                            label = { Text(act.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                if (selectedAction == LiveHomeCardAction.URL) {
                    OutlinedTextField(
                        value = actionTarget,
                        onValueChange = { actionTarget = it.trim().take(500); errorMsg = null },
                        label = { Text("Target Link (https://...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text("Card Color Theme", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LiveCardTheme.entries.forEach { theme ->
                        FilterChip(
                            selected = selectedTheme == theme,
                            onClick = { selectedTheme = theme },
                            label = { Text(theme.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val candidate = LiveHomeCard(
                        id = initial?.id?.ifBlank { "card_${System.currentTimeMillis()}" } ?: "card_${System.currentTimeMillis()}",
                        title = title.trim(),
                        subtitle = subtitle.trim(),
                        badgeText = badge.trim(),
                        ctaLabel = ctaLabel.trim(),
                        actionType = selectedAction.name,
                        actionTarget = if (selectedAction == LiveHomeCardAction.URL) actionTarget.trim() else "",
                        colorTheme = selectedTheme.name,
                        active = initial?.active ?: true
                    )
                    val err = LiveUpdateEvaluator.validateLiveCard(candidate)
                    if (err != null) {
                        errorMsg = err
                    } else {
                        onSave(candidate)
                    }
                }
            ) {
                Text("Save Card")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
