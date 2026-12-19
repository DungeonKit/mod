package dev.dungeonkit.core.target

import dev.dungeonkit.core.mobs.MobKind
import dev.dungeonkit.core.mobs.StarredName
import dev.dungeonkit.core.model.DungeonClass
import dev.dungeonkit.core.model.PartyMember
import java.util.Optional
import java.util.OptionalInt
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TagOverTest {
	private val zombie = StarredName.Tag(MobKind.STARRED, "Zombie Commander", 600_000, 1_200_000)
	private val skeleton = StarredName.Tag(MobKind.STARRED, "Skeleton Master", 500_000, 1_200_000)
	private val mancer = StarredName.Tag(MobKind.STARRED, "Withermancer", 300_000, 1_200_000)

	@Test
	fun nothingOfferedIsNoTag() {
		assertNull(TagOver().start(10, 0.0, 64.0, 0.0).best)
	}

	@Test
	fun theTagSpawnedRightAfterTheBodyIsItsOwnWhereverItStands() {
		val t = TagOver().start(10, 0.0, 64.0, 0.0)
		assertTrue(t.offer(11, zombie, 30.0, 64.0, 30.0), "its own: stop looking")
		assertSame(zombie, t.best)
	}

	@Test
	fun aWithermancersTagComesThreeAfterItsBody() {
		val t = TagOver().start(10, 0.0, 64.0, 0.0)
		assertFalse(t.offer(11, mancer, 9.0, 64.0, 9.0), "one after is a skull's id, not the mancer's")
		assertTrue(t.offer(13, mancer, 9.0, 64.0, 9.0))
		assertSame(mancer, t.best)
	}

	@Test
	fun elseTheNearestTagInReachAboveTheBody() {
		val t = TagOver().start(10, 0.0, 64.0, 0.0)
		assertFalse(t.offer(40, skeleton, 0.9, 66.5, 0.0))
		assertFalse(t.offer(50, zombie, 0.0, 66.0, 0.0))
		assertSame(zombie, t.best, "nearer")
		assertFalse(t.offer(60, skeleton, 0.5, 66.5, 0.0))
		assertSame(zombie, t.best, "farther does not win")
	}

	@Test
	fun aTagOutOfReachIsNotTheBodys() {
		val t = TagOver().start(10, 0.0, 64.0, 0.0)
		t.offer(40, zombie, 1.5, 66.0, 0.0)
		t.offer(41, zombie, 0.0, 60.0, 0.0)
		assertNull(t.best, "too far to the side, and under the feet")
	}

	@Test
	fun negativeIdsPairToo() {
		// Staged (and some client-side) entities have negative ids: no sign means "none".
		val t = TagOver().start(-101, 0.0, 64.0, 0.0)
		assertTrue(t.offer(-100, zombie, 20.0, 64.0, 20.0))
		assertSame(zombie, t.best)
	}

	@Test
	fun startingOverForgetsTheLastBody() {
		val t = TagOver().start(10, 0.0, 64.0, 0.0)
		t.offer(11, zombie, 0.0, 66.0, 0.0)
		assertNull(t.start(20, 100.0, 64.0, 100.0).best)
		t.offer(50, skeleton, 100.0, 66.0, 100.0)
		assertSame(skeleton, t.best)
	}

	@Test
	fun aTeammateIsFoundByNameWhateverTheCase() {
		val steve = PartyMember("Steve", Optional.of(DungeonClass.MAGE), OptionalInt.of(42), false)
		val party = listOf(PartyMember("Alex", Optional.empty(), OptionalInt.empty(), false), steve)
		assertSame(steve, TagOver.teammate(party, "steve"))
		assertNull(TagOver.teammate(party, "Herobrine"))
		assertNull(TagOver.teammate(emptyList(), "Steve"))
	}
}
