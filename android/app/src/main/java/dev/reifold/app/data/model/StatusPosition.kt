package dev.reifold.app.data.model

/**
 * The range a column's position may take. The board writes positions one step
 * apart, so a real project stays near zero; the bound exists so a file that
 * names an extreme number cannot make the repair step wrap, and so an export is
 * always a file this app can read back.
 */
object StatusPosition {
    const val MAX = 1_000_000
}
