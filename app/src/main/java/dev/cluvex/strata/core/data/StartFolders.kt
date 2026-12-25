package dev.cluvex.strata.core.data

import dev.cluvex.strata.core.model.BehaviorPrefs
import dev.cluvex.strata.core.model.StartFolder
import dev.cluvex.strata.core.remote.RemoteUri

object StartFolders {

    data class StartPaths(val left: String, val middle: String, val right: String)

    fun resolve(b: BehaviorPrefs, last: LastFolders, home: String): StartPaths {
        fun one(own: StartFolder?, ownPath: String, lastPath: String?): String {
            val sf = own ?: b.startFolder
            val sp = if (own != null) ownPath else b.startPath
            return when (sf) {
                StartFolder.HOME -> home
                StartFolder.LAST -> usable(lastPath, home)
                StartFolder.CUSTOM -> usable(sp, home)
            }
        }
        return StartPaths(
            left = one(b.leftStart, b.leftPath, last.left),
            middle = one(b.middleStart, b.middlePath, last.middle),
            right = one(b.rightStart, b.rightPath, last.right),
        )
    }

    private fun usable(path: String?, home: String): String {
        val p = path?.trim()?.takeIf { it.isNotEmpty() && !it.contains('\u0000') } ?: return home
        if (RemoteUri.isRemote(p)) return p
        if (!p.startsWith("/")) return home
        return p.trimEnd('/').ifEmpty { "/" }
    }
}
