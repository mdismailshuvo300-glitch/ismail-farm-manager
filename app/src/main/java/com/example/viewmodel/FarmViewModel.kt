package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.example.data.local.PoultryEventEntity
import com.example.data.local.PoultryEventType
import com.example.data.local.SaleItemType
import com.example.data.local.SaleRecordEntity
import com.example.data.local.SyncStatus
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.FarmRepository
import com.example.i18n.AppStrings
import com.example.util.BackupAndExportManager
import com.example.util.Formatters
import com.example.util.NetworkStatusMonitor
import com.example.util.NotificationHelper
import com.example.util.ReportSummaryData
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ReportPeriod { DAILY, WEEKLY, MONTHLY, YEARLY }

data class FarmUiState(
    val userId: Long = 0L,
    val isOnline: Boolean = false,
    val poultryEvents: List<PoultryEventEntity> = emptyList(),
    val eggRecords: List<EggRecordEntity> = emptyList(),
    val feedStocks: List<FeedStockEntity> = emptyList(),
    val feedLogs: List<FeedLogEntity> = emptyList(),
    val medicineRecords: List<MedicineVaccineEntity> = emptyList(),
    val sales: List<SaleRecordEntity> = emptyList(),
    val financeRecords: List<FinanceRecordEntity> = emptyList(),
    val notifications: List<FarmNotificationEntity> = emptyList(),
    // Computed Dashboard KPIs
    val totalChickens: Int = 0,
    val totalDucks: Int = 0,
    val chickenEggsToday: Int = 0,
    val duckEggsToday: Int = 0,
    val totalEggsToday: Int = 0,
    val feedUsedTodayKg: Double = 0.0,
    val totalFeedUsedKg: Double = 0.0,
    val totalFeedStockKg: Double = 0.0,
    val lowStockItems: List<FeedStockEntity> = emptyList(),
    val totalSalesAmount: Double = 0.0,
    val todayIncome: Double = 0.0,
    val todayExpenses: Double = 0.0,
    val totalIncome: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val totalProfitOrLoss: Double = 0.0,
    val totalDueReceivable: Double = 0.0,
    val upcomingVaccinesCount: Int = 0,
    val unreadNotificationsCount: Int = 0,
    val pendingSyncCount: Int = 0
)

