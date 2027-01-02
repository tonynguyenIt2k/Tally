package com.monii.moneycalendar.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.camera.core.ImageProxy
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class GiftCardFinish(
    val labelVi: String,
    val labelEn: String,
    val swatchColor: Int,
    val bgStart: Int,
    val bgEnd: Int,
    val sheenColor: Int,
    val borderColor: Int,
    val inkColor: Int,
    val inkMutedColor: Int,
    val accentColor: Int,
    val accentLightColor: Int,
    val dividerColor: Int,
    val qrBorderColor: Int,
    val qrDarkColor: Int,
    val codeBgColor: Int,
    val brandBgColor: Int,
    val brandFgColor: Int,
    val boxFillColor: Int,
    val lidFillColor: Int
) {
    SILVER(
        labelVi = "Trắng ngà",
        labelEn = "Silver",
        swatchColor = 0xFFF3F2EE.toInt(),
        bgStart = 0xFFFFFFFF.toInt(),
        bgEnd = 0xFFF2F3EE.toInt(),
        sheenColor = 0x122E5D40.toInt(),
        borderColor = 0xFFE2E4DE.toInt(),
        inkColor = 0xFF15201B.toInt(),
        inkMutedColor = 0xFF68736D.toInt(),
        accentColor = 0xFF1F4D37.toInt(),
        accentLightColor = 0xFF5CA578.toInt(),
        dividerColor = 0xFFDCE0D9.toInt(),
        qrBorderColor = 0xFFE5E8E2.toInt(),
        qrDarkColor = 0xFF15201B.toInt(),
        codeBgColor = 0xFFF4F6F3.toInt(),
        brandBgColor = 0xFF1F4D37.toInt(),
        brandFgColor = 0xFFFFFFFF.toInt(),
        boxFillColor = 0xFFFFFFFF.toInt(),
        lidFillColor = 0xFFFFFFFF.toInt()
    ),
    OBSIDIAN(
        labelVi = "Đen nhám",
        labelEn = "Obsidian",
        swatchColor = 0xFF1A1C1B.toInt(),
        bgStart = 0xFF1D211F.toInt(),
        bgEnd = 0xFF0F1211.toInt(),
        sheenColor = 0x29E2BD6B.toInt(),
        borderColor = 0x26FFFFFF.toInt(),
        inkColor = 0xFFF8F6F1.toInt(),
        inkMutedColor = 0xFF9BA39E.toInt(),
        accentColor = 0xFFE2BD6B.toInt(),
        accentLightColor = 0xFFF7E1A8.toInt(),
        dividerColor = 0x28FFFFFF.toInt(),
        qrBorderColor = 0x33FFFFFF.toInt(),
        qrDarkColor = 0xFF141716.toInt(),
        codeBgColor = 0x14FFFFFF.toInt(),
        brandBgColor = 0xFFE2BD6B.toInt(),
        brandFgColor = 0xFF141716.toInt(),
        boxFillColor = 0xFF262B28.toInt(),
        lidFillColor = 0xFF2F3632.toInt()
    ),
    ROSE(
        labelVi = "Hồng phấn",
        labelEn = "Rose",
        swatchColor = 0xFFF3DFE5.toInt(),
        bgStart = 0xFFFFF9FA.toInt(),
        bgEnd = 0xFFF3E4E8.toInt(),
        sheenColor = 0x188B3E59.toInt(),
        borderColor = 0xFFE5CFD6.toInt(),
        inkColor = 0xFF311A22.toInt(),
        inkMutedColor = 0xFF7E616B.toInt(),
        accentColor = 0xFF8B3E59.toInt(),
        accentLightColor = 0xFFD88AA5.toInt(),
        dividerColor = 0xFFE2CAD2.toInt(),
        qrBorderColor = 0xFFE5CFD6.toInt(),
        qrDarkColor = 0xFF311A22.toInt(),
        codeBgColor = 0xFFFAF0F3.toInt(),
        brandBgColor = 0xFF8B3E59.toInt(),
        brandFgColor = 0xFFFFFFFF.toInt(),
        boxFillColor = 0xFFFFFFFF.toInt(),
        lidFillColor = 0xFFFFFFFF.toInt()
    )
}

