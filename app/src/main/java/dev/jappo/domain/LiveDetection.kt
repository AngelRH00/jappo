package dev.jappo.domain

class LiveDetection(private val emptyTolerance: Int = 2) {
    var current: Scan? = null
        private set

    private var emptyCount = 0

    fun update(next: Scan, manual: Boolean = false): Scan? {
        if (next.regions.isEmpty() && !manual && current?.regions?.isNotEmpty() == true) {
            emptyCount++
            if (emptyCount < emptyTolerance) return current
        } else emptyCount = 0
        val previous = current
        if (
            !manual &&
                previous != null &&
                previous.width == next.width &&
                previous.height == next.height &&
                previous.regions == next.regions
        )
            return previous
        current = next
        return current
    }

    fun clear() {
        current = null
        emptyCount = 0
    }
}

enum class ReaderAction(val repeatable: Boolean = false) {
    CAPTURE,
    PREVIOUS(true),
    NEXT(true),
    CONFIRM,
    BACK,
    TOGGLE_HIGHLIGHTS,
    MEDIA_PLAY_PAUSE,
}

fun shouldDispatch(action: ReaderAction, repeatCount: Int): Boolean =
    repeatCount == 0 || action.repeatable

class ConsultationRevision {
    var value = 0L
        private set

    fun change() {
        value++
    }

    fun accepts(expected: Long): Boolean = expected == value
}

internal fun followRegionIndex(regions: List<TextRegion>, previous: TextRegion?): Int {
    val readable = regions.indices.filter { regions[it].text.isNotBlank() }
    if (previous != null) {
        readable
            .filter { regions[it].text == previous.text }
            .minByOrNull {
                val box = regions[it].box
                kotlin.math.abs(box.left - previous.box.left) +
                    kotlin.math.abs(box.top - previous.box.top)
            }
            ?.let {
                return it
            }
    }
    return readable.firstOrNull() ?: -1
}
