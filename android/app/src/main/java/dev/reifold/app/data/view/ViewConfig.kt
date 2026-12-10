package dev.reifold.app.data.view

import dev.reifold.app.core.model.LayoutType
import dev.reifold.app.core.model.Priority
import org.json.JSONArray
import org.json.JSONObject

/**
 * What a saved view draws. Only settings a renderer honours are stored, so a view
 * cannot promise more than the interface shows.
 */
data class ViewConfig(
    val layout: LayoutType = LayoutType.LIST,
    val filter: TaskFilter = TaskFilter(),
    val sort: TaskSort = TaskSort.DEFAULT,
    val group: GroupBy = GroupBy.NONE,
    val visible: Set<TaskProperty> = DEFAULT_VISIBLE,
) {
    companion object {
        /** Status and deadline are what a row carries before anyone changes it. */
        val DEFAULT_VISIBLE: Set<TaskProperty> = setOf(TaskProperty.STATUS, TaskProperty.DUE_DATE)

        val DEFAULT = ViewConfig()
    }
}

/**
 * A view's settings live in one versioned object in one column, so a view can gain
 * settings without a database migration. Version 1 stored a layout; version 2 added
 * a typed filter; version 3 adds sort, grouping and visible properties. Every older
 * version still reads, and anything unreadable falls back to the default view,
 * because a project still has to open on something.
 */
object ViewConfigCodec {

    const val VERSION = 3

    private const val LAYOUT_ONLY = 1
    private const val LAYOUT_AND_FILTER = 2

    fun encode(config: ViewConfig): String = JSONObject()
        .put("version", VERSION)
        .put("layout", config.layout.name)
        .put(
            "filter",
            JSONObject()
                .put("statuses", JSONArray(config.filter.statusIds.sorted()))
                .put("priorities", JSONArray(config.filter.priorities.map { it.name }.sorted()))
                .put("due", config.filter.due.name),
        )
        .put(
            "sort",
            JSONObject()
                .put("key", config.sort.key.name)
                .put("direction", config.sort.direction.name),
        )
        .put("group", config.group.name)
        .put("visible", JSONArray(config.visible.map { it.name }.sorted()))
        .toString()

    fun decode(text: String): ViewConfig {
        val fallback = ViewConfig()
        val json = try {
            JSONObject(text)
        } catch (error: Exception) {
            return fallback
        }
        val version = json.optInt("version", 0)
        if (version !in LAYOUT_ONLY..VERSION) return fallback
        val layout = LayoutType.entries.firstOrNull { it.name == json.optString("layout") }
            ?: return fallback
        if (version == LAYOUT_ONLY) return ViewConfig(layout)
        val filter = decodeFilter(json.optJSONObject("filter"))
        if (version == LAYOUT_AND_FILTER) return ViewConfig(layout = layout, filter = filter)
        return ViewConfig(
            layout = layout,
            filter = filter,
            sort = decodeSort(json.optJSONObject("sort")),
            group = GroupBy.entries.firstOrNull { it.name == json.optString("group") }
                ?: GroupBy.NONE,
            visible = decodeVisible(json.optJSONArray("visible")),
        )
    }

    /** An unreadable condition is dropped rather than emptying the view. */
    private fun decodeFilter(json: JSONObject?): TaskFilter {
        if (json == null) return TaskFilter()
        return TaskFilter(
            statusIds = json.optJSONArray("statuses").strings().toSet(),
            priorities = json.optJSONArray("priorities").strings()
                .mapNotNull { name -> Priority.entries.firstOrNull { it.name == name } }
                .toSet(),
            due = DueFilter.entries.firstOrNull { it.name == json.optString("due") }
                ?: DueFilter.ANY,
        )
    }

    private fun decodeSort(json: JSONObject?): TaskSort {
        if (json == null) return TaskSort.DEFAULT
        return TaskSort(
            key = SortKey.entries.firstOrNull { it.name == json.optString("key") }
                ?: SortKey.MANUAL,
            direction = SortDirection.entries.firstOrNull { it.name == json.optString("direction") }
                ?: SortDirection.ASCENDING,
        )
    }

    /**
     * An absent property list means the view predates the setting and gets the
     * defaults. An explicitly empty list means the person chose titles only, and
     * stays empty.
     */
    private fun decodeVisible(json: JSONArray?): Set<TaskProperty> {
        if (json == null) return ViewConfig.DEFAULT_VISIBLE
        val names = json.strings()
        if (names.isEmpty()) return emptySet()
        return names.mapNotNull { name -> TaskProperty.entries.firstOrNull { it.name == name } }
            .toSet()
    }

    private fun JSONArray?.strings(): List<String> = this?.let { array ->
        (0 until array.length()).mapNotNull { index ->
            array.optString(index).takeIf { it.isNotEmpty() }
        }
    }.orEmpty()
}
