package dev.reifold.app.data.backup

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
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * The backup file format: one JSON object, one array per stored table, every field
 * named. It is versioned so a later app can read an earlier file, and it is
 * written by hand rather than copied from the database so the file stays readable
 * and a schema change has to acknowledge the format.
 *
 * Reading is strict about required fields and tolerant of unknown ones, so a file
 * from a later minor version still opens while a damaged one is refused outright.
 * Nothing is written unless the whole file validated first.
 */
object BackupCodec {

    const val FORMAT = "reifold.backup"
    const val VERSION = 4

    fun encode(data: BackupData): String = JSONObject()
        .put("format", FORMAT)
        .put("version", VERSION)
        .put("exportedAt", data.exportedAt.toString())
        .put("workspaces", JSONArray(data.workspaces.map(::workspaceJson)))
        .put("folders", JSONArray(data.folders.map(::folderJson)))
        .put("projects", JSONArray(data.projects.map(::projectJson)))
        .put("statuses", JSONArray(data.statuses.map(::statusJson)))
        .put("tasks", JSONArray(data.tasks.map(::taskJson)))
        .put("checklistItems", JSONArray(data.checklistItems.map(::checklistJson)))
        .put("tags", JSONArray(data.tags.map(::tagJson)))
        .put("taskTags", JSONArray(data.taskTags.map(::taskTagJson)))
        .put(
            "customFieldDefinitions",
            JSONArray(data.customFieldDefinitions.map(::customFieldDefinitionJson)),
        )
        .put("customFieldValues", JSONArray(data.customFieldValues.map(::customFieldValueJson)))
        .put("savedViews", JSONArray(data.savedViews.map(::savedViewJson)))
        .put("activity", JSONArray(data.activity.map(::activityJson)))
        .put("reminders", JSONArray(data.reminders.map(::reminderJson)))
        .toString()

