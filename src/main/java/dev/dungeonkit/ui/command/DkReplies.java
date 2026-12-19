package dev.dungeonkit.ui.command;

import dev.dungeonkit.core.capture.CaptureRecorder;
import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.CommandProblem;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.config.ResetCommand;
import dev.dungeonkit.core.config.SetCommand;
import dev.dungeonkit.core.config.ThemeDefaults;
import dev.dungeonkit.core.deaths.DeathLog;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.StateReport;
import dev.dungeonkit.core.hud.HudScale;
import dev.dungeonkit.core.theme.ThemeFile;
import dev.dungeonkit.core.theme.ThemeProblem;
import dev.dungeonkit.core.theme.ThemeRegistry;
import dev.dungeonkit.core.theme.ThemeSpec;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.run.FinishedRun;
import dev.dungeonkit.core.run.RunLog;
import dev.dungeonkit.core.splits.BestsReset;
import dev.dungeonkit.core.splits.Split;
import dev.dungeonkit.core.splits.SplitBests;
import dev.dungeonkit.core.splits.SplitMillis;
import dev.dungeonkit.core.splits.SplitTimes;
import dev.dungeonkit.core.terminal.TerminalKind;
import dev.dungeonkit.core.terminal.practice.Practice;
import dev.dungeonkit.core.text.TimeFormat;
import dev.dungeonkit.core.wording.WordingCheck;
import dev.dungeonkit.ui.Theme;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** What each {@code /dk} subcommand does to the settings and what it answers. {@link DkTree} decides which one runs. */
public final class DkReplies {
	/** A line of {@code /dk help}; {@code argument} is the placeholder after the command, or "". */
	record Help(String command, String argument, String description) {}

	static final List<Help> HELP = List.of(
			new Help("/dk", "", "opens the settings"),
			new Help("/dk gui", "", "opens the HUD editor"),
			new Help("/dk clickgui", "", "opens the settings as movable panels"),
			new Help("/dk classic", "", "opens the settings as one list"),
			new Help("/dk list", "", "lists every feature and whether it is on"),
			new Help("/dk toggle", "<feature>", "switches a feature on or off"),
			new Help("/dk set", "<setting> <value>", "changes a setting"),
			new Help("/dk reset", "<feature>, general or all", "restores defaults"),
			new Help("/dk theme defaults", "", "takes the theme's own defaults"),
			new Help("/dk theme reload", "", "reads the theme packs again"),
			new Help("/dk theme export", " <name>", "saves this theme as a pack"),
			new Help("/dk clickgui reset", "", "puts the panels back in place"),
			new Help("/dk deaths", "", "lists who died in this or your last run"),
			new Help("/dk last", "", "sums up your last finished run"),
			new Help("/dk runs", "<floor>", "lists your latest runs on a floor"),
			new Help("/dk bests", "", "lists your personal best on each floor"),
			new Help("/dk bests reset", "<floor> or all", "forgets your best times"),
			new Help("/dk want", "", "lists the items marked in chests"),
			new Help("/dk want remove", "<item>", "stops marking an item"),
			new Help("/dk practice", "", "opens a terminal to practise on"),
			new Help("/dk welcome", "", "shows the welcome message again"),
			new Help("/dk capture", "", "records your next run for the developer"),
			new Help("/dk capture stop", "", "ends the capture and saves it"),
			new Help("/dk capture here", "", "saves the room for the developer"),
			new Help("/dk debug state", "", "shows the run as the mod sees it"),
			new Help("/dk debug features", "", "shows which game text came in"),
			new Help("/dk help", "", "shows this list"));

	private static final String CAPTURE_STOP = "/dk capture stop";
	private static final String BESTS = "/dk bests";
	private static final String BESTS_RESET = "/dk bests reset ";
	private static final String BESTS_UNDO = "/dk bests undo";
	private static final String RUNS = "/dk runs ";
	/** Runs {@code /dk runs} lists; the rest are only counted. */
	static final int RUNS_LISTED = 5;
	private static final DateTimeFormatter RUN_DATE = DateTimeFormatter.ofPattern("MMM d HH:mm", Locale.ENGLISH);
	private static final String ALL = "all";
	/** Texts named in one line of {@code /dk debug features}; more don't fit. */
	private static final int MISSING_NAMED = 2;
	/** Takes the defaults of the theme that is on ({@link #themeDefaults()}). */
	public static final String THEME_DEFAULTS = "/dk theme defaults";
	/** What {@code /dk theme export} is typed as, before the name. */
	static final String THEME_EXPORT = "/dk theme export ";
	private static final String SET_HUD_SCALE = SetCommand.COMMAND + Config.HUD_SCALE + " ";

