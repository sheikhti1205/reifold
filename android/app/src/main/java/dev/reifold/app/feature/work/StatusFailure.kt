package dev.reifold.app.feature.work

/**
 * A status refusal belongs in the dialog of the project that produced it. The
 * screen keeps one message slot, so a dialog only takes the message when its own
 * project id matches the one recorded with the failure.
 */
internal fun statusFailureBelongsTo(
    dialogProject: String?,
    failureProject: String?,
    isStatusFailure: Boolean,
): Boolean = dialogProject != null && dialogProject == failureProject && isStatusFailure
