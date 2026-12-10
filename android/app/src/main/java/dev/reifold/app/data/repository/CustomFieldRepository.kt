package dev.reifold.app.data.repository

import dev.reifold.app.core.model.ActivityEventType
import dev.reifold.app.core.model.CustomFieldScope
import dev.reifold.app.core.model.CustomFieldType
import dev.reifold.app.data.local.dao.CustomFieldDao
import dev.reifold.app.data.local.dao.ProjectDao
import dev.reifold.app.data.local.dao.TaskDao
import dev.reifold.app.data.local.entity.CustomFieldDefinitionEntity
import dev.reifold.app.data.local.entity.CustomFieldValueEntity
import dev.reifold.app.data.local.entity.TaskEntity
import dev.reifold.app.data.model.CustomFieldOptions
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray

/**
 * Custom properties a project adds to its tasks.
 *
 * A definition is a name and one of seven types; a value is typed to match it and
 * stored in its own column, so the store never holds a number in a text field.
 * Setting a value that is not one of a select property's choices is refused, and
 * so is a URL without a scheme. Deleting a definition takes its values with it,
 * which is the defined behaviour: a task never points at a property that no
 * longer exists.
 */
class CustomFieldRepository(
    private val fieldDao: CustomFieldDao,
    private val projectDao: ProjectDao,
    private val taskDao: TaskDao,
    private val activity: ActivityRecorder,
    private val clock: Clock = Clock.systemUTC(),
) {

    fun observeDefinitions(projectId: String): Flow<List<CustomFieldDefinitionEntity>> =
        fieldDao.observeForProject(projectId)

    fun observeValues(taskId: String): Flow<List<CustomFieldValueEntity>> =
        fieldDao.observeValues(taskId)

    suspend fun createDefinition(
        projectId: String,
        name: String,
        type: CustomFieldType,
        options: List<String> = emptyList(),
    ): CustomFieldDefinitionEntity {
        val project = projectDao.find(projectId)
            ?: throw IllegalArgumentException("Unknown project")
        val clean = cleanName(name)
        require(fieldDao.listForProject(projectId).none { it.name.equals(clean, ignoreCase = true) }) {
            "This project already has a property called $clean"
        }
        val choices = cleanOptions(type, options)
        val now = clock.instant()
        val siblings = fieldDao.listForProject(projectId)
        val definition = CustomFieldDefinitionEntity(
            id = UUID.randomUUID().toString(),
            scopeType = CustomFieldScope.PROJECT,
            scopeId = project.id,
            name = clean,
            type = type,
            optionsJson = if (choices.isEmpty()) null else CustomFieldOptions.encode(choices),
            sortOrder = (siblings.maxOfOrNull { it.sortOrder } ?: 0) + 1,
            createdAt = now,
            updatedAt = now,
        )
        fieldDao.upsertDefinition(definition)
        return definition
    }

    suspend fun renameDefinition(definitionId: String, name: String) {
        val clean = cleanName(name)
        val definition = requireDefinition(definitionId)
        if (definition.name == clean) return
        val siblings = fieldDao.listForProject(definition.scopeId)
        require(
            siblings.none { it.id != definition.id && it.name.equals(clean, ignoreCase = true) },
        ) { "This project already has a property called $clean" }
        fieldDao.upsertDefinition(
            definition.copy(name = clean, updatedAt = clock.instant()),
        )
    }

    /** Removes the definition and, through the link cascade, every value of it. */
    suspend fun deleteDefinition(definitionId: String) {
        fieldDao.deleteDefinition(definitionId)
    }

    suspend fun setText(taskId: String, definitionId: String, text: String?) {
        val task = requireTask(taskId)
        val definition = requireType(definitionId, CustomFieldType.TEXT)
        val clean = text?.trim()?.takeIf { it.isNotEmpty() }
        if (clean != null) {
            require(clean.length <= TEXT_LIMIT) { "Text is at most $TEXT_LIMIT characters" }
            require(clean.none { it.isISOControl() }) { "Text cannot carry control characters" }
        }
        store(task, definition, text = clean)
    }

    suspend fun setNumber(taskId: String, definitionId: String, number: Double?) {
        val task = requireTask(taskId)
        val definition = requireType(definitionId, CustomFieldType.NUMBER)
        if (number != null) require(number.isFinite()) { "A number has to be finite" }
        store(task, definition, number = number)
    }

    suspend fun setDate(taskId: String, definitionId: String, date: LocalDate?) {
        val task = requireTask(taskId)
        val definition = requireType(definitionId, CustomFieldType.DATE)
        store(task, definition, date = date)
    }

    suspend fun setCheckbox(taskId: String, definitionId: String, checked: Boolean?) {
        val task = requireTask(taskId)
        val definition = requireType(definitionId, CustomFieldType.CHECKBOX)
        store(task, definition, flag = checked)
    }

    suspend fun setUrl(taskId: String, definitionId: String, url: String?) {
        val task = requireTask(taskId)
        val definition = requireType(definitionId, CustomFieldType.URL)
        val clean = url?.trim()?.takeIf { it.isNotEmpty() }
        if (clean != null) {
            require(clean.length <= URL_LIMIT) { "A link is at most $URL_LIMIT characters" }
            require(clean.none { it.isISOControl() }) { "A link cannot carry control characters" }
            require(clean.startsWith("https://") || clean.startsWith("http://")) {
                "A link starts with https:// or http://"
            }
        }
        store(task, definition, text = clean)
    }

    /**
     * A single select keeps at most one choice and a multi select keeps any of
     * them; both refuse a choice the property does not offer.
     */
    suspend fun setSelection(taskId: String, definitionId: String, selected: Set<String>) {
        val task = requireTask(taskId)
        val definition = requireDefinition(definitionId)
        require(
            definition.type == CustomFieldType.SINGLE_SELECT ||
                definition.type == CustomFieldType.MULTI_SELECT,
        ) { "This property is not a select" }
        val choices = CustomFieldOptions.decode(definition).toSet()
        require(selected.all { it in choices }) { "A choice is not offered by this property" }
        val ordered = selected.filter { it in choices }.toSortedSet().toList()
        if (definition.type == CustomFieldType.SINGLE_SELECT) {
            require(ordered.size <= 1) { "A single select keeps one choice" }
            store(task, definition, text = ordered.firstOrNull())
        } else {
            store(task, definition, json = if (ordered.isEmpty()) null else JSONArray(ordered).toString())
        }
    }

    /** Clears whatever value the task holds for the definition, if it holds one. */
    suspend fun clear(taskId: String, definitionId: String) {
        val task = requireTask(taskId)
        val definition = requireDefinition(definitionId)
        store(task, definition, cleared = true)
    }

    private suspend fun store(
        task: TaskEntity,
        definition: CustomFieldDefinitionEntity,
        text: String? = null,
        number: Double? = null,
        date: LocalDate? = null,
        flag: Boolean? = null,
        json: String? = null,
        cleared: Boolean = false,
    ) {
        val existing = fieldDao.findValue(task.id, definition.id)
        val hasValue = !cleared &&
            (text != null || number != null || date != null || flag != null || json != null)
        if (!hasValue) {
            if (existing == null) return
            activity.record(
                type = ActivityEventType.UPDATED,
                entityType = ActivityRecorder.ENTITY_TASK,
                entityId = task.id,
                workspaceId = task.workspaceId,
                subject = task.title,
            ) {
                fieldDao.deleteValue(task.id, definition.id)
            }
            return
        }
        if (existing != null &&
            existing.textValue == text &&
            existing.numberValue == number &&
            existing.dateValue == date &&
            existing.booleanValue == flag &&
            existing.jsonValue == json
        ) {
            return
        }
        val now = clock.instant()
        val value = CustomFieldValueEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            taskId = task.id,
            fieldDefinitionId = definition.id,
            textValue = text,
            numberValue = number,
            dateValue = date,
            booleanValue = flag,
            jsonValue = json,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )
        activity.record(
            type = ActivityEventType.UPDATED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = task.workspaceId,
            subject = task.title,
        ) {
            fieldDao.upsertValue(value)
        }
    }

    private suspend fun requireTask(taskId: String): TaskEntity =
        taskDao.find(taskId) ?: throw IllegalArgumentException("Unknown task")

    private suspend fun requireDefinition(definitionId: String): CustomFieldDefinitionEntity =
        fieldDao.findDefinition(definitionId) ?: throw IllegalArgumentException("Unknown property")

    private suspend fun requireType(
        definitionId: String,
        type: CustomFieldType,
    ): CustomFieldDefinitionEntity {
        val definition = requireDefinition(definitionId)
        require(definition.type == type) { "This property is not a ${type.name.lowercase()}" }
        return definition
    }

    private fun cleanName(name: String): String {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "A property needs a name" }
        require(clean.length <= NAME_LIMIT) { "A property name is at most $NAME_LIMIT characters" }
        require(clean.none { it.isISOControl() }) { "A name cannot carry control characters" }
        return clean
    }

    /** Only the two select types keep choices; anything else refuses a list. */
    private fun cleanOptions(type: CustomFieldType, options: List<String>): List<String> {
        val select = type == CustomFieldType.SINGLE_SELECT || type == CustomFieldType.MULTI_SELECT
        if (!select) {
            require(options.all { it.isBlank() }) { "This property does not take choices" }
            return emptyList()
        }
        val choices = options.map { it.trim() }.filter { it.isNotEmpty() }
        require(choices.size in 2..MAX_OPTIONS) {
            "A select needs between 2 and $MAX_OPTIONS choices"
        }
        require(choices.all { it.length <= OPTION_LIMIT && it.none(Char::isISOControl) }) {
            "A choice is at most $OPTION_LIMIT characters and carries no control characters"
        }
        require(choices.distinctBy { it.lowercase() }.size == choices.size) {
            "Two choices cannot have the same name"
        }
        return choices
    }

    companion object {
        const val NAME_LIMIT = 40
        const val TEXT_LIMIT = 500
        const val URL_LIMIT = 2_048
        const val OPTION_LIMIT = 40
        const val MAX_OPTIONS = 20
    }
}
