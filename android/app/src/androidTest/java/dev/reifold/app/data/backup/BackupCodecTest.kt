package dev.reifold.app.data.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.reifold.app.core.model.ActivityEventType
import dev.reifold.app.core.model.CustomFieldScope
import dev.reifold.app.core.model.CustomFieldType
import dev.reifold.app.core.model.LayoutType
import dev.reifold.app.core.model.Priority
import dev.reifold.app.core.model.ReminderState
import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.core.model.WorkspaceKind
import dev.reifold.app.data.local.entity.ActivityEventEntity
import dev.reifold.app.data.local.entity.ChecklistItemEntity
import dev.reifold.app.data.local.entity.CustomFieldDefinitionEntity
import dev.reifold.app.data.local.entity.CustomFieldValueEntity
import dev.reifold.app.data.local.entity.FolderEntity
import dev.reifold.app.data.local.entity.ProjectEntity
import dev.reifold.app.data.local.entity.ProjectStatusEntity
import dev.reifold.app.data.local.entity.ReminderEntity
import dev.reifold.app.data.local.entity.SavedViewEntity
import dev.reifold.app.data.local.entity.TagEntity
import dev.reifold.app.data.local.entity.TaskEntity
import dev.reifold.app.data.local.entity.TaskTagEntity
import dev.reifold.app.data.local.entity.WorkspaceEntity
import dev.reifold.app.data.model.CustomFieldOptions
import dev.reifold.app.data.model.StatusPosition
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The backup file must survive a round trip with every field intact, and a file
 * that describes rows it does not contain must be refused rather than half
 * written.
 */
@RunWith(AndroidJUnit4::class)
class BackupCodecTest {

    private val at = Instant.parse("2026-12-11T01:00:00Z")

    private fun fullBackup(): BackupData {
        val workspace = WorkspaceEntity(
            id = "workspace",
            kind = WorkspaceKind.PERSONAL,
            name = "Personal",
            createdAt = at,
            updatedAt = at,
        )
        val folder = FolderEntity(
            id = "folder",
            workspaceId = workspace.id,
            name = "This quarter",
            sortOrder = 0,
            createdAt = at,
            updatedAt = at,
        )
        val project = ProjectEntity(
            id = "project",
            workspaceId = workspace.id,
            name = "Launch",
            description = "Ship it",
            folderId = folder.id,
            isStarred = true,
            sortKey = 1.5,
            createdAt = at,
            updatedAt = at,
        )
        val status = ProjectStatusEntity(
            id = "status",
            projectId = project.id,
            name = "To do",
            category = StatusCategory.NOT_STARTED,
            sortOrder = 0,
        )
        val doneStatus = ProjectStatusEntity(
            id = "done",
            projectId = project.id,
            name = "Done",
            category = StatusCategory.DONE,
            sortOrder = 1,
        )
        val task = TaskEntity(
            id = "task",
            workspaceId = workspace.id,
            projectId = project.id,
            statusId = status.id,
            title = "Write the brief",
            description = "Two pages",
            priority = Priority.HIGH,
            startDate = LocalDate.of(2026, 12, 10),
            plannedDate = LocalDate.of(2026, 12, 11),
            dueDate = LocalDate.of(2026, 12, 12),
            dueTime = LocalTime.of(9, 30),
            timeZoneId = "Asia/Dhaka",
            estimateMinutes = 45,
            sortKey = 2.0,
            createdAt = at,
            updatedAt = at,
        )
        return BackupData(
            exportedAt = at,
            workspaces = listOf(workspace),
            folders = listOf(folder),
            projects = listOf(project),
            statuses = listOf(status, doneStatus),
            tasks = listOf(task),
            checklistItems = listOf(
                ChecklistItemEntity(
                    id = "item",
                    taskId = task.id,
                    title = "Show numbers",
                    createdAt = at,
                    updatedAt = at,
                ),
            ),
            tags = listOf(
                TagEntity(
                    id = "tag",
                    workspaceId = workspace.id,
                    name = "Writing",
                    createdAt = at,
                    updatedAt = at,
                ),
            ),
            taskTags = listOf(TaskTagEntity(taskId = task.id, tagId = "tag")),
            savedViews = listOf(
                SavedViewEntity(
                    id = "view",
                    workspaceId = workspace.id,
                    projectId = project.id,
                    name = "Tasks",
                    layoutType = LayoutType.BOARD,
                    configJson = "{}",
                    createdAt = at,
                    updatedAt = at,
                ),
            ),
            activity = listOf(
                ActivityEventEntity(
                    id = "event",
                    workspaceId = workspace.id,
                    entityType = "task",
                    entityId = task.id,
                    type = ActivityEventType.CREATED,
                    subject = task.title,
                    createdAt = at,
                ),
            ),
            reminders = listOf(
                ReminderEntity(
                    id = "reminder",
                    taskId = task.id,
                    triggerAt = at,
                    state = ReminderState.PENDING,
                    notificationId = 17,
                    createdAt = at,
                    updatedAt = at,
                ),
            ),
        )
    }

