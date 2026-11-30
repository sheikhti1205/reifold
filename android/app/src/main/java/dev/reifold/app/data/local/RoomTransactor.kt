package dev.reifold.app.data.local

import androidx.room.RoomDatabase
import androidx.room.withTransaction
import dev.reifold.app.data.Transactor

/** Room's own transaction, so the repositories stay free of database details. */
class RoomTransactor(private val database: RoomDatabase) : Transactor {
    override suspend fun <T> inTransaction(block: suspend () -> T): T =
        database.withTransaction { block() }
}
