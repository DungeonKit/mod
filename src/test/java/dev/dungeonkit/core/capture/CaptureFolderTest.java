package dev.dungeonkit.core.capture;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CaptureFolderTest {
	@TempDir Path dir;
	final List<String> reports = new ArrayList<>();

	@Test
	void writesEveryFileAndNeverIntoAnOlderCapture() throws Exception {
		CaptureFolder folder = new CaptureFolder(dir.resolve("a/captures"), (m, e) -> reports.add(m));
		Capture c = new Capture("2026-12-16-1620-F7", Map.of("chat.txt", List.of("# x", "§a❤", ""), "tab_end.txt", List.of("t")));
		Path first = folder.write(c).orElseThrow();
		assertEquals(dir.resolve("a/captures/2026-12-16-1620-F7"), first);
		assertEquals("# x\n§a❤\n\n", Files.readString(first.resolve("chat.txt")));
		assertEquals("t\n", Files.readString(first.resolve("tab_end.txt")));
		assertEquals("2026-12-16-1620-F7-2", folder.write(c).orElseThrow().getFileName().toString());
		assertEquals("2026-12-16-1620-F7-3", folder.write(c).orElseThrow().getFileName().toString());
		assertTrue(reports.isEmpty());
	}

	@Test
	void numberedFilesShareAFolderAndNeverReplaceOneAnother() throws Exception {
		CaptureFolder folder = new CaptureFolder(dir.resolve("captures"), (m, e) -> reports.add(m));
		Path first = folder.add("2026-12-16-rooms", "room", List.of("§a❤", "b")).orElseThrow();
		assertEquals(dir.resolve("captures/2026-12-16-rooms/room_1.txt"), first);
		assertEquals("room_2.txt", folder.add("2026-12-16-rooms", "room", List.of("c")).orElseThrow().getFileName().toString());
		assertEquals("§a❤\nb\n", Files.readString(first));
		assertTrue(reports.isEmpty());
		Files.writeString(dir.resolve("captures/x"), "a file where the folder should be");
		assertTrue(folder.add("x", "room", List.of("a")).isEmpty());
		assertEquals(1, reports.size());
	}

	@Test
	void aFailureIsReportedNotThrown() throws Exception {
		Files.writeString(dir.resolve("captures"), "a file where the folder should be");
		CaptureFolder folder = new CaptureFolder(dir.resolve("captures"), (m, e) -> reports.add(m));
		assertTrue(folder.write(new Capture("x", Map.of("chat.txt", List.of("a")))).isEmpty());
		assertEquals(1, reports.size());
	}

	/** Hypixel splits sidebar lines at fixed lengths, which can cut an emoji in half. */
	@Test
	void halfAnEmojiDoesNotLoseTheFile() throws Exception {
		CaptureFolder folder = new CaptureFolder(dir, (m, e) -> reports.add(m));
		Path written = folder.write(new Capture("x", Map.of("a.txt", List.of("a\uD83C", "b")))).orElseThrow();
		assertEquals("a?\nb\n", Files.readString(written.resolve("a.txt")));
	}
}
