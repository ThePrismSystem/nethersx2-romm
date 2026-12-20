// SPDX-License-Identifier: GPL-2.0-or-later

package io.github.theprismsystem.nethersx2.romm

import android.app.Activity
import android.app.Application.ActivityLifecycleCallbacks
import android.content.res.loader.ResourcesLoader
import android.os.Bundle
import io.github.theprismsystem.romm.sync.RomMGameSession
import io.github.theprismsystem.romm.ui.RomMGameOverlay
import kotlinx.coroutines.Job

/** Follows NetherSX2's own screens: its game list and the running game. */
internal class Screens(private val resources: ResourcesLoader) : ActivityLifecycleCallbacks {
    private companion object {
        const val LIST = "xyz.aethersx2.android.MainActivity"
        const val GAME = "xyz.aethersx2.android.EmulationActivity"
    }

    private val overlays = HashMap<Activity, Job>()

    private val Activity.isList get() = javaClass.name == LIST
    private val Activity.isGame get() = javaClass.name == GAME

    /** Once the screen has its content, which the overlay goes over. */
    override fun onActivityPostCreated(activity: Activity, savedInstanceState: Bundle?) {
        if (activity.isList || activity.isGame) activity.resources.addLoaders(resources)
        if (activity.isGame) overlays[activity] = RomMGameOverlay.addToPlain(activity)
    }

    override fun onActivityStarted(activity: Activity) {
        if (activity.isList) Library.onShown(activity)
    }

    override fun onActivityStopped(activity: Activity) {
        if (activity.isList) Library.onHidden(activity)
    }

    /** The emulator has stopped by now: its screen waits for that before it goes. */
    override fun onActivityDestroyed(activity: Activity) {
        if (!activity.isGame) return
        overlays.remove(activity)?.cancel()
        if (!activity.isChangingConfigurations) RomMGameSession.stopped()
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
}
