package dev.jappo.domain

fun orientedDisplaySize(naturalWidth: Int, naturalHeight: Int, rotation: Int): Pair<Int, Int> {
    require(naturalWidth > 0 && naturalHeight > 0)
    require(rotation in 0..3)
    return if (rotation == 1 || rotation == 3) naturalHeight to naturalWidth
    else naturalWidth to naturalHeight
}