	private final Config config;
	private final ResetCommand reset;
	private final IntSupplier guiScale;

	/** @param guiScale the window's GUI scale now: at which sizes the HUD is sharp */
	public DkReplies(Config config, IntSupplier guiScale) {
		this.config = config;
		this.guiScale = guiScale;
		this.reset = new ResetCommand(config);
	}

	Reply help() {
		List<ChatLine> out = new ArrayList<>();
		out.add(ChatLine.heading("DungeonKit commands"));
		for (Help h : HELP) {
			String typed = h.argument().isEmpty() ? h.command() : h.command() + " ";
			ChatLine line = ChatLine.start();
			int from = line.size();
			line.text("  " + h.command(), Theme.TEXT_PRIMARY);
			if (!h.argument().isEmpty()) line.text(" " + h.argument(), Theme.TEXT_MUTED);
			out.add(line.text(" " + h.description(), Theme.TEXT_SECONDARY)
					.link(from, null, "Click to type " + h.command(), typed));
		}
		return Reply.info(out);
	}

	Reply list() {
		List<ChatLine> out = new ArrayList<>();
		out.add(ChatLine.heading("DungeonKit settings"));
		for (Category category : Category.values()) {
			List<FeatureSettings> features = config.features(category);
			boolean general = category == Category.GENERAL;
			if (features.isEmpty() && !general) continue;
			out.add(ChatLine.start().text(category.label(), Theme.TEXT_SECONDARY));
			if (general) {
				for (OptionSpec<?> spec : config.global().specs()) out.add(globalLine(spec));
			}
			for (FeatureSettings f : features) out.add(featureLine(f));
		}
		out.add(ChatLine.start().text("Click a feature to toggle it", Theme.TEXT_MUTED)
				.hint("/dk for all settings", "/dk")
				.hint("/dk help for commands", "/dk help"));
		return Reply.info(out);
	}

	private ChatLine globalLine(OptionSpec<?> spec) {
		ChatLine line = ChatLine.start();
		int from = line.size();
		line.text("  " + spec.name() + " ", Theme.TEXT_PRIMARY);
		if (spec instanceof OptionSpec.BoolOption) {
			line.pill(config.global().bool(spec.key()));
		} else {
			line.text(config.global().format(spec.key()), Theme.TEXT_PRIMARY).text(spec.unit(), Theme.TEXT_MUTED);
		}
		String command = SetCommand.COMMAND + spec.key();
		return line.link(from, spec.description(), "Click to set (" + command + ")", command + " ");
	}

	private static ChatLine featureLine(FeatureSettings f) {
		ChatLine line = ChatLine.start();
		int from = line.size();
		return line.text("  " + f.spec().name() + " ", Theme.TEXT_PRIMARY).pill(f.enabled())
				.link(from, f.spec().description(), "Click to toggle (" + f.id() + ")", "/dk toggle " + f.id());
	}

	Reply toggle(String input) {
		String word = input.strip();
		if (word.isEmpty()) return Reply.error(ChatLine.of("Which feature?").hint("/dk toggle", "/dk toggle "));
		Optional<FeatureSettings> found = config.featureNamed(word);
		if (found.isEmpty()) return problem(new CommandProblem("No feature called", word, "/dk list for names", "/dk list"));
		FeatureSettings f = found.get();
		boolean on = f.toggle();
		return Reply.confirm(ChatLine.of(f.spec().name() + " ").pill(on).hint("undo", "/dk toggle " + f.id()));
	}

	/** Feature ids that can complete {@code input}. */
	List<String> completeToggle(String input) {
		String partial = input.toLowerCase(Locale.ROOT);
		return config.features().stream().map(FeatureSettings::id).filter(id -> id.startsWith(partial)).toList();
	}

