package com.monii.moneycalendar.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.monii.moneycalendar.BuildConfig
import com.monii.moneycalendar.presentation.theme.ForestPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val latestTag: String,
    val latestVersion: String,
    val title: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val releasePageUrl: String,
    val apkSizeBytes: Long
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data object NotConfigured : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

object AppUpdateChecker {
    private const val PREFS_NAME = "tally_update_prefs"
    private const val KEY_DISMISSED_TAG = "dismissed_tag"

    suspend fun checkForUpdate(
        currentVersion: String = BuildConfig.VERSION_NAME,
        repo: String = BuildConfig.GITHUB_REPO
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val cleanRepo = repo.trim()
        if (cleanRepo.isBlank() || !cleanRepo.contains("/")) {
            return@withContext UpdateCheckResult.NotConfigured
        }

        val endpoint = "https://api.github.com/repos/$cleanRepo/releases/latest"
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Tally-MoneyCalendar-Android/$currentVersion")
            }

            val code = conn.responseCode
            if (code == 404) {
                return@withContext UpdateCheckResult.Error("Chưa tìm thấy bản phát hành công khai trên GitHub.")
            }
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Error("Không kiểm tra được bản mới (HTTP $code).")
            }

            val bodyText = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(bodyText)
            val tagName = json.optString("tag_name", "").trim()
            if (tagName.isBlank()) {
                return@withContext UpdateCheckResult.UpToDate(currentVersion)
            }

            val latestClean = normalizeVersion(tagName)
            val currentClean = normalizeVersion(currentVersion)
            if (compareSemver(latestClean, currentClean) <= 0) {
                return@withContext UpdateCheckResult.UpToDate(currentVersion)
            }

            val htmlUrl = json.optString("html_url", "https://github.com/$cleanRepo/releases/latest")
            var apkUrl = ""
            var apkSize = 0L
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url", "")
                        apkSize = asset.optLong("size", 0L)
                        break
                    }
                }
            }

            val rawNotes = json.optString("body", "")
                .substringBefore("\n---")
                .trim()
                .ifBlank { "Có bản cập nhật mới với các cải tiến và sửa lỗi." }

            UpdateCheckResult.UpdateAvailable(
                AppUpdateInfo(
                    latestTag = tagName,
                    latestVersion = latestClean,
                    title = json.optString("name", "Tally $tagName").ifBlank { "Tally $tagName" },
                    releaseNotes = rawNotes,
                    downloadUrl = apkUrl.ifBlank { htmlUrl },
                    releasePageUrl = htmlUrl,
                    apkSizeBytes = apkSize
                )
            )
        } catch (err: Exception) {
            UpdateCheckResult.Error("Không kết nối được GitHub để kiểm tra cập nhật.")
        } finally {
            conn?.disconnect()
        }
    }

    fun isDismissed(context: Context, tag: String): Boolean {
        return runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_DISMISSED_TAG, null) == tag
        }.getOrDefault(false)
    }

    fun dismissTag(context: Context, tag: String) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_DISMISSED_TAG, tag)
                .apply()
        }
    }

    fun openDownload(context: Context, url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    private fun normalizeVersion(raw: String): String {
        return raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
            .ifBlank { "0.0.0" }
    }

    /**
     * Returns > 0 if a > b, 0 if equal, < 0 if a < b.
     */
    fun compareSemver(a: String, b: String): Int {
        val pa = a.split(".").map { it.toIntOrNull() ?: 0 }
        val pb = b.split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(pa.size, pb.size)
        for (i in 0 until maxLen) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}

@Composable
fun UpdateAvailableDialog(
    info: AppUpdateInfo,
    isDarkTheme: Boolean,
    onDismissLater: () -> Unit,
    onDownload: () -> Unit
) {
    val bg = if (isDarkTheme) Color(0xFF17221D) else Color.White
    val border = if (isDarkTheme) Color(0xFF2B3D34) else Color(0xFFE0EBE1)
    val noteBg = if (isDarkTheme) Color(0xFF1E2B25) else Color(0xFFF3F8F3)
    val sizeLabel = if (info.apkSizeBytes > 0L) {
        val mb = info.apkSizeBytes.toDouble() / (1024.0 * 1024.0)
        String.format(" · %.1f MB", mb)
    } else ""

    Dialog(onDismissRequest = onDismissLater) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = bg,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, border, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isDarkTheme) Color(0xFF264032) else Color(0xFFE6F3E7)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.NewReleases,
                            contentDescription = null,
                            tint = if (isDarkTheme) Color(0xFF9EE0AC) else ForestPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Có bản cập nhật mới!",
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "${info.latestTag}$sizeLabel",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) Color(0xFF9EE0AC) else ForestPrimary
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(noteBg)
                        .padding(12.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = info.releaseNotes,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismissLater,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Text("Để sau", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onDownload,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ForestPrimary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.25f).height(46.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tải APK", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
