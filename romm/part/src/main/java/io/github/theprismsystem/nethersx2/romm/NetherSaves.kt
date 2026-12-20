// SPDX-License-Identifier: GPL-2.0-or-later

package io.github.theprismsystem.nethersx2.romm

import android.util.Log
import io.github.theprismsystem.romm.RomMGameNames
import io.github.theprismsystem.romm.RomMManager
import io.github.theprismsystem.romm.RomMPaths
import io.github.theprismsystem.romm.sync.SaveAdapter
import io.github.theprismsystem.romm.sync.SaveMember
import io.github.theprismsystem.romm.sync.SaveTarget
import kotlinx.serialization.json.Json
import xyz.aethersx2.android.GameListEntry
import xyz.aethersx2.android.NativeLibrary
import java.io.File
import java.util.Locale

/**
 * NetherSX2's saves for the RomM kit. All games share a memory card there, so a game in RomM gets one
 * of its own, which starts as a copy of the shared one. The card's file is what syncs, and the states.
 */
internal object NetherSaves : SaveAdapter {
    private const val TAG = "RomM"
    private const val SHARED_CARD = "Mcd001.ps2"

    override val emulator = "nethersx2"

    override val stateSlots = 10

    /** The game in RomM whose saves the game at [path] uses: its own, or for a later disc the first one's. */
    private fun firstDisc(path: String, entry: GameListEntry) =
        (RomMManager.fileForPath(path) ?: keyOf(entry)?.let { key -> RomMManager.linkFor(path, key) }
            ?.let { RomMManager.fileForPath(RomMPaths.build(it.fileId, it.fileName)) })
            ?.let { GameRules.firstDisc(it, RomMManager.catalog) }

    private fun keyOf(entry: GameListEntry) = GameRules.keyOf(entry.serial, entry.crc)

    override fun target(path: String): SaveTarget? {
        val entry = Library.entryOf(path) ?: return null
        val key = keyOf(entry) ?: return null
        val first = firstDisc(path, entry) ?: return null
        val detail = Detail(entry.serial, entry.crc, cardOf(entry.crc) ?: cardFor(key, first.path))
        return SaveTarget(key, first.romId, entry.title, RomMGameNames.baseName(first.filename), Json.encodeToString(Detail.serializer(), detail))
    }

    private fun detail(target: SaveTarget) = Json.decodeFromString(Detail.serializer(), target.detail)

    // The memory card

    private fun settingsOf(crc: Int) = File(NativeLibrary.getGameSettingsPath(crc))

    private fun cardOf(crc: Int): String? = settingsOf(crc).takeIf { it.isFile }?.let { CardSetting.cardIn(it.readText()) }

    /** The name of the card for a game: the one of its first disc, once that was read. */
    private fun cardFor(key: String, firstDisc: String) = "${Library.entryOf(firstDisc)?.let(::keyOf) ?: key}.ps2"

    private fun cardFile(name: String) = File(NativeLibrary.getMemoryCardPath(name))

    /** Gives the game at [path] a memory card of its own, if its saves sync and it has none yet. */
    fun giveCard(path: String) {
        if (!RomMManager.prefs.syncSaves) return
        val entry = Library.entryOf(path) ?: return
        val target = target(path) ?: return
        if (cardOf(entry.crc) != null) return
        val card = cardFile(detail(target).card)
        val shared = cardFile(NativeLibrary.getStringSettingValue("MemoryCards", "Slot1_Filename", SHARED_CARD))
        if (!card.exists() && shared.isFile) shared.copyTo(card)
        val settings = settingsOf(entry.crc)
        settings.parentFile?.mkdirs()
        settings.writeText(CardSetting.withCard(if (settings.isFile) settings.readText() else "", card.name))
        Log.i(TAG, "${entry.title} now uses the memory card ${card.name}")
    }

    override fun saveRoot(target: SaveTarget): File = checkNotNull(cardFile(detail(target).card).parentFile)

    override fun saveMembers(target: SaveTarget): List<SaveMember> =
        cardFile(detail(target).card).takeIf { it.isFile }?.let { listOf(SaveMember(it.name, it)) }.orEmpty()

    override fun accepts(target: SaveTarget, entryName: String) = entryName == detail(target).card

    // The states

    override fun stateFile(target: SaveTarget, slot: Int): File =
        detail(target).let { NativeLibrary.getSaveStatePath(it.serial, it.crc, slot).toFile() }

    override fun stateName(target: SaveTarget, slot: Int) = "%s.s%02d".format(Locale.ROOT, target.key, slot)
}
