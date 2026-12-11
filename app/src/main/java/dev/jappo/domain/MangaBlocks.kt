package dev.jappo.domain

private val Box.width
    get() = right - left
private val Box.height
    get() = bottom - top
private val Box.centerX
    get() = (left + right) / 2f

private fun Box.vertical() = height >= width * 1.65f && width > 0

private fun Box.yOverlap(other: Box) = minOf(bottom, other.bottom) - maxOf(top, other.top)

internal fun mangaBlocks(regions: List<TextRegion>): List<TextRegion> {
    val vertical =
        regions
            .filter {
                it.recognizedLines.isNotEmpty() &&
                    it.recognizedLines.all { line -> line.box.vertical() }
            }
            .sortedByDescending { it.box.right }
    val groups = mutableListOf<MutableList<TextRegion>>()
    for (region in vertical) {
        val group = groups.lastOrNull()
        val neighbor = group?.lastOrNull()
        if (group != null && neighbor != null && neighboringColumns(neighbor, region))
            group.add(region)
        else groups.add(mutableListOf(region))
    }
    return regions.filterNot { it in vertical } +
        groups.map { group ->
            val columns = mutableListOf<MutableList<TextLine>>()
            for (line in
                group.flatMap { it.recognizedLines }.sortedByDescending { it.box.centerX }) {
                val column = columns.lastOrNull()
                val anchor = column?.firstOrNull()
                if (
                    anchor != null &&
                        kotlin.math.abs(anchor.box.centerX - line.box.centerX) <=
                            minOf(anchor.box.width, line.box.width) * .45f
                )
                    column.add(line)
                else columns.add(mutableListOf(line))
            }
            val ordered = columns.flatMap { it.sortedBy { line -> line.box.top } }
            TextRegion(
                ordered.joinToString("\n") { it.text },
                Box(
                    group.minOf { it.box.left },
                    group.minOf { it.box.top },
                    group.maxOf { it.box.right },
                    group.maxOf { it.box.bottom },
                ),
                ordered.map { it.box },
            )
        }
}

private fun neighboringColumns(right: TextRegion, left: TextRegion): Boolean {
    val a = right.recognizedLines.minBy { it.box.centerX }.box
    val b = left.recognizedLines.maxBy { it.box.centerX }.box
    val width = minOf(a.width, b.width)
    val gap = a.left - b.right
    // Merge only adjacent columns of similar glyph size with strongly aligned baselines.
    return gap >= 0f &&
        gap <= width * .8f &&
        maxOf(a.width, b.width) <= width * 1.6f &&
        kotlin.math.abs(a.top - b.top) <= width * .8f &&
        a.yOverlap(b) >= minOf(a.height, b.height) * .8f
}
