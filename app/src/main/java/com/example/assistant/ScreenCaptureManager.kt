package com.example.assistant

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "ScreenCaptureManager"

/**
 * Manages user-approved Android MediaProjection screen sharing sessions.
 * Starts ScreenCaptureService (mediaProjection foregroundServiceType) before
 * obtaining the MediaProjection token to satisfy Android 14+ security requirements.
 */
class ScreenCaptureManager(private val context: Context) {

    private val projectionManager =
        context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    private val _isSharing = MutableStateFlow(false)
    val isSharing: StateFlow<Boolean> = _isSharing.asStateFlow()

    private val _lastCapturedBitmap = MutableStateFlow<Bitmap?>(null)
    val lastCapturedBitmap: StateFlow<Bitmap?> = _lastCapturedBitmap.asStateFlow()

    private val _statusMessage = MutableStateFlow("Screen sharing is off")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    fun createScreenCaptureIntent() = projectionManager.createScreenCaptureIntent()

    fun startSession(resultCode: Int, data: android.content.Intent, onError: (String) -> Unit) {
        ScreenCaptureService.onStopRequested = {
            stopSession()
        }
        ScreenCaptureService.start(context) {
            mainHandler.post {
                try {
                    stopProjectionObjectsOnly()
                    val projection = projectionManager.getMediaProjection(resultCode, data)
                    if (projection == null) {
                        onError("Could not start screen projection.")
                        stopSession()
                        return@post
                    }
                    projection.registerCallback(object : MediaProjection.Callback() {
                        override fun onStop() {
                            mainHandler.post {
                                stopSession()
                            }
                        }
                    }, mainHandler)

                    mediaProjection = projection
                    setupVirtualDisplay(projection)
                    _isSharing.value = true
                    _statusMessage.value = "Screen sharing active — ready to analyze"
                    Log.d(TAG, "MediaProjection session started.")
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to start MediaProjection session", e)
                    onError("Screen sharing error: ${e.localizedMessage}")
                    stopSession()
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun setupVirtualDisplay(projection: MediaProjection) {
        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        windowManager.defaultDisplay.getRealMetrics(metrics)

        // Downscale to keep inline vision payload fast & well under 20MB
        val maxDim = 1280
        val scale = minOf(
            1f,
            maxDim.toFloat() / maxOf(metrics.widthPixels, metrics.heightPixels).coerceAtLeast(1)
        )
        val width = (metrics.widthPixels * scale).toInt().coerceAtLeast(360)
        val height = (metrics.heightPixels * scale).toInt().coerceAtLeast(640)
        val density = metrics.densityDpi

        val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        imageReader = reader
        virtualDisplay = projection.createVirtualDisplay(
            "YesminScreenVision",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            mainHandler
        )
    }

    /**
     * Captures the latest visible frame from the active MediaProjection session.
     */
    fun captureCurrentFrame(): Bitmap? {
        val reader = imageReader ?: return null
        return try {
            val image = reader.acquireLatestImage() ?: return _lastCapturedBitmap.value
            image.use { img ->
                val plane = img.planes[0]
                val buffer = plane.buffer
                val pixelStride = plane.pixelStride
                val rowStride = plane.rowStride
                val rowPadding = rowStride - pixelStride * img.width
                val bitmapWidth = img.width + rowPadding / pixelStride
                val paddedBitmap = Bitmap.createBitmap(
                    bitmapWidth,
                    img.height,
                    Bitmap.Config.ARGB_8888
                )
                paddedBitmap.copyPixelsFromBuffer(buffer)
                val cropped = Bitmap.createBitmap(paddedBitmap, 0, 0, img.width, img.height)
                if (cropped != paddedBitmap) {
                    paddedBitmap.recycle()
                }
                _lastCapturedBitmap.value = cropped
                cropped
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error capturing frame from MediaProjection", e)
            null
        }
    }

    fun setExternalPreviewBitmap(bitmap: Bitmap) {
        _lastCapturedBitmap.value = bitmap
        _statusMessage.value = "Screenshot loaded — ready to analyze"
    }

    private fun stopProjectionObjectsOnly() {
        try {
            virtualDisplay?.release()
        } catch (_: Exception) {
        }
        virtualDisplay = null

        try {
            imageReader?.close()
        } catch (_: Exception) {
        }
        imageReader = null

        try {
            mediaProjection?.stop()
        } catch (_: Exception) {
        }
        mediaProjection = null
    }

    fun stopSession() {
        stopProjectionObjectsOnly()
        ScreenCaptureService.stop(context)
        _isSharing.value = false
        _statusMessage.value = "Screen sharing is off"
    }
}
