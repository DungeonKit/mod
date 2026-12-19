package dev.dungeonkit.ui.command

import dev.dungeonkit.core.capture.CaptureRecorder.Saved
import dev.dungeonkit.ui.Theme
import java.nio.file.Path
import java.util.Optional
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** A `· hint` in a chat reply is never cut in two by the chat's width. */
class HintBreakTest {
	/** Close to the game's font: a space 4, a dot 2, everything else 6 (5 + its shadow column). */
	private val width: (Int) -> Int = { c ->
		when (c) {
			' '.code -> 4
			'.'.code, '·'.code -> 2
			else -> 6
		}
	}
	private val folder = Path.of("/game/config/dungeonkit/captures/2026-12-18-0503-F7")
	private val saved = CaptureNotice.reply(Saved(Optional.of(folder))).lines().first()

	private fun text(spans: List<ChatLine.Span>) = spans.joinToString("") { it.text }

	/** Every break vanilla would make inside a hint (after its first space), for each hint of the line. */
	private fun cuts(spans: List<ChatLine.Span>, room: Int): List<Int> {
		val ends = HintBreak.wrapEnds(text(spans), room, width)
		var at = 0
		val out = ArrayList<Int>()
		for (s in spans) {
			if (s.text.trimStart('\n').startsWith(HintBreak.HINT)) {
				val from = at + s.text.indexOf(HintBreak.HINT)
				out += ends.filter { it in from + 1 until at + s.text.length }
			}
			at += s.text.length
		}
		return out
	}

	@Test
	fun theCaptureReplyAtGuiScaleFourPutsTheHintOnItsOwnLine() {
		val before = saved.spans()
		assertTrue(cuts(before, 320).isNotEmpty(), "vanilla cuts \"· open folder\" at 320 px")
		val after = HintBreak.keepWhole(before, 320, width)
		assertEquals("\n · open folder", after.last().text)
		assertEquals(before.last().folder, after.last().folder, "the hint still opens the folder")
		assertEquals(before.last().hover, after.last().hover)
		assertEquals(emptyList<Int>(), cuts(after, 320))
		assertEquals(before.dropLast(1), after.dropLast(1), "the rest is untouched")
	}

	@Test
	fun aLineThatFitsIsSentAsItIs() {
		val line = ChatLine.of("Toggled").hint("undo", "/dk undo").spans()
		assertSame(line, HintBreak.keepWhole(line, 320, width))
		val noHint = ChatLine.of("a ".repeat(200)).spans()
		assertSame(noHint, HintBreak.keepWhole(noHint, 40, width))
	}

	@Test
	fun aHintThatAlreadyStartsTheNextLineIsLeftAlone() {
		// "[DK] " 24 + 4, then 9 × "x" = 54: 82 px; with the hint's first space 86, its dot no longer fits in 86.
		val line = ChatLine.of("xxxxxxxxx").hint("go", "/dk go").spans()
		val ends = HintBreak.wrapEnds(text(line), 86, width)
		assertEquals(listOf(text(line).indexOf(HintBreak.HINT)), ends)
		assertSame(line, HintBreak.keepWhole(line, 86, width))
	}

	@Test
	fun noHintIsCutAtAnyChatWidth() {
		val replies = listOf(
			saved,
			CaptureNotice.room(Optional.of(folder.resolve("room_3.txt"))).lines().first(),
			ChatLine.of("Capture armed. Play one dungeon run and it saves by itself").hint("/dk capture stop to cancel", "/dk capture stop"),
			ChatLine.of("Set").hint("undo", "/dk undo").hint("open settings", "/dk"),
			ChatLine.start().text("  Steve", Theme.TEXT_PRIMARY).text(" · remove", Theme.TEXT_MUTED),
		)
		// From 160 px on, the longest hint ("· /dk capture stop to cancel", 150 px) fits a line of its own.
		for (line in replies) for (room in 160..400) {
			val sent = HintBreak.keepWhole(line.spans(), room, width)
			assertEquals(emptyList<Int>(), cuts(sent, room), "$room px: ${text(sent)}")
			assertEquals(line.plain(), text(sent).replace("\n", ""), "only line breaks are added")
		}
	}

	@Test
	fun aHintWiderThanTheChatStillStartsItsOwnLine() {
		val line = ChatLine.of("Capture armed").hint("/dk capture stop to cancel", "/dk capture stop").spans()
		assertEquals("\n · /dk capture stop to cancel", HintBreak.keepWhole(line, 100, width).last().text)
	}

	@Test
	fun wrapEndsFollowsVanilla() {
		// Breaks at the last space that fits, which is dropped.
		assertEquals(listOf(5), HintBreak.wrapEnds("aaaaa bbbbb", 40, width))
		// A word longer than the room breaks before the character that does not fit.
		assertEquals(listOf(3, 6), HintBreak.wrapEnds("aaaaaaaa", 18, width))
		// A newline always ends a line; nothing to wrap after it.
		assertEquals(listOf(2), HintBreak.wrapEnds("aa\nbb", 400, width))
		// The first visible character always stays, even if it is wider than the room.
		assertEquals(listOf(1), HintBreak.wrapEnds("ab", 3, width))
		assertEquals(emptyList<Int>(), HintBreak.wrapEnds("", 10, width))
	}
}
