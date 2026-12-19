package dev.cluvex.strata.core.util

import android.content.res.Configuration
import java.util.Locale

/** Primary locale of a configuration; the locale list exists on API 24 and above. */
fun Configuration.primaryLocale(): Locale =
    if (locales.isEmpty) Locale.getDefault() else locales[0]
