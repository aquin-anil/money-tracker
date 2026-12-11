package com.example.domain

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.data.local.BudgetEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.RecurringTransactionEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.WalletEntity
import com.example.data.model.CurrencyOption
import com.example.data.model.PaymentMethod
import com.example.data.model.RecurringFrequency
import com.example.data.model.TransactionType
import com.example.data.model.WalletType
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.OutputStream

@JsonClass(generateAdapter = true)
data class PennyTrackBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val appName: String = "PennyTrack",
    val wallets: List<WalletBackupDto>,
    val categories: List<CategoryBackupDto>,
    val transactions: List<TransactionBackupDto>,
    val budgets: List<BudgetBackupDto>,
    val savingsGoals: List<SavingsGoalBackupDto> = emptyList(),
    val recurringTransactions: List<RecurringBackupDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class WalletBackupDto(
    val id: Long,
    val name: String,
    val type: String,
    val balance: Double,
    val colorHex: Long,
    val iconKey: String,
    val isDefault: Boolean,
    val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class CategoryBackupDto(
    val id: Long,
    val name: String,
    val type: String,
    val iconKey: String,
    val colorHex: Long,
    val isDefault: Boolean
)

@JsonClass(generateAdapter = true)
data class TransactionBackupDto(
    val id: Long,
    val amount: Double,
    val type: String,
    val categoryId: Long,
    val categoryName: String,
    val walletId: Long,
    val paymentMethod: String,
    val description: String,
    val notes: String,
    val timestamp: Long,
    val recurringId: Long?,
    val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class BudgetBackupDto(
    val id: Long,
    val categoryId: Long?,
    val categoryName: String,
    val limitAmount: Double,
    val month: Int,
    val year: Int,
    val alertThresholdPercent: Int
)

@JsonClass(generateAdapter = true)
data class SavingsGoalBackupDto(
    val id: Long,
    val name: String,
    val targetAmount: Double,
    val currentAmount: Double,
    val targetDateMillis: Long,
    val iconKey: String,
    val colorHex: Long,
    val isCompleted: Boolean,
    val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class RecurringBackupDto(
    val id: Long,
    val title: String,
    val amount: Double,
    val type: String,
    val categoryId: Long,
    val categoryName: String,
    val walletId: Long,
    val paymentMethod: String,
    val frequency: String,
    val nextDueDateMillis: Long,
    val notes: String,
    val isActive: Boolean,
    val lastExecutedMillis: Long?
)

object ExportManager {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val backupAdapter = moshi.adapter(PennyTrackBackupPayload::class.java).indent("  ")

    fun serializeBackup(
        wallets: List<WalletEntity>,
        categories: List<CategoryEntity>,
        transactions: List<TransactionEntity>,
        budgets: List<BudgetEntity>,
        goals: List<SavingsGoalEntity>,
        recurring: List<RecurringTransactionEntity>
    ): String {
        val payload = PennyTrackBackupPayload(
            wallets = wallets.map {
                WalletBackupDto(it.id, it.name, it.type.name, it.balance, it.colorHex, it.iconKey, it.isDefault, it.createdAt)
            },
            categories = categories.map {
                CategoryBackupDto(it.id, it.name, it.type.name, it.iconKey, it.colorHex, it.isDefault)
            },
            transactions = transactions.map {
                TransactionBackupDto(
                    it.id, it.amount, it.type.name, it.categoryId, it.categoryName,
                    it.walletId, it.paymentMethod.name, it.description, it.notes,
                    it.timestamp, it.recurringId, it.createdAt
                )
            },
            budgets = budgets.map {
                BudgetBackupDto(it.id, it.categoryId, it.categoryName, it.limitAmount, it.month, it.year, it.alertThresholdPercent)
            },
            savingsGoals = goals.map {
                SavingsGoalBackupDto(it.id, it.name, it.targetAmount, it.currentAmount, it.targetDateMillis, it.iconKey, it.colorHex, it.isCompleted, it.createdAt)
            },
            recurringTransactions = recurring.map {
                RecurringBackupDto(
                    it.id, it.title, it.amount, it.type.name, it.categoryId, it.categoryName,
                    it.walletId, it.paymentMethod.name, it.frequency.name, it.nextDueDateMillis,
                    it.notes, it.isActive, it.lastExecutedMillis
                )
            }
        )
        return backupAdapter.toJson(payload)
    }

    fun parseBackup(json: String): Result<PennyTrackBackupPayload> = runCatching {
        val parsed = backupAdapter.fromJson(json)
            ?: throw IllegalArgumentException("Invalid PennyTrack backup file")
        require(parsed.schemaVersion >= 1) { "Unsupported backup schema version" }
        parsed
    }

    fun PennyTrackBackupPayload.toEntities(): RestoredBundle {
        return RestoredBundle(
            wallets = wallets.map {
                WalletEntity(
                    id = it.id,
                    name = it.name,
                    type = runCatching { WalletType.valueOf(it.type) }.getOrDefault(WalletType.CUSTOM),
                    balance = it.balance,
                    colorHex = it.colorHex,
                    iconKey = it.iconKey,
                    isDefault = it.isDefault,
                    createdAt = it.createdAt
                )
            },
            categories = categories.map {
                CategoryEntity(
                    id = it.id,
                    name = it.name,
                    type = runCatching { TransactionType.valueOf(it.type) }.getOrDefault(TransactionType.EXPENSE),
                    iconKey = it.iconKey,
                    colorHex = it.colorHex,
                    isDefault = it.isDefault
                )
            },
            transactions = transactions.map {
                TransactionEntity(
                    id = it.id,
                    amount = it.amount,
                    type = runCatching { TransactionType.valueOf(it.type) }.getOrDefault(TransactionType.EXPENSE),
                    categoryId = it.categoryId,
                    categoryName = it.categoryName,
                    walletId = it.walletId,
                    paymentMethod = runCatching { PaymentMethod.valueOf(it.paymentMethod) }.getOrDefault(PaymentMethod.UPI),
                    description = it.description,
                    notes = it.notes,
                    timestamp = it.timestamp,
                    recurringId = it.recurringId,
                    createdAt = it.createdAt
                )
            },
            budgets = budgets.map {
                BudgetEntity(
                    id = it.id,
                    categoryId = it.categoryId,
                    categoryName = it.categoryName,
                    limitAmount = it.limitAmount,
                    month = it.month,
                    year = it.year,
                    alertThresholdPercent = it.alertThresholdPercent
                )
            },
            goals = savingsGoals.map {
                SavingsGoalEntity(
                    id = it.id,
                    name = it.name,
                    targetAmount = it.targetAmount,
                    currentAmount = it.currentAmount,
                    targetDateMillis = it.targetDateMillis,
                    iconKey = it.iconKey,
                    colorHex = it.colorHex,
                    isCompleted = it.isCompleted,
                    createdAt = it.createdAt
                )
            },
            recurring = recurringTransactions.map {
                RecurringTransactionEntity(
                    id = it.id,
                    title = it.title,
                    amount = it.amount,
                    type = runCatching { TransactionType.valueOf(it.type) }.getOrDefault(TransactionType.EXPENSE),
                    categoryId = it.categoryId,
                    categoryName = it.categoryName,
                    walletId = it.walletId,
                    paymentMethod = runCatching { PaymentMethod.valueOf(it.paymentMethod) }.getOrDefault(PaymentMethod.UPI),
                    frequency = runCatching { RecurringFrequency.valueOf(it.frequency) }.getOrDefault(RecurringFrequency.MONTHLY),
                    nextDueDateMillis = it.nextDueDateMillis,
                    notes = it.notes,
                    isActive = it.isActive,
                    lastExecutedMillis = it.lastExecutedMillis
                )
            }
        )
    }

    data class RestoredBundle(
        val wallets: List<WalletEntity>,
        val categories: List<CategoryEntity>,
        val transactions: List<TransactionEntity>,
        val budgets: List<BudgetEntity>,
        val goals: List<SavingsGoalEntity>,
        val recurring: List<RecurringTransactionEntity>
    )

    fun generateCsvReport(
        transactions: List<TransactionEntity>,
        wallets: List<WalletEntity>,
        currency: CurrencyOption,
        reportTitle: String = "PennyTrack Financial Report"
    ): String {
        val walletNames = wallets.associate { it.id to it.name }
        val sb = StringBuilder()
        sb.appendLine("# $reportTitle")
        sb.appendLine("# Generated: ${CurrencyFormatter.formatDate(System.currentTimeMillis(), "dd MMM yyyy HH:mm")}")
        sb.appendLine("# Currency: ${currency.code}")
        sb.appendLine("Date,Type,Category,Description,Amount (${currency.code}),Wallet,Payment Method,Notes")
        for (tx in transactions) {
            val date = CurrencyFormatter.formatDate(tx.timestamp, "yyyy-MM-dd")
            val walletName = walletNames[tx.walletId] ?: "Wallet"
            sb.appendLine(
                listOf(
                    csvEscape(date),
                    csvEscape(tx.type.label),
                    csvEscape(tx.categoryName),
                    csvEscape(tx.description),
                    String.format(java.util.Locale.US, "%.2f", tx.amount),
                    csvEscape(walletName),
                    csvEscape(tx.paymentMethod.label),
                    csvEscape(tx.notes)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun csvEscape(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n')
        return if (needsQuotes) "\"${value.replace("\"", "\"\"")}\"" else value
    }

    fun writePdfReport(
        outputStream: OutputStream,
        report: AnalyticsReport,
        wallets: List<WalletEntity>,
        currency: CurrencyOption
    ) {
        val document = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        var page = document.startPage(pageInfo)
        var canvas = page.canvas

        val headerBg = Paint().apply { color = Color.parseColor("#0A1128") }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#94A3B8")
            textSize = 11f
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#0A1128")
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 10.5f
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#64748B")
            textSize = 9.5f
            isAntiAlias = true
        }
        val incomePaint = Paint().apply {
            color = Color.parseColor("#048A65")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val expensePaint = Paint().apply {
            color = Color.parseColor("#E11D48")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val cardBg = Paint().apply { color = Color.parseColor("#F4F7FC") }
        val barAccent = Paint().apply { color = Color.parseColor("#05B384") }
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#D9E2F2")
            strokeWidth = 1f
        }

        // Top Navy Banner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 96f, headerBg)
        canvas.drawText("PennyTrack Financial Report", 36f, 44f, titlePaint)
        canvas.drawText(
            "${report.period.label} Summary  •  Generated ${CurrencyFormatter.formatDate(System.currentTimeMillis(), "dd MMM yyyy")}  •  Currency: ${currency.code}",
            36f, 68f, subtitlePaint
        )

        var y = 122f

        // Summary KPI Cards
        val cardW = (pageWidth - 72f - 24f) / 3f
        val kpis = listOf(
            Triple("Total Income", CurrencyFormatter.format(report.totalIncome, currency), incomePaint),
            Triple("Total Expenses", CurrencyFormatter.format(report.totalExpense, currency), expensePaint),
            Triple("Savings (${report.savingsPercentage.toInt()}%)", CurrencyFormatter.format(report.netSavings, currency), sectionPaint)
        )
        kpis.forEachIndexed { idx, (label, value, valPaint) ->
            val left = 36f + idx * (cardW + 12f)
            canvas.drawRoundRect(RectF(left, y, left + cardW, y + 58f), 10f, 10f, cardBg)
            canvas.drawText(label, left + 12f, y + 22f, mutedPaint)
            canvas.drawText(value, left + 12f, y + 44f, valPaint)
        }
        y += 82f

        canvas.drawText(
            "Average Daily Expense: ${CurrencyFormatter.format(report.averageDailyExpense, currency)}    |    Total Transactions: ${report.filteredTransactions.size}",
            36f, y, bodyPaint
        )
        y += 28f

        // Category Breakdown
        canvas.drawText("Category-Wise Spending", 36f, y, sectionPaint)
        y += 18f
        if (report.categoryBreakdown.isEmpty()) {
            canvas.drawText("No expenses recorded in this period.", 36f, y, mutedPaint)
            y += 22f
        } else {
            report.categoryBreakdown.take(8).forEach { slice ->
                canvas.drawText(slice.categoryName, 36f, y + 10f, bodyPaint)
                val barStart = 155f
                val maxBarW = 240f
                val barW = (slice.percentage / 100f).coerceIn(0.03f, 1f) * maxBarW
                canvas.drawRoundRect(RectF(barStart, y + 1f, barStart + maxBarW, y + 11f), 4f, 4f, cardBg)
                canvas.drawRoundRect(RectF(barStart, y + 1f, barStart + barW, y + 11f), 4f, 4f, barAccent)
                canvas.drawText(
                    "${CurrencyFormatter.format(slice.amount, currency)} (${slice.percentage.toInt()}%)",
                    410f, y + 10f, bodyPaint
                )
                y += 20f
            }
        }

        y += 18f
        canvas.drawLine(36f, y, pageWidth - 36f, y, dividerPaint)
        y += 22f

        // Transaction Ledger
        val walletNames = wallets.associate { it.id to it.name }
        canvas.drawText("Transactions (${report.filteredTransactions.size})", 36f, y, sectionPaint)
        y += 18f
        canvas.drawText("Date", 36f, y, mutedPaint)
        canvas.drawText("Description", 110f, y, mutedPaint)
        canvas.drawText("Category", 285f, y, mutedPaint)
        canvas.drawText("Wallet", 375f, y, mutedPaint)
        canvas.drawText("Amount", 470f, y, mutedPaint)
        y += 8f
        canvas.drawLine(36f, y, pageWidth - 36f, y, dividerPaint)
        y += 16f

        var pageNum = 1
        for (tx in report.filteredTransactions.take(120)) {
            if (y > pageHeight - 48f) {
                document.finishPage(page)
                pageNum++
                val nextInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                page = document.startPage(nextInfo)
                canvas = page.canvas
                y = 48f
            }
            val date = CurrencyFormatter.formatDate(tx.timestamp, "dd MMM yy")
            val desc = tx.description.take(26)
            val cat = tx.categoryName.take(14)
            val wal = (walletNames[tx.walletId] ?: "-").take(14)
            val amtText = CurrencyFormatter.format(
                if (tx.type == TransactionType.EXPENSE) -tx.amount else tx.amount,
                currency,
                showSign = true
            )
            canvas.drawText(date, 36f, y, bodyPaint)
            canvas.drawText(desc, 110f, y, bodyPaint)
            canvas.drawText(cat, 285f, y, mutedPaint)
            canvas.drawText(wal, 375f, y, mutedPaint)
            canvas.drawText(
                amtText,
                470f,
                y,
                if (tx.type == TransactionType.INCOME) incomePaint.apply { textSize = 10f } else expensePaint.apply { textSize = 10f }
            )
            y += 18f
        }

        document.finishPage(page)
        document.writeTo(outputStream)
        document.close()
    }

    fun readTextFromUri(context: Context, uri: Uri): Result<String> = runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: throw IllegalStateException("Unable to read selected file")
    }

    fun writeTextToUri(context: Context, uri: Uri, content: String): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(content) }
            ?: throw IllegalStateException("Unable to write to selected file")
    }
}
