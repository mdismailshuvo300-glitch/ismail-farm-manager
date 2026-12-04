package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.BirdType
import com.example.data.local.EggRecordEntity
import com.example.data.local.ExpenseCategory
import com.example.data.local.FarmNotificationEntity
import com.example.data.local.FeedActionType
import com.example.data.local.FeedLogEntity
import com.example.data.local.FeedStockEntity
import com.example.data.local.FinanceRecordEntity
import com.example.data.local.IsmailFarmDatabase
import com.example.data.local.MedicineRecordType
import com.example.data.local.MedicineVaccineEntity
import com.example.data.local.NotificationType
import com.example.data.local.PoultryEventEntity
import com.example.data.local.PoultryEventType
import com.example.data.local.SaleItemType
import com.example.data.local.SaleRecordEntity
import com.example.data.local.SyncStatus
import com.example.i18n.AppStrings
import com.example.util.Formatters
import kotlinx.coroutines.flow.Flow

class FarmRepository(private val db: IsmailFarmDatabase) {
    private val poultryDao = db.poultryDao()
    private val eggDao = db.eggDao()
    private val feedDao = db.feedDao()
    private val medicineDao = db.medicineDao()
    private val salesDao = db.salesDao()
    private val financeDao = db.financeDao()
    private val notificationDao = db.notificationDao()

    fun observePoultryEvents(userId: Long): Flow<List<PoultryEventEntity>> = poultryDao.observeEvents(userId)
    fun observeEggRecords(userId: Long): Flow<List<EggRecordEntity>> = eggDao.observeEggRecords(userId)
    fun observeFeedStocks(userId: Long): Flow<List<FeedStockEntity>> = feedDao.observeStocks(userId)
    fun observeFeedLogs(userId: Long): Flow<List<FeedLogEntity>> = feedDao.observeFeedLogs(userId)
    fun observeMedicineRecords(userId: Long): Flow<List<MedicineVaccineEntity>> = medicineDao.observeRecords(userId)
    fun observeSales(userId: Long): Flow<List<SaleRecordEntity>> = salesDao.observeSales(userId)
    fun observeFinance(userId: Long): Flow<List<FinanceRecordEntity>> = financeDao.observeFinance(userId)
    fun observeNotifications(userId: Long): Flow<List<FarmNotificationEntity>> = notificationDao.observeNotifications(userId)

    suspend fun addPoultryEvent(
        userId: Long,
        birdType: BirdType,
        eventType: PoultryEventType,
        quantity: Int,
        unitCost: Double,
        breedOrBatch: String,
        notes: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        if (quantity <= 0) return
        val total = quantity * unitCost.coerceAtLeast(0.0)
        db.withTransaction {
            poultryDao.insertEvent(
                PoultryEventEntity(
                    ownerUserId = userId,
                    birdType = birdType,
                    eventType = eventType,
                    quantity = quantity,
                    unitCost = unitCost.coerceAtLeast(0.0),
                    totalAmount = total,
                    breedOrBatch = breedOrBatch.trim(),
                    notes = notes.trim(),
                    timestamp = timestamp
                )
            )
            if (eventType == PoultryEventType.PURCHASE && total > 0.0) {
                financeDao.insertFinance(
                    FinanceRecordEntity(
                        ownerUserId = userId,
                        isIncome = false,
                        category = ExpenseCategory.POULTRY_PURCHASE,
                        title = "${birdType.name}: $quantity (${breedOrBatch.ifBlank { "Batch" }})",
                        amount = total,
                        notes = notes.trim(),
                        timestamp = timestamp
                    )
                )
            }
        }
    }

    suspend fun deletePoultryEvent(userId: Long, id: Long) = poultryDao.deleteEvent(id, userId)

    suspend fun addEggRecord(
        userId: Long,
        birdType: BirdType,
        goodCount: Int,
        damagedCount: Int,
        notes: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        if (goodCount <= 0 && damagedCount <= 0) return
        eggDao.insertEggRecord(
            EggRecordEntity(
                ownerUserId = userId,
                birdType = birdType,
                goodCount = goodCount.coerceAtLeast(0),
                damagedCount = damagedCount.coerceAtLeast(0),
                notes = notes.trim(),
                timestamp = timestamp
            )
        )
    }

