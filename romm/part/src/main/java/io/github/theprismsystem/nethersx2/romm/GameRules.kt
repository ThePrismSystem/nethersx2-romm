// SPDX-License-Identifier: GPL-2.0-or-later

package io.github.theprismsystem.nethersx2.romm

import io.github.theprismsystem.romm.RomMFile
import io.github.theprismsystem.romm.RomMGameLink
import io.github.theprismsystem.romm.RomMGameList
import io.github.theprismsystem.romm.RomMGameNames
import io.github.theprismsystem.romm.RomMPaths
import java.net.URLDecoder
import java.util.Locale

/** A game on the device: its path or address, and its [GameRules.keyOf]. */
internal class OnDevice(val path: String, val key: String?)

/** How the games in RomM and those on the device belong together. */
internal object GameRules {
    /** Disc images that NetherSX2 reads in place. It would first unpack a .gz. */
    private val EXTENSIONS = setOf("iso", "chd", "cso", "zso", "bin", "img", "mdf", "nrg")

    private val DISC = Regex("""\s*\((?:disc|disk|dvd|cd)\s*\d[^)]*\)""", RegexOption.IGNORE_CASE)

    fun isSupportedFileName(name: String) = RomMPaths.hasExtension(name, EXTENSIONS)

    /** Names a game the way NetherSX2 names its states; null if its disc couldn't be read. */
    fun keyOf(serial: String?, crc: Int): String? =
        if (serial.isNullOrBlank() || crc == 0) null else "%s (%08X)".format(Locale.ROOT, serial, crc)

    private fun withoutDisc(file: RomMFile) = RomMGameNames.baseName(file.filename).replace(DISC, "").lowercase()

    /** The disc whose saves a game with several discs uses. */
    fun firstDisc(file: RomMFile, catalog: List<RomMFile>): RomMFile {
        if (!DISC.containsMatchIn(file.filename)) return file
        val game = withoutDisc(file)
        return catalog.filter { DISC.containsMatchIn(it.filename) && withoutDisc(it) == game }.minByOrNull { it.filename } ?: file
    }

    private fun fileName(game: OnDevice): String {
        val path = if (game.path.startsWith("content://")) URLDecoder.decode(game.path.replace("+", "%2B"), "UTF-8") else game.path
        return path.substringAfterLast('/')
    }

    /** The games on the device and all of RomM's, with the keys that are known from their [discs]. */
    private fun together(onDevice: List<OnDevice>, catalog: List<RomMFile>, discs: Map<Long, String>) =
        onDevice + catalog.map { OnDevice(it.path, discs[it.fileId]) }

    /** The file IDs of the games in RomM that are on the device too, by their discs or their names. */
    fun alsoOnDevice(onDevice: List<OnDevice>, catalog: List<RomMFile>, discs: Map<Long, String>): Set<Long> {
        val romIds = catalog.associate { it.fileId to it.romId }
        val byDisc = RomMGameList.hideRemoteDuplicates(together(onDevice, catalog, discs), romIds, { it.path }, { it.key })
            .mapNotNullTo(HashSet()) { RomMPaths.fileId(it.path) }
        val byName = RomMGameNames.remoteGames(onDevice.map(::fileName), catalog).mapTo(HashSet()) { it.fileId }
        return romIds.keys.filterTo(HashSet()) { it !in byDisc || it !in byName }
    }

    /** Which ROM the saves of a game on the device belong to, by its key, or by its path if several ROMs have that key. */
    fun links(onDevice: List<OnDevice>, catalog: List<RomMFile>, discs: Map<Long, String>): Map<String, RomMGameLink> {
        val romIds = catalog.associate { it.fileId to it.romId }
        val all = together(onDevice, catalog, discs)
        val names = RomMGameNames.links(onDevice.map(::fileName), catalog)
        val byName = onDevice.mapNotNull { game ->
            val link = names[RomMGameNames.baseName(fileName(game))]
            if (game.key == null || link == null) null else game.key to link
        }
        return byName.toMap() +
            RomMGameList.linksByKey(all, romIds, { it.path }, { it.key }, { _, _ -> 0 }) +
            RomMGameList.linksOfLocalGames(all, romIds, { it.path }, { it.key })
    }
}
