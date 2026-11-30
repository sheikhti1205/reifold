package dev.reifold.app.app

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import dev.reifold.app.R

/** The five locked top-level destinations, in navigation order. */
enum class TopDestination(
    @param:StringRes val labelRes: Int,
    @param:DrawableRes val iconRes: Int,
) {
    HOME(R.string.destination_home, R.drawable.ic_home),
    WORK(R.string.destination_work, R.drawable.ic_work),
    MY_TASKS(R.string.destination_my_tasks, R.drawable.ic_checklist),
    INBOX(R.string.destination_inbox, R.drawable.ic_inbox),
    YOU(R.string.destination_you, R.drawable.ic_person),
}
