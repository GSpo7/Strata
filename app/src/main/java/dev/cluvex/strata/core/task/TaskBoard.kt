package dev.cluvex.strata.core.task

import android.content.Context
import dev.cluvex.strata.R
import dev.cluvex.strata.core.fs.OpProgress
import dev.cluvex.strata.core.i18n.tr
import dev.cluvex.strata.core.i18n.trPlural
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Shared task list for view models outside the explorer (such as the archive
 * viewer). The explorer merges these entries into its task sidebar/overlay;
 * hidden entries keep a task notification with a working cancel action.
 */
object TaskBoard {

    private val _tasks = MutableStateFlow<List<TaskState>>(emptyList())
    val tasks: StateFlow<List<TaskState>> = _tasks.asStateFlow()

    private val cancels = HashMap<Long, () -> Unit>()
    private var nextId = 1_000_000L
    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun register(
        context: Context,
        title: String,
        cancellable: Boolean = true,
        onCancel: () -> Unit = {},
    ): Long {
        init(context)
        val id = nextId++
        cancels[id] = onCancel
        _tasks.update { it + TaskState(title = title, indeterminate = true, id = id, cancellable = cancellable) }
        return id
    }

    fun progress(id: Long, p: OpProgress.Running) {
        val current = _tasks.value.firstOrNull { it.id == id } ?: return
        if (current.cancelling) return
        val next = taskState(current.title, p, id, current.cancellable)
            .copy(visible = current.visible, notified = current.notified)
        update(id) { next }
        if (next.notified) notifyTask(next)
    }

    fun setTitle(id: Long, title: String) {
        update(id) { it.copy(title = title) }
    }

    fun update(id: Long, transform: (TaskState) -> TaskState) {
        _tasks.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    fun finish(id: Long, context: Context? = null): Boolean {
        val task = _tasks.value.firstOrNull { it.id == id }
        cancels.remove(id)
        _tasks.update { list -> list.filterNot { it.id == id } }
        (context ?: appContext)?.let { TaskNotifier.clear(it, id) }
        return task?.cancelling == true
    }

    fun hide(id: Long, notify: Boolean = true) {
        val task = _tasks.value.firstOrNull { it.id == id } ?: return
        val next = task.copy(visible = false, notified = task.notified || notify)
        update(id) { next }
        if (next.notified) notifyTask(next)
    }

    fun refreshNotifications() {
        _tasks.value.filter { it.notified }.forEach(::notifyTask)
    }

    fun show(id: Long) {
        appContext?.let { TaskNotifier.clear(it, id) }
        update(id) { it.copy(visible = true, notified = false) }
    }

    fun cancel(id: Long) {
        val task = _tasks.value.firstOrNull { it.id == id } ?: return
        if (!task.cancellable || task.cancelling) return
        val next = task.copy(
            title = tr(R.string.explorer_task_cancelling),
            detail = "",
            indeterminate = true,
            cancellable = false,
            cancelling = true,
        )
        update(id) { next }
        if (next.notified) notifyTask(next)
        cancels[id]?.invoke()
    }

    private fun notifyTask(task: TaskState) {
        val context = appContext ?: return
        TaskNotifier.show(
            context,
            task.id,
            task.title,
            task.detail,
            task.indeterminate,
            task.fraction,
            task.cancellable,
        )
    }
}
