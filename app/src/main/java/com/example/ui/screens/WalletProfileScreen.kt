package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppSettings
import com.example.data.model.MemberStatus
import com.example.data.model.PayoutDetailsValidator
import com.example.data.model.PayoutMethod
import com.example.data.model.TxDirection
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.data.model.WithdrawalStatus
import com.example.data.repository.ImageCompressionHelper
import com.example.ui.components.BadgeTone
import com.example.ui.components.ColorfulIconBadge
import com.example.ui.components.FullScreenImageDialog
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MemberCodeBadge
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.VipSegmentedTabs
import com.example.ui.components.YteemIconGradients
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.VipCyan
import com.example.ui.theme.VipGold
import com.example.ui.theme.VipGoldBright
import com.example.ui.theme.VipMagenta
import com.example.ui.theme.VipObsidian
import com.example.ui.theme.VipObsidianMid
import com.example.ui.theme.VipViolet
import com.example.ui.viewmodel.SessionViewModel
import com.example.ui.viewmodel.UiState
import com.example.ui.viewmodel.WalletViewModel
import kotlinx.coroutines.launch

private enum class WalletSubSection {
    WALLET,
    PROFILE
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

    val wallet = (walletState as? UiState.Success)?.data
        ?: Wallet(memberUid = profile.uid, memberCode = profile.memberCode)
    val allTx = ((txState as? UiState.Success)?.data ?: emptyList()).filter { it.memberUid == profile.uid }
    val allWd = ((wdState as? UiState.Success)?.data ?: emptyList()).filter { it.memberUid == profile.uid }

    var activeSub by remember { mutableStateOf(WalletSubSection.WALLET) }
    var historyTabIndex by remember { mutableIntStateOf(0) } // 0 = Withdrawals, 1 = History
    var showEditProfile by remember { mutableStateOf(false) }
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
        Box(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            VipSegmentedTabs(
                tabs = listOf("Wallet", "Profile"),
                selectedIndex = if (activeSub == WalletSubSection.WALLET) 0 else 1,
                onSelect = { idx ->
                    activeSub = if (idx == 0) WalletSubSection.WALLET else WalletSubSection.PROFILE
                }
            )
        }

