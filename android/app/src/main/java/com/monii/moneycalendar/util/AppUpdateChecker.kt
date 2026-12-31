package com.monii.moneycalendar.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.monii.moneycalendar.BuildConfig
import com.monii.moneycalendar.presentation.theme.AmberWarning
import com.monii.moneycalendar.presentation.theme.AmberWarningDark
import com.monii.moneycalendar.presentation.theme.currentMoniiPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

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

sealed interface ApkInstallResult {
    data object Launched : ApkInstallResult
    data object NeedsInstallPermission : ApkInstallResult
    data class SignatureMismatch(val currentSha1: String, val nextSha1: String) : ApkInstallResult
    data class Error(val message: String) : ApkInstallResult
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

            val rawNotes = formatReleaseNotesForUser(json.optString("body", ""))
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
        } catch (_: Exception) {
            UpdateCheckResult.Error("Không kết nối được GitHub để kiểm tra cập nhật.")
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Downloads the APK straight into app cache (following GitHub 302 redirects)
     * so users never get bounced out to Chrome just to fetch an update.
     */
    suspend fun downloadApkInApp(
        context: Context,
        apkUrl: String,
        expectedBytes: Long = 0L,
        onProgress: (percent: Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            updatesDir.listFiles()?.forEach { runCatching { it.delete() } }
            val targetFile = File(updatesDir, "tally_update.apk")

            var currentUrl = apkUrl
            var conn: HttpURLConnection? = null
            var redirectCount = 0
            try {
                while (redirectCount < 5) {
                    conn?.disconnect()
                    conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 15_000
                        readTimeout = 30_000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "Tally-MoneyCalendar-Android/${BuildConfig.VERSION_NAME}")
                    }
                    val code = conn.responseCode
                    if (code in 301..303 || code == 307 || code == 308) {
                        val location = conn.getHeaderField("Location")
                            ?: throw IllegalStateException("Không tìm thấy đường dẫn tải APK.")
                        currentUrl = location
                        redirectCount++
                        continue
                    }
                    if (code !in 200..299) {
                        throw IllegalStateException("Tải bản cập nhật thất bại (HTTP $code).")
                    }
                    break
                }

                val activeConn = conn ?: throw IllegalStateException("Không kết nối được máy chủ tải APK.")
                val totalSize = activeConn.contentLengthLong.takeIf { it > 0L } ?: expectedBytes
                activeConn.inputStream.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastReported = -1
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalSize > 0L) {
                                val pct = ((downloaded * 100L) / totalSize).toInt().coerceIn(0, 100)
                                if (pct != lastReported) {
                                    lastReported = pct
                                    withContext(Dispatchers.Main) { onProgress(pct) }
                                }
                            } else if (lastReported != -1) {
                                lastReported = -1
                                withContext(Dispatchers.Main) { onProgress(-1) }
                            }
                        }
                        output.flush()
                    }
                }
                if (targetFile.length() < 100_000L) {
                    throw IllegalStateException("Tệp tải về không phải APK hợp lệ.")
                }
                targetFile
            } finally {
                conn?.disconnect()
            }
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                context.startActivity(intent)
            }
        }
    }

    fun openAppInfoSettings(context: Context) {
        runCatching {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
        }
    }

    fun installDownloadedApk(context: Context, apkFile: File): ApkInstallResult {
        if (!canRequestPackageInstalls(context)) {
            openInstallPermissionSettings(context)
            return ApkInstallResult.NeedsInstallPermission
        }
        val currentSha1 = getAppSigningSha1(context)
        val nextSha1 = getApkSigningSha1(context, apkFile)
        if (!currentSha1.isNullOrBlank() &&
            !nextSha1.isNullOrBlank() &&
            !currentSha1.equals(nextSha1, ignoreCase = true)
        ) {
            return ApkInstallResult.SignatureMismatch(currentSha1 = currentSha1, nextSha1 = nextSha1)
        }
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ApkInstallResult.Launched
        }.getOrElse { err ->
            ApkInstallResult.Error(err.localizedMessage ?: "Không mở được trình cài đặt APK.")
        }
    }

    @Suppress("DEPRECATION")
    fun getAppSigningSha1(context: Context): String? {
        return runCatching {
            val pm = context.packageManager
            val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val pkgInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val info = pkgInfo.signingInfo ?: return@runCatching null
                val sigs = if (info.hasMultipleSigners()) info.apkContentsSigners else info.signingCertificateHistory
                sigs?.firstOrNull()?.toByteArray()
            } else {
                val pkgInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                pkgInfo.signatures?.firstOrNull()?.toByteArray()
            } ?: return@runCatching null
            val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
            digest.joinToString(":") { b -> String.format(Locale.US, "%02X", b) }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    fun getApkSigningSha1(context: Context, apkFile: File): String? {
        return runCatching {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_SIGNATURES
            }
            val pkgInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, flags) ?: return@runCatching null
            val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pkgInfo.signingInfo ?: return@runCatching null
                val sigs = if (info.hasMultipleSigners()) info.apkContentsSigners else info.signingCertificateHistory
                sigs?.firstOrNull()?.toByteArray()
            } else {
                pkgInfo.signatures?.firstOrNull()?.toByteArray()
            } ?: return@runCatching null
            val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
            digest.joinToString(":") { b -> String.format(Locale.US, "%02X", b) }
        }.getOrNull()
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

    /**
     * Cleans GitHub release markdown so the in-app update dialog displays only
     * crisp, user-readable bullet points (no headings, hashes, or CI badges).
     */
    fun formatReleaseNotesForUser(raw: String): String {
        val beforeFooter = raw.substringBefore("\n---").trim()
        if (beforeFooter.isBlank()) return ""

        val cleanedLines = beforeFooter.lines()
            .map { it.trim() }
            .filter { line ->
                line.isNotBlank() &&
                    !line.startsWith("#") &&
                    !line.startsWith("_Unit tests", ignoreCase = true) &&
                    !line.startsWith("Unit tests:", ignoreCase = true) &&
                    !line.startsWith("**Signing", ignoreCase = true) &&
                    !line.startsWith("**Firebase", ignoreCase = true) &&
                    !line.startsWith("**SHA-", ignoreCase = true)
            }
            .map { line ->
                var item = line
                    .removePrefix("- ")
                    .removePrefix("* ")
                    .removePrefix("• ")
                    .replace(Regex("""\s*\([0-9a-f]{7,10}\)\s*$"""), "")
                    .replace(Regex("""^[a-zA-Z]+(\([^)]*\))?!?:\s*"""), "")
                    .replace("**", "")
                    .replace("`", "")
                    .trim()
                if (item.isNotBlank()) {
                    item = item.replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
                    }
                    "• $item"
                } else ""
            }
            .filter { it.isNotBlank() }

        return cleanedLines.joinToString("\n")
    }
}

