package com.monii.moneycalendar.util

import android.content.Context
import com.monii.moneycalendar.domain.model.TransactionCategory
import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale
import kotlin.math.roundToInt

data class LearnedExpenseMatch(
    val category: TransactionCategory,
    val preferredTitle: String?,
    val placeLabel: String?,
    val source: String, // "recipient" | "location"
    val hitCount: Int
)

data class SmartMemoryStats(
    val recipientRuleCount: Int = 0,
    val locationRuleCount: Int = 0
) {
    val totalRules: Int
        get() = recipientRuleCount + locationRuleCount
}

/**
 * On-device self-learning rule store for Vietnamese bank transfers & local shops.
 *
 * Whenever the user edits a transaction or taps a 1-tap notification category button,
 * Tally remembers:
 *  1. The normalized recipient / beneficiary key (e.g. "nguyen van dai") -> category + title
 *  2. The ~45m GPS grid cell -> category + shop/place label
 *
 * Future bank transfers to the same person or at the same local stall are classified
 * automatically with high confidence, 100% locally and for free.
 */
object SmartExpenseMemory {
    private const val PREFS_NAME = "tally_smart_expense_memory"
    private const val KEY_RECIPIENTS = "recipient_rules_v1"
    private const val KEY_LOCATIONS = "location_rules_v1"
    private const val MAX_RULES_PER_MAP = 300

    private val GENERIC_KEYS = setOf(
        "khac",
        "chuyen khoan",
        "chuyen khoan khac",
        "chuyen tien",
        "nhan chuyen khoan",
        "thanh toan",
        "giao dich",
        "vietqr",
        "qr",
        "tpbank",
        "vietcombank",
        "mbbank",
        "mb bank",
        "techcombank",
        "bidv",
        "vietinbank",
        "agribank",
        "acb",
        "vpbank",
        "momo",
        "zalopay",
        "ngan hang"
    )

    private val BOILERPLATE_WORDS = setOf(
        "chuyen", "khoan", "tien", "thanh", "toan", "giao", "dich",
        "vietqr", "qr", "toi", "den", "tu", "tai", "nd", "ref", "ibft",
        "napas", "fast", "247", "ft", "gd", "tk", "so", "du", "sd",
        "nguoi", "nhan", "gui", "vnd", "tra"
    )

    fun normalizeRecipientKey(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val folded = foldVi(raw)
            .replace(Regex("""\b\d{4,}\b"""), " ")
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (folded.length < 3 || folded in GENERIC_KEYS) return null

        val meaningful = folded.split(" ")
            .filter { w -> w.length >= 2 && w !in BOILERPLATE_WORDS && !w.all { it.isDigit() } }
        val key = meaningful.take(5).joinToString(" ").trim()
        if (key.length < 3 || key in GENERIC_KEYS) return null
        return key
    }

    fun locationCellKey(lat: Double, lng: Double): String {
        val latCell = (lat * 2500.0).roundToInt() // ~44m
        val lngCell = (lng * 2500.0).roundToInt()
        return "${latCell}_$lngCell"
    }

    fun lookup(
        context: Context,
        recipientKey: String?,
        lat: Double?,
        lng: Double?
    ): LearnedExpenseMatch? {
        val cleanRecipient = normalizeRecipientKey(recipientKey)
        if (cleanRecipient != null) {
            val recMap = loadMap(context, KEY_RECIPIENTS)
            parseMatch(recMap.optJSONObject(cleanRecipient), "recipient")?.let { return it }
        }

        if (lat != null && lng != null) {
            val locMap = loadMap(context, KEY_LOCATIONS)
            val baseLat = (lat * 2500.0).roundToInt()
            val baseLng = (lng * 2500.0).roundToInt()

            // Check exact ~44m cell first, then immediate 8 neighbors (~44-65m)
            parseMatch(locMap.optJSONObject("${baseLat}_$baseLng"), "location")?.let { return it }
            for (dLat in -1..1) {
                for (dLng in -1..1) {
                    if (dLat == 0 && dLng == 0) continue
                    val candidate = parseMatch(
                        locMap.optJSONObject("${baseLat + dLat}_${baseLng + dLng}"),
                        "location"
                    )
                    if (candidate != null) return candidate
                }
            }
        }
        return null
    }