    @Test
    fun fullBackupSurvivesRoundTrip() {
        val original = fullBackup()

        val decoded = BackupCodec.decode(BackupCodec.encode(original))

        assertTrue(decoded is BackupDecode.Valid)
        assertEquals(original, (decoded as BackupDecode.Valid).data)
    }

    @Test
    fun aTrashedTaskKeepsItsTrashTime() {
        val original = fullBackup()
        val trashed = original.copy(
            tasks = original.tasks.map { it.copy(deletedAt = at) },
        )

        val decoded = BackupCodec.decode(BackupCodec.encode(trashed))

        assertTrue(decoded is BackupDecode.Valid)
        assertEquals(at, (decoded as BackupDecode.Valid).data.tasks.single().deletedAt)
    }

    @Test
    fun anOlderFileVersionStillOpens() {
        val text = BackupCodec.encode(fullBackup())
            .replace("\"version\":${BackupCodec.VERSION}", "\"version\":2")

        val decoded = BackupCodec.decode(text)

        assertTrue(decoded is BackupDecode.Valid)
        assertNull((decoded as BackupDecode.Valid).data.tasks.single().deletedAt)
    }

    @Test
    fun aFileFromBeforeFoldersStillOpens() {
        val text = BackupCodec.encode(fullBackup())
            .replace("\"version\":${BackupCodec.VERSION}", "\"version\":3")

        val decoded = BackupCodec.decode(text)

        assertTrue(decoded is BackupDecode.Valid)
        val data = (decoded as BackupDecode.Valid).data
        assertTrue(data.folders.isEmpty())
        assertEquals("Launch", data.projects.single().name)
        // The folder did not exist in that version, so the project is ungrouped
        // instead of pointing at a folder that is not in the file.
        assertNull(data.projects.single().folderId)
    }

    @Test
    fun projectInAMissingFolderIsRefused() {
        val broken = fullBackup().copy(folders = emptyList())

        assertEquals(BackupProblem.BrokenReferences, BackupCodec.validate(broken))
    }

    @Test
    fun twoFoldersWithOneNameAreRefused() {
        val original = fullBackup()
        val second = original.folders.first().copy(id = "folder-2", name = "this quarter")

        assertEquals(
            BackupProblem.BrokenReferences,
            BackupCodec.validate(original.copy(folders = original.folders + second)),
        )
    }

    @Test
    fun projectInAnotherWorkspacesFolderIsRefused() {
        val original = fullBackup()
        val otherWorkspace = original.workspaces.first()
            .copy(id = "other", name = "Other", kind = WorkspaceKind.TEAM)
        val otherFolder = original.folders.first().copy(id = "folder-b", workspaceId = "other")
        val broken = original.copy(
            workspaces = original.workspaces + otherWorkspace,
            folders = original.folders + otherFolder,
            projects = original.projects.map { it.copy(folderId = "folder-b") },
        )

        assertEquals(BackupProblem.BrokenReferences, BackupCodec.validate(broken))
    }

    @Test
    fun twoDefaultViewsForOneListAreRefused() {
        val original = fullBackup()
        val first = original.savedViews.first().copy(isDefault = true)
        val second = first.copy(id = "view-2", name = "Board")

        assertEquals(
            BackupProblem.BrokenReferences,
            BackupCodec.validate(original.copy(savedViews = listOf(first, second))),
        )
    }

