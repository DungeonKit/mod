package dev.dungeonkit.core.splits

import com.google.gson.JsonParser
import dev.dungeonkit.core.splits.SplitStates.F7
import dev.dungeonkit.core.splits.SplitStates.M7
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The earliest S+ of a floor, kept beside its split bests ("When S and S+ came"). */
class SPlusBestTest {
	private val run = SplitTimes.NONE.with(Split.BLOOD_OPEN, 61_000).with(Split.END, 400_000)

	@Test
	fun theEarliestIsKept() {
		val b = SplitBests()
		assertEquals(SplitTimes.UNKNOWN, b.sPlus(F7))
		b.record(F7, run, 250_000)
		b.record(F7, run, 260_000)
		assertEquals(250_000, b.sPlus(F7))
		b.record(F7, run, 240_500)
		assertEquals(240_500, b.sPlus(F7))
		b.record(F7, run)
		assertEquals(240_500, b.sPlus(F7), "a run without S+ changes nothing")
		assertEquals(SplitTimes.UNKNOWN, b.sPlus(M7))
	}

	@Test
	fun aWholeSecondIsSharpenedLikeASplit() {
		val b = SplitBests()
		b.record(F7, run, 250_000) // from the sidebar
		b.record(F7, run, 250_400)
		assertEquals(250_400, b.sPlus(F7))
	}

	@Test
	fun itChangesWhatIsSavedSoItIsWritten() {
		val b = SplitBests()
		b.record(F7, run, 250_000)
		val before = b.saved(F7)
		b.record(F7, run, 240_000)
		assertTrue(b.saved(F7) != before)
	}

	@Test
	fun itIsSavedAndReadBack() {
		val b = SplitBests()
		b.record(F7, run, 250_000)
		val json = b.toJson()
		assertEquals(250_000, json.getAsJsonObject("floors").getAsJsonObject("F7").get("s_plus").asLong)
		assertEquals(250_000, SplitBests.fromJson(json).sPlus(F7))
		assertEquals(b.saved(F7), SplitBests.fromJson(json).saved(F7))
	}

	@Test
	fun anOldFileHasNoneAndJunkIsIgnored() {
		val old = SplitBests.fromJson(JsonParser.parseString("""{"version":1,"floors":{"F7":{"end":400000}}}"""))
		assertEquals(SplitTimes.UNKNOWN, old.sPlus(F7))
		for (junk in listOf("\"x\"", "-5", "0", "{}", "[1]")) {
			val b = SplitBests.fromJson(JsonParser.parseString("""{"version":1,"floors":{"F7":{"end":400000,"s_plus":$junk}}}"""))
			assertEquals(SplitTimes.UNKNOWN, b.sPlus(F7), junk)
			assertEquals(400_000, b.of(F7).get(Split.END), junk)
		}
	}

	@Test
	fun aFloorWithOnlyAnSPlusIsKept() {
		val b = SplitBests.fromJson(JsonParser.parseString("""{"version":1,"floors":{"F7":{"s_plus":250000}}}"""))
		assertEquals(250_000, b.sPlus(F7))
		assertEquals(listOf(F7), b.floors())
	}

	@Test
	fun noSplitIsCalledThat() {
		assertNull(Split.byKey(SplitBests.S_PLUS))
	}

	@Test
	fun clearingForgetsItAndRestoringPutsItBack() {
		val b = SplitBests()
		b.record(F7, run, 250_000)
		val old = b.saved(F7)
		assertTrue(b.clear(F7))
		assertEquals(SplitTimes.UNKNOWN, b.sPlus(F7))
		b.restore(F7, old)
		assertEquals(250_000, b.sPlus(F7))
		assertFalse(b.saved(F7).times().isEmpty)
	}
}
