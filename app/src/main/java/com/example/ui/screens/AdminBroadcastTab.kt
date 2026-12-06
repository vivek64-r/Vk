package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.notifications.BroadcastMessage
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.VipSegmentedTabs
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.BluePrimary
import com.example.ui.theme.OrangeAccent
import com.example.ui.theme.StatusError
import com.example.ui.theme.VipGold
import com.example.ui.theme.VipGoldBright
import com.example.ui.theme.VipMagenta
import com.example.ui.theme.VipObsidian
import com.example.ui.theme.VipObsidianMid

@Composable
fun AdminBroadcastTab(
    broadcasts: List<BroadcastMessage>,
    isSending: Boolean,
    memberCount: Int,
    onSendBroadcast: (title: String, body: String, priority: String, onDone: () -> Unit) -> Unit,
    onDeleteBroadcast: (BroadcastMessage) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var priorityIndex by remember { mutableIntStateOf(0) }
    val priorities = listOf("VIP", "URGENT", "NORMAL")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "broadcast_hero") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.Transparent,
                border = BorderStroke(1.2.dp, VipGold.copy(alpha = 0.65f)),
                shadowElevation = 6.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(VipObsidian, VipObsidianMid, BluePrimary, VipMagenta)
                            )
                        )
                        .padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = VipGold.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, VipGoldBright.copy(alpha = 0.7f)),
                            modifier = Modifier.size(50.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.NotificationsActive,
                                    contentDescription = "VIP Push Studio",
                                    tint = VipGoldBright,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "VIP Push Broadcast Studio",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "Send real Android notifications to every user who has installed yteem — reaches all phones automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                            Spacer(Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = VipGold.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, VipGoldBright.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    "All Installed Phones · $memberCount Registered Members",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = VipGoldBright,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "broadcast_composer") {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Create Broadcast Alert",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(10.dp))

                // 1-Tap Quick Templates
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SuggestionChip(
                        onClick = {
                            title = "New High-Pay Task Live!"
                            body = "Fresh YouTube, Instagram Story & Reel tasks are live now. Submit your link and earn fast!"
                            priorityIndex = 0
                        },
                        label = { Text("New Task") }
                    )
                    SuggestionChip(
                        onClick = {
                            title = "Payouts Credited!"
                            body = "Approved task rewards and payout requests have been processed. Check your VIP Wallet!"
                            priorityIndex = 2
                        },
                        label = { Text("Payout Sent") }
                    )
                    SuggestionChip(
                        onClick = {
                            title = "Limited VIP Bonus!"
                            body = "Complete today's Instagram & Facebook tasks before deadline to unlock VIP rewards!"
                            priorityIndex = 1
                        },
                        label = { Text("VIP Bonus") }
                    )
                }

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 70) title = it },
                    label = { Text("Notification Title *") },
                    placeholder = { Text("e.g., New ₹1000 Instagram Story Task Live!") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("broadcast_title_input")
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = body,
                    onValueChange = { if (it.length <= 260) body = it },
                    label = { Text("Notification Message *") },
                    placeholder = { Text("Write clear message that pops up on every user's mobile screen...") },
                    minLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("broadcast_body_input")
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    "Alert Priority",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                VipSegmentedTabs(
                    tabs = priorities,
                    selectedIndex = priorityIndex,
                    onSelect = { priorityIndex = it }
                )

                Spacer(Modifier.height(14.dp))

                val canSend = title.trim().length >= 2 && body.trim().length >= 2 && !isSending
                Button(
                    onClick = {
                        onSendBroadcast(
                            title.trim(),
                            body.trim(),
                            priorities[priorityIndex]
                        ) {
                            title = ""
                            body = ""
                        }
                    },
                    enabled = canSend,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (canSend) {
                                Brush.horizontalGradient(listOf(BluePrimary, VipMagenta, OrangeAccent))
                            } else {
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.surfaceVariant,
                                        MaterialTheme.colorScheme.surfaceVariant
                                    )
                                )
                            }
                        )
                        .testTag("send_broadcast_button")
                ) {
                    if (isSending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Sending to All Devices...", color = Color.White, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Send Push Notification to All Devices",
                            color = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        item(key = "broadcast_history_header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Sent Broadcasts (${broadcasts.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (broadcasts.isEmpty()) {
            item(key = "broadcast_empty") {
                EmptyStateView(
                    "No broadcasts sent yet",
                    "Send your first push notification above — every phone with yteem installed will get alerted."
                )
            }
        } else {
            items(broadcasts, key = { it.id }) { item ->
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val tone = when (item.priority.uppercase()) {
                                    "URGENT" -> BadgeTone.ERROR
                                    "VIP" -> BadgeTone.WARNING
                                    else -> BadgeTone.INFO
                                }
                                StatusPill(item.priority.uppercase(), tone)
                                if (item.createdAt != null) {
                                    Text(
                                        formatTimestamp(item.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                item.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                item.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { onDeleteBroadcast(item) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Delete broadcast",
                                tint = StatusError
                            )
                        }
                    }
                }
            }
        }
    }
}