	Reply set(String input) {
		return switch (SetCommand.run(config, input)) {
			case SetCommand.Changed c -> {
				ChatLine line = ChatLine.of(c.label() + " ");
				if (c.toggle()) line.pill(c.after().equals("on"));
				else line.text(c.after(), Theme.ACCENT).text(c.unit(), Theme.TEXT_MUTED);
				if (c.clamped()) line.text(" (nearest allowed)", Theme.TEXT_MUTED);
				if (c.undo().startsWith(SET_HUD_SCALE)) blurry(line);
				yield Reply.confirm(c.unchanged() ? line.text(" (already)", Theme.TEXT_MUTED) : line.hint("undo", c.undo()));
			}
			case CommandProblem p -> problem(p);
		};
	}

	/** Any HUD scale can be typed, but the slider only stops at the sharp ones: says so, and which is next to it. */
	private void blurry(ChatLine line) {
		int percent = config.global().integer(Config.HUD_SCALE), gui = guiScale.getAsInt();
		if (HudScale.isSharp(percent, gui)) return;
		line.text(" (blurry, " + HudScale.nearestSharp(percent, gui) + "% is sharp)", Theme.TEXT_MUTED);
	}

	SetCommand.Completion completeSet(String input) {
		return SetCommand.complete(config, input);
	}

	Reply reset(String input) {
		return switch (reset.run(input)) {
			case ResetCommand.Done d -> {
				ChatLine line = ChatLine.of(d.label() + (d.changed() ? " reset to defaults" : " already at defaults"));
				d.feature().ifPresent(f -> line.text(", now ", Theme.TEXT_PRIMARY).pill(f.enabled()));
				if (d.changed() && d.label().equals(ResetCommand.ALL_LABEL)) {
					line.text(" (HUD layout kept)", Theme.TEXT_MUTED);
				}
				yield Reply.confirm(d.changed() ? line.hint("undo", ResetCommand.UNDO_COMMAND) : line);
			}
			case ResetCommand.Undone u -> Reply.confirm(ChatLine.of("Reset undone: " + u.label()));
			case CommandProblem p -> problem(p);
		};
	}

	List<String> completeReset(String input) {
		return reset.complete(input);
	}

	/** The best full run per floor, and what its best segments add up to. A floor can have best splits without either. */
	Reply bests(SplitBests bests) {
		if (bests.floors().isEmpty()) return Reply.info(List.of(ChatLine.of("No best times yet")));
		List<ChatLine> out = new ArrayList<>();
		out.add(ChatLine.heading("Personal bests"));
		for (Floor floor : bests.floors()) {
			long end = bests.of(floor).get(Split.END);
			boolean unknown = end == SplitTimes.UNKNOWN;
			ChatLine line = ChatLine.row("  " + floor.code(), unknown ? Theme.UNKNOWN : SplitMillis.text(end), unknown);
			long possible = bests.possible(floor);
			if (possible != SplitTimes.UNKNOWN) line.text(", possible " + SplitMillis.text(possible), Theme.TEXT_MUTED);
			out.add(line);
		}
		out.add(ChatLine.start().text("Bugged time or new gear?", Theme.TEXT_MUTED).hint("/dk bests reset", BESTS_RESET));
		return Reply.info(out);
	}

	/** Forgets a floor's bests, or all. Like {@code /dk reset} it asks nothing first, because undo covers a slip. */
	Reply resetBests(BestsReset reset, String input) {
		String word = input.strip();
		if (word.isEmpty()) {
			return problem(new CommandProblem("Reset which best times?", "a floor or all", "type one", BESTS_RESET));
		}
		boolean all = word.equalsIgnoreCase(ALL);
		Optional<Floor> floor = Floor.parse(word);
		if (!all && floor.isEmpty()) {
			return problem(new CommandProblem("No floor called", word, "F7, M7 or E for example", BESTS_RESET));
		}
		String what = all ? "All best times" : floor.get().code() + " best times";
		if (!reset.reset(all ? reset.bests().floors() : List.of(floor.get()))) {
			return Reply.confirm(ChatLine.of(what + " already empty"));
		}
		return Reply.confirm(ChatLine.of(what + " reset").hint("undo", BESTS_UNDO));
	}

	Reply undoBests(BestsReset reset) {
		List<Floor> back = reset.undo();
		if (back.isEmpty()) return problem(new CommandProblem("No reset to undo", "", "/dk bests for your times", BESTS));
		return Reply.confirm(ChatLine.of("Reset undone: "
				+ back.stream().map(Floor::code).collect(Collectors.joining(", ")) + " best times"));
	}

