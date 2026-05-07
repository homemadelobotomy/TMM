package com.example.bgreplace.segmentation

import android.graphics.Bitmap
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.SegmentationMask
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions

/**
 * Обёртка над ML Kit Selfie Segmentation.
 *
 * STREAM_MODE оптимизирован для последовательных кадров видеопотока:
 * модель использует информацию из предыдущих кадров для более точной
 * и быстрой сегментации текущего.
 *
 * enableRawSizeMask() — маска возвращается в разрешении входного изображения,
 * а не в уменьшенном виде, что даёт более точное совмещение с кадром.
 */
class SegmentationProcessor {

    private val options = SelfieSegmenterOptions.Builder()
        .setDetectorMode(SelfieSegmenterOptions.STREAM_MODE)
        .enableRawSizeMask()
        .build()

    /**
     * Обрабатывает один кадр.
     * @param imageProxy  кадр из CameraX ImageAnalysis
     * @param onResult    колбэк с маской сегментации (вызывается асинхронно)
     *
     * ВАЖНО: ImageProxy закрывается внутри этого метода в addOnCompleteListener.
     * Не закрывай его снаружи.
     */
    fun process(
        imageProxy: ImageProxy,
        onResult: (mask: SegmentationMask, frame: Bitmap) -> Unit
    ) {
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        // Снимаем Bitmap пока ImageProxy открыт
        val rawBitmap = imageProxy.toBitmap()
        val rotationDegrees = imageProxy.imageInfo.rotationDegrees
        val cameraBitmap = rotateBitmap(rawBitmap, rotationDegrees)
        if (cameraBitmap !== rawBitmap) rawBitmap.recycle()

        val inputImage = InputImage.fromMediaImage(
            mediaImage,
            imageProxy.imageInfo.rotationDegrees
        )

        segmenter.process(inputImage)
            .addOnSuccessListener { segmentationResult ->
                onResult(segmentationResult, cameraBitmap)
            }
            .addOnFailureListener { e ->
                e.printStackTrace()
                cameraBitmap.recycle()
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }

    private val segmenter = Segmentation.getClient(options)
    private fun rotateBitmap(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = android.graphics.Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
    fun close() {
        segmenter.close()
    }

}
