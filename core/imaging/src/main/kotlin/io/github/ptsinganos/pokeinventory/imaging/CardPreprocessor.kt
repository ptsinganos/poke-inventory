package io.github.ptsinganos.pokeinventory.imaging

import android.graphics.Bitmap
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

data class NormalizedPoint(val x: Float, val y: Float)

/** Independently owned grayscale bitmaps. Release references when no longer needed. */
data class CardCrops(val name: Bitmap, val setCollector: Bitmap)

/**
 * Worker-confined, reusable preprocessing workspace. Call [process] serially off the main
 * thread, then [close] on the same worker after the last frame.
 */
class CardPreprocessor : AutoCloseable {
    private val workspace = if (OpenCVLoader.initLocal()) Workspace() else null
    private var closed = false

    /**
     * Accepts tightly packed luma and clockwise camera rotation metadata. [shouldCapture]
     * receives one observation per valid frame: clockwise corners from top-left in upright,
     * normalized image coordinates, or null. Return true to crop the current frame.
     */
    fun process(
        luma: ByteArray,
        width: Int,
        height: Int,
        rotationDegrees: Int,
        shouldCapture: (List<NormalizedPoint>?) -> Boolean
    ): CardCrops? {
        check(!closed)
        require(width > 0 && height > 0 && luma.size.toLong() == width.toLong() * height)
        val rotation = when (rotationDegrees) {
            0 -> null
            90 -> Core.ROTATE_90_CLOCKWISE
            180 -> Core.ROTATE_180
            270 -> Core.ROTATE_90_COUNTERCLOCKWISE
            else -> error("Expected a quarter-turn rotation")
        }
        val buffers = workspace
        if (buffers == null) {
            shouldCapture(null)
            return null
        }
        return buffers.process(luma, width, height, rotation, shouldCapture)
    }

    override fun close() {
        if (closed) return
        closed = true
        workspace?.close()
    }
}

