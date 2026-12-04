package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.example.data.model.PoultryEvent
import com.example.data.model.PoultryEventType
import com.example.data.model.SaleRecord
import com.example.data.model.SaleItemType
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.FarmRepository
import com.example.data.repository.FirestoreCollectionSnapshot
import com.example.i18n.AppStrings
import com.example.util.BackupAndExportManager
import com.example.util.Formatters
import com.example.util.NetworkStatusMonitor
import com.example.util.NotificationHelper
import com.example.util.ReportSummaryData
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ReportPeriod { DAILY, WEEKLY, MONTHLY, YEARLY }

data class FarmUiState(
    val userId: String = "",
    val hasLoadedData: Boolean = false,
    val isOnline: Boolean = false,
    val syncError: String? = null,
    val poultryEvents: List<PoultryEvent> = emptyList(),
    val eggRecords: List<EggRecord> = emptyList(),
    val feedStocks: List<FeedStock> = emptyList(),
    val feedLogs: List<FeedLog> = emptyList(),
    val medicineRecords: List<MedicineVaccine> = emptyList(),
    val sales: List<SaleRecord> = emptyList(),
    val financeRecords: List<FinanceRecord> = emptyList(),
    val notifications: List<FarmNotification> = emptyList(),
    // Computed Dashboard KPIs
    val totalChickens: Int = 0,
    val totalDucks: Int = 0,
    val chickenEggsToday: Int = 0,
    val duckEggsToday: Int = 0,
    val totalEggsToday: Int = 0,
    val feedUsedTodayKg: Double = 0.0,
    val totalFeedUsedKg: Double = 0.0,
    val totalFeedStockKg: Double = 0.0,
    val lowStockItems: List<FeedStock> = emptyList(),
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
    private val userId: String,
    private val repository: FarmRepository,
    private val authRepository: AuthRepository,
    private val prefsRepository: UserPreferencesRepository,
    appContext: Context
) : ViewModel() {

    private val _syncError = MutableStateFlow<String?>(null)

    private fun <T> Flow<FirestoreCollectionSnapshot<T>>.safeSnapshotFlow(): Flow<FirestoreCollectionSnapshot<T>> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            _syncError.value = firestoreError?.localizedMessage ?: error.localizedMessage ?: "Cloud sync error"
            emit(FirestoreCollectionSnapshot(emptyList(), 0))
        }

    private val coreCollectionsFlow = combine(
        repository.observePoultryEvents(userId).safeSnapshotFlow(),
        repository.observeEggRecords(userId).safeSnapshotFlow(),
        repository.observeFeedStocks(userId).safeSnapshotFlow(),
        repository.observeFeedLogs(userId).safeSnapshotFlow(),
        repository.observeMedicineRecords(userId).safeSnapshotFlow()
    ) { poultry, eggs, stocks, feedLogs, meds ->
        CoreDataBundle(poultry, eggs, stocks, feedLogs, meds)
    }

    private val financeAndAlertsFlow = combine(
        repository.observeSales(userId).safeSnapshotFlow(),
        repository.observeFinance(userId).safeSnapshotFlow(),
        repository.observeNotifications(userId).safeSnapshotFlow(),
        prefsRepository.preferencesFlow,
        NetworkStatusMonitor.observeIsOnline(appContext)
    ) { sales, finance, notifs, prefs, isOnline ->
        FinanceAlertBundle(sales, finance, notifs, prefs, isOnline)
    }

    val uiState: StateFlow<FarmUiState> = combine(
        coreCollectionsFlow,
        financeAndAlertsFlow,
        _syncError
    ) { core, fin, syncErr ->
        val now = System.currentTimeMillis()
        val poultry = core.poultry.items
        val eggs = core.eggs.items
        val stocks = core.stocks.items
        val feedLogs = core.feedLogs.items
        val meds = core.meds.items
        val sales = fin.sales.items
        val finance = fin.finance.items
        val notifs = fin.notifs.items
        val thresholdKg = fin.prefs.lowFeedThresholdKg

        val totalChickens = poultry.filter { it.parsedBirdType == BirdType.CHICKEN }.sumOf {
            when (it.parsedEventType) {
                PoultryEventType.PURCHASE -> it.quantity
                PoultryEventType.DEATH_LOSS, PoultryEventType.SALE -> -it.quantity
            }
        }.coerceAtLeast(0)

        val totalDucks = poultry.filter { it.parsedBirdType == BirdType.DUCK }.sumOf {
            when (it.parsedEventType) {
                PoultryEventType.PURCHASE -> it.quantity
                PoultryEventType.DEATH_LOSS, PoultryEventType.SALE -> -it.quantity
            }
        }.coerceAtLeast(0)

        val todayEggList = eggs.filter { Formatters.isSameDay(it.eventTimestampMs, now) }
        val chickenEggsToday = todayEggList.filter { it.parsedBirdType == BirdType.CHICKEN }.sumOf { it.totalCount }
        val duckEggsToday = todayEggList.filter { it.parsedBirdType == BirdType.DUCK }.sumOf { it.totalCount }

        val usageLogs = feedLogs.filter { it.parsedActionType == FeedActionType.USAGE }
        val feedUsedToday = usageLogs.filter { Formatters.isSameDay(it.eventTimestampMs, now) }.sumOf { it.quantityKg }
        val totalFeedUsed = usageLogs.sumOf { it.quantityKg }
        val totalFeedStock = stocks.sumOf { it.remainingKg }
        val lowStocks = stocks.filter { it.remainingKg <= thresholdKg }

        val totalSales = sales.sumOf { it.totalAmount }
        val totalDue = sales.sumOf { it.dueAmount }

        val todaySalesIncome = sales.filter { Formatters.isSameDay(it.eventTimestampMs, now) }.sumOf { it.paidAmount }
        val todayExtraIncome = finance.filter { it.income && Formatters.isSameDay(it.eventTimestampMs, now) }.sumOf { it.amount }
        val todayIncome = todaySalesIncome + todayExtraIncome

        val todayExpenses = finance.filter { !it.income && Formatters.isSameDay(it.eventTimestampMs, now) }.sumOf { it.amount }

        val totalIncome = sales.sumOf { it.paidAmount } + finance.filter { it.income }.sumOf { it.amount }
        val totalExpenses = finance.filter { !it.income }.sumOf { it.amount }

        val upcomingThreshold = Formatters.daysAheadMillis(3)
        val upcomingVaccines = meds.count {
            it.parsedRecordType == MedicineRecordType.VACCINATION && !it.completed &&
                (it.scheduledDateMs ?: Long.MAX_VALUE) <= upcomingThreshold
        }

        val pendingCount = core.poultry.pendingWritesCount +
            core.eggs.pendingWritesCount +
            core.stocks.pendingWritesCount +
            core.feedLogs.pendingWritesCount +
            core.meds.pendingWritesCount +
            fin.sales.pendingWritesCount +
            fin.finance.pendingWritesCount +
            fin.notifs.pendingWritesCount

        FarmUiState(
            userId = userId,
            hasLoadedData = true,
            isOnline = fin.isOnline,
            syncError = syncErr,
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
            unreadNotificationsCount = notifs.count { !it.read },
            pendingSyncCount = pendingCount
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = FarmUiState(userId = userId)
    )

    init {
        viewModelScope.launch {
            uiState
                .filter { it.hasLoadedData }
                .map { Triple(it.totalChickens, it.totalDucks, it.totalSalesAmount) }
                .distinctUntilChanged()
                .collect { (chickens, ducks, salesBdt) ->
                    authRepository.syncUserSummaryCounters(userId, chickens, ducks, salesBdt)
                }
        }
    }

    fun clearSyncError() {
        _syncError.value = null
    }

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
                .onFailure { _syncError.value = it.localizedMessage }
        }
    }

    fun deletePoultryEvent(docId: String) {
        viewModelScope.launch {
            repository.deletePoultryEvent(userId, docId)
                .onFailure { _syncError.value = it.localizedMessage }
        }
    }

    fun addEggRecord(birdType: BirdType, goodCount: Int, damagedCount: Int, notes: String) {
        viewModelScope.launch {
            repository.addEggRecord(userId, birdType, goodCount, damagedCount, notes)
                .onFailure { _syncError.value = it.localizedMessage }
        }
    }

    fun deleteEggRecord(docId: String) {
        viewModelScope.launch {
            repository.deleteEggRecord(userId, docId)
                .onFailure { _syncError.value = it.localizedMessage }
        }
    }

    fun buyFeed(feedName: String, quantityKg: Double, pricePerKg: Double, supplier: String) {
        viewModelScope.launch {
            repository.buyFeed(userId, feedName, quantityKg, pricePerKg, supplier)
                .onFailure { _syncError.value = it.localizedMessage }
        }
    }

    fun useFeed(stockId: String, quantityKg: Double, birdType: BirdType, notes: String) {
        viewModelScope.launch {
            repository.useFeed(userId, stockId, quantityKg, birdType, notes)
                .onFailure { _syncError.value = it.localizedMessage }
        }
    }

    fun addMedicineOrVaccine(
        recordType: MedicineRecordType,
        name: String,
        targetBirdType: BirdType,
        cost: Double,
        scheduledDateMs: Long?,
        dosageOrNotes: String
    ) {
        viewModelScope.launch {
            repository.addMedicineOrVaccine(userId, recordType, name, targetBirdType, cost, scheduledDateMs, dosageOrNotes)
                .onFailure { _syncError.value = it.localizedMessage }
        }
    }

    fun toggleMedicineCompleted(docId: String, completed: Boolean) {
        viewModelScope.launch {
            repository.toggleMedicineCompleted(userId, docId, completed)
                .onFailure { _syncError.value = it.localizedMessage }
        }
    }

    fun deleteMedicine(docId: String) {
        viewModelScope.launch {
            repository.deleteMedicineRecord(userId, docId)
                .onFailure { _syncError.value = it.localizedMessage }
        }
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
                .onFailure { _syncError.value = it.localizedMessage }
        }
    }

    fun collectDuePayment(saleId: String, amount: Double) {
        viewModelScope.launch {
            repository.collectSaleDuePayment(userId, saleId, amount)
                .onFailure { _syncError.value = it.localizedMessage }
        }
    }

    fun deleteSale(docId: String) {
        viewModelScope.launch {
            repository.deleteSale(userId, docId)
                .onFailure { _syncError.value = it.localizedMessage }
        }
    }

    fun addFinanceRecord(
        income: Boolean,
        category: ExpenseCategory,
        title: String,
        amount: Double,
        notes: String
    ) {
        viewModelScope.launch {
            repository.addFinanceRecord(userId, income, category, title, amount, notes)
                .onFailure { _syncError.value = it.localizedMessage }
        }
    }

    fun deleteFinanceRecord(docId: String) {
        viewModelScope.launch {
            repository.deleteFinanceRecord(userId, docId)
                .onFailure { _syncError.value = it.localizedMessage }
        }
    }

    fun evaluateAlerts(
        context: Context,
        strings: AppStrings,
        lowFeedThresholdKg: Double,
        postSystemNotifications: Boolean
    ) {
        viewModelScope.launch {
            repository.evaluateAlerts(userId, lowFeedThresholdKg, strings)
                .onSuccess { newAlerts ->
                    if (postSystemNotifications) {
                        newAlerts.forEachIndexed { idx, alert ->
                            NotificationHelper.postNotification(
                                context = context,
                                id = ((alert.id.hashCode() and 0x7FFF) + idx + 100),
                                title = alert.title,
                                message = alert.message
                            )
                        }
                    }
                }
                .onFailure { _syncError.value = it.localizedMessage }
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            repository.markAllNotificationsRead(userId)
                .onFailure { _syncError.value = it.localizedMessage }
        }
    }

    fun markNotificationRead(docId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(userId, docId)
                .onFailure { _syncError.value = it.localizedMessage }
        }
    }

    fun clearAllFarmData() {
        viewModelScope.launch {
            repository.clearAllFarmData(userId)
                .onFailure { _syncError.value = it.localizedMessage }
        }
    }

    fun recordSyncTimestamp() {
        viewModelScope.launch {
            prefsRepository.setLastSyncedAt(System.currentTimeMillis())
        }
    }

    fun exportBackupJson(farmName: String): String {
        val st = uiState.value
        return BackupAndExportManager.buildUserBackupJson(
            farmName = farmName,
            poultryEvents = st.poultryEvents,
            eggRecords = st.eggRecords,
            feedStocks = st.feedStocks,
            feedLogs = st.feedLogs,
            medicineVaccines = st.medicineRecords,
            sales = st.sales,
            finance = st.financeRecords
        )
    }

    suspend fun restoreBackupJson(json: String): Result<Int> {
        val res = repository.restoreBackupJson(userId, json)
        res.onSuccess {
            prefsRepository.setLastSyncedAt(System.currentTimeMillis())
        }.onFailure { err ->
            _syncError.value = err.localizedMessage
        }
        return res
    }

    fun computeReportSummary(period: ReportPeriod, periodTitle: String): ReportSummaryData {
        val state = uiState.value
        val startMillis = when (period) {
            ReportPeriod.DAILY -> Formatters.startOfTodayMillis()
            ReportPeriod.WEEKLY -> Formatters.daysAgoMillis(6)
            ReportPeriod.MONTHLY -> Formatters.daysAgoMillis(29)
            ReportPeriod.YEARLY -> Formatters.daysAgoMillis(364)
        }
        val eggs = state.eggRecords.filter { it.eventTimestampMs >= startMillis }
        val sales = state.sales.filter { it.eventTimestampMs >= startMillis }
        val finance = state.financeRecords.filter { it.eventTimestampMs >= startMillis }

        return ReportSummaryData(
            periodTitle = periodTitle,
            chickenEggs = eggs.filter { it.parsedBirdType == BirdType.CHICKEN }.sumOf { it.totalCount },
            duckEggs = eggs.filter { it.parsedBirdType == BirdType.DUCK }.sumOf { it.totalCount },
            goodEggs = eggs.sumOf { it.goodCount },
            damagedEggs = eggs.sumOf { it.damagedCount },
            totalSalesAmount = sales.sumOf { it.totalAmount },
            totalCashCollected = sales.sumOf { it.paidAmount },
            totalDueAmount = sales.sumOf { it.dueAmount },
            extraIncomeAmount = finance.filter { it.income }.sumOf { it.amount },
            feedExpense = finance.filter { !it.income && it.parsedCategory == ExpenseCategory.FEED }.sumOf { it.amount },
            medicineExpense = finance.filter { !it.income && it.parsedCategory == ExpenseCategory.MEDICINE }.sumOf { it.amount },
            salaryExpense = finance.filter { !it.income && it.parsedCategory == ExpenseCategory.SALARY }.sumOf { it.amount },
            poultryPurchaseExpense = finance.filter { !it.income && it.parsedCategory == ExpenseCategory.POULTRY_PURCHASE }.sumOf { it.amount },
            otherExpense = finance.filter { !it.income && it.parsedCategory == ExpenseCategory.OTHER }.sumOf { it.amount }
        )
    }

    private data class CoreDataBundle(
        val poultry: FirestoreCollectionSnapshot<PoultryEvent>,
        val eggs: FirestoreCollectionSnapshot<EggRecord>,
        val stocks: FirestoreCollectionSnapshot<FeedStock>,
        val feedLogs: FirestoreCollectionSnapshot<FeedLog>,
        val meds: FirestoreCollectionSnapshot<MedicineVaccine>
    )

    private data class FinanceAlertBundle(
        val sales: FirestoreCollectionSnapshot<SaleRecord>,
        val finance: FirestoreCollectionSnapshot<FinanceRecord>,
        val notifs: FirestoreCollectionSnapshot<FarmNotification>,
        val prefs: AppPreferences,
        val isOnline: Boolean
    )
}