    fun decode(text: String): BackupDecode {
        val json = try {
            JSONObject(text)
        } catch (error: JSONException) {
            return BackupDecode.Invalid(BackupProblem.NotABackup)
        }
        if (json.optString("format") != FORMAT) {
            return BackupDecode.Invalid(BackupProblem.NotABackup)
        }
        val version = json.optInt("version", 0)
        if (version !in 1..VERSION) {
            return BackupDecode.Invalid(BackupProblem.UnsupportedVersion)
        }
        val data = try {
            BackupData(
                exportedAt = Instant.parse(json.getString("exportedAt")),
                workspaces = json.objects("workspaces").map(::workspace),
                folders = json.objects("folders").map(::folder),
                projects = json.objects("projects").map(::project),
                statuses = json.objects("statuses").map(::status),
                tasks = json.objects("tasks").map(::task),
                checklistItems = json.objects("checklistItems").map(::checklistItem),
                tags = json.objects("tags").map(::tag),
                taskTags = json.objects("taskTags").map(::taskTag),
                customFieldDefinitions = json.objects("customFieldDefinitions")
                    .map(::customFieldDefinition),
                customFieldValues = json.objects("customFieldValues").map(::customFieldValue),
                savedViews = json.objects("savedViews").map(::savedView),
                activity = json.objects("activity").map(::activity),
                reminders = json.objects("reminders").map(::reminder),
            )
        } catch (error: JSONException) {
            return BackupDecode.Invalid(BackupProblem.Corrupt)
        } catch (error: java.time.format.DateTimeParseException) {
            return BackupDecode.Invalid(BackupProblem.Corrupt)
        }
        // Folders start at version 4. An earlier file has no folder to point at,
        // so any folder it happens to carry is set aside rather than half restored.
        val restored = if (version < 4) {
            data.copy(
                folders = emptyList(),
                projects = data.projects.map { it.copy(folderId = null) },
            )
        } else {
            data
        }
        // An older build let a project lose its last finished column, and a
        // finished task could keep the id of a column that no longer existed.
        // The work in that file is still worth restoring, so the project gains
        // the columns it needs and the task forgets an id with nothing behind
        // it. A project with no status at all stays broken, and a file that
        // already names a position outside the board's range is refused rather
        // than quietly reordered. Where the file itself is sound but has no room
        // beside its edge for the column this repair adds, the project is
        // numbered again first, so the repair cannot be the reason the file is
        // refused.
        val withColumns = restored.statuses.toMutableList()
        restored.projects.forEach { project ->
            val own = withColumns.filter { it.projectId == project.id }
            if (own.isEmpty()) return@forEach
            // A position outside the range is refused below, whichever side it
            // sits on. Numbering here would quietly rescue one direction of a
            // tampered file while the other was refused, so leave it to the
            // check that names it.
            if (own.any { it.sortOrder !in -StatusPosition.MAX..StatusPosition.MAX }) {
                return@forEach
            }
            val needsDone = own.none { it.category == StatusCategory.DONE }
            val needsOpen = own.none { it.category != StatusCategory.DONE }
            if (!needsDone && !needsOpen) return@forEach
            val noRoom = (needsDone && own.maxOf { it.sortOrder } >= StatusPosition.MAX) ||
                (needsOpen && own.minOf { it.sortOrder } <= -StatusPosition.MAX)
            val placed = if (noRoom) {
                own.sortedBy { it.sortOrder }
                    .mapIndexed { index, status -> status.copy(sortOrder = index) }
                    .also { numbered ->
                        for (index in withColumns.indices) {
                            val replacement = numbered.firstOrNull {
                                it.id == withColumns[index].id
                            }
                            if (replacement != null) withColumns[index] = replacement
                        }
                    }
            } else {
                own
            }
            if (needsDone) {
                withColumns += ProjectStatusEntity(
                    id = "restored-done-${project.id}",
                    projectId = project.id,
                    name = "Done",
                    category = StatusCategory.DONE,
                    sortOrder = placed.maxOf { it.sortOrder } + 1,
                )
            }
            if (needsOpen) {
                withColumns += ProjectStatusEntity(
                    id = "restored-open-${project.id}",
                    projectId = project.id,
                    name = "To do",
                    category = StatusCategory.NOT_STARTED,
                    sortOrder = placed.minOf { it.sortOrder } - 1,
                )
            }
        }
        val knownStatuses = withColumns.map { it.id }.toSet()
        val repaired = restored.copy(
            statuses = withColumns,
            tasks = restored.tasks.map { task ->
                val remembered = task.previousStatusId
                if (remembered != null && remembered !in knownStatuses) {
                    task.copy(previousStatusId = null)
                } else {
                    task
                }
            },
        )
        validate(repaired)?.let { return BackupDecode.Invalid(it) }
        return BackupDecode.Valid(repaired)
    }