	/** Floors that have bests, and all, as far as they fit {@code input}. */
	List<String> completeBests(SplitBests bests, String input) {
		String partial = input.toLowerCase(Locale.ROOT);
		return Stream.concat(Stream.of(ALL), bests.floors().stream().map(Floor::code))
				.filter(w -> w.toLowerCase(Locale.ROOT).startsWith(partial)).toList();
	}

	/**
	 * The line that comes when the theme has changed and it has defaults of its own that differ from what is set ({@link
	 * ThemeDefaults#offer}); {@code null} when there are none. Changes nothing: "use them" types {@link #THEME_DEFAULTS}.
	 */
	public Reply themeOffer() {
		ThemeSpec theme = currentTheme();
		List<ThemeDefaults.Change> changes = ThemeDefaults.offer(config, theme);
		if (changes.isEmpty()) return null;
		ChatLine line = ChatLine.of(theme.name() + " has its own defaults for ");
		int from = line.size();
		line.text(changes.size() == 1 ? "1 setting" : changes.size() + " settings", Theme.TEXT_PRIMARY)
				.link(from, changeList(changes), "Click to type " + THEME_DEFAULTS, THEME_DEFAULTS);
		return Reply.info(List.of(line.hint("use them", THEME_DEFAULTS)));
	}

	/** {@link #THEME_DEFAULTS}: takes them, and names each setting it changed. */
	public Reply themeDefaults() {
		ThemeSpec theme = currentTheme();
		List<ThemeDefaults.Change> changes = ThemeDefaults.apply(config, theme);
		if (changes.isEmpty()) {
			return Reply.info(List.of(ChatLine.of(theme.name() + "'s defaults are all set")
					.text(" (your own values are kept)", Theme.TEXT_MUTED)));
		}
		List<ChatLine> out = new ArrayList<>();
		out.add(ChatLine.of(theme.name() + "'s defaults taken"));
		for (ThemeDefaults.Change c : changes) {
			out.add(ChatLine.start().text("  " + c.label() + " ", Theme.TEXT_SECONDARY).text(c.to(), Theme.ACCENT)
					.text(" (was " + c.from() + ")", Theme.TEXT_MUTED));
		}
		return new Reply(Reply.Kind.CONFIRM, out);
	}

	/** The theme drawn now: the chosen one, or Cryptlight while a chosen pack is missing. */
	private ThemeSpec currentTheme() {
		return ThemeRegistry.installed().byId(config.global().themeId(Config.THEME));
	}

	/** The chosen theme's name, or the id of a chosen pack that isn't installed. */
	private String chosenThemeName() {
		String id = config.global().themeId(Config.THEME);
		return ThemeRegistry.installed().find(id).map(ThemeSpec::name).orElse(id + " (not installed, Cryptlight drawn)");
	}

	/** The most problems {@link #themeReload} lists; the log has all. */
	static final int MAX_PROBLEM_LINES = 5;

	/** {@code /dk theme reload}: what is installed now and what was wrong; the look follows on the next frame. */
	Reply themeReload(ThemeRegistry registry) {
		List<ChatLine> out = new ArrayList<>();
		List<ThemeSpec> packs = registry.packs();
		ChatLine head = ChatLine.of(packs.isEmpty() ? "Theme packs read: none" : "Theme packs read: ");
		for (int i = 0; i < packs.size(); i++) {
			head.text((i == 0 ? "" : ", ") + packs.get(i).name(), Theme.TEXT_PRIMARY);
		}
		out.add(head);
		String id = config.global().themeId(Config.THEME);
		if (registry.find(id).isEmpty()) {
			out.add(ChatLine.start().text("  " + id + " isn't installed: Cryptlight is drawn until it is", Theme.WARNING));
		}
		List<ThemeProblem> problems = registry.allProblems();
		for (ThemeProblem p : problems.subList(0, Math.min(MAX_PROBLEM_LINES, problems.size()))) {
			out.add(ChatLine.start().text("  " + p, Theme.TEXT_MUTED));
		}
		if (problems.size() > MAX_PROBLEM_LINES) {
			out.add(ChatLine.start().text("  +" + (problems.size() - MAX_PROBLEM_LINES) + " more in the log", Theme.TEXT_MUTED));
		}
		return Reply.info(out);
	}

