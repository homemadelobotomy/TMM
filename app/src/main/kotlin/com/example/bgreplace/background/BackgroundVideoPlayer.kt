package com.example.bgreplace.background

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.bgreplace.R
import com.example.bgreplace.model.BackgroundSource

class BackgroundVideoPlayer(private val context: Context) {

    private val videoResources = listOf(
        R.raw.bg_video_1,
        R.raw.bg_video_2,
        R.raw.bg_video_3
    )

    private val players = mutableListOf<ExoPlayer>()
    // SurfaceView для каждого плеера — используем для PixelCopy
    val surfaceViews = mutableListOf<SurfaceView>()

    var currentIndex = 0
        private set

    fun initialize() {
        videoResources.forEach { resId ->
            val surfaceView = SurfaceView(context).apply {
                holder.setFormat(PixelFormat.RGBA_8888)
            }

            val player = ExoPlayer.Builder(context)
                .setLooper(Looper.getMainLooper())
                .build()
                .apply {
                    val uri = Uri.parse("android.resource://${context.packageName}/$resId")
                    setMediaItem(MediaItem.fromUri(uri))
                    repeatMode = Player.REPEAT_MODE_ALL
                    volume = 0f
                    setVideoSurfaceView(surfaceView)
                    prepare()
                }

            players.add(player)
            surfaceViews.add(surfaceView)
        }
        players[0].play()
    }

    fun switchTo(source: BackgroundSource) {
        val newIndex = source.ordinal
        if (newIndex == currentIndex) return
        players[currentIndex].pause()
        currentIndex = newIndex
        players[currentIndex].play()
    }

    /**
     * Снимает текущий кадр активного видео через PixelCopy (API 26+).
     * Если SurfaceView ещё не готов — возвращает цветной fallback.
     */
    fun getCurrentFrameBitmap(width: Int, height: Int): Bitmap {
        val surfaceView = surfaceViews.getOrNull(currentIndex)
        val surface = surfaceView?.holder?.surface

        if (surface == null || !surface.isValid) {
            return fallbackBitmap(width, height)
        }

        return try {
            val bitmap = Bitmap.createBitmap(
                surfaceView.width.takeIf { it > 0 } ?: width,
                surfaceView.height.takeIf { it > 0 } ?: height,
                Bitmap.Config.ARGB_8888
            )
            // PixelCopy — синхронный захват кадра
            val latch = java.util.concurrent.CountDownLatch(1)
            var success = false

            android.view.PixelCopy.request(
                surface,
                bitmap,
                { result ->
                    success = result == android.view.PixelCopy.SUCCESS
                    latch.countDown()
                },
                Handler(Looper.getMainLooper())
            )
            // Ждём максимум 32ms (один кадр при 30fps)
            latch.await(32, java.util.concurrent.TimeUnit.MILLISECONDS)

            if (success) {
                // Масштабируем под размер кадра камеры
                Bitmap.createScaledBitmap(bitmap, width, height, true)
                    .also { if (it !== bitmap) bitmap.recycle() }
            } else {
                bitmap.recycle()
                fallbackBitmap(width, height)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            fallbackBitmap(width, height)
        }
    }

    private fun fallbackBitmap(width: Int, height: Int): Bitmap {
        val color = when (currentIndex) {
            0 -> 0xFF1A237E.toInt()
            1 -> 0xFF1B5E20.toInt()
            else -> 0xFF4A148C.toInt()
        }
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            .also { it.eraseColor(color) }
    }

    fun release() {
        players.forEach { it.release() }
        players.clear()
        surfaceViews.clear()
    }
}