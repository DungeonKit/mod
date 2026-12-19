package dev.dungeonkit.core.capture;

import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.text.Text;
import dev.dungeonkit.core.text.TimeFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** What one capture has collected so far, with the real names; {@link #finish} turns it into files without them. */
final class Recording {
	private static final DateTimeFormatter FOLDER_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm", Locale.ROOT);

	private record Chat(long atMs, String raw, List<String> speakers) {}

	private record ActionBar(long atMs, String raw) {}

	private final long startMs;
	private final LocalDateTime date;
	private final int maxChatLines;
	private final int maxActionBars;
	private final List<Chat> chat = new ArrayList<>();
	/** The first example of each {@link ActionBarShape}. */
	private final Map<String, ActionBar> actionBars = new LinkedHashMap<>();
	private final Map<RunPhase, List<String>> sidebars = new EnumMap<>(RunPhase.class);
	private final Map<RunPhase, List<String>> tabs = new EnumMap<>(RunPhase.class);
	private final NameMask mask = new NameMask();
	private final MenuLog menus;
	private Optional<Floor> floor = Optional.empty();
	private RunPhase phase = RunPhase.LOBBY;
	private int leftOut;
	private boolean actionBarsLeftOut;

	Recording(long startMs, LocalDateTime date, int maxChatLines, int maxActionBars) {
		this.startMs = startMs;
		this.date = date;
		this.maxChatLines = maxChatLines;
		this.maxActionBars = maxActionBars;
		this.menus = new MenuLog(startMs, mask::add);
	}

	Optional<Floor> floor() {
		return floor;
	}

	void floor(Floor known) {
		floor = Optional.of(known);
	}

	RunPhase phase() {
		return phase;
	}

	void phase(RunPhase now) {
		phase = now;
	}

	int chatLines() {
		return chat.size();
	}

	int actionBars() {
		return actionBars.size();
	}

	int snapshots() {
		return sidebars.size() + tabs.size();
	}

	int menus() {
		return menus.count();
	}

	/** Once per tick. @param open the container on screen, or null */
	void menu(CaptureMenu open, long nowMs) {
		menus.look(open, nowMs);
	}

	void player(String name) {
		mask.add(name);
	}

	void chat(String raw, long nowMs) {
		CaptureChat.names(raw, mask::add);
		if (!CaptureChat.keep(raw)) return;
		if (chat.size() < maxChatLines) chat.add(new Chat(nowMs - startMs, raw, CaptureChat.speakers(raw)));
		else leftOut++;
	}

	/** Unlike chat, all of it is the game's text, so nothing is left out for looking like someone talking. */
	void actionBar(String plain, String raw, long nowMs) {
		if (plain.isEmpty()) return;
		String shape = ActionBarShape.of(plain);
		if (actionBars.containsKey(shape)) return;
		if (actionBars.size() >= maxActionBars) {
			actionBarsLeftOut = true;
			return;
		}
		CaptureChat.names(raw, mask::add);
		actionBars.put(shape, new ActionBar(nowMs - startMs, raw));
	}

	void sidebar(List<String> titleAndLines) {
		keepFullest(sidebars, titleAndLines);
	}

	void tab(List<String> lines) {
		keepFullest(tabs, lines);
	}

	/** The first one of the phase, unless a later one has more lines: right after joining they are still filling up. */
	private void keepFullest(Map<RunPhase, List<String>> snapshots, List<String> lines) {
		snapshots.merge(phase, lines, (old, next) -> next.size() > old.size() ? next : old);
	}

	/** For a phase in which neither changed, so nothing was posted: what was on screen then. */
	void fillMissing(List<String> sidebar, List<String> tab) {
		if (sidebar != null) sidebars.putIfAbsent(phase, sidebar);
		if (tab != null) tabs.putIfAbsent(phase, tab);
	}

	Capture finish() {
		menus.close(); // before anything is written: it can still find names
		sidebars.values().forEach(lines -> lines.forEach(mask::addSidebarLine));
		String floorCode = floor.map(Floor::code).orElse("unknown");
		String header = "# capture: " + floorCode + ", " + date.toLocalDate();
		Map<String, List<String>> files = new LinkedHashMap<>();
		List<String> chatFile = new ArrayList<>();
		chatFile.add(header);
		for (Chat line : chat) {
			if (line.speakers().stream().anyMatch(mask::knows)) continue;
			String at = "# +" + TimeFormat.clock(line.atMs());
			if (!line.speakers().stream().allMatch(CaptureChat::isLabel)) {
				chatFile.add(at + " left out: may be someone's chat");
				continue;
			}
			chatFile.add(at);
			if (line.raw().isEmpty()) chatFile.add("");
			line.raw().lines().map(this::written).forEach(chatFile::add);
		}
		if (leftOut > 0) {
			chatFile.add("# full: kept the first " + maxChatLines + " chat lines, left out " + leftOut + " later ones");
		}
		if (chatFile.size() > 1) files.put("chat.txt", chatFile);
		addActionBars(files, header);
		addSnapshots(files, "scoreboard", sidebars, header);
		addSnapshots(files, "tab", tabs, header);
		menus.write(files, header, mask::apply);
		return new Capture(FOLDER_DATE.format(date) + "-" + floorCode, files);
	}

	private void addActionBars(Map<String, List<String>> files, String header) {
		if (actionBars.isEmpty()) return;
		List<String> file = new ArrayList<>();
		file.add(header);
		// Without the names, lines about different players can turn out to be the same kind.
		Set<String> written = new HashSet<>();
		for (ActionBar bar : actionBars.values()) {
			List<String> lines = bar.raw().lines().map(this::written).toList();
			if (!written.add(ActionBarShape.of(Text.cleanLine(String.join("\n", lines))))) continue;
			file.add("# +" + TimeFormat.clock(bar.atMs()));
			file.addAll(lines);
		}
		if (actionBarsLeftOut) file.add("# full: kept the first " + maxActionBars + " kinds of line, left out later ones");
		files.put("actionbar.txt", file);
	}

	/** Without names, but a boss keeps its own ("[BOSS] Storm") even if a player shares it. */
	private String written(String line) {
		int words = CaptureChat.afterGameSpeaker(line);
		String masked = line.substring(0, words) + mask.apply(line.substring(words));
		// Files are read back without their "# " comments. A leading reset code changes nothing else.
		return masked.startsWith("# ") ? "§r" + masked : masked;
	}

	private void addSnapshots(Map<String, List<String>> files, String prefix, Map<RunPhase, List<String>> snapshots,
			String header) {
		snapshots.forEach((phase, lines) -> {
			List<String> file = new ArrayList<>();
			file.add(header);
			lines.stream().map(this::written).forEach(file::add);
			files.put(prefix + "_" + phase.name().toLowerCase(Locale.ROOT) + ".txt", file);
		});
	}
}
