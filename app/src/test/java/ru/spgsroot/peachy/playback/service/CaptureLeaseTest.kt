package ru.spgsroot.peachy.playback.service

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import org.junit.Assert.*
import org.junit.Test

class CaptureLeaseTest {
    @Test fun stoppedBeforeStartDoesNotAttachOrEmit() {
        val lease = CaptureLease()
        lease.close()
        assertFalse(lease.attach { fail("stale recorder attached") })
        lease.emitIfOpen { fail("stale sample delivered") }
    }

    @Test fun lateReadCannotEmitOrInterruptReplacement() {
        val first = CaptureLease()
        val next = CaptureLease()
        var stops = 0
        var emitted = 0
        val resume = CountDownLatch(1)
        assertTrue(first.attach { stops++; resume.countDown() })
        val worker = thread {
            resume.await(2, TimeUnit.SECONDS)
            first.emitIfOpen { emitted++ }
            first.close()
        }
        first.close()
        assertTrue(next.attach { stops++ })
        worker.join(3000)
        assertFalse(worker.isAlive)
        assertEquals(1, stops)
        assertEquals(0, emitted)
        next.emitIfOpen { emitted++ }
        assertEquals(1, emitted)
        next.close()
        assertEquals(2, stops)
    }
}
