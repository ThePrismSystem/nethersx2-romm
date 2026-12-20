// SPDX-License-Identifier: GPL-2.0-or-later

package io.github.theprismsystem.nethersx2.romm

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import android.view.Menu
import android.view.View
import android.view.ViewTreeObserver.OnWindowFocusChangeListener
import androidx.core.content.edit
import io.github.theprismsystem.romm.RomMCovers
import io.github.theprismsystem.romm.RomMFile
import io.github.theprismsystem.romm.RomMFileAddress
import io.github.theprismsystem.romm.RomMManager
import io.github.theprismsystem.romm.RomMPaths
import io.github.theprismsystem.romm.ui.RomMSettingsActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import xyz.aethersx2.android.GameListEntry
import xyz.aethersx2.android.NativeLibrary
import java.io.File

/**
 * NetherSX2's game list with the games in RomM. They are in a folder of the kit's provider, which
 * NetherSX2 searches like the folders that the player picked. It reads every disc's serial the first
 * time and remembers it.
 */
@SuppressLint("StaticFieldLeak") // the list's screen, from its start to its stop
internal object Library {
    private const val TAG = "RomM"
    private const val FOLDERS = "GameList/RecursivePaths"
    private const val RESOURCES = "xyz.aethersx2.android" // the app's ID is another, its resources kept theirs

    /** NetherSX2's own settings. */
    lateinit var settings: SharedPreferences
        private set

    private lateinit var discStore: SharedPreferences
    private lateinit var folder: Uri
    private val checking = Mutex()

    private var screen: Activity? = null // main thread
    private var rescanWanted = false // main thread
    @Volatile private var alsoOnDevice: Set<Long> = emptySet()

    fun start(app: Application) {
        settings = app.getSharedPreferences("${app.packageName}_preferences", Context.MODE_PRIVATE)
        discStore = app.getSharedPreferences("romm_discs", Context.MODE_PRIVATE)
        folder = RomMFileAddress.folderUri(app)
        includeRomM()
        RomMManager.scope.launch(Dispatchers.Main) {
            RomMManager.status.map { RomMManager.prefs.hasCredentials }.distinctUntilChanged().drop(1).collect { requestRescan() }
        }
    }

    /** Has NetherSX2 search RomM's folder, for as long as the player is signed in. */
    private fun includeRomM() {
        val before = settings.getStringSet(FOLDERS, null).orEmpty()
        val others = before.filterNotTo(HashSet()) { it == folder.toString() }
        val after = if (RomMManager.prefs.hasCredentials) others + folder.toString() else others
        if (after != before) settings.edit { putStringSet(FOLDERS, after) }
    }

    // A game's path in NetherSX2, and the kit's

    private fun fileIdOf(path: String): Long? =
        if (path.startsWith("content:") || path.startsWith("romm:")) (RomMFileAddress.of(Uri.parse(path)) as? RomMFileAddress.Game)?.fileId else null

    fun isInRomM(path: String) = fileIdOf(path) != null

    /** What the kit knows a game by: its romm:// path, or for one on the device its own path. */
    fun kitPath(path: String): String {
        val fileId = fileIdOf(path) ?: return path
        return RomMPaths.build(fileId, Uri.parse(path).lastPathSegment.orEmpty().substringAfterLast('/'))
    }

    /** What NetherSX2 opens a game by; the same as in its list, which has the game's settings. */
    fun bootPath(path: String): String {
        val fileId = fileIdOf(path) ?: return path
        val name = RomMManager.fileForPath(kitPath(path))?.filename ?: kitPath(path).substringAfterLast('/')
        return DocumentsContract.buildDocumentUriUsingTree(folder, "$fileId/$name").toString()
    }

    private fun entries(): List<GameListEntry> =
        if (NativeLibrary.getDataDirectory() == null) emptyList() else NativeLibrary.getGameListEntries()?.toList().orEmpty()

    private fun keyOf(entry: GameListEntry) = GameRules.keyOf(entry.serial, entry.crc)