	/** Writes a new pack's {@code theme.json} ({@code /dk theme export}); the glue knows the folder. */
	@FunctionalInterface
	public interface PackWriter {
		/**
		 * Writes {@code json} as {@code themes/<folder>/theme.json}, never over a folder that is there.
		 *
		 * @return why it couldn't, or empty when it was written
		 */
		Optional<String> write(String folder, String json);
	}

	/**
	 * {@code /dk theme export <name>}: the theme drawn now as a new pack called {@code name}, every key written out and extending
	 * the built-in it comes from, so it is a starting point to change. Refuses a name that can't be a pack's folder, one that is
	 * taken, and a folder that is there; then reads the packs again.
	 */
	public Reply themeExport(String words, PackWriter writer, Supplier<ThemeRegistry> reload) {
		String name = words.strip();
		if (name.isEmpty()) {
			return Reply.error(ChatLine.of("Name the new theme: ").text(THEME_EXPORT + "<name>", Theme.TEXT_PRIMARY));
		}
		Optional<String> id = ThemeFile.idFor(name);
		if (id.isEmpty() || name.codePointCount(0, name.length()) > ThemeFile.MAX_NAME) {
			return Reply.error(ChatLine.of("\"" + name + "\" can't be a theme's name")
					.text(" (letters, digits, - and _, up to " + ThemeFile.MAX_NAME + ")", Theme.TEXT_MUTED));
		}
		ThemeRegistry registry = ThemeRegistry.installed();
		if (registry.find(id.get()).isPresent()) {
			return Reply.error(ChatLine.of("There is a theme called " + id.get() + " already")
					.text(" (pick another name)", Theme.TEXT_MUTED));
		}
		ThemeSpec theme = currentTheme();
		String root = registry.root(theme).id();
		Optional<String> failed = writer.write(name, ThemeFile.write(theme.renamed(id.get(), name, root), root));
		if (failed.isPresent()) {
			return Reply.error(ChatLine.of("Couldn't write the theme: " + failed.get()));
		}
		ThemeRegistry now = reload.get();
		List<ChatLine> out = new ArrayList<>();
		out.add(ChatLine.of(theme.name() + " saved as " + name).text(" (themes/" + name + "/theme.json)", Theme.TEXT_MUTED)
				.hint("use it", SetCommand.COMMAND + Config.THEME + " " + id.get()));
		if (now.find(id.get()).isEmpty()) {
			out.add(ChatLine.start().text("  It wasn't read back; /dk theme reload says why", Theme.WARNING));
		}
		return new Reply(Reply.Kind.CONFIRM, out);
	}

	/** {@code /dk theme} alone. */
	Reply theme() {
		return Reply.info(List.of(ChatLine.of("Theme: " + chosenThemeName()).hint(THEME_DEFAULTS, THEME_DEFAULTS)
				.hint("/dk set theme", SetCommand.COMMAND + Config.THEME + " ")));
	}

	private static String changeList(List<ThemeDefaults.Change> changes) {
		return changes.stream().map(c -> c.label() + ": " + c.to()).collect(Collectors.joining("\n"));
	}

	/** {@code /dk clickgui reset}: the ClickGUI's panels are back where they start. */
	Reply clickGuiReset() {
		return Reply.confirm(ChatLine.of("ClickGUI panels are back in their start places").hint("open it", "/dk clickgui"));
	}

	Reply welcome() {
		return Reply.confirm(ChatLine.of("Welcome to DungeonKit")
				.hint("/dk for settings", "/dk")
				.hint("/dk gui for the HUD editor", "/dk gui"));
	}

