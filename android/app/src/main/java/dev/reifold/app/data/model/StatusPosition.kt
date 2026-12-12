package dev.reifold.app.data.model

/**
 * The range a column's position may take. The board writes positions one step
 * apart, so a real project stays near zero. A file may name an extreme number,
 * even one the repair steps past; the range is what the file format accepts, so
 * a position outside it is refused on the way in and never written on the way
 * out.
 */
object StatusPosition {
    const val MAX = 1_000_000
}
