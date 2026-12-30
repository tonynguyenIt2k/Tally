package com.monii.moneycalendar.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class TransactionMeta(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val placeName: String? = null,
    val timeText: String? = null
)

/**
 * Lightweight, migration-free per-transaction metadata store (GPS coordinates,
 * place name, and HH:mm time label) backed by SharedPreferences.
 *
 * Keeps Room schema untouched so existing user databases never trigger destructive
 * migrations when updating the APK.
 */
object TransactionLocationStore {
    private const val PREFS_NAME = "tally_tx_location_meta"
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
            providers.mapNotNull { p ->
                runCatching {
                    @Suppress("MissingPermission")
                    lm.getLastKnownLocation(p)
                }.getOrNull()
            }.maxByOrNull { it.time }
        }.getOrNull()
    }

    fun getMeta(context: Context, txId: String): TransactionMeta? {
        return runCatching {
            val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(txId, null) ?: return@runCatching null
            val json = JSONObject(raw)
            val lat = if (json.has("lat") && !json.isNull("lat")) json.getDouble("lat") else null
            val lng = if (json.has("lng") && !json.isNull("lng")) json.getDouble("lng") else null
            val place = json.optString("place", "").takeIf { it.isNotBlank() }
            val time = json.optString("time", "").takeIf { it.isNotBlank() }
            TransactionMeta(lat, lng, place, time)
        }.getOrNull()
    }

    fun getAllMeta(context: Context): Map<String, TransactionMeta> {
        return runCatching {
            val all = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).all
            all.mapNotNull { (key, value) ->
                val raw = value as? String ?: return@mapNotNull null
                val json = JSONObject(raw)
                val lat = if (json.has("lat") && !json.isNull("lat")) json.getDouble("lat") else null
                val lng = if (json.has("lng") && !json.isNull("lng")) json.getDouble("lng") else null
                val place = json.optString("place", "").takeIf { it.isNotBlank() }
                val time = json.optString("time", "").takeIf { it.isNotBlank() }
                key to TransactionMeta(lat, lng, place, time)
            }.toMap()
        }.getOrDefault(emptyMap())
    }

    fun saveMeta(context: Context, txId: String, meta: TransactionMeta) {
        runCatching {
            val json = JSONObject().apply {
                if (meta.latitude != null) put("lat", meta.latitude)
                if (meta.longitude != null) put("lng", meta.longitude)
                if (!meta.placeName.isNullOrBlank()) put("place", meta.placeName.take(100))
                if (!meta.timeText.isNullOrBlank()) put("time", meta.timeText.take(10))
            }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(txId, json.toString())
                .apply()
        }
    }

    /**
     * Captures the current HH:mm timestamp plus real device GPS (when permission is granted)
     * and attaches it to the saved transaction.
     */
    fun captureAndSaveForTransaction(
        context: Context,
        txId: String,
        fallbackPlace: String? = null
    ): TransactionMeta {
        val nowTime = LocalTime.now().format(TIME_FMT)
        val loc = getLastKnownLocation(context)
        val place = fallbackPlace?.takeIf { it.isNotBlank() }
            ?: loc?.let { resolveShortPlaceName(context, it.latitude, it.longitude) }
        val meta = TransactionMeta(
            latitude = loc?.latitude,
            longitude = loc?.longitude,
            placeName = place,
            timeText = nowTime
        )
        saveMeta(context, txId, meta)
        return meta
    }

    @Suppress("DEPRECATION")
    private fun resolveShortPlaceName(context: Context, lat: Double, lng: Double): String? {
        return runCatching {
            if (!Geocoder.isPresent()) return@runCatching null
            val geocoder = Geocoder(context, Locale("vi", "VN"))
            val addresses = geocoder.getFromLocation(lat, lng, 1)
            val addr = addresses?.firstOrNull() ?: return@runCatching null
            listOfNotNull(
                addr.featureName?.takeIf { it.length > 2 && !it.all { c -> c.isDigit() || c == '+' } },
                addr.thoroughfare,
                addr.subLocality,
                addr.subAdminArea,
                addr.adminArea
            ).distinct().take(2).joinToString(", ").takeIf { it.isNotBlank() }
        }.getOrNull()
    }
}
