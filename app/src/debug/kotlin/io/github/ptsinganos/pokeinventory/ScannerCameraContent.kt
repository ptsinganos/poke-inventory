@file:Suppress("ktlint:standard:function-naming")

package io.github.ptsinganos.pokeinventory

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import io.github.ptsinganos.pokeinventory.camera.CaptureMeasurement
import io.github.ptsinganos.pokeinventory.imaging.CardCrops
import java.util.Locale

@Composable
internal fun ScannerCameraContent() {
    var enabled by remember { mutableStateOf(false) }
    var manual by remember { mutableIntStateOf(0) }
    var automatic by remember { mutableIntStateOf(0) }
    var latest by remember { mutableStateOf<CardCrops?>(null) }
    var measurement by remember { mutableStateOf<CaptureMeasurement?>(null) }

    Column {
        TextButton(onClick = {
            enabled = !enabled
            latest = null
            measurement = null
            manual = 0
            automatic = 0
        }) {
            Text(if (enabled) "Stop camera diagnostics" else "Start camera diagnostics")
        }
        CameraContent(Modifier.weight(1f)) { crops, result ->
            if (enabled) {
                if (result.manual) manual++ else automatic++
                // Retain only the latest pair. Let the runtime reclaim replaced bitmaps:
                // Compose may still be drawing them when this callback runs.
                latest = crops
                measurement = result
            } else {
                crops.name.recycle()
                crops.setCollector.recycle()
            }
        }
        if (enabled) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 180.dp).verticalScroll(rememberScrollState())
            ) {
                Text("Successful captures — Manual: $manual, Automatic: $automatic")
                measurement?.let {
                    val trigger = if (it.manual) "manual" else "automatic"
                    val milliseconds = String.format(
                        Locale.ROOT,
                        "%.2f",
                        it.processingNanos / 1_000_000.0
                    )
                    Text("Last successful frame ($trigger): $milliseconds ms processing")
                }
                latest?.let {
                    Text("Name crop")
                    Image(
                        it.name.asImageBitmap(),
                        "Name crop",
                        Modifier.fillMaxWidth().heightIn(max = 72.dp)
                    )
                    Text("Set / collector crop")
                    Image(
                        it.setCollector.asImageBitmap(),
                        "Set / collector crop",
                        Modifier.fillMaxWidth().heightIn(max = 72.dp)
                    )
                }
            }
        }
    }
}