@Composable
fun UpdateAvailableDialog(
    info: AppUpdateInfo,
    isDarkTheme: Boolean,
    onDismissLater: () -> Unit,
    onDownload: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var isDownloading by remember { mutableStateOf(false) }
    var progressPct by remember { mutableIntStateOf(0) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    var waitingForInstallPermission by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isWarning by remember { mutableStateOf(false) }
    var hasSignatureMismatch by remember { mutableStateOf(false) }

    // Automatically resume installer the moment user returns from Settings after enabling "Allow from this source"
    DisposableEffect(lifecycleOwner, downloadedApk, waitingForInstallPermission) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && waitingForInstallPermission) {
                val file = downloadedApk
                if (file != null && file.exists() && AppUpdateChecker.canRequestPackageInstalls(context)) {
                    waitingForInstallPermission = false
                    when (val res = AppUpdateChecker.installDownloadedApk(context, file)) {
                        ApkInstallResult.Launched -> {
                            hasSignatureMismatch = false
                            statusMessage = "Đang mở trình cập nhật Android..."
                            isWarning = false
                        }
                        ApkInstallResult.NeedsInstallPermission -> Unit
                        is ApkInstallResult.SignatureMismatch -> {
                            hasSignatureMismatch = true
                            statusMessage = "Bản mới khác chữ ký với bản đang cài (cũ: ${res.currentSha1.take(11)}… · mới: ${res.nextSha1.take(11)}…). Hãy gỡ bản cũ 1 lần rồi cài bản mới."
                            isWarning = true
                        }
                        is ApkInstallResult.Error -> {
                            hasSignatureMismatch = false
                            statusMessage = res.message
                            isWarning = true
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val palette = currentMoniiPalette()
    val bg = if (isDarkTheme) Color(0xFF17221D) else Color.White
    val border = palette.cardBorder
    val noteBg = palette.subtleBg
    val sizeLabel = if (info.apkSizeBytes > 0L) {
        val mb = info.apkSizeBytes.toDouble() / (1024.0 * 1024.0)
        String.format(Locale.US, " · %.1f MB", mb)
    } else ""

    val isDirectApk = info.downloadUrl.endsWith(".apk", ignoreCase = true)

    val startInstallOrDownload: () -> Unit = {
        val existingFile = downloadedApk
        if (hasSignatureMismatch) {
            AppUpdateChecker.openAppInfoSettings(context)
        } else if (existingFile != null && existingFile.exists()) {
            when (val res = AppUpdateChecker.installDownloadedApk(context, existingFile)) {
                ApkInstallResult.Launched -> {
                    hasSignatureMismatch = false
                    statusMessage = "Đang mở trình cập nhật Android."
                    isWarning = false
                }
                ApkInstallResult.NeedsInstallPermission -> {
                    waitingForInstallPermission = true
                    statusMessage = "Hãy bật 'Cho phép từ nguồn này' cho Tally rồi quay lại — trình cài đặt sẽ tự mở."
                    isWarning = true
                }
                is ApkInstallResult.SignatureMismatch -> {
                    hasSignatureMismatch = true
                    statusMessage = "Bản mới khác chữ ký với bản đang cài (cũ: ${res.currentSha1.take(11)}… · mới: ${res.nextSha1.take(11)}…). Hãy gỡ bản cũ 1 lần rồi cài bản mới."
                    isWarning = true
                }
                is ApkInstallResult.Error -> {
                    hasSignatureMismatch = false
                    statusMessage = res.message
                    isWarning = true
                }
            }
        } else if (!isDirectApk) {
            statusMessage = "Bản cập nhật đang được chuẩn bị tệp APK, vui lòng thử lại sau."
            isWarning = true
        } else if (!isDownloading) {
            isDownloading = true
            progressPct = 0
            statusMessage = null
            isWarning = false
            hasSignatureMismatch = false
            scope.launch {
                val res = AppUpdateChecker.downloadApkInApp(
                    context = context,
                    apkUrl = info.downloadUrl,
                    expectedBytes = info.apkSizeBytes,
                    onProgress = { pct -> progressPct = pct }
                )
                isDownloading = false
                res.onSuccess { file ->
                    downloadedApk = file
                    when (val installRes = AppUpdateChecker.installDownloadedApk(context, file)) {
                        ApkInstallResult.Launched -> {
                            hasSignatureMismatch = false
                            statusMessage = "Tải xong! Đang mở trình cập nhật Android."
                            isWarning = false
                        }
                        ApkInstallResult.NeedsInstallPermission -> {
                            waitingForInstallPermission = true
                            statusMessage = "Đã tải xong! Hãy bật quyền 'Cài đặt ứng dụng không rõ nguồn gốc' cho Tally rồi quay lại — app sẽ tự mở cài đặt."
                            isWarning = true
                        }
                        is ApkInstallResult.SignatureMismatch -> {
                            hasSignatureMismatch = true
                            statusMessage = "Bản mới khác chữ ký với bản đang cài (cũ: ${installRes.currentSha1.take(11)}… · mới: ${installRes.nextSha1.take(11)}…). Hãy gỡ bản cũ 1 lần rồi cài bản mới (dữ liệu tài khoản cloud vẫn giữ nguyên)."
                            isWarning = true
                        }
                        is ApkInstallResult.Error -> {
                            hasSignatureMismatch = false
                            statusMessage = installRes.message
                            isWarning = true
                        }
                    }
                }.onFailure { err ->
                    statusMessage = err.localizedMessage ?: "Tải bản cập nhật thất bại."
                    isWarning = true
                }
            }
        }
    }

    Dialog(onDismissRequest = { if (!isDownloading) onDismissLater() }) {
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
                            .background(palette.primarySoftBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.NewReleases,
                            contentDescription = null,
                            tint = palette.primarySoftText,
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
                                color = palette.primarySoftText
                            )
                        }
                    }
                }

                val displayNotes = remember(info.releaseNotes) {
                    AppUpdateChecker.formatReleaseNotesForUser(info.releaseNotes)
                        .ifBlank { "Có bản cập nhật mới với các cải tiến và sửa lỗi." }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 170.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(noteBg)
                        .padding(12.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = displayNotes,
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (isDownloading) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (progressPct >= 0) {
                            LinearProgressIndicator(
                                progress = { progressPct / 100f },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                                color = palette.primary
                            )
                            Text(
                                text = "Đang tải trong ứng dụng... $progressPct%",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                                color = palette.primary
                            )
                            Text(
                                text = "Đang tải bản cập nhật trong ứng dụng...",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage ?: "",
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = if (isWarning) {
                            if (isDarkTheme) AmberWarningDark else AmberWarning
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismissLater,
                        enabled = !isDownloading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Text("Để sau", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = startInstallOrDownload,
                        enabled = !isDownloading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.35f).height(46.dp)
                    ) {
                        Icon(
                            if (downloadedApk != null) Icons.Rounded.SystemUpdate else Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                isDownloading -> "Đang tải..."
                                hasSignatureMismatch -> "Gỡ bản cũ"
                                downloadedApk != null -> "Cài đặt ngay"
                                else -> "Cập nhật ngay"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