	/**
	 * A line per death. The cause stands after a colon because it can be a mob ("Wither Skeleton") or something that
	 * happened ("fell into the void"), and the chat line doesn't reliably say which.
	 */
	Reply deaths(DeathLog log) {
		if (!log.seenRun()) return Reply.info(List.of(ChatLine.of("No dungeon run seen yet")));
		List<DeathLog.Death> deaths = log.deaths();
		List<ChatLine> out = new ArrayList<>();
		if (deaths.isEmpty()) {
			out.add(ChatLine.of(log.running() ? "Nobody has died this run" : "Nobody died in your last run"));
		} else {
			out.add(ChatLine.heading(log.running() ? "Deaths this run" : "Deaths in your last run"));
		}
		for (DeathLog.Death d : deaths) {
			ChatLine line = ChatLine.start().text("  ", Theme.TEXT_PRIMARY);
			if (d.seconds().isPresent()) line.text(TimeFormat.seconds(d.seconds().getAsInt()), Theme.TEXT_SECONDARY);
			else line.text(Theme.UNKNOWN, Theme.TEXT_MUTED);
			out.add(line.text(" " + (log.isLocal(d) ? "You" : d.player()) + ":", Theme.TEXT_PRIMARY)
					.text(" " + d.cause(), Theme.DANGER));
		}
		if (log.gaps()) {
			out.add(ChatLine.start().text("Some may be missing, DungeonKit did not see the whole run", Theme.TEXT_MUTED));
		}
		return Reply.info(out);
	}

	/**
	 * The run that ended last, in five lines or six: how it went, its time against your best, score, counts, and the split
	 * that lost the most. A muted {@code —} for what was never known; the last line says when part of the run was missed.
	 */
	Reply last(Optional<FinishedRun> last) {
		if (last.isEmpty()) return Reply.info(List.of(ChatLine.of("No finished run seen yet")));
		FinishedRun r = last.get();
		boolean colourblind = config.global().bool(Config.COLOURBLIND);
		List<ChatLine> out = new ArrayList<>();
		out.add(ChatLine.heading("Last run: " + r.floor().map(f -> f.code() + ", ").orElse("") + (r.won() ? "won" : "lost")));
		ChatLine time = known("Time", r.time().isPresent() ? SplitMillis.text(r.time().getAsLong()) : Theme.UNKNOWN);
		if (r.delta().isPresent()) {
			long d = r.delta().getAsLong();
			boolean best = r.whole() && d < 0;
			time.text(" " + SplitMillis.delta(d), best ? Theme.GOLD : Theme.delta(d, colourblind))
					.text(best ? ", a new personal best" : " against your best", Theme.TEXT_MUTED);
		}
		out.add(time);
		out.add(known("Score", r.score().isEmpty() ? Theme.UNKNOWN
				: r.score().getAsInt() + r.rank().map(rank -> " (" + rank + ")").orElse("")));
		ChatLine counts = known("Secrets", count(r.secrets()));
		out.add(counts.text(", crypts ", Theme.TEXT_SECONDARY).text(count(r.crypts()), tone(r.crypts()))
				.text(", deaths ", Theme.TEXT_SECONDARY).text(count(r.deaths()), tone(r.deaths())));
		if (r.loss().isPresent()) {
			out.add(known("Most time lost", r.loss().get().split().label())
					.text(" " + SplitMillis.delta(r.loss().get().millis()), Theme.danger(colourblind)));
		} else {
			out.add(ChatLine.row("Most time lost", r.compared() ? "none" : Theme.UNKNOWN, true));
		}
		if (!r.whole()) out.add(ChatLine.start().text("Not the whole run was seen, so counts may be short", Theme.TEXT_MUTED));
		return Reply.info(out);
	}

