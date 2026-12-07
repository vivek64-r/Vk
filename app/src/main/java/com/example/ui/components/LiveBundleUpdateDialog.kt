package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AppSettings
import com.example.data.model.LiveUpdateUiState
import com.example.ui.theme.BluePrimary
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.VipEmerald
import com.example.ui.theme.VipGold
import com.example.ui.theme.VipGoldBright
import com.example.ui.theme.VipObsidian
import com.example.ui.theme.VipObsidianMid

private val LIVE_SYNC_STEP_LABELS = listOf(
    "Platform Config aur Feature Toggles",
    "Naye Offers, Banners aur Custom Cards",
    "Earning Tasks, Reward Rules aur AI Knowledge",
    "Current Screen par Live Apply"
)

/**
 * Floating In-App Live Content & Feature Bundle Update overlay.
 * Renders directly over the active screen without navigating away, runs a real multi-stage
 * live progress bar inside the modal, and applies all updated content immediately on screen.
 */
@Composable
fun LiveBundleUpdateDialog(
    currentAppliedVersion: Int,
    settings: AppSettings,
    uiState: LiveUpdateUiState,
    isAdminPreview: Boolean = false,
    onStartLiveUpdate: () -> Unit,
    onDismissLater: () -> Unit,
    onFinishCompleted: () -> Unit
) {
    val isSyncing = uiState is LiveUpdateUiState.Syncing
    val notes = settings.liveUpdateNotes.trim().ifBlank {
        "Naye live offers, updated earning tasks, feature toggles aur platform improvements bina APK download kiye seedha app ke andar load honge."
    }

    Dialog(
        onDismissRequest = {
            if (!isSyncing) {
                if (uiState is LiveUpdateUiState.Completed) onFinishCompleted() else onDismissLater()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = !isSyncing,
            dismissOnClickOutside = !isSyncing,
            usePlatformDefaultWidth = true
        )
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 10.dp,
            shadowElevation = 14.dp,
            border = BorderStroke(1.2.dp, VipEmerald.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("live_bundle_update_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Hero Gradient Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(VipObsidian, VipObsidianMid, Color(0xFF065F46))
                            )
                        )
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = VipEmerald.copy(alpha = 0.24f),
                                border = BorderStroke(1.4.dp, VipGoldBright),
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = when (uiState) {
                                            is LiveUpdateUiState.Completed -> Icons.Filled.Verified
                                            is LiveUpdateUiState.Error -> Icons.Filled.ErrorOutline
                                            else -> Icons.Filled.Bolt
                                        },
                                        contentDescription = "Live In-App Update",
                                        tint = VipGoldBright,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = VipEmerald.copy(alpha = 0.26f),
                                    border = BorderStroke(1.dp, VipEmerald.copy(alpha = 0.85f))
                                ) {
                                    Text(
                                        text = if (isAdminPreview) {
                                            "ADMIN PREVIEW · LIVE IN-APP LOADER"
                                        } else {
                                            "LIVE IN-APP UPDATE · NO APK NEEDED"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = settings.liveUpdateTitle.trim().ifBlank { "Live In-App Update Taiyar Hai!" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "Current: Live v$currentAppliedVersion",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Text("→", color = VipGoldBright, fontWeight = FontWeight.Bold)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = StatusSuccess.copy(alpha = 0.30f),
                                border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.8f))
                            ) {
                                Text(
                                    text = "New: Live v${settings.liveBundleVersion}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Smoothly Animated Body Transitions (Prompt -> Live Loading -> Completed / Error)
                AnimatedContent(
                    targetState = uiState,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(180))
                    },
                    label = "live_update_modal_state"
                ) { state ->
                    when (state) {
                        is LiveUpdateUiState.Idle -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.NewReleases,
                                        contentDescription = null,
                                        tint = VipEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Is Live Update Me Kya Naya Hai",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 170.dp)
                                ) {
                                    Text(
                                        text = notes,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier
                                            .verticalScroll(rememberScrollState())
                                            .padding(12.dp)
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(VipEmerald.copy(alpha = 0.11f))
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = VipEmerald,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Bina screen chhode aur bina APK download kiye yahi par load hokar 2 second me update ho jayega.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onDismissLater,
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("live_update_later_button")
                                    ) {
                                        Text("Baad Me", fontWeight = FontWeight.SemiBold)
                                    }
                                    Button(
                                        onClick = onStartLiveUpdate,
                                        colors = ButtonDefaults.buttonColors(containerColor = VipEmerald),
                                        modifier = Modifier
                                            .weight(1.35f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("live_update_now_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Bolt,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Update Now", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        is LiveUpdateUiState.Syncing -> {
                            val animatedProgress by animateFloatAsState(
                                targetValue = state.progress.coerceIn(0.05f, 1f),
                                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                                label = "live_sync_progress"
                            )
                            val percent = (animatedProgress * 100f).toInt().coerceIn(1, 100)

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "App Me Live Update Load Ho Raha Hai...",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(99.dp),
                                        color = VipEmerald.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "$percent%",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = VipEmerald,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                LinearProgressIndicator(
                                    progress = { animatedProgress },
                                    color = VipEmerald,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .testTag("live_update_progress_bar")
                                )

                                Text(
                                    text = state.statusMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    LIVE_SYNC_STEP_LABELS.forEachIndexed { idx, label ->
                                        val done = idx in state.completedSteps
                                        val active = idx == state.activeStepIndex && !done
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    when {
                                                        done -> StatusSuccess.copy(alpha = 0.10f)
                                                        active -> BluePrimary.copy(alpha = 0.10f)
                                                        else -> Color.Transparent
                                                    }
                                                )
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            when {
                                                done -> Icon(
                                                    imageVector = Icons.Filled.CheckCircle,
                                                    contentDescription = "Done",
                                                    tint = StatusSuccess,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                active -> CircularProgressIndicator(
                                                    strokeWidth = 2.dp,
                                                    color = BluePrimary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                else -> Box(
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .padding(5.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                                )
                                            }
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = if (active || done) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (done || active) {
                                                    MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        is LiveUpdateUiState.Completed -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = StatusSuccess.copy(alpha = 0.16f),
                                    border = BorderStroke(1.5.dp, StatusSuccess),
                                    modifier = Modifier.size(62.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = "Update Complete",
                                            tint = StatusSuccess,
                                            modifier = Modifier.size(36.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Live Update Complete!",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = state.summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = onFinishCompleted,
                                    colors = ButtonDefaults.buttonColors(containerColor = VipEmerald),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("live_update_done_button")
                                ) {
                                    Text("Continue on Current Screen", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        is LiveUpdateUiState.Error -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                        Text(
                                            text = state.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onDismissLater,
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                    ) {
                                        Text("Baad Me")
                                    }
                                    Button(
                                        onClick = onStartLiveUpdate,
                                        colors = ButtonDefaults.buttonColors(containerColor = BluePrimary),
                                        modifier = Modifier
                                            .weight(1.35f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("live_update_retry_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Dobara Try Karein", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
