package dev.cluvex.strata.core.model

/** The three explorer columns. */
enum class Pane {
    LEFT, CENTER, RIGHT;

    /** Left and right panes keep the two pane behaviour; the middle one is special. */
    val isEdge: Boolean get() = this != CENTER

    /** The pane two pane actions copy to, the middle pane falls back to the right one. */
    val counterpart: Pane
        get() = when (this) {
            LEFT -> RIGHT
            RIGHT -> LEFT
            CENTER -> RIGHT
        }

    val other: Pane get() = counterpart
}

/** How many panes the explorer shows. */
enum class PaneMode {
    SINGLE, DUAL, TRIPLE;

    val paneCount: Int get() = when (this) {
        SINGLE -> 1
        DUAL -> 2
        TRIPLE -> 3
    }

    /** Panes shown in this mode, in screen order, with the active one first for [SINGLE]. */
    fun panes(active: Pane): List<Pane> = when (this) {
        SINGLE -> listOf(active)
        DUAL -> listOf(Pane.LEFT, Pane.RIGHT)
        TRIPLE -> listOf(Pane.LEFT, Pane.CENTER, Pane.RIGHT)
    }
}

/** Picks a pane that the given mode can show; the middle pane falls back to the left one. */
fun Pane.visibleIn(mode: PaneMode): Pane = when {
    mode == PaneMode.TRIPLE -> this
    mode == PaneMode.DUAL && !isEdge -> Pane.LEFT
    else -> this
}
