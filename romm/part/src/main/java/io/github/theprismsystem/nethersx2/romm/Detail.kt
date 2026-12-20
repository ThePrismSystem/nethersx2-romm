// SPDX-License-Identifier: GPL-2.0-or-later

package io.github.theprismsystem.nethersx2.romm

import kotlinx.serialization.Serializable

/** What finds a game's memory card and states again. */
@Serializable
internal class Detail(val serial: String, val crc: Int, val card: String)
