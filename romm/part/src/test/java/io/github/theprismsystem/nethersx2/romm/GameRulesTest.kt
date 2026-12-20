// SPDX-License-Identifier: GPL-2.0-or-later

package io.github.theprismsystem.nethersx2.romm

import io.github.theprismsystem.romm.RomMFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameRulesTest {
    private fun file(id: Long, name: String, rom: Long = id * 10) = RomMFile(id, rom, name, 1, "ps2", "game", null)

    private val onSdCard = "content://com.android.externalstorage.documents/tree/1234%3APS2/document/1234%3APS2%2F"

    @Test
    fun itPlaysDiscImages() {
        listOf("a.iso", "a.CHD", "a.cso", "a.zso", "a.bin").forEach { assertTrue(it, GameRules.isSupportedFileName(it)) }
        listOf("a.zip", "a.7z", "a.cue", "a.elf", "iso").forEach { assertFalse(it, GameRules.isSupportedFileName(it)) }
    }

    @Test
    fun aGameIsKnownByItsSerialAndVersion() {
        assertEquals("SLUS-21577 (0BADF00D)", GameRules.keyOf("SLUS-21577", 0x0BADF00D))
        assertEquals("SLUS-21577 (FFFFFFFE)", GameRules.keyOf("SLUS-21577", -2))
        assertNull(GameRules.keyOf("", 1))
        assertNull(GameRules.keyOf(null, 1))
        assertNull(GameRules.keyOf("SLUS-21577", 0))
    }

    @Test
    fun laterDiscsBelongToTheFirst() {
        val one = file(2, "Xenosaga (USA) (Disc 1).iso")
        val two = file(1, "Xenosaga (USA) (Disc 2).iso")
        val other = file(3, "Xenosaga (Europe) (Disc 1).iso")
        val catalog = listOf(two, other, one, file(4, "Okami (USA).iso"))
        assertEquals(one, GameRules.firstDisc(one, catalog))
        assertEquals(one, GameRules.firstDisc(two, catalog))
        assertEquals(other, GameRules.firstDisc(other, catalog))
        assertEquals(catalog[3], GameRules.firstDisc(catalog[3], catalog))
    }

    /** Also when the first disc isn't in RomM. */
    @Test
    fun aLaterDiscAloneStandsForItself() {
        val two = file(1, "Xenosaga (USA) (Disc 2).iso")
        assertEquals(two, GameRules.firstDisc(two, listOf(two)))
    }

    @Test
    fun aGameOnTheDeviceIsNotListedTwice() {
        val catalog = listOf(file(1, "Okami (USA).chd"), file(2, "Ico (Europe).iso"), file(3, "Rez (USA).iso"))
        val discs = mapOf(1L to "SLUS-21115 (00000001)", 2L to "SCES-50760 (00000002)")
        val onDevice = listOf(
            OnDevice("${onSdCard}Okami.iso", "SLUS-21115 (00000001)"), // the same disc under another name
            OnDevice("${onSdCard}Rez%20(USA).iso", null), // the same name, never read in RomM
        )
        assertEquals(setOf(1L, 3L), GameRules.alsoOnDevice(onDevice, catalog, discs))
        assertEquals(emptySet<Long>(), GameRules.alsoOnDevice(emptyList(), catalog, discs))
    }

    /** A hack can have the serial and version of its original. */
    @Test
    fun ofTwoGamesWithOneKeyOnlyTheSimilarOneGoes() {
        val catalog = listOf(file(1, "Okami (USA).iso"), file(2, "Okami Undub.iso"))
        val discs = mapOf(1L to "SLUS-21115 (00000001)", 2L to "SLUS-21115 (00000001)")
        val onDevice = listOf(OnDevice("${onSdCard}Okami%20Undub%20v2.iso", "SLUS-21115 (00000001)"))
        assertEquals(setOf(2L), GameRules.alsoOnDevice(onDevice, catalog, discs))
    }

    @Test
    fun aGameOnTheDeviceIsLinkedToTheOneInRomM() {
        val catalog = listOf(file(1, "Okami (USA).chd"), file(2, "Rez (USA).iso"))
        val discs = mapOf(1L to "SLUS-21115 (00000001)")
        val okami = OnDevice("${onSdCard}Okami.iso", "SLUS-21115 (00000001)")
        val rez = OnDevice("${onSdCard}Rez%20(USA).iso", "SLPS-25066 (00000003)")
        val links = GameRules.links(listOf(okami, rez), catalog, discs)
        assertEquals(10L, links.getValue("SLUS-21115 (00000001)").romId)
        assertEquals(20L, links.getValue("SLPS-25066 (00000003)").romId)
    }
}
