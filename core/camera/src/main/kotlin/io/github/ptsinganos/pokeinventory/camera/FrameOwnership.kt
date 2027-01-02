package io.github.ptsinganos.pokeinventory.camera

/** The analyzer owns each delivered frame, including callbacks queued just before shutdown. */
internal inline fun <T : AutoCloseable> T.analyzeOwnedFrame(
    shouldSkip: () -> Boolean,
    analyze: (T) -> Unit
) {
    try {
        if (!shouldSkip()) analyze(this)
    } finally {
        close()
    }
}
