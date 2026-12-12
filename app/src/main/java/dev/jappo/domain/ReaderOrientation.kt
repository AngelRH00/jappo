package dev.jappo.domain

enum class ReaderFacing {
    PORTRAIT,
    LANDSCAPE,
    REVERSE_PORTRAIT,
    REVERSE_LANDSCAPE,
}

fun facingForDisplay(naturalWidth: Int, naturalHeight: Int, rotation: Int): ReaderFacing {
    require(naturalWidth > 0 && naturalHeight > 0 && rotation in 0..3)
    val portraitNatural = naturalHeight >= naturalWidth
    return if (portraitNatural)
        listOf(
            ReaderFacing.PORTRAIT,
            ReaderFacing.LANDSCAPE,
            ReaderFacing.REVERSE_PORTRAIT,
            ReaderFacing.REVERSE_LANDSCAPE,
        )[rotation]
    else
        listOf(
            ReaderFacing.LANDSCAPE,
            ReaderFacing.PORTRAIT,
            ReaderFacing.REVERSE_LANDSCAPE,
            ReaderFacing.REVERSE_PORTRAIT,
        )[rotation]
}
