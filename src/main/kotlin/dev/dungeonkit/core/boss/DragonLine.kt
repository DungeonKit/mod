package dev.dungeonkit.core.boss

import dev.dungeonkit.core.text.Text
import java.util.Locale
import kotlin.math.floor

/**
 * A sidebar line about a living dragon: which one and its health. Only the name and the first number after the name are read,
 * so the colours, hearts and order around them may change.
 */
data class DragonLine(val dragon: Dragon, val health: Long, val text: String) {
	companion object {
		/** A number standing alone ("1.2B", "640m", "12,345,678"), not the digit of a word such as "M7". */
		private val NUMBER = Regex("(?<![\\w.,])(\\d+(?:[.,]\\d+)*)([kKmMbB])?(?!\\w)")

		@JvmStatic
		fun parse(line: String): DragonLine? {
			val plain = Text.cleanLine(line)
			for (dragon in Dragon.entries) {
				val at = plain.indexOf(dragon.sidebarName, ignoreCase = true)
				if (at < 0) continue
				val m = NUMBER.find(plain, at + dragon.sidebarName.length) ?: return null
				val digits = m.groupValues[1]
				val suffix = m.groupValues[2]
				if (suffix.isEmpty()) {
					val n = digits.replace(",", "").toLongOrNull() ?: return null
					return DragonLine(dragon, n, compact(n))
				}
				val n = digits.replace(',', '.').toDoubleOrNull() ?: return null
				val unit = suffix.lowercase(Locale.ROOT)
				val health = (n * when (unit) { "k" -> 1e3; "m" -> 1e6; else -> 1e9 }).toLong()
				return DragonLine(dragon, health, digits + if (unit == "k") "k" else unit.uppercase(Locale.ROOT))
			}
			return null
		}

		/** "950", "1.2k", "640M", "2B": rounded down, a tenth only under 100 of a unit. */
		@JvmStatic
		fun compact(n: Long): String = when {
			n >= 1_000_000_000 -> short(n / 1e9) + "B"
			n >= 1_000_000 -> short(n / 1e6) + "M"
			n >= 1_000 -> short(n / 1e3) + "k"
			else -> n.toString()
		}

		private fun short(x: Double): String {
			if (x >= 100) return floor(x).toLong().toString()
			val tenths = floor(x * 10).toLong()
			return if (tenths % 10 == 0L) (tenths / 10).toString() else "${tenths / 10}.${tenths % 10}"
		}
	}
}
