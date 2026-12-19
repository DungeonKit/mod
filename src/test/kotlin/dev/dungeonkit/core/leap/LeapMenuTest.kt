package dev.dungeonkit.core.leap

import dev.dungeonkit.core.Samples
import dev.dungeonkit.core.model.DungeonClass
import dev.dungeonkit.core.model.PartyMember
import dev.dungeonkit.core.text.Text
import java.util.Optional
import java.util.OptionalInt
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LeapMenuTest {
	private val samples = Samples.lines("menu_leap.txt").map { it.split('|') }

	private fun member(name: String, c: DungeonClass?, dead: Boolean = false) =
		PartyMember(name, Optional.ofNullable(c), OptionalInt.empty(), dead)

	@Test
	fun knowsBothTitles() {
		val titles = samples.filter { it[0] == "title" }.map { it[1] }
		assertEquals(2, titles.size)
		titles.forEach { assertTrue(LeapMenu.isMenu(it), it) }
	}

	@Test
	fun otherMenusAreNotIt() {
		assertFalse(LeapMenu.isMenu("Click in order!"))
		assertFalse(LeapMenu.isMenu("Spirit Leaps"))
		assertFalse(LeapMenu.isMenu(""))
	}

	@Test
	fun titleWithFormattingOrSpaces() {
		assertTrue(LeapMenu.isMenu("§8Spirit Leap"))
		assertTrue(LeapMenu.isMenu(" Teleport to Player "))
	}

	@Test
	fun headOwnerDropsRankAndColour() {
		for (s in samples.filter { it[0] == "head" }) {
			val want = s[2].takeUnless { it == "-" }
			assertEquals(want, LeapMenu.headOwner(Text.cleanLine(s[1])), s[1])
		}
	}

	@Test
	fun headOwnerIsAtMostAUsername() {
		assertNull(LeapMenu.headOwner("[MVP+]"))
		assertNull(LeapMenu.headOwner("ThisNameIsFarTooLongForMinecraft"))
	}

	@Test
	fun marksMatchPartyByNameIgnoringCase() {
		val party = listOf(member("Steve", DungeonClass.HEALER), member("jeb_", DungeonClass.MAGE),
			member("Dinnerbone", DungeonClass.TANK), member("Me", DungeonClass.ARCHER))
		val heads = listOf(LeapHead(11, "Steve"), LeapHead(12, "[VIP] JEB_"), LeapHead(13, "[MVP+] Dinnerbone"),
			LeapHead(22, "Close"))
		assertEquals(listOf(LeapMark(11, DungeonClass.HEALER, false), LeapMark(12, DungeonClass.MAGE, false),
			LeapMark(13, DungeonClass.TANK, false)), LeapMenu.marks(heads, party))
	}

	@Test
	fun deadMemberKeepsClassAndIsMarkedDead() {
		val party = listOf(member("Steve", DungeonClass.HEALER, dead = true))
		assertEquals(listOf(LeapMark(11, DungeonClass.HEALER, true)), LeapMenu.marks(listOf(LeapHead(11, "Steve")), party))
	}

	@Test
	fun unknownClassOrStrangerGetsNoMark() {
		val party = listOf(member("Steve", null), member("Alex", DungeonClass.BERSERK))
		assertEquals(emptyList<LeapMark>(), LeapMenu.marks(listOf(LeapHead(11, "Steve"), LeapHead(12, "Herobrine")), party))
	}

	@Test
	fun headsNotLoadedYetGiveNothing() {
		assertEquals(emptyList<LeapMark>(), LeapMenu.marks(emptyList(), listOf(member("Alex", DungeonClass.BERSERK))))
	}

	@Test
	fun aNameOnTwoHeadsIsMarkedOnce() {
		val party = listOf(member("Alex", DungeonClass.BERSERK))
		assertEquals(listOf(LeapMark(11, DungeonClass.BERSERK, false)),
			LeapMenu.marks(listOf(LeapHead(11, "Alex"), LeapHead(15, "Alex")), party))
	}
}