    /**
     * The same rules the repositories enforce while running: every row belongs to
     * a row above it, a status belongs to its task's own project, and no table
     * repeats a key. A file that breaks one of them is refused rather than half
     * applied.
     */
    fun validate(data: BackupData): BackupProblem? {
        // The local build has one personal workspace and every screen reads it. A
        // file with none, or with two, would leave the app with nothing to draw.
        if (data.workspaces.count { it.kind == WorkspaceKind.PERSONAL } != 1) {
            return BackupProblem.BrokenReferences
        }

        val workspaceIds = data.workspaces.map { it.id }
        val folderIds = data.folders.map { it.id }
        val projectIds = data.projects.map { it.id }
        val projectWorkspace = data.projects.associate { it.id to it.workspaceId }
        val statusById = data.statuses.associateBy { it.id }
        val taskIds = data.tasks.map { it.id }
        val taskById = data.tasks.associateBy { it.id }
        val tagIds = data.tags.map { it.id }
        val tagById = data.tags.associateBy { it.id }

        if (workspaceIds.duplicates() || folderIds.duplicates()) {
            return BackupProblem.BrokenReferences
        }
        if (projectIds.duplicates()) {
            return BackupProblem.BrokenReferences
        }
        if (data.folders.any { it.workspaceId !in workspaceIds }) {
            return BackupProblem.BrokenReferences
        }
        // The folder table keeps one name per workspace, ignoring case, so a file
        // that repeats one would fail halfway through the restore.
        val folderNames = data.folders.map { it.workspaceId to it.name.foldedForIndex() }
        if (folderNames.duplicatePairs()) {
            return BackupProblem.BrokenReferences
        }
        if (data.projects.any { it.folderId != null && it.folderId !in folderIds }) {
            return BackupProblem.BrokenReferences
        }
        val folderWorkspace = data.folders.associate { it.id to it.workspaceId }
        if (data.projects.any { project ->
                project.folderId?.let { folderWorkspace[it] != project.workspaceId } == true
            }
        ) {
            return BackupProblem.BrokenReferences
        }
        if (data.statuses.map { it.id }.duplicates() || taskIds.duplicates()) {
            return BackupProblem.BrokenReferences
        }
        if (data.savedViews.map { it.id }.duplicates() ||
            data.activity.map { it.id }.duplicates() ||
            data.reminders.map { it.id }.duplicates()
        ) {
            return BackupProblem.BrokenReferences
        }
        if (data.projects.any { it.workspaceId !in workspaceIds }) {
            return BackupProblem.BrokenReferences
        }
        if (data.statuses.any { it.projectId !in projectIds }) {
            return BackupProblem.BrokenReferences
        }
        // Positions are written by the store one step at a time. A file that
        // names an extreme one would make the repair below wrap, so it is refused
        // rather than placed at the opposite end of the board.
        if (data.statuses.any { it.sortOrder !in -StatusPosition.MAX..StatusPosition.MAX }) {
            return BackupProblem.BrokenReferences
        }
        // A project always opens with a status, the screen offers new work only
        // while one that can take it exists, and completion needs one that can
        // finish it. A project missing either kind draws a control that cannot
        // work.
        if (data.projects.any { project ->
                val own = data.statuses.filter { it.projectId == project.id }
                own.isEmpty() ||
                    own.none { it.category == StatusCategory.DONE } ||
                    own.none { it.category != StatusCategory.DONE }
            }
        ) {
            return BackupProblem.BrokenReferences
        }
        if (data.tasks.any {
                it.workspaceId !in workspaceIds ||
                    it.projectId !in projectIds ||
                    projectWorkspace[it.projectId] != it.workspaceId
            }
        ) {
            return BackupProblem.BrokenReferences
        }
        if (data.tasks.any { task -> statusById[task.statusId]?.projectId != task.projectId }) {
            return BackupProblem.BrokenReferences
        }
        if (data.tasks.any { it.previousStatusId != null && statusById[it.previousStatusId] == null }) {
            return BackupProblem.BrokenReferences
        }
        if (data.tasks.any { task ->
                task.previousStatusId?.let { statusById[it]?.projectId != task.projectId } == true
            }
        ) {
            return BackupProblem.BrokenReferences
        }
        if (data.checklistItems.map { it.id }.duplicates() ||
            data.checklistItems.any { it.taskId !in taskIds }
        ) {
            return BackupProblem.BrokenReferences
        }
        // A tag carries a name once per workspace, ignoring case, and every link
        // names a task and a tag that are in the file.
        if (tagIds.duplicates() ||
            data.tags.map { it.workspaceId to it.name.foldedForIndex() }.duplicatePairs() ||
            data.tags.any { it.workspaceId !in workspaceIds }
        ) {
            return BackupProblem.BrokenReferences
        }
        if (data.taskTags.any { it.taskId !in taskIds || it.tagId !in tagIds } ||
            data.taskTags.map { it.taskId to it.tagId }.duplicatePairs() ||
            data.taskTags.any { link ->
                val task = taskById[link.taskId]
                val tag = tagById[link.tagId]
                task != null && tag != null && task.workspaceId != tag.workspaceId
            }
        ) {
            return BackupProblem.BrokenReferences
        }
        if (data.savedViews.any {
                it.workspaceId !in workspaceIds ||
                    (it.projectId != null && it.projectId !in projectIds)
            }
        ) {
            return BackupProblem.BrokenReferences
        }
        // A view that describes a project's list belongs to that project's own
        // workspace; the screen reads it through the project.
        if (data.savedViews.any { view ->
                view.projectId?.let { projectWorkspace[it] != view.workspaceId } == true
            }
        ) {
            return BackupProblem.BrokenReferences
        }
        // A list opens with one view; two defaults in the same place would make
        // which one the screen opens unknowable.
        val defaults = data.savedViews.filter { it.isDefault }
            .map { it.workspaceId to it.projectId }
        if (defaults.size != defaults.toSet().size) {
            return BackupProblem.BrokenReferences
        }
        if (data.activity.any { it.workspaceId !in workspaceIds }) {
            return BackupProblem.BrokenReferences
        }
        if (data.reminders.any { it.taskId !in taskIds }) {
            return BackupProblem.BrokenReferences
        }
        // One reminder per task is what the repository sets and what the task
        // screen shows; two pending rows would arm two alarms for one decision.
        if (data.reminders.filter { it.state == ReminderState.PENDING }
                .map { it.taskId }
                .duplicates()
        ) {
            return BackupProblem.BrokenReferences
        }
        val definitionIds = data.customFieldDefinitions.map { it.id }
        if (definitionIds.duplicates() || data.customFieldValues.map { it.id }.duplicates()) {
            return BackupProblem.BrokenReferences
        }
        // A scope keeps one property per name, ignoring case and surrounding
        // space, so a file cannot restore two that the screen could not tell apart.
        if (data.customFieldDefinitions
                .map { Triple(it.scopeType.name, it.scopeId, it.name.trim().lowercase()) }
                .duplicates()
        ) {
            return BackupProblem.BrokenReferences
        }
        if (data.customFieldValues.map { it.taskId to it.fieldDefinitionId }.duplicatePairs()) {
            return BackupProblem.BrokenReferences
        }
        if (data.customFieldDefinitions.any { definition ->
                when (definition.scopeType) {
                    CustomFieldScope.PROJECT -> definition.scopeId !in projectIds
                    CustomFieldScope.WORKSPACE -> definition.scopeId !in workspaceIds
                }
            }
        ) {
            return BackupProblem.BrokenReferences
        }
        // A select always offers at least the two choices its editor writes, even
        // when no task holds a value yet; otherwise its field could only say
        // "None" and the property could never be set again.
        if (data.customFieldDefinitions.any { definition ->
                (definition.type == CustomFieldType.SINGLE_SELECT ||
                    definition.type == CustomFieldType.MULTI_SELECT) &&
                    CustomFieldOptions.decode(definition).size < 2
            }
        ) {
            return BackupProblem.BrokenReferences
        }
        val definitionById = data.customFieldDefinitions.associateBy { it.id }
        if (data.customFieldValues.any { value ->
                val definition = definitionById[value.fieldDefinitionId]
                val task = taskById[value.taskId]
                definition == null ||
                    task == null ||
                    !value.matchesType(definition.type) ||
                    !value.offersOnlyChoicesOf(definition) ||
                    when (definition.scopeType) {
                        CustomFieldScope.PROJECT -> definition.scopeId != task.projectId
                        CustomFieldScope.WORKSPACE -> definition.scopeId != task.workspaceId
                    }
            }
        ) {
            return BackupProblem.BrokenReferences
        }
        return null
    }

