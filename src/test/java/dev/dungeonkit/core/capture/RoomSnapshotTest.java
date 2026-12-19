package dev.dungeonkit.core.capture;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.capture.RoomScene.Being;
import dev.dungeonkit.core.capture.RoomScene.BlockIds;
import dev.dungeonkit.core.capture.RoomScene.Frame;
import dev.dungeonkit.core.capture.RoomScene.Held;
import dev.dungeonkit.core.capture.RoomScene.Marker;
import dev.dungeonkit.core.capture.RoomScene.Sheet;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RoomSnapshotTest {
	static final LocalDate DAY = LocalDate.of(2026, 12, 16);
	static final BlockIds AIR = (x, y, z) -> "minecraft:air";
	static final String STAND = "minecraft:armor_stand";

	List<Being> beings = List.of();
	List<Frame> frames = List.of();
	List<Held> held = List.of();
	List<Sheet> maps = List.of();
	BlockIds blocks = AIR;

	/** The player stands in block 100, 70, -21. */
	List<String> write(String... players) {
		return RoomSnapshot.write(new RoomScene(100.5, 70, -20.25, 90, beings, frames, held, maps, blocks), List.of(players), "F7", DAY);
	}

	static List<String> starting(List<String> file, String word) {
		return file.stream().filter(l -> l.startsWith(word + " ")).toList();
	}

	/** The rows of layer {@code y}, without their "row ". */
	static List<String> layer(List<String> file, int y) {
		int at = file.indexOf("layer " + y);
		assertTrue(at >= 0, "layer " + y);
		return file.subList(at + 1, at + 34).stream().map(l -> l.substring("row ".length())).toList();
	}

	@Test
	void startsWithTheFloorTheDayAndThePlayer() {
		List<String> file = write();
		assertEquals("# room: F7, 2026-12-16", file.get(0));
		assertEquals("you 100.50 70.00 -20.25 yaw 90", file.get(1));
		assertEquals("2026-12-16-rooms", RoomSnapshot.folder(DAY));
	}

	@Test
	void entitiesAreListedNearestFirstWithTheirTagAsItCame() {
		beings = List.of(new Being(STAND, 110, 72, -20, "§c✯ Zombie 1.2M§c\uE010"),
				new Being("minecraft:blaze", 101, 70.5, -20, null));
		List<String> file = write();
		int at = file.indexOf("entity minecraft:blaze 101.00 70.50 -20.00");
		assertTrue(at > 0);
		assertEquals(List.of("entity " + STAND + " 110.00 72.00 -20.00", "name §c✯ Zombie 1.2M§c\uE010"), file.subList(at + 1, at + 3));
	}

	@Test
	void playersLoseTheirNamesInTagsAndOnMaps() {
		beings = List.of(new Being("minecraft:player", 101, 70, -20, "Steve"), new Being(STAND, 102, 70, -20, "§7[Lv100] §aAlex's §6Dragon"));
		held = List.of(new Held(8, 5));
		maps = List.of(new Sheet(5, new byte[16384], List.of(new Marker("minecraft:frame", 1, 2, 3, "Steve"))));
		String file = String.join("\n", write("Me", "Steve", "Alex"));
		assertFalse(file.contains("Steve") || file.contains("Alex"), "a name is left");
		assertTrue(file.contains("\nname Player2\n"));
		assertTrue(file.contains("\nname §7[Lv100] §aPlayer3's §6Dragon\n"));
		assertTrue(file.contains("\nmarker minecraft:frame 1 2 turn 3\nlabel Player2\n"));
	}

	/** Someone who is no longer in the player list, but whose pet or rank still hangs there. */
	@Test
	void ownersAndRanksGiveNamesAwayByThemselves() {
		beings = List.of(new Being(STAND, 101, 70, -20, "§8[§7Lv87§8] §aStranger's §6Golden Dragon"),
				new Being(STAND, 102, 70, -20, "§b[MVP§c+§b] Ranked"), new Being(STAND, 103, 70, -20, "Ranked"));
		String file = String.join("\n", write());
		assertFalse(file.contains("Stranger") || file.contains("Ranked"), file.substring(0, 400));
	}

	@Test
	void aLabelOnAMapIsAPersonEvenIfNoListHasThem() {
		maps = List.of(new Sheet(5, null, List.of(new Marker("minecraft:frame", 1, 2, 3, "§aStranger"))));
		assertEquals(List.of("label §aPlayer1"), starting(write(), "label"));
	}

	@Test
	void aTagStaysOnOneLine() {
		beings = List.of(new Being(STAND, 101, 70, -20, "a\nb"));
		assertTrue(write().contains("name a b"));
	}

	@Test
	void onlyTheNearestEntitiesAreKeptAndTheRestCounted() {
		List<Being> many = new ArrayList<>();
		for (int i = RoomSnapshot.MAX_BEINGS + 2; i > 0; i--) many.add(new Being(STAND, 100.5 + i, 70, -20.25, null));
		beings = many;
		List<String> file = write();
		assertEquals(RoomSnapshot.MAX_BEINGS, starting(file, "entity").size());
		assertEquals("entity " + STAND + " 101.50 70.00 -20.25", starting(file, "entity").getFirst());
		assertTrue(file.contains("# full: left out 2 entities farther away"));
	}

	@Test
	void framesSayWhatTheyHoldAndWhere() {
		frames = List.of(new Frame("minecraft:filled_map", 95, 71, -30, "south", 0, 12), new Frame("minecraft:air", 96, 71, -30, "up", 3, null));
		assertEquals(List.of("frame minecraft:filled_map 95 71 -30 south turn 0 map 12", "frame minecraft:air 96 71 -30 up turn 3"),
				starting(write(), "frame"));
	}

	@Test
	void aMapIsWrittenPixelByPixel() {
		byte[] colours = new byte[16384];
		colours[1] = 18;
		colours[128] = (byte) 255;
		held = List.of(new Held(8, 7));
		maps = List.of(new Sheet(7, colours, List.of(new Marker("minecraft:player", -5, 100, 15, null))));
		List<String> file = write();
		assertTrue(file.contains("hotbar 8 map 7"));
		int at = file.indexOf("map 7");
		assertEquals("marker minecraft:player -5 100 turn 15", file.get(at + 1));
		assertEquals("row 0012" + "00".repeat(126), file.get(at + 2));
		assertEquals("row ff" + "00".repeat(127), file.get(at + 3));
		assertEquals("row " + "00".repeat(128), file.get(at + 129));
		assertFalse(file.get(at + 130).startsWith("row"));
	}

	@Test
	void oneMapInTwoPlacesIsWrittenOnceAndAMissingOneSaysSo() {
		maps = List.of(new Sheet(7, new byte[16384], List.of()), new Sheet(7, new byte[16384], List.of()), new Sheet(8, null, List.of()),
				new Sheet(9, new byte[16384], List.of()));
		assertEquals(List.of("map 7", "map 8 not received", "map 9"), starting(write(), "map"));
	}

	@Test
	void mapsAndFramesHaveALimit() {
		maps = IntStream.range(0, RoomSnapshot.MAX_MAPS + 1).mapToObj(i -> new Sheet(i, new byte[16384], List.of())).toList();
		frames = IntStream.range(0, RoomSnapshot.MAX_FRAMES + 3).mapToObj(i -> new Frame("a:b", i, 0, 0, "up", 0, null)).toList();
		List<String> file = write();
		assertEquals(RoomSnapshot.MAX_MAPS, starting(file, "map").size());
		assertEquals(RoomSnapshot.MAX_FRAMES, starting(file, "frame").size());
		assertTrue(file.contains("# full: left out 1 map"));
		assertTrue(file.contains("# full: left out 3 item frames"));
	}

	@Test
	void blocksAreLayersOfLettersFromNorthWestUp() {
		blocks = (x, y, z) -> x == 84 && y == 64 && z == -37 ? "minecraft:chest"
				: x == 116 && y == 64 && z == -5 ? "minecraft:sea_lantern" : x == 85 && y == 82 && z == -37 ? "minecraft:chest" : "minecraft:air";
		List<String> file = write();
		assertTrue(file.contains("blocks 84 64 -37 to 116 82 -5"));
		assertEquals(List.of("kind a minecraft:chest", "kind b minecraft:sea_lantern"), starting(file, "kind"));
		List<String> low = layer(file, 64);
		assertEquals("a" + ".".repeat(32), low.getFirst());
		assertEquals(".".repeat(32) + "b", low.getLast());
		assertEquals(".a" + ".".repeat(31), layer(file, 82).getFirst());
		assertTrue(file.contains("layer 65 empty"));
		assertEquals(19, starting(file, "layer").size());
	}

	/** Below zero too, a block reaches from its lower corner up. */
	@Test
	void theBoxLiesAroundTheBlockThePlayerStandsIn() {
		List<String> file = RoomSnapshot.write(new RoomScene(-0.5, -3.5, 0.5, 0, beings, frames, held, maps, blocks), List.of(), "F7", DAY);
		assertTrue(file.contains("blocks -17 -10 -16 to 15 8 16"), starting(file, "blocks").toString());
	}

	/** Only plain air is a dot: where the client has no chunk the game says void_air, which must not pass for an empty room. */
	@Test
	void whatIsNotLoadedDoesNotLookLikeAir() {
		blocks = (x, y, z) -> "minecraft:void_air";
		List<String> file = write();
		assertEquals(List.of("kind a minecraft:void_air"), starting(file, "kind"));
		assertEquals("a".repeat(33), layer(file, 70).getFirst());
	}

	@Test
	void everyKindHasItsOwnLetterUntilTheyRunOut() {
		blocks = (x, y, z) -> y == 64 && z <= -34 ? "m:b" + ((z + 37) * 33 + x - 84) : "minecraft:air";
		List<String> file = write();
		List<String> kinds = starting(file, "kind");
		Set<String> letters = new HashSet<>();
		for (String k : kinds) letters.add(k.split(" ")[1]);
		assertEquals(kinds.size(), letters.size(), "two kinds share a letter");
		assertTrue(kinds.size() > 100, "enough letters for a busy room: " + kinds.size());
		assertFalse(letters.contains("."));
		assertEquals("kind ? " + (132 - kinds.size() + 1) + " other kinds", kinds.getLast());
		assertTrue(layer(file, 64).get(3).endsWith("?"));
		for (String row : layer(file, 64)) assertEquals(33, row.length());
	}
}
