package com.example.bgreplace.ui.camera

import android.Manifest
import android.graphics.Bitmap
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bgreplace.camera.CameraManager
import com.example.bgreplace.ui.components.BackgroundSelector
import com.example.bgreplace.ui.components.TrackingOverlay
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale

/**
 * Главный экран приложения.
 *
 * Структура (Z-слои снизу вверх):
 *  1. Итоговый Bitmap с заменённым фоном (composedFrame из ViewModel)
 *  2. TrackingOverlay — bbox и ID людей
 *  3. BackgroundSelector — панель выбора фона (внизу экрана)
 *  4. PreviewView скрыт (используется только для инициализации CameraX)
 *
 * Запрос разрешения на камеру обрабатывается через Accompanist Permissions.
 * (добавь зависимость: com.google.accompanist:accompanist-permissions:0.36.0)
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun CameraScreen(
    viewModel: CameraViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val cameraPermission = rememberPermissionState(Manifest.permission.CAMERA)
    val composedFrame by viewModel.composedFrame.collectAsState()
    val trackedPersons by viewModel.trackedPersons.collectAsState()
    val selectedBackground by viewModel.selectedBackground.collectAsState()
    val isInitialized by viewModel.isInitialized.collectAsState()

    val useFrontCamera by viewModel.useFrontCamera.collectAsState()
// Запоминаем ссылку на CameraManager чтобы переключать камеру
    val cameraManagerRef = remember { mutableStateOf<CameraManager?>(null) }
    val previewViewRef = remember { mutableStateOf<PreviewView?>(null) }

    // Инициализируем ViewModel при первом запуске
    LaunchedEffect(Unit) {
        viewModel.initialize()
    }

    // Запрашиваем разрешение при первом запуске
    LaunchedEffect(Unit) {
        if (!cameraPermission.status.isGranted) {
            cameraPermission.launchPermissionRequest()
        }
    }

    when {
        cameraPermission.status.isGranted -> {
            // Основной экран с камерой
            Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {

                // Слой 1: Итоговый скомпонованный кадр
                composedFrame?.let { bitmap ->
                    ComposedFrameView(bitmap = bitmap)
                }

                // Слой 2: Скрытый PreviewView (нужен для CameraX инициализации)
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            alpha = 0f
                            previewViewRef.value = this
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    update = { previewView ->
                        if (isInitialized) {
                            if (cameraManagerRef.value == null) {
                                val manager = CameraManager(
                                    context = context,
                                    lifecycleOwner = lifecycleOwner,
                                    onFrameReady = { imageProxy -> viewModel.onFrame(imageProxy) }
                                )
                                cameraManagerRef.value = manager
                                manager.start(previewView, useFrontCamera)
                            } else {
                                // Переключение камеры без пересоздания
                                cameraManagerRef.value?.switchCamera(previewView, useFrontCamera)
                            }
                        }
                    }
                )
                if (isInitialized) {
                    viewModel.videoPlayer.surfaceViews.forEachIndexed { index, sv ->
                        AndroidView(
                            factory = { sv },
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(0f)
                        )
                    }
                }
                // Слой 3: Tracking overlay (bbox + ID)
                if (trackedPersons.isNotEmpty()) {
                    TrackingOverlay(
                        trackedPersons = trackedPersons,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Индикатор загрузки пока не инициализировано
                if (!isInitialized || composedFrame == null) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = Color.White)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Инициализация...",
                                color = Color.White,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
                // Кнопка переключения камеры
                IconButton(
                    onClick = { viewModel.toggleCamera() },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f)
                    ) {
                        Text(
                            text = "🔄",
                            fontSize = 24.sp,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                // Слой 4: Панель выбора фона (снизу)
                BackgroundSelector(
                    currentBackground = selectedBackground,
                    onBackgroundSelected = { source ->
                        viewModel.switchBackground(source)
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )

                // Счётчик людей (верхний правый угол)
                if (trackedPersons.isNotEmpty()) {
                    PersonCountBadge(
                        count = trackedPersons.size,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(16.dp)
                    )
                }
            }
        }

        cameraPermission.status.shouldShowRationale -> {
            // Показываем объяснение почему нужна камера
            PermissionRationaleScreen(
                onRequestPermission = { cameraPermission.launchPermissionRequest() }
            )
        }

        else -> {
            // Разрешение отклонено
            PermissionDeniedScreen()
        }
    }
}

@Composable
private fun ComposedFrameView(bitmap: Bitmap) {
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = "Кадр с заменённым фоном",
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop
    )
}

@Composable
private fun PersonCountBadge(count: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = "👤 $count",
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            color = Color.White,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun PermissionRationaleScreen(onRequestPermission: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            Text(
                text = "📷",
                fontSize = 48.sp
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Для работы приложения\nнеобходим доступ к камере",
                color = Color.White,
                fontSize = 16.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(onClick = onRequestPermission) {
                Text("Разрешить доступ")
            }
        }
    }
}

@Composable
private fun PermissionDeniedScreen() {
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Доступ к камере запрещён.\nОткройте настройки приложения,\nчтобы выдать разрешение.",
            color = Color.White,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(32.dp)
        )
    }
}
