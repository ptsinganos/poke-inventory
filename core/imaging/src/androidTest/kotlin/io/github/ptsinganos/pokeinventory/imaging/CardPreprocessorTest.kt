package io.github.ptsinganos.pokeinventory.imaging

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CardPreprocessorTest {
    @Test
    fun rotatedSkewedFrameProducesUprightCrops() {
        val expected = floatArrayOf(132f, 62f, 369f, 125f, 312f, 434f, 77f, 386f)
        val upright = renderFixture(expected)
        CardPreprocessor().use { processor ->
            for (rotation in listOf(0, 90, 180, 270)) {
                val raw = Bitmap.createBitmap(
                    upright,
                    0,
                    0,
                    upright.width,
                    upright.height,
                    Matrix().apply { setRotate(-rotation.toFloat()) },
                    false
                )
                try {
                    var calls = 0
                    val crops = processor.process(
                        luma(raw),
                        raw.width,
                        raw.height,
                        rotation
                    ) { corners ->
                        calls++
                        assertNotNull(corners)
                        checkNotNull(corners).forEachIndexed { index, point ->
                            assertEquals(expected[index * 2] / (upright.width - 1), point.x, 0.025f)
                            assertEquals(
                                expected[index * 2 + 1] / (upright.height - 1),
                                point.y,
                                0.025f
                            )
                        }
                        true
                    }
                    assertEquals(1, calls)
                    checkNotNull(crops)
                    try {
                        assertTrue(Color.red(crops.name.getPixel(100, 62)) < 145)
                        assertTrue(Color.red(crops.name.getPixel(480, 62)) > 200)
                        assertTrue(Color.red(crops.setCollector.getPixel(480, 74)) < 110)
                        assertTrue(Color.red(crops.setCollector.getPixel(100, 74)) > 200)
                    } finally {
                        crops.name.recycle()
                        crops.setCollector.recycle()
                    }
                } finally {
                    if (raw !== upright) raw.recycle()
                }
            }
        }
        upright.recycle()
    }

    @Test
    fun observationCanSkipCaptureAndClippedFrameCannotProduceCrops() {
        val visible = renderFixture(floatArrayOf(80f, 65f, 316f, 65f, 316f, 400f, 80f, 400f))
        val clipped = renderFixture(floatArrayOf(-12f, 65f, 224f, 65f, 224f, 400f, -12f, 400f))
        try {
            CardPreprocessor().use { processor ->
                assertNull(
                    processor.process(luma(visible), visible.width, visible.height, 0) {
                        assertNotNull(it)
                        false
                    }
                )
                assertNull(
                    processor.process(luma(clipped), clipped.width, clipped.height, 0) {
                        assertNull(it)
                        true
                    }
                )
            }
        } finally {
            visible.recycle()
            clipped.recycle()
        }
    }

    @Test
    fun callbackFailureLeavesWorkspaceReusableAndCloseIsIdempotent() {
        val bitmap = renderFixture(floatArrayOf(80f, 65f, 316f, 65f, 316f, 400f, 80f, 400f))
        val processor = CardPreprocessor()
        try {
            val frame = luma(bitmap)
            val canceled = java.util.concurrent.CancellationException()
            val failure = assertThrows(java.util.concurrent.CancellationException::class.java) {
                processor.process(frame, bitmap.width, bitmap.height, 0) { throw canceled }
            }
            assertSame(canceled, failure)
            assertNull(
                processor.process(frame, bitmap.width, bitmap.height, 0) {
                    assertNotNull(it)
                    false
                }
            )
            processor.close()
            assertThrows(IllegalStateException::class.java) {
                processor.process(frame, bitmap.width, bitmap.height, 0) { false }
            }
        } finally {
            processor.close()
            bitmap.recycle()
        }
    }

    private fun renderFixture(corners: FloatArray): Bitmap {
        val bitmap = Bitmap.createBitmap(480, 500, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val reference = floatArrayOf(0f, 0f, 630f, 0f, 630f, 880f, 0f, 880f)
        val transform = Matrix()
        check(transform.setPolyToPoly(reference, 0, corners, 0, 4))
        canvas.drawColor(Color.rgb(28, 28, 28))
        canvas.concat(transform)
        paint.color = Color.rgb(225, 225, 225)
        canvas.drawRect(0f, 0f, 630f, 880f, paint)
        paint.color = Color.rgb(100, 100, 100)
        canvas.drawRect(75f, 55f, 220f, 110f, paint)
        paint.color = Color.rgb(55, 55, 55)
        canvas.drawRect(410f, 755f, 570f, 815f, paint)
        return bitmap
    }

    private fun luma(bitmap: Bitmap): ByteArray {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return ByteArray(pixels.size) { Color.red(pixels[it]).toByte() }
    }
}
