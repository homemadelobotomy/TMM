package com.example.bgreplace.model

/**
 * Три доступных видеофона.
 * Соответствующие файлы должны лежать в res/raw/bg_video_1.mp4 и т.д.
 */
enum class BackgroundSource(val label: String) {
    VIDEO_1("Фон 1"),
    VIDEO_2("Фон 2"),
    VIDEO_3("Фон 3")
}