	/**
	 * A floor's saved runs: how many, best and median of the won ones, then the latest {@link #RUNS_LISTED} with date,
	 * time and score. A lost run says so in the danger colour.
	 *
	 * @param input    what was typed after {@code runs}: a floor, or nothing for {@code here}
	 * @param here     the floor meant without one (the dungeon you are in, or your last run's)
	 * @param zone     for the dates
	 */
	Reply runs(RunLog log, String input, Optional<Floor> here, ZoneId zone) {
		String word = input.strip();
		Optional<Floor> floor = word.isEmpty() ? here : Floor.parse(word);
		if (floor.isEmpty()) {
			return word.isEmpty()
					? problem(new CommandProblem("Runs on which floor?", "", "F7, M7 or E for example", RUNS))
					: problem(new CommandProblem("No floor called", word, "F7, M7 or E for example", RUNS));
		}
		Floor f = floor.get();
		List<RunLog.Entry> runs = log.runs(f);
		if (runs.isEmpty()) return Reply.info(List.of(ChatLine.of("No " + f.code() + " runs saved yet")));
		boolean colourblind = config.global().bool(Config.COLOURBLIND);
		List<ChatLine> out = new ArrayList<>();
		int wins = log.timedWins(f);
		out.add(ChatLine.heading(f.code() + ": " + runs.size() + (runs.size() == 1 ? " run" : " runs") + " saved, "
				+ wins + " won"));
		ChatLine best = known("Best", log.best(f).isPresent() ? SplitMillis.text(log.best(f).getAsLong()) : Theme.UNKNOWN);
		String median = log.median(f).isPresent() ? SplitMillis.text(log.median(f).getAsLong()) : Theme.UNKNOWN;
		out.add(best.text(", median ", Theme.TEXT_SECONDARY)
				.text(median, median.equals(Theme.UNKNOWN) ? Theme.TEXT_MUTED : Theme.TEXT_PRIMARY));
		for (RunLog.Entry e : runs.subList(0, Math.min(RUNS_LISTED, runs.size()))) {
			ChatLine line = ChatLine.start().text("  " + RUN_DATE.format(Instant.ofEpochMilli(e.date()).atZone(zone)),
					Theme.TEXT_SECONDARY);
			boolean time = e.time().isPresent();
			line.text("  " + (time ? SplitMillis.text(e.time().getAsLong()) : Theme.UNKNOWN),
					time ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);
			if (e.score().isPresent()) {
				line.text("  " + e.score().getAsInt() + e.rank().map(r -> " (" + r + ")").orElse(""), Theme.TEXT_PRIMARY);
			}
			if (!e.won()) line.text("  lost", Theme.danger(colourblind));
			out.add(line);
		}
		return Reply.info(out);
	}

	/** Floors with saved runs, as far as they fit {@code input}. */
	List<String> completeRuns(RunLog log, String input) {
		String partial = input.toLowerCase(Locale.ROOT);
		return log.floors().stream().map(Floor::code).filter(w -> w.toLowerCase(Locale.ROOT).startsWith(partial)).toList();
	}

	/** {@code label value}, the value muted when it is {@code —}. */
	private static ChatLine known(String label, String value) {
		return ChatLine.row(label, value, value.equals(Theme.UNKNOWN));
	}

	private static String count(OptionalInt n) {
		return n.isPresent() ? Integer.toString(n.getAsInt()) : Theme.UNKNOWN;
	}

	private static int tone(OptionalInt n) {
		return n.isPresent() ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED;
	}

	/**
	 * For bug reports, so it has to fit one screenshot: the open chat shows 20 lines.
	 *
	 * @param versions    of the mod and the game
	 * @param eventErrors listeners and polls that threw (each logs its first failure only); muted while zero
	 * @param unreadable  parts of the game the mod should read but can't; "nothing", muted, when all is well
	 */
	Reply debugState(String versions, DungeonState state, int eventErrors, List<String> unreadable) {
		List<ChatLine> out = new ArrayList<>();
		out.add(ChatLine.heading("DungeonKit " + versions));
		for (StateReport.Row row : StateReport.rows(state)) {
			out.add(ChatLine.row(row.label(), row.value(), row.value().equals(StateReport.UNKNOWN)));
		}
		out.add(ChatLine.row("Event errors", eventErrors == 0 ? "0" : eventErrors + ", see the game log", eventErrors == 0));
		out.add(ChatLine.row("Can't read", unreadable.isEmpty() ? "nothing" : String.join(", ", unreadable),
				unreadable.isEmpty()));
		return Reply.info(out);
	}

	Reply debug() {
		return Reply.error(ChatLine.of("Debug what?").hint("/dk debug state", "/dk debug state")
				.hint("/dk debug features", "/dk debug features"));
	}

	/** After a run: which features waited in vain for the game's text, so that its wording may be another one. */
	Reply debugFeatures(WordingCheck check) {
		if (!check.seenRun()) return Reply.info(List.of(ChatLine.of("No dungeon run seen yet")));
		List<ChatLine> out = new ArrayList<>();
		out.add(ChatLine.heading("Game text in " + (check.running() ? "this run" : "your last run")
				+ check.floor().map(f -> " (" + f.code() + ")").orElse("")));
		boolean missing = false;
		for (WordingCheck.Row row : check.rows()) {
			out.add(textLine(row));
			missing |= !row.missing().isEmpty();
		}
		if (missing) {
			out.add(ChatLine.start().text("The game may word it another way", Theme.TEXT_MUTED)
					.hint("/dk capture", "/dk capture"));
		} else {
			out.add(ChatLine.start().text(check.whole() ? "Nothing missing"
					: "Not the whole run was seen, so nothing counts as missing", Theme.TEXT_MUTED));
		}
		return Reply.info(out);
	}