    @Test
    fun twoTagsWithOneNameAreRefused() {
        val original = fullBackup()
        val second = original.tags.first().copy(id = "tag-2", name = "writing")

        assertEquals(
            BackupProblem.BrokenReferences,
            BackupCodec.validate(original.copy(tags = original.tags + second)),
        )
    }

    @Test
    fun repeatedTagIdIsRefused() {
        val original = fullBackup()
        val second = original.tags.first().copy(name = "Editing")

        assertEquals(
            BackupProblem.BrokenReferences,
            BackupCodec.validate(original.copy(tags = original.tags + second)),
        )
    }

    @Test
    fun repeatedChecklistItemIdIsRefused() {
        val original = fullBackup()
        val second = original.checklistItems.first().copy(title = "Show the total")

        assertEquals(
            BackupProblem.BrokenReferences,
            BackupCodec.validate(original.copy(checklistItems = original.checklistItems + second)),
        )
    }

    @Test
    fun viewOfAnotherWorkspacesProjectIsRefused() {
        val original = fullBackup()
        val otherWorkspace = original.workspaces.first()
            .copy(id = "other", name = "Other", kind = WorkspaceKind.TEAM)
        val broken = original.copy(
            workspaces = original.workspaces + otherWorkspace,
            savedViews = original.savedViews.map { it.copy(workspaceId = "other") },
        )

        assertEquals(BackupProblem.BrokenReferences, BackupCodec.validate(broken))
    }

    @Test
    fun fileWithoutAPersonalWorkspaceIsRefused() {
        val original = fullBackup()
        val team = original.workspaces.first().copy(kind = WorkspaceKind.TEAM)

        assertEquals(
            BackupProblem.BrokenReferences,
            BackupCodec.validate(original.copy(workspaces = listOf(team))),
        )
        assertEquals(
            BackupProblem.BrokenReferences,
            BackupCodec.validate(
                original.copy(workspaces = original.workspaces + original.workspaces.first().copy(id = "second")),
            ),
        )
    }

    @Test
    fun fileThatIsNotABackupIsRefused() {
        assertEquals(
            BackupDecode.Invalid(BackupProblem.NotABackup),
            BackupCodec.decode("""{"hello":"world"}"""),
        )
        assertEquals(
            BackupDecode.Invalid(BackupProblem.NotABackup),
            BackupCodec.decode("not json"),
        )
    }

    @Test
    fun newerFileVersionIsRefused() {
        val text = """{"format":"${BackupCodec.FORMAT}","version":99,"exportedAt":"$at"}"""

        assertEquals(
            BackupDecode.Invalid(BackupProblem.UnsupportedVersion),
            BackupCodec.decode(text),
        )
    }

    @Test
    fun taskWithForeignStatusIsRefused() {
        val original = fullBackup()
        val otherProject = original.projects.first().copy(id = "other", name = "Other")
        val otherStatus = original.statuses.first().copy(id = "status-2", projectId = "other")
        val otherDone = original.statuses.last().copy(id = "done-2", projectId = "other")
        val broken = original.copy(
            projects = original.projects + otherProject,
            statuses = original.statuses + otherStatus + otherDone,
            tasks = original.tasks.map { it.copy(projectId = otherProject.id) },
        )

        assertEquals(BackupProblem.BrokenReferences, BackupCodec.validate(broken))
    }

    @Test
    fun rowPointingAtMissingRowIsRefused() {
        val original = fullBackup()
        val broken = original.copy(tasks = original.tasks.map { it.copy(statusId = "missing") })

        assertEquals(BackupProblem.BrokenReferences, BackupCodec.validate(broken))
    }

    @Test
    fun repeatedKeyIsRefused() {
        val original = fullBackup()
        val broken = original.copy(tasks = original.tasks + original.tasks.first())

        assertEquals(BackupProblem.BrokenReferences, BackupCodec.validate(broken))
    }

    @Test
    fun emptyFileIsRefused() {
        val empty = BackupData(exportedAt = at)

        assertEquals(BackupProblem.BrokenReferences, BackupCodec.validate(empty))
    }

    @Test
    fun damagedFieldIsReportedAsCorrupt() {
        val text = BackupCodec.encode(fullBackup())
            .replace("\"priority\":\"HIGH\"", "\"priority\":\"NOT_A_PRIORITY\"")

        assertEquals(BackupDecode.Invalid(BackupProblem.Corrupt), BackupCodec.decode(text))
    }

