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
)

/**
 * A view's settings live in one versioned object in one column, so a view can gain
 * settings without a database migration. Version 1 stored a layout; version 2 adds
 * a typed filter and still reads a version 1 view. Anything the app cannot read
 * falls back to the default view, because a project still has to open on something.
 */
object ViewConfigCodec {

    const val VERSION = 2

    private const val LAYOUT_ONLY = 1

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
        .toString()

    fun decode(text: String): ViewConfig {
        val fallback = ViewConfig()
        val json = try {
            JSONObject(text)
        } catch (error: Exception) {
            return fallback
        }
        val version = json.optInt("version", 0)
        if (version != LAYOUT_ONLY && version != VERSION) return fallback
        val layout = LayoutType.entries.firstOrNull { it.name == json.optString("layout") }
            ?: return fallback
        if (version == LAYOUT_ONLY) return ViewConfig(layout)
        return ViewConfig(
            layout = layout,
            filter = decodeFilter(json.optJSONObject("filter")),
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

    private fun JSONArray?.strings(): List<String> = this?.let { array ->
        (0 until array.length()).mapNotNull { index ->
            array.optString(index).takeIf { it.isNotEmpty() }
        }
    }.orEmpty()
}
