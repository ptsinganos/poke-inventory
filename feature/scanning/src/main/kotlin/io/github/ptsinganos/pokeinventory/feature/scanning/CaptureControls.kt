@file:Suppress("ktlint:standard:function-naming")

package io.github.ptsinganos.pokeinventory.feature.scanning

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

enum class CaptureState { STARTING, READY, UNAVAILABLE, RETRY_CAPTURE, CAPTURED }

@Composable
fun CaptureControls(state: CaptureState, onCapture: () -> Unit, onRestart: () -> Unit) {
    val message = when (state) {
        CaptureState.STARTING -> R.string.camera_starting
        CaptureState.READY -> R.string.camera_setup
        CaptureState.UNAVAILABLE -> R.string.camera_unavailable
        CaptureState.RETRY_CAPTURE -> R.string.camera_retry_capture
        CaptureState.CAPTURED -> R.string.camera_captured
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(message),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        )
        if (state == CaptureState.UNAVAILABLE) {
            Button(onClick = onRestart) { Text(stringResource(R.string.camera_restart)) }
        } else {
            Button(onClick = onCapture, enabled = state != CaptureState.STARTING) {
                Text(stringResource(R.string.camera_capture))
            }
        }
    }
}
