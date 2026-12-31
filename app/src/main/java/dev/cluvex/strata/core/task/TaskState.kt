package dev.cluvex.strata.core.task

import dev.cluvex.strata.core.fs.OpProgress

data class TaskState(
    val title: String,
    val detail: String = "",
    val fraction: Float = 0f,
    val indeterminate: Boolean = false,
    val id: Long = 0L,
    val cancellable: Boolean = true,
    val visible: Boolean = true,
    val notified: Boolean = false,
    val cancelling: Boolean = false,
)

fun taskState(
    title: String,
    p: OpProgress.Running,
    id: Long = 0L,
    cancellable: Boolean = true,
): TaskState {
    val fraction = when {
        p.totalBytes > 0 -> (p.doneBytes.toDouble() / p.totalBytes).toFloat()
        p.totalFiles > 0 -> p.doneFiles.toFloat() / p.totalFiles
        else -> 0f
    }
    return TaskState(
        title = title,
        detail = p.currentName,
        fraction = fraction.coerceIn(0f, 1f),
        indeterminate = p.totalBytes <= 0 && p.totalFiles <= 0,
        id = id,
        cancellable = cancellable,
    )
}
