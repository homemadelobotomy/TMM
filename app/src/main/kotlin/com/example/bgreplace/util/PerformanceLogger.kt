package com.example.bgreplace.util

import android.util.Log
object PerformanceLogger {
    private const val TAG = "PERF_METRICS"

    private var frameCount = 0
    private var totalSegmentMs =0L
    private var totalCompositMs = 0L
    private var totalFrameMs = 0L
    private var reportEveryNFrames = 30
    fun logFrame(
        resolutionW: Int,
        resolutionH: Int,
        segmentMs: Long,
        compositMs: Long,
        blurRadius: Int,
        activeVideo: Int,
    ) {
        val totalMs = segmentMs + compositMs

        // Подробный лог каждого кадра — уровень DEBUG
        Log.d(TAG,
            "frame | " +
                    "res=${resolutionW}x${resolutionH} | " +
                    "segment_ms=$segmentMs | " +
                    "composit_ms=$compositMs | " +
                    "total_ms=$totalMs | " +
                    "blur_r=$blurRadius | " +
                    "video=$activeVideo | "
        )

        // Накапливаем для усреднения
        frameCount++
        totalSegmentMs += segmentMs
        totalCompositMs += compositMs
        totalFrameMs += totalMs

        // Каждые N кадров — сводная строка уровня INFO
        if (frameCount % reportEveryNFrames == 0) {
            val avgSegment = totalSegmentMs / frameCount
            val avgComposit = totalCompositMs / frameCount
            val avgTotal   = totalFrameMs    / frameCount
            val approxFps  = if (avgTotal > 0) 1000f / avgTotal else 0f

            Log.i(TAG,
                "SUMMARY | " +
                        "frames=$frameCount | " +
                        "res=${resolutionW}x${resolutionH} | " +
                        "avg_segment_ms=$avgSegment | " +
                        "avg_composit_ms=$avgComposit | " +
                        "avg_total_ms=$avgTotal | " +
                        "approx_fps=${"%.1f".format(approxFps)} | " +
                        "blur_r=$blurRadius | " +
                        "video=$activeVideo"
            )
        }
    }

    /** Сбросить накопленные счётчики (например, при смене разрешения) */
    fun reset() {
        frameCount = 0
        totalSegmentMs = 0L
        totalCompositMs = 0L
        totalFrameMs = 0L
        Log.i(TAG, "RESET counters")
    }
}