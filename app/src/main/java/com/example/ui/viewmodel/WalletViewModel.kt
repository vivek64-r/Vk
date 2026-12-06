package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.PayoutMethod
import com.example.data.model.TxDirection
import com.example.data.model.TxReasonCategory
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.data.model.WithdrawalStatus
import com.example.data.repository.WalletRepository
import com.example.data.repository.extractFirestoreMessage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WalletViewModel(
    private val walletRepo: WalletRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _isAdminMode = MutableStateFlow(false)

    val myWallet: StateFlow<UiState<Wallet?>> = walletRepo.observeMyWallet(currentUserId)
        .asUiState("Failed to load wallet")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val allWallets: StateFlow<UiState<List<Wallet>>> = _isAdminMode
        .flatMapLatest { isAdmin ->
            if (!isAdmin) flowOf(UiState.Success(emptyList()))
            else walletRepo.observeAllWallets().asUiState("Failed to load member wallets")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Success(emptyList()))

    @OptIn(ExperimentalCoroutinesApi::class)
    val transactions: StateFlow<UiState<List<WalletTransaction>>> = _isAdminMode
        .flatMapLatest { isAdmin ->
            walletRepo.observeTransactions(currentUserId, isAdmin).asUiState("Failed to load transactions")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val withdrawals: StateFlow<UiState<List<WithdrawalRequest>>> = _isAdminMode
        .flatMapLatest { isAdmin ->
            walletRepo.observeWithdrawals(currentUserId, isAdmin).asUiState("Failed to load withdrawals")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    private val _busy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _busy

    fun configureRole(isAdmin: Boolean) {
        _isAdminMode.value = isAdmin
    }

    fun requestWithdrawal(
        member: UserProfile,
        wallet: Wallet,
        existingWithdrawals: List<WithdrawalRequest>,
        amount: Long,
        minWithdrawalAmount: Long,
        payoutMethod: PayoutMethod,
        upiId: String,
        bankAccountHolder: String,
        bankAccountNumber: String,
        bankIfscCode: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = walletRepo.requestWithdrawal(
                member = member,
                wallet = wallet,
                existingWithdrawals = existingWithdrawals,
                amount = amount,
                minWithdrawalAmount = minWithdrawalAmount,
                payoutMethod = payoutMethod,
                upiId = upiId,
                bankAccountHolder = bankAccountHolder,
                bankAccountNumber = bankAccountNumber,
                bankIfscCode = bankIfscCode
            )
            _busy.value = false
            res.onSuccess {
                _events.tryEmit("Withdrawal request submitted")
                onDone()
            }.onFailure {
                _events.tryEmit(extractFirestoreMessage(it, "Withdrawal request failed"))
            }
        }
    }

    fun adminAdjustWallet(
        adminActor: UserProfile,
        targetWallet: Wallet,
        amount: Long,
        direction: TxDirection,
        category: TxReasonCategory,
        note: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = walletRepo.adminAdjustWallet(adminActor, targetWallet, amount, direction, category, note)
            _busy.value = false
            res.onSuccess {
                _events.tryEmit("${direction.name} ₹$amount applied to ${targetWallet.memberCode}")
                onDone()
            }.onFailure {
                _events.tryEmit(extractFirestoreMessage(it, "Wallet adjustment failed"))
            }
        }
    }

    fun adminReverseTransaction(adminActor: UserProfile, tx: WalletTransaction, targetWallet: Wallet) {
        viewModelScope.launch {
            walletRepo.adminReverseTransaction(adminActor, tx, targetWallet)
                .onSuccess { _events.tryEmit("Reversed ${tx.txCode} via audited adjustment") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Reversal failed")) }
        }
    }

    fun adminProcessWithdrawal(
        adminActor: UserProfile,
        withdrawal: WithdrawalRequest,
        memberWallet: Wallet,
        newStatus: WithdrawalStatus,
        paymentRefId: String?,
        paymentProofImage: String?,
        remarks: String?,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = walletRepo.adminProcessWithdrawal(
                adminActor, withdrawal, memberWallet, newStatus, paymentRefId, paymentProofImage, remarks
            )
            _busy.value = false
            res.onSuccess {
                _events.tryEmit("Withdrawal ${withdrawal.requestCode} marked ${newStatus.name}")
                onDone()
            }.onFailure {
                _events.tryEmit(extractFirestoreMessage(it, "Could not process withdrawal"))
            }
        }
    }
}
