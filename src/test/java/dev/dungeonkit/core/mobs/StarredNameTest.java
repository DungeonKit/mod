package dev.dungeonkit.core.mobs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.Samples;
import dev.dungeonkit.core.mobs.StarredName.Tag;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class StarredNameTest {
	@Test
	void samplesParse() {
		List<String> lines = Samples.lines("names_starred.txt");
		assertEquals(12, lines.size());
		for (String line : lines) {
			String[] parts = line.split("\t");
			Optional<Tag> t = StarredName.parse(parts[0]);
			if (parts[1].equals("none")) {
				assertTrue(t.isEmpty(), line);
				continue;
			}
			String[] want = parts[1].split("\\|");
			Tag tag = t.orElseThrow(() -> new AssertionError(line));
			assertEquals(MobKind.valueOf(want[0]), tag.kind(), line);
			assertEquals(want[1], tag.name(), line);
			assertEquals(Long.parseLong(want[2]), tag.health(), line);
		}
	}

	@Test
	void maxIsReadWhenTheTagWritesIt() {
		assertEquals(1_200_000, StarredName.parse("§8[§7Lv90§8] §6✯ §cSkeleton Master §e512k§f/§a1.2M§c❤").orElseThrow().max());
		assertEquals(-1, StarredName.parse("§6✯ §aZombie Commander §e1.2M§c❤").orElseThrow().max());
		assertEquals(-1, StarredName.parse("✯ Odd 5/x❤").orElseThrow().max());
	}

	@Test
	void zeroHealthIsNotAlive() {
		assertFalse(StarredName.parse("✯ Withermancer 0❤").orElseThrow().alive());
		assertTrue(StarredName.parse("✯ Withermancer 10❤").orElseThrow().alive());
		assertTrue(StarredName.parse("✯ Withermancer").orElseThrow().alive());
	}

	@Test
	void nonNumberBeforeHeartStaysInTheName() {
		Tag t = StarredName.parse("✯ Odd Mob ???❤").orElseThrow();
		assertEquals("Odd Mob ???", t.name());
		assertEquals(-1, t.health());
	}

	@Test
	void healthGluedToTheNameIsNotSplitOff() {
		// "Mob5❤": no space; the whole word is no number, so it stays the name and health is unknown.
		Tag t = StarredName.parse("✯ Mob5❤").orElseThrow();
		assertEquals("Mob5", t.name());
		assertEquals(-1, t.health());
	}

	@Test
	void minibossMatchesAnyCaseAndWithoutStar() {
		assertEquals(MobKind.MINIBOSS, StarredName.parse("FROZEN ADVENTURER 2M❤").orElseThrow().kind());
		assertEquals(MobKind.MINIBOSS, StarredName.parse("✯ King Midas").orElseThrow().kind());
	}

	@Test
	void felOnlyAsAWholeWord() {
		assertEquals(MobKind.FEL, StarredName.parse("✯ Fel").orElseThrow().kind());
		assertEquals(MobKind.STARRED, StarredName.parse("✯ Felix").orElseThrow().kind());
	}

	@Test
	void nullEmptyAndPlainNamesDoNotParse() {
		assertTrue(StarredName.parse(null).isEmpty());
		assertTrue(StarredName.parse("").isEmpty());
		assertTrue(StarredName.parse("Steve").isEmpty());
		assertTrue(StarredName.parse("§6✯ §8[§7Lv5§8]").isEmpty());
	}

	@Test
	void levelAfterTheStarIsSkipped() {
		assertEquals("Lonely Spider", StarredName.parse("✯ [Lv5] Lonely Spider 1k❤").orElseThrow().name());
	}

	/** The heart of the newer font. That name tags use it is not confirmed, only that the action bar does. */
	@Test
	void everySampleReadsTheSameWithTheNewerHeart() {
		for (String line : Samples.lines("names_starred.txt")) {
			String tag = line.split("\t")[0];
			assertEquals(StarredName.parse(tag), StarredName.parse(tag.replace('❤', '\uE010')), line);
		}
	}
}
