package dev.dungeonkit.ui.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.CommandNode;
import dev.dungeonkit.core.capture.CaptureRecorder;
import dev.dungeonkit.core.config.SetCommand;
import dev.dungeonkit.core.deaths.DeathLog;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.run.FinishedRun;
import dev.dungeonkit.core.run.RunLog;
import dev.dungeonkit.core.splits.BestsReset;
import dev.dungeonkit.core.terminal.TerminalKind;
import dev.dungeonkit.core.wanted.WantedItems;
import dev.dungeonkit.core.wording.WordingCheck;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.Collection;
import dev.dungeonkit.core.theme.ThemeRegistry;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * The Brigadier tree of {@code /dk} and {@code /dungeonkit}, for any command source {@code S}, so tests can run it on a
 * plain dispatcher.
 *
 * <p>Nothing a player types may fail in Brigadier: Fabric hands a client command that fails with "unknown command" on
 * to the server, and the other failures show vanilla's red error instead of a {@code [DK]} line. So every node has an
 * {@code executes}, and everything after a subcommand is one argument ({@link FreeWords}) that {@link DkReplies} reads.
 */
public final class DkTree<S> {
	private static final String WORDS = "words";

	/**
	 * What the commands reach outside the settings.
	 *
	 * @param unreadable  parts of the game the mod should read but can't
	 * @param version     of the mod and the game ("0.1.0, Minecraft 26.3"), for bug reports
	 * @param captureRoom writes down what is around the player; the file, or empty when that failed
	 * @param deaths      this run's deaths, or the last one's
	 * @param bests       best split times, and how to forget them
	 * @param wording     which game text came in this run, or the last one
	 * @param last        the run that ended last
	 * @param runs        the saved runs of each floor
	 * @param reloadThemes reads the themes folder again and installs what it found
	 * @param writeThemePack writes a new pack's {@code theme.json} into the themes folder ({@code /dk theme export})
	 * @param practice    opens a practice terminal of that kind, or of a random one
	 * @param openClickGui opens the ClickGUI ({@code /dk clickgui}, docs/DESIGN.md "ClickGUI")
	 * @param openClassic opens the classic settings screen ({@code /dk classic}); {@code openSettings} is what plain
	 *                    {@code /dk} opens: the ClickGUI, or the classic screen while "ClickGUI" is off
	 * @param resetClickGui puts the ClickGUI's panels back in their start places ({@code /dk clickgui reset})
	 * @param wanted      the items marked in chests ({@code /dk want}, {@link WantedReplies})
	 */
	public record Actions(Runnable openSettings, Runnable openHudEditor, Runnable showWelcome,
			Supplier<DungeonState> state, IntSupplier eventErrors, Supplier<List<String>> unreadable,
			String version, CaptureRecorder capture, Supplier<Optional<Path>> captureRoom, DeathLog deaths,
			BestsReset bests, WordingCheck wording, Supplier<Optional<FinishedRun>> last, RunLog runs,
			Supplier<ThemeRegistry> reloadThemes, DkReplies.PackWriter writeThemePack,
			Consumer<Optional<TerminalKind>> practice, Runnable openClickGui, Runnable openClassic,
			Runnable resetClickGui, WantedItems wanted) {}

	private interface Completer {
		void complete(SuggestionsBuilder builder);
	}

	private final DkReplies replies;
	private final Actions actions;
	private final BiConsumer<S, Reply> out;

	public DkTree(DkReplies replies, Actions actions, BiConsumer<S, Reply> out) {
		this.replies = replies;
		this.actions = actions;
		this.out = out;
	}

