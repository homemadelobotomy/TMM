package com.example.bgreplace.background

import android.graphics.*
import com.google.mlkit.vision.segmentation.SegmentationMask

/**
 * Компонует итоговый кадр из:
 *  - cameraBitmap  — оригинальный кадр с камеры (содержит человека)
 *  - backgroundBitmap — текущий кадр видеофона
 *  - mask — маска сегментации от ML Kit (float confidence per pixel)
 *
 * Алгоритм:
 * 1. Масштабируем фон до размера кадра камеры.
 * 2. Конвертируем float-маску ML Kit в Bitmap с альфа-каналом.
 * 3. Рисуем фон.
 * 4. Применяем маску к кадру камеры через PorterDuff DST_IN.
 * 5. Рисуем замаскированный foreground поверх фона.
 */
class FrameCompositor {

    // Paint для применения маски
    private val maskPaint = Paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        isAntiAlias = true
        isFilterBitmap = true
    }

    // Paint для обычного рисования
    private val defaultPaint = Paint().apply {
        isAntiAlias = true
        isFilterBitmap = true
    }

    /**
     * Основной метод композитинга. Возвращает новый Bitmap.
     *
     * @param cameraBitmap     кадр с камеры (ARGB_8888)
     * @param backgroundBitmap кадр видеофона (любой формат, будет масштабирован)
     * @param mask             маска сегментации от ML Kit
     * @param smoothEdges      сглаживание краёв маски (лёгкое размытие)
     */
    fun compose(
        cameraBitmap: Bitmap,
        backgroundBitmap: Bitmap,
        mask: SegmentationMask,
        smoothEdges: Boolean = true
    ): Bitmap {
        val width = cameraBitmap.width
        val height = cameraBitmap.height

        // 1. Масштабируем фон
        val scaledBackground = if (
            backgroundBitmap.width != width || backgroundBitmap.height != height
        ) {
            Bitmap.createScaledBitmap(backgroundBitmap, width, height, true)
        } else {
            backgroundBitmap
        }

        // 2. Конвертируем маску ML Kit в альфа-Bitmap
        val maskBitmap = buildMaskBitmap(mask, width, height, smoothEdges)

        // 3. Создаём foreground bitmap с применённой маской
        val foreground = cameraBitmap.copy(Bitmap.Config.ARGB_8888, true)
        val fgCanvas = Canvas(foreground)
        fgCanvas.drawBitmap(maskBitmap, 0f, 0f, maskPaint)

        // 4. Финальная композиция: фон + foreground поверх
        val result = scaledBackground.copy(Bitmap.Config.ARGB_8888, true)
        val resultCanvas = Canvas(result)
        resultCanvas.drawBitmap(foreground, 0f, 0f, defaultPaint)

        // Освобождаем промежуточные Bitmap
        if (scaledBackground !== backgroundBitmap) scaledBackground.recycle()
        maskBitmap.recycle()
        foreground.recycle()

        return result
    }

    /**
     * Конвертирует float-буфер маски ML Kit в Bitmap с альфа-каналом.
     * confidence = 1.0 → полностью непрозрачный (человек)
     * confidence = 0.0 → полностью прозрачный (фон)
     */
    private fun buildMaskBitmap(
        mask: SegmentationMask,
        targetWidth: Int,
        targetHeight: Int,
        smooth: Boolean
    ): Bitmap {
        val maskWidth = mask.width
        val maskHeight = mask.height
        val buffer = mask.buffer
        buffer.rewind()

        // Создаём ARGB_8888 Bitmap из маски
        val pixels = IntArray(maskWidth * maskHeight) {
            val confidence = buffer.float.coerceIn(0f, 1f)
            val alpha = (confidence * 255).toInt()
            // Белый с нужной прозрачностью — только альфа важна для DST_IN
            (alpha shl 24) or 0x00FFFFFF
        }

        val maskBmp = Bitmap.createBitmap(maskWidth, maskHeight, Bitmap.Config.ARGB_8888)
        maskBmp.setPixels(pixels, 0, maskWidth, 0, 0, maskWidth, maskHeight)

        // Масштабируем маску до размера кадра
        val scaledMask = Bitmap.createScaledBitmap(maskBmp, targetWidth, targetHeight, smooth)
        maskBmp.recycle()

        // Опциональное сглаживание краёв через BlurMaskFilter
        if (smooth) {
            val smoothed = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
            val c = Canvas(smoothed)
            val p = Paint().apply {
                maskFilter = BlurMaskFilter(4f, BlurMaskFilter.Blur.NORMAL)
            }
            c.drawBitmap(scaledMask, 0f, 0f, p)
            scaledMask.recycle()
            return smoothed
        }

        return scaledMask
    }
}
