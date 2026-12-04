package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.EggRecord
import com.example.data.model.FeedLog
import com.example.data.model.FeedStock
import com.example.data.model.FinanceRecord
import com.example.data.model.MedicineVaccine
import com.example.data.model.PoultryEvent
import com.example.data.model.SaleRecord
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

    fun buildUserBackupJson(
        farmName: String,
        poultryEvents: List<PoultryEvent>,
        eggRecords: List<EggRecord>,
        feedStocks: List<FeedStock>,
        feedLogs: List<FeedLog>,
        medicineVaccines: List<MedicineVaccine>,
        sales: List<SaleRecord>,
        finance: List<FinanceRecord>
    ): String {
        val root = JSONObject()
        root.put("app", "Israt Farm Manager")
        root.put("version", 2)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("farmName", farmName)

        val poultryArr = JSONArray()
        poultryEvents.forEach { e ->
            poultryArr.put(JSONObject().apply {
                put("birdType", e.birdType)
                put("eventType", e.eventType)
                put("quantity", e.quantity)
                put("unitCost", e.unitCost)
                put("totalAmount", e.totalAmount)
                put("breedOrBatch", e.breedOrBatch)
                put("notes", e.notes)
                put("timestamp", e.eventTimestampMs)
            })
        }
        root.put("poultryEvents", poultryArr)

        val eggArr = JSONArray()
        eggRecords.forEach { e ->
            eggArr.put(JSONObject().apply {
                put("birdType", e.birdType)
                put("goodCount", e.goodCount)
                put("damagedCount", e.damagedCount)
                put("notes", e.notes)
                put("timestamp", e.eventTimestampMs)
            })
        }
        root.put("eggRecords", eggArr)

        val stockArr = JSONArray()
        feedStocks.forEach { s ->
            stockArr.put(JSONObject().apply {
                put("feedName", s.feedName)
                put("remainingKg", s.remainingKg)
                put("lastPricePerKg", s.lastPricePerKg)
                put("updatedAt", s.eventTimestampMs)
            })
        }
        root.put("feedStocks", stockArr)

        val feedLogArr = JSONArray()
        feedLogs.forEach { l ->
            feedLogArr.put(JSONObject().apply {
                put("feedName", l.feedName)
                put("actionType", l.actionType)
                put("quantityKg", l.quantityKg)
                put("unitPrice", l.unitPrice)
                put("totalCost", l.totalCost)
                put("birdType", l.birdType)
                put("supplierOrNotes", l.supplierOrNotes)
                put("timestamp", l.eventTimestampMs)
            })
        }
        root.put("feedLogs", feedLogArr)

        val medArr = JSONArray()
        medicineVaccines.forEach { m ->
            medArr.put(JSONObject().apply {
                put("recordType", m.recordType)
                put("name", m.name)
                put("targetBirdType", m.targetBirdType)
                put("cost", m.cost)
                if (m.scheduledDateMs != null) put("scheduledDate", m.scheduledDateMs)
                put("completed", m.completed)
                put("dosageOrNotes", m.dosageOrNotes)
                put("timestamp", m.eventTimestampMs)
            })
        }
        root.put("medicineVaccines", medArr)

        val saleArr = JSONArray()
        sales.forEach { s ->
            saleArr.put(JSONObject().apply {
                put("itemType", s.itemType)
                put("customerName", s.customerName)
                put("customerPhone", s.customerPhone)
                put("quantity", s.quantity)
                put("unitPrice", s.unitPrice)
                put("totalAmount", s.totalAmount)
                put("paidAmount", s.paidAmount)
                put("dueAmount", s.dueAmount)
                put("notes", s.notes)
                put("timestamp", s.eventTimestampMs)
            })
        }
        root.put("salesRecords", saleArr)

        val financeArr = JSONArray()
        finance.forEach { f ->
            financeArr.put(JSONObject().apply {
                put("income", f.income)
                put("category", f.category)
                put("title", f.title)
                put("amount", f.amount)
                put("notes", f.notes)
                put("timestamp", f.eventTimestampMs)
            })
        }
        root.put("financeRecords", financeArr)

        return root.toString(2)
    }

    fun generateCsvReportString(
        farmName: String,
        farmerName: String,
        summary: ReportSummaryData,
        sales: List<SaleRecord>,
        finance: List<FinanceRecord>,
        eggs: List<EggRecord>
    ): String {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("Israt Farm Manager - Report")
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
                "${csvSafe(Formatters.formatDate(s.eventTimestampMs))},${s.itemType},${csvSafe(s.customerName)},${csvSafe(s.customerPhone)},${s.quantity},${s.unitPrice},${s.totalAmount},${s.paidAmount},${s.dueAmount}"
            )
        }
        sb.appendLine()
        sb.appendLine("FINANCE RECORDS")
        sb.appendLine("Date,Type,Category,Title,Amount")
        finance.forEach { f ->
            sb.appendLine(
                "${csvSafe(Formatters.formatDate(f.eventTimestampMs))},${if (f.income) "INCOME" else "EXPENSE"},${f.category},${csvSafe(f.title)},${f.amount}"
            )
        }
        sb.appendLine()
        sb.appendLine("EGG PRODUCTION")
        sb.appendLine("Date,Bird Type,Good,Damaged,Total")
        eggs.forEach { e ->
            sb.appendLine("${csvSafe(Formatters.formatDate(e.eventTimestampMs))},${e.birdType},${e.goodCount},${e.damagedCount},${e.totalCount}")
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
        sales: List<SaleRecord>,
        finance: List<FinanceRecord>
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

        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 86f, headerBg)
        canvas.drawLine(0f, 86f, pageWidth.toFloat(), 86f, goldLine)
        canvas.drawText("Israt Farm Manager - Financial & Farm Report", 28f, 34f, titlePaint)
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
                val line = "${Formatters.formatShortDate(s.eventTimestampMs)} | ${s.itemType} x${s.quantity} | ${s.customerName} | Total ${Formatters.formatTaka(s.totalAmount)} (Due ${Formatters.formatTaka(s.dueAmount)})"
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
                val prefix = if (f.income) "+" else "-"
                val line = "${Formatters.formatShortDate(f.eventTimestampMs)} | ${f.category} | ${f.title} | $prefix${Formatters.formatTaka(f.amount)}"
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
