package com.example.domain

import com.example.data.local.CategoryEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.TransactionType
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs

data class ParsedVoiceTransaction(
    val amount: Double?,
    val type: TransactionType,
    val description: String,
    val suggestedCategoryName: String?,
    val rawUtterance: String
)

object VoiceTransactionParser {

    private val incomeKeywords = listOf(
        "received", "earned", "salary", "income", "bonus", "credited", "refund", "got paid", "freelance", "dividend", "profit"
    )
    private val expenseKeywords = listOf(
        "spent", "paid", "bought", "purchased", "ordered", "expense", "bill", "charged", "gave"
    )
    private val stopWords = setOf(
        "i", "spent", "paid", "bought", "received", "earned", "got", "rupees", "rupee", "rs", "inr",
        "dollars", "usd", "for", "on", "at", "from", "to", "a", "an", "the", "my", "today", "yesterday"
    )

    fun parse(
        utterance: String,
        categories: List<CategoryEntity> = emptyList(),
        pastTransactions: List<TransactionEntity> = emptyList()
    ): ParsedVoiceTransaction {
        val normalized = utterance.trim()
        val lower = normalized.lowercase()

        val amountRegex = Regex("(?:rs\\.?|inr|₹|\\$)?\\s*(\\d+(?:,\\d{2,3})*(?:\\.\\d{1,2})?)")
        val amount = amountRegex.find(lower)?.groupValues?.getOrNull(1)
            ?.replace(",", "")
            ?.toDoubleOrNull()
            ?.let { CurrencyFormatter.roundAmount(it) }

        val isIncome = incomeKeywords.any { lower.contains(it) } &&
            !expenseKeywords.any { lower.contains(it) }
        val type = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE

        val cleanedWords = normalized
            .replace(Regex("(?:rs\\.?|inr|₹|\\$)?\\s*\\d+(?:,\\d{2,3})*(?:\\.\\d{1,2})?", RegexOption.IGNORE_CASE), " ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() && it.lowercase().trim('.', ',', '!') !in stopWords }

        val description = cleanedWords.joinToString(" ")
            .trim()
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            .ifBlank { if (type == TransactionType.INCOME) "Income Entry" else "Expense Entry" }

        val suggested = if (categories.isNotEmpty()) {
            SmartInsightsEngine.suggestCategory(description, type, categories, pastTransactions)?.name
                ?: SmartInsightsEngine.suggestCategory(normalized, type, categories, pastTransactions)?.name
        } else {
            inferDefaultCategoryName(lower, type)
        }

        return ParsedVoiceTransaction(
            amount = amount,
            type = type,
            description = description,
            suggestedCategoryName = suggested,
            rawUtterance = normalized
        )
    }

    private fun inferDefaultCategoryName(lower: String, type: TransactionType): String {
        if (type == TransactionType.INCOME) {
            return when {
                lower.contains("salary") || lower.contains("payroll") -> "Salary"
                lower.contains("freelance") || lower.contains("client") -> "Freelancing"
                lower.contains("business") || lower.contains("sales") -> "Business"
                else -> "Salary"
            }
        }
        return when {
            listOf("food", "lunch", "dinner", "coffee", "tea", "grocery", "swiggy", "zomato").any { lower.contains(it) } -> "Food"
            listOf("uber", "ola", "cab", "bus", "train", "petrol", "fuel", "metro").any { lower.contains(it) } -> "Transport"
            listOf("amazon", "flipkart", "clothes", "shoes", "shopping").any { lower.contains(it) } -> "Shopping"
            listOf("bill", "rent", "electricity", "wifi", "recharge").any { lower.contains(it) } -> "Bills"
            listOf("medicine", "doctor", "pharmacy", "gym", "hospital").any { lower.contains(it) } -> "Health"
            listOf("movie", "netflix", "game", "concert").any { lower.contains(it) } -> "Entertainment"
            listOf("book", "course", "tuition", "college", "school").any { lower.contains(it) } -> "Education"
            else -> "Other"
        }
    }
}

data class ParsedReceipt(
    val merchantName: String,
    val amount: Double?,
    val dateMillis: Long?,
    val rawText: String
)

object ReceiptParser {

