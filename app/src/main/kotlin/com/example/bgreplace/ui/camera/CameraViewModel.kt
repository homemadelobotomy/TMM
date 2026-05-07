package com.example.bgreplace.ui.camera

import android.app.Application
import android.graphics.Bitmap
import androidx.camera.core.ImageProxy
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.bgreplace.background.BackgroundVideoPlayer
import com.example.bgreplace.background.FrameCompositor
import com.example.bgreplace.model.BackgroundSource
import com.example.bgreplace.model.TrackedPerson
import com.example.bgreplace.segmentation.SegmentationProcessor
import com.example.bgreplace.tracking.CentroidTracker
import com.example.bgreplace.tracking.PersonDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * ViewModel, связывающий все компоненты обработки видеопотока.
 *
 * Жизненный цикл:
 *  onCreate → initialize()
 *  onFrame() вызывается ~30 раз/сек из CameraX ImageAnalysis
 *  onCleared() → освобождаем ресурсы
 *
 * Состояния, наблюдаемые UI:
 *  composedFrame — итоговый Bitmap для отображения
 *  trackedPersons — список обнаруженных и отслеживаемых людей
 *  selectedBackground — текущий выбранный видеофон
 *  isProcessing — флаг занятости обработчика (защита от перегрузки)
 */
class CameraViewModel(application: Application) : AndroidViewModel(application) {

    // --- UI State ---
    private val _composedFrame = MutableStateFlow<Bitmap?>(null)
    val composedFrame: StateFlow<Bitmap?> = _composedFrame.asStateFlow()

    private val _trackedPersons = MutableStateFlow<List<TrackedPerson>>(emptyList())
    val trackedPersons: StateFlow<List<TrackedPerson>> = _trackedPersons.asStateFlow()

    private val _selectedBackground = MutableStateFlow(BackgroundSource.VIDEO_1)
    val selectedBackground: StateFlow<BackgroundSource> = _selectedBackground.asStateFlow()
    private val _useFrontCamera = MutableStateFlow(true)
    val useFrontCamera: StateFlow<Boolean> = _useFrontCamera.asStateFlow()
    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    // --- Processing components ---
    private val segmentationProcessor = SegmentationProcessor()
    private val personDetector = PersonDetector(application)
    private val centroidTracker = CentroidTracker()
    private val compositor = FrameCompositor()
    val videoPlayer = BackgroundVideoPlayer(application)

    // Флаг для предотвращения перегрузки — если предыдущий кадр ещё обрабатывается,
    // новый пропускаем (CameraX с STRATEGY_KEEP_ONLY_LATEST уже обеспечивает это,
    // но дополнительная защита не помешает)
    @Volatile
    private var isProcessing = false

    fun toggleCamera() {
        _useFrontCamera.value = !_useFrontCamera.value
    }
    fun initialize() {
        viewModelScope.launch(Dispatchers.Main) {
            personDetector.initialize()
            videoPlayer.initialize()
            _isInitialized.value = true
        }
    }

    /**
     * Главная точка обработки кадра.
     * Вызывается из CameraX ImageAnalysis на фоновом потоке.
     */
    fun onFrame(imageProxy: ImageProxy) {
        if (isProcessing) {
            imageProxy.close()
            return
        }
        isProcessing = true

        // Снимаем Bitmap до передачи в сегментатор (ImageProxy содержит RGBA_8888)
        val cameraBitmap = imageProxy.toBitmap()

        // 1. Детекция и трекинг людей (синхронно, быстро)
//        viewModelScope.launch(Dispatchers.Default) {
//            val detections = personDetector.detect(cameraBitmap)
//            val tracked = centroidTracker.update(detections)
//            _trackedPersons.value = tracked
//        }

        // 2. Сегментация (асинхронно, ML Kit)
        segmentationProcessor.process(imageProxy) { mask, frame ->
            viewModelScope.launch(Dispatchers.Default) {
                val bgBitmap = videoPlayer.getCurrentFrameBitmap(frame.width, frame.height)
                val result = compositor.compose(frame, bgBitmap, mask)

                withContext(Dispatchers.Main) {
                    // Освобождаем предыдущий Bitmap перед заменой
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
    }

    override fun onCleared() {
        super.onCleared()
        segmentationProcessor.close()
        personDetector.close()
        videoPlayer.release()
        centroidTracker.reset()
    }
}
