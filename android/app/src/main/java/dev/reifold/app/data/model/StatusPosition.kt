package dev.reifold.app.data.model

/**
 * The range a column's position may take. The board writes positions one step
 * apart, so a real project stays near zero. Files written by another build, and
 * stores an earlier build left behind, can name any number at all; a position
 * outside this range is refused when a file is opened, and the repair numbers a
 * project again before the app can export one.
 */
object StatusPosition {
    const val MAX = 1_000_000
}
