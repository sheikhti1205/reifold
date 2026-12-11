package dev.reifold.app.core.model

/** A workspace is the container every project and task belongs to. */
enum class WorkspaceKind { PERSONAL, TEAM }

/**
 * Completion is decided by the category, never by the status label, so renaming
 * "Done" to anything else does not change project progress.
 */
enum class StatusCategory { NOT_STARTED, ACTIVE, DONE }

enum class Priority { NONE, LOW, MEDIUM, HIGH, URGENT }

/** Only layouts with a renderer and tests are selectable. */
enum class LayoutType { LIST, BOARD }

enum class CustomFieldScope { WORKSPACE, PROJECT }

enum class CustomFieldType { TEXT, NUMBER, DATE, SINGLE_SELECT, MULTI_SELECT, CHECKBOX, URL }

enum class ReminderState { PENDING, DELIVERED, DISMISSED, FAILED }

enum class ActivityEventType {
    CREATED,
    UPDATED,
    COMPLETED,
    REOPENED,
    ARCHIVED,
    RESTORED,
    DELETED,

    /** A reminder set on a task, and one taken off it. */
    REMINDER_SET,
    REMINDER_CLEARED,
}
