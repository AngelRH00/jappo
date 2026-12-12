package dev.jappo.domain

data class Direction(val x: Int, val y: Int) {
    val step: Int
        get() = if (y != 0) y else x
}

fun orientedDirection(x: Int, y: Int, rotation: Int): Direction =
    when (rotation) {
        1 -> Direction(y, -x)
        2 -> Direction(-x, -y)
        3 -> Direction(-y, x)
        else -> Direction(x, y)
    }

class DirectionRepeatGate {
    private var last = Direction(0, 0)
    private var lastTime = Long.MIN_VALUE

    fun accept(direction: Direction, now: Long): Boolean {
        if (direction.step == 0) return false
        if (direction == last && lastTime != Long.MIN_VALUE && now - lastTime < 220) return false
        last = direction
        lastTime = now
        return true
    }
}
