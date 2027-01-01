package com.monii.moneycalendar.util

import android.content.Context
import android.provider.Settings
import java.security.MessageDigest
import java.util.UUID

/**
 * Generates a stable, non-PII hashed device identifier matching Firestore rule pattern:
 * `^[a-zA-Z0-9_-]{8,128}$` (prefixed with `and_`).
 *
 * Uses Settings.Secure.ANDROID_ID (scoped per app signing key on Android 8+) combined with
 * a static namespace salt and SHA-256 hashed so raw identifiers are never persisted remotely.
 */
object DeviceIdentity {
    private const val PREFS_NAME = "tally_device_identity"
    private const val KEY_DEVICE_ID = "hashed_device_id"
    private const val KEY_FALLBACK_TOKEN = "fallback_device_token"
    private const val SALT = "tally-money-calendar-android-v1"

    @Volatile
    private var cachedDeviceId: String? = null

    fun getDeviceId(context: Context): String {
        cachedDeviceId?.let { return it }
        synchronized(this) {
            cachedDeviceId?.let { return it }
            val appCtx = context.applicationContext ?: context
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val saved = prefs.getString(KEY_DEVICE_ID, null)
            if (!saved.isNullOrBlank() && saved.matches(Regex("^[a-zA-Z0-9_-]{8,128}$"))) {
                cachedDeviceId = saved
                return saved
            }

            val androidId = runCatching {
                Settings.Secure.getString(appCtx.contentResolver, Settings.Secure.ANDROID_ID)
            }.getOrNull()?.trim().orEmpty()

            val isValidAndroidId = androidId.length >= 8 &&
                !androidId.equals("9774d56d682e549c", ignoreCase = true)

            val rawSeed = if (isValidAndroidId) {
                "$SALT|aid:$androidId"
            } else {
                val token = prefs.getString(KEY_FALLBACK_TOKEN, null)?.takeIf { it.length >= 8 }
                    ?: UUID.randomUUID().toString().also { generated ->
                        prefs.edit().putString(KEY_FALLBACK_TOKEN, generated).apply()
                    }
                "$SALT|tok:$token"
            }

            val computed = "and_${sha256Hex(rawSeed).take(48)}"
            prefs.edit().putString(KEY_DEVICE_ID, computed).apply()
            cachedDeviceId = computed
            return computed
        }
    }

    private fun sha256Hex(input: String): String {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            buildString(digest.size * 2) {
                digest.forEach { b ->
                    append(String.format("%02x", b))
                }
            }
        }.getOrElse {
            // Deterministic FNV-1a fallback if SHA-256 is unavailable
            var h1 = 0x811c9dc5u
            var h2 = 0x9e3779b9u
            input.toByteArray(Charsets.UTF_8).forEach { byte ->
                val v = byte.toUInt() and 0xFFu
                h1 = (h1 xor v) * 0x01000193u
                h2 = (h2 xor v) * 0x85ebca6bu
            }
            "${h1.toString(16).padStart(8, '0')}${h2.toString(16).padStart(8, '0')}"
        }
    }
}
