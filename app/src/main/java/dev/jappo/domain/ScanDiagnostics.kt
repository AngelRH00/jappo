package dev.jappo.domain

class ScanDiagnostics {
    private val counters = linkedMapOf<String, Long>()

    @Synchronized
    fun set(name: String, value: Long) {
        counters[name] = value
    }

    @Synchronized
    fun add(name: String, value: Long = 1) {
        counters[name] = (counters[name] ?: 0) + value
    }

    @Synchronized
    fun report(): String =
        "Jappo capture diagnostics v1\nNo images or recognized text included.\n" +
            counters.entries.joinToString("\n") { "${it.key}: ${it.value}" }

    @Synchronized
    fun clear() {
        counters.clear()
    }
}

class FrameChangeGate {
    private var previous: IntArray? = null
    private var lastRecognition = 0L
    private var key = ""

    fun reset() {
        previous = null
        lastRecognition = 0
        key = ""
    }

    fun shouldRecognize(sample: IntArray, context: String, now: Long, manual: Boolean): Boolean {
        val old = previous
        val changed =
            old == null ||
                old.size != sample.size ||
                key != context ||
                sample.indices.count { kotlin.math.abs(sample[it] - old[it]) > 16 } >
                    sample.size / 500
        if (!manual && !changed && now - lastRecognition < 10000) return false
        previous = sample
        key = context
        lastRecognition = now
        return true
    }
}
