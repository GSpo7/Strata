package dev.cluvex.strata.core.plugin

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Resources
import java.util.Locale

class PluginContext(base: Context) : ContextWrapper(base) {
    private val pluginResources by lazy { PluginResources(base.resources) }

    override fun getResources(): Resources = pluginResources
}

@Suppress("DEPRECATION")
class PluginResources(private val base: Resources) : Resources(base.assets, base.displayMetrics, base.configuration) {
    override fun getString(id: Int): String = PluginRuntime.textFor(base, id) ?: super.getString(id)

    override fun getString(id: Int, vararg formatArgs: Any?): String {
        val override = PluginRuntime.textFor(base, id) ?: return super.getString(id, *formatArgs)
        val locale = if (configuration.locales.isEmpty()) Locale.getDefault() else configuration.locales[0]
        return runCatching { String.format(locale, override, *formatArgs) }.getOrDefault(override)
    }

    override fun getText(id: Int): CharSequence = PluginRuntime.textFor(base, id) ?: super.getText(id)

    override fun getText(id: Int, defValue: CharSequence?): CharSequence =
        PluginRuntime.textFor(base, id) ?: super.getText(id, defValue)

    override fun getQuantityText(id: Int, quantity: Int): CharSequence {
        val override = PluginRuntime.textFor(base, id) ?: return super.getQuantityText(id, quantity)
        val locale = if (configuration.locales.isEmpty()) Locale.getDefault() else configuration.locales[0]
        return runCatching { String.format(locale, override, quantity) }.getOrDefault(override)
    }

    override fun getQuantityString(id: Int, quantity: Int, vararg formatArgs: Any?): String {
        val override = PluginRuntime.textFor(base, id) ?: return super.getQuantityString(id, quantity, *formatArgs)
        val locale = if (configuration.locales.isEmpty()) Locale.getDefault() else configuration.locales[0]
        return runCatching { String.format(locale, override, quantity, *formatArgs) }.getOrDefault(override)
    }
}
