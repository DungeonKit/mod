package dev.dungeonkit.core.capture;

import dev.dungeonkit.core.capture.RoomScene.Being;
import dev.dungeonkit.core.capture.RoomScene.Frame;
import dev.dungeonkit.core.capture.RoomScene.Held;
import dev.dungeonkit.core.capture.RoomScene.Marker;
import dev.dungeonkit.core.capture.RoomScene.Sheet;
import dev.dungeonkit.core.text.Text;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Writes a {@link RoomScene} as the lines of {@code room_<n>.txt}, without player names ({@code /dk capture here}).
 * It is independent of {@link CaptureRecorder}: written at once, whether or not a run is being recorded, into one folder
 * per day, so a crash or leaving the run loses nothing.
 *
 * <p>As in the menu files, every line starts with a word that says what it is. Map pixels are two hex digits each.
 * Blocks are one letter each, a layer per height from the lowest up: rows go south, letters go east.
 */
public final class RoomSnapshot {
	static final int MAX_BEINGS = 200;
	static final int MAX_FRAMES = 100;
	static final int MAX_MAPS = 20;
	private static final int MAP_WIDTH = 128;
	private static final int SIDE = 16;
	private static final int DOWN = 6;
	private static final int UP = 12;

	private static final String AIR = "minecraft:air";
	private static final char AIR_LETTER = '.';
	private static final char OTHER_LETTER = '?';
	private static final String LETTERS = letters();

	/** "[Lv87] Steve's Golden Dragon": a pet's tag (from memory). */
	private static final Pattern OWNER = Pattern.compile("^(?:\\[Lv\\d+\\] )?(?<name>[A-Za-z0-9_]{1,16})'s? ");

	private RoomSnapshot() {}

	/** The folder that all of a day's rooms go to. */
	public static String folder(LocalDate date) {
		return date + "-rooms";
	}

	/**
	 * @param players everyone the client knows to be a person, the local player first
	 * @param floor   its code, or what to say instead
	 */
	public static List<String> write(RoomScene scene, List<String> players, String floor, LocalDate date) {
		NameMask mask = new NameMask();
		players.forEach(mask::add);
		for (Being b : scene.beings()) {
			if (b.name() != null) namesInTag(b.name(), mask);
		}
		for (Sheet map : scene.maps()) {
			for (Marker m : map.markers()) {
				if (m.name() != null) mask.add(Text.cleanLine(m.name()));
			}
		}
		List<String> out = new ArrayList<>();
		out.add("# room: " + floor + ", " + date);
		out.add("you " + at(scene.x(), scene.y(), scene.z()) + " yaw " + Math.round(scene.yaw()));
		addBeings(scene, mask, out);
		addFrames(scene.frames(), out);
		for (Held h : scene.held()) out.add("hotbar " + h.slot() + " map " + h.mapId());
		addMaps(scene.maps(), mask, out);
		addBlocks(scene, out);
		return out;
	}

	private static void namesInTag(String raw, NameMask mask) {
		CaptureChat.names(raw, mask::add);
		Matcher owner = OWNER.matcher(Text.cleanLine(raw));
		if (owner.find()) mask.add(owner.group("name"));
	}

	private static void addBeings(RoomScene scene, NameMask mask, List<String> out) {
		List<Being> nearest = new ArrayList<>(scene.beings());
		nearest.sort(Comparator.comparingDouble(b -> distanceSquared(b, scene)));
		for (Being b : nearest.subList(0, Math.min(MAX_BEINGS, nearest.size()))) {
			out.add("entity " + b.typeId() + " " + at(b.x(), b.y(), b.z()));
			if (b.name() != null) out.add("name " + text(b.name(), mask));
		}
		leftOut(nearest.size() - MAX_BEINGS, "entity farther away", "entities farther away", out);
	}

	private static double distanceSquared(Being b, RoomScene scene) {
		double dx = b.x() - scene.x(), dy = b.y() - scene.y(), dz = b.z() - scene.z();
		return dx * dx + dy * dy + dz * dz;
	}

