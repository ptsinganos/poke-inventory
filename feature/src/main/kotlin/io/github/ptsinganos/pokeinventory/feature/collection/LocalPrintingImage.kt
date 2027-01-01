@file:Suppress("ktlint:standard:function-naming") // Compose UI functions use PascalCase.

package io.github.ptsinganos.pokeinventory.feature.collection

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.ptsinganos.pokeinventory.domain.PrintingId
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun LocalPrintingImage(id: PrintingId, name: String) {
    val context = LocalContext.current.applicationContext
    val height = 80.dp
    val targetHeight = with(LocalDensity.current) { height.roundToPx() }
    // A reused lazy item must never display a previous printing's bitmap.
    val bitmap by key(context, id, targetHeight) {
        produceState<ImageBitmap?>(initialValue = null) {
            value = withContext(Dispatchers.IO) {
                val file = File(context.filesDir, "printing-images/${Uri.encode(id.value)}.image")
                if (file.isFile) decodeThumbnail(file.path, targetHeight) else null
            }
        }
    }
    val modifier = Modifier.fillMaxWidth().height(height)
    val image = bitmap
    if (image == null) {
        Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant) {
            Box(
                modifier = Modifier.heightIn(min = 40.dp).padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    stringResource(R.string.collection_image_unavailable),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    } else {
        Image(image, stringResource(R.string.collection_card_image, name), modifier)
    }
}

private fun decodeThumbnail(path: String, targetHeight: Int): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val maximumDimension = maxOf(bounds.outWidth, bounds.outHeight)
    val options = BitmapFactory.Options().apply { inSampleSize = 1 }
    while (maximumDimension / options.inSampleSize / 2 >= targetHeight) {
        options.inSampleSize *= 2
    }
    return BitmapFactory.decodeFile(path, options)?.asImageBitmap()
}
