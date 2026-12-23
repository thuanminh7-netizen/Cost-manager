package com.app.expense.data.remote

import com.app.expense.data.local.entity.BudgetEntity
import com.app.expense.data.local.entity.CategoryEntity
import com.app.expense.data.local.entity.KeywordLearningEntity
import com.app.expense.data.local.entity.QuickPresetEntity
import com.app.expense.data.local.entity.RecurringRuleEntity
import com.app.expense.data.local.entity.TransactionEntity
import com.app.expense.data.local.entity.WalletEntity
import com.app.expense.domain.model.BudgetBucket
import com.app.expense.domain.model.CategoryType
import com.app.expense.domain.model.RecurrenceFrequency
import com.app.expense.domain.model.TransactionType
import com.app.expense.domain.model.WalletType
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.inject.Inject
import javax.inject.Singleton

data class DatabaseBackupSnapshot(
    val schemaVersion: Int = BackupSerializer.CURRENT_SCHEMA_VERSION,
    val exportedAt: Long = System.currentTimeMillis(),
    val wallets: List<WalletEntity>,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val budgets: List<BudgetEntity>,
    val recurringRules: List<RecurringRuleEntity>,
    val quickPresets: List<QuickPresetEntity>,
    val keywordLearnings: List<KeywordLearningEntity>,
) {
    val totalRecordCount: Int
        get() = wallets.size + categories.size + transactions.size + budgets.size +
            recurringRules.size + quickPresets.size + keywordLearnings.size
}

/**
 * Packs all 7 Room tables + schemaVersion + exportedAt + SHA-256 checksum into GZIP-compressed JSON
 * (`expense_backup_v1.json.gz`), and verifies integrity before restore (SPEC.md Section 7).
 */
@Singleton
class BackupSerializer @Inject constructor() {

    fun serializeToGzip(snapshot: DatabaseBackupSnapshot): ByteArray {
        val payloadJson = buildPayloadJson(snapshot)
        val payloadString = payloadJson.toString()
        val checksum = sha256Hex(payloadString)

        val envelope = JSONObject().apply {
            put("schemaVersion", snapshot.schemaVersion)
            put("exportedAt", snapshot.exportedAt)
            put("checksum", checksum)
            put("payload", payloadString)
        }

        val rawBytes = envelope.toString().toByteArray(StandardCharsets.UTF_8)
        return gzipCompress(rawBytes)
    }

    fun deserializeFromGzip(inputBytes: ByteArray): DatabaseBackupSnapshot {
        val rawJsonBytes = if (isGzipped(inputBytes)) {
            gzipDecompress(inputBytes)
        } else {
            inputBytes
        }

        val envelope = JSONObject(String(rawJsonBytes, StandardCharsets.UTF_8))
        val schemaVersion = envelope.getInt("schemaVersion")
        if (schemaVersion !in 1..CURRENT_SCHEMA_VERSION) {
            throw IllegalArgumentException("Unsupported backup schemaVersion: $schemaVersion")
        }

        val exportedAt = envelope.getLong("exportedAt")
        val expectedChecksum = envelope.getString("checksum")
        val payloadString = envelope.getString("payload")
        val actualChecksum = sha256Hex(payloadString)

        if (!expectedChecksum.equals(actualChecksum, ignoreCase = true)) {
            throw IllegalArgumentException("Backup checksum verification failed (corrupted file)")
        }

        val payload = JSONObject(payloadString)
        return DatabaseBackupSnapshot(
            schemaVersion = schemaVersion,
            exportedAt = exportedAt,
            wallets = parseWallets(payload.getJSONArray("wallets")),
            categories = parseCategories(payload.getJSONArray("categories")),
            transactions = parseTransactions(payload.getJSONArray("transactions")),
            budgets = parseBudgets(payload.getJSONArray("budgets")),
            recurringRules = parseRecurringRules(payload.getJSONArray("recurring_rules")),
            quickPresets = parseQuickPresets(payload.getJSONArray("quick_presets")),
            keywordLearnings = parseKeywordLearnings(payload.getJSONArray("keyword_learning")),
        )
    }