        LazyColumn(
            modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (activeSub) {
                WalletSubSection.WALLET -> {
                    item {
                        WalletHeroCard(wallet = wallet)
                    }
                    item {
                        WithdrawalFormCard(
                            profile = profile,
                            wallet = wallet,
                            existingWithdrawals = allWd,
                            minWithdrawal = settings.minWithdrawalAmount,
                            isBusy = isBusy,
                            onSubmit = { amount, method, upiId, holder, accNo, ifsc, onSuccess ->
                                walletViewModel.requestWithdrawal(
                                    member = profile,
                                    wallet = wallet,
                                    existingWithdrawals = allWd,
                                    amount = amount,
                                    minWithdrawalAmount = settings.minWithdrawalAmount,
                                    payoutMethod = method,
                                    upiId = upiId,
                                    bankAccountHolder = holder,
                                    bankAccountNumber = accNo,
                                    bankIfscCode = ifsc,
                                    onDone = onSuccess
                                )
                            },
                            onValidationError = onShowToast
                        )
                    }
                    item {
                        VipSegmentedTabs(
                            tabs = listOf("Withdrawals (${allWd.size})", "History (${allTx.size})"),
                            selectedIndex = historyTabIndex,
                            onSelect = { historyTabIndex = it }
                        )
                    }
                    if (historyTabIndex == 0) {
                        if (allWd.isEmpty()) {
                            item {
                                CompactEmptyCard(text = "No withdrawals yet")
                            }
                        } else {
                            items(allWd, key = { it.id }) { wd ->
                                WithdrawalHistoryRow(wd = wd, onViewProof = { previewProof = it })
                            }
                        }
                    } else {
                        if (allTx.isEmpty()) {
                            item {
                                CompactEmptyCard(text = "No transactions yet")
                            }
                        } else {
                            items(allTx.take(25), key = { it.id }) { tx ->
                                TransactionLedgerRow(tx = tx)
                            }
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
                                ColorfulIconBadge(
                                    icon = Icons.Filled.Palette,
                                    contentDescription = null,
                                    gradientColors = YteemIconGradients.VioletPink,
                                    containerSize = 34.dp,
                                    iconSize = 18.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Theme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(10.dp))
                            VipSegmentedTabs(
                                tabs = listOf("Auto", "Light", "Dark"),
                                selectedIndex = when (isDarkModeOverride) {
                                    null -> 0
                                    false -> 1
                                    true -> 2
                                },
                                onSelect = { idx ->
                                    sessionViewModel.setThemeMode(
                                        when (idx) {
                                            1 -> false
                                            2 -> true
                                            else -> null
                                        }
                                    )
                                }
                            )
                        }
                    }

                    item {
                        SectionCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ColorfulIconBadge(
                                    icon = Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    gradientColors = YteemIconGradients.GoldAmber,
                                    containerSize = 34.dp,
                                    iconSize = 18.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Notifications", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(6.dp))
                            ToggleSettingRow("Tasks & Rewards", profile.notifyWork) { checked ->
                                sessionViewModel.updateProfile(
                                    profile.fullName, profile.username,
                                    profile.photoUrl, profile.notifyPosts, checked, profile.notifyWallet
                                )
                            }
                            ToggleSettingRow("Wallet & Payouts", profile.notifyWallet) { checked ->
                                sessionViewModel.updateProfile(
                                    profile.fullName, profile.username,
                                    profile.photoUrl, profile.notifyPosts, profile.notifyWork, checked
                                )
                            }
                            ToggleSettingRow("Feed Updates", profile.notifyPosts) { checked ->
                                sessionViewModel.updateProfile(
                                    profile.fullName, profile.username,
                                    profile.photoUrl, checked, profile.notifyWork, profile.notifyWallet
                                )
                            }
                        }
                    }

                    item {
                        SectionCard {
                            OutlinedButton(
                                onClick = onOpenSupport,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("open_support_center_button")
                            ) {
                                Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = VipCyan, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Help & Support", fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = onSignOut,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth().testTag("logout_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Logout")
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

    previewProof?.let { img ->
        FullScreenImageDialog(imageSource = img, onDismiss = { previewProof = null })
    }
}

@Composable
private fun WalletHeroCard(wallet: Wallet) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(
            1.dp,
            Brush.linearGradient(listOf(VipGoldBright.copy(alpha = 0.7f), VipMagenta.copy(alpha = 0.5f)))
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(VipObsidian, VipObsidianMid, VipViolet, VipMagenta.copy(alpha = 0.85f))
                    )
                )
                .padding(20.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ColorfulIconBadge(
                            icon = Icons.Filled.AccountBalanceWallet,
                            contentDescription = null,
                            gradientColors = YteemIconGradients.GoldAmber,
                            containerSize = 36.dp,
                            iconSize = 19.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Balance",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(shape = RoundedCornerShape(99.dp), color = VipGold.copy(alpha = 0.24f)) {
                        Text(
                            wallet.memberCode,
                            color = VipGoldBright,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "₹${wallet.availableBalance}",
                    style = MaterialTheme.typography.displaySmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = VipGoldBright,
                    fontWeight = FontWeight.Black
                )
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.22f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        WalletStatMini("Pending", "₹${wallet.pendingWithdrawal}")
                        WalletStatMini("Earned", "₹${wallet.totalEarning}")
                        WalletStatMini("Withdrawn", "₹${wallet.totalWithdrawn}")
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletStatMini(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
        Text(
            value,
            style = MaterialTheme.typography.titleSmall,
            fontFamily = JetBrainsMonoFamily,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun WithdrawalFormCard(
    profile: UserProfile,
    wallet: Wallet,
    existingWithdrawals: List<WithdrawalRequest>,
    minWithdrawal: Long,
    isBusy: Boolean,
    onSubmit: (
        amount: Long,
        payoutMethod: PayoutMethod,
        upiId: String,
        bankAccountHolder: String,
        bankAccountNumber: String,
        bankIfscCode: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onValidationError: (String) -> Unit
) {
    var payoutMethod by remember { mutableStateOf(PayoutMethod.UPI) }
    var amountText by remember { mutableStateOf("") }
    var upiId by remember(profile.upiId) { mutableStateOf(profile.upiId.orEmpty()) }
    var accountHolder by remember(profile.fullName) { mutableStateOf(profile.fullName) }
    var accountNumber by remember { mutableStateOf("") }
    var ifscCode by remember { mutableStateOf("") }

    val hasActiveRequest = existingWithdrawals.any {
        it.statusEnum in listOf(WithdrawalStatus.PENDING, WithdrawalStatus.APPROVED, WithdrawalStatus.PROCESSING)
    }

    val enteredAmount = amountText.toLongOrNull() ?: 0L
    val isPayoutValid = when (payoutMethod) {
        PayoutMethod.UPI -> PayoutDetailsValidator.isValidUpiId(upiId)
        PayoutMethod.BANK -> PayoutDetailsValidator.validateBankAccount(accountHolder, accountNumber, ifscCode) == null
    }
    val canSubmit = !isBusy &&
        !hasActiveRequest &&
        enteredAmount >= minWithdrawal &&
        enteredAmount <= wallet.availableBalance &&
        enteredAmount <= 1_000_000L &&
        isPayoutValid

    SectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ColorfulIconBadge(
                    icon = Icons.Filled.Payments,
                    contentDescription = null,
                    gradientColors = YteemIconGradients.WalletEmeraldGold,
                    containerSize = 34.dp,
                    iconSize = 18.dp
                )
                Spacer(Modifier.width(10.dp))
                Text("Withdraw", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            ) {
                Text(
                    text = "Min ₹$minWithdrawal",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        VipSegmentedTabs(
            tabs = listOf("UPI ID", "Bank Account"),
            selectedIndex = if (payoutMethod == PayoutMethod.UPI) 0 else 1,
            onSelect = { idx ->
                payoutMethod = if (idx == 0) PayoutMethod.UPI else PayoutMethod.BANK
            }
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = amountText,
            onValueChange = { ch -> amountText = ch.filter { it.isDigit() }.take(7) },
            label = { Text("Amount (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("withdrawal_amount_input")
        )

        Spacer(Modifier.height(10.dp))

        AnimatedContent(targetState = payoutMethod, label = "payout_method_fields") { method ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (method) {
                    PayoutMethod.UPI -> {
                        val upiError = if (upiId.isNotBlank()) PayoutDetailsValidator.validateUpiId(upiId) else null
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "UPI ID",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = upiId,
                                onValueChange = { upiId = it.trim() },
                                placeholder = {
                                    Text(
                                        text = "e.g. 9876543210@ybl",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                    )
                                },
                                leadingIcon = { Icon(Icons.Filled.QrCode2, contentDescription = null, tint = VipViolet) },
                                isError = upiError != null,
                                supportingText = upiError?.let { msg -> { Text(msg) } },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("withdrawal_upi_input")
                            )
                        }
                    }

                    PayoutMethod.BANK -> {
                        val accError = if (accountNumber.isNotBlank() && !PayoutDetailsValidator.isValidAccountNumber(accountNumber)) {
                            "9–18 digits required"
                        } else null
                        val ifscError = if (ifscCode.isNotBlank() && !PayoutDetailsValidator.isValidIfscCode(ifscCode)) {
                            "Format: SBIN0001234"
                        } else null

                        OutlinedTextField(
                            value = accountHolder,
                            onValueChange = { accountHolder = it.take(80) },
                            label = { Text("Account Holder Name") },
                            leadingIcon = { Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = StatusInfo) },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("withdrawal_holder_input")
                        )

                        OutlinedTextField(
                            value = accountNumber,
                            onValueChange = { accountNumber = PayoutDetailsValidator.normalizeAccountNumber(it) },
                            label = { Text("Bank Account Number") },
                            isError = accError != null,
                            supportingText = accError?.let { msg -> { Text(msg) } },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("withdrawal_account_input")
                        )

                        OutlinedTextField(
                            value = ifscCode,
                            onValueChange = { ifscCode = PayoutDetailsValidator.normalizeIfscCode(it) },
                            label = { Text("IFSC Code") },
                            placeholder = { Text("SBIN0001234") },
                            isError = ifscError != null,
                            supportingText = ifscError?.let { msg -> { Text(msg) } },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("withdrawal_ifsc_input")
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Button(
            onClick = {
                val amt = amountText.toLongOrNull() ?: 0L
                val payoutErr = when (payoutMethod) {
                    PayoutMethod.UPI -> PayoutDetailsValidator.validateUpiId(upiId)
                    PayoutMethod.BANK -> PayoutDetailsValidator.validateBankAccount(accountHolder, accountNumber, ifscCode)
                }
                when {
                    hasActiveRequest -> onValidationError("Active withdrawal already pending")
                    amt < minWithdrawal -> onValidationError("Minimum withdrawal is ₹$minWithdrawal")
                    amt > 1_000_000L -> onValidationError("Maximum single withdrawal is ₹10,00,000")
                    amt > wallet.availableBalance -> onValidationError("Insufficient balance")
                    payoutErr != null -> onValidationError(payoutErr)
                    else -> {
                        onSubmit(
                            amt,
                            payoutMethod,
                            upiId,
                            accountHolder,
                            accountNumber,
                            ifscCode
                        ) {
                            amountText = ""
                            if (payoutMethod == PayoutMethod.BANK) {
                                accountNumber = ""
                                ifscCode = ""
                            }
                        }
                    }
                }
            },
            enabled = canSubmit,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("submit_withdrawal_button")
        ) {
            if (isBusy) {
                CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Text(
                    text = "Withdrawal Request",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun CompactEmptyCard(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)
        )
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "₹${wd.amount}",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = wd.userPayoutSummary(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${wd.requestCode} · ${formatTimestamp(wd.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(wd.status, tone)
        }
        if (!wd.paymentRefId.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "UTR: ${wd.paymentRefId}",
                style = MaterialTheme.typography.labelSmall,
                color = StatusSuccess,
                fontFamily = JetBrainsMonoFamily
            )
        }
        if (!wd.adminRemarks.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(wd.adminRemarks, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!wd.paymentProofImage.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { onViewProof(wd.paymentProofImage) },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("View Proof")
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
                ColorfulIconBadge(
                    icon = if (isCredit) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                    contentDescription = tx.direction,
                    gradientColors = if (isCredit) YteemIconGradients.EmeraldTeal else YteemIconGradients.CrimsonRed,
                    containerSize = 36.dp,
                    iconSize = 18.dp
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    val categoryLabel = when (tx.reasonCategory) {
                        "ADMIN_ADJUSTMENT" -> "Adjustment"
                        else -> tx.reasonCategory.replace('_', ' ').lowercase()
                            .replaceFirstChar { it.uppercase() }
                    }
                    Text(
                        text = categoryLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatTimestamp(tx.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "${if (isCredit) "+" else "-"}₹${tx.amount}",
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFamily,
                color = if (isCredit) StatusSuccess else StatusError,
                fontWeight = FontWeight.Bold
            )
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
                    text = if (!profile.phoneNumber.isNullOrBlank()) "@${profile.username} · ${profile.phoneNumber}" else "@${profile.username}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                StatusPill(
                    label = profile.status,
                    tone = if (profile.statusEnum == MemberStatus.ACTIVE) BadgeTone.SUCCESS else BadgeTone.WARNING
                )
            }
            IconButton(onClick = onEditProfile, modifier = Modifier.testTag("edit_profile_button")) {
                Icon(Icons.Filled.Edit, contentDescription = "Edit profile")
            }
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            ProfileMiniStat("Tasks", "${profile.totalCompletedWork}")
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
        title = { Text("Edit Profile") },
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
