package dev.reifold.app.core.model

/**
 * The colour a project can carry in the directory. It is presentation only: the
 * name is always shown beside it, and text never takes this colour. The stored
 * value is the enum name, so an unknown value from a later version is dropped
 * rather than kept as an unreadable string.
 */
enum class ProjectColour {
    SLATE,
    INDIGO,
    MOSS,
    CLAY,
    ;

    companion object {
        fun fromStoredName(name: String?): ProjectColour? =
            entries.firstOrNull { it.name == name }
    }
}
