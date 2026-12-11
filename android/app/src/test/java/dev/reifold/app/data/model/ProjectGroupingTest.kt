package dev.reifold.app.data.model

import dev.reifold.app.data.local.entity.FolderEntity
import dev.reifold.app.data.local.entity.ProjectEntity
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The directory groups its projects by folder, keeps the order they were arranged
 * in, and never drops a project because its folder is missing.
 */
class ProjectGroupingTest {

    private val at = Instant.parse("2026-12-11T02:00:00Z")

    private fun folder(id: String, name: String, order: Int) = FolderEntity(
        id = id,
        workspaceId = "workspace",
        name = name,
        sortOrder = order,
        createdAt = at,
        updatedAt = at,
    )

    private fun project(id: String, folderId: String? = null, starred: Boolean = false) =
        ProjectSummary(
            project = ProjectEntity(
                id = id,
                workspaceId = "workspace",
                name = id,
                folderId = folderId,
                isStarred = starred,
                createdAt = at,
                updatedAt = at,
            ),
            activeTaskCount = 0,
        )

    @Test
    fun withoutFoldersEveryProjectIsOneGroup() {
        val projects = listOf(project("b"), project("a"))

        val groups = groupProjects(projects, emptyList())

        assertEquals(1, groups.size)
        assertNull(groups.single().folder)
        assertEquals(listOf("b", "a"), groups.single().projects.map { it.project.id })
    }

    @Test
    fun foldersComeFirstInTheirOrderAndTheRestFollow() {
        val projects = listOf(
            project("loose", null),
            project("later", "next"),
            project("now", "this"),
        )

        val groups = groupProjects(
            projects,
            listOf(folder("this", "This quarter", 0), folder("next", "Next quarter", 1)),
        )

        assertEquals(listOf("this", "next", null), groups.map { it.folder?.id })
        assertEquals(listOf("now"), groups[0].projects.map { it.project.id })
        assertEquals(listOf("later"), groups[1].projects.map { it.project.id })
        assertEquals(listOf("loose"), groups[2].projects.map { it.project.id })
    }

    @Test
    fun anEmptyFolderStillAppears() {
        val groups = groupProjects(emptyList(), listOf(folder("this", "This quarter", 0)))

        assertEquals(1, groups.size)
        assertTrue(groups.single().projects.isEmpty())
    }

    @Test
    fun aProjectInAMissingFolderFallsBackToTheUngroupedOnes() {
        val projects = listOf(project("orphan", "gone"))

        val groups = groupProjects(projects, listOf(folder("this", "This quarter", 0)))

        assertEquals(2, groups.size)
        assertEquals(listOf("orphan"), groups.last().projects.map { it.project.id })
    }

    @Test
    fun starredProjectsKeepTheirPlaceInsideTheirOwnFolder() {
        val projects = listOf(
            project("starred", "this", starred = true),
            project("plain", "this"),
        )

        val groups = groupProjects(projects, listOf(folder("this", "This quarter", 0)))

        assertEquals(
            listOf("starred", "plain"),
            groups.single().projects.map { it.project.id },
        )
    }
}