    fun learnFromUserFeedback(
        context: Context,
        recipientKey: String?,
        lat: Double?,
        lng: Double?,
        category: TransactionCategory,
        title: String?,
        placeLabel: String?
    ) {
        if (category == TransactionCategory.SALARY || category == TransactionCategory.BONUS) return
        val cleanTitle = title?.trim()?.take(60)?.takeIf { t ->
            t.length >= 2 && foldVi(t) !in GENERIC_KEYS
        }
        val cleanPlace = placeLabel?.trim()?.take(90)?.takeIf { it.isNotBlank() }

        val cleanRecipient = normalizeRecipientKey(recipientKey)
        if (cleanRecipient != null) {
            upsertRule(
                context = context,
                prefKey = KEY_RECIPIENTS,
                ruleKey = cleanRecipient,
                category = category,
                title = cleanTitle,
                place = cleanPlace
            )
        }

        if (lat != null && lng != null) {
            upsertRule(
                context = context,
                prefKey = KEY_LOCATIONS,
                ruleKey = locationCellKey(lat, lng),
                category = category,
                title = cleanTitle,
                place = cleanPlace
            )
        }
    }

    fun getMemoryStats(context: Context): SmartMemoryStats {
        return runCatching {
            val rec = loadMap(context, KEY_RECIPIENTS).length()
            val loc = loadMap(context, KEY_LOCATIONS).length()
            SmartMemoryStats(recipientRuleCount = rec, locationRuleCount = loc)
        }.getOrDefault(SmartMemoryStats())
    }

    fun clearAll(context: Context) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .apply()
        }
    }

    private fun upsertRule(
        context: Context,
        prefKey: String,
        ruleKey: String,
        category: TransactionCategory,
        title: String?,
        place: String?
    ) {
        runCatching {
            val map = loadMap(context, prefKey)
            val prev = map.optJSONObject(ruleKey)
            val prevHits = prev?.optInt("hits", 0) ?: 0
            val entry = JSONObject().apply {
                put("cat", category.name)
                if (!title.isNullOrBlank()) put("title", title)
                else prev?.optString("title", "")?.takeIf { it.isNotBlank() }?.let { put("title", it) }
                if (!place.isNullOrBlank()) put("place", place)
                else prev?.optString("place", "")?.takeIf { it.isNotBlank() }?.let { put("place", it) }
                put("hits", prevHits + 1)
                put("ts", System.currentTimeMillis())
            }
            map.put(ruleKey, entry)
            trimMapIfNeeded(map)
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(prefKey, map.toString())
                .apply()
        }
    }

    private fun trimMapIfNeeded(map: JSONObject) {
        if (map.length() <= MAX_RULES_PER_MAP) return
        val keys = mutableListOf<Pair<String, Long>>()
        val iter = map.keys()
        while (iter.hasNext()) {
            val k = iter.next()
            val ts = map.optJSONObject(k)?.optLong("ts", 0L) ?: 0L
            keys.add(k to ts)
        }
        keys.sortedBy { it.second }
            .take(map.length() - MAX_RULES_PER_MAP)
            .forEach { (k, _) -> map.remove(k) }
    }

    private fun loadMap(context: Context, prefKey: String): JSONObject {
        return runCatching {
            val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(prefKey, null)
            if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw)
        }.getOrDefault(JSONObject())
    }

    private fun parseMatch(obj: JSONObject?, source: String): LearnedExpenseMatch? {
        if (obj == null) return null
        val catName = obj.optString("cat", "").takeIf { it.isNotBlank() } ?: return null
        val cat = runCatching { TransactionCategory.valueOf(catName) }.getOrNull() ?: return null
        return LearnedExpenseMatch(
            category = cat,
            preferredTitle = obj.optString("title", "").takeIf { it.isNotBlank() },
            placeLabel = obj.optString("place", "").takeIf { it.isNotBlank() },
            source = source,
            hitCount = obj.optInt("hits", 1)
        )
    }

    private fun foldVi(input: String): String {
        val normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
        return normalized
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace('đ', 'd')
            .replace('Đ', 'D')
            .lowercase(Locale.ROOT)
    }
}
