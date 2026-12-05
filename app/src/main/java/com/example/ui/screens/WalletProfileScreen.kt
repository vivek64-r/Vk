package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppSettings
import com.example.data.model.MemberStatus
import com.example.data.model.TxDirection
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.data.model.WithdrawalStatus
import com.example.data.repository.ImageCompressionHelper
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FullScreenImageDialog
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MemberCodeBadge
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.SessionViewModel
import com.example.ui.viewmodel.UiState
import com.example.ui.viewmodel.WalletViewModel
import kotlinx.coroutines.launch

private enum class WalletSubSection(val label: String) {
    WALLET("Wallet & Withdraw"),
    LEDGER("Transactions"),
    PROFILE("Profile & Settings")
}

@Composable
fun WalletProfileScreen(
    profile: UserProfile,
    settings: AppSettings,
    isDarkModeOverride: Boolean?,
    sessionViewModel: SessionViewModel,
    walletViewModel: WalletViewModel,
    onOpenSupport: () -> Unit,
    onSignOut: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val walletState by walletViewModel.myWallet.collectAsStateWithLifecycle()
    val txState by walletViewModel.transactions.collectAsStateWithLifecycle()
    val wdState by walletViewModel.withdrawals.collectAsStateWithLifecycle()
    val isBusy by walletViewModel.isBusy.collectAsStateWithLifecycle()

    val wallet = (walletState as? UiState.Success)?.data ?: Wallet(memberUid = profile.uid, memberCode = profile.memberCode)
    val allTx = ((txState as? UiState.Success)?.data ?: emptyList()).filter { it.memberUid == profile.uid }
    val allWd = ((wdState as? UiState.Success)?.data ?: emptyList()).filter { it.memberUid == profile.uid }

    var activeSub by remember { mutableStateOf(WalletSubSection.WALLET) }
    var showEditProfile by remember { mutableStateOf(false) }
    var showDevicesDialog by remember { mutableStateOf(false) }
    var legalDialogTitle by remember { mutableStateOf<String?>(null) }
    var legalDialogBody by remember { mutableStateOf("") }
    var previewProof by remember { mutableStateOf<String?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                ImageCompressionHelper.uploadOrCompressImage(
                    context = context,
                    uri = uri,
                    folder = "avatars",
                    ownerUid = profile.uid,
                    hdMaxDimension = 640,
                    hdQuality = 84,
                    fallbackMaxDimension = 360,
                    fallbackQuality = 65
                ).onSuccess { photoRef ->
                    sessionViewModel.updateProfile(
                        fullName = profile.fullName,
                        username = profile.username,
                        photoUrl = photoRef,
                        notifyPosts = profile.notifyPosts,
                        notifyWork = profile.notifyWork,
                        notifyWallet = profile.notifyWallet
                    )
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WalletSubSection.entries.forEach { sec ->
                    FilterChip(
                        selected = activeSub == sec,
                        onClick = { activeSub = sec },
                        label = { Text(sec.label) },
                        modifier = Modifier.testTag("wallet_sub_${sec.name.lowercase()}")
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeSub) {
                WalletSubSection.WALLET -> {
                    item {
                        WalletHeroCard(wallet = wallet)
                    }
                    item {
                        WalletBreakdownCard(wallet = wallet)
                    }
                    item {
                        WithdrawalFormCard(
                            wallet = wallet,
                            existingWithdrawals = allWd,
                            minWithdrawal = settings.minWithdrawalAmount,
                            isBusy = isBusy,
                            onSubmit = { amount ->
                                walletViewModel.requestWithdrawal(
                                    member = profile,
                                    wallet = wallet,
                                    existingWithdrawals = allWd,
                                    amount = amount,
                                    minWithdrawalAmount = settings.minWithdrawalAmount
                                ) {}
                            },
                            onValidationError = onShowToast
                        )
                    }
                    item {
                        Text("Payout Request History (${allWd.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    if (allWd.isEmpty()) {
                        item {
                            EmptyStateView("No payouts yet", "Submit a payout request once your balance meets ₹${settings.minWithdrawalAmount}.")
                        }
                    } else {
                        items(allWd, key = { it.id }) { wd ->
                            WithdrawalHistoryRow(wd = wd, onViewProof = { previewProof = it })
                        }
                    }
                }

                WalletSubSection.LEDGER -> {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Transactions Ledger (${allTx.size})", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    if (allTx.isEmpty()) {
                        item {
                            EmptyStateView("No transactions yet", "Task rewards, bonuses, referral credits, and withdrawals appear here.")
                        }
                    } else {
                        items(allTx, key = { it.id }) { tx ->
                            TransactionLedgerRow(tx = tx)
                        }
                    }
                }

                WalletSubSection.PROFILE -> {
                    item {
                        PrivateProfileHeaderCard(
                            profile = profile,
                            wallet = wallet,
                            onChangePhoto = {
                                avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            onEditProfile = { showEditProfile = true }
                        )
                    }

                    item {
                        SectionCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text("Appearance Theme", style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = isDarkModeOverride == null,
                                    onClick = { sessionViewModel.setThemeMode(null) },
                                    label = { Text("System") }
                                )
                                FilterChip(
                                    selected = isDarkModeOverride == false,
                                    onClick = { sessionViewModel.setThemeMode(false) },
                                    label = { Text("Light") }
                                )
                                FilterChip(
                                    selected = isDarkModeOverride == true,
                                    onClick = { sessionViewModel.setThemeMode(true) },
                                    label = { Text("Dark") }
                                )
                            }
                        }
                    }

                    item {
                        SectionCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(8.dp))
                                Text("Notification Preferences", style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(Modifier.height(8.dp))
                            ToggleSettingRow("Social Post Alerts", profile.notifyPosts) { checked ->
                                sessionViewModel.updateProfile(
                                    profile.fullName, profile.username,
                                    profile.photoUrl, checked, profile.notifyWork, profile.notifyWallet
                                )
                            }
                            ToggleSettingRow("Work & Deadline Alerts", profile.notifyWork) { checked ->
                                sessionViewModel.updateProfile(
                                    profile.fullName, profile.username,
                                    profile.photoUrl, profile.notifyPosts, checked, profile.notifyWallet
                                )
                            }
                            ToggleSettingRow("Wallet & Payout Alerts", profile.notifyWallet) { checked ->
                                sessionViewModel.updateProfile(
                                    profile.fullName, profile.username,
                                    profile.photoUrl, profile.notifyPosts, profile.notifyWork, checked
                                )
                            }
                        }
                    }

                    item {
                        SectionCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text("Account, Privacy & Support", style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = onOpenSupport,
                                modifier = Modifier.fillMaxWidth().testTag("open_support_center_button")
                            ) {
                                Icon(Icons.Filled.SupportAgent, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Open Support & Help Center (${settings.supportReplyTargetHours}h Reply)")
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { showDevicesDialog = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Devices, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Login Devices (${profile.devices.size})")
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        legalDialogTitle = "Privacy Policy"
                                        legalDialogBody = settings.privacySummary
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Privacy")
                                }
                                OutlinedButton(
                                    onClick = {
                                        legalDialogTitle = "Terms & Rules"
                                        legalDialogBody = settings.termsSummary
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Terms")
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = onSignOut,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth().testTag("logout_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Logout Safely")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditProfile) {
        EditProfileDialog(
            profile = profile,
            onSave = { fullName, username ->
                sessionViewModel.updateProfile(
                    fullName = fullName,
                    username = username,
                    photoUrl = profile.photoUrl,
                    notifyPosts = profile.notifyPosts,
                    notifyWork = profile.notifyWork,
                    notifyWallet = profile.notifyWallet
                )
                showEditProfile = false
            },
            onDismiss = { showEditProfile = false }
        )
    }

    if (showDevicesDialog) {
        AlertDialog(
            onDismissRequest = { showDevicesDialog = false },
            title = { Text("Logged-In Devices") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (profile.devices.isEmpty()) {
                        Text("Current Android Device")
                    } else {
                        profile.devices.forEach { dev ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(dev, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth().padding(10.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDevicesDialog = false }) { Text("Close") } }
        )
    }

    if (legalDialogTitle != null) {
        AlertDialog(
            onDismissRequest = { legalDialogTitle = null },
            title = { Text(legalDialogTitle ?: "") },
            text = { Text(legalDialogBody, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = { TextButton(onClick = { legalDialogTitle = null }) { Text("Done") } }
        )
    }

    previewProof?.let { img ->
        FullScreenImageDialog(imageSource = img, onDismiss = { previewProof = null })
    }
}

@Composable
private fun WalletHeroCard(wallet: Wallet) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            Color(0xFF0D47A1)
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text("Private Member Wallet", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                    Surface(shape = RoundedCornerShape(8.dp), color = Color.White.copy(alpha = 0.2f)) {
                        Text(
                            wallet.memberCode,
                            color = Color.White,
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Available Balance", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
                Text(
                    text = "₹${wallet.availableBalance}",
                    style = MaterialTheme.typography.displaySmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    WalletStatMini("Pending", "₹${wallet.pendingWithdrawal}")
                    WalletStatMini("Total Earning", "₹${wallet.totalEarning}")
                    WalletStatMini("Withdrawn", "₹${wallet.totalWithdrawn}")
                }
            }
        }
    }
}

@Composable
private fun WalletStatMini(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
        Text(value, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFamily, color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun WalletBreakdownCard(wallet: Wallet) {
    SectionCard {
        Text("Earnings & Adjustments Breakdown", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BreakdownChip("Bonus", "₹${wallet.bonusReceived}", StatusSuccess, Modifier.weight(1f))
            BreakdownChip("Referral", "₹${wallet.referralCommission}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BreakdownChip("Story Earning", "₹${wallet.storyEarning}", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
            BreakdownChip("Penalties", "₹${wallet.penaltyDeduction}", StatusError, Modifier.weight(1f))
        }
    }
}

@Composable
private fun BreakdownChip(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontFamily = JetBrainsMonoFamily, color = color, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun WithdrawalFormCard(
    wallet: Wallet,
    existingWithdrawals: List<WithdrawalRequest>,
    minWithdrawal: Long,
    isBusy: Boolean,
    onSubmit: (amount: Long) -> Unit,
    onValidationError: (String) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    val hasActiveRequest = existingWithdrawals.any {
        it.statusEnum in listOf(WithdrawalStatus.PENDING, WithdrawalStatus.APPROVED, WithdrawalStatus.PROCESSING)
    }

    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(8.dp))
            Text("Request Payout", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Minimum payout: ₹$minWithdrawal · Only 1 active request allowed at a time. Support verifies and settles payouts directly.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = StatusSuccess.copy(alpha = 0.1f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Fast Payout Target: Payments are targeted within 5 hours after approval. Task rewards credit only after verification.",
                style = MaterialTheme.typography.labelSmall,
                color = StatusSuccess,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = amountText,
            onValueChange = { ch -> amountText = ch.filter { it.isDigit() } },
            label = { Text("Amount (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("withdrawal_amount_input")
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                val amt = amountText.toLongOrNull() ?: 0L
                when {
                    hasActiveRequest -> onValidationError("An active payout request is already pending")
                    amt < minWithdrawal -> onValidationError("Minimum payout is ₹$minWithdrawal")
                    amt > 1_000_000L -> onValidationError("Maximum single payout is ₹10,00,000")
                    amt > wallet.availableBalance -> onValidationError("Insufficient available balance")
                    else -> {
                        onSubmit(amt)
                        amountText = ""
                    }
                }
            },
            enabled = !isBusy && !hasActiveRequest && wallet.availableBalance >= minWithdrawal,
            modifier = Modifier.fillMaxWidth().testTag("submit_withdrawal_button")
        ) {
            if (isBusy) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
            else Text(if (hasActiveRequest) "Active Request In Progress" else "Request Payout")
        }
    }
}

@Composable
private fun WithdrawalHistoryRow(wd: WithdrawalRequest, onViewProof: (String) -> Unit) {
    val tone = when (wd.statusEnum) {
        WithdrawalStatus.PAID -> BadgeTone.SUCCESS
        WithdrawalStatus.REJECTED -> BadgeTone.ERROR
        WithdrawalStatus.APPROVED, WithdrawalStatus.PROCESSING -> BadgeTone.INFO
        WithdrawalStatus.PENDING -> BadgeTone.WARNING
    }
    SectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("${wd.requestCode} · ₹${wd.amount}", style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFamily)
                Text("Direct Managed Payout", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StatusPill(wd.status, tone)
        }
        Spacer(Modifier.height(4.dp))
        Text(formatTimestamp(wd.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!wd.paymentRefId.isNullOrBlank()) {
            Text("UTR / Ref: ${wd.paymentRefId}", style = MaterialTheme.typography.labelSmall, color = StatusSuccess, fontFamily = JetBrainsMonoFamily)
        }
        if (!wd.adminRemarks.isNullOrBlank()) {
            Text("Note: ${wd.adminRemarks}", style = MaterialTheme.typography.bodySmall)
        }
        if (!wd.paymentProofImage.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = { onViewProof(wd.paymentProofImage) }) {
                Text("View Payment Proof")
            }
        }
    }
}

@Composable
private fun TransactionLedgerRow(tx: WalletTransaction) {
    val isCredit = tx.directionEnum == TxDirection.CREDIT
    SectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = (if (isCredit) StatusSuccess else StatusError).copy(alpha = 0.12f)
                ) {
                    Icon(
                        imageVector = if (isCredit) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                        contentDescription = tx.direction,
                        tint = if (isCredit) StatusSuccess else StatusError,
                        modifier = Modifier.padding(8.dp).size(18.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    val categoryLabel = if (tx.reasonCategory == "ADMIN_ADJUSTMENT") {
                        "ACCOUNT ADJUSTMENT"
                    } else {
                        tx.reasonCategory.replace('_', ' ')
                    }
                    Text("${tx.txCode} · $categoryLabel", style = MaterialTheme.typography.titleSmall)
                    if (tx.reasonNote.isNotBlank()) {
                        Text(tx.reasonNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = "Bal: ₹${tx.previousBalance} → ₹${tx.newBalance} · ${formatTimestamp(tx.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${if (isCredit) "+" else "-"}₹${tx.amount}",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFamily,
                    color = if (isCredit) StatusSuccess else StatusError,
                    fontWeight = FontWeight.Bold
                )
                Text(tx.status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PrivateProfileHeaderCard(
    profile: UserProfile,
    wallet: Wallet,
    onChangePhoto: () -> Unit,
    onEditProfile: () -> Unit
) {
    SectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.clickable { onChangePhoto() }) {
                MemberAvatar(profile.fullName, profile.photoUrl, size = 64.dp)
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.BottomEnd).size(22.dp)
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = "Change avatar", tint = Color.White, modifier = Modifier.padding(4.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(profile.fullName, style = MaterialTheme.typography.titleLarge)
                    MemberCodeBadge(profile.memberCode)
                }
                Text(
                    text = if (!profile.phoneNumber.isNullOrBlank()) "@${profile.username} · ${profile.phoneNumber}" else "@${profile.username} · ${profile.memberCode}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(
                        label = profile.status,
                        tone = if (profile.statusEnum == MemberStatus.ACTIVE) BadgeTone.SUCCESS else BadgeTone.WARNING
                    )
                    Text("Joined ${formatTimestamp(profile.joinedAt, "dd MMM yyyy")}", style = MaterialTheme.typography.labelSmall)
                }
            }
            IconButton(onClick = onEditProfile, modifier = Modifier.testTag("edit_profile_button")) {
                Icon(Icons.Filled.Edit, contentDescription = "Edit profile")
            }
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            ProfileMiniStat("Creators", "${profile.totalCreators}")
            ProfileMiniStat("Completed", "${profile.totalCompletedWork}")
            ProfileMiniStat("Earned", "₹${wallet.totalEarning}")
            ProfileMiniStat("Withdrawn", "₹${wallet.totalWithdrawn}")
            ProfileMiniStat("Balance", "₹${wallet.availableBalance}")
        }
    }
}

@Composable
private fun ProfileMiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ToggleSettingRow(title: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}

@Composable
private fun EditProfileDialog(
    profile: UserProfile,
    onSave: (fullName: String, username: String) -> Unit,
    onDismiss: () -> Unit
) {
    var fullName by remember { mutableStateOf(profile.fullName) }
    var username by remember { mutableStateOf(profile.username) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Private Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name") }, singleLine = true)
                OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(fullName, username) },
                enabled = fullName.isNotBlank() && username.trim().length >= 2
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
