package com.example.bgreplace.model

import android.graphics.RectF

/**
 * Представляет одного обнаруженного и отслеживаемого человека в кадре.
 *
 * @param id       Уникальный ID трека (сохраняется между кадрами пока человек в кадре)
 * @param bbox     Bounding box в нормализованных координатах [0..1]
 * @param confidence Уверенность детектора [0..1]
 */
data class TrackedPerson(
    val id: Int,
    val bbox: RectF,
    val confidence: Float = 1f
)