	private static void addFrames(List<Frame> frames, List<String> out) {
		for (Frame f : frames.subList(0, Math.min(MAX_FRAMES, frames.size()))) {
			out.add("frame " + f.itemId() + " " + f.x() + " " + f.y() + " " + f.z() + " " + f.facing() + " turn "
					+ f.rotation() + (f.mapId() == null ? "" : " map " + f.mapId()));
		}
		leftOut(frames.size() - MAX_FRAMES, "item frame", "item frames", out);
	}

	private static void addMaps(List<Sheet> maps, NameMask mask, List<String> out) {
		Set<Integer> seen = new HashSet<>();
		int more = 0;
		for (Sheet map : maps) {
			if (!seen.add(map.id())) continue;
			if (seen.size() > MAX_MAPS) {
				more++;
				continue;
			}
			out.add("map " + map.id() + (map.colours() == null ? " not received" : ""));
			for (Marker m : map.markers()) {
				out.add("marker " + m.typeId() + " " + m.x() + " " + m.y() + " turn " + m.rotation());
				if (m.name() != null) out.add("label " + text(m.name(), mask));
			}
			if (map.colours() == null) continue;
			for (int from = 0; from < map.colours().length; from += MAP_WIDTH) {
				out.add("row " + HexFormat.of().formatHex(map.colours(), from, Math.min(from + MAP_WIDTH, map.colours().length)));
			}
		}
		leftOut(more, "map", "maps", out);
	}

	private static void addBlocks(RoomScene scene, List<String> out) {
		int px = (int) Math.floor(scene.x()), py = (int) Math.floor(scene.y()), pz = (int) Math.floor(scene.z());
		Map<String, Character> kinds = new LinkedHashMap<>();
		Set<String> others = new HashSet<>();
		List<String> layers = new ArrayList<>();
		for (int y = py - DOWN; y <= py + UP; y++) {
			List<String> rows = new ArrayList<>();
			boolean empty = true;
			for (int z = pz - SIDE; z <= pz + SIDE; z++) {
				StringBuilder row = new StringBuilder("row ");
				for (int x = px - SIDE; x <= px + SIDE; x++) {
					char letter = letter(scene.blocks().at(x, y, z), kinds, others);
					empty &= letter == AIR_LETTER;
					row.append(letter);
				}
				rows.add(row.toString());
			}
			layers.add("layer " + y + (empty ? " empty" : ""));
			if (!empty) layers.addAll(rows);
		}
		out.add("blocks " + (px - SIDE) + " " + (py - DOWN) + " " + (pz - SIDE)
				+ " to " + (px + SIDE) + " " + (py + UP) + " " + (pz + SIDE));
		kinds.forEach((id, letter) -> out.add("kind " + letter + " " + id));
		if (!others.isEmpty()) {
			out.add("kind " + OTHER_LETTER + " " + others.size() + " other kind" + (others.size() == 1 ? "" : "s"));
		}
		out.addAll(layers);
	}

	private static char letter(String id, Map<String, Character> kinds, Set<String> others) {
		if (id.equals(AIR)) return AIR_LETTER;
		Character known = kinds.get(id);
		if (known != null) return known;
		if (kinds.size() == LETTERS.length()) {
			others.add(id);
			return OTHER_LETTER;
		}
		char next = LETTERS.charAt(kinds.size());
		kinds.put(id, next);
		return next;
	}

	/** Easy ones first; small Greek and Cyrillic letters for a room with very many kinds. */
	private static String letters() {
		StringBuilder s = new StringBuilder();
		for (char c = 'a'; c <= 'z'; c++) s.append(c);
		for (char c = 'A'; c <= 'Z'; c++) s.append(c);
		for (char c = '0'; c <= '9'; c++) s.append(c);
		s.append("!$%&*+=<>@");
		for (char c = 'α'; c <= 'ω'; c++) s.append(c);
		for (char c = 'а'; c <= 'я'; c++) s.append(c);
		return s.toString();
	}

	private static void leftOut(int n, String one, String many, List<String> out) {
		if (n > 0) out.add("# full: left out " + n + " " + (n == 1 ? one : many));
	}

	private static String at(double x, double y, double z) {
		return String.format(Locale.ROOT, "%.2f %.2f %.2f", x, y, z);
	}

	private static String text(String raw, NameMask mask) {
		return mask.apply(raw.replaceAll("\\R", " "));
	}
}