    suspend fun deleteEggRecord(userId: Long, id: Long) = eggDao.deleteEggRecord(id, userId)

    suspend fun buyFeed(
        userId: Long,
        feedName: String,
        quantityKg: Double,
        pricePerKg: Double,
        supplier: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val cleanName = feedName.trim()
        if (cleanName.isBlank() || quantityKg <= 0.0) return
        val totalCost = quantityKg * pricePerKg.coerceAtLeast(0.0)
        db.withTransaction {
            val existing = feedDao.findStockByName(userId, cleanName)
            val stockId = if (existing != null) {
                val updated = existing.copy(
                    remainingKg = existing.remainingKg + quantityKg,
                    lastPricePerKg = if (pricePerKg > 0.0) pricePerKg else existing.lastPricePerKg,
                    updatedAt = timestamp,
                    syncStatus = SyncStatus.PENDING_SYNC
                )
                feedDao.upsertStock(updated)
                existing.id
            } else {
                feedDao.upsertStock(
                    FeedStockEntity(
                        ownerUserId = userId,
                        feedName = cleanName,
                        remainingKg = quantityKg,
                        lastPricePerKg = pricePerKg.coerceAtLeast(0.0),
                        updatedAt = timestamp
                    )
                )
            }
            feedDao.insertFeedLog(
                FeedLogEntity(
                    ownerUserId = userId,
                    feedStockId = stockId,
                    feedName = cleanName,
                    actionType = FeedActionType.PURCHASE,
                    quantityKg = quantityKg,
                    unitPrice = pricePerKg.coerceAtLeast(0.0),
                    totalCost = totalCost,
                    supplierOrNotes = supplier.trim(),
                    timestamp = timestamp
                )
            )
            if (totalCost > 0.0) {
                financeDao.insertFinance(
                    FinanceRecordEntity(
                        ownerUserId = userId,
                        isIncome = false,
                        category = ExpenseCategory.FEED,
                        title = "$cleanName (${Formatters.formatKg(quantityKg)})",
                        amount = totalCost,
                        notes = supplier.trim(),
                        timestamp = timestamp
                    )
                )
            }
        }
    }

    suspend fun useFeed(
        userId: Long,
        stockId: Long,
        quantityKg: Double,
        birdType: BirdType,
        notes: String,
        timestamp: Long = System.currentTimeMillis()
    ): Boolean {
        if (quantityKg <= 0.0) return false
        return db.withTransaction {
            val stock = feedDao.findStockById(stockId, userId) ?: return@withTransaction false
            val newBalance = (stock.remainingKg - quantityKg).coerceAtLeast(0.0)
            feedDao.upsertStock(
                stock.copy(
                    remainingKg = newBalance,
                    updatedAt = timestamp,
                    syncStatus = SyncStatus.PENDING_SYNC
                )
            )
            feedDao.insertFeedLog(
                FeedLogEntity(
                    ownerUserId = userId,
                    feedStockId = stock.id,
                    feedName = stock.feedName,
                    actionType = FeedActionType.USAGE,
                    quantityKg = quantityKg,
                    unitPrice = stock.lastPricePerKg,
                    totalCost = 0.0,
                    birdType = birdType,
                    supplierOrNotes = notes.trim(),
                    timestamp = timestamp
                )
            )
            true
        }
    }

    suspend fun addMedicineOrVaccine(
        userId: Long,
        recordType: MedicineRecordType,
        name: String,
        targetBirdType: BirdType,
        cost: Double,
        scheduledDate: Long?,
        dosageOrNotes: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        val safeCost = cost.coerceAtLeast(0.0)
        db.withTransaction {
            medicineDao.insertRecord(
                MedicineVaccineEntity(
                    ownerUserId = userId,
                    recordType = recordType,
                    name = cleanName,
                    targetBirdType = targetBirdType,
                    cost = safeCost,
                    scheduledDate = scheduledDate,
                    isCompleted = recordType == MedicineRecordType.PURCHASE,
                    dosageOrNotes = dosageOrNotes.trim(),
                    timestamp = timestamp
                )
            )
            if (safeCost > 0.0) {
                financeDao.insertFinance(
                    FinanceRecordEntity(
                        ownerUserId = userId,
                        isIncome = false,
                        category = ExpenseCategory.MEDICINE,
                        title = "${recordType.name}: $cleanName",
                        amount = safeCost,
                        notes = dosageOrNotes.trim(),
                        timestamp = timestamp
                    )
                )
            }
        }
    }

