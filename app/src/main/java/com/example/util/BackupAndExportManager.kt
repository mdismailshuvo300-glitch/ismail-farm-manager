package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.example.data.local.BirdType
import com.example.data.local.EggRecordEntity
import com.example.data.local.ExpenseCategory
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
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

data class ReportSummaryData(
    val periodTitle: String,
    val chickenEggs: Int,
    val duckEggs: Int,
    val goodEggs: Int,
    val damagedEggs: Int,
    val totalSalesAmount: Double,
    val totalCashCollected: Double,
    val totalDueAmount: Double,
    val extraIncomeAmount: Double,
    val feedExpense: Double,
    val medicineExpense: Double,
    val salaryExpense: Double,
    val poultryPurchaseExpense: Double,
    val otherExpense: Double
) {
    val totalIncome: Double get() = totalCashCollected + extraIncomeAmount
    val totalExpenses: Double get() = feedExpense + medicineExpense + salaryExpense + poultryPurchaseExpense + otherExpense
    val netProfitOrLoss: Double get() = totalIncome - totalExpenses
}

object BackupAndExportManager {

    suspend fun buildUserBackupJson(userId: Long, farmName: String, db: IsmailFarmDatabase): String {
        val root = JSONObject()
        root.put("app", "Ismail Farm Manager")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("farmName", farmName)

        val poultryArr = JSONArray()
        db.poultryDao().getEventsOnce(userId).forEach { e ->
            poultryArr.put(JSONObject().apply {
                put("birdType", e.birdType.name)
                put("eventType", e.eventType.name)
                put("quantity", e.quantity)
                put("unitCost", e.unitCost)
                put("totalAmount", e.totalAmount)
                put("breedOrBatch", e.breedOrBatch)
                put("notes", e.notes)
                put("timestamp", e.timestamp)
            })
        }
        root.put("poultryEvents", poultryArr)

        val eggArr = JSONArray()
        db.eggDao().getEggRecordsOnce(userId).forEach { e ->
            eggArr.put(JSONObject().apply {
                put("birdType", e.birdType.name)
                put("goodCount", e.goodCount)
                put("damagedCount", e.damagedCount)
                put("notes", e.notes)
                put("timestamp", e.timestamp)
            })
        }
        root.put("eggRecords", eggArr)

        val stockArr = JSONArray()
        db.feedDao().getStocksOnce(userId).forEach { s ->
            stockArr.put(JSONObject().apply {
                put("feedName", s.feedName)
                put("remainingKg", s.remainingKg)
                put("lastPricePerKg", s.lastPricePerKg)
                put("updatedAt", s.updatedAt)
            })
        }
        root.put("feedStocks", stockArr)

        val feedLogArr = JSONArray()
        db.feedDao().getFeedLogsOnce(userId).forEach { l ->
            feedLogArr.put(JSONObject().apply {
                put("feedName", l.feedName)
                put("actionType", l.actionType.name)
                put("quantityKg", l.quantityKg)
                put("unitPrice", l.unitPrice)
                put("totalCost", l.totalCost)
                put("birdType", l.birdType.name)
                put("supplierOrNotes", l.supplierOrNotes)
                put("timestamp", l.timestamp)
            })
        }
        root.put("feedLogs", feedLogArr)

        val medArr = JSONArray()
        db.medicineDao().getRecordsOnce(userId).forEach { m ->
            medArr.put(JSONObject().apply {
                put("recordType", m.recordType.name)
                put("name", m.name)
                put("targetBirdType", m.targetBirdType.name)
                put("cost", m.cost)
                if (m.scheduledDate != null) put("scheduledDate", m.scheduledDate)
                put("isCompleted", m.isCompleted)
                put("dosageOrNotes", m.dosageOrNotes)
                put("timestamp", m.timestamp)
            })
        }
        root.put("medicineVaccines", medArr)

        val saleArr = JSONArray()
        db.salesDao().getSalesOnce(userId).forEach { s ->
            saleArr.put(JSONObject().apply {
                put("itemType", s.itemType.name)
                put("customerName", s.customerName)
                put("customerPhone", s.customerPhone)
                put("quantity", s.quantity)
                put("unitPrice", s.unitPrice)
                put("totalAmount", s.totalAmount)
                put("paidAmount", s.paidAmount)
                put("dueAmount", s.dueAmount)
                put("notes", s.notes)
                put("timestamp", s.timestamp)
            })
        }
        root.put("salesRecords", saleArr)

        val financeArr = JSONArray()
        db.financeDao().getFinanceOnce(userId).forEach { f ->
            financeArr.put(JSONObject().apply {
                put("isIncome", f.isIncome)
                put("category", f.category.name)
                put("title", f.title)
                put("amount", f.amount)
                put("notes", f.notes)
                put("timestamp", f.timestamp)
            })
        }
        root.put("financeRecords", financeArr)

        return root.toString(2)
    }

