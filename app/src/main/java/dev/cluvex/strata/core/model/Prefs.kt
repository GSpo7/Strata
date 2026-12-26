package dev.cluvex.strata.core.model

import androidx.annotation.StringRes
import dev.cluvex.strata.R

enum class ViewMode(@StringRes val label: Int) {
    LIST(R.string.model_view_list),
    GRID(R.string.model_view_grid),
}

enum class DateStyle {
    COMPACT,
    ISO,
    LONG,
    RELATIVE,
}

enum class SizeUnits {
    BINARY,
    DECIMAL,
}

enum class NameMode(@StringRes val label: Int) {
    SINGLE_LINE(R.string.name_mode_single_line),
    WRAP(R.string.name_mode_wrap),
    MARQUEE(R.string.name_mode_marquee),
}

data class ListPrefs(
    val viewMode: ViewMode = ViewMode.LIST,
    val thumbnails: Boolean = true,
    val apkIcons: Boolean = true,
    val showDate: Boolean = true,
    val showSize: Boolean = true,
    val dateStyle: DateStyle = DateStyle.COMPACT,
    val use24Hour: Boolean = true,
    val sizeUnits: SizeUnits = SizeUnits.BINARY,
    val wrapNames: Boolean = false,
    val nameMode: NameMode = NameMode.SINGLE_LINE,
    val showExtensions: Boolean = true,
    val persianCalendar: Boolean = true,
)

enum class StartFolder(@StringRes val label: Int) {
    HOME(R.string.model_start_home),
    LAST(R.string.model_start_last),
    CUSTOM(R.string.model_start_custom),
}

enum class DropAction(@StringRes val label: Int) {
    ASK(R.string.model_drop_ask),
    COPY(R.string.model_drop_copy),
    MOVE(R.string.model_drop_move),
}

data class BehaviorPrefs(
    val startFolder: StartFolder = StartFolder.HOME,
    val startPath: String = "",
    val leftStart: StartFolder? = null,
    val leftPath: String = "",
    val rightStart: StartFolder? = null,
    val rightPath: String = "",
    val middleStart: StartFolder? = null,
    val middlePath: String = "",
    val doubleBackToExit: Boolean = true,
    val iconTapSelects: Boolean = true,
    val dragAndDrop: Boolean = true,
    val dragSelectedOnly: Boolean = false,
    val keepScreenOnTasks: Boolean = false,
    val dropAction: DropAction = DropAction.MOVE,
    val dropOpenDelayMs: Int = 950,
)

enum class ConflictChoice(@StringRes val label: Int) {
    ASK(R.string.model_conflict_ask),
    KEEP_BOTH(R.string.common_keep_both),
    OVERWRITE(R.string.common_replace),
    SKIP(R.string.common_skip),
}

data class OperationPrefs(
    val conflict: ConflictChoice = ConflictChoice.ASK,
    val keepModifiedTime: Boolean = true,
)

data class BackupPrefs(
    val enabled: Boolean = false,
    val timestamped: Boolean = true,
    val bookmarks: Boolean = true,
    val commandFavorites: Boolean = true,
)

enum class LockDelay(val seconds: Int, @StringRes val label: Int) {
    IMMEDIATELY(0, R.string.model_lock_immediately),
    SECONDS_30(30, R.string.model_lock_30_seconds),
    MINUTE_1(60, R.string.model_lock_1_minute),
    MINUTES_5(300, R.string.model_lock_5_minutes),
    MINUTES_15(900, R.string.model_lock_15_minutes),
}

data class SecurityPrefs(
    val secureScreen: Boolean = false,
    val appLock: Boolean = false,
    val lockDelay: LockDelay = LockDelay.IMMEDIATELY,
    val vaultLockDelay: LockDelay = LockDelay.MINUTE_1,
)

enum class ReaderTheme(@StringRes val label: Int) {
    PAPER(R.string.model_reader_paper),
    SEPIA(R.string.model_reader_sepia),
    NIGHT(R.string.model_reader_night),
}

data class ReaderPrefs(
    val theme: ReaderTheme = ReaderTheme.PAPER,
    val keepScreenOn: Boolean = true,
)