    /** NetherSX2's entry for a game, by the kit's path; null if it hasn't read the disc. */
    fun entryOf(path: String): GameListEntry? {
        val fileId = RomMPaths.fileId(path)
        return entries().firstOrNull { if (fileId == null) it.path == path else fileIdOf(it.path) == fileId }
    }

    fun isListed(file: RomMFile) = file.fileId !in alsoOnDevice

    // The list's screen

    fun onShown(activity: Activity) {
        screen = activity
        activity.window.decorView.viewTreeObserver.addOnWindowFocusChangeListener(focus)
        menuOf(activity)?.findItem(idOf(activity, "action_romm"))?.setOnMenuItemClickListener {
            activity.startActivity(Intent(activity, RomMSettingsActivity::class.java))
            false // NetherSX2 then closes the menu
        }
        if (rescanWanted) activity.window.decorView.post(::requestRescan)
    }

    fun onHidden(activity: Activity) {
        activity.window.decorView.viewTreeObserver.removeOnWindowFocusChangeListener(focus)
        if (screen == activity) screen = null
    }

    /** The list's screen has the focus again after a search, whose progress is in a dialog. */
    private val focus = OnWindowFocusChangeListener { focused -> if (focused) check() }

    @SuppressLint("DiscouragedApi")
    private fun idOf(activity: Activity, name: String) = activity.resources.getIdentifier(name, "id", RESOURCES)

    /** Null while NetherSX2 asks for access to all files: the screen has no content then. */
    private fun menuOf(activity: Activity): Menu? {
        val navigation = activity.findViewById<View>(idOf(activity, "nav_view")) ?: return null
        return navigation.javaClass.getMethod("getMenu").invoke(navigation) as Menu
    }

    /** Searches the games again, now or when the list is next shown. */
    fun requestRescan() {
        val activity = screen
        rescanWanted = activity == null
        includeRomM()
        if (activity == null) return
        RomMManager.onScanStarted()
        menuOf(activity)?.performIdentifierAction(idOf(activity, "action_scan_for_new_games"), 0)
    }

    /** Compares the list with RomM after a search, and searches again if that changes what it shows. */
    fun check() {
        if (!RomMManager.prefs.hasCredentials) return
        RomMManager.scope.launch {
            val changed = checking.withLock { runCatching { compare() }.onFailure { Log.e(TAG, "Comparing the game list failed", it) } }
            if (changed.getOrDefault(false)) withContext(Dispatchers.Main) { requestRescan() }
        }
    }

    /** Whether the list should be read again. */
    private fun compare(): Boolean {
        RomMManager.gamePaths() // reads the stored list if that hasn't happened yet
        val catalog = RomMManager.catalog
        val (inRomM, local) = entries().partition { fileIdOf(it.path) != null }
        rememberDiscs(inRomM)
        val discs = discStore.all.mapNotNull { (id, key) -> id.toLongOrNull()?.let { it to key as String } }.toMap()
        val onDevice = local.map { OnDevice(it.path, keyOf(it)) }

        RomMManager.onGamesScanned(catalog.mapTo(HashSet()) { it.path }, GameRules.links(onDevice, catalog, discs))
        RomMManager.onScanFinished()

        val hidden = GameRules.alsoOnDevice(onDevice, catalog, discs)
        val changed = hidden != alsoOnDevice
        alsoOnDevice = hidden
        return addCovers(inRomM) || changed
    }

    private fun rememberDiscs(inRomM: List<GameListEntry>) = discStore.edit {
        for (entry in inRomM) keyOf(entry)?.let { putString(fileIdOf(entry.path).toString(), it) }
    }

    /** Puts RomM's covers where NetherSX2 looks for them; whether there are new ones. */
    private fun addCovers(inRomM: List<GameListEntry>): Boolean {
        var added = false
        for (entry in inRomM) {
            if (entry.coverPath != null) continue
            val cover = RomMCovers.coverFile(RomMManager.fileForPath(kitPath(entry.path))?.romId) ?: continue
            val target = File(entry.getSaveCoverPath("png"))
            if (target.exists()) continue
            target.parentFile?.mkdirs()
            cover.copyTo(target)
            added = true
        }
        return added
    }
}
