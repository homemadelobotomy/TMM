package com.example.bgreplace.camera

import android.content.Context
import androidx.camera.core.*
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.ui.geometry.Size
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.Executors

/**
 * Управляет инициализацией CameraX.
 * Запускает два use case:
 *  - Preview  → отображается в PreviewView
 *  - ImageAnalysis → каждый кадр передаётся в onFrameReady
 *
 * STRATEGY_KEEP_ONLY_LATEST гарантирует, что при занятом анализаторе
 * старые кадры отбрасываются и latency не накапливается.
 */
class CameraManager(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner,
    private val onFrameReady: (ImageProxy) -> Unit
) {

    private val analysisExecutor = Executors.newSingleThreadExecutor()

    private var cameraProvider: ProcessCameraProvider? = null
    private val targetSize = android.util.Size(480 ,640)

    fun start(previewView: PreviewView, useFrontCamera: Boolean = true) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            cameraProvider = cameraProviderFuture.get()
            bindCamera(previewView, useFrontCamera, targetSize)
        }, ContextCompat.getMainExecutor(context))
    }

    fun switchCamera(previewView: PreviewView, useFrontCamera: Boolean) {
        cameraProvider?.let { bindCamera(previewView, useFrontCamera,targetSize) }
    }

    private fun bindCamera(previewView: PreviewView,
                           useFrontCamera: Boolean,
                           targetSize: android.util.Size) {
        val provider = cameraProvider ?: return

        val preview = Preview.Builder().build()
            .also { it.setSurfaceProvider(previewView.surfaceProvider) }
        val resolutionSelector = ResolutionSelector.Builder()
            .setResolutionStrategy(
                ResolutionStrategy(
                    targetSize,
                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                )
            )
            .build()


        val imageAnalysis = ImageAnalysis.Builder()
            .setResolutionSelector(resolutionSelector)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
            .also { analysis ->
                analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                    onFrameReady(imageProxy)
                }
            }

        val cameraSelector = if (useFrontCamera)
            CameraSelector.DEFAULT_FRONT_CAMERA
        else
            CameraSelector.DEFAULT_BACK_CAMERA

        try {
            provider.unbindAll()
            provider.bindToLifecycle(lifecycleOwner, cameraSelector, preview, imageAnalysis)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun shutdown() {
        analysisExecutor.shutdown()
    }
}
