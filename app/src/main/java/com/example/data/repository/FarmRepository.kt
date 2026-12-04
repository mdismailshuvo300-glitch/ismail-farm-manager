package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.BirdType
import com.example.data.model.EggRecord
import com.example.data.model.ExpenseCategory
import com.example.data.model.FarmNotification
import com.example.data.model.FeedActionType
import com.example.data.model.FeedLog
import com.example.data.model.FeedStock
import com.example.data.model.FinanceRecord
import com.example.data.model.MedicineRecordType
import com.example.data.model.MedicineVaccine
import com.example.data.model.NotificationType
import com.example.data.model.PoultryEvent
import com.example.data.model.PoultryEventType
import com.example.data.model.SaleItemType
import com.example.data.model.SaleRecord
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.i18n.AppStrings
import com.example.util.Formatters
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

data class FirestoreCollectionSnapshot<T>(
    val items: List<T>,
    val pendingWritesCount: Int
)

class FarmRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireAuthorizedUid(expectedUserId: String): String {
        val current = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(current == expectedUserId) { "Signed-in user changed; refusing cross-user operation." }
        return current
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private inline fun <reified T> observeSubcollection(
        userId: String,
        collectionName: String
    ): Flow<FirestoreCollectionSnapshot<T>> =
        userDoc(userId).collection(collectionName)
            .orderBy("eventTimestampMs", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.toObjects(
                    T::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                val pending = snapshot.documents.count { it.metadata.hasPendingWrites() }
                FirestoreCollectionSnapshot(list, pending)
            }

    fun observePoultryEvents(userId: String): Flow<FirestoreCollectionSnapshot<PoultryEvent>> =
        observeSubcollection(userId, "poultryEvents")

    fun observeEggRecords(userId: String): Flow<FirestoreCollectionSnapshot<EggRecord>> =
        observeSubcollection(userId, "eggRecords")

    fun observeFeedStocks(userId: String): Flow<FirestoreCollectionSnapshot<FeedStock>> =
        observeSubcollection(userId, "feedStocks")

    fun observeFeedLogs(userId: String): Flow<FirestoreCollectionSnapshot<FeedLog>> =
        observeSubcollection(userId, "feedLogs")

    fun observeMedicineRecords(userId: String): Flow<FirestoreCollectionSnapshot<MedicineVaccine>> =
        observeSubcollection(userId, "medicineVaccines")

    fun observeSales(userId: String): Flow<FirestoreCollectionSnapshot<SaleRecord>> =
        observeSubcollection(userId, "salesRecords")

    fun observeFinance(userId: String): Flow<FirestoreCollectionSnapshot<FinanceRecord>> =
        observeSubcollection(userId, "financeRecords")

    fun observeNotifications(userId: String): Flow<FirestoreCollectionSnapshot<FarmNotification>> =
        observeSubcollection(userId, "farmNotifications")

    suspend fun addPoultryEvent(
        userId: String,
        birdType: BirdType,
        eventType: PoultryEventType,
        quantity: Int,
        unitCost: Double,
        breedOrBatch: String,
        notes: String,
        timestampMs: Long = System.currentTimeMillis()
    ): Result<Unit> {
        val path = "users/$userId/poultryEvents"
        return try {
            val uid = requireAuthorizedUid(userId)
            val safeQty = quantity.coerceIn(1, 1_000_000)
            val safeUnitCost = unitCost.coerceIn(0.0, 1_000_000.0)
            val total = (safeQty * safeUnitCost).coerceIn(0.0, 100_000_000.0)
            val cleanBatch = breedOrBatch.trim().take(120)
            val cleanNotes = notes.trim().take(400)
            val safeTs = timestampMs.coerceAtLeast(0L)

            val batch = db.batch()
            val eventRef = userDoc(uid).collection("poultryEvents").document()
            batch.set(
                eventRef,
                mapOf(
                    "userId" to uid,
                    "birdType" to birdType.name,
                    "eventType" to eventType.name,
                    "quantity" to safeQty,
                    "unitCost" to safeUnitCost,
                    "totalAmount" to total,
                    "breedOrBatch" to cleanBatch,
                    "notes" to cleanNotes,
                    "eventTimestampMs" to safeTs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (eventType == PoultryEventType.PURCHASE && total > 0.0) {
                val finRef = userDoc(uid).collection("financeRecords").document()
                batch.set(
                    finRef,
                    mapOf(
                        "userId" to uid,
                        "income" to false,
                        "category" to ExpenseCategory.POULTRY_PURCHASE.name,
                        "title" to "${birdType.name}: $safeQty (${cleanBatch.ifBlank { "Batch" }})".take(160),
                        "amount" to total,
                        "notes" to cleanNotes,
                        "eventTimestampMs" to safeTs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePoultryEvent(userId: String, docId: String): Result<Unit> =
        deleteSubcollectionDoc(userId, "poultryEvents", docId)

    suspend fun addEggRecord(
        userId: String,
        birdType: BirdType,
        goodCount: Int,
        damagedCount: Int,
        notes: String,
        timestampMs: Long = System.currentTimeMillis()
    ): Result<Unit> {
        val path = "users/$userId/eggRecords"
        return try {
            val uid = requireAuthorizedUid(userId)
            val safeGood = goodCount.coerceIn(0, 1_000_000)
            val safeDamaged = damagedCount.coerceIn(0, 1_000_000)
            require(safeGood + safeDamaged >= 1) { "At least 1 egg required" }

            val docRef = userDoc(uid).collection("eggRecords").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "birdType" to birdType.name,
                    "goodCount" to safeGood,
                    "damagedCount" to safeDamaged,
                    "notes" to notes.trim().take(400),
                    "eventTimestampMs" to timestampMs.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteEggRecord(userId: String, docId: String): Result<Unit> =
        deleteSubcollectionDoc(userId, "eggRecords", docId)

    suspend fun buyFeed(
        userId: String,
        feedName: String,
        quantityKg: Double,
        pricePerKg: Double,
        supplier: String,
        timestampMs: Long = System.currentTimeMillis()
    ): Result<Unit> {
        val path = "users/$userId/feedStocks"
        return try {
            val uid = requireAuthorizedUid(userId)
            val cleanName = feedName.trim().take(120)
            require(cleanName.isNotEmpty() && quantityKg > 0.0) { "Invalid feed input" }
            val safeQty = quantityKg.coerceAtMost(10_000_000.0)
            val safePrice = pricePerKg.coerceIn(0.0, 1_000_000.0)
            val totalCost = (safeQty * safePrice).coerceIn(0.0, 100_000_000.0)
            val cleanSupplier = supplier.trim().take(400)
            val safeTs = timestampMs.coerceAtLeast(0L)

            val existingSnap = userDoc(uid).collection("feedStocks")
                .whereEqualTo("feedName", cleanName)
                .limit(1)
                .get()
                .await()
                .documents
                .firstOrNull()

            val batch = db.batch()
            val stockRef = existingSnap?.reference ?: userDoc(uid).collection("feedStocks").document()
            if (existingSnap != null) {
                val currRem = (existingSnap.getDouble("remainingKg") ?: 0.0)
                val currPrice = (existingSnap.getDouble("lastPricePerKg") ?: 0.0)
                batch.update(
                    stockRef,
                    mapOf(
                        "remainingKg" to (currRem + safeQty).coerceAtMost(10_000_000.0),
                        "lastPricePerKg" to if (safePrice > 0.0) safePrice else currPrice,
                        "eventTimestampMs" to safeTs,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    stockRef,
                    mapOf(
                        "userId" to uid,
                        "feedName" to cleanName,
                        "remainingKg" to safeQty,
                        "lastPricePerKg" to safePrice,
                        "eventTimestampMs" to safeTs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val logRef = userDoc(uid).collection("feedLogs").document()
            batch.set(
                logRef,
                mapOf(
                    "userId" to uid,
                    "feedStockId" to stockRef.id,
                    "feedName" to cleanName,
                    "actionType" to FeedActionType.PURCHASE.name,
                    "quantityKg" to safeQty,
                    "unitPrice" to safePrice,
                    "totalCost" to totalCost,
                    "birdType" to BirdType.CHICKEN.name,
                    "supplierOrNotes" to cleanSupplier,
                    "eventTimestampMs" to safeTs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (totalCost > 0.0) {
                val finRef = userDoc(uid).collection("financeRecords").document()
                batch.set(
                    finRef,
                    mapOf(
                        "userId" to uid,
                        "income" to false,
                        "category" to ExpenseCategory.FEED.name,
                        "title" to "$cleanName (${Formatters.formatKg(safeQty)})".take(160),
                        "amount" to totalCost,
                        "notes" to cleanSupplier,
                        "eventTimestampMs" to safeTs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun useFeed(
        userId: String,
        stockId: String,
        quantityKg: Double,
        birdType: BirdType,
        notes: String,
        timestampMs: Long = System.currentTimeMillis()
    ): Result<Boolean> {
        val path = "users/$userId/feedStocks/$stockId"
        return try {
            val uid = requireAuthorizedUid(userId)
            require(stockId.isNotBlank() && quantityKg > 0.0) { "Invalid feed usage parameters" }
            val safeQty = quantityKg.coerceAtMost(10_000_000.0)
            val safeTs = timestampMs.coerceAtLeast(0L)

            val stockRef = userDoc(uid).collection("feedStocks").document(stockId)
            val snap = stockRef.get().await()
            if (!snap.exists()) return Result.success(false)
            val stock = snap.toObject(FeedStock::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.success(false)
            val newBalance = (stock.remainingKg - safeQty).coerceAtLeast(0.0)

            val batch = db.batch()
            batch.update(
                stockRef,
                mapOf(
                    "remainingKg" to newBalance,
                    "eventTimestampMs" to safeTs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val logRef = userDoc(uid).collection("feedLogs").document()
            batch.set(
                logRef,
                mapOf(
                    "userId" to uid,
                    "feedStockId" to stock.id,
                    "feedName" to stock.feedName.take(120),
                    "actionType" to FeedActionType.USAGE.name,
                    "quantityKg" to safeQty,
                    "unitPrice" to stock.lastPricePerKg.coerceAtLeast(0.0),
                    "totalCost" to 0.0,
                    "birdType" to birdType.name,
                    "supplierOrNotes" to notes.trim().take(400),
                    "eventTimestampMs" to safeTs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addMedicineOrVaccine(
        userId: String,
        recordType: MedicineRecordType,
        name: String,
        targetBirdType: BirdType,
        cost: Double,
        scheduledDateMs: Long?,
        dosageOrNotes: String,
        timestampMs: Long = System.currentTimeMillis()
    ): Result<Unit> {
        val path = "users/$userId/medicineVaccines"
        return try {
            val uid = requireAuthorizedUid(userId)
            val cleanName = name.trim().take(150)
            require(cleanName.isNotEmpty()) { "Medicine name required" }
            val safeCost = cost.coerceIn(0.0, 100_000_000.0)
            val cleanNotes = dosageOrNotes.trim().take(400)
            val safeTs = timestampMs.coerceAtLeast(0L)

            val batch = db.batch()
            val medRef = userDoc(uid).collection("medicineVaccines").document()
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "recordType" to recordType.name,
                "name" to cleanName,
                "targetBirdType" to targetBirdType.name,
                "cost" to safeCost,
                "scheduledDateMs" to scheduledDateMs?.coerceAtLeast(0L),
                "completed" to (recordType == MedicineRecordType.PURCHASE),
                "dosageOrNotes" to cleanNotes,
                "eventTimestampMs" to safeTs,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(medRef, payload)

            if (safeCost > 0.0) {
                val finRef = userDoc(uid).collection("financeRecords").document()
                batch.set(
                    finRef,
                    mapOf(
                        "userId" to uid,
                        "income" to false,
                        "category" to ExpenseCategory.MEDICINE.name,
                        "title" to "${recordType.name}: $cleanName".take(160),
                        "amount" to safeCost,
                        "notes" to cleanNotes,
                        "eventTimestampMs" to safeTs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleMedicineCompleted(userId: String, docId: String, completed: Boolean): Result<Unit> {
        val path = "users/$userId/medicineVaccines/$docId"
        return try {
            val uid = requireAuthorizedUid(userId)
            require(docId.isNotBlank())
            userDoc(uid).collection("medicineVaccines").document(docId).update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMedicineRecord(userId: String, docId: String): Result<Unit> =
        deleteSubcollectionDoc(userId, "medicineVaccines", docId)

    suspend fun addSale(
        userId: String,
        itemType: SaleItemType,
        customerName: String,
        customerPhone: String,
        quantity: Int,
        unitPrice: Double,
        paidAmount: Double,
        notes: String,
        timestampMs: Long = System.currentTimeMillis()
    ): Result<Unit> {
        val path = "users/$userId/salesRecords"
        return try {
            val uid = requireAuthorizedUid(userId)
            val safeQty = quantity.coerceIn(1, 1_000_000)
            val safeUnitPrice = unitPrice.coerceIn(0.0, 1_000_000.0)
            val total = (safeQty * safeUnitPrice).coerceIn(0.0, 100_000_000.0)
            val safePaid = paidAmount.coerceIn(0.0, total)
            val due = (total - safePaid).coerceAtLeast(0.0)
            val cleanCustomer = customerName.trim().ifBlank { "Walk-in Customer" }.take(120)
            val cleanPhone = customerPhone.trim().take(30)
            val cleanNotes = notes.trim().take(400)
            val safeTs = timestampMs.coerceAtLeast(0L)

            val batch = db.batch()
            val saleRef = userDoc(uid).collection("salesRecords").document()
            batch.set(
                saleRef,
                mapOf(
                    "userId" to uid,
                    "itemType" to itemType.name,
                    "customerName" to cleanCustomer,
                    "customerPhone" to cleanPhone,
                    "quantity" to safeQty,
                    "unitPrice" to safeUnitPrice,
                    "totalAmount" to total,
                    "paidAmount" to safePaid,
                    "dueAmount" to due,
                    "notes" to cleanNotes,
                    "eventTimestampMs" to safeTs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (itemType == SaleItemType.CHICKEN || itemType == SaleItemType.DUCK) {
                val poultryRef = userDoc(uid).collection("poultryEvents").document()
                batch.set(
                    poultryRef,
                    mapOf(
                        "userId" to uid,
                        "birdType" to if (itemType == SaleItemType.CHICKEN) BirdType.CHICKEN.name else BirdType.DUCK.name,
                        "eventType" to PoultryEventType.SALE.name,
                        "quantity" to safeQty,
                        "unitCost" to safeUnitPrice,
                        "totalAmount" to total,
                        "breedOrBatch" to cleanCustomer,
                        "notes" to cleanNotes,
                        "eventTimestampMs" to safeTs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun collectSaleDuePayment(userId: String, saleId: String, paymentAmount: Double): Result<Unit> {
        val path = "users/$userId/salesRecords/$saleId"
        return try {
            val uid = requireAuthorizedUid(userId)
            require(saleId.isNotBlank() && paymentAmount > 0.0)
            val docRef = userDoc(uid).collection("salesRecords").document(saleId)
            val snap = docRef.get().await()
            val sale = snap.toObject(SaleRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.success(Unit)
            val newPaid = (sale.paidAmount + paymentAmount).coerceIn(0.0, sale.totalAmount)
            val newDue = (sale.totalAmount - newPaid).coerceAtLeast(0.0)
            docRef.update(
                mapOf(
                    "paidAmount" to newPaid,
                    "dueAmount" to newDue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSale(userId: String, docId: String): Result<Unit> =
        deleteSubcollectionDoc(userId, "salesRecords", docId)

    suspend fun addFinanceRecord(
        userId: String,
        income: Boolean,
        category: ExpenseCategory,
        title: String,
        amount: Double,
        notes: String,
        timestampMs: Long = System.currentTimeMillis()
    ): Result<Unit> {
        val path = "users/$userId/financeRecords"
        return try {
            val uid = requireAuthorizedUid(userId)
            val cleanTitle = title.trim().take(160)
            require(cleanTitle.isNotEmpty() && amount > 0.0) { "Title and positive amount required" }
            val safeAmount = amount.coerceIn(0.01, 100_000_000.0)
            userDoc(uid).collection("financeRecords").document().set(
                mapOf(
                    "userId" to uid,
                    "income" to income,
                    "category" to category.name,
                    "title" to cleanTitle,
                    "amount" to safeAmount,
                    "notes" to notes.trim().take(400),
                    "eventTimestampMs" to timestampMs.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFinanceRecord(userId: String, docId: String): Result<Unit> =
        deleteSubcollectionDoc(userId, "financeRecords", docId)

    suspend fun markAllNotificationsRead(userId: String): Result<Unit> {
        val path = "users/$userId/farmNotifications"
        return try {
            val uid = requireAuthorizedUid(userId)
            val docs = userDoc(uid).collection("farmNotifications")
                .whereEqualTo("read", false)
                .get()
                .await()
                .documents
            docs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach {
                    batch.update(
                        it.reference,
                        mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(userId: String, docId: String): Result<Unit> {
        val path = "users/$userId/farmNotifications/$docId"
        return try {
            val uid = requireAuthorizedUid(userId)
            require(docId.isNotBlank())
            userDoc(uid).collection("farmNotifications").document(docId).update(
                mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllFarmData(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireAuthorizedUid(userId)
            val subcollections = listOf(
                "poultryEvents",
                "eggRecords",
                "feedStocks",
                "feedLogs",
                "medicineVaccines",
                "salesRecords",
                "financeRecords",
                "farmNotifications"
            )
            for (sub in subcollections) {
                val docs = userDoc(uid).collection(sub).get().await().documents
                docs.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun evaluateAlerts(
        userId: String,
        lowFeedThresholdKg: Double,
        strings: AppStrings
    ): Result<List<FarmNotification>> {
        val path = "users/$userId/farmNotifications"
        return try {
            val uid = requireAuthorizedUid(userId)
            val now = System.currentTimeMillis()
            val uRef = userDoc(uid)

            val existing = uRef.collection("farmNotifications").get().await()
                .toObjects(FarmNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val createdAlerts = mutableListOf<FarmNotification>()
            val batch = db.batch()
            var hasWrites = false

            fun queueIfNotToday(type: NotificationType, title: String, msg: String) {
                val cleanTitle = title.trim().ifBlank { "Alert" }.take(160)
                val cleanMsg = msg.trim().ifBlank { "-" }.take(400)
                val alreadyToday = existing.any {
                    it.parsedType == type && Formatters.isSameDay(it.eventTimestampMs, now) && it.message == cleanMsg
                }
                if (!alreadyToday) {
                    val docRef = uRef.collection("farmNotifications").document()
                    batch.set(
                        docRef,
                        mapOf(
                            "userId" to uid,
                            "type" to type.name,
                            "title" to cleanTitle,
                            "message" to cleanMsg,
                            "read" to false,
                            "eventTimestampMs" to now,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    hasWrites = true
                    createdAlerts.add(
                        FarmNotification(
                            id = docRef.id,
                            userId = uid,
                            type = type.name,
                            title = cleanTitle,
                            message = cleanMsg,
                            read = false,
                            eventTimestampMs = now
                        )
                    )
                }
            }

            val eggs = uRef.collection("eggRecords").get().await()
                .toObjects(EggRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { Formatters.isSameDay(it.eventTimestampMs, now) }

            val poultryEvents = uRef.collection("poultryEvents").get().await()
                .toObjects(PoultryEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val totalBirds = poultryEvents.sumOf {
                when (it.parsedEventType) {
                    PoultryEventType.PURCHASE -> it.quantity
                    PoultryEventType.DEATH_LOSS, PoultryEventType.SALE -> -it.quantity
                }
            }
            if (totalBirds > 0 && eggs.isEmpty()) {
                queueIfNotToday(
                    NotificationType.EGG_REMINDER,
                    strings.eggProduction,
                    "${strings.collectEggs} (${strings.today})"
                )
            }

            val lowStocks = uRef.collection("feedStocks").get().await()
                .toObjects(FeedStock::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { it.remainingKg <= lowFeedThresholdKg }
            for (stock in lowStocks) {
                queueIfNotToday(
                    NotificationType.LOW_FEED,
                    strings.lowStockAlert,
                    "${stock.feedName}: ${Formatters.formatKg(stock.remainingKg)}"
                )
            }

            val upcomingThreshold = Formatters.daysAheadMillis(3)
            val meds = uRef.collection("medicineVaccines").get().await()
                .toObjects(MedicineVaccine::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            meds.filter {
                it.parsedRecordType == MedicineRecordType.VACCINATION && !it.completed &&
                    (it.scheduledDateMs ?: Long.MAX_VALUE) <= upcomingThreshold
            }.forEach { vac ->
                queueIfNotToday(
                    NotificationType.VACCINATION,
                    strings.upcomingReminders,
                    "${vac.name} (${vac.targetBirdType}) - ${Formatters.formatDate(vac.scheduledDateMs ?: now)}"
                )
            }

            meds.filter { it.parsedRecordType == MedicineRecordType.TREATMENT && !it.completed }
                .forEach { tr ->
                    queueIfNotToday(
                        NotificationType.MEDICINE,
                        strings.medicineAndVaccination,
                        "${tr.name}: ${tr.dosageOrNotes}"
                    )
                }

            val dueSales = uRef.collection("salesRecords").get().await()
                .toObjects(SaleRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { it.dueAmount > 0.01 }
            if (dueSales.isNotEmpty()) {
                val totalDue = dueSales.sumOf { it.dueAmount }
                queueIfNotToday(
                    NotificationType.DUE_PAYMENT,
                    strings.duePayments,
                    "${dueSales.size} (${Formatters.formatTaka(totalDue)})"
                )
            }

            if (hasWrites) {
                batch.commit().await()
            }
            Result.success(createdAlerts)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun restoreBackupJson(userId: String, jsonText: String): Result<Int> {
        val path = "users/$userId"
        return try {
            val uid = requireAuthorizedUid(userId)
            val root = JSONObject(jsonText)
            val backupApp = root.optString("app")
            if (backupApp != "Israt Farm Manager" && backupApp != "Ismail Farm Manager") {
                return Result.failure(IllegalArgumentException("Invalid backup file format"))
            }
            clearAllFarmData(uid).getOrThrow()

            val operations = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()
            val uRef = userDoc(uid)

            val pArr = root.optJSONArray("poultryEvents") ?: JSONArray()
            for (i in 0 until pArr.length()) {
                val o = pArr.getJSONObject(i)
                val qty = o.optInt("quantity", 1).coerceIn(1, 1_000_000)
                val unitCost = o.optDouble("unitCost", 0.0).coerceIn(0.0, 1_000_000.0)
                val total = o.optDouble("totalAmount", qty * unitCost).coerceIn(0.0, 100_000_000.0)
                operations.add(
                    uRef.collection("poultryEvents").document() to mapOf(
                        "userId" to uid,
                        "birdType" to BirdType.fromRaw(o.optString("birdType")).name,
                        "eventType" to PoultryEventType.fromRaw(o.optString("eventType")).name,
                        "quantity" to qty,
                        "unitCost" to unitCost,
                        "totalAmount" to total,
                        "breedOrBatch" to o.optString("breedOrBatch", "").take(120),
                        "notes" to o.optString("notes", "").take(400),
                        "eventTimestampMs" to o.optLong("timestamp", System.currentTimeMillis()).coerceAtLeast(0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val eArr = root.optJSONArray("eggRecords") ?: JSONArray()
            for (i in 0 until eArr.length()) {
                val o = eArr.getJSONObject(i)
                val good = o.optInt("goodCount", 0).coerceIn(0, 1_000_000)
                val damaged = o.optInt("damagedCount", 0).coerceIn(0, 1_000_000)
                if (good + damaged < 1) continue
                operations.add(
                    uRef.collection("eggRecords").document() to mapOf(
                        "userId" to uid,
                        "birdType" to BirdType.fromRaw(o.optString("birdType")).name,
                        "goodCount" to good,
                        "damagedCount" to damaged,
                        "notes" to o.optString("notes", "").take(400),
                        "eventTimestampMs" to o.optLong("timestamp", System.currentTimeMillis()).coerceAtLeast(0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val stockIdMap = mutableMapOf<String, String>()
            val sArr = root.optJSONArray("feedStocks") ?: JSONArray()
            for (i in 0 until sArr.length()) {
                val o = sArr.getJSONObject(i)
                val feedName = o.optString("feedName", "Feed").ifBlank { "Feed" }.take(120)
                val ref = uRef.collection("feedStocks").document()
                stockIdMap[feedName] = ref.id
                operations.add(
                    ref to mapOf(
                        "userId" to uid,
                        "feedName" to feedName,
                        "remainingKg" to o.optDouble("remainingKg", 0.0).coerceIn(0.0, 10_000_000.0),
                        "lastPricePerKg" to o.optDouble("lastPricePerKg", 0.0).coerceIn(0.0, 1_000_000.0),
                        "eventTimestampMs" to o.optLong("updatedAt", System.currentTimeMillis()).coerceAtLeast(0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val lArr = root.optJSONArray("feedLogs") ?: JSONArray()
            for (i in 0 until lArr.length()) {
                val o = lArr.getJSONObject(i)
                val feedName = o.optString("feedName", "Feed").ifBlank { "Feed" }.take(120)
                val qtyKg = o.optDouble("quantityKg", 1.0).coerceIn(0.01, 10_000_000.0)
                operations.add(
                    uRef.collection("feedLogs").document() to mapOf(
                        "userId" to uid,
                        "feedStockId" to (stockIdMap[feedName] ?: ""),
                        "feedName" to feedName,
                        "actionType" to FeedActionType.fromRaw(o.optString("actionType")).name,
                        "quantityKg" to qtyKg,
                        "unitPrice" to o.optDouble("unitPrice", 0.0).coerceIn(0.0, 1_000_000.0),
                        "totalCost" to o.optDouble("totalCost", 0.0).coerceIn(0.0, 100_000_000.0),
                        "birdType" to BirdType.fromRaw(o.optString("birdType")).name,
                        "supplierOrNotes" to o.optString("supplierOrNotes", "").take(400),
                        "eventTimestampMs" to o.optLong("timestamp", System.currentTimeMillis()).coerceAtLeast(0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val mArr = root.optJSONArray("medicineVaccines") ?: JSONArray()
            for (i in 0 until mArr.length()) {
                val o = mArr.getJSONObject(i)
                val name = o.optString("name", "Medicine").ifBlank { "Medicine" }.take(150)
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("recordType", MedicineRecordType.fromRaw(o.optString("recordType")).name)
                    put("name", name)
                    put("targetBirdType", BirdType.fromRaw(o.optString("targetBirdType")).name)
                    put("cost", o.optDouble("cost", 0.0).coerceIn(0.0, 100_000_000.0))
                    if (o.has("scheduledDate")) {
                        put("scheduledDateMs", o.optLong("scheduledDate").coerceAtLeast(0L))
                    }
                    put("completed", o.optBoolean("isCompleted", o.optBoolean("completed", false)))
                    put("dosageOrNotes", o.optString("dosageOrNotes", "").take(400))
                    put("eventTimestampMs", o.optLong("timestamp", System.currentTimeMillis()).coerceAtLeast(0L))
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                operations.add(uRef.collection("medicineVaccines").document() to payload)
            }

            val saleArr = root.optJSONArray("salesRecords") ?: JSONArray()
            for (i in 0 until saleArr.length()) {
                val o = saleArr.getJSONObject(i)
                val qty = o.optInt("quantity", 1).coerceIn(1, 1_000_000)
                val unitPrice = o.optDouble("unitPrice", 0.0).coerceIn(0.0, 1_000_000.0)
                val total = o.optDouble("totalAmount", qty * unitPrice).coerceIn(0.0, 100_000_000.0)
                val paid = o.optDouble("paidAmount", total).coerceIn(0.0, total)
                val due = (total - paid).coerceAtLeast(0.0)
                operations.add(
                    uRef.collection("salesRecords").document() to mapOf(
                        "userId" to uid,
                        "itemType" to SaleItemType.fromRaw(o.optString("itemType")).name,
                        "customerName" to o.optString("customerName", "Customer").ifBlank { "Customer" }.take(120),
                        "customerPhone" to o.optString("customerPhone", "").take(30),
                        "quantity" to qty,
                        "unitPrice" to unitPrice,
                        "totalAmount" to total,
                        "paidAmount" to paid,
                        "dueAmount" to due,
                        "notes" to o.optString("notes", "").take(400),
                        "eventTimestampMs" to o.optLong("timestamp", System.currentTimeMillis()).coerceAtLeast(0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val fArr = root.optJSONArray("financeRecords") ?: JSONArray()
            for (i in 0 until fArr.length()) {
                val o = fArr.getJSONObject(i)
                val amt = o.optDouble("amount", 0.0).coerceIn(0.01, 100_000_000.0)
                val title = o.optString("title", "Entry").ifBlank { "Entry" }.take(160)
                operations.add(
                    uRef.collection("financeRecords").document() to mapOf(
                        "userId" to uid,
                        "income" to o.optBoolean("isIncome", o.optBoolean("income", false)),
                        "category" to ExpenseCategory.fromRaw(o.optString("category")).name,
                        "title" to title,
                        "amount" to amt,
                        "notes" to o.optString("notes", "").take(400),
                        "eventTimestampMs" to o.optLong("timestamp", System.currentTimeMillis()).coerceAtLeast(0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            operations.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, data) -> batch.set(ref, data) }
                batch.commit().await()
            }
            Result.success(operations.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun deleteSubcollectionDoc(
        userId: String,
        collectionName: String,
        docId: String
    ): Result<Unit> {
        val path = "users/$userId/$collectionName/$docId"
        return try {
            val uid = requireAuthorizedUid(userId)
            require(docId.isNotBlank()) { "Document ID must not be blank" }
            userDoc(uid).collection(collectionName).document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