    /** A value fills exactly one typed column; two would read as two properties. */
    private fun CustomFieldValueEntity.typedColumns(): Int = listOf(
        textValue,
        numberValue,
        dateValue,
        booleanValue,
        jsonValue,
    ).count { it != null }

    /**
     * A value fills the one column its definition's type reads. A number stored
     * in the text column restores as a property the screen silently omits.
     */
    private fun CustomFieldValueEntity.matchesType(type: CustomFieldType): Boolean {
        if (typedColumns() != 1) return false
        return when (type) {
            CustomFieldType.TEXT,
            CustomFieldType.URL,
            CustomFieldType.SINGLE_SELECT -> textValue != null
            CustomFieldType.NUMBER -> numberValue != null
            CustomFieldType.DATE -> dateValue != null
            CustomFieldType.CHECKBOX -> booleanValue != null
            CustomFieldType.MULTI_SELECT -> jsonValue != null
        }
    }

    /**
     * A select value names one of the property's fixed choices. A file that
     * carries something else would restore a task holding a choice the screen
     * cannot offer again.
     */
    private fun CustomFieldValueEntity.offersOnlyChoicesOf(
        definition: CustomFieldDefinitionEntity,
    ): Boolean {
        val choices = CustomFieldOptions.decode(definition).toSet()
        return when (definition.type) {
            CustomFieldType.SINGLE_SELECT ->
                textValue != null && choices.contains(textValue)
            CustomFieldType.MULTI_SELECT -> {
                val raw = jsonValue ?: return false
                val selected = try {
                    JSONArray(raw)
                } catch (error: Exception) {
                    return false
                }
                (0 until selected.length()).all { index -> selected.optString(index) in choices }
            }
            else -> true
        }
    }