    suspend fun restoreUserBackupJson(userId: Long, jsonText: String, db: IsmailFarmDatabase): Result<Int> {
        return try {
            val root = JSONObject(jsonText)
            if (root.optString("app") != "Ismail Farm Manager") {
                return Result.failure(IllegalArgumentException("Invalid backup file format"))
            }
            var count = 0
            db.withTransaction {
                db.poultryDao().deleteAllForUser(userId)
                db.eggDao().deleteAllForUser(userId)
                db.feedDao().deleteAllLogsForUser(userId)
                db.feedDao().deleteAllStocksForUser(userId)
                db.medicineDao().deleteAllForUser(userId)
                db.salesDao().deleteAllForUser(userId)
                db.financeDao().deleteAllForUser(userId)

                val pArr = root.optJSONArray("poultryEvents") ?: JSONArray()
                for (i in 0 until pArr.length()) {
                    val o = pArr.getJSONObject(i)
                    db.poultryDao().insertEvent(
                        PoultryEventEntity(
                            ownerUserId = userId,
                            birdType = BirdType.entries.firstOrNull { it.name == o.optString("birdType") } ?: BirdType.CHICKEN,
                            eventType = PoultryEventType.entries.firstOrNull { it.name == o.optString("eventType") } ?: PoultryEventType.PURCHASE,
                            quantity = o.optInt("quantity", 0),
                            unitCost = o.optDouble("unitCost", 0.0),
                            totalAmount = o.optDouble("totalAmount", 0.0),
                            breedOrBatch = o.optString("breedOrBatch", ""),
                            notes = o.optString("notes", ""),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                    count++
                }

                val eArr = root.optJSONArray("eggRecords") ?: JSONArray()
                for (i in 0 until eArr.length()) {
                    val o = eArr.getJSONObject(i)
                    db.eggDao().insertEggRecord(
                        EggRecordEntity(
                            ownerUserId = userId,
                            birdType = BirdType.entries.firstOrNull { it.name == o.optString("birdType") } ?: BirdType.CHICKEN,
                            goodCount = o.optInt("goodCount", 0),
                            damagedCount = o.optInt("damagedCount", 0),
                            notes = o.optString("notes", ""),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                    count++
                }

                val stockMap = mutableMapOf<String, Long>()
                val sArr = root.optJSONArray("feedStocks") ?: JSONArray()
                for (i in 0 until sArr.length()) {
                    val o = sArr.getJSONObject(i)
                    val feedName = o.optString("feedName", "Feed")
                    val id = db.feedDao().upsertStock(
                        FeedStockEntity(
                            ownerUserId = userId,
                            feedName = feedName,
                            remainingKg = o.optDouble("remainingKg", 0.0),
                            lastPricePerKg = o.optDouble("lastPricePerKg", 0.0),
                            updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                    stockMap[feedName] = id
                    count++
                }

                val lArr = root.optJSONArray("feedLogs") ?: JSONArray()
                for (i in 0 until lArr.length()) {
                    val o = lArr.getJSONObject(i)
                    val feedName = o.optString("feedName", "Feed")
                    db.feedDao().insertFeedLog(
                        FeedLogEntity(
                            ownerUserId = userId,
                            feedStockId = stockMap[feedName] ?: 0L,
                            feedName = feedName,
                            actionType = FeedActionType.entries.firstOrNull { it.name == o.optString("actionType") } ?: FeedActionType.PURCHASE,
                            quantityKg = o.optDouble("quantityKg", 0.0),
                            unitPrice = o.optDouble("unitPrice", 0.0),
                            totalCost = o.optDouble("totalCost", 0.0),
                            birdType = BirdType.entries.firstOrNull { it.name == o.optString("birdType") } ?: BirdType.CHICKEN,
                            supplierOrNotes = o.optString("supplierOrNotes", ""),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                    count++
                }

                val mArr = root.optJSONArray("medicineVaccines") ?: JSONArray()
                for (i in 0 until mArr.length()) {
                    val o = mArr.getJSONObject(i)
                    db.medicineDao().insertRecord(
                        MedicineVaccineEntity(
                            ownerUserId = userId,
                            recordType = MedicineRecordType.entries.firstOrNull { it.name == o.optString("recordType") } ?: MedicineRecordType.PURCHASE,
                            name = o.optString("name", ""),
                            targetBirdType = BirdType.entries.firstOrNull { it.name == o.optString("targetBirdType") } ?: BirdType.CHICKEN,
                            cost = o.optDouble("cost", 0.0),
                            scheduledDate = if (o.has("scheduledDate")) o.optLong("scheduledDate") else null,
                            isCompleted = o.optBoolean("isCompleted", false),
                            dosageOrNotes = o.optString("dosageOrNotes", ""),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                    count++
                }

                val saleArr = root.optJSONArray("salesRecords") ?: JSONArray()
                for (i in 0 until saleArr.length()) {
                    val o = saleArr.getJSONObject(i)
                    db.salesDao().insertSale(
                        SaleRecordEntity(
                            ownerUserId = userId,
                            itemType = SaleItemType.entries.firstOrNull { it.name == o.optString("itemType") } ?: SaleItemType.CHICKEN_EGG,
                            customerName = o.optString("customerName", ""),
                            customerPhone = o.optString("customerPhone", ""),
                            quantity = o.optInt("quantity", 0),
                            unitPrice = o.optDouble("unitPrice", 0.0),
                            totalAmount = o.optDouble("totalAmount", 0.0),
                            paidAmount = o.optDouble("paidAmount", 0.0),
                            dueAmount = o.optDouble("dueAmount", 0.0),
                            notes = o.optString("notes", ""),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                    count++
                }

                val fArr = root.optJSONArray("financeRecords") ?: JSONArray()
                for (i in 0 until fArr.length()) {
                    val o = fArr.getJSONObject(i)
                    db.financeDao().insertFinance(
                        FinanceRecordEntity(
                            ownerUserId = userId,
                            isIncome = o.optBoolean("isIncome", false),
                            category = ExpenseCategory.entries.firstOrNull { it.name == o.optString("category") } ?: ExpenseCategory.OTHER,
                            title = o.optString("title", ""),
                            amount = o.optDouble("amount", 0.0),
                            notes = o.optString("notes", ""),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                    count++
                }
            }
            Result.success(count)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun generateCsvReportString(
        farmName: String,
        farmerName: String,
        summary: ReportSummaryData,
        sales: List<SaleRecordEntity>,
        finance: List<FinanceRecordEntity>,
        eggs: List<EggRecordEntity>
    ): String {
        val sb = StringBuilder()
        // UTF-8 BOM for Microsoft Excel compatibility with ৳ and Bengali
        sb.append('\uFEFF')
        sb.appendLine("Ismail Farm Manager - Report")
        sb.appendLine("Farm,${csvSafe(farmName)}")
        sb.appendLine("Farmer,${csvSafe(farmerName)}")
        sb.appendLine("Period,${csvSafe(summary.periodTitle)}")
        sb.appendLine("Generated,${csvSafe(Formatters.formatDateTime(System.currentTimeMillis()))}")
        sb.appendLine()
        sb.appendLine("SUMMARY,VALUE")
        sb.appendLine("Chicken Eggs,${summary.chickenEggs}")
        sb.appendLine("Duck Eggs,${summary.duckEggs}")
        sb.appendLine("Good Eggs,${summary.goodEggs}")
        sb.appendLine("Damaged Eggs,${summary.damagedEggs}")
        sb.appendLine("Total Sales (BDT),${summary.totalSalesAmount}")
        sb.appendLine("Cash Collected (BDT),${summary.totalCashCollected}")
        sb.appendLine("Customer Due (BDT),${summary.totalDueAmount}")
        sb.appendLine("Total Income (BDT),${summary.totalIncome}")
        sb.appendLine("Feed Expense (BDT),${summary.feedExpense}")
        sb.appendLine("Medicine Expense (BDT),${summary.medicineExpense}")
        sb.appendLine("Salary Expense (BDT),${summary.salaryExpense}")
        sb.appendLine("Poultry Purchase (BDT),${summary.poultryPurchaseExpense}")
        sb.appendLine("Other Expense (BDT),${summary.otherExpense}")
        sb.appendLine("Total Expenses (BDT),${summary.totalExpenses}")
        sb.appendLine("Net Profit or Loss (BDT),${summary.netProfitOrLoss}")
        sb.appendLine()
        sb.appendLine("SALES RECORDS")
        sb.appendLine("Date,Item,Customer,Phone,Qty,Unit Price,Total,Paid,Due")
        sales.forEach { s ->
            sb.appendLine(
                "${csvSafe(Formatters.formatDate(s.timestamp))},${s.itemType.name},${csvSafe(s.customerName)},${csvSafe(s.customerPhone)},${s.quantity},${s.unitPrice},${s.totalAmount},${s.paidAmount},${s.dueAmount}"
            )
        }
        sb.appendLine()
        sb.appendLine("FINANCE RECORDS")
        sb.appendLine("Date,Type,Category,Title,Amount")
        finance.forEach { f ->
            sb.appendLine(
                "${csvSafe(Formatters.formatDate(f.timestamp))},${if (f.isIncome) "INCOME" else "EXPENSE"},${f.category.name},${csvSafe(f.title)},${f.amount}"
            )
        }
        sb.appendLine()
        sb.appendLine("EGG PRODUCTION")
        sb.appendLine("Date,Bird Type,Good,Damaged,Total")
        eggs.forEach { e ->
            sb.appendLine("${csvSafe(Formatters.formatDate(e.timestamp))},${e.birdType.name},${e.goodCount},${e.damagedCount},${e.totalCount}")
        }
        return sb.toString()
    }

    private fun csvSafe(input: String): String {
        val escaped = input.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun writePdfReportToStream(
        outStream: java.io.OutputStream,
        farmName: String,
        farmerName: String,
        summary: ReportSummaryData,
        sales: List<SaleRecordEntity>,
        finance: List<FinanceRecordEntity>
    ) {
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas: Canvas = page.canvas

        val headerBg = Paint().apply { color = Color.parseColor("#1B4332") }
        val goldLine = Paint().apply { color = Color.parseColor("#C9971A"); strokeWidth = 3f }
        val titlePaint = Paint().apply { color = Color.WHITE; textSize = 18f; isFakeBoldText = true }
        val subHeaderPaint = Paint().apply { color = Color.parseColor("#D8F3DC"); textSize = 11f }
        val sectionPaint = Paint().apply { color = Color.parseColor("#1B4332"); textSize = 13f; isFakeBoldText = true }
        val bodyPaint = Paint().apply { color = Color.parseColor("#111C16"); textSize = 11f }
        val mutedPaint = Paint().apply { color = Color.parseColor("#55665C"); textSize = 10f }

        // Top Banner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 86f, headerBg)
        canvas.drawLine(0f, 86f, pageWidth.toFloat(), 86f, goldLine)
        canvas.drawText("Ismail Farm Manager - Financial & Farm Report", 28f, 34f, titlePaint)
        canvas.drawText("$farmName  |  $farmerName  |  ${summary.periodTitle}", 28f, 56f, subHeaderPaint)
        canvas.drawText("Generated: ${Formatters.formatDateTime(System.currentTimeMillis())}", 28f, 72f, subHeaderPaint)

        var y = 116f
        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - 40f) {
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = 48f
            }
        }

        canvas.drawText("1. Profit & Loss Summary", 28f, y, sectionPaint)
        y += 20f
        val summaryLines = listOf(
            "Total Sales Value" to Formatters.formatTaka(summary.totalSalesAmount),
            "Cash Collected from Sales" to Formatters.formatTaka(summary.totalCashCollected),
            "Outstanding Customer Due" to Formatters.formatTaka(summary.totalDueAmount),
            "Other Farm Income" to Formatters.formatTaka(summary.extraIncomeAmount),
            "Total Income" to Formatters.formatTaka(summary.totalIncome),
            "Total Expenses" to Formatters.formatTaka(summary.totalExpenses),
            "Net Profit / Loss" to Formatters.formatTaka(summary.netProfitOrLoss)
        )
        summaryLines.forEach { (label, valStr) ->
            ensureSpace(18f)
            canvas.drawText(label, 34f, y, bodyPaint)
            canvas.drawText(valStr, 360f, y, bodyPaint)
            y += 17f
        }

        y += 12f
        ensureSpace(40f)
        canvas.drawText("2. Egg Production & Expense Breakdown", 28f, y, sectionPaint)
        y += 20f
        val breakdownLines = listOf(
            "Chicken Eggs" to "${summary.chickenEggs}",
            "Duck Eggs" to "${summary.duckEggs}",
            "Good / Damaged Eggs" to "${summary.goodEggs} / ${summary.damagedEggs}",
            "Feed Expenses" to Formatters.formatTaka(summary.feedExpense),
            "Medicine & Vaccine Expenses" to Formatters.formatTaka(summary.medicineExpense),
            "Worker Salary" to Formatters.formatTaka(summary.salaryExpense),
            "Poultry Purchases" to Formatters.formatTaka(summary.poultryPurchaseExpense),
            "Other Expenses" to Formatters.formatTaka(summary.otherExpense)
        )
        breakdownLines.forEach { (label, valStr) ->
            ensureSpace(18f)
            canvas.drawText(label, 34f, y, bodyPaint)
            canvas.drawText(valStr, 360f, y, bodyPaint)
            y += 17f
        }

        if (sales.isNotEmpty()) {
            y += 14f
            ensureSpace(36f)
            canvas.drawText("3. Recent Sales (${sales.size})", 28f, y, sectionPaint)
            y += 18f
            sales.take(30).forEach { s ->
                ensureSpace(16f)
                val line = "${Formatters.formatShortDate(s.timestamp)} | ${s.itemType.name} x${s.quantity} | ${s.customerName} | Total ${Formatters.formatTaka(s.totalAmount)} (Due ${Formatters.formatTaka(s.dueAmount)})"
                canvas.drawText(line.take(86), 34f, y, mutedPaint)
                y += 15f
            }
        }

        if (finance.isNotEmpty()) {
            y += 14f
            ensureSpace(36f)
            canvas.drawText("4. Recent Accounts (${finance.size})", 28f, y, sectionPaint)
            y += 18f
            finance.take(30).forEach { f ->
                ensureSpace(16f)
                val prefix = if (f.isIncome) "+" else "-"
                val line = "${Formatters.formatShortDate(f.timestamp)} | ${f.category.name} | ${f.title} | $prefix${Formatters.formatTaka(f.amount)}"
                canvas.drawText(line.take(86), 34f, y, mutedPaint)
                y += 15f
            }
        }

        pdf.finishPage(page)
        pdf.writeTo(outStream)
        pdf.close()
    }

    fun exportTempFileAndShare(
        context: Context,
        fileName: String,
        mimeType: String,
        writer: (FileOutputStream) -> Unit
    ) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { writer(it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, fileName))
    }
}
