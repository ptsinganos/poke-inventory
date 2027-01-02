package io.github.ptsinganos.pokeinventory.camera

import java.util.concurrent.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class FrameOwnershipTest {
    @Test
    fun closesDeliveredFrameAfterAnalysisAndWhenAlreadyStopped() {
        for (stopped in listOf(false, true)) {
            val frame = TestFrame()
            var analyzed = 0
            frame.analyzeOwnedFrame(shouldSkip = { stopped }) { analyzed++ }
            assertEquals(if (stopped) 0 else 1, analyzed)
            assertEquals(1, frame.closes)
        }
    }

    @Test
    fun closesFrameOnceWhenAnalysisFailsOrIsCanceled() {
        val failures = listOf(IllegalStateException(), CancellationException())
        for (failure in failures) {
            val frame = TestFrame()
            val thrown = assertThrows(failure.javaClass) {
                frame.analyzeOwnedFrame(shouldSkip = { false }) { throw failure }
            }
            assertSame(failure, thrown)
            assertEquals(1, frame.closes)
        }
    }

    private class TestFrame : AutoCloseable {
        var closes = 0

        override fun close() {
            closes++
        }
    }
}
