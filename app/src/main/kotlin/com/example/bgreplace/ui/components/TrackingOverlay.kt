package com.example.bgreplace.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bgreplace.model.TrackedPerson

/**
 * Compose-компонент: рисует bounding boxes и track ID для каждого
 * обнаруженного человека поверх кадра.
 *
 * Координаты bbox нормализованы [0..1], масштабируются под размер Canvas.
 * Каждому ID соответствует уникальный цвет из палитры.
 */
@Composable
fun TrackingOverlay(
    trackedPersons: List<TrackedPerson>,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = modifier) {
        val canvasWidth = size.width
        val canvasHeight = size.height

        trackedPersons.forEach { person ->
            val color = trackColor(person.id)
            val bbox = person.bbox

            // Масштабируем нормализованные координаты в пиксели Canvas
            val left   = bbox.left   * canvasWidth
            val top    = bbox.top    * canvasHeight
            val right  = bbox.right  * canvasWidth
            val bottom = bbox.bottom * canvasHeight
            val boxWidth  = right - left
            val boxHeight = bottom - top

            // Рисуем bounding box
            drawRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(boxWidth, boxHeight),
                style = Stroke(width = 3.dp.toPx())
            )

            // Подложка под текст для читаемости
            val labelText = "Person #${person.id} (${(person.confidence * 100).toInt()}%)"
            val textLayoutResult = textMeasurer.measure(
                text = labelText,
                style = TextStyle(fontSize = 13.sp)
            )
            val textWidth  = textLayoutResult.size.width.toFloat()
            val textHeight = textLayoutResult.size.height.toFloat()
            val labelTop = maxOf(0f, top - textHeight - 4.dp.toPx())

            drawRect(
                color = color.copy(alpha = 0.75f),
                topLeft = Offset(left, labelTop),
                size = Size(textWidth + 8.dp.toPx(), textHeight + 4.dp.toPx())
            )

            // Текст label
            drawText(
                textMeasurer = textMeasurer,
                text = labelText,
                topLeft = Offset(left + 4.dp.toPx(), labelTop + 2.dp.toPx()),
                style = TextStyle(
                    color = Color.White,
                    fontSize = 13.sp
                )
            )
        }
    }
}

/**
 * Возвращает уникальный цвет для каждого track ID.
 * Используем HSL: разные оттенки при одинаковой насыщенности.
 */
private fun trackColor(id: Int): Color {
    val hue = (id * 137.508f) % 360f  // золотое соотношение для равномерного распределения
    return Color.hsl(hue, saturation = 0.9f, lightness = 0.55f)
}