    @Test
    fun taskInAnotherWorkspacesProjectIsRefused() {
        val original = fullBackup()
        val otherWorkspace = original.workspaces.first()
            .copy(id = "other", name = "Other", kind = WorkspaceKind.TEAM)
        val broken = original.copy(
            workspaces = original.workspaces + otherWorkspace,
            tags = original.tags.map { it.copy(workspaceId = "other") },
            tasks = original.tasks.map { it.copy(workspaceId = "other") },
        )

        assertEquals(BackupProblem.BrokenReferences, BackupCodec.validate(broken))
    }

    @Test
    fun tagFromAnotherWorkspaceIsRefused() {
        val original = fullBackup()
        val otherWorkspace = original.workspaces.first()
            .copy(id = "other", name = "Other", kind = WorkspaceKind.TEAM)
        val broken = original.copy(
            workspaces = original.workspaces + otherWorkspace,
            tags = original.tags.map { it.copy(workspaceId = "other") },
        )

        assertEquals(BackupProblem.BrokenReferences, BackupCodec.validate(broken))
    }

    @Test
    fun projectWithoutAStatusIsRefused() {
        val original = fullBackup()
        val second = original.projects.first().copy(id = "project-2", name = "Second")

        assertEquals(
            BackupProblem.BrokenReferences,
            BackupCodec.validate(original.copy(projects = original.projects + second)),
        )
    }

    @Test
    fun previousStatusFromAnotherProjectIsRefused() {
        val original = fullBackup()
        val otherProject = original.projects.first().copy(id = "other", name = "Other")
        val otherStatus = original.statuses.first().copy(id = "status-2", projectId = "other")
        val otherDone = original.statuses.last().copy(id = "done-2", projectId = "other")
        val broken = original.copy(
            projects = original.projects + otherProject,
            statuses = original.statuses + otherStatus + otherDone,
            tasks = original.tasks.map { it.copy(previousStatusId = "status-2") },
        )

        assertEquals(BackupProblem.BrokenReferences, BackupCodec.validate(broken))
    }

    @Test
    fun repeatedTagLinkIsRefused() {
        val original = fullBackup()

        assertEquals(
            BackupProblem.BrokenReferences,
            BackupCodec.validate(original.copy(taskTags = original.taskTags + original.taskTags.first())),
        )
    }

    @Test
    fun twoPendingRemindersForOneTaskAreRefused() {
        val original = fullBackup()
        val second = original.reminders.first().copy(id = "reminder-2")

        assertEquals(
            BackupProblem.BrokenReferences,
            BackupCodec.validate(original.copy(reminders = original.reminders + second)),
        )
    }

    @Test
    fun twoPropertiesWithOneNameInOneScopeAreRefused() {
        val original = fullBackup()
        val first = definition(CustomFieldType.TEXT, "Effort")
        val second = first.copy(id = "definition-2", name = "effort")

        assertEquals(
            BackupProblem.BrokenReferences,
            BackupCodec.validate(
                original.copy(customFieldDefinitions = listOf(first, second)),
            ),
        )
    }

    @Test
    fun aValueTypedUnlikeItsDefinitionIsRefused() {
        val broken = withCustomField(
            type = CustomFieldType.NUMBER,
            value = value(text = "three"),
        )

        assertEquals(BackupProblem.BrokenReferences, BackupCodec.validate(broken))
    }

    @Test
    fun aValueTypedLikeItsDefinitionIsAccepted() {
        val good = withCustomField(
            type = CustomFieldType.NUMBER,
            value = value(number = 3.0),
        )

        assertNull(BackupCodec.validate(good))
    }

    @Test
    fun aChoiceThePropertyDoesNotOfferIsRefused() {
        val broken = withCustomField(
            type = CustomFieldType.SINGLE_SELECT,
            value = value(text = "High"),
            options = listOf("Low", "Medium"),
        )

        assertEquals(BackupProblem.BrokenReferences, BackupCodec.validate(broken))
    }

    @Test
    fun aChoiceThePropertyOffersIsAccepted() {
        val good = withCustomField(
            type = CustomFieldType.SINGLE_SELECT,
            value = value(text = "Medium"),
            options = listOf("Low", "Medium"),
        )

        assertNull(BackupCodec.validate(good))
    }

