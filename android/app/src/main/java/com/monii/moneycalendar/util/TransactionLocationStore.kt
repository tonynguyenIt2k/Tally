package com.monii.moneycalendar.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import com.monii.moneycalendar.domain.model.TransactionCategory
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.coroutines.resume

data class TransactionMeta(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val placeName: String? = null,
    val timeText: String? = null,
    val inferredCategoryName: String? = null,
    val accuracyMeters: Float? = null,
    val addressLine: String? = null,
    val fullAddress: String? = null,
    val recipientKey: String? = null
) {
    val inferredCategory: TransactionCategory?
        get() = inferredCategoryName?.let {
            runCatching { TransactionCategory.valueOf(it) }.getOrNull()
        }

    val displayPlace: String?
        get() = placeName?.takeIf { it.isNotBlank() }
            ?: fullAddress?.takeIf { it.isNotBlank() }
            ?: addressLine?.takeIf { it.isNotBlank() }
}

/**
 * Lightweight, migration-free per-transaction metadata store (GPS coordinates,
 * resolved venue/place name, inferred category, accuracy, and HH:mm time label)
 * backed by SharedPreferences.
 *
 * Keeps Room schema untouched so existing user databases never trigger destructive
 * migrations when updating the APK.
 */
object TransactionLocationStore {
    private const val PREFS_NAME = "tally_tx_location_meta"
    private const val FRESH_FIX_MAX_AGE_MS = 5L * 60L * 1000L
    private const val FRESH_FIX_MAX_ACCURACY_M = 150f
    private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm")

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun getLastKnownLocation(context: Context): Location? {
        if (!hasLocationPermission(context)) return null
        return runCatching {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                ?: return@runCatching null
            val providers = listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            )
            val candidates = providers.mapNotNull { p ->
                runCatching {
                    @Suppress("MissingPermission")
                    lm.getLastKnownLocation(p)
                }.getOrNull()
            }
            if (candidates.isEmpty()) return@runCatching null

            // Prefer recent + accurate fix; otherwise newest fix
            val now = System.currentTimeMillis()
            val recent = candidates.filter { (now - it.time) <= FRESH_FIX_MAX_AGE_MS }
            if (recent.isNotEmpty()) {
                recent.minByOrNull { it.accuracy.takeIf { a -> a > 0f } ?: 9999f }
            } else {
                candidates.maxByOrNull { it.time }
            }
        }.getOrNull()
    }

    /**
     * Returns a recent accurate GPS/network fix. On Android 11+ (API 30+), requests
     * a single fresh location with a short timeout when cached data is missing or stale.
     */
    suspend fun getBestLocation(context: Context, allowFreshRequest: Boolean = true): Location? {
        val last = getLastKnownLocation(context)
        val now = System.currentTimeMillis()
        val isFreshEnough = last != null &&
            (now - last.time) <= FRESH_FIX_MAX_AGE_MS &&
            (last.accuracy <= 0f || last.accuracy <= FRESH_FIX_MAX_ACCURACY_M)

        if (isFreshEnough || !allowFreshRequest || !hasLocationPermission(context)) {
            return last
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val fresh = withTimeoutOrNull(3_800L) {
                requestCurrentLocationApi30(context)
            }
            if (fresh != null) return fresh
        }
        return last
    }

    private suspend fun requestCurrentLocationApi30(context: Context): Location? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val preferredProviders = buildList {
            if (hasFine && runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.GPS_PROVIDER)
            }
            if (runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
        }
        val provider = preferredProviders.firstOrNull() ?: return null

        return suspendCancellableCoroutine { cont ->
            val signal = CancellationSignal()
            cont.invokeOnCancellation { runCatching { signal.cancel() } }
            runCatching {
                @Suppress("MissingPermission")
                lm.getCurrentLocation(
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context)
                ) { loc ->
                    if (cont.isActive) cont.resume(loc)
                }
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    fun getMeta(context: Context, txId: String): TransactionMeta? {
        return runCatching {
            val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(txId, null) ?: return@runCatching null
            parseMeta(raw)
        }.getOrNull()
    }

    fun getAllMeta(context: Context): Map<String, TransactionMeta> {
        return runCatching {
            val all = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).all
            all.mapNotNull { (key, value) ->
                val raw = value as? String ?: return@mapNotNull null
                key to parseMeta(raw)
            }.toMap()
        }.getOrDefault(emptyMap())
    }

    private fun parseMeta(raw: String): TransactionMeta {
        val json = JSONObject(raw)
        val lat = if (json.has("lat") && !json.isNull("lat")) json.getDouble("lat") else null
        val lng = if (json.has("lng") && !json.isNull("lng")) json.getDouble("lng") else null
        val place = json.optString("place", "").takeIf { it.isNotBlank() }
        val time = json.optString("time", "").takeIf { it.isNotBlank() }
        val cat = json.optString("cat", "").takeIf { it.isNotBlank() }
        val acc = if (json.has("acc") && !json.isNull("acc")) json.getDouble("acc").toFloat() else null
        val addr = json.optString("addr", "").takeIf { it.isNotBlank() }
        val fullAddr = json.optString("fullAddr", "").takeIf { it.isNotBlank() }
        val recipient = json.optString("recipient", "").takeIf { it.isNotBlank() }
        return TransactionMeta(
            latitude = lat,
            longitude = lng,
            placeName = place,
            timeText = time,
            inferredCategoryName = cat,
            accuracyMeters = acc,
            addressLine = addr,
            fullAddress = fullAddr,
            recipientKey = recipient
        )
    }

    fun saveMeta(context: Context, txId: String, meta: TransactionMeta) {
        runCatching {
            val json = JSONObject().apply {
                if (meta.latitude != null) put("lat", meta.latitude)
                if (meta.longitude != null) put("lng", meta.longitude)
                if (!meta.placeName.isNullOrBlank()) put("place", meta.placeName.take(100))
                if (!meta.timeText.isNullOrBlank()) put("time", meta.timeText.take(10))
                if (!meta.inferredCategoryName.isNullOrBlank()) put("cat", meta.inferredCategoryName)
                if (meta.accuracyMeters != null) put("acc", meta.accuracyMeters.toDouble())
                if (!meta.addressLine.isNullOrBlank()) put("addr", meta.addressLine.take(120))
                if (!meta.fullAddress.isNullOrBlank()) put("fullAddr", meta.fullAddress.take(150))
                if (!meta.recipientKey.isNullOrBlank()) put("recipient", meta.recipientKey.take(100))
            }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(txId, json.toString())
                .apply()
        }
    }

    fun deleteMeta(context: Context, txId: String) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(txId)
                .apply()
        }
    }

    /**
     * Captures the current HH:mm timestamp plus real device GPS (when permission is granted),
     * resolves the nearby venue & likely spending category via Overpass/Nominatim/Geocoder,
     * and persists it for [txId].
     *
     * Call on Dispatchers.IO.
     */
    fun captureAndSaveForTransaction(
        context: Context,
        txId: String,
        fallbackPlace: String? = null,
        locationOverride: Location? = null,
        recipientKey: String? = null
    ): TransactionMeta {
        val existing = getMeta(context, txId)
        val nowTime = existing?.timeText ?: LocalTime.now().format(TIME_FMT)
        val loc = locationOverride ?: getLastKnownLocation(context)
        val resolved = loc?.let { LocationExpenseResolver.resolveBlocking(context, it.latitude, it.longitude) }
        val place = resolved?.placeName?.takeIf { it.isNotBlank() }
            ?: resolved?.fullAddress?.takeIf { it.isNotBlank() }
            ?: resolved?.addressLine?.takeIf { it.isNotBlank() }
            ?: fallbackPlace?.takeIf { it.isNotBlank() }

        val meta = TransactionMeta(
            latitude = loc?.latitude,
            longitude = loc?.longitude,
            placeName = place,
            timeText = nowTime,
            inferredCategoryName = resolved?.inferredCategory?.name,
            accuracyMeters = loc?.accuracy?.takeIf { it > 0f },
            addressLine = resolved?.addressLine,
            fullAddress = resolved?.fullAddress,
            recipientKey = recipientKey ?: existing?.recipientKey
        )
        saveMeta(context, txId, meta)
        return meta
    }

    /**
     * Async variant that attempts a fresh GPS fix when cached coordinates are stale,
     * resolves nearby POI + exact Vietnamese street address + category, persists metadata,
     * and returns the full resolution.
     */
    suspend fun captureAndResolve(
        context: Context,
        txId: String,
        fallbackPlace: String? = null,
        recipientKey: String? = null
    ): Pair<TransactionMeta, ResolvedLocationExpense?> {
        val existing = getMeta(context, txId)
        val nowTime = existing?.timeText ?: LocalTime.now().format(TIME_FMT)
        val loc = getBestLocation(context, allowFreshRequest = true)
        val resolved = loc?.let { LocationExpenseResolver.resolveBlocking(context, it.latitude, it.longitude) }
        val place = resolved?.placeName?.takeIf { it.isNotBlank() }
            ?: resolved?.fullAddress?.takeIf { it.isNotBlank() }
            ?: resolved?.addressLine?.takeIf { it.isNotBlank() }
            ?: fallbackPlace?.takeIf { it.isNotBlank() }
        val meta = TransactionMeta(
            latitude = loc?.latitude,
            longitude = loc?.longitude,
            placeName = place,
            timeText = nowTime,
            inferredCategoryName = resolved?.inferredCategory?.name,
            accuracyMeters = loc?.accuracy?.takeIf { it > 0f },
            addressLine = resolved?.addressLine,
            fullAddress = resolved?.fullAddress,
            recipientKey = recipientKey ?: existing?.recipientKey
        )
        saveMeta(context, txId, meta)
        return meta to resolved
    }
}
