package com.example.data

import com.example.model.AppRateSettings
import com.example.model.AppType
import com.example.model.BackupSummary
import com.example.model.ExpenseAppScope
import com.example.model.ExpenseCategory
import com.example.model.ExpenseRecord
import com.example.model.PaymentMethod
import com.example.model.RatePreset
import com.example.model.SyncSnapshot
import com.example.model.TripCalculation
import com.example.model.TripRecord
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

class RideLedgerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user operation." }
        }
        return uid
    }

    private fun tripsCollection(uid: String) =
        db.collection("users").document(uid).collection("trips")

    private fun expensesCollection(uid: String) =
        db.collection("users").document(uid).collection("expenses")

    private fun ratesDocument(uid: String) =
        db.collection("users").document(uid).collection("settings").document(RATES_DOC_ID)

    fun observeTripsWithSync(userId: String): Flow<SyncSnapshot<TripRecord>> = flow {
        requireUserId(userId)
        val path = "users/$userId/trips"
        emitAll(
            tripsCollection(userId)
                .orderBy("occurredAtMillis", Query.Direction.DESCENDING)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    SyncSnapshot(
                        items = snapshot.toObjects(
                            TripRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ),
                        hasPendingWrites = snapshot.metadata.hasPendingWrites(),
                        isFromCache = snapshot.metadata.isFromCache
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeTrips(userId: String): Flow<List<TripRecord>> =
        observeTripsWithSync(userId).map { it.items }

    fun observeExpensesWithSync(userId: String): Flow<SyncSnapshot<ExpenseRecord>> = flow {
        requireUserId(userId)
        val path = "users/$userId/expenses"
        emitAll(
            expensesCollection(userId)
                .orderBy("occurredAtMillis", Query.Direction.DESCENDING)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    SyncSnapshot(
                        items = snapshot.toObjects(
                            ExpenseRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ),
                        hasPendingWrites = snapshot.metadata.hasPendingWrites(),
                        isFromCache = snapshot.metadata.isFromCache
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeExpenses(userId: String): Flow<List<ExpenseRecord>> =
        observeExpensesWithSync(userId).map { it.items }

    fun observeRateSettings(userId: String): Flow<AppRateSettings> = flow {
        requireUserId(userId)
        val path = "users/$userId/settings/$RATES_DOC_ID"
        emitAll(
            ratesDocument(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            AppRateSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: AppRateSettings.defaults(userId)
                    } else {
                        AppRateSettings.defaults(userId)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addTrip(
        userId: String,
        calc: TripCalculation,
        tripRef: String,
        paymentMethod: PaymentMethod,
        occurredAtMillis: Long = System.currentTimeMillis()
    ): Result<Unit> {
        var docPath = "users/$userId/trips"
        return try {
            val uid = requireUserId(userId)
            val safeRef = tripRef.trim().take(120)
            val safeMillis = occurredAtMillis.coerceIn(MIN_EPOCH_MILLIS, MAX_EPOCH_MILLIS)
            val docRef = tripsCollection(uid).document()
            docPath = docRef.path

            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("appType", calc.appType.name)
                if (safeRef.isNotEmpty()) put("tripRef", safeRef)
                put("paymentMethod", paymentMethod.name)
                put("fare", calc.fare.coerceIn(0.0, 1_000_000.0))
                put("pickupBonus", calc.pickupBonus.coerceIn(0.0, 1_000_000.0))
                if (calc.tip > 0.0) put("tip", calc.tip.coerceIn(0.0, 1_000_000.0))
                if (calc.discount > 0.0) put("discount", calc.discount.coerceIn(0.0, 1_000_000.0))
                put("insuranceFee", calc.insuranceFee.coerceIn(0.0, 100_000.0))
                put("commissionPct", calc.preset.commissionPct.coerceIn(0.0, 100.0))
                put("serviceVatPct", calc.preset.serviceVatPct.coerceIn(0.0, 100.0))
                put("govtTaxPct", calc.preset.govtTaxPct.coerceIn(0.0, 100.0))
                put("tdsPct", calc.preset.tdsPct.coerceIn(0.0, 100.0))
                put("fareVatInclusive", calc.preset.fareVatInclusive)
                put("customerPays", calc.customerPays.coerceIn(0.0, 2_500_000.0))
                put("serviceFee", calc.serviceFee.coerceIn(0.0, 1_000_000.0))
                put("serviceVat", calc.serviceVat.coerceIn(0.0, 500_000.0))
                put("govtTax", calc.govtTax.coerceIn(0.0, 1_000_000.0))
                put("tds", calc.tds.coerceIn(0.0, 500_000.0))
                put("totalDeductions", calc.totalDeductions.coerceIn(0.0, 2_500_000.0))
                put("netEarning", calc.netEarning.coerceIn(-1_000_000.0, 2_500_000.0))
                put("dueToApp", calc.dueToApp.coerceIn(0.0, 2_500_000.0))
                if (calc.appOwesDriver > 0.0) put("appOwesDriver", calc.appOwesDriver.coerceIn(0.0, 2_500_000.0))
                put("occurredAtMillis", safeMillis)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTrip(userId: String, tripId: String): Result<Unit> {
        val docPath = "users/$userId/trips/$tripId"
        return try {
            val uid = requireUserId(userId)
            require(tripId.isNotBlank()) { "Trip ID must not be blank" }
            tripsCollection(uid).document(tripId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addExpense(
        userId: String,
        category: ExpenseCategory,
        amount: Double,
        appScope: ExpenseAppScope,
        note: String,
        occurredAtMillis: Long = System.currentTimeMillis()
    ): Result<Unit> {
        var docPath = "users/$userId/expenses"
        return try {
            val uid = requireUserId(userId)
            require(amount > 0.0 && amount <= 1_000_000.0) { "Expense amount must be between 0.01 and 1,000,000" }
            val safeNote = note.trim().take(200)
            val safeMillis = occurredAtMillis.coerceIn(MIN_EPOCH_MILLIS, MAX_EPOCH_MILLIS)
            val docRef = expensesCollection(uid).document()
            docPath = docRef.path

            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("category", category.name)
                put("amount", amount)
                put("appType", appScope.name)
                if (safeNote.isNotEmpty()) put("note", safeNote)
                put("occurredAtMillis", safeMillis)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateExpense(
        userId: String,
        expenseId: String,
        category: ExpenseCategory,
        amount: Double,
        appScope: ExpenseAppScope,
        note: String,
        occurredAtMillis: Long? = null
    ): Result<Unit> {
        val docPath = "users/$userId/expenses/$expenseId"
        return try {
            val uid = requireUserId(userId)
            require(expenseId.isNotBlank()) { "Expense ID must not be blank" }
            require(amount > 0.0 && amount <= 1_000_000.0) { "Expense amount must be between 0.01 and 1,000,000" }
            val safeNote = note.trim().take(200)
            val updates = buildMap<String, Any> {
                put("category", category.name)
                put("amount", amount)
                put("appType", appScope.name)
                put("note", safeNote)
                if (occurredAtMillis != null) {
                    put("occurredAtMillis", occurredAtMillis.coerceIn(MIN_EPOCH_MILLIS, MAX_EPOCH_MILLIS))
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            expensesCollection(uid).document(expenseId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(userId: String, expenseId: String): Result<Unit> {
        val docPath = "users/$userId/expenses/$expenseId"
        return try {
            val uid = requireUserId(userId)
            require(expenseId.isNotBlank()) { "Expense ID must not be blank" }
            expensesCollection(uid).document(expenseId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveRateSettings(userId: String, settings: AppRateSettings): Result<Unit> {
        val docPath = "users/$userId/settings/$RATES_DOC_ID"
        return try {
            val uid = requireUserId(userId)
            val docRef = ratesDocument(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = mapOf<String, Any>(
                    "nepaliHints" to settings.nepaliHints,
                    "pathao" to settings.pathao.toMap(),
                    "indrive" to settings.indrive.toMap(),
                    "uber" to settings.uber.toMap(),
                    "homuch" to settings.homuch.toMap(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            } else {
                val payload = mapOf<String, Any>(
                    "userId" to uid,
                    "nepaliHints" to settings.nepaliHints,
                    "pathao" to settings.pathao.toMap(),
                    "indrive" to settings.indrive.toMap(),
                    "uber" to settings.uber.toMap(),
                    "homuch" to settings.homuch.toMap(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resetRatesToDefault(userId: String): Result<Unit> {
        val defaults = AppRateSettings.defaults(userId)
        return saveRateSettings(userId, defaults)
    }

    suspend fun syncBackupNow(userId: String): Result<BackupSummary> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            withTimeout(BACKUP_TIMEOUT_MILLIS) {
                db.waitForPendingWrites().await()
                val tripsSnap = tripsCollection(uid).get(Source.SERVER).await()
                val expensesSnap = expensesCollection(uid).get(Source.SERVER).await()
                ratesDocument(uid).get(Source.SERVER).await()
                Result.success(
                    BackupSummary(
                        tripCount = tripsSnap.size(),
                        expenseCount = expensesSnap.size(),
                        backedUpAtMillis = System.currentTimeMillis()
                    )
                )
            }
        } catch (e: TimeoutCancellationException) {
            Result.failure(
                IllegalStateException("Could not reach cloud. Your entries stay safe and will auto-backup when online.")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            val isUnavailable = generateSequence<Throwable>(e) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()?.code == FirebaseFirestoreException.Code.UNAVAILABLE
            if (isUnavailable) {
                Result.failure(
                    IllegalStateException("No internet connection. Changes will auto-backup once you're online.")
                )
            } else {
                Result.failure(e)
            }
        }
    }

    companion object {
        const val RATES_DOC_ID = "rates"
        private const val BACKUP_TIMEOUT_MILLIS = 15_000L
        private const val MIN_EPOCH_MILLIS = 946_684_800_000L
        private const val MAX_EPOCH_MILLIS = 4_102_444_800_000L

        fun safeMillis(timestamp: Timestamp?): Long = timestamp?.toDate()?.time ?: 0L
    }
}