    private val totalLineKeywords = listOf(
        "grand total", "net total", "net payable", "amount payable", "total amount", "bill total", "total due", "total"
    )
    private val ignoreAmountLineKeywords = listOf(
        "gstin", "tin", "invoice", "bill no", "receipt no", "phone", "tel", "mob", "pin", "zip", "qty", "gst", "cgst", "sgst", "tax"
    )

    fun parseOcrText(rawText: String): ParsedReceipt {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }

        // 1. Merchant heuristic: first meaningful alphabetic line that isn't a generic header
        val merchant = lines.firstOrNull { line ->
            val l = line.lowercase()
            line.length >= 3 &&
                line.any { it.isLetter() } &&
                !l.contains("tax invoice") &&
                !l.contains("cash memo") &&
                !l.contains("welcome") &&
                !l.startsWith("gst") &&
                !l.startsWith("date")
        }?.take(48) ?: "Scanned Receipt"

        // 2. Amount heuristic: look for total keywords first, else largest plausible monetary value
        val moneyRegex = Regex("(?:₹|rs\\.?|inr|\\$|€|£)?\\s*(\\d{1,3}(?:,\\d{2,3})*(?:\\.\\d{1,2})?|\\d+(?:\\.\\d{1,2})?)")
        var bestTotal: Double? = null
        var bestPriority = -1

        for (line in lines) {
            val lower = line.lowercase()
            if (ignoreAmountLineKeywords.any { lower.contains(it) } && !totalLineKeywords.any { lower.contains(it) }) {
                continue
            }
            val priority = when {
                lower.contains("grand total") || lower.contains("net payable") || lower.contains("amount payable") -> 3
                lower.contains("total") -> 2
                lower.contains("amount") || lower.contains("paid") -> 1
                else -> 0
            }
            val matches = moneyRegex.findAll(line).toList()
            val candidate = matches.lastOrNull()?.groupValues?.getOrNull(1)
                ?.replace(",", "")
                ?.toDoubleOrNull()
                ?.takeIf { it in 1.0..10_000_000.0 }

            if (candidate != null) {
                if (priority > bestPriority || (priority == bestPriority && (bestTotal == null || candidate > bestTotal))) {
                    bestPriority = priority
                    bestTotal = CurrencyFormatter.roundAmount(candidate)
                }
            }
        }

        // 3. Date heuristic
        val dateMillis = parseFirstDate(lines)

        return ParsedReceipt(
            merchantName = merchant,
            amount = bestTotal,
            dateMillis = dateMillis,
            rawText = rawText
        )
    }

    private fun parseFirstDate(lines: List<String>): Long? {
        val patterns = listOf(
            Regex("(\\d{2}[/-]\\d{2}[/-]\\d{4})") to listOf("dd/MM/yyyy", "dd-MM-yyyy"),
            Regex("(\\d{4}[/-]\\d{2}[/-]\\d{2})") to listOf("yyyy-MM-dd", "yyyy/MM/dd"),
            Regex("(\\d{2}[/-]\\d{2}[/-]\\d{2})") to listOf("dd/MM/yy", "dd-MM-yy"),
            Regex("(\\d{1,2}\\s+[A-Za-z]{3}\\s+\\d{4})") to listOf("d MMM yyyy", "dd MMM yyyy")
        )
        for (line in lines) {
            for ((regex, formats) in patterns) {
                val match = regex.find(line)?.groupValues?.getOrNull(1) ?: continue
                for (fmt in formats) {
                    val parsed = runCatching {
                        SimpleDateFormat(fmt, Locale.ENGLISH).apply { isLenient = false }.parse(match)?.time
                    }.getOrNull()
                    if (parsed != null) return parsed
                }
            }
        }
        return null
    }
}

object DuplicateDetector {
    fun findPotentialDuplicates(
        amount: Double,
        type: TransactionType,
        description: String,
        timestampMillis: Long,
        existing: List<TransactionEntity>,
        excludeId: Long? = null
    ): List<TransactionEntity> {
        val cleanDesc = description.trim().lowercase()
        val windowMs = 24L * 60L * 60L * 1000L
        return existing.filter { tx ->
            if (excludeId != null && tx.id == excludeId) return@filter false
            tx.type == type &&
                abs(tx.amount - amount) < 0.01 &&
                abs(tx.timestamp - timestampMillis) <= windowMs &&
                (cleanDesc.isEmpty() || tx.description.trim().lowercase() == cleanDesc)
        }
    }
}
