package dev.reifold.app.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The trash added one nullable column to tasks. Both schemas are exported with
 * every build, so this replays the real version 1 database, applies the migration
 * and lets Room compare the result with the current version 2 schema, where a
 * column, index or foreign key that does not match fails the test.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        ReiFoldDatabase::class.java,
    )

    @Test
    fun aVersionOneTaskSurvivesTheTrashMigration() {
        helper.createDatabase(NAME, 1).apply {
            execSQL(
                "INSERT INTO workspaces (id, kind, name, createdAt, updatedAt) " +
                    "VALUES ('w1', 'PERSONAL', 'Personal', 1, 1)",
            )
            execSQL(
                "INSERT INTO projects " +
                    "(id, workspaceId, name, isStarred, sortKey, createdAt, updatedAt) " +
                    "VALUES ('p1', 'w1', 'Launch', 0, 1.0, 1, 1)",
            )
            execSQL(
                "INSERT INTO project_statuses (id, projectId, name, category, sortOrder) " +
                    "VALUES ('s1', 'p1', 'Backlog', 'NOT_STARTED', 0)",
            )
            execSQL(
                "INSERT INTO tasks " +
                    "(id, workspaceId, projectId, statusId, title, priority, sortKey, " +
                    "createdAt, updatedAt) " +
                    "VALUES ('t1', 'w1', 'p1', 's1', 'Write the brief', 'NONE', 1.0, 1, 1)",
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(NAME, 2, true, ReiFoldDatabase.MIGRATION_1_2)
        helper.closeWhenFinished(migrated)

        migrated.query("SELECT title, deletedAt FROM tasks WHERE id = 't1'").use { cursor ->
            assertEquals(1, cursor.count)
            cursor.moveToFirst()
            assertEquals("Write the brief", cursor.getString(0))
            assertTrue(cursor.isNull(1))
        }
    }

    private companion object {
        const val NAME = "migration-test.db"
    }
}
