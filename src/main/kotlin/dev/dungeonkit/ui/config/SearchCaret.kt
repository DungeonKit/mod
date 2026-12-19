package dev.dungeonkit.ui.config

import dev.dungeonkit.ui.FontVersion
import java.util.function.ToIntFunction

/**
 * Where the search box's cursor stands, and how far a text longer than the box is moved to the left so that the cursor stays
 * in sight. Measured again only when the text, the cursor, the box or the font changed, so a resting frame measures nothing.
 */
internal class SearchCaret(private val field: SearchField, private val textWidth: ToIntFunction<String>) {
	private var measuredFor = -1
	private var room = -1
	private var font: Any? = null

	/** Pixels from the start of the search text to the cursor. */
	@get:JvmName("x")
	var x = 0
		private set

	/** How far the text is moved to the left. */
	@get:JvmName("shift")
	var shift = 0
		private set

	/**
	 * Where the cursor's line goes, from the left of the text's box (after [measure]): at the end one pixel clear of the last
	 * glyph, mid-text on the one-pixel gap between two glyphs.
	 */
	fun line() = x - shift + if (field.cursor() == field.text().length) 1 else -1

	/** Measures for a box with `room` px for the text, if anything changed since the last time. */
	fun measure(room: Int) {
		if (measuredFor == field.version() && this.room == room && font === FontVersion.current()) return
		measuredFor = field.version()
		this.room = room
		font = FontVersion.current()
		val text = field.text()
		x = textWidth.applyAsInt(text.substring(0, field.cursor()))
		// As little as it takes, with a pixel on each side for the cursor itself, and never with room to spare on the right.
		val most = maxOf(0, textWidth.applyAsInt(text) + ROOM - room)
		val least = maxOf(0, x + ROOM - room)
		shift = shift.coerceIn(least, maxOf(least, minOf(most, x - 1)))
	}

	private companion object {
		/** What the cursor needs behind the last letter: the gap and its own pixel. */
		const val ROOM = 2
	}
}
