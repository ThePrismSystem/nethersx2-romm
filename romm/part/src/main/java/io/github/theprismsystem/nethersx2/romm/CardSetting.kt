// SPDX-License-Identifier: GPL-2.0-or-later

package io.github.theprismsystem.nethersx2.romm

/**
 * The memory card in slot 1 as a game's own settings name it. NetherSX2 reads these settings from
 * gamesettings/<CRC>.ini, and without the setting a game uses the card that all games share.
 */
internal object CardSetting {
    private const val SECTION = "[MemoryCards]"
    private const val ENABLE = "Slot1_Enable"
    private const val FILE = "Slot1_Filename"

    private fun isSection(line: String) = line.trimStart().startsWith("[")

    private fun isSetting(line: String, name: String) = line.substringBefore('=', "").trim() == name

    /** The lines after the section's name, up to the next section. */
    private fun sectionIn(lines: List<String>): IntRange? {
        val name = lines.indexOfFirst { it.trim() == SECTION }
        if (name < 0) return null
        val next = (name + 1..lines.lastIndex).firstOrNull { isSection(lines[it]) } ?: lines.size
        return name + 1 until next
    }

    fun cardIn(settings: String): String? {
        val lines = settings.lines()
        val section = sectionIn(lines) ?: return null
        return lines.slice(section).firstOrNull { isSetting(it, FILE) }?.substringAfter('=')?.trim()?.ifEmpty { null }
    }

    /** The settings with [card] in slot 1. */
    fun withCard(settings: String, card: String): String {
        val lines = settings.lines().dropLastWhile { it.isBlank() }.toMutableList()
        val section = sectionIn(lines)
        val start = if (section == null) {
            if (lines.isNotEmpty()) lines += ""
            lines += SECTION
            lines.size
        } else {
            section.reversed().filter { isSetting(lines[it], ENABLE) || isSetting(lines[it], FILE) }.forEach(lines::removeAt)
            section.first
        }
        lines.addAll(start, listOf("$ENABLE = true", "$FILE = $card"))
        return lines.joinToString("\n", postfix = "\n")
    }
}