    suspend fun toggleMedicineCompleted(userId: Long, id: Long, completed: Boolean) =
        medicineDao.setCompleted(id, userId, completed)

    suspend fun deleteMedicineRecord(userId: Long, id: Long) =
        medicineDao.deleteRecord(id, userId)

    suspend fun addSale(
        userId: Long,
        itemType: SaleItemType,
        customerName: String,
        customerPhone: String,
        quantity: Int,
        unitPrice: Double,
        paidAmount: Double,
        notes: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        if (quantity <= 0 || unitPrice < 0.0) return
        val total = quantity * unitPrice
        val safePaid = paidAmount.coerceIn(0.0, total)
        val due = (total - safePaid).coerceAtLeast(0.0)
        db.withTransaction {
            salesDao.insertSale(
                SaleRecordEntity(
                    ownerUserId = userId,
                    itemType = itemType,
                    customerName = customerName.trim().ifBlank { "Walk-in Customer" },
                    customerPhone = customerPhone.trim(),
                    quantity = quantity,
                    unitPrice = unitPrice,
                    totalAmount = total,
                    paidAmount = safePaid,
                    dueAmount = due,
                    notes = notes.trim(),
                    timestamp = timestamp
                )
            )
            // Keep flock live headcount synced when selling live chickens or ducks
            if (itemType == SaleItemType.CHICKEN || itemType == SaleItemType.DUCK) {
                poultryDao.insertEvent(
                    PoultryEventEntity(
                        ownerUserId = userId,
                        birdType = if (itemType == SaleItemType.CHICKEN) BirdType.CHICKEN else BirdType.DUCK,
                        eventType = PoultryEventType.SALE,
                        quantity = quantity,
                        unitCost = unitPrice,
                        totalAmount = total,
                        breedOrBatch = customerName.trim(),
                        notes = notes.trim(),
                        timestamp = timestamp
                    )
                )
            }
        }
    }

    suspend fun collectSaleDuePayment(userId: Long, saleId: Long, paymentAmount: Double) {
        if (paymentAmount <= 0.0) return
        db.withTransaction {
            val sale = salesDao.getSaleById(saleId, userId) ?: return@withTransaction
            val newPaid = (sale.paidAmount + paymentAmount).coerceAtMost(sale.totalAmount)
            val newDue = (sale.totalAmount - newPaid).coerceAtLeast(0.0)
            salesDao.updateSale(
                sale.copy(
                    paidAmount = newPaid,
                    dueAmount = newDue,
                    syncStatus = SyncStatus.PENDING_SYNC
                )
            )
        }
    }

    suspend fun deleteSale(userId: Long, id: Long) = salesDao.deleteSale(id, userId)

    suspend fun addFinanceRecord(
        userId: Long,
        isIncome: Boolean,
        category: ExpenseCategory,
        title: String,
        amount: Double,
        notes: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        if (amount <= 0.0 || title.isBlank()) return
        financeDao.insertFinance(
            FinanceRecordEntity(
                ownerUserId = userId,
                isIncome = isIncome,
                category = category,
                title = title.trim(),
                amount = amount,
                notes = notes.trim(),
                timestamp = timestamp
            )
        )
    }

    suspend fun deleteFinanceRecord(userId: Long, id: Long) = financeDao.deleteFinance(id, userId)

    suspend fun markAllNotificationsRead(userId: Long) = notificationDao.markAllRead(userId)

    suspend fun markNotificationRead(userId: Long, id: Long) = notificationDao.markRead(id, userId)

    suspend fun clearAllFarmData(userId: Long) {
        db.withTransaction {
            poultryDao.deleteAllForUser(userId)
            eggDao.deleteAllForUser(userId)
            feedDao.deleteAllLogsForUser(userId)
            feedDao.deleteAllStocksForUser(userId)
            medicineDao.deleteAllForUser(userId)
            salesDao.deleteAllForUser(userId)
            financeDao.deleteAllForUser(userId)
            notificationDao.deleteAllForUser(userId)
        }
    }

