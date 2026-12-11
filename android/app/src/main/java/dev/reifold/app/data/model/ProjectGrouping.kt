package dev.reifold.app.data.model

import dev.reifold.app.data.local.entity.FolderEntity

/**
 * A folder and the projects inside it. A group whose folder is null holds the
 * projects that sit in no folder.
 */
data class ProjectGroup(
    val folder: FolderEntity?,
    val projects: List<ProjectSummary>,
)

/**
 * The directory's order: folders in the order they were arranged, then the
 * projects that belong to none. Projects keep the order the query gave, so a
 * starred project rises inside its own group. A project that points at a folder
 * which is no longer stored is grouped with the ungrouped ones rather than
 * vanishing from the directory.
 */
fun groupProjects(
    projects: List<ProjectSummary>,
    folders: List<FolderEntity>,
): List<ProjectGroup> {
    if (folders.isEmpty()) {
        return listOf(ProjectGroup(folder = null, projects = projects))
    }
    val folderIds = folders.map { it.id }.toSet()
    val byFolder = projects
        .filter { it.project.folderId in folderIds }
        .groupBy { it.project.folderId }
    val groups = folders.map { folder ->
        ProjectGroup(folder = folder, projects = byFolder[folder.id].orEmpty())
    }
    val ungrouped = projects.filter {
        it.project.folderId == null || it.project.folderId !in folderIds
    }
    return if (ungrouped.isEmpty()) groups else groups + ProjectGroup(null, ungrouped)
}
