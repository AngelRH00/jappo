package dev.jappo.domain

import kotlin.math.abs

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
        regions.indices.filter { i ->
            regions[i].recognizedLines.any { it.box.vertical() } &&
                regions[i].recognizedLines.all { it.box.vertical() || it.isShortGlyph() }
        }
    val parents = IntArray(regions.size) { it }
    fun root(i: Int): Int {
        var node = i
        while (parents[node] != node) node = parents[node]
        return node
    }
    fun join(a: Int, b: Int) {
        parents[root(b)] = root(a)
    }
    fun edge(i: Int, left: Boolean): Box {
        val boxes = regions[i].recognizedLines.map { it.box }.filter { it.vertical() }
        return if (left) boxes.minBy { it.centerX } else boxes.maxBy { it.centerX }
    }
    // A global x sort interleaves columns from independent panels. Only link mutual neighbors
    // whose line boxes actually align on this row.
    val rightEdges = vertical.associateWith { edge(it, false) }
    val leftEdges = vertical.associateWith { edge(it, true) }
    val leftOf = mutableMapOf<Int, Pair<Int, Float>>()
    val rightOf = mutableMapOf<Int, Pair<Int, Float>>()
    for (a in vertical) for (b in vertical) {
        if (a == b) continue
        val score = neighborScore(leftEdges.getValue(a), rightEdges.getValue(b)) ?: continue
        if (score < (leftOf[a]?.second ?: Float.MAX_VALUE)) leftOf[a] = b to score
        if (score < (rightOf[b]?.second ?: Float.MAX_VALUE)) rightOf[b] = a to score
    }
    for ((a, pair) in leftOf) if (rightOf[pair.first]?.first == a) join(a, pair.first)

    val fragments = mutableSetOf<Int>()
    val verticalSet = vertical.toSet()
    val anchors =
        vertical.flatMap { i ->
            regions[i].recognizedLines.filter { it.box.vertical() }.map { i to it }
        }
    for (i in regions.indices) {
        if (i in verticalSet) continue
        val fragment =
            regions[i].recognizedLines.singleOrNull()?.takeIf { it.isShortGlyph() } ?: continue
        val matches =
            anchors.filter { (_, line) ->
                val gap = fragment.box.top - line.box.bottom
                abs(fragment.box.centerX - line.box.centerX) <= line.box.width * .35f &&
                    fragment.box.width in line.box.width * .55f..line.box.width * 1.5f &&
                    gap in (-line.box.width * .15f)..(line.box.width * .65f)
            }
        if (matches.size == 1) {
            join(matches.single().first, i)
            fragments.add(i)
        }
    }

    return regions.filterIndexed { i, _ -> i !in verticalSet && i !in fragments } +
        (vertical + fragments)
            .groupBy { root(it) }
            .values
            .map { indices ->
                val group = indices.map { regions[it] }
                val columns = mutableListOf<MutableList<TextLine>>()
                for (line in
                    group.flatMap { it.recognizedLines }.sortedByDescending { it.box.centerX }) {
                    val column = columns.lastOrNull()
                    val anchor = column?.firstOrNull()
                    if (
                        anchor != null &&
                            abs(anchor.box.centerX - line.box.centerX) <=
                                minOf(anchor.box.width, line.box.width) * .45f
                    )
                        column.add(line)
                    else columns.add(mutableListOf(line))
                }
                val sorted = columns.map { it.sortedBy { line -> line.box.top } }
                TextRegion(
                    sorted.joinToString("\n") { column ->
                        column.fold("") { text, line ->
                            text +
                                if (text.isEmpty() || line.isShortGlyph()) line.text
                                else "\n" + line.text
                        }
                    },
                    Box(
                        group.minOf { it.box.left },
                        group.minOf { it.box.top },
                        group.maxOf { it.box.right },
                        group.maxOf { it.box.bottom },
                    ),
                    sorted.flatten().map { it.box },
                )
            }
}

private fun TextLine.isShortGlyph() =
    text.length == 1 &&
        text[0] in '\u3000'..'\u9fff' &&
        box.width > 0 &&
        box.height in (box.width * .55f)..(box.width * 1.65f)

private fun neighborScore(a: Box, b: Box): Float? {
    val width = minOf(a.width, b.width)
    val gap = a.left - b.right
    val topDelta = abs(a.top - b.top)
    if (
        a.centerX <= b.centerX ||
            gap !in (-width * .25f)..(width * .8f) ||
            maxOf(a.width, b.width) > width * 1.65f ||
            topDelta > width * .8f ||
            a.yOverlap(b) < minOf(a.height, b.height) * .8f
    )
        return null
    return (abs(gap) + topDelta * .5f) / width
}