	/** {@code Maxor crystals 0/3, missing: pickup, placing +1}; one chat line whatever is missing. */
	private static ChatLine textLine(WordingCheck.Row row) {
		List<String> gone = row.missing();
		ChatLine line = ChatLine.row("  " + row.feature(), row.came() + "/" + row.checked(), true);
		if (gone.isEmpty()) return line;
		int more = gone.size() - MISSING_NAMED;
		return line.text(", missing: " + String.join(", ", gone.subList(0, Math.min(gone.size(), MISSING_NAMED)))
				+ (more > 0 ? " +" + more : ""), Theme.WARNING);
	}

	/** Arms a capture; typed again, it says how far it is. */
	Reply capture(CaptureRecorder recorder) {
		boolean idle = recorder.status().stage() == CaptureRecorder.Stage.IDLE;
		if (idle) recorder.arm();
		CaptureRecorder.Status now = recorder.status();
		if (now.stage() == CaptureRecorder.Stage.RECORDING) {
			// Two counts are enough to see that it works; the files have the rest.
			ChatLine line = ChatLine.of("Capture recording: " + count(now.chatLines(), "chat line") + ", "
					+ count(now.menus(), "menu")).hint(CAPTURE_STOP + " to save now", CAPTURE_STOP);
			return idle ? Reply.confirm(line) : Reply.info(List.of(line));
		}
		if (idle) {
			return Reply.confirm(ChatLine.of("Capture armed. Play one dungeon run and it saves by itself")
					.hint(CAPTURE_STOP + " to cancel", CAPTURE_STOP));
		}
		return Reply.info(List.of(ChatLine.of("Capture armed, waiting for a dungeon")
				.hint(CAPTURE_STOP + " to cancel", CAPTURE_STOP)));
	}

	Reply captureStop(CaptureRecorder recorder) {
		if (recorder.status().stage() == CaptureRecorder.Stage.IDLE) {
			return Reply.error(ChatLine.of("No capture to stop").hint("/dk capture to start one", "/dk capture"));
		}
		Optional<CaptureRecorder.Saved> saved = recorder.stop();
		if (saved.isEmpty()) return Reply.confirm(ChatLine.of("Capture cancelled, nothing was recorded"));
		return CaptureNotice.reply(saved.get());
	}

	private static String count(int n, String what) {
		return n + " " + what + (n == 1 ? "" : "s");
	}

	/**
	 * {@code /dk practice <kind>}: opens a practice terminal of that kind ({@link Practice#word}). Nothing goes to the
	 * server. {@code null} when it opened: the screen says its keys, and a chat line would stand under it.
	 */
	Reply practice(String words, Consumer<Optional<TerminalKind>> open) {
		String w = words.strip();
		Optional<TerminalKind> kind = Practice.kind(w);
		if (!w.isEmpty() && kind.isEmpty()) {
			return problem(new CommandProblem("No terminal called", w, "try " + String.join(", ", practiceWords()),
					"/dk practice "));
		}
		open.accept(kind);
		return null;
	}

	List<String> completePractice(String input) {
		String partial = input.strip().toLowerCase(Locale.ROOT);
		return practiceWords().stream().filter(w -> w.startsWith(partial)).toList();
	}

	private static List<String> practiceWords() {
		return Practice.KINDS.stream().map(Practice::word).toList();
	}

	/** {@code words}: everything after {@code /dk }. */
	Reply unknown(String words) {
		return problem(new CommandProblem("No command called", "/dk " + words, "/dk help for commands", "/dk help"));
	}

	private static Reply problem(CommandProblem p) {
		ChatLine line = ChatLine.of(p.message());
		if (!p.subject().isEmpty()) line.text(" ", Theme.TEXT_PRIMARY).text(p.subject(), Theme.DANGER);
		return Reply.error(line.hint(p.hintText(), p.hintCommand()));
	}
}