private class Workspace : AutoCloseable {
    private val raw = Mat()
    private val rotated = Mat()
    private val reduced = Mat()
    private val blurred = Mat()
    private val edges = Mat()
    private val hierarchy = Mat()
    private val contourCurve = MatOfPoint2f()
    private val polygon = MatOfPoint2f()
    private val integerPolygon = MatOfPoint()
    private val source = MatOfPoint2f()
    private val destination = MatOfPoint2f(
        Point(0.0, 0.0),
        Point(CARD_WIDTH - 1.0, 0.0),
        Point(CARD_WIDTH - 1.0, CARD_HEIGHT - 1.0),
        Point(0.0, CARD_HEIGHT - 1.0)
    )
    private val corrected = Mat()
    private val edgeKernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(3.0, 3.0))

    fun process(
        luma: ByteArray,
        width: Int,
        height: Int,
        rotation: Int?,
        shouldCapture: (List<NormalizedPoint>?) -> Boolean
    ): CardCrops? {
        raw.create(height, width, CvType.CV_8UC1)
        raw.put(0, 0, luma)
        val upright = if (rotation == null) {
            raw
        } else {
            Core.rotate(raw, rotated, rotation)
            rotated
        }
        val corners = detect(upright)
        if (!shouldCapture(corners) || corners == null) return null
        return crop(upright, corners)
    }

    private fun detect(upright: Mat): List<NormalizedPoint>? {
        val scale = minOf(1.0, DETECTION_LONG_SIDE / maxOf(upright.cols(), upright.rows()))
        val width = (upright.cols() * scale).roundToInt()
        val height = (upright.rows() * scale).roundToInt()
        if (width < 3 || height < 3) return null
        Imgproc.resize(
            upright,
            reduced,
            Size(width.toDouble(), height.toDouble()),
            0.0,
            0.0,
            Imgproc.INTER_AREA
        )
        Imgproc.GaussianBlur(reduced, blurred, Size(5.0, 5.0), 0.0)
        Imgproc.Canny(blurred, edges, 40.0, 120.0)
        Imgproc.morphologyEx(edges, edges, Imgproc.MORPH_CLOSE, edgeKernel)

        val contours = mutableListOf<MatOfPoint>()
        try {
            Imgproc.findContours(
                edges,
                contours,
                hierarchy,
                Imgproc.RETR_LIST,
                Imgproc.CHAIN_APPROX_SIMPLE
            )
            var bestArea = width.toDouble() * height * 0.08
            var bestCorners: List<Point>? = null
            for (contour in contours) {
                val area = Imgproc.contourArea(contour)
                if (area <= bestArea || area >= width.toDouble() * height * 0.94) continue
                contour.convertTo(contourCurve, CvType.CV_32F)
                Imgproc.approxPolyDP(
                    contourCurve,
                    polygon,
                    0.025 * Imgproc.arcLength(contourCurve, true),
                    true
                )
                if (polygon.total() != 4L) continue
                polygon.convertTo(integerPolygon, CvType.CV_32S)
                if (!Imgproc.isContourConvex(integerPolygon)) continue
                val points = polygon.toArray()
                if (points.any {
                        it.x < 2 || it.x > width - 3 || it.y < 2 || it.y > height - 3
                    }
                ) {
                    continue
                }
                val ordered = orderPortraitCorners(points) ?: continue
                bestArea = area
                bestCorners = ordered
            }
            return bestCorners?.map {
                NormalizedPoint((it.x / (width - 1)).toFloat(), (it.y / (height - 1)).toFloat())
            }
        } finally {
            contours.forEach(Mat::release)
        }
    }

    private fun crop(upright: Mat, corners: List<NormalizedPoint>): CardCrops {
        source.fromList(
            corners.map {
                Point(
                    it.x * (upright.cols() - 1.0),
                    it.y * (upright.rows() - 1.0)
                )
            }
        )
        val transform = Imgproc.getPerspectiveTransform(source, destination)
        try {
            Imgproc.warpPerspective(
                upright,
                corrected,
                transform,
                Size(CARD_WIDTH.toDouble(), CARD_HEIGHT.toDouble())
            )
            val name = copyRegion(NAME_REGION)
            try {
                return CardCrops(name, copyRegion(SET_COLLECTOR_REGION))
            } catch (failure: Throwable) {
                name.recycle()
                throw failure
            }
        } finally {
            transform.release()
        }
    }

    private fun copyRegion(region: Rect): Bitmap {
        val roi = corrected.submat(region)
        try {
            val bitmap = Bitmap.createBitmap(region.width, region.height, Bitmap.Config.ARGB_8888)
            try {
                Utils.matToBitmap(roi, bitmap)
                return bitmap
            } catch (failure: Throwable) {
                bitmap.recycle()
                throw failure
            }
        } finally {
            roi.release()
        }
    }

    override fun close() {
        listOf(
            raw, rotated, reduced, blurred, edges, hierarchy, contourCurve, polygon,
            integerPolygon, source, destination, corrected, edgeKernel
        ).forEach(Mat::release)
    }
}

private fun orderPortraitCorners(points: Array<Point>): List<Point>? {
    val centerX = points.map(Point::x).average()
    val centerY = points.map(Point::y).average()
    val clockwise = points.sortedBy { atan2(it.y - centerY, it.x - centerX) }
    val lengths = clockwise.indices.map { index ->
        val a = clockwise[index]
        val b = clockwise[(index + 1) % 4]
        hypot(a.x - b.x, a.y - b.y)
    }
    val firstPair = lengths[0] + lengths[2]
    val secondPair = lengths[1] + lengths[3]
    val widthToHeight = minOf(firstPair, secondPair) / maxOf(firstPair, secondPair)
    if (widthToHeight !in 0.55..0.87 || lengths.min() < lengths.max() * 0.45) return null

    // The supported setup presents the card top-up. The higher short edge is its top.
    val shortEdge = if (firstPair < secondPair) 0 else 1
    val oppositeEdge = shortEdge + 2
    val top = if (
        clockwise[shortEdge].y + clockwise[shortEdge + 1].y <=
        clockwise[oppositeEdge].y + clockwise[(oppositeEdge + 1) % 4].y
    ) {
        shortEdge
    } else {
        oppositeEdge
    }
    return List(4) { clockwise[(top + it) % 4] }
}

private const val DETECTION_LONG_SIDE = 640.0
private const val CARD_WIDTH = 630
private const val CARD_HEIGHT = 880

// Broad prototype bands, measured in the rectified 63:88 card plane. The full lower
// width covers both left- and right-aligned collector marks. Layout tuning is deferred.
private val NAME_REGION = Rect(25, 20, 580, 124)
private val SET_COLLECTOR_REGION = Rect(25, 712, 580, 148)