    private fun List<*>.duplicates(): Boolean = size != toSet().size

    private fun List<*>.duplicatePairs(): Boolean = size != toSet().size

    /**
     * The case folding SQLite's NOCASE applies, which is only A to Z. Folding the
     * whole Unicode range would refuse a pair the database itself accepts.
     */
    private fun String.foldedForIndex(): String = buildString(length) {
        for (character in this@foldedForIndex) {
            append(if (character in 'A'..'Z') character + ('a' - 'A') else character)
        }
    }

    private fun workspaceJson(item: WorkspaceEntity) = JSONObject()
        .put("id", item.id)
        .put("kind", item.kind.name)
        .put("name", item.name)
        .put("createdAt", item.createdAt.toString())
        .put("updatedAt", item.updatedAt.toString())

    private fun workspace(json: JSONObject) = WorkspaceEntity(
        id = json.getString("id"),
        kind = json.enumValue<WorkspaceKind>("kind"),
        name = json.getString("name"),
        createdAt = json.instant("createdAt"),
        updatedAt = json.instant("updatedAt"),
    )

    private fun folderJson(item: FolderEntity) = JSONObject()
        .put("id", item.id)
        .put("workspaceId", item.workspaceId)
        .put("name", item.name)
        .put("sortOrder", item.sortOrder)
        .put("createdAt", item.createdAt.toString())
        .put("updatedAt", item.updatedAt.toString())

    private fun folder(json: JSONObject) = FolderEntity(
        id = json.getString("id"),
        workspaceId = json.getString("workspaceId"),
        name = json.getString("name"),
        sortOrder = json.getInt("sortOrder"),
        createdAt = json.instant("createdAt"),
        updatedAt = json.instant("updatedAt"),
    )

    private fun projectJson(item: ProjectEntity) = JSONObject()
        .put("id", item.id)
        .put("workspaceId", item.workspaceId)
        .put("name", item.name)
        .put("description", item.description.orNull())
        .put("folderId", item.folderId.orNull())
        .put("colour", item.colour.orNull())
        .put("isStarred", item.isStarred)
        .put("sortKey", item.sortKey)
        .put("createdAt", item.createdAt.toString())
        .put("updatedAt", item.updatedAt.toString())
        .put("archivedAt", item.archivedAt.orNull())

