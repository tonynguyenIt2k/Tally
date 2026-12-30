package com.monii.moneycalendar.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

data class PhotoStorageStats(
    val photoCount: Int = 0,
    val totalBytes: Long = 0L,
    val legacyJpgCount: Int = 0
)

data class PhotoCleanupResult(
    val orphansRemoved: Int = 0,
    val legacyConverted: Int = 0,
    val bytesFreed: Long = 0L,
    val statsAfter: PhotoStorageStats = PhotoStorageStats()
)

/**
 * Optimized local receipt/meal photo storage:
 * - Compresses square photos to 720x720 WebP (quality 78) -> ~35-65 KB per photo
 *   while preserving crisp readability for receipts and meals.
 * - Handles EXIF rotation & subsampled decoding to prevent OOM on high-MP cameras.
 * - Automatically cleans up deleted, replaced, or orphaned receipt files strictly inside
 *   app-private `filesDir/receipts/` (never touches user Gallery originals).
 */
object PhotoStorageManager {
    private const val DIR_NAME = "receipts"
    private const val TARGET_SIZE_PX = 720
    private const val WEBP_QUALITY = 78

    fun receiptsDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { mkdirs() }

    /**
     * Crops [source] to 1:1 center square, scales down to 720x720 max,
     * and writes a compact WebP file inside `filesDir/receipts/`.
     */
    fun saveSquareWebp(
        context: Context,
        source: Bitmap,
        prefix: String = "tally"
    ): String? = runCatching {
        val prepared = cropCenterSquareAndScale(source, TARGET_SIZE_PX)
        val dir = receiptsDir(context)
        val file = File(dir, "${prefix}_${System.currentTimeMillis()}.webp")
        val ok = writeBitmapAsWebp(prepared, file)
        if (prepared !== source) {
            runCatching { prepared.recycle() }
        }
        if (!ok || !file.exists() || file.length() <= 0L) {
            runCatching { file.delete() }
            null
        } else {
            Uri.fromFile(file).toString()
        }
    }.getOrNull()

    /**
     * Safely decodes a Gallery [uri] with power-of-2 downsampling and EXIF rotation,
     * then saves it as an optimized 720x720 WebP receipt photo.
     */
    fun importFromGalleryUri(context: Context, uri: Uri): String? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

        var sample = 1
        val minSide = minOf(bounds.outWidth, bounds.outHeight)
        while (minSide / (sample * 2) >= TARGET_SIZE_PX) {
            sample *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return@runCatching null

        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val oriented = applyExifOrientation(decoded, orientation)
        if (oriented !== decoded) {
            runCatching { decoded.recycle() }
        }
        val savedUri = saveSquareWebp(context, oriented, prefix = "gallery")
        runCatching { oriented.recycle() }
        savedUri
    }.getOrNull()

    /**
     * Deletes a local receipt file ONLY if it resolves strictly inside app-private `filesDir/receipts/`.
     * Safely ignores `preset:*`, `content://`, or external paths.
     */
    fun deleteIfManagedPhoto(context: Context, photoUri: String?): Boolean {
        if (photoUri.isNullOrBlank() || photoUri.startsWith("preset:")) return false
        return runCatching {
            val parsed = Uri.parse(photoUri)
            if (parsed.scheme != "file") return@runCatching false
            val path = parsed.path ?: return@runCatching false
            val target = File(path)
            if (!target.exists() || !target.isFile) return@runCatching false
            val baseCanonical = receiptsDir(context).canonicalPath + File.separator
            if (!target.canonicalPath.startsWith(baseCanonical)) return@runCatching false
            target.delete()
        }.getOrDefault(false)
    }

    fun getStorageStats(context: Context): PhotoStorageStats {
        return runCatching {
            val files = receiptsDir(context).listFiles()?.filter { it.isFile }.orEmpty()
            val totalBytes = files.sumOf { it.length() }
            val legacyCount = files.count { f ->
                val ext = f.extension.lowercase(Locale.ROOT)
                ext == "jpg" || ext == "jpeg" || ext == "png"
            }
            PhotoStorageStats(
                photoCount = files.size,
                totalBytes = totalBytes,
                legacyJpgCount = legacyCount
            )
        }.getOrDefault(PhotoStorageStats())
    }

