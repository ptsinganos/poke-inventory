@file:Suppress("ktlint:standard:function-naming")

package io.github.ptsinganos.pokeinventory

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.ptsinganos.pokeinventory.camera.CameraStatus
import io.github.ptsinganos.pokeinventory.camera.CaptureMeasurement
import io.github.ptsinganos.pokeinventory.camera.FramePoint
import io.github.ptsinganos.pokeinventory.camera.FrameProcessor
import io.github.ptsinganos.pokeinventory.camera.RearCameraSession
import io.github.ptsinganos.pokeinventory.feature.scanning.CaptureControls
import io.github.ptsinganos.pokeinventory.feature.scanning.CaptureState
import io.github.ptsinganos.pokeinventory.imaging.CardCrops
import io.github.ptsinganos.pokeinventory.imaging.CardPreprocessor

@Composable
internal fun CameraContent(
    modifier: Modifier = Modifier,
    onCaptured: (CardCrops, CaptureMeasurement) -> Unit = { crops, _ -> crops.recycle() }
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val captured by rememberUpdatedState(onCaptured)
    val preview = remember(context) { RearCameraSession.createPreview(context) }
    var generation by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf(CaptureState.STARTING) }
    var active by remember { mutableStateOf<RearCameraSession<CardCrops>?>(null) }
    var autoArmed by rememberSaveable { mutableStateOf(true) }

    LifecycleStartEffect(owner, generation) {
        val session = RearCameraSession(
            context,
            owner,
            preview,
            object : FrameProcessor<CardCrops> {
                private val preprocessor = lazy { CardPreprocessor() }

                override fun process(
                    luma: ByteArray,
                    width: Int,
                    height: Int,
                    rotationDegrees: Int,
                    shouldCapture: (List<FramePoint>?) -> Boolean
                ): CardCrops? =
                    preprocessor.value.process(luma, width, height, rotationDegrees) { corners ->
                        shouldCapture(corners?.map { FramePoint(it.x.toDouble(), it.y.toDouble()) })
                    }

                override fun close() {
                    if (preprocessor.isInitialized()) preprocessor.value.close()
                }
            },
            onStatus = {
                status = when (it) {
                    CameraStatus.STARTING -> CaptureState.STARTING
                    CameraStatus.READY -> CaptureState.READY
                    CameraStatus.UNAVAILABLE -> CaptureState.UNAVAILABLE
                    CameraStatus.RETRY_CAPTURE -> CaptureState.RETRY_CAPTURE
                    CameraStatus.CAPTURED -> CaptureState.CAPTURED
                }
            },
            onCaptured = { crops, measurement ->
                autoArmed = false
                captured(crops, measurement)
            },
            discard = CardCrops::recycle,
            initiallyAutoArmed = autoArmed,
            onAutoRearmed = { autoArmed = true }
        )
        active = session
        onStopOrDispose {
            active = null
            session.close()
        }
    }

    Column(modifier) {
        AndroidView(
            factory = { preview },
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
        Column(Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState())) {
            CaptureControls(
                state = status,
                onCapture = { active?.requestManual() },
                onRestart = { generation++ }
            )
        }
    }
}

private fun CardCrops.recycle() {
    name.recycle()
    setCollector.recycle()
}
