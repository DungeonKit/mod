package dev.dungeonkit.core.target

import dev.dungeonkit.core.model.Floor
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

class BossBarReaderTest {
	/** Stands in for the game's name object: compared by identity, never by its text. */
	private class Name(val text: String)

	private val f7 = Floor.parse("F7")
	private val m7 = Floor.parse("M7")
	private val reader = BossBarReader<Name> { it.text }

	@Test
	fun theSameBarUnchangedIsCleanedOnceAndGivesTheSameTarget() {
		val maxor = Name("§c§lMaxor")
		val first = reader.read(maxor, 0.5f, f7)
		val again = reader.read(maxor, 0.5f, f7)
		assertSame(first, again)
		assertEquals(1, reader.cleaned)
		assertEquals(Target(-3, TargetKind.BOSS, "Maxor", 50_000_000, 100_000_000), first)
	}

	@Test
	fun aNewShareIsANewTargetWithoutCleaningTheNameAgain() {
		val maxor = Name("Maxor")
		val half = reader.read(maxor, 0.5f, f7)
		val quarter = reader.read(maxor, 0.25f, f7)
		assertNotSame(half, quarter)
		assertEquals(25_000_000, quarter!!.health()) // Maxor is a known boss
		assertEquals(1, reader.cleaned)
	}

	@Test
	fun aRenamedBarIsCleanedAgainEvenWithTheSameText() {
		reader.read(Name("Storm"), 1f, f7)
		reader.read(Name("Storm"), 1f, f7)
		assertEquals(2, reader.cleaned)
	}

	@Test
	fun masterModeAfterTheFloorBecomesKnownTakesTheOtherMaximum() {
		val goldor = Name("Goldor")
		assertEquals(750_000_000, reader.read(goldor, 1f, f7)!!.max()) // Goldor is a known boss
		assertEquals(1_200_000_000, reader.read(goldor, 1f, m7)!!.max())
		assertEquals(1, reader.cleaned)
	}

	@Test
	fun anUnknownBossStaysNoTargetAndCostsNothingTwice() {
		val bonzo = Name("Bonzo")
		assertNull(reader.read(bonzo, 0.5f, Floor.parse("F1")))
		assertNull(reader.read(bonzo, 0.5f, Floor.parse("F1")))
		assertEquals(1, reader.cleaned)
	}

	@Test
	fun twoBarsAtOnceKeepTheirOwnSlots() {
		val a = Name("Maxor")
		val b = Name("Storm")
		repeat(3) {
			reader.read(a, 0.5f, f7)
			reader.read(b, 0.5f, f7)
		}
		assertEquals(2, reader.cleaned)
	}

	@Test
	fun moreBarsThanSlotsDropTheOldestAndStillReadRight() {
		val names = List(BossBarReader.SLOTS + 1) { Name("Necron") }
		names.forEach { reader.read(it, 1f, f7) }
		assertEquals(1_000_000_000, reader.read(names[0], 1f, f7)!!.health()) // Necron is a known boss
		assertEquals(BossBarReader.SLOTS + 2, reader.cleaned)
	}

	@Test
	fun anEmptiedBarThatFillsAgainBetweenPhasesIsReadEachTime() {
		val necron = Name("Necron")
		assertEquals(0, reader.read(necron, 0f, f7)!!.health()) // Necron is a known boss
		assertEquals(1_000_000_000, reader.read(necron, 1f, f7)!!.health())
		assertEquals(0, reader.read(necron, Float.NaN, f7)!!.health())
	}
}
