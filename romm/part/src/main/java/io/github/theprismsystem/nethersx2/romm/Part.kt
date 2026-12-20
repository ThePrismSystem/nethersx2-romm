// SPDX-License-Identifier: GPL-2.0-or-later

package io.github.theprismsystem.nethersx2.romm

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.res.loader.ResourcesLoader
import android.view.Menu
import io.github.theprismsystem.nethersx2.loader.RomM
import io.github.theprismsystem.nethersx2.loader.RomMPart
import io.github.theprismsystem.romm.RomMManager
import io.github.theprismsystem.romm.RomMNative
import io.github.theprismsystem.romm.sync.RomMSaveSync
import io.github.theprismsystem.romm.ui.RomMPlayActivity
import io.github.theprismsystem.romm.ui.RomMSavesActivity
import xyz.aethersx2.android.GameListEntry
import xyz.aethersx2.android.NativeLibrary

/** What the loader calls. NetherSX2's intents name a game's path in "bootPath"; without it they start the BIOS. */
class Part : RomMPart {
    private companion object {
        const val BOOT_PATH = "bootPath"
        const val GRANTS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }

    override fun start(app: Application, resources: ResourcesLoader) {
        app.resources.addLoaders(resources)
        System.loadLibrary("romm-kit")
        RomMSaveSync.install(NetherSaves)
        RomMManager.initialize(app, NetherHost(app, resources))
        app.registerActivityLifecycleCallbacks(Screens(resources))
        Library.start(app)
    }

    override fun prepares(game: Intent): Boolean {
        val path = game.getStringExtra(BOOT_PATH) ?: return false
        return RomMManager.prefs.hasCredentials || Library.isInRomM(path)
    }

    override fun preparation(context: Context, game: Intent): Intent {
        // As the emulator's screen would do now. RomM needs its folders and its game list.
        NativeLibrary.initializeOnce(context.applicationContext, true)
        val path = checkNotNull(game.getStringExtra(BOOT_PATH))
        val start = RomM.ready(Intent(game).setFlags(game.flags and GRANTS)).putExtra(BOOT_PATH, Library.bootPath(path))
        return RomMPlayActivity.intent(context, Library.kitPath(path), start)
    }

    override fun onGameMenu(activity: Activity, menu: Menu, game: GameListEntry) {
        val path = Library.kitPath(game.path ?: return)
        if (!RomMSaveSync.canPick(path)) return
        menu.add(activity.getString(R.string.romm_saves)).setOnMenuItemClickListener {
            activity.startActivity(RomMSavesActivity.intent(activity, path))
            true
        }
    }

    /** The loading bar goes once the game no longer waits for its data. */
    override fun onGameRunning() = RomMNative.frameShown()
}