    private fun project(json: JSONObject) = ProjectEntity(
        id = json.getString("id"),
        workspaceId = json.getString("workspaceId"),
        name = json.getString("name"),
        description = json.stringOrNull("description"),
        folderId = json.stringOrNull("folderId"),
        colour = json.stringOrNull("colour"),
        isStarred = json.getBoolean("isStarred"),
        sortKey = json.getDouble("sortKey"),
        createdAt = json.instant("createdAt"),
        updatedAt = json.instant("updatedAt"),
        archivedAt = json.instantOrNull("archivedAt"),
    )

    private fun statusJson(item: ProjectStatusEntity) = JSONObject()
        .put("id", item.id)
        .put("projectId", item.projectId)
        .put("name", item.name)
        .put("category", item.category.name)
        .put("sortOrder", item.sortOrder)
        .put("colour", item.colour.orNull())
        .put("wipLimit", item.wipLimit.orNull())

    private fun status(json: JSONObject) = ProjectStatusEntity(
        id = json.getString("id"),
        projectId = json.getString("projectId"),
        name = json.getString("name"),
        category = json.enumValue<StatusCategory>("category"),
        sortOrder = json.getInt("sortOrder"),
        colour = json.stringOrNull("colour"),
        wipLimit = json.intOrNull("wipLimit"),
    )

    private fun taskJson(item: TaskEntity) = JSONObject()
        .put("id", item.id)
        .put("workspaceId", item.workspaceId)
        .put("projectId", item.projectId)
        .put("statusId", item.statusId)
        .put("previousStatusId", item.previousStatusId.orNull())
        .put("title", item.title)
        .put("description", item.description.orNull())
        .put("priority", item.priority.name)
        .put("startDate", item.startDate.orNull())
        .put("plannedDate", item.plannedDate.orNull())
        .put("dueDate", item.dueDate.orNull())
        .put("dueTime", item.dueTime.orNull())
        .put("timeZoneId", item.timeZoneId.orNull())
        .put("estimateMinutes", item.estimateMinutes.orNull())
        .put("sortKey", item.sortKey)
        .put("markerColour", item.markerColour.orNull())
        .put("createdAt", item.createdAt.toString())
        .put("updatedAt", item.updatedAt.toString())
        .put("completedAt", item.completedAt.orNull())
        .put("archivedAt", item.archivedAt.orNull())
        .put("deletedAt", item.deletedAt.orNull())

    private fun task(json: JSONObject) = TaskEntity(
        id = json.getString("id"),
        workspaceId = json.getString("workspaceId"),
        projectId = json.getString("projectId"),
        statusId = json.getString("statusId"),
        previousStatusId = json.stringOrNull("previousStatusId"),
        title = json.getString("title"),
        description = json.stringOrNull("description"),
        priority = json.enumValue<Priority>("priority"),
        startDate = json.dateOrNull("startDate"),
        plannedDate = json.dateOrNull("plannedDate"),
        dueDate = json.dateOrNull("dueDate"),
        dueTime = json.timeOrNull("dueTime"),
        timeZoneId = json.stringOrNull("timeZoneId"),
        estimateMinutes = json.intOrNull("estimateMinutes"),
        sortKey = json.getDouble("sortKey"),
        markerColour = json.stringOrNull("markerColour"),
        createdAt = json.instant("createdAt"),
        updatedAt = json.instant("updatedAt"),
        completedAt = json.instantOrNull("completedAt"),
        archivedAt = json.instantOrNull("archivedAt"),
        deletedAt = json.instantOrNull("deletedAt"),
    )

    private fun checklistJson(item: ChecklistItemEntity) = JSONObject()
        .put("id", item.id)
        .put("taskId", item.taskId)
        .put("title", item.title)
        .put("isComplete", item.isComplete)
        .put("sortKey", item.sortKey)
        .put("createdAt", item.createdAt.toString())
        .put("updatedAt", item.updatedAt.toString())

    private fun checklistItem(json: JSONObject) = ChecklistItemEntity(
        id = json.getString("id"),
        taskId = json.getString("taskId"),
        title = json.getString("title"),
        isComplete = json.getBoolean("isComplete"),
        sortKey = json.getDouble("sortKey"),
        createdAt = json.instant("createdAt"),
        updatedAt = json.instant("updatedAt"),
    )

