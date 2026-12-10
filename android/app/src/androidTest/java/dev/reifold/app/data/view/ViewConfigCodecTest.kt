package dev.reifold.app.data.view

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.reifold.app.core.model.LayoutType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The codec runs on the device because it uses the platform JSON reader. Each
 * version that shipped must still open, and an unreadable setting must fall back
 * rather than empty the view.
 */
@RunWith(AndroidJUnit4::class)
class ViewConfigCodecTest {

    @Test
    fun `version three round trips every setting`() {
        val config = ViewConfig(
            layout = LayoutType.BOARD,
            filter = TaskFilter(statusIds = setOf("doing"), due = DueFilter.NEXT_SEVEN_DAYS),
            sort = TaskSort(SortKey.PRIORITY, SortDirection.DESCENDING),
            group = GroupBy.STATUS,
            visible = setOf(TaskProperty.DUE_DATE, TaskProperty.NOTE),
        )

        val decoded = ViewConfigCodec.decode(ViewConfigCodec.encode(config))

        assertEquals(config, decoded)
    }

    @Test
    fun `an empty property list is remembered as titles only`() {
        val config = ViewConfig(visible = emptySet())

        assertEquals(emptySet<TaskProperty>(), ViewConfigCodec.decode(ViewConfigCodec.encode(config)).visible)
    }

    @Test
    fun `a version one view still opens`() {
        val stored = """{"version":1,"layout":"BOARD"}"""

        val decoded = ViewConfigCodec.decode(stored)

        assertEquals(LayoutType.BOARD, decoded.layout)
        assertEquals(TaskFilter(), decoded.filter)
        assertEquals(TaskSort.DEFAULT, decoded.sort)
        assertEquals(GroupBy.NONE, decoded.group)
        assertEquals(ViewConfig.DEFAULT_VISIBLE, decoded.visible)
    }

    @Test
    fun `a version two view keeps its filter and gains the defaults`() {
        val stored = """
            {"version":2,"layout":"LIST",
             "filter":{"statuses":["doing"],"priorities":["HIGH"],"due":"TODAY"}}
        """.trimIndent()

        val decoded = ViewConfigCodec.decode(stored)

        assertEquals(
            TaskFilter(
                statusIds = setOf("doing"),
                priorities = setOf(dev.reifold.app.core.model.Priority.HIGH),
                due = DueFilter.TODAY,
            ),
            decoded.filter,
        )
        assertEquals(TaskSort.DEFAULT, decoded.sort)
        assertEquals(ViewConfig.DEFAULT_VISIBLE, decoded.visible)
    }

    @Test
    fun `an unknown group name falls back to no grouping`() {
        val stored = """
            {"version":3,"layout":"LIST","group":"SOMETHING",
             "sort":{"key":"TITLE","direction":"ASCENDING"},"visible":[]}
        """.trimIndent()

        val decoded = ViewConfigCodec.decode(stored)

        assertEquals(GroupBy.NONE, decoded.group)
        assertEquals(SortKey.TITLE, decoded.sort.key)
    }

    @Test
    fun `unreadable text falls back to the default view`() {
        val decoded = ViewConfigCodec.decode("not json at all")

        assertEquals(ViewConfig.DEFAULT, decoded)
        assertTrue(decoded.visible.isNotEmpty())
    }
}
