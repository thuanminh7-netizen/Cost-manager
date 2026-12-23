package com.app.expense.data.remote

import com.app.expense.data.local.entity.CategoryEntity
import com.app.expense.data.local.entity.TransactionEntity
import com.app.expense.data.local.entity.WalletEntity
import com.app.expense.domain.model.TransactionType
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * UTF-8 with BOM CSV Exporter & Importer (SPEC.md Section 6.2).
 * Prefixes UTF-8 BOM (0xEF, 0xBB, 0xBF) so Microsoft Excel renders Vietnamese accents cleanly.
 */
@Singleton
class CsvExportImportManager @Inject constructor() {

    private val dateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    fun exportToCsvBytes(
        transactions: List<TransactionEntity>,
        walletsById: Map<Long, WalletEntity>,
        categoriesById: Map<Long, CategoryEntity>,
    ): ByteArray {
        val sb = StringBuilder()
        sb.appendLine("date_time,type,amount,currency,wallet,to_wallet,category_key,note")

        val zone = ZoneId.systemDefault()
        for (tx in transactions.sortedByDescending { it.timestamp }) {
            val dateStr = Instant.ofEpochMilli(tx.timestamp).atZone(zone).format(dateTimeFormatter)
            val wallet = walletsById[tx.walletId]
            val toWallet = tx.toWalletId?.let { walletsById[it] }
            val category = tx.categoryId?.let { categoriesById[it] }

            val cols = listOf(
                dateStr,
                tx.type.name,
                tx.amount.toString(),
                wallet?.currencyCode ?: "VND",
                wallet?.name.orEmpty(),
                toWallet?.name.orEmpty(),
                category?.nameKey.orEmpty(),
                tx.note,
            )
            sb.appendLine(cols.joinToString(",") { escapeCsv(it) })
        }

        val bodyBytes = sb.toString().toByteArray(StandardCharsets.UTF_8)
        return UTF8_BOM + bodyBytes
    }

    fun parseCsvTransactions(
        rawBytes: ByteArray,
        wallets: List<WalletEntity>,
        categories: List<CategoryEntity>,
    ): List<TransactionEntity> {
        val text = String(rawBytes, StandardCharsets.UTF_8).removePrefix("\uFEFF")
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.size <= 1) return emptyList()

        val defaultWalletId = wallets.firstOrNull()?.id ?: return emptyList()
        val walletByName = wallets.associateBy { it.name.lowercase() }
        val categoryByKey = categories.associateBy { it.nameKey.lowercase() }
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()

        val result = mutableListOf<TransactionEntity>()
        for (line in lines.drop(1)) {
            val cols = splitCsvLine(line)
            if (cols.size < 3) continue

            val timestamp = runCatching {
                LocalDateTime.parse(cols[0].trim(), dateTimeFormatter)
                    .atZone(zone)
                    .toInstant()
                    .toEpochMilli()
            }.getOrDefault(now)

            val type = TransactionType.entries.firstOrNull {
                it.name.equals(cols[1].trim(), ignoreCase = true)
            } ?: TransactionType.EXPENSE

            val amount = cols[2].trim().filter { it.isDigit() }.toLongOrNull() ?: continue
            if (amount <= 0L) continue

            val walletName = cols.getOrNull(4)?.trim().orEmpty()
            val toWalletName = cols.getOrNull(5)?.trim().orEmpty()
            val catKey = cols.getOrNull(6)?.trim().orEmpty()
            val note = cols.getOrNull(7)?.trim().orEmpty()

            val walletId = walletByName[walletName.lowercase()]?.id ?: defaultWalletId
            val toWalletId = if (type == TransactionType.TRANSFER) {
                walletByName[toWalletName.lowercase()]?.id
            } else {
                null
            }
            val categoryId = if (type == TransactionType.TRANSFER) {
                null
            } else {
                categoryByKey[catKey.lowercase()]?.id
            }

            result.add(
                TransactionEntity(
                    type = type,
                    amount = amount,
                    walletId = walletId,
                    toWalletId = toWalletId,
                    categoryId = categoryId,
                    note = note,
                    timestamp = timestamp,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
        }
        return result
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        if (!needsQuotes) return value
        return "\"${value.replace("\"", "\"\"")}\""
    }

    private fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString())
        return result
    }

    companion object {
        val UTF8_BOM = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
    }
}