    private fun tagJson(item: TagEntity) = JSONObject()
        .put("id", item.id)
        .put("workspaceId", item.workspaceId)
        .put("name", item.name)
        .put("colour", item.colour.orNull())
        .put("createdAt", item.createdAt.toString())
        .put("updatedAt", item.updatedAt.toString())

    private fun tag(json: JSONObject) = TagEntity(
        id = json.getString("id"),
        workspaceId = json.getString("workspaceId"),
        name = json.getString("name"),
        colour = json.stringOrNull("colour"),
        createdAt = json.instant("createdAt"),
        updatedAt = json.instant("updatedAt"),
    )

    private fun taskTagJson(item: TaskTagEntity) = JSONObject()
        .put("taskId", item.taskId)
        .put("tagId", item.tagId)

    private fun taskTag(json: JSONObject) = TaskTagEntity(
        taskId = json.getString("taskId"),
        tagId = json.getString("tagId"),
    )

    private fun customFieldDefinitionJson(item: CustomFieldDefinitionEntity) = JSONObject()
        .put("id", item.id)
        .put("scopeType", item.scopeType.name)
        .put("scopeId", item.scopeId)
        .put("name", item.name)
        .put("type", item.type.name)
        .put("optionsJson", item.optionsJson.orNull())
        .put("validationJson", item.validationJson.orNull())
        .put("sortOrder", item.sortOrder)
        .put("createdAt", item.createdAt.toString())
        .put("updatedAt", item.updatedAt.toString())

    private fun customFieldDefinition(json: JSONObject) = CustomFieldDefinitionEntity(
        id = json.getString("id"),
        scopeType = json.enumValue<CustomFieldScope>("scopeType"),
        scopeId = json.getString("scopeId"),
        name = json.getString("name"),
        type = json.enumValue<CustomFieldType>("type"),
        optionsJson = json.stringOrNull("optionsJson"),
        validationJson = json.stringOrNull("validationJson"),
        sortOrder = json.getInt("sortOrder"),
        createdAt = json.instant("createdAt"),
        updatedAt = json.instant("updatedAt"),
    )

    private fun customFieldValueJson(item: CustomFieldValueEntity) = JSONObject()
        .put("id", item.id)
        .put("taskId", item.taskId)
        .put("fieldDefinitionId", item.fieldDefinitionId)
        .put("textValue", item.textValue.orNull())
        .put("numberValue", item.numberValue.orNull())
        .put("dateValue", item.dateValue.orNull())
        .put("booleanValue", item.booleanValue.orNull())
        .put("jsonValue", item.jsonValue.orNull())
        .put("createdAt", item.createdAt.toString())
        .put("updatedAt", item.updatedAt.toString())

    private fun customFieldValue(json: JSONObject) = CustomFieldValueEntity(
        id = json.getString("id"),
        taskId = json.getString("taskId"),
        fieldDefinitionId = json.getString("fieldDefinitionId"),
        textValue = json.stringOrNull("textValue"),
        numberValue = json.doubleOrNull("numberValue"),
        dateValue = json.dateOrNull("dateValue"),
        booleanValue = json.booleanOrNull("booleanValue"),
        jsonValue = json.stringOrNull("jsonValue"),
        createdAt = json.instant("createdAt"),
        updatedAt = json.instant("updatedAt"),
    )

    private fun savedViewJson(item: SavedViewEntity) = JSONObject()
        .put("id", item.id)
        .put("workspaceId", item.workspaceId)
        .put("projectId", item.projectId.orNull())
        .put("ownerId", item.ownerId.orNull())
        .put("name", item.name)
        .put("layoutType", item.layoutType.name)
        .put("configJson", item.configJson)
        .put("schemaVersion", item.schemaVersion)
        .put("isDefault", item.isDefault)
        .put("sortOrder", item.sortOrder)
        .put("createdAt", item.createdAt.toString())
        .put("updatedAt", item.updatedAt.toString())

