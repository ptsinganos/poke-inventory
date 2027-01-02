package io.github.ptsinganos.pokeinventory.camera

import java.util.concurrent.atomic.AtomicBoolean

internal data class Corner(val x: Double, val y: Double)

/**
 * Manual taps coalesce into one request for the next analyzed frame. All observations and
 * preprocessing calls run on the same analyzer thread, so there is no second capture queue.
 */
internal class CaptureCoordinator(initiallyArmed: Boolean = true) {
    private val manualPending = AtomicBoolean()
    private var anchor: List<Corner>? = null
    private var stableSince = 0L
    private var lastSeen: Long? = null
    private var missingSince: Long? = null
    var armed = initiallyArmed
        private set

    fun requestManual() {
        manualPending.set(true)
    }

    fun beginFrame(): Boolean = manualPending.getAndSet(false)

    fun shouldCapture(corners: List<Corner>?, timeMs: Long, manual: Boolean): Boolean {
        val stable = observe(corners, timeMs)
        return corners != null && (manual || stable)
    }

    internal fun observe(corners: List<Corner>?, timeMs: Long): Boolean {
        if (lastSeen?.let { timeMs - it > MAX_GAP_MS } == true) {
            anchor = null
            missingSince = null
        }
        lastSeen = timeMs
        if (corners == null) {
            anchor = null
            val start = missingSince ?: timeMs.also { missingSince = it }
            if (timeMs - start >= REMOVAL_MS) armed = true
            return false
        }
        missingSince = null
        val reference = anchor
        if (reference == null || reference.zip(corners).any { (a, b) ->
                kotlin.math.hypot(a.x - b.x, a.y - b.y) > MAX_DRIFT
            }
        ) {
            anchor = corners
            stableSince = timeMs
        }
        return armed && timeMs - stableSince >= STABLE_MS
    }

    fun captured() {
        armed = false
        interruptObservations()
        manualPending.set(false)
    }

    fun interruptObservations() {
        anchor = null
        missingSince = null
        lastSeen = null
    }

    private companion object {
        const val MAX_DRIFT = 0.025
        const val STABLE_MS = 450L
        const val REMOVAL_MS = 400L
        const val MAX_GAP_MS = 250L
    }
}