    @Test
    fun aMultipleChoiceOutOfItsOffersIsRefused() {
        val broken = withCustomField(
            type = CustomFieldType.MULTI_SELECT,
            value = value(json = """["Low","High"]"""),
            options = listOf("Low", "Medium"),
        )

        assertEquals(BackupProblem.BrokenReferences, BackupCodec.validate(broken))
    }

    @Test
    fun aSelectWithFewerThanTwoChoicesIsRefused() {
        val broken = withCustomField(
            type = CustomFieldType.SINGLE_SELECT,
            value = value(text = "Low"),
            options = listOf("Low"),
        )

        assertEquals(BackupProblem.BrokenReferences, BackupCodec.validate(broken))
    }

    @Test
    fun aStatusPositionBeyondTheBoardRangeIsRefused() {
        val original = fullBackup()
        val broken = original.copy(
            statuses = original.statuses.map {
                if (it.id == "done") it.copy(sortOrder = Int.MAX_VALUE) else it
            },
        )

        assertEquals(BackupProblem.BrokenReferences, BackupCodec.validate(broken))
    }

    @Test
    fun aFileWhoseColumnSitsOutsideTheRangeIsRefusedWhenItIsDecoded() {
        val original = fullBackup()
        val older = original.copy(
            statuses = original.statuses.map {
                if (it.id == "done") it.copy(sortOrder = StatusPosition.MAX + 1) else it
            },
        )

        assertEquals(
            BackupDecode.Invalid(BackupProblem.BrokenReferences),
            BackupCodec.decode(BackupCodec.encode(older)),
        )
    }

    @Test
    fun aFileWhoseOnlyColumnSitsAtTheBottomGainsOneInsideTheRange() {
        val original = fullBackup()
        val onlyDoneAtTheEdge = original.copy(
            statuses = original.statuses
                .filter { it.category == StatusCategory.DONE }
                .map { it.copy(sortOrder = -StatusPosition.MAX) },
            tasks = original.tasks.map { it.copy(statusId = "done", previousStatusId = null) },
        )

        val decoded = BackupCodec.decode(BackupCodec.encode(onlyDoneAtTheEdge))

        assertTrue(decoded is BackupDecode.Valid)
        val projectStatuses = (decoded as BackupDecode.Valid).data.statuses
            .filter { it.projectId == "project" }
        assertEquals(2, projectStatuses.size)
        assertTrue(projectStatuses.any { it.category != StatusCategory.DONE })
        assertEquals(
            projectStatuses.size,
            projectStatuses.map { it.sortOrder }.distinct().size,
        )
        assertTrue(
            projectStatuses.all { it.sortOrder in -StatusPosition.MAX..StatusPosition.MAX },
        )
    }

    @Test
    fun aFileWhoseOnlyColumnSitsBeyondTheBottomOfTheRangeIsRefused() {
        val original = fullBackup()
        val beyondTheEdge = original.copy(
            statuses = original.statuses
                .filter { it.category == StatusCategory.DONE }
                .map { it.copy(sortOrder = -StatusPosition.MAX * 2) },
            tasks = original.tasks.map { it.copy(statusId = "done", previousStatusId = null) },
        )

        assertEquals(
            BackupDecode.Invalid(BackupProblem.BrokenReferences),
            BackupCodec.decode(BackupCodec.encode(beyondTheEdge)),
        )
    }

    @Test
    fun propertyNamesThatDifferOnlyBySpaceAreRefused() {
        val original = fullBackup()
        val first = definition(CustomFieldType.TEXT, "Effort")
        val second = first.copy(id = "definition-2", name = " Effort ")

        assertEquals(
            BackupProblem.BrokenReferences,
            BackupCodec.validate(
                original.copy(customFieldDefinitions = listOf(first, second)),
            ),
        )
    }

    @Test
    fun aProjectWithoutAFinishedStatusIsRefused() {
        val original = fullBackup()

        assertEquals(
            BackupProblem.BrokenReferences,
            BackupCodec.validate(
                original.copy(
                    statuses = original.statuses.filter { it.category != StatusCategory.DONE },
                ),
            ),
        )
    }