    private fun savedView(json: JSONObject) = SavedViewEntity(
        id = json.getString("id"),
        workspaceId = json.getString("workspaceId"),
        projectId = json.stringOrNull("projectId"),
        ownerId = json.stringOrNull("ownerId"),
        name = json.getString("name"),
        layoutType = json.enumValue<LayoutType>("layoutType"),
        configJson = json.getString("configJson"),
        schemaVersion = json.getInt("schemaVersion"),
        isDefault = json.getBoolean("isDefault"),
        sortOrder = json.getInt("sortOrder"),
        createdAt = json.instant("createdAt"),
        updatedAt = json.instant("updatedAt"),
    )

    private fun activityJson(item: ActivityEventEntity) = JSONObject()
        .put("id", item.id)
        .put("workspaceId", item.workspaceId)
        .put("entityType", item.entityType)
        .put("entityId", item.entityId)
        .put("type", item.type.name)
        .put("subject", item.subject)
        .put("createdAt", item.createdAt.toString())
        .put("readAt", item.readAt.orNull())

    private fun activity(json: JSONObject) = ActivityEventEntity(
        id = json.getString("id"),
        workspaceId = json.getString("workspaceId"),
        entityType = json.getString("entityType"),
        entityId = json.getString("entityId"),
        type = json.enumValue<ActivityEventType>("type"),
        subject = json.getString("subject"),
        createdAt = json.instant("createdAt"),
        readAt = json.instantOrNull("readAt"),
    )

    private fun reminderJson(item: ReminderEntity) = JSONObject()
        .put("id", item.id)
        .put("taskId", item.taskId)
        .put("triggerAt", item.triggerAt.toString())
        .put("state", item.state.name)
        .put("notificationId", item.notificationId.orNull())
        .put("createdAt", item.createdAt.toString())
        .put("updatedAt", item.updatedAt.toString())

    private fun reminder(json: JSONObject) = ReminderEntity(
        id = json.getString("id"),
        taskId = json.getString("taskId"),
        triggerAt = json.instant("triggerAt"),
        state = json.enumValue<ReminderState>("state"),
        notificationId = json.intOrNull("notificationId"),
        createdAt = json.instant("createdAt"),
        updatedAt = json.instant("updatedAt"),
    )

    private fun Any?.orNull(): Any = this?.toString() ?: JSONObject.NULL

    private fun JSONObject.objects(key: String): List<JSONObject> {
        val array = optJSONArray(key) ?: return emptyList()
        return (0 until array.length()).map { index -> array.getJSONObject(index) }
    }

    private fun JSONObject.stringOrNull(key: String): String? = if (isNull(key)) null else getString(key)

    private fun JSONObject.instant(key: String): Instant = Instant.parse(getString(key))

    private fun JSONObject.instantOrNull(key: String): Instant? =
        if (isNull(key)) null else Instant.parse(getString(key))

    private fun JSONObject.dateOrNull(key: String): LocalDate? =
        if (isNull(key)) null else LocalDate.parse(getString(key))

    private fun JSONObject.timeOrNull(key: String): LocalTime? =
        if (isNull(key)) null else LocalTime.parse(getString(key))

    private fun JSONObject.intOrNull(key: String): Int? = if (isNull(key)) null else getInt(key)

    private fun JSONObject.doubleOrNull(key: String): Double? =
        if (isNull(key)) null else getDouble(key)

    private fun JSONObject.booleanOrNull(key: String): Boolean? =
        if (isNull(key)) null else getBoolean(key)

    private inline fun <reified T : Enum<T>> JSONObject.enumValue(key: String): T {
        val name = getString(key)
        return enumValues<T>().firstOrNull { it.name == name }
            ?: throw JSONException("Unknown $name in $key")
    }
}
