package dev.reifold.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.reifold.app.core.model.CustomFieldType
import dev.reifold.app.core.model.DefaultStatus
import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.data.local.ReiFoldDatabase
import dev.reifold.app.data.local.RoomTransactor
import dev.reifold.app.data.local.entity.CustomFieldDefinitionEntity
import dev.reifold.app.data.repository.ActivityRecorder
import dev.reifold.app.data.repository.CustomFieldRepository
import dev.reifold.app.data.repository.ProjectRepository
import dev.reifold.app.data.repository.TaskRepository
import dev.reifold.app.data.repository.WorkspaceRepository
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A property is defined once for the project and holds one typed value per task.
 * These tests hold the type down: a number is a number, a select only accepts a
 * choice it offers, and deleting a property leaves no orphan value behind.
 */
@RunWith(AndroidJUnit4::class)
class CustomFieldRepositoryTest {

    private val clock = Clock.fixed(Instant.parse("2026-12-11T02:00:00Z"), ZoneOffset.UTC)

    private lateinit var database: ReiFoldDatabase
    private lateinit var fields: CustomFieldRepository
    private lateinit var projectId: String
    private lateinit var taskId: String

    @Before
    fun setUp() = runBlocking {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            ReiFoldDatabase::class.java,
        ).build()
        val transactor = RoomTransactor(database)
        val activity = ActivityRecorder(
            activityDao = database.activityDao(),
            transactor = transactor,
            clock = clock,
        )
        val workspaces = WorkspaceRepository(
            workspaceDao = database.workspaceDao(),
            personalWorkspaceName = "Personal",
            clock = clock,
        )
        val projects = ProjectRepository(
            projectDao = database.projectDao(),
            taskDao = database.taskDao(),
            activity = activity,
            defaultStatuses = listOf(
                DefaultStatus("To do", StatusCategory.NOT_STARTED),
                DefaultStatus("Done", StatusCategory.DONE),
            ),
            transactor = RoomTransactor(database),
            clock = clock,
        )
        val tasks = TaskRepository(
            taskDao = database.taskDao(),
            projectDao = database.projectDao(),
            activity = activity,
            clock = clock,
        )
        fields = CustomFieldRepository(
            fieldDao = database.customFieldDao(),
            projectDao = database.projectDao(),
            taskDao = database.taskDao(),
            activity = activity,
            clock = clock,
        )
        val workspaceId = workspaces.ensurePersonalWorkspace().id
        projectId = projects.createProject(workspaceId, "Launch").id
        val statusId = projects.observeStatuses(projectId).first().first().id
        taskId = tasks.createTask(projectId, statusId, "Write the brief").id
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun define(
        name: String,
        type: CustomFieldType,
        options: List<String> = emptyList(),
    ): CustomFieldDefinitionEntity = fields.createDefinition(projectId, name, type, options)

    @Test
    fun everyTypeHoldsItsOwnValue() = runBlocking {
        val text = define("Client", CustomFieldType.TEXT)
        val number = define("Budget", CustomFieldType.NUMBER)
        val date = define("Kickoff", CustomFieldType.DATE)
        val single = define("Size", CustomFieldType.SINGLE_SELECT, listOf("Small", "Large"))
        val multi = define("Channels", CustomFieldType.MULTI_SELECT, listOf("Email", "Phone"))
        val flag = define("Approved", CustomFieldType.CHECKBOX)
        val url = define("Brief", CustomFieldType.URL)

        fields.setText(taskId, text.id, "Ada")
        fields.setNumber(taskId, number.id, 1200.0)
        fields.setDate(taskId, date.id, LocalDate.of(2026, 12, 20))
        fields.setSelection(taskId, single.id, setOf("Large"))
        fields.setSelection(taskId, multi.id, setOf("Email", "Phone"))
        fields.setCheckbox(taskId, flag.id, true)
        fields.setUrl(taskId, url.id, "https://example.com/brief")

        val values = fields.observeValues(taskId).first()
        assertEquals(7, values.size)
        assertEquals("Ada", values.single { it.fieldDefinitionId == text.id }.textValue)
        assertEquals(1200.0, values.single { it.fieldDefinitionId == number.id }.numberValue)
        assertEquals(
            LocalDate.of(2026, 12, 20),
            values.single { it.fieldDefinitionId == date.id }.dateValue,
        )
        assertEquals("Large", values.single { it.fieldDefinitionId == single.id }.textValue)
        assertEquals(
            """["Email","Phone"]""",
            values.single { it.fieldDefinitionId == multi.id }.jsonValue,
        )
        assertEquals(true, values.single { it.fieldDefinitionId == flag.id }.booleanValue)
        assertEquals(
            "https://example.com/brief",
            values.single { it.fieldDefinitionId == url.id }.textValue,
        )
    }

