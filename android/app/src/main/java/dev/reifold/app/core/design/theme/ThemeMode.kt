package dev.reifold.app.core.design.theme

/** Which palette the app renders. */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    AMOLED,
    ;

    companion object {
        /** Unknown or missing stored values fall back to following the system. */
        fun fromStoredName(name: String?): ThemeMode =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}