	public LiteralArgumentBuilder<S> build(String root) {
		return extraWords(literal(root).executes(ctx -> open(actions.openSettings()))
				.then(plain("list", replies::list))
				.then(plain("help", replies::help))
				.then(plain("deaths", () -> replies.deaths(actions.deaths())))
				.then(plain("last", () -> replies.last(actions.last().get())))
				.then(withWords("runs", words -> replies.runs(actions.runs(), words, runsFloor(), ZoneId.systemDefault()),
						b -> replies.completeRuns(actions.runs(), b.getRemaining()).forEach(b::suggest)))
				.then(extraWords(literal("bests")
						.executes(ctx -> send(ctx.getSource(), replies.bests(actions.bests().bests())))
						.then(withWords("reset", words -> replies.resetBests(actions.bests(), words),
								b -> replies.completeBests(actions.bests().bests(), b.getRemaining()).forEach(b::suggest)))
						.then(extraWords(literal("undo").executes(ctx -> send(ctx.getSource(),
								replies.undoBests(actions.bests()))), "bests undo ")),
						"bests "))
				.then(withWords("toggle", replies::toggle,
						b -> replies.completeToggle(b.getRemaining()).forEach(b::suggest)))
				.then(withWords("reset", replies::reset, b -> replies.completeReset(b.getRemaining()).forEach(b::suggest)))
				.then(withSetting())
				.then(extraWords(literal("theme").executes(ctx -> send(ctx.getSource(), replies.theme()))
						.then(extraWords(literal("defaults").executes(ctx -> send(ctx.getSource(), replies.themeDefaults())),
								"theme defaults "))
						.then(withWords("export", words -> replies.themeExport(words, actions.writeThemePack(),
								actions.reloadThemes()), b -> {}))
						.then(extraWords(literal("reload").executes(ctx -> send(ctx.getSource(),
								replies.themeReload(actions.reloadThemes().get()))), "theme reload ")),
						"theme "))
				.then(withWords("want", words -> WantedReplies.reply(actions.wanted(), words),
						b -> WantedReplies.complete(actions.wanted(), b.getRemaining()).forEach(b::suggest)))
				.then(extraWords(literal("gui").executes(ctx -> open(actions.openHudEditor())), "gui "))
				.then(extraWords(literal("clickgui").executes(ctx -> open(actions.openClickGui()))
						.then(extraWords(literal("reset").executes(ctx -> {
							actions.resetClickGui().run();
							return send(ctx.getSource(), replies.clickGuiReset());
						}), "clickgui reset ")), "clickgui "))
				.then(extraWords(literal("classic").executes(ctx -> open(actions.openClassic())), "classic "))
				.then(literal("practice").executes(ctx -> open(() -> actions.practice().accept(Optional.empty())))
						.then(words(List.of(), words -> replies.practice(words, actions.practice()))
								.suggests((ctx, builder) -> {
									replies.completePractice(builder.getRemaining()).forEach(builder::suggest);
									return builder.buildFuture();
								})))
				.then(plain("welcome", () -> {
					actions.showWelcome().run();
					return replies.welcome();
				}))
				.then(extraWords(literal("capture")
						.executes(ctx -> send(ctx.getSource(), replies.capture(actions.capture())))
						.then(extraWords(literal("stop").executes(ctx -> send(ctx.getSource(),
								replies.captureStop(actions.capture()))), "capture stop "))
						.then(extraWords(literal("here").executes(ctx -> send(ctx.getSource(),
								CaptureNotice.room(actions.captureRoom().get()))), "capture here ")),
						"capture "))
				.then(extraWords(literal("debug").executes(ctx -> send(ctx.getSource(), replies.debug()))
						.then(extraWords(literal("state").executes(ctx -> send(ctx.getSource(),
								replies.debugState(actions.version(), actions.state().get(), actions.eventErrors().getAsInt(),
								actions.unreadable().get()))), "debug state "))
						.then(extraWords(literal("features").executes(ctx -> send(ctx.getSource(),
								replies.debugFeatures(actions.wording()))), "debug features ")),
						"debug ")), "");
	}

	/** The floor {@code /dk runs} means without one: the dungeon you are in, else that of the run that ended last. */
	private Optional<Floor> runsFloor() {
		DungeonState s = actions.state().get();
		if (s != null && s.inDungeon() && s.floor().isPresent()) return s.floor();
		return actions.last().get().flatMap(FinishedRun::floor);
	}

	private LiteralArgumentBuilder<S> literal(String name) {
		return LiteralArgumentBuilder.literal(name);
	}

	/** A subcommand that takes nothing. */
	private LiteralArgumentBuilder<S> plain(String name, Supplier<Reply> reply) {
		return extraWords(literal(name).executes(ctx -> send(ctx.getSource(), reply.get())), name + " ");
	}

	/** Answers words that fit nothing under {@code node}; so it comes last, when all its subcommands are there. */
	private LiteralArgumentBuilder<S> extraWords(LiteralArgumentBuilder<S> node, String path) {
		return node.then(words(node.getArguments(), rest -> replies.unknown(path + rest)));
	}

	private LiteralArgumentBuilder<S> withWords(String name, Function<String, Reply> reply, Completer completer) {
		return literal(name).executes(ctx -> send(ctx.getSource(), reply.apply("")))
				.then(words(List.of(), reply).suggests((ctx, builder) -> {
					completer.complete(builder);
					return builder.buildFuture();
				}));
	}

	/** {@code set} completes word by word, so its suggestions start at the last word. */
	private LiteralArgumentBuilder<S> withSetting() {
		return literal("set").executes(ctx -> send(ctx.getSource(), replies.set("")))
				.then(words(List.of(), replies::set).suggests((ctx, builder) -> {
					SetCommand.Completion c = replies.completeSet(builder.getRemaining());
					SuggestionsBuilder at = builder.createOffset(builder.getStart() + c.start());
					c.words().forEach(at::suggest);
					return at.buildFuture();
				}));
	}

	private RequiredArgumentBuilder<S, String> words(Collection<CommandNode<S>> siblings, Function<String, Reply> reply) {
		return RequiredArgumentBuilder.<S, String>argument(WORDS, FreeWords.beside(siblings))
				.executes(ctx -> send(ctx.getSource(), reply.apply(ctx.getArgument(WORDS, String.class))));
	}

	private int open(Runnable screen) {
		screen.run();
		return 1;
	}

	/** Sends {@code reply}; {@code null} means the command answered by opening a screen and has nothing to say. */
	private int send(S source, Reply reply) {
		if (reply == null) return 1;
		out.accept(source, reply);
		return reply.kind() == Reply.Kind.ERROR ? 0 : 1;
	}
}