    private fun buildPayloadJson(s: DatabaseBackupSnapshot): JSONObject = JSONObject().apply {
        put("wallets", JSONArray().apply {
            s.wallets.forEach { w ->
                put(JSONObject().apply {
                    put("id", w.id)
                    put("name", w.name)
                    put("type", w.type.name)
                    put("initial_balance", w.initialBalance)
                    put("currency_code", w.currencyCode)
                    put("icon_name", w.iconName)
                    put("color_hex", w.colorHex)
                    put("include_in_total", w.includeInTotal)
                    put("sort_order", w.sortOrder)
                    put("is_archived", w.isArchived)
                    put("created_at", w.createdAt)
                })
            }
        })
        put("categories", JSONArray().apply {
            s.categories.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name_key", c.nameKey)
                    put("is_custom", c.isCustom)
                    put("type", c.type.name)
                    put("bucket", c.bucket.name)
                    put("icon_name", c.iconName)
                    put("color_hex", c.colorHex)
                    put("sort_order", c.sortOrder)
                    put("is_archived", c.isArchived)
                })
            }
        })
        put("transactions", JSONArray().apply {
            s.transactions.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("type", t.type.name)
                    put("amount", t.amount)
                    put("wallet_id", t.walletId)
                    put("to_wallet_id", t.toWalletId ?: JSONObject.NULL)
                    put("category_id", t.categoryId ?: JSONObject.NULL)
                    put("note", t.note)
                    put("timestamp", t.timestamp)
                    put("recurring_rule_id", t.recurringRuleId ?: JSONObject.NULL)
                    put("created_at", t.createdAt)
                    put("updated_at", t.updatedAt)
                })
            }
        })
        put("budgets", JSONArray().apply {
            s.budgets.forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id)
                    put("category_id", b.categoryId ?: JSONObject.NULL)
                    put("amount_limit", b.amountLimit)
                    put("period_key", b.periodKey)
                    put("auto_renew", b.autoRenew)
                })
            }
        })
        put("recurring_rules", JSONArray().apply {
            s.recurringRules.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("title", r.title)
                    put("type", r.type.name)
                    put("amount", r.amount)
                    put("wallet_id", r.walletId)
                    put("category_id", r.categoryId)
                    put("frequency", r.frequency.name)
                    put("day_of_period", r.dayOfPeriod)
                    put("next_run_at", r.nextRunAt)
                    put("auto_create", r.autoCreate)
                    put("is_active", r.isActive)
                })
            }
        })
        put("quick_presets", JSONArray().apply {
            s.quickPresets.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("label", p.label)
                    put("type", p.type.name)
                    put("amount", p.amount)
                    put("wallet_id", p.walletId)
                    put("category_id", p.categoryId)
                    put("sort_order", p.sortOrder)
                })
            }
        })
        put("keyword_learning", JSONArray().apply {
            s.keywordLearnings.forEach { k ->
                put(JSONObject().apply {
                    put("keyword", k.keyword)
                    put("category_id", k.categoryId)
                    put("hit_count", k.hitCount)
                    put("last_used_at", k.lastUsedAt)
                })
            }
        })
    }

    private fun parseWallets(arr: JSONArray): List<WalletEntity> =
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            WalletEntity(
                id = o.getLong("id"),
                name = o.getString("name"),
                type = WalletType.valueOf(o.getString("type")),
                initialBalance = o.getLong("initial_balance"),
                currencyCode = o.getString("currency_code"),
                iconName = o.getString("icon_name"),
                colorHex = o.getString("color_hex"),
                includeInTotal = o.getBoolean("include_in_total"),
                sortOrder = o.getInt("sort_order"),
                isArchived = o.getBoolean("is_archived"),
                createdAt = o.getLong("created_at"),
            )
        }

    private fun parseCategories(arr: JSONArray): List<CategoryEntity> =
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            CategoryEntity(
                id = o.getLong("id"),
                nameKey = o.getString("name_key"),
                isCustom = o.getBoolean("is_custom"),
                type = CategoryType.valueOf(o.getString("type")),
                bucket = BudgetBucket.valueOf(o.getString("bucket")),
                iconName = o.getString("icon_name"),
                colorHex = o.getString("color_hex"),
                sortOrder = o.getInt("sort_order"),
                isArchived = o.getBoolean("is_archived"),
            )
        }

    private fun parseTransactions(arr: JSONArray): List<TransactionEntity> =
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            TransactionEntity(
                id = o.getLong("id"),
                type = TransactionType.valueOf(o.getString("type")),
                amount = o.getLong("amount"),
                walletId = o.getLong("wallet_id"),
                toWalletId = if (o.isNull("to_wallet_id")) null else o.getLong("to_wallet_id"),
                categoryId = if (o.isNull("category_id")) null else o.getLong("category_id"),
                note = o.optString("note", ""),
                timestamp = o.getLong("timestamp"),
                recurringRuleId = if (o.isNull("recurring_rule_id")) null else o.getLong("recurring_rule_id"),
                createdAt = o.getLong("created_at"),
                updatedAt = o.getLong("updated_at"),
            )
        }

    private fun parseBudgets(arr: JSONArray): List<BudgetEntity> =
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            BudgetEntity(
                id = o.getLong("id"),
                categoryId = if (o.isNull("category_id")) null else o.getLong("category_id"),
                amountLimit = o.getLong("amount_limit"),
                periodKey = o.getString("period_key"),
                autoRenew = o.getBoolean("auto_renew"),
            )
        }

    private fun parseRecurringRules(arr: JSONArray): List<RecurringRuleEntity> =
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            RecurringRuleEntity(
                id = o.getLong("id"),
                title = o.getString("title"),
                type = CategoryType.valueOf(o.getString("type")),
                amount = o.getLong("amount"),
                walletId = o.getLong("wallet_id"),
                categoryId = o.getLong("category_id"),
                frequency = RecurrenceFrequency.valueOf(o.getString("frequency")),
                dayOfPeriod = o.getInt("day_of_period"),
                nextRunAt = o.getLong("next_run_at"),
                autoCreate = o.getBoolean("auto_create"),
                isActive = o.getBoolean("is_active"),
            )
        }

    private fun parseQuickPresets(arr: JSONArray): List<QuickPresetEntity> =
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            QuickPresetEntity(
                id = o.getLong("id"),
                label = o.getString("label"),
                type = CategoryType.valueOf(o.getString("type")),
                amount = o.getLong("amount"),
                walletId = o.getLong("wallet_id"),
                categoryId = o.getLong("category_id"),
                sortOrder = o.getInt("sort_order"),
            )
        }

    private fun parseKeywordLearnings(arr: JSONArray): List<KeywordLearningEntity> =
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            KeywordLearningEntity(
                keyword = o.getString("keyword"),
                categoryId = o.getLong("category_id"),
                hitCount = o.getInt("hit_count"),
                lastUsedAt = o.getLong("last_used_at"),
            )
        }

    private fun gzipCompress(data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(data) }
        return out.toByteArray()
    }

    private fun gzipDecompress(data: ByteArray): ByteArray =
        GZIPInputStream(ByteArrayInputStream(data)).use { it.readBytes() }

    private fun isGzipped(data: ByteArray): Boolean =
        data.size >= 2 && data[0] == 0x1F.toByte() && data[1] == 0x8B.toByte()

    fun sha256Hex(content: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(content.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        const val BACKUP_FILE_NAME = "expense_backup_v1.json.gz"
    }
}
