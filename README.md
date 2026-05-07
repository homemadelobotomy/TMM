# BGReplace — Android приложение

Обнаружение людей, сегментация и замена фона в реальном времени с камеры устройства.

## Возможности

- 🎥 **Замена фона в реальном времени** — через ML Kit Selfie Segmentation
- 👤 **Обнаружение и отслеживание людей** — TFLite EfficientDet + IoU-трекер
- 🖼️ **3 видеофона** — переключение одной кнопкой без задержки
- 📦 Архитектура: MVVM + CameraX + Jetpack Compose

---

## Быстрый старт

### 1. Открыть в Android Studio

```
File → Open → выбрать папку BGReplace
```

Android Studio автоматически синхронизирует Gradle (~2–3 минуты).

### 2. Добавить TFLite-модель (обязательно)

- Скачай: https://tfhub.dev/tensorflow/lite-model/efficientdet/lite0/detection/metadata/1
- Переименуй файл в `efficientdet_lite0.tflite`
- Положи в: `app/src/main/assets/efficientdet_lite0.tflite`

> Без модели приложение запустится, но детекция/трекинг будут отключены.
> Сегментация и замена фона продолжат работать.

### 3. Добавить видеофоны (обязательно)

Положи три MP4-файла в `app/src/main/res/raw/`:
```
bg_video_1.mp4   ← Фон 1 (🌆)
bg_video_2.mp4   ← Фон 2 (🌿)
bg_video_3.mp4   ← Фон 3 (🌌)
```

Рекомендуемый формат: MP4/H.264, разрешение 720×1280 (вертикальное).
Размер файла: до 10 МБ на видео для быстрой установки APK.

### 4. Добавить иконку (опционально)

В Android Studio: `File → New → Image Asset` → создать `ic_launcher`.

### 5. Запустить

Подключи Android-устройство (API 24+) или запусти эмулятор с поддержкой камеры.
Нажми `Run ▶` в Android Studio.

---

## Архитектура

```
CameraX (ImageAnalysis)
        │
        ├──→ SegmentationProcessor (ML Kit STREAM_MODE)
        │           │ foreground mask
        │           ▼
        │     FrameCompositor ←── BackgroundVideoPlayer (ExoPlayer)
        │           │ итоговый Bitmap
        │           ▼
        │       CameraScreen (Compose)
        │
        └──→ PersonDetector (TFLite)
                    │ List<DetectionResult>
                    ▼
              CentroidTracker (IoU matching)
                    │ List<TrackedPerson>
                    ▼
              TrackingOverlay (bbox + ID на Canvas)
```

### Ключевые классы

| Класс | Описание |
|-------|----------|
| `CameraManager` | Инициализация CameraX, Preview + ImageAnalysis |
| `SegmentationProcessor` | ML Kit Selfie Segmentation, STREAM_MODE |
| `PersonDetector` | TFLite EfficientDet, детекция людей |
| `CentroidTracker` | IoU-трекер, стабильные ID между кадрами |
| `FrameCompositor` | Compositing: камера + маска + видеофон |
| `BackgroundVideoPlayer` | ExoPlayer для 3 видеофонов |
| `CameraViewModel` | MVVM ViewModel, связывает все компоненты |
| `CameraScreen` | Compose UI: превью + оверлей + селектор фонов |
| `TrackingOverlay` | Compose Canvas: bbox и ID людей |
| `BackgroundSelector` | Compose: кнопки переключения фонов |

---

## Зависимости

| Библиотека | Версия | Назначение |
|-----------|--------|-----------|
| CameraX | 1.4.2 | Доступ к камере |
| ML Kit Selfie Segmentation | 16.0.0-beta6 | Сегментация человека |
| TFLite Task Vision | 0.4.4 | Детекция объектов |
| Media3 / ExoPlayer | 1.4.1 | Воспроизведение видеофонов |
| Accompanist Permissions | 0.36.0 | Запрос разрешений в Compose |
| Jetpack Compose BOM | 2024.12.01 | UI |

---

## Известные ограничения

1. **Видеофон — цветная заглушка**: `BackgroundVideoPlayer.getCurrentFrameBitmap()`
   возвращает однотонный Bitmap вместо реального кадра видео. Полный захват кадра
   из ExoPlayer требует OpenGL (`GLSurfaceView` + `PixelCopy`). Замена фона
   на сплошной цвет полностью демонстрирует работу сегментации.

2. **Минимальное API**: Android 7.0 (API 24). CameraX и ML Kit работают начиная
   с API 21, но TFLite Task Vision требует API 24.

3. **Производительность**: на слабых устройствах рекомендуется уменьшить
   разрешение входа в `CameraManager` через `setTargetResolution(Size(640, 480))`.

---

## Структура проекта

```
app/src/main/
├── assets/
│   └── efficientdet_lite0.tflite   ← СКАЧАТЬ И ДОБАВИТЬ ВРУЧНУЮ
├── kotlin/com/example/bgreplace/
│   ├── model/                      ← data-классы
│   ├── camera/                     ← CameraX
│   ├── segmentation/               ← ML Kit
│   ├── tracking/                   ← TFLite + трекер
│   ├── background/                 ← ExoPlayer + compositor
│   └── ui/                         ← Compose UI + ViewModel
└── res/
    ├── raw/                        ← ВИДЕОФОНЫ: bg_video_1.mp4 и т.д.
    └── values/
```
