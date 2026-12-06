package com.example.data.repository

import com.example.data.model.PayoutDetailsValidator
import com.example.data.model.PayoutMethod
import com.example.data.model.TxDirection
import com.example.data.model.TxReasonCategory
import com.example.data.model.TxStatus
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.data.model.WithdrawalStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject

class WalletRepository(
    private val client: SupabaseRestClient
) {
    fun observeMyWallet(uid: String): Flow<Wallet?> = client.observePolling(intervalMs = 4500L) {
        client.requireUid()
        val arr = client.select("yteem_wallets", listOf("member_uid" to "eq.$uid", "limit" to "1"))
        arr.optJSONObject(0)?.toWallet()
    }

    fun observeAllWallets(): Flow<List<Wallet>> = client.observePolling(intervalMs = 5500L) {
        client.requireUid()
        client.select("yteem_wallets", listOf("order" to "member_code.asc"))
            .mapObjects { it.toWallet() }
    }

    fun observeTransactions(uid: String, isAdmin: Boolean): Flow<List<WalletTransaction>> = client.observePolling(intervalMs = 4500L) {
        client.requireUid()
        val params = buildList {
            if (!isAdmin) add("member_uid" to "eq.$uid")
            add("order" to "created_at.desc")
            add("limit" to "200")
        }
        client.select("yteem_transactions", params).mapObjects { it.toWalletTransaction() }
    }

    fun observeWithdrawals(uid: String, isAdmin: Boolean): Flow<List<WithdrawalRequest>> = client.observePolling(intervalMs = 4500L) {
        client.requireUid()
        val params = buildList {
            if (!isAdmin) add("member_uid" to "eq.$uid")
            add("order" to "created_at.desc")
        }
        client.select("yteem_withdrawals", params).mapObjects { it.toWithdrawalRequest() }
    }

    suspend fun requestWithdrawal(
        member: UserProfile,
        wallet: Wallet,
        existingWithdrawals: List<WithdrawalRequest>,
        amount: Long,
        minWithdrawalAmount: Long,
        payoutMethod: PayoutMethod,
        upiId: String,
        bankAccountHolder: String,
        bankAccountNumber: String,
        bankIfscCode: String
    ): Result<Unit> = try {
        val uid = client.requireUid()
        require(amount >= minWithdrawalAmount) { "Minimum withdrawal amount is ₹$minWithdrawalAmount" }
        require(amount <= 1_000_000L) { "Maximum single withdrawal is ₹10,00,000" }
        require(amount <= wallet.availableBalance) { "Insufficient available balance (₹${wallet.availableBalance})" }
        val hasOpen = existingWithdrawals.any {
            it.memberUid == uid && (it.statusEnum == WithdrawalStatus.PENDING || it.statusEnum == WithdrawalStatus.PROCESSING || it.statusEnum == WithdrawalStatus.APPROVED)
        }
        require(!hasOpen) { "You already have an active withdrawal request in progress" }

        val cleanUpi: String
        val cleanHolder: String
        val cleanAccNo: String
        val cleanIfsc: String

        when (payoutMethod) {
            PayoutMethod.UPI -> {
                val err = PayoutDetailsValidator.validateUpiId(upiId)
                require(err == null) { err ?: "Invalid UPI ID" }
                cleanUpi = PayoutDetailsValidator.normalizeUpiId(upiId)
                cleanHolder = ""
                cleanAccNo = ""
                cleanIfsc = ""
            }
            PayoutMethod.BANK -> {
                val err = PayoutDetailsValidator.validateBankAccount(
                    accountHolder = bankAccountHolder,
                    accountNumber = bankAccountNumber,
                    ifscCode = bankIfscCode
                )
                require(err == null) { err ?: "Invalid bank details" }
                cleanUpi = ""
                cleanHolder = bankAccountHolder.trim().take(120)
                cleanAccNo = PayoutDetailsValidator.normalizeAccountNumber(bankAccountNumber)
                cleanIfsc = PayoutDetailsValidator.normalizeIfscCode(bankIfscCode)
            }
        }

        client.rpc(
            "yteem_request_withdrawal",
            JSONObject().apply {
                put("p_amount", amount)
                put("p_payout_method", payoutMethod.name)
                put("p_upi_id", cleanUpi)
                put("p_bank_account_holder", cleanHolder)
                put("p_bank_account_number", cleanAccNo)
                put("p_bank_ifsc_code", cleanIfsc)
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "rpc/yteem_request_withdrawal")
        Result.failure(e)
    }

    // --- ADMIN WALLET & WITHDRAWAL CONTROL ---

    suspend fun adminAdjustWallet(
        adminActor: UserProfile,
        targetWallet: Wallet,
        amount: Long,
        direction: TxDirection,
        category: TxReasonCategory,
        note: String
    ): Result<Unit> = try {
        client.requireUid()
        require(amount in 1L..10_000_000L) { "Amount must be between ₹1 and ₹1,00,00,000" }
        client.rpc(
            "yteem_admin_adjust_wallet",
            JSONObject().apply {
                put("p_target_uid", targetWallet.memberUid)
                put("p_amount", amount)
                put("p_direction", direction.name)
                put("p_category", category.name)
                put("p_note", note.trim().take(300))
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "rpc/yteem_admin_adjust_wallet")
        Result.failure(e)
    }

    suspend fun adminReverseTransaction(
        adminActor: UserProfile,
        tx: WalletTransaction,
        targetWallet: Wallet
    ): Result<Unit> = try {
        client.requireUid()
        require(tx.status != TxStatus.REVERSED.name) { "Transaction is already reversed" }
        client.rpc(
            "yteem_admin_reverse_transaction",
            JSONObject().put("p_tx_id", tx.id)
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "rpc/yteem_admin_reverse_transaction")
        Result.failure(e)
    }

    suspend fun adminProcessWithdrawal(
        adminActor: UserProfile,
        withdrawal: WithdrawalRequest,
        memberWallet: Wallet,
        newStatus: WithdrawalStatus,
        paymentRefId: String?,
        paymentProofImage: String?,
        remarks: String?
    ): Result<Unit> = try {
        client.requireUid()
        require(withdrawal.statusEnum != WithdrawalStatus.PAID && withdrawal.statusEnum != WithdrawalStatus.REJECTED) {
            "This withdrawal request is already finalized"
        }
        if (newStatus == WithdrawalStatus.PAID) {
            require(!paymentRefId.isNullOrBlank() || !paymentProofImage.isNullOrBlank()) {
                "Enter UTR / Transaction ID or attach payment proof before marking PAID"
            }
        }
        client.rpc(
            "yteem_admin_process_withdrawal",
            JSONObject().apply {
                put("p_withdrawal_id", withdrawal.id)
                put("p_new_status", newStatus.name)
                put("p_payment_ref_id", paymentRefId?.trim()?.take(100) ?: JSONObject.NULL)
                put("p_payment_proof_image", paymentProofImage ?: JSONObject.NULL)
                put("p_remarks", remarks?.trim()?.take(500) ?: JSONObject.NULL)
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "rpc/yteem_admin_process_withdrawal")
        Result.failure(e)
    }
}
