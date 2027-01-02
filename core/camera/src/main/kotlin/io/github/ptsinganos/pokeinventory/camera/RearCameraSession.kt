package io.github.ptsinganos.pokeinventory.camera

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Surface
import android.view.View
import android.view.WindowManager
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors

data class FramePoint(val x: Double, val y: Double)

/**
 * Borrowed luminance input. The processor must call [shouldCapture] once with the normalized
 * corners (or null), and must not keep the frame buffer after returning.
 */
fun interface FrameProcessor<T : Any> : AutoCloseable {
    fun process(
        luma: ByteArray,
        width: Int,
        height: Int,
        rotationDegrees: Int,
        shouldCapture: (List<FramePoint>?) -> Boolean
    ): T?

    override fun close() = Unit
}

enum class CameraStatus { STARTING, READY, UNAVAILABLE, RETRY_CAPTURE, CAPTURED }

/** Metadata for a successful analysis frame, excluding camera delivery and UI rendering. */
data class CaptureMeasurement(val manual: Boolean, val processingNanos: Long)

/** Owns exactly one preview/analysis pair. Construct and close on the main thread. */
class RearCameraSession<T : Any>(
    context: Context,
    private val owner: LifecycleOwner,
    previewView: View,
    private val processor: FrameProcessor<T>,
    private val onStatus: (CameraStatus) -> Unit,
    private val onCaptured: (T, CaptureMeasurement) -> Unit,
    private val discard: (T) -> Unit,
    initiallyAutoArmed: Boolean,
    private val onAutoRearmed: () -> Unit
) : AutoCloseable {
    private val view = previewView as PreviewView
    private val main = ContextCompat.getMainExecutor(context)
    private val worker = Executors.newSingleThreadExecutor()
    private val coordinator = CaptureCoordinator(initiallyAutoArmed)
    private val selector = CameraSelector.DEFAULT_BACK_CAMERA
    private val displays = context.getSystemService(DisplayManager::class.java)

    @Suppress("DEPRECATION")
    private val display = context.getSystemService(WindowManager::class.java)?.defaultDisplay
    private val rotation = display?.rotation ?: Surface.ROTATION_0
    private val preview = Preview.Builder().setTargetRotation(rotation).build()
    private val analysis = ImageAnalysis.Builder()
        .setTargetRotation(rotation)
        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        .setResolutionSelector(
            ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(
                        android.util.Size(640, 480),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                    )
                ).build()
        ).build()
    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var luma = ByteArray(0)
    private var ready = false

    @Volatile private var closed = false

    private var processingUnavailable = false
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit

        override fun onDisplayRemoved(displayId: Int) = Unit

        override fun onDisplayChanged(displayId: Int) {
            if (!closed && display?.displayId == displayId) {
                val target = displays?.getDisplay(displayId)?.rotation ?: return
                preview.targetRotation = target
                analysis.targetRotation = target
            }
        }
    }

    init {
        onStatus(CameraStatus.STARTING)
        displays?.registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))
        val future = ProcessCameraProvider.getInstance(context.applicationContext)
        future.addListener(
            {
                if (!closed) {
                    try {
                        val available = future.get()
                        provider = available
                        if (available.hasCamera(selector)) {
                            preview.setSurfaceProvider(view.surfaceProvider)
                            analysis.setAnalyzer(worker, ::analyze)
                            val bound = available.bindToLifecycle(
                                owner,
                                selector,
                                preview,
                                analysis
                            )
                            camera = bound
                            bound.cameraInfo.cameraState.observe(owner) { state ->
                                ready = state.type == CameraState.Type.OPEN && state.error == null
                                onStatus(
                                    when {
                                        state.error != null -> CameraStatus.UNAVAILABLE
                                        ready -> CameraStatus.READY
                                        else -> CameraStatus.STARTING
                                    }
                                )
                            }
                        } else {
                            onStatus(CameraStatus.UNAVAILABLE)
                        }
                    } catch (_: ExecutionException) {
                        onStatus(CameraStatus.UNAVAILABLE)
                    } catch (_: androidx.camera.core.CameraInfoUnavailableException) {
                        onStatus(CameraStatus.UNAVAILABLE)
                    } catch (_: RuntimeException) {
                        onStatus(CameraStatus.UNAVAILABLE)
                    }
                }
            },
            main
        )
    }

    fun requestManual() {
        if (ready && !closed) coordinator.requestManual()
    }

    private fun analyze(frame: ImageProxy) {
        frame.analyzeOwnedFrame(shouldSkip = { closed || processingUnavailable }) {
            val manual = coordinator.beginFrame()
            val timestamp = frame.imageInfo.timestamp / 1_000_000L
            try {
                val started = System.nanoTime()
                val crops = processor.process(
                    readLuma(frame),
                    frame.width,
                    frame.height,
                    frame.imageInfo.rotationDegrees
                ) { corners ->
                    val wasArmed = coordinator.armed
                    val selected = !closed && coordinator.shouldCapture(
                        corners?.map { Corner(it.x, it.y) },
                        timestamp,
                        manual
                    )
                    if (!wasArmed && coordinator.armed) {
                        main.execute { if (!closed) onAutoRearmed() }
                    }
                    selected
                }
                if (crops != null) {
                    coordinator.captured()
                    publishCapture(crops, CaptureMeasurement(manual, System.nanoTime() - started))
                } else if (manual) {
                    publish(CameraStatus.RETRY_CAPTURE)
                }
            } catch (_: RuntimeException) {
                coordinator.interruptObservations()
                if (manual) publish(CameraStatus.RETRY_CAPTURE)
            } catch (_: LinkageError) {
                processingUnavailable = true
                publish(CameraStatus.UNAVAILABLE)
            }
        }
    }

    private fun readLuma(frame: ImageProxy): ByteArray {
        val plane = frame.planes[0]
        val buffer = plane.buffer.duplicate()
        val start = buffer.position()
        val width = frame.width
        if (luma.size != width * frame.height) luma = ByteArray(width * frame.height)
        for (y in 0 until frame.height) {
            val row = start + y * plane.rowStride
            if (plane.pixelStride == 1) {
                buffer.position(row)
                buffer.get(luma, y * width, width)
            } else {
                for (x in 0 until width) {
                    luma[y * width + x] = buffer.get(row + x * plane.pixelStride)
                }
            }
        }
        return luma
    }

    private fun publish(status: CameraStatus) {
        main.execute {
            if (!closed) {
                if (status == CameraStatus.UNAVAILABLE) ready = false
                onStatus(status)
            }
        }
    }

    private fun publishCapture(crops: T, measurement: CaptureMeasurement) {
        main.execute {
            if (closed) {
                discard(crops)
            } else {
                onStatus(CameraStatus.CAPTURED)
                onCaptured(crops, measurement)
            }
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        ready = false
        displays?.unregisterDisplayListener(displayListener)
        camera?.cameraInfo?.cameraState?.removeObservers(owner)
        analysis.clearAnalyzer()
        provider?.unbind(preview, analysis)
        preview.setSurfaceProvider(null)
        // Drain any already-dispatched analyzer callback so its finally block still runs.
        worker.execute { processor.close() }
        worker.shutdown()
    }

    companion object {
        fun createPreview(context: Context): View = PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FIT_CENTER
        }
    }
}
