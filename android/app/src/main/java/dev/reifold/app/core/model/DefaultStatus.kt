package dev.reifold.app.core.model

/** A status every new project starts with. Users rename and reorder them freely. */
data class DefaultStatus(
    val name: String,
    val category: StatusCategory,
)
