package dev.reifold.app.data.local

import androidx.room.TypeConverter
import dev.reifold.app.core.model.ActivityEventType
import dev.reifold.app.core.model.CustomFieldScope
import dev.reifold.app.core.model.CustomFieldType
import dev.reifold.app.core.model.LayoutType
import dev.reifold.app.core.model.Priority
import dev.reifold.app.core.model.ReminderState
import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.core.model.WorkspaceKind
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/**
 * Instants are stored as epoch milliseconds and dates as epoch days, so a
 * date-only deadline never moves when the device time zone changes.
 *
 * Enum values are stored by name. Unknown names throw rather than falling back to
 * a default: a silent default would hide a write that produced an invalid value.
 */
class Converters {

    @TypeConverter
    fun instantToEpochMillis(value: Instant?): Long? = value?.toEpochMilli()

    @TypeConverter
    fun epochMillisToInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)

    @TypeConverter
    fun dateToEpochDay(value: LocalDate?): Long? = value?.toEpochDay()

    @TypeConverter
    fun epochDayToDate(value: Long?): LocalDate? = value?.let(LocalDate::ofEpochDay)

    @TypeConverter
    fun timeToSecondOfDay(value: LocalTime?): Int? = value?.toSecondOfDay()

    @TypeConverter
    fun secondOfDayToTime(value: Int?): LocalTime? = value?.let { LocalTime.ofSecondOfDay(it.toLong()) }

    @TypeConverter
    fun fromWorkspaceKind(value: WorkspaceKind): String = value.name

    @TypeConverter
    fun toWorkspaceKind(value: String): WorkspaceKind = WorkspaceKind.valueOf(value)

    @TypeConverter
    fun fromStatusCategory(value: StatusCategory): String = value.name

    @TypeConverter
    fun toStatusCategory(value: String): StatusCategory = StatusCategory.valueOf(value)

    @TypeConverter
    fun fromPriority(value: Priority): String = value.name

    @TypeConverter
    fun toPriority(value: String): Priority = Priority.valueOf(value)

    @TypeConverter
    fun fromLayoutType(value: LayoutType): String = value.name

    @TypeConverter
    fun toLayoutType(value: String): LayoutType = LayoutType.valueOf(value)

    @TypeConverter
    fun fromCustomFieldScope(value: CustomFieldScope): String = value.name

    @TypeConverter
    fun toCustomFieldScope(value: String): CustomFieldScope = CustomFieldScope.valueOf(value)

    @TypeConverter
    fun fromCustomFieldType(value: CustomFieldType): String = value.name

    @TypeConverter
    fun toCustomFieldType(value: String): CustomFieldType = CustomFieldType.valueOf(value)

    @TypeConverter
    fun fromReminderState(value: ReminderState): String = value.name

    @TypeConverter
    fun toReminderState(value: String): ReminderState = ReminderState.valueOf(value)

    @TypeConverter
    fun fromActivityEventType(value: ActivityEventType): String = value.name

    @TypeConverter
    fun toActivityEventType(value: String): ActivityEventType = ActivityEventType.valueOf(value)
}
