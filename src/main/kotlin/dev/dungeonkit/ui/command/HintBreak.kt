package dev.dungeonkit.ui.command

/**
 * Keeps a chat line's muted `· hint` in one piece. Vanilla chat wraps at the last space that fits, so a long reply split
 * "· open" from "folder" at GUI scale 4. A hint that would be cut starts its own line instead, one space in, where vanilla
 * puts a wrapped line. Pure: the game passes its chat width and glyph widths ([wrapEnds] mirrors `StringSplitter`).
 */
object HintBreak {
	/** How a hint begins: what [ChatLine.hint] and the other `· …` pieces start with. */
	const val HINT = " · "

	/**
	 * [spans] as sent, with every hint that vanilla chat would cut moved to a line of its own. [room] is the chat's width in
	 * GUI pixels; [width] is the width of one code point. The same list when nothing would be cut.
	 */
	@JvmStatic
	fun keepWhole(spans: List<ChatLine.Span>, room: Int, width: (Int) -> Int): List<ChatLine.Span> {
		if (room <= 0 || spans.none { it.text.startsWith(HINT) }) return spans
		var out = spans
		for (i in spans.indices) {
			if (!out[i].text.startsWith(HINT)) continue
			val text = out.joinToString("") { it.text }
			val start = out.subList(0, i).sumOf { it.text.length }
			val end = start + out[i].text.length
			// A break on the hint's own first space already puts it whole on the next line.
			if (wrapEnds(text, room, width).none { it in start + 1 until end }) continue
			val s = out[i]
			out = out.toMutableList().also { it[i] = ChatLine.Span("\n" + s.text, s.argb, s.hover, s.command, s.folder) }
		}
		return out
	}

	/**
	 * Where vanilla chat ends each line but the last (index of the first character not on it), as `StringSplitter`'s
	 * `LineBreakFinder` does: add widths until one passes [room], then break at the last space of that line (dropped), or
	 * before the character that did not fit. A `\n` always ends a line.
	 */
	@JvmStatic
	fun wrapEnds(text: String, room: Int, width: (Int) -> Int): List<Int> {
		val ends = ArrayList<Int>()
		var from = 0
		while (from < text.length) {
			var used = 0
			var lastSpace = -1
			var sawInk = false
			var i = from
			var next = -1
			while (i < text.length) {
				val c = text.codePointAt(i)
				if (c == '\n'.code) {
					next = i + 1
					ends += i
					break
				}
				if (c == ' '.code) lastSpace = i
				val w = width(c)
				used += w
				if (sawInk && used > room) {
					val at = if (lastSpace != -1) lastSpace else i
					ends += at
					next = if (text[at] == ' ') at + 1 else at
					break
				}
				sawInk = sawInk || w != 0
				i += Character.charCount(c)
			}
			if (next == -1) break
			from = next
		}
		return ends
	}
}
