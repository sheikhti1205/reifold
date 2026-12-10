package dev.reifold.app.data.local

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The trash added one nullable column to tasks. This builds the real version 1
 * database from the schema the build exports, inserts a task, then opens the store
 * with the migration. Room checks the migrated result against the compiled schema
 * when it opens, so a column, index or foreign key that does not match fails here
 * rather than on the device that already holds the work.
 *
 * The database is built from the exported file rather than through Room's test
 * helper, because that helper reads the same file through a serialization runtime
 * the app does not otherwise ship.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test
    fun aVersionOneTaskSurvivesTheTrashMigration() {
        context.deleteDatabase(NAME)
        val file = context.getDatabasePath(NAME).apply { parentFile?.mkdirs() }

        SQLiteDatabase.openOrCreateDatabase(file, null).use { database ->
            val schema = JSONObject(readSchema()).getJSONObject("database")
            val setup = schema.getJSONArray("setupQueries")
            for (index in 0 until setup.length()) {
                database.execSQL(setup.getString(index))
            }

            val entities = schema.getJSONArray("entities")
            for (index in 0 until entities.length()) {
                val entity = entities.getJSONObject(index)
                val table = entity.getString("tableName")
                database.execSQL(entity.getString("createSql").replace(TABLE, table))
                val indices = entity.optJSONArray("indices") ?: continue
                for (position in 0 until indices.length()) {
                    val sql = indices.getJSONObject(position).getString("createSql")
                    database.execSQL(sql.replace(TABLE, table))
                }
            }

            database.execSQL(
                "INSERT INTO workspaces (id, kind, name, createdAt, updatedAt) " +
                    "VALUES ('w1', 'PERSONAL', 'Personal', 1, 1)",
            )
            database.execSQL(
                "INSERT INTO projects " +
                    "(id, workspaceId, name, isStarred, sortKey, createdAt, updatedAt) " +
                    "VALUES ('p1', 'w1', 'Launch', 0, 1.0, 1, 1)",
            )
            database.execSQL(
                "INSERT INTO project_statuses (id, projectId, name, category, sortOrder) " +
                    "VALUES ('s1', 'p1', 'Backlog', 'NOT_STARTED', 0)",
            )
            database.execSQL(
                "INSERT INTO tasks " +
                    "(id, workspaceId, projectId, statusId, title, priority, sortKey, " +
                    "createdAt, updatedAt) " +
                    "VALUES ('t1', 'w1', 'p1', 's1', 'Write the brief', 'NONE', 1.0, 1, 1)",
            )
            database.version = 1
        }

        val room = Room.databaseBuilder(context, ReiFoldDatabase::class.java, NAME)
            .addMigrations(ReiFoldDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        try {
            val migrated = room.openHelper.writableDatabase
            assertEquals(2, migrated.version)
            migrated.query("SELECT title, deletedAt FROM tasks WHERE id = 't1'").use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                assertEquals("Write the brief", cursor.getString(0))
                assertTrue(cursor.isNull(1))
            }
        } finally {
            room.close()
        }
    }

    private fun readSchema(): String =
        instrumentation.context.assets
            .open("${ReiFoldDatabase::class.java.name}/1.json")
            .bufferedReader()
            .use { it.readText() }

    private companion object {
        const val NAME = "migration-test.db"
        const val TABLE = "\${TABLE_NAME}"
    }
}
