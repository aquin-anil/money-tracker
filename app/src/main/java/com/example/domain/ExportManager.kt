package com.example.domain

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.data.local.BudgetEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.DebtPaymentEntity
import com.example.data.local.DebtRecordEntity
import com.example.data.local.FinancialBookEntity
import com.example.data.local.LoanEmiEntity
import com.example.data.local.LoanPaymentEntity
import com.example.data.local.NetWorthItemEntity
import com.example.data.local.NetWorthSnapshotEntity
import com.example.data.local.RecurringTransactionEntity
import com.example.data.local.SavingsChallengeEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.SpendingChallengeEntity
import com.example.data.local.SplitExpenseEntity
import com.example.data.local.SplitParticipantEntity
import com.example.data.local.SubcategoryEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionTemplateEntity
import com.example.data.local.WalletEntity
import com.example.data.model.CurrencyOption
import com.example.data.model.TransactionType
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.OutputStream
import java.util.Locale

object ExportManager {

    private const val MAX_BACKUP_BYTES = 10L * 1024L * 1024L // 10 MB
    private const val MAX_PDF_PAGES = 50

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
        recurring: List<RecurringTransactionEntity>,
        books: List<FinancialBookEntity> = emptyList(),
        subcategories: List<SubcategoryEntity> = emptyList(),
        templates: List<TransactionTemplateEntity> = emptyList(),
        splitExpenses: List<SplitExpenseEntity> = emptyList(),
        splitParticipants: List<SplitParticipantEntity> = emptyList(),
        savingsChallenges: List<SavingsChallengeEntity> = emptyList(),
        subscriptions: List<SubscriptionEntity> = emptyList(),
        debtRecords: List<DebtRecordEntity> = emptyList(),
        debtPayments: List<DebtPaymentEntity> = emptyList(),
        loanEmis: List<LoanEmiEntity> = emptyList(),
        loanPayments: List<LoanPaymentEntity> = emptyList(),
        spendingChallenges: List<SpendingChallengeEntity> = emptyList(),
        netWorthItems: List<NetWorthItemEntity> = emptyList(),
        netWorthSnapshots: List<NetWorthSnapshotEntity> = emptyList()
    ): String {
        val payload = PennyTrackBackupPayload(
            schemaVersion = 2,
            books = books.map { FinancialBookBackupDto(it.id, it.name, it.type.name, it.colorHex, it.iconKey, it.isDefault, it.createdAt) },
            wallets = wallets.map { WalletBackupDto(it.id, it.name, it.type.name, CurrencyFormatter.roundAmount(it.balance), it.colorHex, it.iconKey, it.isDefault, it.createdAt, it.bookId) },
            categories = categories.map { CategoryBackupDto(it.id, it.name, it.type.name, it.iconKey, it.colorHex, it.isDefault, it.bookId) },
            subcategories = subcategories.map { SubcategoryBackupDto(it.id, it.bookId, it.categoryId, it.name) },
            transactions = transactions.map {
                TransactionBackupDto(
                    it.id, CurrencyFormatter.roundAmount(it.amount), it.type.name, it.categoryId, it.categoryName,
                    it.walletId, it.paymentMethod.name, it.description, it.notes,
                    it.timestamp, it.recurringId, it.createdAt, it.bookId,
                    it.subcategoryName, it.tagsCsv, it.isFavorite, it.splitGroupId, it.splitPartLabel
                )
            },
            templates = templates.map {
                TemplateBackupDto(
                    it.id, it.bookId, it.title, CurrencyFormatter.roundAmount(it.amount), it.type.name,
                    it.categoryId, it.categoryName, it.subcategoryName, it.walletId, it.paymentMethod.name,
                    it.notes, it.tagsCsv, it.isFavorite, it.usageCount, it.createdAt
                )
            },
            budgets = budgets.map {
                BudgetBackupDto(
                    it.id, it.categoryId, it.categoryName, CurrencyFormatter.roundAmount(it.limitAmount),
                    it.month, it.year, it.alertThresholdPercent, it.bookId, it.rolloverEnabled, CurrencyFormatter.roundAmount(it.carriedOverAmount)
                )
            },
            savingsGoals = goals.map {
                SavingsGoalBackupDto(it.id, it.name, CurrencyFormatter.roundAmount(it.targetAmount), CurrencyFormatter.roundAmount(it.currentAmount), it.targetDateMillis, it.iconKey, it.colorHex, it.isCompleted, it.createdAt, it.bookId)
            },
            recurringTransactions = recurring.map {
                RecurringBackupDto(
                    it.id, it.title, CurrencyFormatter.roundAmount(it.amount), it.type.name, it.categoryId, it.categoryName,
                    it.walletId, it.paymentMethod.name, it.frequency.name, it.nextDueDateMillis,
                    it.notes, it.isActive, it.lastExecutedMillis, it.bookId
                )
            },
            splitExpenses = splitExpenses.map { SplitExpenseBackupDto(it.id, it.bookId, it.title, it.totalAmount, it.paidBy, it.categoryName, it.dateMillis, it.isEqualSplit, it.notes, it.isSettled, it.createdAt) },
            splitParticipants = splitParticipants.map { SplitParticipantBackupDto(it.id, it.splitExpenseId, it.personName, it.shareAmount, it.sharePercent, it.paidAmount, it.isSettled, it.settledAtMillis) },
            savingsChallenges = savingsChallenges.map { SavingsChallengeBackupDto(it.id, it.bookId, it.title, it.durationType.name, it.targetAmount, it.stepAmount, it.totalSteps, it.completedSteps, it.currentAmount, it.startDateMillis, it.endDateMillis, it.isCompleted, it.completedAtMillis) },
            subscriptions = subscriptions.map { SubscriptionBackupDto(it.id, it.bookId, it.name, it.amount, it.billingCycle.name, it.nextRenewalMillis, it.walletId, it.paymentMethod.name, it.categoryName, it.reminderDaysBefore, it.status.name, it.notes, it.cancelledAtMillis, it.createdAt) },
            debtRecords = debtRecords.map { DebtRecordBackupDto(it.id, it.bookId, it.personName, it.direction.name, it.totalAmount, it.remainingAmount, it.dueDateMillis, it.notes, it.isSettled, it.createdAt) },
            debtPayments = debtPayments.map { DebtPaymentBackupDto(it.id, it.debtId, it.amount, it.paidAtMillis, it.note) },
            loanEmis = loanEmis.map { LoanEmiBackupDto(it.id, it.bookId, it.name, it.lenderName, it.principalAmount, it.annualInterestRate, it.emiAmount, it.totalInstallments, it.remainingInstallments, it.nextDueDateMillis, it.walletId, it.notes, it.isCompleted, it.createdAt) },
            loanPayments = loanPayments.map { LoanPaymentBackupDto(it.id, it.loanId, it.amountPaid, it.principalComponent, it.interestComponent, it.paidAtMillis, it.note) },
            spendingChallenges = spendingChallenges.map { SpendingChallengeBackupDto(it.id, it.bookId, it.title, it.type.name, it.targetAmount, it.targetDays, it.startDateMillis, it.endDateMillis, it.isActive, it.isCompleted, it.bestStreakDays, it.achievedAtMillis) },
            netWorthItems = netWorthItems.map { NetWorthItemBackupDto(it.id, it.bookId, it.name, it.category.name, it.amount, it.notes, it.updatedAtMillis) },
            netWorthSnapshots = netWorthSnapshots.map { NetWorthSnapshotBackupDto(it.id, it.bookId, it.month, it.year, it.totalAssets, it.totalLiabilities, it.netWorth, it.recordedAtMillis) }
        )
        return backupAdapter.toJson(payload)
    }

    fun parseBackup(json: String): Result<PennyTrackBackupPayload> = runCatching {
        require(json.length <= MAX_BACKUP_BYTES) { "Backup file is too large to import safely" }
        val parsed = backupAdapter.fromJson(json)
            ?: throw IllegalArgumentException("Invalid PennyTrack backup file")
        require(parsed.schemaVersion >= 1) { "Unsupported backup schema version" }
        require(
            parsed.wallets.all { it.balance.isFinite() } &&
                parsed.transactions.all { it.amount.isFinite() && it.amount > 0.0 } &&
                parsed.budgets.all { it.limitAmount.isFinite() && it.limitAmount > 0.0 } &&
                parsed.savingsGoals.all {
                    it.targetAmount.isFinite() && it.targetAmount > 0.0 &&
                        it.currentAmount.isFinite() && it.currentAmount >= 0.0
                } &&
                parsed.recurringTransactions.all { it.amount.isFinite() && it.amount > 0.0 }
        ) { "Backup contains invalid or corrupted numeric amounts" }
        parsed
    }

    fun PennyTrackBackupPayload.toEntities(): RestoredBundle = mapToRestoredBundle()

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
        sb.appendLine("Date,Type,Category,Subcategory,Description,Amount (${currency.code}),Wallet,Payment Method,Tags,Notes")
        for (tx in transactions) {
            val date = CurrencyFormatter.formatDate(tx.timestamp, "yyyy-MM-dd")
            val walletName = walletNames[tx.walletId] ?: "Wallet"
            sb.appendLine(
                listOf(
                    csvEscape(date),
                    csvEscape(tx.type.label),
                    csvEscape(tx.categoryName),
                    csvEscape(tx.subcategoryName),
                    csvEscape(tx.description),
                    String.format(Locale.US, "%.2f", CurrencyFormatter.roundAmount(tx.amount)),
                    csvEscape(walletName),
                    csvEscape(tx.paymentMethod.label),
                    csvEscape(tx.tagsCsv),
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

    private fun ellipsizeToWidth(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        var low = 0
        var high = text.length
        while (low < high) {
            val mid = (low + high + 1) / 2
            if (paint.measureText(text.substring(0, mid) + ellipsis) <= maxWidth) low = mid else high = mid - 1
        }
        return if (low <= 0) ellipsis else text.substring(0, low) + ellipsis
    }

    fun writePdfReport(
        outputStream: OutputStream,
        report: AnalyticsReport,
        wallets: List<WalletEntity>,
        currency: CurrencyOption
    ) {
        val document = PdfDocument()
        try {
            val pageWidth = 595
            val pageHeight = 842
            var pageNum = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var canvas = page.canvas

            val headerBg = Paint().apply { color = Color.parseColor("#0A1128") }
            val titlePaint = Paint().apply {
                color = Color.WHITE; textSize = 22f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true
            }
            val subtitlePaint = Paint().apply { color = Color.parseColor("#94A3B8"); textSize = 11f; isAntiAlias = true }
            val sectionPaint = Paint().apply {
                color = Color.parseColor("#0A1128"); textSize = 14f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true
            }
            val bodyPaint = Paint().apply { color = Color.parseColor("#1E293B"); textSize = 10.5f; isAntiAlias = true }
            val mutedPaint = Paint().apply { color = Color.parseColor("#64748B"); textSize = 9.5f; isAntiAlias = true }
            val kpiIncomePaint = Paint().apply {
                color = Color.parseColor("#048A65"); textSize = 12f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true
            }
            val kpiExpensePaint = Paint().apply {
                color = Color.parseColor("#E11D48"); textSize = 12f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true
            }
            val ledgerIncomePaint = Paint().apply {
                color = Color.parseColor("#048A65"); textSize = 10f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true
            }
            val ledgerExpensePaint = Paint().apply {
                color = Color.parseColor("#E11D48"); textSize = 10f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true
            }
            val cardBg = Paint().apply { color = Color.parseColor("#F4F7FC") }
            val barAccent = Paint().apply { color = Color.parseColor("#05B384") }
            val dividerPaint = Paint().apply { color = Color.parseColor("#D9E2F2"); strokeWidth = 1f }

            fun drawLedgerColumnHeader(c: Canvas, startY: Float): Float {
                c.drawText("Date", 36f, startY, mutedPaint)
                c.drawText("Description", 104f, startY, mutedPaint)
                c.drawText("Category", 280f, startY, mutedPaint)
                c.drawText("Wallet", 368f, startY, mutedPaint)
                c.drawText("Amount", 464f, startY, mutedPaint)
                val lineY = startY + 8f
                c.drawLine(36f, lineY, pageWidth - 36f, lineY, dividerPaint)
                return lineY + 16f
            }

            fun drawFooter(c: Canvas, pNum: Int) {
                c.drawText("PennyTrack  •  Page $pNum", 36f, pageHeight - 20f, mutedPaint)
            }

            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 96f, headerBg)
            canvas.drawText("PennyTrack Financial Report", 36f, 44f, titlePaint)
            canvas.drawText(
                "${report.period.label} Summary  •  Generated ${CurrencyFormatter.formatDate(System.currentTimeMillis(), "dd MMM yyyy")}  •  Currency: ${currency.code}",
                36f, 68f, subtitlePaint
            )

            var y = 122f
            val cardW = (pageWidth - 72f - 24f) / 3f
            val kpis = listOf(
                Triple("Total Income", CurrencyFormatter.format(report.totalIncome, currency), kpiIncomePaint),
                Triple("Total Expenses", CurrencyFormatter.format(report.totalExpense, currency), kpiExpensePaint),
                Triple("Savings (${report.savingsPercentage.toInt()}%)", CurrencyFormatter.format(report.netSavings, currency), sectionPaint)
            )
            kpis.forEachIndexed { idx, (label, value, valPaint) ->
                val left = 36f + idx * (cardW + 12f)
                canvas.drawRoundRect(RectF(left, y, left + cardW, y + 58f), 10f, 10f, cardBg)
                canvas.drawText(ellipsizeToWidth(label, mutedPaint, cardW - 24f), left + 12f, y + 22f, mutedPaint)
                canvas.drawText(ellipsizeToWidth(value, valPaint, cardW - 24f), left + 12f, y + 44f, valPaint)
            }
            y += 82f

            canvas.drawText(
                "Average Daily Expense: ${CurrencyFormatter.format(report.averageDailyExpense, currency)}    |    Total Transactions: ${report.filteredTransactions.size}",
                36f, y, bodyPaint
            )
            y += 28f

            canvas.drawText("Category-Wise Spending", 36f, y, sectionPaint)
            y += 18f
            if (report.categoryBreakdown.isEmpty()) {
                canvas.drawText("No expenses recorded in this period.", 36f, y, mutedPaint)
                y += 22f
            } else {
                report.categoryBreakdown.take(8).forEach { slice ->
                    canvas.drawText(ellipsizeToWidth(slice.categoryName, bodyPaint, 112f), 36f, y + 10f, bodyPaint)
                    val barStart = 155f
                    val maxBarW = 240f
                    val barW = (slice.percentage / 100f).coerceIn(0.03f, 1f) * maxBarW
                    canvas.drawRoundRect(RectF(barStart, y + 1f, barStart + maxBarW, y + 11f), 4f, 4f, cardBg)
                    canvas.drawRoundRect(RectF(barStart, y + 1f, barStart + barW, y + 11f), 4f, 4f, barAccent)
                    canvas.drawText(
                        ellipsizeToWidth("${CurrencyFormatter.format(slice.amount, currency)} (${slice.percentage.toInt()}%)", bodyPaint, 148f),
                        410f, y + 10f, bodyPaint
                    )
                    y += 20f
                }
            }

            y += 18f
            canvas.drawLine(36f, y, pageWidth - 36f, y, dividerPaint)
            y += 22f

            val walletNames = wallets.associate { it.id to it.name }
            canvas.drawText("Transactions (${report.filteredTransactions.size})", 36f, y, sectionPaint)
            y += 18f
            y = drawLedgerColumnHeader(canvas, y)

            var renderedCount = 0
            for (tx in report.filteredTransactions) {
                if (y > pageHeight - 48f) {
                    drawFooter(canvas, pageNum)
                    document.finishPage(page)
                    if (pageNum >= MAX_PDF_PAGES) {
                        pageNum++
                        page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                        canvas = page.canvas
                        canvas.drawText(
                            "Report truncated after $renderedCount rows ($MAX_PDF_PAGES pages limit). Export CSV for full unfiltered ledger.",
                            36f, 60f, mutedPaint
                        )
                        break
                    }
                    pageNum++
                    page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    canvas.drawText("Transactions (cont.)", 36f, 38f, sectionPaint)
                    y = drawLedgerColumnHeader(canvas, 56f)
                }
                val date = CurrencyFormatter.formatDate(tx.timestamp, "dd MMM yy")
                val desc = ellipsizeToWidth(tx.description, bodyPaint, 168f)
                val cat = ellipsizeToWidth(tx.categoryName, mutedPaint, 80f)
                val wal = ellipsizeToWidth(walletNames[tx.walletId] ?: "-", mutedPaint, 88f)
                val amtText = ellipsizeToWidth(
                    CurrencyFormatter.format(if (tx.type == TransactionType.EXPENSE) -tx.amount else tx.amount, currency, showSign = true),
                    ledgerIncomePaint, 94f
                )
                canvas.drawText(date, 36f, y, bodyPaint)
                canvas.drawText(desc, 104f, y, bodyPaint)
                canvas.drawText(cat, 280f, y, mutedPaint)
                canvas.drawText(wal, 368f, y, mutedPaint)
                canvas.drawText(amtText, 464f, y, if (tx.type == TransactionType.INCOME) ledgerIncomePaint else ledgerExpensePaint)
                y += 18f
                renderedCount++
            }

            drawFooter(canvas, pageNum)
            document.finishPage(page)
            document.writeTo(outputStream)
        } finally {
            runCatching { document.close() }
        }
    }

    fun readTextFromUri(context: Context, uri: Uri): Result<String> = runCatching {
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
            if (afd.length > MAX_BACKUP_BYTES) throw IllegalArgumentException("Selected file exceeds 10 MB backup limit")
        }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val bytes = stream.readBytes()
            if (bytes.size > MAX_BACKUP_BYTES) throw IllegalArgumentException("Selected file exceeds 10 MB backup limit")
            bytes.toString(Charsets.UTF_8)
        } ?: throw IllegalStateException("Unable to read selected file")
    }

    fun writeTextToUri(context: Context, uri: Uri, content: String): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(content) }
            ?: throw IllegalStateException("Unable to write to selected file")
    }
}
