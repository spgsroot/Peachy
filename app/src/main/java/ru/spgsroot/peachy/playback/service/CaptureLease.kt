package ru.spgsroot.peachy.playback.service

/** One capture only. The worker owns release; the service may interrupt a blocking read.
 * Never hold this monitor across read(), or cancellation cannot unblock the worker. */
internal class CaptureLease {
    private var closed = false
    private var interruptRead: (() -> Unit)? = null

    @Synchronized
    fun attach(interrupt: () -> Unit): Boolean {
        if (closed) return false
        interruptRead = interrupt
        return true
    }

    @Synchronized
    fun emitIfOpen(emit: () -> Unit) {
        if (!closed) emit()
    }

    @Synchronized
    fun close() {
        closed = true
        val interrupt = interruptRead
        interruptRead = null
        interrupt?.invoke()
    }
}
