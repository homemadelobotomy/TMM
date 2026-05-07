package com.example.bgreplace.tracking

import android.graphics.RectF
import com.example.bgreplace.model.TrackedPerson

/**
 * Простой трекер людей между кадрами на основе IoU (Intersection over Union).
 *
 * Алгоритм:
 * 1. Если трекеров нет — регистрируем все новые детекции.
 * 2. Для каждого существующего трека ищем детекцию с максимальным IoU.
 * 3. Если IoU > порога — обновляем трек.
 * 4. Несовпавшие детекции → новые треки.
 * 5. Несовпавшие треки → счётчик пропусков ++.
 * 6. Треки с пропусками > maxDisappeared → удаляем.
 *
 * Такого подхода достаточно для учебного проекта при небольшом
 * количестве людей в кадре (до ~5-7 человек).
 */
class CentroidTracker(
    private val maxDisappeared: Int = 15,
    private val iouThreshold: Float = 0.3f
) {
    private var nextId = 0
    private val tracks = mutableMapOf<Int, TrackState>()

    private data class TrackState(
        var bbox: RectF,
        var disappeared: Int = 0,
        var confidence: Float = 1f
    )

    /**
     * Обновляет состояние трекера по новому списку детекций.
     * @return список TrackedPerson с актуальными ID и bbox'ами
     */
    fun update(detections: List<DetectionResult>): List<TrackedPerson> {

        // Случай 1: нет детекций — увеличиваем счётчик пропусков
        if (detections.isEmpty()) {
            val toRemove = mutableListOf<Int>()
            tracks.forEach { (id, state) ->
                state.disappeared++
                if (state.disappeared > maxDisappeared) toRemove.add(id)
            }
            toRemove.forEach { tracks.remove(it) }
            return buildResult()
        }

        // Случай 2: нет треков — регистрируем все детекции
        if (tracks.isEmpty()) {
            detections.forEach { register(it) }
            return buildResult()
        }

        // Случай 3: матчинг существующих треков и новых детекций по IoU
        val trackIds = tracks.keys.toList()
        val matched = BooleanArray(detections.size) { false }

        trackIds.forEach { id ->
            val state = tracks[id] ?: return@forEach
            var bestIou = iouThreshold
            var bestDetectionIdx = -1

            detections.forEachIndexed { idx, detection ->
                if (!matched[idx]) {
                    val iou = computeIoU(state.bbox, detection.boundingBox)
                    if (iou > bestIou) {
                        bestIou = iou
                        bestDetectionIdx = idx
                    }
                }
            }

            if (bestDetectionIdx >= 0) {
                // Нашли совпадение — обновляем трек
                state.bbox = detections[bestDetectionIdx].boundingBox
                state.confidence = detections[bestDetectionIdx].confidence
                state.disappeared = 0
                matched[bestDetectionIdx] = true
            } else {
                // Не нашли — увеличиваем счётчик пропусков
                state.disappeared++
                if (state.disappeared > maxDisappeared) {
                    tracks.remove(id)
                }
            }
        }

        // Регистрируем несовпавшие детекции как новые треки
        detections.forEachIndexed { idx, detection ->
            if (!matched[idx]) {
                register(detection)
            }
        }

        return buildResult()
    }

    private fun register(detection: DetectionResult) {
        tracks[nextId] = TrackState(
            bbox = RectF(detection.boundingBox),
            confidence = detection.confidence
        )
        nextId++
    }

    private fun buildResult(): List<TrackedPerson> =
        tracks.map { (id, state) ->
            TrackedPerson(
                id = id,
                bbox = RectF(state.bbox),
                confidence = state.confidence
            )
        }

    /**
     * Вычисляет IoU (Intersection over Union) двух прямоугольников.
     * Значение от 0 (нет пересечения) до 1 (полное совпадение).
     */
    private fun computeIoU(a: RectF, b: RectF): Float {
        val intersectLeft = maxOf(a.left, b.left)
        val intersectTop = maxOf(a.top, b.top)
        val intersectRight = minOf(a.right, b.right)
        val intersectBottom = minOf(a.bottom, b.bottom)

        if (intersectRight <= intersectLeft || intersectBottom <= intersectTop) return 0f

        val intersectArea = (intersectRight - intersectLeft) * (intersectBottom - intersectTop)
        val aArea = a.width() * a.height()
        val bArea = b.width() * b.height()
        val unionArea = aArea + bArea - intersectArea

        return if (unionArea <= 0f) 0f else intersectArea / unionArea
    }

    fun reset() {
        tracks.clear()
        nextId = 0
    }
}
