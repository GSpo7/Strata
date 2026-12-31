package dev.cluvex.strata

import dev.cluvex.strata.core.util.primaryLocale
import android.app.Application
import android.content.Context
import android.os.Build
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.request.crossfade
import coil3.svg.SvgDecoder
import coil3.video.VideoFrameDecoder
import dev.cluvex.strata.core.media.ApkIconFetcher
import dev.cluvex.strata.core.media.ApkIconKeyer
import dev.cluvex.strata.core.media.AudioArtFetcher
import dev.cluvex.strata.core.media.AudioArtKeyer
import dev.cluvex.strata.core.remote.SafFileSystem
import dev.cluvex.strata.core.root.RootManager
import dev.cluvex.strata.core.shizuku.ShizukuManager
import dev.cluvex.strata.core.dhizuku.DhizukuBridge
import dev.cluvex.strata.core.sound.SoundPoolDevice
import dev.cluvex.strata.core.sound.UiSounds
import dev.cluvex.strata.core.util.Formatters
import dev.cluvex.strata.core.util.HomeDir
import dev.cluvex.strata.core.vault.Vault
import dev.cluvex.strata.ui.i18n.AppLocales
import dev.cluvex.strata.ui.security.AppLock
import kotlinx.coroutines.launch

class StrataApp : Application(), SingletonImageLoader.Factory {

    override fun attachBaseContext(base: Context) {
        val wrapped = AppLocales.wrap(base)
        super.attachBaseContext(
            if (dev.cluvex.strata.core.plugin.PluginRuntime.hasTextOverrides(wrapped)) {
                dev.cluvex.strata.core.plugin.PluginContext(wrapped)
            } else {
                wrapped
            },
        )
    }

    override fun onCreate() {
        super.onCreate()
        dev.cluvex.strata.core.text.StgxRegistry.reload(this)
        dev.cluvex.strata.core.text.mtsx.MtsxCatalog.init(this)
        dev.cluvex.strata.core.archive.DshzArchive.stagingRoot = cacheDir
        dev.cluvex.strata.core.archive.GshzArchive.stagingRoot = cacheDir
        dev.cluvex.strata.core.archive.ChmArchive.stagingRoot = cacheDir
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
            dev.cluvex.strata.core.text.mtsx.MtsxCatalog.warm()
        }
        AppLocales.install(this)
        dev.cluvex.strata.core.plugin.PluginRuntime.reload(this)
        Formatters.locale = resources.configuration.primaryLocale()
        Vault.init(filesDir, cacheDir)
        runCatching { HomeDir.ensure(filesDir) }
        dev.cluvex.strata.core.data.PasswordStore.init(filesDir)
        AppLock.track(this)
        RootManager.init(this)
        dev.cluvex.strata.core.task.TaskBoard.init(this)
        SafFileSystem.appContext = this
        runCatching { ShizukuManager.init(this) }
        runCatching { DhizukuBridge.init(this) }
        runCatching { UiSounds.device = SoundPoolDevice(this).also { it.trackActivities(this) } }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(VideoFrameDecoder.Factory())
                if (Build.VERSION.SDK_INT >= 28) add(AnimatedImageDecoder.Factory()) else add(GifDecoder.Factory())
                add(SvgDecoder.Factory())
                add(ApkIconFetcher.Factory())
                add(ApkIconKeyer())
                add(AudioArtFetcher.Factory())
                add(AudioArtKeyer())
            }
            .crossfade(true)
            .build()
}
