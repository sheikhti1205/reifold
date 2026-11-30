package dev.reifold.app.data.view

import dev.reifold.app.core.model.LayoutType
import org.json.JSONObject

/**
 * What a saved view draws. Only settings a renderer honours are stored, so a view
 * cannot promise more than the interface shows.
 */
data class ViewConfig(val layout: LayoutType = LayoutType.LIST)

/**
 * A view's settings live in one versioned object in one column, so a view can gain
 * settings without a database migration. Anything the app cannot read falls back
 * to the default view, because a project still has to open on something.
 */
object ViewConfigCodec {

    const val VERSION = 1

    fun encode(config: ViewConfig): String = JSONObject()
        .put("version", VERSION)
        .put("layout", config.layout.name)
        .toString()

    fun decode(text: String): ViewConfig {
        val fallback = ViewConfig()
        val json = try {
            JSONObject(text)
        } catch (error: Exception) {
            return fallback
        }
        if (json.optInt("version", 0) != VERSION) return fallback
        val layout = json.optString("layout")
        return ViewConfig(
            LayoutType.entries.firstOrNull { it.name == layout } ?: return fallback,
        )
    }
}