    @Test
    fun aValueOfTheWrongTypeIsRefused() = runBlocking {
        val text = define("Client", CustomFieldType.TEXT)

        val refused = runCatching { fields.setNumber(taskId, text.id, 4.0) }.isFailure

        assertTrue(refused)
        assertNull(fields.observeValues(taskId).first().firstOrNull())
    }

    @Test
    fun aLinkNeedsASchemeAndANumberMustParse() = runBlocking {
        val url = define("Brief", CustomFieldType.URL)
        val number = define("Budget", CustomFieldType.NUMBER)

        assertTrue(runCatching { fields.setUrl(taskId, url.id, "example.com") }.isFailure)
        assertTrue(runCatching { fields.setNumber(taskId, number.id, Double.NaN) }.isFailure)
        assertTrue(fields.observeValues(taskId).first().isEmpty())

        fields.setUrl(taskId, url.id, "https://example.com")
        fields.setNumber(taskId, number.id, 3.5)
        assertEquals(2, fields.observeValues(taskId).first().size)
    }

    @Test
    fun aSelectOnlyTakesAChoiceItOffers() = runBlocking {
        val single = define("Size", CustomFieldType.SINGLE_SELECT, listOf("Small", "Large"))

        assertTrue(runCatching { fields.setSelection(taskId, single.id, setOf("Huge")) }.isFailure)
        assertTrue(
            runCatching {
                fields.setSelection(taskId, single.id, setOf("Small", "Large"))
            }.isFailure,
        )

        fields.setSelection(taskId, single.id, setOf("Small"))
        assertEquals(
            "Small",
            fields.observeValues(taskId).first().single().textValue,
        )
    }

    @Test
    fun aSelectNeedsTwoChoicesAndANameIsUnique() = runBlocking {
        assertTrue(
            runCatching {
                define("Size", CustomFieldType.SINGLE_SELECT, listOf("Only"))
            }.isFailure,
        )

        define("Client", CustomFieldType.TEXT)
        assertTrue(runCatching { define("  client ", CustomFieldType.TEXT) }.isFailure)
        assertEquals(1, fields.observeDefinitions(projectId).first().size)
    }

    @Test
    fun clearingAValueRemovesIt() = runBlocking {
        val text = define("Client", CustomFieldType.TEXT)
        fields.setText(taskId, text.id, "Ada")

        fields.clear(taskId, text.id)

        assertTrue(fields.observeValues(taskId).first().isEmpty())
    }

    @Test
    fun aBlankTextIsStoredAsNoValue() = runBlocking {
        val text = define("Client", CustomFieldType.TEXT)

        fields.setText(taskId, text.id, "   ")

        assertTrue(fields.observeValues(taskId).first().isEmpty())
    }

    @Test
    fun deletingAPropertyTakesItsValueOffEveryTask() = runBlocking {
        val text = define("Client", CustomFieldType.TEXT)
        fields.setText(taskId, text.id, "Ada")

        fields.deleteDefinition(text.id)

        assertTrue(fields.observeDefinitions(projectId).first().isEmpty())
        assertTrue(fields.observeValues(taskId).first().isEmpty())
    }
}