    @Test
    fun aFinishedTaskThatRemembersItsStatusIsAccepted() {
        val original = fullBackup()
        val finished = original.copy(
            tasks = original.tasks.map {
                it.copy(statusId = "done", completedAt = at, previousStatusId = "status")
            },
        )

        assertNull(BackupCodec.validate(finished))
    }

    @Test
    fun aFinishedTaskKeepsTheStatusItRemembersWhenTheFileOpens() {
        val original = fullBackup()
        val finished = original.copy(
            tasks = original.tasks.map {
                it.copy(statusId = "done", completedAt = at, previousStatusId = "status")
            },
        )

        val decoded = BackupCodec.decode(BackupCodec.encode(finished))

        assertTrue(decoded is BackupDecode.Valid)
        assertEquals(
            "status",
            (decoded as BackupDecode.Valid).data.tasks.single().previousStatusId,
        )
    }

    @Test
    fun aProjectWithOnlyFinishedStatusesIsRefused() {
        val original = fullBackup()
        val broken = original.copy(
            statuses = original.statuses.filter { it.category == StatusCategory.DONE },
            tasks = original.tasks.map { it.copy(statusId = "done") },
        )

        assertEquals(BackupProblem.BrokenReferences, BackupCodec.validate(broken))
    }

    @Test
    fun aFileWithoutAFinishedStatusGainsOneWhenItOpens() {
        val original = fullBackup()
        val older = original.copy(
            statuses = original.statuses.filter { it.category != StatusCategory.DONE },
        )

        val decoded = BackupCodec.decode(BackupCodec.encode(older))

        assertTrue(decoded is BackupDecode.Valid)
        val data = (decoded as BackupDecode.Valid).data
        val restored = data.statuses.single {
            it.projectId == "project" && it.category == StatusCategory.DONE
        }
        assertEquals("Done", restored.name)
        assertEquals(1, restored.sortOrder)
        assertNull(BackupCodec.validate(data))
    }

    @Test
    fun aFileWithOnlyFinishedStatusesGainsAFirstColumnWhenItOpens() {
        val original = fullBackup()
        val older = original.copy(
            statuses = original.statuses.filter { it.category == StatusCategory.DONE },
            tasks = original.tasks.map { it.copy(statusId = "done") },
        )

        val decoded = BackupCodec.decode(BackupCodec.encode(older))

        assertTrue(decoded is BackupDecode.Valid)
        val data = (decoded as BackupDecode.Valid).data
        val first = data.statuses.single {
            it.projectId == "project" && it.category == StatusCategory.NOT_STARTED
        }
        assertEquals("To do", first.name)
        assertEquals(0, first.sortOrder)
        assertNull(BackupCodec.validate(data))
    }

    @Test
    fun aFileWhoseTaskRemembersAMissingStatusOpens() {
        val original = fullBackup()
        val older = original.copy(
            tasks = original.tasks.map {
                it.copy(statusId = "done", completedAt = at, previousStatusId = "gone")
            },
        )

        val decoded = BackupCodec.decode(BackupCodec.encode(older))

        assertTrue(decoded is BackupDecode.Valid)
        val data = (decoded as BackupDecode.Valid).data
        assertNull(data.tasks.single().previousStatusId)
        assertNull(BackupCodec.validate(data))
    }

    private fun definition(
        type: CustomFieldType,
        name: String,
        options: List<String> = emptyList(),
    ) = CustomFieldDefinitionEntity(
        id = "definition",
        scopeType = CustomFieldScope.PROJECT,
        scopeId = "project",
        name = name,
        type = type,
        optionsJson = if (options.isEmpty()) null else CustomFieldOptions.encode(options),
        createdAt = at,
        updatedAt = at,
    )

    private fun value(
        text: String? = null,
        number: Double? = null,
        json: String? = null,
    ) = CustomFieldValueEntity(
        id = "value",
        taskId = "task",
        fieldDefinitionId = "definition",
        textValue = text,
        numberValue = number,
        jsonValue = json,
        createdAt = at,
        updatedAt = at,
    )

    private fun withCustomField(
        type: CustomFieldType,
        value: CustomFieldValueEntity,
        options: List<String> = emptyList(),
    ): BackupData {
        val original = fullBackup()
        return original.copy(
            customFieldDefinitions = listOf(definition(type, "Effort", options)),
            customFieldValues = listOf(value),
        )
    }
}
