package dev.cluvex.strata.plugin.api

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.View
import java.io.File

/**
 * Entry point of a code plugin. The class named by the manifest's `entry`
 * field must implement this interface and have a public no-argument
 * constructor.
 */
interface StrataPlugin {
    fun onLoad(host: PluginHost)

    fun onUninstall(host: PluginHost) {}
}

interface PluginHost {
    val pluginId: String
    val context: Context

    fun registerFileOpener(extensions: List<String>, priority: Int = 0, opener: PluginFileOpener)

    fun registerScreen(screen: PluginScreen)

    fun registerMenuEntry(entry: PluginMenuEntry)

    fun overrideText(resourceName: String, value: String)

    fun setAccent(color: Int)

    fun setWallpaperColors(enabled: Boolean)

    fun openScreen(screenId: String, args: Bundle? = null): Boolean

    fun showMessage(text: String)

    fun dataDir(): File

    fun pluginDir(): File
}

class PluginFile(
    val name: String,
    val path: String?,
    val uri: Uri?,
    val mime: String,
    val size: Long,
)

fun interface PluginFileOpener {
    /** Return true when the plugin handled the file itself. */
    fun open(host: PluginHost, file: PluginFile): Boolean
}

interface PluginScreen {
    val id: String
    val title: String

    fun createView(context: Context, args: Bundle?): View
}

data class PluginMenuEntry(
    val title: String,
    val screenId: String,
    val icon: String? = null,
    val arguments: Bundle? = null,
)