object QrCodeHelper {

    private val GIFT_DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    private val decodeHints: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.CHARACTER_SET to "UTF-8"
    )

    fun generateQrBitmap(
        payload: String,
        sizePx: Int = 640,
        darkColor: Int = Color.rgb(31, 49, 40),
        errorCorrection: ErrorCorrectionLevel = ErrorCorrectionLevel.H
    ): Bitmap? = runCatching {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to errorCorrection,
            EncodeHintType.MARGIN to 2,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val w = matrix.width
        val h = matrix.height
        val pixels = IntArray(w * h)
        val lightColor = Color.WHITE
        for (y in 0 until h) {
            val offset = y * w
            for (x in 0 until w) {
                pixels[offset + x] = if (matrix.get(x, y)) darkColor else lightColor
            }
        }
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }.getOrNull()

    fun formatDurationHeadline(days: Int, isEn: Boolean): String = when {
        days >= 3650 -> if (isEn) "Lifetime VIP" else "VIP Trọn đời"
        days % 365 == 0 && days >= 365 -> {
            val yrs = days / 365
            if (isEn) "$yrs Year${if (yrs > 1) "s" else ""} VIP" else "$yrs năm VIP"
        }
        days % 30 == 0 && days >= 30 -> {
            val mos = days / 30
            if (isEn) "$mos Month${if (mos > 1) "s" else ""} VIP" else "$mos tháng VIP"
        }
        else -> if (isEn) "$days Days VIP" else "$days ngày VIP"
    }

    private fun formatGiftExpiry(ms: Long): String {
        if (ms <= 0L) return "—"
        return runCatching {
            Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().format(GIFT_DATE_FMT)
        }.getOrDefault("—")
    }

    fun renderGiftCardBitmap(
        qrPayload: String,
        code: String,
        durationDays: Int,
        usedCount: Int,
        maxUses: Int,
        expiresAtMs: Long,
        note: String?,
        finish: GiftCardFinish,
        isEn: Boolean
    ): Bitmap? = runCatching {
        val w = 900
        val h = 1320
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val divY = 640f

        val cardPath = Path().apply {
            addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), 64f, 64f, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(cardPath)

        // Base satin gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                finish.bgStart, finish.bgEnd, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Soft corner sheens
        val topSheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.85f, h * 0.08f, w * 0.85f,
                finish.sheenColor, Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), topSheen)

        val bottomSheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.15f, h * 0.92f, w * 0.72f,
                finish.sheenColor, Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bottomSheen)

        // Top Header: Tally rounded mark + wordmark | Gift Card
        drawTallyMark(canvas, 64f, 60f, 56f, finish)

        val wordmarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = finish.inkColor
            textSize = 32f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText("Tally", 136f, 99f, wordmarkPaint)

        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = finish.inkMutedColor
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("Gift Card", w - 64f, 97f, tagPaint)

        // Hero Gift Emblem
        drawGiftEmblem(canvas, w / 2f, 290f, 210f, finish)

        // Title & Duration Headline
        val subTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = finish.inkMutedColor
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            if (isEn) "Tally VIP Gift Card" else "Thẻ quà tặng Tally VIP",
            w / 2f,
            452f,
            subTitlePaint
        )

        val headlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = finish.inkColor
            textSize = 66f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(formatDurationHeadline(durationDays, isEn), w / 2f, 538f, headlinePaint)

        val descText = note?.trim()?.takeIf { it.isNotEmpty() }?.let { "“${it.take(56)}”" }
            ?: if (isEn) "Ad-free & auto bank transfer logging" else "Không quảng cáo & tự ghi chuyển khoản"
        val descPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = finish.inkMutedColor
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(descText, w / 2f, 588f, descPaint)

        // Dashed perforation divider
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = finish.dividerColor
            strokeWidth = 3f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(12f, 12f), 0f)
        }
        val dashPath = Path().apply {
            moveTo(64f, divY)
            lineTo(w - 64f, divY)
        }
        canvas.drawPath(dashPath, dashPaint)

        // White QR Card Frame
        val qrBoxSize = 376f
        val qrBoxX = (w - qrBoxSize) / 2f
        val qrBoxY = 696f
        val qrRect = RectF(qrBoxX, qrBoxY, qrBoxX + qrBoxSize, qrBoxY + qrBoxSize)

        val qrFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
            setShadowLayer(22f, 0f, 8f, if (finish == GiftCardFinish.OBSIDIAN) 0x70000000 else 0x1815201B)
        }
        canvas.drawRoundRect(qrRect, 36f, 36f, qrFillPaint)

        val qrBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = finish.qrBorderColor
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        canvas.drawRoundRect(qrRect, 36f, 36f, qrBorderPaint)

        val qrBmp = generateQrBitmap(
            payload = qrPayload,
            sizePx = 440,
            darkColor = finish.qrDarkColor,
            errorCorrection = ErrorCorrectionLevel.H
        )
        if (qrBmp != null) {
            val innerSize = 336f
            val left = qrBoxX + (qrBoxSize - innerSize) / 2f
            val top = qrBoxY + (qrBoxSize - innerSize) / 2f
            canvas.drawBitmap(qrBmp, null, RectF(left, top, left + innerSize, top + innerSize), Paint(Paint.FILTER_BITMAP_FLAG))
            qrBmp.recycle()
        }

        // Redemption code box
        val codeW = 580f
        val codeH = 82f
        val codeX = (w - codeW) / 2f
        val codeY = 1112f
        val codeRect = RectF(codeX, codeY, codeX + codeW, codeY + codeH)
        canvas.drawRoundRect(codeRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = finish.codeBgColor
            style = Paint.Style.FILL
        })
        canvas.drawRoundRect(codeRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = finish.dividerColor
            strokeWidth = 1.5f
            style = Paint.Style.STROKE
        })

        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = finish.inkColor
            textSize = 38f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val codeBaseline = codeY + codeH / 2f - (codePaint.descent() + codePaint.ascent()) / 2f
        canvas.drawText(code, w / 2f, codeBaseline, codePaint)

        // Quiet instructions & expiry metadata
        val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = finish.inkMutedColor
            textSize = 21f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            if (isEn) "Scan QR with Camera or Zalo to redeem"
            else "Quét QR bằng Camera hoặc Zalo để quy đổi",
            w / 2f,
            1234f,
            hintPaint
        )

        val metaText = if (isEn) {
            "Uses $usedCount/$maxUses  ·  Valid until ${formatGiftExpiry(expiresAtMs)}"
        } else {
            "Lượt $usedCount/$maxUses  ·  Hạn ${formatGiftExpiry(expiresAtMs)}"
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = finish.accentColor
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(metaText, w / 2f, 1272f, metaPaint)

        // Outer hairline border
        canvas.drawRoundRect(
            RectF(1.5f, 1.5f, w - 1.5f, h - 1.5f),
            62.5f, 62.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = finish.borderColor
                strokeWidth = 3f
                style = Paint.Style.STROKE
            }
        )

        canvas.restore()

        // Authentic Apple pass side notches
        val notchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
        canvas.drawCircle(0f, divY, 26f, notchPaint)
        canvas.drawCircle(w.toFloat(), divY, 26f, notchPaint)

        bmp
    }.getOrNull()

    private fun drawTallyMark(canvas: Canvas, x: Float, y: Float, size: Float, finish: GiftCardFinish) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = finish.brandBgColor }
        canvas.drawRoundRect(RectF(x, y, x + size, y + size), size * 0.28f, size * 0.28f, bgPaint)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = finish.brandFgColor
            style = Paint.Style.STROKE
            strokeWidth = size * 0.07f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val pad = size * 0.25f
        canvas.drawRoundRect(
            RectF(x + pad, y + pad * 1.15f, x + size - pad, y + size - pad * 0.95f),
            size * 0.12f, size * 0.12f, strokePaint
        )
        canvas.drawLine(x + size * 0.36f, y + size * 0.19f, x + size * 0.36f, y + size * 0.32f, strokePaint)
        canvas.drawLine(x + size * 0.64f, y + size * 0.19f, x + size * 0.64f, y + size * 0.32f, strokePaint)
        canvas.drawLine(x + size * 0.36f, y + size * 0.68f, x + size * 0.64f, y + size * 0.48f, strokePaint)
    }

    private fun drawGiftEmblem(canvas: Canvas, cx: Float, cy: Float, size: Float, finish: GiftCardFinish) {
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, size * 0.92f,
                finish.sheenColor, Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, size * 0.92f, haloPaint)

        val ribbonShader = LinearGradient(
            cx - size * 0.45f, cy - size * 0.45f,
            cx + size * 0.45f, cy + size * 0.45f,
            finish.accentLightColor, finish.accentColor, Shader.TileMode.CLAMP
        )

        val bodyW = size * 0.66f
        val bodyH = size * 0.44f
        val bodyX = cx - bodyW / 2f
        val bodyY = cy - size * 0.02f
        val bodyRect = RectF(bodyX, bodyY, bodyX + bodyW, bodyY + bodyH)
        canvas.drawRoundRect(bodyRect, size * 0.09f, size * 0.09f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = finish.boxFillColor
        })
        canvas.drawRoundRect(bodyRect, size * 0.09f, size * 0.09f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = finish.accentColor
            style = Paint.Style.STROKE
            strokeWidth = size * 0.028f
        })

        val ribW = size * 0.13f
        val ribPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = ribbonShader }
        canvas.drawRect(cx - ribW / 2f, bodyY + 1f, cx + ribW / 2f, bodyY + bodyH - 1f, ribPaint)

        val lidW = size * 0.78f
        val lidH = size * 0.17f
        val lidX = cx - lidW / 2f
        val lidY = bodyY - lidH + size * 0.02f
        val lidRect = RectF(lidX, lidY, lidX + lidW, lidY + lidH)
        canvas.drawRoundRect(lidRect, size * 0.065f, size * 0.065f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = finish.lidFillColor
        })
        canvas.drawRoundRect(lidRect, size * 0.065f, size * 0.065f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = finish.accentColor
            style = Paint.Style.STROKE
            strokeWidth = size * 0.028f
        })
        canvas.drawRect(cx - ribW / 2f, lidY + 1f, cx + ribW / 2f, lidY + lidH - 1f, ribPaint)

        val bowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = ribbonShader
            style = Paint.Style.STROKE
            strokeWidth = size * 0.065f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val leftLoop = Path().apply {
            moveTo(cx, lidY + size * 0.01f)
            cubicTo(
                cx - size * 0.12f, lidY - size * 0.25f,
                cx - size * 0.34f, lidY - size * 0.18f,
                cx - size * 0.22f, lidY - size * 0.02f
            )
            cubicTo(
                cx - size * 0.14f, lidY + size * 0.03f,
                cx - size * 0.06f, lidY + size * 0.02f,
                cx, lidY + size * 0.01f
            )
        }
        val rightLoop = Path().apply {
            moveTo(cx, lidY + size * 0.01f)
            cubicTo(
                cx + size * 0.12f, lidY - size * 0.25f,
                cx + size * 0.34f, lidY - size * 0.18f,
                cx + size * 0.22f, lidY - size * 0.02f
            )
            cubicTo(
                cx + size * 0.14f, lidY + size * 0.03f,
                cx + size * 0.06f, lidY + size * 0.02f,
                cx, lidY + size * 0.01f
            )
        }
        canvas.drawPath(leftLoop, bowPaint)
        canvas.drawPath(rightLoop, bowPaint)

        canvas.drawCircle(cx, lidY + size * 0.01f, size * 0.065f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = finish.accentColor
        })
    }

    fun decodeQrFromBitmap(bitmap: Bitmap): String? {
        val maxDim = 1280
        val scaled = if (bitmap.width > maxDim || bitmap.height > maxDim) {
            val ratio = maxDim.toFloat() / maxOf(bitmap.width, bitmap.height).toFloat()
            val tw = (bitmap.width * ratio).toInt().coerceAtLeast(1)
            val th = (bitmap.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bitmap, tw, th, true)
        } else {
            bitmap
        }
        val w = scaled.width
        val h = scaled.height
        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)
        val source = RGBLuminanceSource(w, h, pixels)
        return decodeWithFallback(source)
    }

    fun decodeQrFromImageProxy(imageProxy: ImageProxy): String? {
        val plane = imageProxy.planes.firstOrNull() ?: return null
        val buffer = plane.buffer
        val width = imageProxy.width
        val height = imageProxy.height
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride

        val yBytes = ByteArray(width * height)
        if (rowStride == width && pixelStride == 1) {
            buffer.rewind()
            buffer.get(yBytes, 0, yBytes.size.coerceAtMost(buffer.remaining()))
        } else {
            val rowBuffer = ByteArray(rowStride)
            buffer.rewind()
            for (row in 0 until height) {
                val bytesToRead = minOf(rowStride, buffer.remaining())
                if (bytesToRead <= 0) break
                buffer.get(rowBuffer, 0, bytesToRead)
                var colOffset = 0
                val destOffset = row * width
                for (col in 0 until width) {
                    if (colOffset >= bytesToRead) break
                    yBytes[destOffset + col] = rowBuffer[colOffset]
                    colOffset += pixelStride
                }
            }
        }
        val source = PlanarYUVLuminanceSource(
            yBytes,
            width,
            height,
            0,
            0,
            width,
            height,
            false
        )
        return decodeWithFallback(source)
    }

    private fun decodeWithFallback(source: LuminanceSource): String? {
        val reader = MultiFormatReader().apply { setHints(decodeHints) }
        val normal = runCatching {
            reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
        }.getOrNull()
        if (!normal.isNullOrBlank()) return normal
        return runCatching {
            reader.reset()
            reader.decodeWithState(BinaryBitmap(HybridBinarizer(source.invert()))).text
        }.getOrNull()
    }

    fun shareQrBitmap(
        context: Context,
        bitmap: Bitmap,
        code: String,
        durationDays: Int = 0,
        isEn: Boolean = false
    ): Boolean = runCatching {
        val dir = File(context.cacheDir, "shared_qr").apply { mkdirs() }
        val safeCode = code.replace(Regex("[^A-Za-z0-9_-]"), "").ifBlank { "gift" }
        val file = File(dir, "tally-giftcard-$safeCode.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val redeemUrl = com.monii.moneycalendar.domain.model.VipConstants.buildPromoQrPayload(code)
        val shareText = if (durationDays > 0) {
            val durLabel = formatDurationHeadline(durationDays, isEn)
            if (isEn) {
                "Here is your Tally VIP Gift Card ($durLabel). Code: $code\nOpen or download Tally to redeem: $redeemUrl"
            } else {
                "Tặng bạn thẻ quà tặng Tally VIP ($durLabel). Mã: $code\nMở hoặc tải Tally để quy đổi: $redeemUrl"
            }
        } else {
            if (isEn) {
                "Tally VIP Gift Card code: $code\nOpen or download Tally to redeem: $redeemUrl"
            } else {
                "Mã quà tặng Tally VIP: $code\nMở hoặc tải Tally để quy đổi: $redeemUrl"
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, shareText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(
                intent,
                if (isEn) "Share Gift Card" else "Chia sẻ thẻ quà tặng"
            )
        )
        true
    }.getOrDefault(false)
}
