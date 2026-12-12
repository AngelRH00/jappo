package dev.jappo.domain

data class AxisBasis(val up: Direction, val right: Direction) {
    init {
        require(cardinal(up) && cardinal(right) && up.x * right.x + up.y * right.y == 0)
    }

    fun map(x: Int, y: Int) = Direction(x * right.x + y * right.y, -(x * up.x + y * up.y))
}

fun cardinal(d: Direction) = kotlin.math.abs(d.x) + kotlin.math.abs(d.y) == 1

data class ControlProfile(
    val route: String,
    val dpad: AxisBasis,
    val left: AxisBasis,
    val right: AxisBasis,
) {
    fun encode(): String =
        (listOf(route) +
                listOf(dpad, left, right).flatMap {
                    listOf(it.up.x, it.up.y, it.right.x, it.right.y).map(Int::toString)
                })
            .joinToString(",")

    companion object {
        fun decode(value: String?): ControlProfile? =
            runCatching {
                    val p = requireNotNull(value).split(",")
                    require(p.size == 13 && p[0] in listOf("key", "hat"))
                    fun basis(i: Int) =
                        AxisBasis(
                            Direction(p[i].toInt(), p[i + 1].toInt()),
                            Direction(p[i + 2].toInt(), p[i + 3].toInt()),
                        )
                    ControlProfile(p[0], basis(1), basis(5), basis(9))
                }
                .getOrNull()
    }
}

data class ControlCalibration(
    val rotation: Int,
    val samples: List<Direction> = emptyList(),
    val route: String? = null,
) {
    val step
        get() = samples.size

    val prompt
        get() =
            listOf(
                    "D-pad: press UP",
                    "D-pad: press RIGHT",
                    "Left stick: push UP",
                    "Left stick: push RIGHT",
                    "Right stick: push UP",
                    "Right stick: push RIGHT",
                )
                .getOrElse(step) { "Complete" }

    fun accept(source: String, direction: Direction): ControlCalibration {
        if (step >= 6 || !cardinal(direction)) return this
        val expected =
            when {
                step < 2 -> source in listOf("key", "hat") && (route == null || route == source)
                step < 4 -> source == "left"
                else -> source == "right"
            }
        if (
            !expected ||
                (step % 2 == 1 &&
                    samples.last().let { it.x * direction.x + it.y * direction.y != 0 })
        )
            return this
        return copy(samples = samples + direction, route = route ?: source)
    }

    fun profile(): ControlProfile? =
        if (step != 6) null
        else
            ControlProfile(
                requireNotNull(route),
                AxisBasis(samples[0], samples[1]),
                AxisBasis(samples[2], samples[3]),
                AxisBasis(samples[4], samples[5]),
            )
}