    suspend fun markAllLocalSnapshotSaved(userId: Long) {
        db.withTransaction {
            poultryDao.updateSyncStatus(userId, SyncStatus.LOCAL_SNAPSHOT_SAVED)
            eggDao.updateSyncStatus(userId, SyncStatus.LOCAL_SNAPSHOT_SAVED)
            feedDao.updateStockSyncStatus(userId, SyncStatus.LOCAL_SNAPSHOT_SAVED)
            feedDao.updateLogSyncStatus(userId, SyncStatus.LOCAL_SNAPSHOT_SAVED)
            medicineDao.updateSyncStatus(userId, SyncStatus.LOCAL_SNAPSHOT_SAVED)
            salesDao.updateSyncStatus(userId, SyncStatus.LOCAL_SNAPSHOT_SAVED)
            financeDao.updateSyncStatus(userId, SyncStatus.LOCAL_SNAPSHOT_SAVED)
        }
    }

    suspend fun evaluateAlerts(
        userId: Long,
        lowFeedThresholdKg: Double,
        strings: AppStrings
    ): List<FarmNotificationEntity> {
        val now = System.currentTimeMillis()
        val existing = notificationDao.getNotificationsOnce(userId)
        val createdAlerts = mutableListOf<FarmNotificationEntity>()

        suspend fun pushIfNotToday(type: NotificationType, title: String, msg: String) {
            val alreadyToday = existing.any { it.type == type && Formatters.isSameDay(it.timestamp, now) && it.message == msg }
            if (!alreadyToday) {
                val entity = FarmNotificationEntity(
                    ownerUserId = userId,
                    type = type,
                    title = title,
                    message = msg,
                    isRead = false,
                    timestamp = now
                )
                val id = notificationDao.insertNotification(entity)
                createdAlerts.add(entity.copy(id = id))
            }
        }

        val todayEggs = eggDao.getEggRecordsOnce(userId).filter { Formatters.isSameDay(it.timestamp, now) }
        val poultryEvents = poultryDao.getEventsOnce(userId)
        val totalBirds = poultryEvents.sumOf {
            when (it.eventType) {
                PoultryEventType.PURCHASE -> it.quantity
                PoultryEventType.DEATH_LOSS, PoultryEventType.SALE -> -it.quantity
            }
        }
        if (totalBirds > 0 && todayEggs.isEmpty()) {
            pushIfNotToday(
                NotificationType.EGG_REMINDER,
                strings.eggProduction,
                "${strings.collectEggs} (${strings.today})"
            )
        }

        val lowStocks = feedDao.getStocksOnce(userId).filter { it.remainingKg <= lowFeedThresholdKg }
        for (stock in lowStocks) {
            pushIfNotToday(
                NotificationType.LOW_FEED,
                strings.lowStockAlert,
                "${stock.feedName}: ${Formatters.formatKg(stock.remainingKg)}"
            )
        }

        val upcomingThreshold = Formatters.daysAheadMillis(3)
        val meds = medicineDao.getRecordsOnce(userId)
        meds.filter { it.recordType == MedicineRecordType.VACCINATION && !it.isCompleted && (it.scheduledDate ?: Long.MAX_VALUE) <= upcomingThreshold }
            .forEach { vac ->
                pushIfNotToday(
                    NotificationType.VACCINATION,
                    strings.upcomingReminders,
                    "${vac.name} (${vac.targetBirdType.name}) - ${Formatters.formatDate(vac.scheduledDate ?: now)}"
                )
            }

        meds.filter { it.recordType == MedicineRecordType.TREATMENT && !it.isCompleted }
            .forEach { tr ->
                pushIfNotToday(
                    NotificationType.MEDICINE,
                    strings.medicineAndVaccination,
                    "${tr.name}: ${tr.dosageOrNotes}"
                )
            }

        val dueSales = salesDao.getSalesOnce(userId).filter { it.dueAmount > 0.01 }
        if (dueSales.isNotEmpty()) {
            val totalDue = dueSales.sumOf { it.dueAmount }
            pushIfNotToday(
                NotificationType.DUE_PAYMENT,
                strings.duePayments,
                "${dueSales.size} (${Formatters.formatTaka(totalDue)})"
            )
        }

        return createdAlerts
    }
}
