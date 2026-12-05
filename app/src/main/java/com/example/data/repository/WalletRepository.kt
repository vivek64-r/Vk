package com.example.data.repository

import com.example.data.model.TxDirection
import com.example.data.model.TxReasonCategory
import com.example.data.model.TxStatus
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.data.model.WithdrawalStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

class WalletRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    fun observeMyWallet(uid: String): Flow<Wallet?> = flow {
        requireUserId()
        val path = "wallets/$uid"
        emitAll(
            db.collection("wallets").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(Wallet::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeAllWallets(): Flow<List<Wallet>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("wallets")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Wallet::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.memberCode }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, "wallets", uid)
                    throw error
                }
        )
    }

    fun observeTransactions(uid: String, isAdmin: Boolean): Flow<List<WalletTransaction>> = flow {
        requireUserId()
        val query = if (isAdmin) {
            db.collection("transactions")
        } else {
            db.collection("transactions").whereEqualTo("memberUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(WalletTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, "transactions", uid)
                    throw error
                }
        )
    }

    fun observeWithdrawals(uid: String, isAdmin: Boolean): Flow<List<WithdrawalRequest>> = flow {
        requireUserId()
        val query = if (isAdmin) {
            db.collection("withdrawals")
        } else {
            db.collection("withdrawals").whereEqualTo("memberUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(WithdrawalRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, "withdrawals", uid)
                    throw error
                }
        )
    }

    /**
     * Member creates a withdrawal request. Funds move from availableBalance -> pendingWithdrawal
     * atomically, while the actual DEBIT ledger entry is only written once Admin confirms real payment.
     */
    suspend fun requestWithdrawal(
        member: UserProfile,
        wallet: Wallet,
        existingWithdrawals: List<WithdrawalRequest>,
        amount: Long,
        minWithdrawalAmount: Long
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(amount >= minWithdrawalAmount) { "Minimum withdrawal amount is ₹$minWithdrawalAmount" }
        require(amount <= 1_000_000L) { "Maximum single withdrawal is ₹10,00,000" }
        require(amount <= wallet.availableBalance) { "Insufficient available balance (₹${wallet.availableBalance})" }
        val hasOpen = existingWithdrawals.any {
            it.memberUid == uid && (it.statusEnum == WithdrawalStatus.PENDING || it.statusEnum == WithdrawalStatus.PROCESSING || it.statusEnum == WithdrawalStatus.APPROVED)
        }
        require(!hasOpen) { "You already have an active withdrawal request in progress" }

        val wdRef = db.collection("withdrawals").document()
        val code = "WD${(1000 + abs(wdRef.id.hashCode()) % 8999)}"
        val batch = db.batch()
        batch.update(
            db.collection("wallets").document(uid),
            mapOf(
                "availableBalance" to (wallet.availableBalance - amount),
                "pendingWithdrawal" to (wallet.pendingWithdrawal + amount),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            wdRef,
            mapOf(
                "requestCode" to code,
                "memberUid" to uid,
                "memberCode" to member.memberCode,
                "memberName" to member.fullName,
                "amount" to amount,
                "status" to WithdrawalStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "withdrawals")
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
        val actorUid = requireUserId()
        require(amount in 1L..10_000_000L) { "Amount must be between ₹1 and ₹1,00,00,000" }
        val walletRef = db.collection("wallets").document(targetWallet.memberUid)
        val snap = walletRef.get().await()
        val liveWallet = snap.toObject(Wallet::class.java) ?: targetWallet

        val prevBal = liveWallet.availableBalance
        val newBal = if (direction == TxDirection.CREDIT) {
            prevBal + amount
        } else {
            require(prevBal >= amount) { "Cannot deduct ₹$amount from ₹$prevBal balance" }
            prevBal - amount
        }

        val walletUpdates = mutableMapOf<String, Any>(
            "memberUid" to liveWallet.memberUid,
            "memberCode" to liveWallet.memberCode,
            "availableBalance" to newBal,
            "totalEarning" to if (direction == TxDirection.CREDIT) liveWallet.totalEarning + amount else liveWallet.totalEarning,
            "totalWithdrawn" to liveWallet.totalWithdrawn,
            "pendingWithdrawal" to liveWallet.pendingWithdrawal,
            "bonusReceived" to if (direction == TxDirection.CREDIT && category == TxReasonCategory.BONUS) liveWallet.bonusReceived + amount else liveWallet.bonusReceived,
            "referralCommission" to if (direction == TxDirection.CREDIT && category == TxReasonCategory.REFERRAL_COMMISSION) liveWallet.referralCommission + amount else liveWallet.referralCommission,
            "storyEarning" to if (direction == TxDirection.CREDIT && category == TxReasonCategory.STORY_PAYMENT) liveWallet.storyEarning + amount else liveWallet.storyEarning,
            "penaltyDeduction" to if (direction == TxDirection.DEBIT && category == TxReasonCategory.PENALTY) liveWallet.penaltyDeduction + amount else liveWallet.penaltyDeduction,
            "updatedAt" to FieldValue.serverTimestamp()
        )

        val txRef = db.collection("transactions").document()
        val txCode = "TX${(1000 + abs(txRef.id.hashCode()) % 8999)}"

        val batch = db.batch()
        if (snap.exists()) {
            batch.update(walletRef, walletUpdates)
        } else {
            batch.set(walletRef, walletUpdates)
        }
        batch.set(
            txRef,
            mapOf(
                "txCode" to txCode,
                "memberUid" to liveWallet.memberUid,
                "memberCode" to liveWallet.memberCode,
                "amount" to amount,
                "direction" to direction.name,
                "reasonCategory" to category.name,
                "reasonNote" to note.trim().ifBlank { category.name }.take(300),
                "previousBalance" to prevBal,
                "newBalance" to newBal,
                "adminUid" to actorUid,
                "status" to TxStatus.COMPLETED.name,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("notifications").document(),
            mapOf(
                "memberUid" to targetWallet.memberUid,
                "type" to if (direction == TxDirection.CREDIT) "WALLET_CREDIT" else "WALLET_DEBIT",
                "title" to (if (direction == TxDirection.CREDIT) "Wallet Credited +₹$amount" else "Wallet Debited -₹$amount").take(120),
                "body" to "${category.name.replace('_', ' ')}: ${note.trim().ifBlank { category.name }.take(120)}".take(500),
                "refId" to txRef.id,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("auditLogs").document(),
            mapOf(
                "actorUid" to actorUid,
                "actorName" to adminActor.fullName,
                "action" to "WALLET_${direction.name}",
                "targetType" to "WALLET",
                "targetId" to targetWallet.memberUid,
                "details" to "${targetWallet.memberCode}: ${direction.name} ₹$amount ($category) -> Bal ₹$newBal",
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "wallets/${targetWallet.memberUid}")
        Result.failure(e)
    }

    suspend fun adminReverseTransaction(
        adminActor: UserProfile,
        tx: WalletTransaction,
        targetWallet: Wallet
    ): Result<Unit> = try {
        val actorUid = requireUserId()
        require(tx.status != TxStatus.REVERSED.name) { "Transaction is already reversed" }
        val reverseDir = if (tx.directionEnum == TxDirection.CREDIT) TxDirection.DEBIT else TxDirection.CREDIT
        val prevBal = targetWallet.availableBalance
        val newBal = if (reverseDir == TxDirection.CREDIT) {
            prevBal + tx.amount
        } else {
            require(prevBal >= tx.amount) { "Insufficient member balance to reverse credit" }
            prevBal - tx.amount
        }

        val batch = db.batch()
        batch.update(db.collection("transactions").document(tx.id), mapOf("status" to TxStatus.REVERSED.name))
        batch.update(
            db.collection("wallets").document(targetWallet.memberUid),
            mapOf("availableBalance" to newBal, "updatedAt" to FieldValue.serverTimestamp())
        )
        val adjRef = db.collection("transactions").document()
        batch.set(
            adjRef,
            mapOf(
                "txCode" to "TX${(1000 + abs(adjRef.id.hashCode()) % 8999)}",
                "memberUid" to targetWallet.memberUid,
                "memberCode" to targetWallet.memberCode,
                "amount" to tx.amount,
                "direction" to reverseDir.name,
                "reasonCategory" to TxReasonCategory.ADMIN_ADJUSTMENT.name,
                "reasonNote" to "Audited reversal of ${tx.txCode}",
                "previousBalance" to prevBal,
                "newBalance" to newBal,
                "adminUid" to actorUid,
                "status" to TxStatus.COMPLETED.name,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("auditLogs").document(),
            mapOf(
                "actorUid" to actorUid,
                "actorName" to adminActor.fullName,
                "action" to "REVERSE_TRANSACTION",
                "targetType" to "TRANSACTION",
                "targetId" to tx.id,
                "details" to "Reversed ${tx.txCode} (${tx.memberCode}) ₹${tx.amount}",
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "transactions/${tx.id}")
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
        val actorUid = requireUserId()
        require(withdrawal.statusEnum != WithdrawalStatus.PAID && withdrawal.statusEnum != WithdrawalStatus.REJECTED) {
            "This withdrawal request is already finalized"
        }
        if (newStatus == WithdrawalStatus.PAID) {
            require(!paymentRefId.isNullOrBlank() || !paymentProofImage.isNullOrBlank()) {
                "Enter UTR / Transaction ID or attach payment proof before marking PAID"
            }
        }

        val batch = db.batch()
        val wdUpdates = mutableMapOf<String, Any>(
            "status" to newStatus.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!remarks.isNullOrBlank()) wdUpdates["adminRemarks"] = remarks.trim().take(500)
        if (!paymentRefId.isNullOrBlank()) wdUpdates["paymentRefId"] = paymentRefId.trim().take(100)
        if (!paymentProofImage.isNullOrBlank()) wdUpdates["paymentProofImage"] = paymentProofImage
        if (newStatus == WithdrawalStatus.PAID) {
            wdUpdates["paidAt"] = FieldValue.serverTimestamp()
        }
        batch.update(db.collection("withdrawals").document(withdrawal.id), wdUpdates)

        when (newStatus) {
            WithdrawalStatus.PAID -> {
                val newPending = (memberWallet.pendingWithdrawal - withdrawal.amount).coerceAtLeast(0L)
                batch.update(
                    db.collection("wallets").document(withdrawal.memberUid),
                    mapOf(
                        "pendingWithdrawal" to newPending,
                        "totalWithdrawn" to (memberWallet.totalWithdrawn + withdrawal.amount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val txRef = db.collection("transactions").document()
                val prevGross = memberWallet.availableBalance + withdrawal.amount
                batch.set(
                    txRef,
                    mapOf(
                        "txCode" to "TX${(1000 + abs(txRef.id.hashCode()) % 8999)}",
                        "memberUid" to withdrawal.memberUid,
                        "memberCode" to withdrawal.memberCode,
                        "amount" to withdrawal.amount,
                        "direction" to TxDirection.DEBIT.name,
                        "reasonCategory" to TxReasonCategory.WITHDRAWAL.name,
                        "reasonNote" to "Payout Settled (${withdrawal.requestCode}) ${paymentRefId.orEmpty()}".trim().take(300),
                        "previousBalance" to prevGross,
                        "newBalance" to memberWallet.availableBalance,
                        "adminUid" to actorUid,
                        "status" to TxStatus.COMPLETED.name,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            WithdrawalStatus.REJECTED -> {
                val newPending = (memberWallet.pendingWithdrawal - withdrawal.amount).coerceAtLeast(0L)
                batch.update(
                    db.collection("wallets").document(withdrawal.memberUid),
                    mapOf(
                        "availableBalance" to (memberWallet.availableBalance + withdrawal.amount),
                        "pendingWithdrawal" to newPending,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            else -> Unit
        }

        batch.set(
            db.collection("notifications").document(),
            mapOf(
                "memberUid" to withdrawal.memberUid,
                "type" to "WITHDRAWAL",
                "title" to "Withdrawal ${withdrawal.requestCode}: ${newStatus.name}".take(120),
                "body" to "Payout ₹${withdrawal.amount} · ${remarks?.trim()?.ifBlank { newStatus.name } ?: newStatus.name}".take(500),
                "refId" to withdrawal.id,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("auditLogs").document(),
            mapOf(
                "actorUid" to actorUid,
                "actorName" to adminActor.fullName,
                "action" to "WITHDRAWAL_${newStatus.name}",
                "targetType" to "WITHDRAWAL",
                "targetId" to withdrawal.id,
                "details" to "${withdrawal.requestCode} ₹${withdrawal.amount} -> ${newStatus.name}",
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "withdrawals/${withdrawal.id}")
        Result.failure(e)
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val toLog = firestoreError ?: (error as? Exception) ?: return
        if (auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(toLog, op, path)
        }
    }
}
