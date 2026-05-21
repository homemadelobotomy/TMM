package com.example.bgreplace.segmentation

import android.graphics.Bitmap
import android.util.Log
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.SegmentationMask
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions

class SegmentationProcessor {

    private val options = SelfieSegmenterOptions.Builder()
        .setDetectorMode(SelfieSegmenterOptions.STREAM_MODE)
        .enableRawSizeMask()
        .build()

    private val segmenter = Segmentation.getClient(options)
    private var frameCounter = 0

    // Колбэк теперь передаёт segmentMs наружу
    fun process(
        imageProxy: ImageProxy,
        onResult: (mask: SegmentationMask, frame: Bitmap, segmentMs: Long) -> Unit
    ) {
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        val rawBitmap = imageProxy.toBitmap()
        val rotationDegrees = imageProxy.imageInfo.rotationDegrees
        val cameraBitmap = rotateBitmap(rawBitmap, rotationDegrees)
        if (cameraBitmap !== rawBitmap) rawBitmap.recycle()

        // Логируем фактическое разрешение раз в 30 кадров
        frameCounter++
        if (frameCounter % 30 == 0) {
            Log.i("PERF_METRICS",
                "ACTUAL_RESOLUTION | w=${cameraBitmap.width} | h=${cameraBitmap.height} | rotation=$rotationDegrees"
            )
        }

        val segmentStartMs = System.currentTimeMillis()

        val inputImage = InputImage.fromMediaImage(mediaImage, rotationDegrees)

        segmenter.process(inputImage)
            .addOnSuccessListener { segmentationResult ->
                val segmentMs = System.currentTimeMillis() - segmentStartMs
                onResult(segmentationResult, cameraBitmap, segmentMs)
            }
            .addOnFailureListener { e ->
                val segmentMs = System.currentTimeMillis() - segmentStartMs
                Log.e("PERF_METRICS", "segment_error | elapsed_ms=$segmentMs | err=${e.message}")
                cameraBitmap.recycle()
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }

    private fun rotateBitmap(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = android.graphics.Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun close() {
        segmenter.close()
    }
}