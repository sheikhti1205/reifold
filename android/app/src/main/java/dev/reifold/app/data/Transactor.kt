package dev.reifold.app.data

/**
 * Groups several writes into one, so a change and the activity line that
 * describes it can never disagree.
 */
interface Transactor {
    suspend fun <T> inTransaction(block: suspend () -> T): T
}