    /**
     * Removes any file inside `filesDir/receipts/` that is no longer referenced by any transaction,
     * and converts legacy JPEG/PNG receipts to compact 720x720 WebP while updating Room URIs.
     */
    suspend fun optimizeAndCleanup(
        context: Context,
        activePhotoUris: Set<String>,
        onPhotoUriMigrated: suspend (oldUri: String, newUri: String) -> Unit
    ): PhotoCleanupResult {
        val dir = receiptsDir(context)
        val files = dir.listFiles()?.filter { it.isFile }.orEmpty()
        val activeCanonicalPaths = activePhotoUris.mapNotNull { uriStr ->
            runCatching {
                val u = Uri.parse(uriStr)
                if (u.scheme == "file" && !u.path.isNullOrBlank()) File(u.path!!).canonicalPath else null
            }.getOrNull()
        }.toSet()

        var orphansRemoved = 0
        var legacyConverted = 0
        var bytesFreed = 0L

        for (file in files) {
            val canonical = runCatching { file.canonicalPath }.getOrNull() ?: continue
            val oldSize = file.length()

            if (canonical !in activeCanonicalPaths) {
                if (runCatching { file.delete() }.getOrDefault(false)) {
                    orphansRemoved++
                    bytesFreed += oldSize
                }
                continue
            }

            val ext = file.extension.lowercase(Locale.ROOT)
            if (ext == "jpg" || ext == "jpeg" || ext == "png") {
                val oldUri = Uri.fromFile(file).toString()
                val decoded = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
                if (decoded != null) {
                    val prepared = cropCenterSquareAndScale(decoded, TARGET_SIZE_PX)
                    val newFile = File(dir, "${file.nameWithoutExtension}.webp")
                    val wrote = writeBitmapAsWebp(prepared, newFile)
                    if (prepared !== decoded) runCatching { prepared.recycle() }
                    runCatching { decoded.recycle() }

                    if (wrote && newFile.exists() && newFile.length() > 0L) {
                        val newSize = newFile.length()
                        val newUri = Uri.fromFile(newFile).toString()
                        onPhotoUriMigrated(oldUri, newUri)
                        runCatching { file.delete() }
                        legacyConverted++
                        bytesFreed += (oldSize - newSize).coerceAtLeast(0L)
                    } else {
                        runCatching { newFile.delete() }
                    }
                }
            }
        }

        return PhotoCleanupResult(
            orphansRemoved = orphansRemoved,
            legacyConverted = legacyConverted,
            bytesFreed = bytesFreed,
            statsAfter = getStorageStats(context)
        )
    }

    fun formatBytesVi(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe >= 1024L * 1024L -> String.format(Locale.forLanguageTag("vi-VN"), "%.1f MB", safe / (1024.0 * 1024.0))
            safe >= 1024L -> "${(safe / 1024L)} KB"
            else -> "$safe B"
        }
    }

    fun cropCenterSquareAndScale(src: Bitmap, targetSize: Int = TARGET_SIZE_PX): Bitmap {
        val side = minOf(src.width, src.height)
        val x = (src.width - side) / 2
        val y = (src.height - side) / 2
        val squared = if (src.width == src.height) src else Bitmap.createBitmap(src, x, y, side, side)
        return if (side > targetSize) {
            val scaled = Bitmap.createScaledBitmap(squared, targetSize, targetSize, true)
            if (squared !== src && squared !== scaled) runCatching { squared.recycle() }
            scaled
        } else {
            squared
        }
    }

    private fun applyExifOrientation(src: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return src
        }
        return runCatching {
            Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
        }.getOrDefault(src)
    }

    @Suppress("DEPRECATION")
    private fun writeBitmapAsWebp(bitmap: Bitmap, targetFile: File): Boolean {
        return runCatching {
            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                Bitmap.CompressFormat.WEBP
            }
            FileOutputStream(targetFile).use { out ->
                bitmap.compress(format, WEBP_QUALITY, out)
            }
        }.getOrDefault(false)
    }
}
