package com.example.bgreplace.background

import android.graphics.*
import com.google.mlkit.vision.segmentation.SegmentationMask

class FrameCompositor {

    private val maskPaint = Paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        isAntiAlias = true
        isFilterBitmap = true
    }

    private val defaultPaint = Paint().apply {
        isAntiAlias = true
        isFilterBitmap = true
    }

    // Возвращает Pair<итоговый Bitmap, время compositing в мс>
    fun compose(
        cameraBitmap: Bitmap,
        backgroundBitmap: Bitmap,
        mask: SegmentationMask,
        smoothEdges: Boolean = true
    ): Pair<Bitmap, Long> {
        val startMs = System.currentTimeMillis()

        val width = cameraBitmap.width
        val height = cameraBitmap.height

        val scaledBackground = if (
            backgroundBitmap.width != width || backgroundBitmap.height != height
        ) {
            Bitmap.createScaledBitmap(backgroundBitmap, width, height, true)
        } else {
            backgroundBitmap
        }

        val maskBitmap = buildMaskBitmap(mask, width, height, smoothEdges)

        val foreground = cameraBitmap.copy(Bitmap.Config.ARGB_8888, true)
        val fgCanvas = Canvas(foreground)
        fgCanvas.drawBitmap(maskBitmap, 0f, 0f, maskPaint)

        val result = scaledBackground.copy(Bitmap.Config.ARGB_8888, true)
        val resultCanvas = Canvas(result)
        resultCanvas.drawBitmap(foreground, 0f, 0f, defaultPaint)

        if (scaledBackground !== backgroundBitmap) scaledBackground.recycle()
        maskBitmap.recycle()
        foreground.recycle()

        val compositMs = System.currentTimeMillis() - startMs
        return Pair(result, compositMs)
    }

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

        val pixels = IntArray(maskWidth * maskHeight) {
            val confidence = buffer.float.coerceIn(0f, 1f)
            val alpha = (confidence * 255).toInt()
            (alpha shl 24) or 0x00FFFFFF
        }

        val maskBmp = Bitmap.createBitmap(maskWidth, maskHeight, Bitmap.Config.ARGB_8888)
        maskBmp.setPixels(pixels, 0, maskWidth, 0, 0, maskWidth, maskHeight)

        val scaledMask = Bitmap.createScaledBitmap(maskBmp, targetWidth, targetHeight, smooth)
        maskBmp.recycle()

        if (smooth) {
            val smoothed = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
            val c = Canvas(smoothed)
            val p = Paint().apply {
                maskFilter = BlurMaskFilter(16f, BlurMaskFilter.Blur.NORMAL)
            }
            c.drawBitmap(scaledMask, 0f, 0f, p)
            scaledMask.recycle()
            return smoothed
        }

        return scaledMask
    }
}