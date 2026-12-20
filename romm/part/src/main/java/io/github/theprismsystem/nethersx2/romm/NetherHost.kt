// SPDX-License-Identifier: GPL-2.0-or-later

package io.github.theprismsystem.nethersx2.romm

import android.content.Context
import android.content.res.loader.ResourcesLoader
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import io.github.theprismsystem.romm.RomMFile
import io.github.theprismsystem.romm.RomMHost
import io.github.theprismsystem.romm.ui.StreamingStatsPreference
import kotlinx.coroutines.delay
import xyz.aethersx2.android.NativeLibrary
import java.io.File

/** What the RomM kit needs from NetherSX2. */
internal class NetherHost(private val app: Context, private val resources: ResourcesLoader) : RomMHost {
    private companion object {
        const val PS2 = "ps2"
        const val POLL_MS = 100L
    }

    override val tabsBySlug = mapOf(PS2 to PS2)

    override val platformsJson = """["$PS2"]"""

    /** NetherSX2 reads a disc from one thread, a .chd in hunks of some kilobytes. */
    override val engineTuningJson = """{"cache":{"block_size_mib":1.0,"foreground_slots":4,""" +
        """"background_workers":4,"read_ahead":{"maximum_blocks":64},""" +
        """"progressive":{"minimum_open_seconds":5.0,"minimum_read_calls":64}}}"""

    override val supportsSaveStates = true

    override val streamingStats = StreamingStatsPreference(app)

    /** On the shared storage: the streaming cache can take several gigabytes. */
    override fun userDirectory(): File = app.getExternalFilesDir(null) ?: app.filesDir

    /** The emulator picks its folders when its first screen opens, or when a game is prepared. */
    override fun directoriesReady() = NativeLibrary.getDataDirectory() != null

    override suspend fun awaitDirectories() {
        while (!directoriesReady()) delay(POLL_MS)
    }

    override fun requestLibraryRescan() = Library.requestRescan()

    override fun onCoversChanged() = Library.check()

    override fun isSupportedFileName(name: String) = GameRules.isSupportedFileName(name)

    override fun isListed(file: RomMFile) = Library.isListed(file)

    override fun learnGame(path: String) = NetherSaves.giveCard(path)

    override fun screenContext(base: Context): Context = PartContext(base, resources)

    override fun applyTheme(activity: AppCompatActivity) {
        AppCompatDelegate.setDefaultNightMode(
            when (Library.settings.getString("UI/Theme", null)) {
                "light" -> AppCompatDelegate.MODE_NIGHT_NO
                "dark" -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            },
        )
        activity.setTheme(R.style.Theme_NetherSX2_RomM)
    }

    override fun materialTheme(context: Context) = R.style.Theme_NetherSX2_RomM
}
