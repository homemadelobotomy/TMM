package com.example.bgreplace.tracking

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import org.tensorflow.lite.support.image.TensorImage
import org.tensorflow.lite.task.core.BaseOptions
import org.tensorflow.lite.task.vision.detector.Detection
import org.tensorflow.lite.task.vision.detector.ObjectDetector

/**
 * Детектор людей на основе TFLite Object Detection API.
 *
 * Требует наличия файла assets/efficientdet_lite0.tflite
 * Скачать: https://tfhub.dev/tensorflow/lite-model/efficientdet/lite0/detection/metadata/1
 * (файл переименовать в efficientdet_lite0.tflite и положить в app/src/main/assets/)
 *
 * Класс "person" в COCO-датасете имеет индекс 0 и label "person".
 */
class PersonDetector(private val context: Context) {

    private var detector: ObjectDetector? = null
    private val modelFile = "efficientdet_lite0.tflite"

    // Минимальная уверенность для детекции
    private val scoreThreshold = 0.5f
    private val maxResults = 10

    fun initialize() {
        try {
            val baseOptions = BaseOptions.builder()
                .setNumThreads(4)
                .build()

            val options = ObjectDetector.ObjectDetectorOptions.builder()
                .setBaseOptions(baseOptions)
                .setScoreThreshold(scoreThreshold)
                .setMaxResults(maxResults)
                .build()

            detector = ObjectDetector.createFromFileAndOptions(
                context,
                modelFile,
                options
            )
        } catch (e: Exception) {
            // Если модель не найдена — детектор работает в fallback-режиме
            // (трекинг отключён, сегментация продолжает работать)
            e.printStackTrace()
            detector = null
        }
    }

    /**
     * Возвращает нормализованные bounding boxes [0..1] для обнаруженных людей.
     */
    fun detect(bitmap: Bitmap): List<DetectionResult> {
        val currentDetector = detector ?: return emptyList()

        return try {
            val tensorImage = TensorImage.fromBitmap(bitmap)
            val results: List<Detection> = currentDetector.detect(tensorImage)

            results
                .filter { detection ->
                    detection.categories.any { it.label.equals("person", ignoreCase = true) }
                }
                .map { detection ->
                    val score = detection.categories
                        .firstOrNull { it.label.equals("person", ignoreCase = true) }
                        ?.score ?: 0f

                    // Нормализуем координаты относительно размера изображения
                    val normalizedBox = RectF(
                        detection.boundingBox.left / bitmap.width,
                        detection.boundingBox.top / bitmap.height,
                        detection.boundingBox.right / bitmap.width,
                        detection.boundingBox.bottom / bitmap.height
                    )
                    DetectionResult(normalizedBox, score)
                }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    fun close() {
        detector?.close()
    }
}

data class DetectionResult(
    val boundingBox: RectF,
    val confidence: Float
)
