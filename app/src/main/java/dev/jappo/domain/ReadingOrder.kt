package dev.jappo.domain

fun mangaReadingOrder(regions: List<TextRegion>): List<TextRegion> {
    val pending =
        mangaBlocks(regions)
            .sortedWith(compareBy<TextRegion> { it.box.top }.thenByDescending { it.box.right })
            .toMutableList()
    val ordered = mutableListOf<TextRegion>()
    while (pending.isNotEmpty()) {
        val anchor = pending.removeAt(0)
        val row = mutableListOf(anchor)
        val iterator = pending.iterator()
        while (iterator.hasNext()) {
            val candidate = iterator.next()
            val overlap =
                minOf(anchor.box.bottom, candidate.box.bottom) -
                    maxOf(anchor.box.top, candidate.box.top)
            val height =
                minOf(anchor.box.bottom - anchor.box.top, candidate.box.bottom - candidate.box.top)
            if (height > 0 && overlap >= height * .5f) {
                row.add(candidate)
                iterator.remove()
            }
        }
        ordered.addAll(
            row.sortedWith(compareByDescending<TextRegion> { it.box.right }.thenBy { it.box.top })
        )
    }
    return ordered
}
