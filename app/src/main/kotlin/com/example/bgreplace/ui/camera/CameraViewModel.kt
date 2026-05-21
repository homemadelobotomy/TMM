package com.example.bgreplace.ui.camera

import android.app.Application
import android.graphics.Bitmap
import android.util.Log
import androidx.camera.core.ImageProxy
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.bgreplace.background.BackgroundVideoPlayer
import com.example.bgreplace.background.FrameCompositor
import com.example.bgreplace.model.BackgroundSource
import com.example.bgreplace.segmentation.SegmentationProcessor
import com.example.bgreplace.util.PerformanceLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CameraViewModel(application: Application) : AndroidViewModel(application) {

    // --- UI State ---
    private val _composedFrame = MutableStateFlow<Bitmap?>(null)
    val composedFrame: StateFlow<Bitmap?> = _composedFrame.asStateFlow()

    private val _selectedBackground = MutableStateFlow(BackgroundSource.VIDEO_1)
    val selectedBackground: StateFlow<BackgroundSource> = _selectedBackground.asStateFlow()

    private val _useFrontCamera = MutableStateFlow(true)
    val useFrontCamera: StateFlow<Boolean> = _useFrontCamera.asStateFlow()

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    // --- Processing components ---
    private val segmentationProcessor = SegmentationProcessor()
    private val compositor = FrameCompositor()
    val videoPlayer = BackgroundVideoPlayer(application)

    @Volatile
    private var isProcessing = false

    fun toggleCamera() {
        _useFrontCamera.value = !_useFrontCamera.value
        Log.i("PERF_METRICS", "ACTION | switch_camera | cam=${if (_useFrontCamera.value) "FRONT" else "BACK"}")
        PerformanceLogger.reset()
    }

    fun initialize() {
        viewModelScope.launch(Dispatchers.Main) {
            videoPlayer.initialize()
            _isInitialized.value = true
        }
    }

    fun onFrame(imageProxy: ImageProxy) {
        if (isProcessing) {
            imageProxy.close()
            return
        }
        isProcessing = true

        // Колбэк теперь принимает segmentMs
        segmentationProcessor.process(imageProxy) { mask, frame, segmentMs ->
            viewModelScope.launch(Dispatchers.Default) {
                val bgBitmap = videoPlayer.getCurrentFrameBitmap(frame.width, frame.height)

                // compose() возвращает Pair<Bitmap, Long>
                val (result, compositMs) = compositor.compose(frame, bgBitmap, mask)

                PerformanceLogger.logFrame(
                    resolutionW = frame.width,
                    resolutionH = frame.height,
                    segmentMs   = segmentMs,
                    compositMs  = compositMs,
                    blurRadius  = 16,
                    activeVideo = videoPlayer.currentIndex
                )

                withContext(Dispatchers.Main) {
                    _composedFrame.value?.recycle()
                    _composedFrame.value = result
                    isProcessing = false
                }
            }
        }
    }

    fun switchBackground(source: BackgroundSource) {
        _selectedBackground.value = source
        videoPlayer.switchTo(source)
        Log.i("PERF_METRICS", "ACTION | switch_bg | video=${source.ordinal}")
        PerformanceLogger.reset()
    }

    override fun onCleared() {
        super.onCleared()
        segmentationProcessor.close()
        videoPlayer.release()
    }
}