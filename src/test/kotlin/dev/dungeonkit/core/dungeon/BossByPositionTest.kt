package dev.dungeonkit.core.dungeon

import dev.dungeonkit.core.Samples
import dev.dungeonkit.core.model.BossPhase
import dev.dungeonkit.core.parse.ScoreboardParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Optional

/**
 * Joined again in the boss: the sidebar says the run is on, no boss speaks again, so before 184 the run said "Clear" until the
 * next boss line. Where the player stands now says it ([BossRooms]).
 */
class BossByPositionTest {
	private val sidebar = Samples.lines("scoreboard_f7_clearing.txt")
	private val chat = Samples.lines("chat_run.txt")
	private fun board(lines: List<String>) = ScoreboardParser.parse(lines.first(), lines.drop(1))
	private val maxor = chat.first { it.contains("Maxor") }
	private val storm = chat.first { it.contains("Storm§r") }

	/** A rejoin: a fresh tracker that sees the sidebar of a run that is on (Time Elapsed > 0). */
	private fun rejoined(): DungeonTracker = DungeonTracker().also {
		it.onScoreboard(board(sidebar))
		assertEquals(RunPhase.CLEARING, it.state().phase())
	}

	@Test
	fun rejoiningInTheBossRoomIsTheBoss() {
		val t = rejoined()
		assertTrue(t.onPosition(73.0, 221.0, 14.0))
		assertEquals(RunPhase.BOSS, t.state().phase())
		assertEquals(Optional.empty<String>(), t.state().boss(), "nobody spoke")
		assertEquals(Optional.empty<BossPhase>(), t.state().bossPhase())
		assertEquals("Boss", StateReport.phase(t.state().phase()))
	}

	@Test
	fun theNextBossLineStillNamesTheBossAndThePhase() {
		val t = rejoined()
		t.onPosition(73.0, 160.0, 14.0)
		t.onChatLine(storm)
		assertEquals(Optional.of("Storm"), t.state().boss())
		assertEquals(Optional.of(BossPhase.STORM), t.state().bossPhase())
		t.onChatLine(maxor) // late line from an earlier boss: changes nothing
		assertEquals(Optional.of("Storm"), t.state().boss())
		assertEquals(Optional.of(BossPhase.STORM), t.state().bossPhase())
	}

	@Test
	fun clearingRoomsAndTheStartRoomStayClearing() {
		val t = rejoined()
		assertFalse(t.onPosition(-105.0, 70.0, -105.0))
		assertFalse(t.onPosition(-25.0, 70.0, -25.0), "the grid's corner room")
		assertEquals(RunPhase.CLEARING, t.state().phase())
	}

	@Test
	fun onlyForwardAndOnlyInADungeonWithAFloor() {
		val outside = DungeonTracker()
		assertFalse(outside.onPosition(73.0, 221.0, 14.0), "hub")
		assertEquals(RunPhase.NONE, outside.state().phase())

		val noFloor = DungeonTracker()
		noFloor.onScoreboard(board(sidebar.filter { !it.contains("Catacombs") } + " §7⏣ §cThe Catacombs"))
		assertFalse(noFloor.onPosition(73.0, 221.0, 14.0), "floor unknown: which room is the boss's?")

		val ended = rejoined()
		ended.onPosition(73.0, 221.0, 14.0)
		ended.onChatLine(chat.last())
		assertEquals(RunPhase.END, ended.state().phase())
		assertFalse(ended.onPosition(73.0, 221.0, 14.0), "the end stays the end")
		assertEquals(RunPhase.END, ended.state().phase())
	}

	@Test
	fun aBossLineAfterPositionDoesntCountAsANewEntry() {
		val t = rejoined()
		t.onPosition(73.0, 221.0, 14.0)
		val before = t.state()
		t.onChatLine(maxor)
		assertEquals(before.phase(), t.state().phase())
		assertEquals(before.elapsedSeconds(), t.state().elapsedSeconds())
	}
}
