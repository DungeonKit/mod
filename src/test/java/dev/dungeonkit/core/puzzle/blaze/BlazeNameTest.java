package dev.dungeonkit.core.puzzle.blaze;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.Samples;
import dev.dungeonkit.core.puzzle.blaze.BlazeName.Health;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BlazeNameTest {
	@Test
	void samplesParseToTheirMaxHealth() {
		List<String> lines = Samples.lines("names_blaze.txt");
		assertEquals(10, lines.size());
		for (String line : lines) {
			String[] parts = line.split("\t");
			Optional<Health> h = BlazeName.parse(parts[0]);
			if (parts[1].equals("none")) {
				assertTrue(h.isEmpty(), line);
			} else {
				assertEquals(Long.parseLong(parts[1]), h.orElseThrow(() -> new AssertionError(line)).max(), line);
			}
		}
	}

	@Test
	void currentIsKeptApartFromMax() {
		assertEquals(new Health(612, 1234), BlazeName.parse("§cBlaze §e612§f/§a1,234§c❤").orElseThrow());
	}

	@Test
	void oneNumberIsBothCurrentAndMax() {
		assertEquals(new Health(900, 900), BlazeName.parse("Blaze 900❤").orElseThrow());
	}

	@Test
	void blazeMatchesAnyCase() {
		assertTrue(BlazeName.parse("[Lv5] BLAZE 10/10❤").isPresent());
	}

	@Test
	void healthMustComeAfterTheName() {
		assertFalse(BlazeName.parse("10/10❤ Blaze").isPresent());
		assertFalse(BlazeName.parse("Blaze10/10❤").isPresent());
	}

	@Test
	void emptyAndNull() {
		assertFalse(BlazeName.parse("").isPresent());
		assertFalse(BlazeName.parse(null).isPresent());
	}

	@Test
	void numbers() {
		assertEquals(1234, BlazeName.number("1,234"));
		assertEquals(1500, BlazeName.number("1.5k"));
		assertEquals(1250, BlazeName.number("1.25K"));
		assertEquals(2_000_000, BlazeName.number("2M"));
		assertEquals(7, BlazeName.number("7"));
		assertEquals(-1, BlazeName.number(""));
		assertEquals(-1, BlazeName.number("k"));
		assertEquals(-1, BlazeName.number("1.2.3"));
		assertEquals(-1, BlazeName.number("1.2,3"));
		assertEquals(-1, BlazeName.number("-5"));
		assertEquals(-1, BlazeName.number("99999999999999999"));
	}

	@Test
	void formatAddsCommas() {
		assertEquals("0", BlazeName.format(0));
		assertEquals("999", BlazeName.format(999));
		assertEquals("1,000", BlazeName.format(1000));
		assertEquals("25,000", BlazeName.format(25000));
		assertEquals("1,234,567", BlazeName.format(1234567));
		assertEquals("-1,234", BlazeName.format(-1234));
	}

	/** The heart of the newer font. That name tags use it is not confirmed, only that the action bar does. */
	@Test
	void everySampleReadsTheSameWithTheNewerHeart() {
		for (String line : Samples.lines("names_blaze.txt")) {
			String tag = line.split("\t")[0];
			assertEquals(BlazeName.parse(tag), BlazeName.parse(tag.replace('❤', '\uE010')), line);
		}
	}
}
