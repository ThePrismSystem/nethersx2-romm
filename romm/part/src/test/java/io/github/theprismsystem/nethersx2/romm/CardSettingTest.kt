// SPDX-License-Identifier: GPL-2.0-or-later

package io.github.theprismsystem.nethersx2.romm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardSettingTest {
    private val card = "SLUS-21577 (1234ABCD).ps2"

    @Test
    fun aGameWithoutSettingsUsesTheSharedCard() {
        assertNull(CardSetting.cardIn(""))
        assertNull(CardSetting.cardIn("[EmuCore/GS]\nupscale_multiplier = 2\n"))
        assertNull(CardSetting.cardIn("[Other]\nSlot1_Filename = a.ps2\n"))
        assertNull(CardSetting.cardIn("[MemoryCards]\nSlot1_Filename =\n"))
    }

    @Test
    fun aCardInTheSettingsIsFound() {
        assertEquals("mine.ps2", CardSetting.cardIn("[EmuCore]\nx = 1\n\n[MemoryCards]\nSlot1_Enable = true\nSlot1_Filename = mine.ps2\n"))
        assertEquals("mine.ps2", CardSetting.cardIn("[MemoryCards]\r\nSlot1_Filename=mine.ps2\r\n"))
    }

    @Test
    fun newSettingsHoldOnlyTheCard() {
        assertEquals("[MemoryCards]\nSlot1_Enable = true\nSlot1_Filename = $card\n", CardSetting.withCard("", card))
    }

    @Test
    fun otherSettingsStay() {
        val before = "[EmuCore/GS]\nupscale_multiplier = 2\n\n[MemoryCards]\nSlot1_Enable = false\nSlot2_Enable = false\n\n[Patches]\nEnable = a\n"
        assertEquals(
            "[EmuCore/GS]\nupscale_multiplier = 2\n\n[MemoryCards]\nSlot1_Enable = true\nSlot1_Filename = $card\nSlot2_Enable = false\n\n[Patches]\nEnable = a\n",
            CardSetting.withCard(before, card),
        )
        assertEquals("[EmuCore]\nx = 1\n\n[MemoryCards]\nSlot1_Enable = true\nSlot1_Filename = $card\n", CardSetting.withCard("[EmuCore]\nx = 1\n", card))
    }

    @Test
    fun whatWasSetIsFound() {
        assertEquals(card, CardSetting.cardIn(CardSetting.withCard("[MemoryCards]\nSlot1_Filename = old.ps2\n", card)))
    }
}