class FarmViewModel(
    private val userId: Long,
    private val db: IsmailFarmDatabase,
    private val repository: FarmRepository,
    private val prefsRepository: UserPreferencesRepository,
    appContext: Context
) : ViewModel() {

    private val coreCollectionsFlow = combine(
        repository.observePoultryEvents(userId),
        repository.observeEggRecords(userId),
        repository.observeFeedStocks(userId),
        repository.observeFeedLogs(userId),
        repository.observeMedicineRecords(userId)
    ) { poultry, eggs, stocks, feedLogs, meds ->
        CoreDataBundle(poultry, eggs, stocks, feedLogs, meds)
    }

    private val financeAndAlertsFlow = combine(
        repository.observeSales(userId),
        repository.observeFinance(userId),
        repository.observeNotifications(userId),
        prefsRepository.preferencesFlow,
        NetworkStatusMonitor.observeIsOnline(appContext)
    ) { sales, finance, notifs, prefs, isOnline ->
        FinanceAlertBundle(sales, finance, notifs, prefs, isOnline)
    }

    val uiState: StateFlow<FarmUiState> = combine(
        coreCollectionsFlow,
        financeAndAlertsFlow
    ) { core, fin ->
        val now = System.currentTimeMillis()
        val poultry = core.poultry
        val eggs = core.eggs
        val stocks = core.stocks
        val feedLogs = core.feedLogs
        val meds = core.meds
        val sales = fin.sales
        val finance = fin.finance
        val notifs = fin.notifs
        val thresholdKg = fin.prefs.lowFeedThresholdKg

        val totalChickens = poultry.filter { it.birdType == BirdType.CHICKEN }.sumOf {
            when (it.eventType) {
                PoultryEventType.PURCHASE -> it.quantity
                PoultryEventType.DEATH_LOSS, PoultryEventType.SALE -> -it.quantity
            }
        }.coerceAtLeast(0)

        val totalDucks = poultry.filter { it.birdType == BirdType.DUCK }.sumOf {
            when (it.eventType) {
                PoultryEventType.PURCHASE -> it.quantity
                PoultryEventType.DEATH_LOSS, PoultryEventType.SALE -> -it.quantity
            }
        }.coerceAtLeast(0)

        val todayEggList = eggs.filter { Formatters.isSameDay(it.timestamp, now) }
        val chickenEggsToday = todayEggList.filter { it.birdType == BirdType.CHICKEN }.sumOf { it.totalCount }
        val duckEggsToday = todayEggList.filter { it.birdType == BirdType.DUCK }.sumOf { it.totalCount }

        val usageLogs = feedLogs.filter { it.actionType == FeedActionType.USAGE }
        val feedUsedToday = usageLogs.filter { Formatters.isSameDay(it.timestamp, now) }.sumOf { it.quantityKg }
        val totalFeedUsed = usageLogs.sumOf { it.quantityKg }
        val totalFeedStock = stocks.sumOf { it.remainingKg }
        val lowStocks = stocks.filter { it.remainingKg <= thresholdKg }

        val totalSales = sales.sumOf { it.totalAmount }
        val totalDue = sales.sumOf { it.dueAmount }

        val todaySalesIncome = sales.filter { Formatters.isSameDay(it.timestamp, now) }.sumOf { it.paidAmount }
        val todayExtraIncome = finance.filter { it.isIncome && Formatters.isSameDay(it.timestamp, now) }.sumOf { it.amount }
        val todayIncome = todaySalesIncome + todayExtraIncome

        val todayExpenses = finance.filter { !it.isIncome && Formatters.isSameDay(it.timestamp, now) }.sumOf { it.amount }

        val totalIncome = sales.sumOf { it.paidAmount } + finance.filter { it.isIncome }.sumOf { it.amount }
        val totalExpenses = finance.filter { !it.isIncome }.sumOf { it.amount }

        val upcomingThreshold = Formatters.daysAheadMillis(3)
        val upcomingVaccines = meds.count {
            it.recordType == MedicineRecordType.VACCINATION && !it.isCompleted && (it.scheduledDate ?: Long.MAX_VALUE) <= upcomingThreshold
        }

        val pendingCount = poultry.count { it.syncStatus == SyncStatus.PENDING_SYNC } +
            eggs.count { it.syncStatus == SyncStatus.PENDING_SYNC } +
            stocks.count { it.syncStatus == SyncStatus.PENDING_SYNC } +
            feedLogs.count { it.syncStatus == SyncStatus.PENDING_SYNC } +
            meds.count { it.syncStatus == SyncStatus.PENDING_SYNC } +
            sales.count { it.syncStatus == SyncStatus.PENDING_SYNC } +
            finance.count { it.syncStatus == SyncStatus.PENDING_SYNC }

        FarmUiState(
            userId = userId,
            isOnline = fin.isOnline,
            poultryEvents = poultry,
            eggRecords = eggs,
            feedStocks = stocks,
            feedLogs = feedLogs,
            medicineRecords = meds,
            sales = sales,
            financeRecords = finance,
            notifications = notifs,
            totalChickens = totalChickens,
            totalDucks = totalDucks,
            chickenEggsToday = chickenEggsToday,
            duckEggsToday = duckEggsToday,
            totalEggsToday = chickenEggsToday + duckEggsToday,
            feedUsedTodayKg = feedUsedToday,
            totalFeedUsedKg = totalFeedUsed,
            totalFeedStockKg = totalFeedStock,
            lowStockItems = lowStocks,
            totalSalesAmount = totalSales,
            todayIncome = todayIncome,
            todayExpenses = todayExpenses,
            totalIncome = totalIncome,
            totalExpenses = totalExpenses,
            totalProfitOrLoss = totalIncome - totalExpenses,
            totalDueReceivable = totalDue,
            upcomingVaccinesCount = upcomingVaccines,
            unreadNotificationsCount = notifs.count { !it.isRead },
            pendingSyncCount = pendingCount
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = FarmUiState(userId = userId)
    )

    fun addPoultryEvent(
        birdType: BirdType,
        eventType: PoultryEventType,
        quantity: Int,
        unitCost: Double,
        breedOrBatch: String,
        notes: String
    ) {
        viewModelScope.launch {
            repository.addPoultryEvent(userId, birdType, eventType, quantity, unitCost, breedOrBatch, notes)
        }
    }

    fun deletePoultryEvent(id: Long) {
        viewModelScope.launch { repository.deletePoultryEvent(userId, id) }
    }

    fun addEggRecord(birdType: BirdType, goodCount: Int, damagedCount: Int, notes: String) {
        viewModelScope.launch {
            repository.addEggRecord(userId, birdType, goodCount, damagedCount, notes)
        }
    }

    fun deleteEggRecord(id: Long) {
        viewModelScope.launch { repository.deleteEggRecord(userId, id) }
    }

    fun buyFeed(feedName: String, quantityKg: Double, pricePerKg: Double, supplier: String) {
        viewModelScope.launch {
            repository.buyFeed(userId, feedName, quantityKg, pricePerKg, supplier)
        }
    }

    fun useFeed(stockId: Long, quantityKg: Double, birdType: BirdType, notes: String) {
        viewModelScope.launch {
            repository.useFeed(userId, stockId, quantityKg, birdType, notes)
        }
    }

    fun addMedicineOrVaccine(
        recordType: MedicineRecordType,
        name: String,
        targetBirdType: BirdType,
        cost: Double,
        scheduledDate: Long?,
        dosageOrNotes: String
    ) {
        viewModelScope.launch {
            repository.addMedicineOrVaccine(userId, recordType, name, targetBirdType, cost, scheduledDate, dosageOrNotes)
        }
    }

    fun toggleMedicineCompleted(id: Long, completed: Boolean) {
        viewModelScope.launch { repository.toggleMedicineCompleted(userId, id, completed) }
    }

    fun deleteMedicine(id: Long) {
        viewModelScope.launch { repository.deleteMedicineRecord(userId, id) }
    }

    fun addSale(
        itemType: SaleItemType,
        customerName: String,
        customerPhone: String,
        quantity: Int,
        unitPrice: Double,
        paidAmount: Double,
        notes: String
    ) {
        viewModelScope.launch {
            repository.addSale(userId, itemType, customerName, customerPhone, quantity, unitPrice, paidAmount, notes)
        }
    }

    fun collectDuePayment(saleId: Long, amount: Double) {
        viewModelScope.launch { repository.collectSaleDuePayment(userId, saleId, amount) }
    }

    fun deleteSale(id: Long) {
        viewModelScope.launch { repository.deleteSale(userId, id) }
    }

    fun addFinanceRecord(
        isIncome: Boolean,
        category: ExpenseCategory,
        title: String,
        amount: Double,
        notes: String
    ) {
        viewModelScope.launch {
            repository.addFinanceRecord(userId, isIncome, category, title, amount, notes)
        }
    }

    fun deleteFinanceRecord(id: Long) {
        viewModelScope.launch { repository.deleteFinanceRecord(userId, id) }
    }

    fun evaluateAlerts(
        context: Context,
        strings: AppStrings,
        lowFeedThresholdKg: Double,
        postSystemNotifications: Boolean
    ) {
        viewModelScope.launch {
            val newAlerts = repository.evaluateAlerts(userId, lowFeedThresholdKg, strings)
            if (postSystemNotifications) {
                newAlerts.forEachIndexed { idx, alert ->
                    NotificationHelper.postNotification(
                        context = context,
                        id = (alert.id.toInt() + idx + 100),
                        title = alert.title,
                        message = alert.message
                    )
                }
            }
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { repository.markAllNotificationsRead(userId) }
    }

    fun markNotificationRead(id: Long) {
        viewModelScope.launch { repository.markNotificationRead(userId, id) }
    }

    fun clearAllFarmData() {
        viewModelScope.launch { repository.clearAllFarmData(userId) }
    }

    fun saveLocalSnapshot() {
        viewModelScope.launch {
            repository.markAllLocalSnapshotSaved(userId)
            prefsRepository.setLastLocalSnapshotAt(System.currentTimeMillis())
        }
    }

    suspend fun exportBackupJson(farmName: String): String =
        BackupAndExportManager.buildUserBackupJson(userId, farmName, db)

    suspend fun restoreBackupJson(json: String): Result<Int> =
        BackupAndExportManager.restoreUserBackupJson(userId, json, db)

    fun computeReportSummary(period: ReportPeriod, periodTitle: String): ReportSummaryData {
        val state = uiState.value
        val startMillis = when (period) {
            ReportPeriod.DAILY -> Formatters.startOfTodayMillis()
            ReportPeriod.WEEKLY -> Formatters.daysAgoMillis(6)
            ReportPeriod.MONTHLY -> Formatters.daysAgoMillis(29)
            ReportPeriod.YEARLY -> Formatters.daysAgoMillis(364)
        }
        val eggs = state.eggRecords.filter { it.timestamp >= startMillis }
        val sales = state.sales.filter { it.timestamp >= startMillis }
        val finance = state.financeRecords.filter { it.timestamp >= startMillis }

        return ReportSummaryData(
            periodTitle = periodTitle,
            chickenEggs = eggs.filter { it.birdType == BirdType.CHICKEN }.sumOf { it.totalCount },
            duckEggs = eggs.filter { it.birdType == BirdType.DUCK }.sumOf { it.totalCount },
            goodEggs = eggs.sumOf { it.goodCount },
            damagedEggs = eggs.sumOf { it.damagedCount },
            totalSalesAmount = sales.sumOf { it.totalAmount },
            totalCashCollected = sales.sumOf { it.paidAmount },
            totalDueAmount = sales.sumOf { it.dueAmount },
            extraIncomeAmount = finance.filter { it.isIncome }.sumOf { it.amount },
            feedExpense = finance.filter { !it.isIncome && it.category == ExpenseCategory.FEED }.sumOf { it.amount },
            medicineExpense = finance.filter { !it.isIncome && it.category == ExpenseCategory.MEDICINE }.sumOf { it.amount },
            salaryExpense = finance.filter { !it.isIncome && it.category == ExpenseCategory.SALARY }.sumOf { it.amount },
            poultryPurchaseExpense = finance.filter { !it.isIncome && it.category == ExpenseCategory.POULTRY_PURCHASE }.sumOf { it.amount },
            otherExpense = finance.filter { !it.isIncome && it.category == ExpenseCategory.OTHER }.sumOf { it.amount }
        )
    }

    private data class CoreDataBundle(
        val poultry: List<PoultryEventEntity>,
        val eggs: List<EggRecordEntity>,
        val stocks: List<FeedStockEntity>,
        val feedLogs: List<FeedLogEntity>,
        val meds: List<MedicineVaccineEntity>
    )

    private data class FinanceAlertBundle(
        val sales: List<SaleRecordEntity>,
        val finance: List<FinanceRecordEntity>,
        val notifs: List<FarmNotificationEntity>,
        val prefs: AppPreferences,
        val isOnline: Boolean
    )
}
