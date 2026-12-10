package dev.reifold.app.data.model

import dev.reifold.app.data.local.entity.CustomFieldDefinitionEntity
import org.json.JSONArray

/**
 * The fixed choices of a select property, stored as a JSON array of strings in
 * the definition. Parsing is tolerant of a damaged value so a screen can still
 * draw the property, but a value that is not one of the choices is never stored.
 */
object CustomFieldOptions {

    fun encode(options: List<String>): String =
        JSONArray(options).toString()

    fun decode(definition: CustomFieldDefinitionEntity): List<String> {
        val text = definition.optionsJson ?: return emptyList()
        val array = try {
            JSONArray(text)
        } catch (error: Exception) {
            return emptyList()
        }
        return (0 until array.length()).mapNotNull { index ->
            array.optString(index).takeIf { it.isNotEmpty() }
        }
    }
}
