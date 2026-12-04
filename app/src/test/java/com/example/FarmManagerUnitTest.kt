package com.example

import com.example.data.model.ADMIN_EMAIL
import com.example.data.model.BirdType
import com.example.data.model.EggRecord
import com.example.data.model.ExpenseCategory
import com.example.data.model.FeedActionType
import com.example.data.model.FeedLog
import com.example.data.model.FeedStock
import com.example.data.model.FinanceRecord
import com.example.data.model.MedicineRecordType
import com.example.data.model.MedicineVaccine
import com.example.data.model.PoultryEvent
import com.example.data.model.PoultryEventType
import com.example.data.model.SaleItemType
import com.example.data.model.SaleRecord
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.util.BackupAndExportManager
import com.example.util.ReportSummaryData
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FarmManagerUnitTest {

    @Test
    fun soleAdminEmail_andRoleParsing_areStrict() {
        assertEquals("mdisnailshuvo80@gmail.com", ADMIN_EMAIL)
        assertEquals(UserRole.FARMER, UserRole.fromRaw(null))
        assertEquals(UserRole.FARMER, UserRole.fromRaw("SUPERUSER"))
        assertEquals(UserRole.ADMIN, UserRole.fromRaw("ADMIN"))

        val farmerProfile = UserProfile(id = "u1", userId = "u1", fullName = "Karim", email = "karim@gmail.com")
        assertEquals(UserRole.FARMER, farmerProfile.parsedRole)
        assertTrue(farmerProfile.active)
    }

    @Test
    fun enumParsing_fallsBackSafelyForCorruptOrFutureStrings() {
        assertEquals(BirdType.CHICKEN, BirdType.fromRaw("UNKNOWN_BIRD"))
        assertEquals(BirdType.DUCK, BirdType.fromRaw("DUCK"))
        assertEquals(PoultryEventType.PURCHASE, PoultryEventType.fromRaw("OLD_VALUE"))
        assertEquals(FeedActionType.PURCHASE, FeedActionType.fromRaw(null))
        assertEquals(MedicineRecordType.PURCHASE, MedicineRecordType.fromRaw("X"))
        assertEquals(SaleItemType.CHICKEN_EGG, SaleItemType.fromRaw("Z"))
        assertEquals(ExpenseCategory.OTHER, ExpenseCategory.fromRaw("MISC"))
    }

    @Test
    fun eggRecord_andReportSummary_computeCorrectTotals() {
        val egg = EggRecord(goodCount = 115, damagedCount = 5)
        assertEquals(120, egg.totalCount)

        val summary = ReportSummaryData(
            periodTitle = "Monthly",
            chickenEggs = 120,
            duckEggs = 40,
            goodEggs = 155,
            damagedEggs = 5,
            totalSalesAmount = 10_000.0,
            totalCashCollected = 7_000.0,
            totalDueAmount = 3_000.0,
            extraIncomeAmount = 1_500.0,
            feedExpense = 3_000.0,
            medicineExpense = 500.0,
            salaryExpense = 2_000.0,
            poultryPurchaseExpense = 1_000.0,
            otherExpense = 500.0
        )
        assertEquals(8_500.0, summary.totalIncome, 0.01)
        assertEquals(7_000.0, summary.totalExpenses, 0.01)
        assertEquals(1_500.0, summary.netProfitOrLoss, 0.01)
    }

    @Test
    fun backupExportJson_andCsvReport_serializeAllCollections() {
        val now = 1_760_000_000_000L
        val poultry = listOf(
            PoultryEvent(
                id = "p1",
                userId = "u1",
                birdType = BirdType.CHICKEN.name,
                eventType = PoultryEventType.PURCHASE.name,
                quantity = 200,
                unitCost = 100.0,
                totalAmount = 20_000.0,
                breedOrBatch = "Sonali",
                eventTimestampMs = now
            )
        )
        val eggs = listOf(
            EggRecord(id = "e1", userId = "u1", birdType = BirdType.DUCK.name, goodCount = 40, damagedCount = 2, eventTimestampMs = now)
        )
        val stocks = listOf(
            FeedStock(id = "s1", userId = "u1", feedName = "Layer Mash", remainingKg = 38.0, lastPricePerKg = 60.0, eventTimestampMs = now)
        )
        val feedLogs = listOf(
            FeedLog(id = "l1", userId = "u1", feedStockId = "s1", feedName = "Layer Mash", actionType = FeedActionType.USAGE.name, quantityKg = 12.0, eventTimestampMs = now)
        )
        val meds = listOf(
            MedicineVaccine(id = "m1", userId = "u1", recordType = MedicineRecordType.VACCINATION.name, name = "RDV", completed = true, eventTimestampMs = now)
        )
        val sales = listOf(
            SaleRecord(id = "sl1", userId = "u1", itemType = SaleItemType.CHICKEN.name, customerName = "Rahim", quantity = 40, unitPrice = 250.0, totalAmount = 10_000.0, paidAmount = 7_000.0, dueAmount = 3_000.0, eventTimestampMs = now)
        )
        val finance = listOf(
            FinanceRecord(id = "f1", userId = "u1", income = false, category = ExpenseCategory.SALARY.name, title = "Worker", amount = 2_000.0, eventTimestampMs = now)
        )

        val json = BackupAndExportManager.buildUserBackupJson(
            farmName = "Green Gold Farm",
            poultryEvents = poultry,
            eggRecords = eggs,
            feedStocks = stocks,
            feedLogs = feedLogs,
            medicineVaccines = meds,
            sales = sales,
            finance = finance
        )

        val parsed = JSONObject(json)
        assertEquals("Israt Farm Manager", parsed.getString("app"))
        assertEquals("Green Gold Farm", parsed.getString("farmName"))
        assertEquals(1, parsed.getJSONArray("poultryEvents").length())
        assertEquals(1, parsed.getJSONArray("eggRecords").length())
        assertEquals(1, parsed.getJSONArray("feedStocks").length())
        assertEquals(1, parsed.getJSONArray("feedLogs").length())
        assertEquals(1, parsed.getJSONArray("medicineVaccines").length())
        assertEquals(1, parsed.getJSONArray("salesRecords").length())
        assertEquals(1, parsed.getJSONArray("financeRecords").length())

        val summary = ReportSummaryData("Daily", 0, 42, 40, 2, 10_000.0, 7_000.0, 3_000.0, 0.0, 0.0, 0.0, 2_000.0, 0.0, 0.0)
        val csv = BackupAndExportManager.generateCsvReportString("Green Gold Farm", "Ismail", summary, sales, finance, eggs)
        assertTrue(csv.contains("Green Gold Farm"))
        assertTrue(csv.contains("Rahim"))
        assertTrue(csv.contains("Worker"))
    }
}
