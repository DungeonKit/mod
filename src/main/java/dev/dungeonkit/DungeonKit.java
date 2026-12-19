package dev.dungeonkit;

import dev.dungeonkit.core.dungeon.DungeonTracker;
import dev.dungeonkit.core.event.ActionBarEvent;
import dev.dungeonkit.core.event.ChatLineEvent;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.SubtitleEvent;
import dev.dungeonkit.core.event.ScoreboardEvent;
import dev.dungeonkit.core.event.TickEvent;
import dev.dungeonkit.core.event.TrackerBinding;
import dev.dungeonkit.core.event.WorldChangeEvent;
import dev.dungeonkit.core.capture.CaptureRecorder;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.deaths.DeathLog;
import dev.dungeonkit.core.run.LastRun;
import dev.dungeonkit.core.run.RunLog;
import dev.dungeonkit.core.wanted.WantedItems;
import dev.dungeonkit.core.wording.WordingCheck;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.feature.alerts.RunAlertsFeature;
import dev.dungeonkit.feature.beforeboss.BeforeBossFeature;
import dev.dungeonkit.feature.crystals.MaxorCrystalsFeature;
import dev.dungeonkit.feature.clickgui.ClickGuiSettings;
import dev.dungeonkit.feature.screens.ScreensSettings;
import dev.dungeonkit.mc.screens.ScreenSkin;
import dev.dungeonkit.feature.debuglog.DebugLogging;
import dev.dungeonkit.core.event.DungeonStateChanged;
import dev.dungeonkit.feature.kit.KitCheckFeature;
import dev.dungeonkit.feature.lineup.PartyLineupFeature;
import dev.dungeonkit.feature.puzzles.PuzzleFailsFeature;
import dev.dungeonkit.feature.puzzles.PuzzleStatusFeature;
import dev.dungeonkit.feature.roomsecrets.RoomSecretsFeature;
import dev.dungeonkit.feature.runoverview.RunOverview;
import dev.dungeonkit.feature.score.ScoreHud;
import dev.dungeonkit.feature.sections.TerminalProgressFeature;
import dev.dungeonkit.feature.lowhealth.LowHealthFeature;
import dev.dungeonkit.feature.briefing.LobbyBriefingFeature;
import dev.dungeonkit.feature.secondlife.SecondLifeFeature;
import dev.dungeonkit.core.splits.BestsReset;
import dev.dungeonkit.feature.splits.RunSplits;
import dev.dungeonkit.feature.teammates.TeammateHud;
import dev.dungeonkit.feature.blaze.HigherOrLowerFeature;
import dev.dungeonkit.feature.classtags.ClassTagsFeature;
import dev.dungeonkit.feature.leap.LeapClassesFeature;
import dev.dungeonkit.feature.wanted.WantedItemsFeature;
import dev.dungeonkit.feature.creeper.CreeperBeamFeature;
import dev.dungeonkit.feature.starred.StarredMobsFeature;
import dev.dungeonkit.feature.livid.RealLividFeature;
import dev.dungeonkit.feature.dragons.DragonBoardFeature;
import dev.dungeonkit.feature.openterminals.OpenTerminalsFeature;
import dev.dungeonkit.feature.arrows.ArrowAlignFeature;
import dev.dungeonkit.feature.blood.BloodMobsFeature;
import dev.dungeonkit.feature.ultimate.UltimateMomentFeature;
import dev.dungeonkit.mc.ArrowAlignScanner;
import dev.dungeonkit.mc.OpenTerminalScanner;
import dev.dungeonkit.mc.GateScanner;
import dev.dungeonkit.mc.LividScanner;
import dev.dungeonkit.mc.DragonStatueScanner;
import dev.dungeonkit.feature.target.TargetCardFeature;
import dev.dungeonkit.feature.terminal.TerminalHelperFeature;
import dev.dungeonkit.feature.tictactoe.TicTacToeFeature;
import dev.dungeonkit.feature.weirdos.ThreeWeirdosFeature;
import dev.dungeonkit.mc.AlertSoundPlayer;
import dev.dungeonkit.mc.ConfigFile;
import dev.dungeonkit.mc.ConfigScreen;
import dev.dungeonkit.mc.HealthReader;
import dev.dungeonkit.mc.DkCommand;
import dev.dungeonkit.mc.HudEditorScreen;
import dev.dungeonkit.mc.HudRenderer;
import dev.dungeonkit.mc.KitScanner;
import dev.dungeonkit.mc.HotbarMap;
import dev.dungeonkit.core.map.RoomsLeft;
import dev.dungeonkit.mc.MinecraftBridge;
import dev.dungeonkit.mc.MixinReport;
import dev.dungeonkit.mc.RoomCapture;
import dev.dungeonkit.mc.RunCapture;
import dev.dungeonkit.mc.ScreenOpener;
import dev.dungeonkit.mc.RunLogFile;
import dev.dungeonkit.mc.SplitBestsFile;
import dev.dungeonkit.mc.BlazeScanner;
import dev.dungeonkit.mc.CreeperBeamScanner;
import dev.dungeonkit.mc.StarredMobScanner;
import dev.dungeonkit.mc.TargetScanner;
import dev.dungeonkit.mc.TeammateScanner;
import dev.dungeonkit.mc.TerminalBoardScreen;
import dev.dungeonkit.mc.TerminalPracticeScreen;
import dev.dungeonkit.mc.ClickGuiScreen;
import dev.dungeonkit.mc.ClickGuiPlacesFile;
import dev.dungeonkit.mc.SettingsKey;
import dev.dungeonkit.mc.LeapOverlay;
import dev.dungeonkit.mc.WantedFile;
import dev.dungeonkit.mc.WantedOverlay;
import dev.dungeonkit.mc.TerminalOverlay;
import dev.dungeonkit.mc.ThemePackFolder;
import dev.dungeonkit.mc.TicTacToeScanner;
import dev.dungeonkit.mc.WeirdoChestScanner;
import dev.dungeonkit.mc.LockOnRenderer;
import dev.dungeonkit.mc.WorldHighlightRenderer;
import dev.dungeonkit.mc.WorldLabelRenderer;
import dev.dungeonkit.ui.Alerts;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Onboarding;
import dev.dungeonkit.ui.Toasts;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.command.DkTree;
import dev.dungeonkit.ui.config.AlertPreview;
import dev.dungeonkit.ui.config.SlotSample;
import dev.dungeonkit.ui.config.ToastSample;
import dev.dungeonkit.ui.draw.UiDraw;
import dev.dungeonkit.ui.hud.HudRegistry;
import dev.dungeonkit.ui.hud.StepAside;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DungeonKit implements ClientModInitializer {
	public static final String MOD_ID = "dungeonkit";
	public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);

	/** The mod-wide event bus. Client thread only. */
	public static final EventBus BUS = new EventBus(
			(event, ex) -> LOG.error("Subscriber failed on {}; further failures of this subscriber are counted, not logged",
					event.getClass().getSimpleName(), ex));

	/** Settings and feature registry. Client thread only. */
	public static final Config CONFIG = new Config();

	/** Reduce motion / colourblind, read live from {@link #CONFIG}; every UI component takes this. */
	public static final UiPrefs UI = UiPrefs.of(CONFIG);

	/** The same for what isn't a panel but on the HUD: a theme without motion stops it there. */
	private static final UiPrefs HUD_UI = UiPrefs.hud(UI);

	/** Every HUD element (the live renderer and the HUD editor both read it). Client thread only. */
	public static final HudRegistry HUD = new HudRegistry();

	/** Top-right toast stack, drawn by the HUD renderer. Client thread only. */
	public static final Toasts TOASTS = new Toasts(HUD_UI);
	/** Panels make way for the player list and the debug screen (read by the game test). */
	public static final StepAside STEP_ASIDE = new StepAside(HUD_UI);

	/** The centred title alert (one at a time), drawn by the HUD renderer. Client thread only. */
	public static final Alerts ALERTS = new Alerts(UI); // the player's own: Alerts asks the Look itself

	/** First-launch toast, shown once (docs/DESIGN.md "Screens"). */
	public static final Onboarding ONBOARDING = new Onboarding(CONFIG, TOASTS);

	private static TrackerBinding tracker;
	private static final WordingCheck WORDING = new WordingCheck();
	private static LastRun lastRun;
	private static RunLog runLog;
	private static ArrowAlignFeature arrowAlign;
	private static BloodMobsFeature bloodMobs;
	private static UltimateMomentFeature ultimate;
	private static PuzzleFailsFeature puzzleFails;
	private static OpenTerminalsFeature openTerminals;
	private static CaptureRecorder capture;

	/** Current dungeon tracker; available after client init. */
	public static TrackerBinding tracker() {
		return tracker;
	}

	/** The run that ended last; available after client init. */
	public static LastRun lastRun() {
		return lastRun;
	}

	/** The saved runs of each floor ({@code /dk runs}). */
	public static RunLog runLog() {
		return runLog;
	}

	/** The arrow device's labels (no panel, so not in {@link #HUD}); available after client init. */
	public static ArrowAlignFeature arrowAlign() {
		return arrowAlign;
	}

	/** The blood wait (its row is on Run overview, so it is not in {@link #HUD}); available after client init. */
	public static BloodMobsFeature bloodMobs() {
		return bloodMobs;
	}

	/** The ultimate moments (an alert only, so not in {@link #HUD}); available after client init. */
	public static UltimateMomentFeature ultimate() {
		return ultimate;
	}

	/** Failed puzzles and their reset (toasts only, so not in {@link #HUD}); available after client init. */
	public static PuzzleFailsFeature puzzleFails() {
		return puzzleFails;
	}

	/** The open terminals' labels (no panel, so not in {@link #HUD}); available after client init. */
	public static OpenTerminalsFeature openTerminals() {
		return openTerminals;
	}

	/** {@code /dk capture}'s recorder (a toast only, so not in {@link #HUD}); available after client init. */
	public static CaptureRecorder capture() {
		return capture;
	}

	/** Which game text came in this run, or the last one. */
	public static WordingCheck wording() {
		return WORDING;
	}

	@Override
	public void onInitializeClient() {
		// The look asks the registry each frame; the packs are read once the settings their defaults name are registered.
		Look.follow(CONFIG);
		// Features register their settings first, then the file is applied on top (order doesn't matter to Config).
		tracker = new TrackerBinding(new DungeonTracker(), BUS);
		ClickGuiSettings clickGui = new ClickGuiSettings(CONFIG);
		ScreenSkin.install(new ScreensSettings(CONFIG), UI);
		DebugLogging debugLogging = new DebugLogging(CONFIG);
		// There is no font yet while mods start, so no feature may measure a text in its constructor (StartWithoutFontTest).
		RoomsLeft roomsLeft = new RoomsLeft();
		new HotbarMap(roomsLeft, tracker::state).register(BUS);
		// Its "Blood" row comes from Blood mobs ready, made just after, so that the settings list them in this order.
		HUD.register(new RunOverview(CONFIG, tracker::state, UiDraw::width, UI,
				Util::getMillis, roomsLeft::current, () -> bloodMobs.bloodLeft()));
		AlertSoundPlayer sounds = new AlertSoundPlayer();
		bloodMobs = new BloodMobsFeature(CONFIG, ALERTS, sounds, Util::getMillis);
		BUS.subscribe(DungeonStateChanged.class, e -> bloodMobs.onState(e.current()));
		BUS.subscribe(TickEvent.class, e -> bloodMobs.onTick(e.tick()));
		SplitBestsFile bestsFile = SplitBestsFile.load();
		RunSplits splits = new RunSplits(CONFIG, bestsFile.bests(), bestsFile::save, TOASTS, Util::getMillis,
				UiDraw::width, UI);
		HUD.register(splits);
		if (bestsFile.unreadable()) splits.onBestsUnreadable();
		BUS.subscribe(DungeonStateChanged.class, e -> splits.onState(e.current()));
		// After Splits: it reads the table Splits has just built for the score screen.
		RunLogFile runLogFile = RunLogFile.load();
		runLog = runLogFile.log();
		LobbyBriefingFeature briefing = new LobbyBriefingFeature(CONFIG, bestsFile.bests(), TOASTS, Util::getMillis);
		lastRun = new LastRun(splits::finishedTable, (run, again) -> {
			runLogFile.ended(run, again);
			briefing.ended(run);
		});
		BUS.subscribe(DungeonStateChanged.class, e -> lastRun.onState(e.current()));
		BUS.subscribe(DungeonStateChanged.class, e -> briefing.onState(e.current()));
		ALERTS.subscribe(BUS);
		Supplier<String> localPlayer = () -> Minecraft.getInstance().getUser().getName();
		RunAlertsFeature runAlerts = new RunAlertsFeature(CONFIG, tracker::state, ALERTS, sounds, Util::getMillis, UI,
				localPlayer);
		BUS.subscribe(DungeonStateChanged.class, e -> runAlerts.onState(e.current()));
		BUS.subscribe(ChatEvent.class, runAlerts::onChat);
		// After Run alerts: it adds its list to their "Blood cleared".
		BeforeBossFeature beforeBoss = new BeforeBossFeature(CONFIG, tracker::state, TOASTS, ALERTS, runAlerts::clearedSample,
				Util::getMillis);
		BUS.subscribe(DungeonStateChanged.class, e -> beforeBoss.onState(e.current()));
		BUS.subscribe(ChatEvent.class, beforeBoss::onChat);
		ScoreHud score = new ScoreHud(CONFIG, tracker::state, bestsFile.bests(), ALERTS, sounds,
				Util::getMillis, UiDraw::width, UI);
		HUD.register(score);
		BUS.subscribe(DungeonStateChanged.class, e -> score.onState(e.current()));
		// Follows every run, whether or not anything shows it: /dk deaths always has an answer.
		DeathLog deaths = new DeathLog(localPlayer);
		BUS.subscribe(DungeonStateChanged.class, e -> deaths.onState(e.current()));
		BUS.subscribe(ChatEvent.class, deaths::onChat);
		WORDING.subscribe(BUS);
		TeammateHud teammates = new TeammateHud(CONFIG, tracker::state,
				UiDraw::width, UI, Util::getMillis, deaths, localPlayer, TOASTS);
		HUD.register(teammates);
		BUS.subscribe(DungeonStateChanged.class, e -> teammates.onState(e.current()));
		HUD.register(new PuzzleStatusFeature(CONFIG, tracker::state,
				UiDraw::width, UI, Util::getMillis));
		puzzleFails = new PuzzleFailsFeature(CONFIG, TOASTS, Util::getMillis, UiDraw::width);
		BUS.subscribe(DungeonStateChanged.class, e -> puzzleFails.onState(e.current()));
		BUS.subscribe(ChatLineEvent.class, e -> puzzleFails.onLine(e.plain()));
		ThreeWeirdosFeature weirdos = new ThreeWeirdosFeature(CONFIG, tracker::state, ALERTS, sounds, Util::getMillis,
				UiDraw::width, UI);
		HUD.register(weirdos);
		BUS.subscribe(DungeonStateChanged.class, e -> weirdos.onState(e.current()));
		// Subscribed after the tracker binding, so the tracker has seen the line first.
		BUS.subscribe(ChatLineEvent.class, e -> weirdos.onChatLine(e.plain()));
		TicTacToeFeature ticTacToe = new TicTacToeFeature(CONFIG, tracker::state,
				UiDraw::width, UI);
		HUD.register(ticTacToe);
		BUS.subscribe(DungeonStateChanged.class, e -> ticTacToe.onState(e.current()));
		HigherOrLowerFeature blazes = new HigherOrLowerFeature(CONFIG, tracker::state,
				UiDraw::width, UI);
		HUD.register(blazes);
		BUS.subscribe(DungeonStateChanged.class, e -> blazes.onState(e.current()));
		CreeperBeamFeature creeperBeams = new CreeperBeamFeature(CONFIG, tracker::state,
				UiDraw::width, UI, Util::getMillis);
		HUD.register(creeperBeams);
		BUS.subscribe(DungeonStateChanged.class, e -> creeperBeams.onState(e.current()));
		StarredMobsFeature starredMobs = new StarredMobsFeature(CONFIG, tracker::state,
				UiDraw::width, UI, Util::getMillis);
		HUD.register(starredMobs);
		BUS.subscribe(DungeonStateChanged.class, e -> starredMobs.onState(e.current()));
		RealLividFeature livid = new RealLividFeature(CONFIG, UiDraw::width, UI, Util::getMillis);
		HUD.register(livid);
		BUS.subscribe(DungeonStateChanged.class, e -> livid.onState(e.current()));
		new LividScanner(livid).register(BUS);
		arrowAlign = new ArrowAlignFeature(CONFIG);
		BUS.subscribe(DungeonStateChanged.class, e -> arrowAlign.onState(e.current()));
		new ArrowAlignScanner(arrowAlign).register(BUS);
		openTerminals = new OpenTerminalsFeature(CONFIG);
		BUS.subscribe(DungeonStateChanged.class, e -> openTerminals.onState(e.current()));
		new OpenTerminalScanner(openTerminals).register(BUS);
		MaxorCrystalsFeature crystals = new MaxorCrystalsFeature(CONFIG, localPlayer,
				ALERTS, sounds, Util::getMillis, UiDraw::width, UI);
		HUD.register(crystals);
		BUS.subscribe(DungeonStateChanged.class, e -> crystals.onState(e.current()));
		BUS.subscribe(ChatEvent.class, crystals::onChat);
		BUS.subscribe(TickEvent.class, e -> crystals.onTick());
		ultimate = new UltimateMomentFeature(CONFIG, ALERTS, sounds, Util::getMillis);
		BUS.subscribe(DungeonStateChanged.class, e -> ultimate.onState(e.current()));
		// Maxor's enraged line comes as chat and as a subtitle; the feature takes it once.
		BUS.subscribe(ChatLineEvent.class, e -> ultimate.onLine(e.plain()));
		BUS.subscribe(SubtitleEvent.class, e -> ultimate.onLine(e.plain()));
		TerminalProgressFeature sections = new TerminalProgressFeature(CONFIG, Util::getMillis, UiDraw::width, UI);
		HUD.register(sections);
		BUS.subscribe(DungeonStateChanged.class, e -> sections.onState(e.current()));
		BUS.subscribe(ChatEvent.class, sections::onChat);
		new GateScanner(sections).register(BUS);
		DragonBoardFeature dragonBoard = new DragonBoardFeature(CONFIG, UiDraw::width, UI, Util::getMillis);
		HUD.register(dragonBoard);
		BUS.subscribe(DungeonStateChanged.class, e -> dragonBoard.onState(e.current()));
		BUS.subscribe(ScoreboardEvent.class, e -> dragonBoard.onSidebar(e.lines()));
		new DragonStatueScanner(dragonBoard).register(BUS);
		SecondLifeFeature secondLife = new SecondLifeFeature(CONFIG, ALERTS, sounds, TOASTS, Util::getMillis,
				UiDraw::width, UI);
		HUD.register(secondLife);
		BUS.subscribe(DungeonStateChanged.class, e -> secondLife.onState(e.current()));
		BUS.subscribe(ChatEvent.class, secondLife::onChat);
		BUS.subscribe(TickEvent.class, e -> secondLife.onTick());
		LowHealthFeature lowHealth = new LowHealthFeature(CONFIG, ALERTS, sounds, Util::getMillis, localPlayer);
		BUS.subscribe(DungeonStateChanged.class, e -> lowHealth.onState(e.current()));
		// Last in the column: it comes and goes with every room, and would move the panels after it.
		RoomSecretsFeature roomSecrets = new RoomSecretsFeature(CONFIG, tracker::state, Util::getMillis,
				UiDraw::width);
		HUD.register(roomSecrets);
		BUS.subscribe(DungeonStateChanged.class, e -> roomSecrets.onState(e.current()));
		BUS.subscribe(ActionBarEvent.class, e -> roomSecrets.onActionBar(e.plain()));
		BUS.subscribe(WorldChangeEvent.class, e -> roomSecrets.onWorldChange());
		// Only outside a dungeon, where none of the others is up.
		PartyLineupFeature lineup = new PartyLineupFeature(CONFIG, tracker::state, localPlayer, Util::getMillis,
				UiDraw::width, UI);
		HUD.register(lineup);
		BUS.subscribe(DungeonStateChanged.class, e -> lineup.onState(e.current()));
		BUS.subscribe(ChatLineEvent.class, e -> lineup.onChatLine(e.plain()));
		// Only in the dungeon's lobby, beside the run info panels.
		KitCheckFeature kit = new KitCheckFeature(CONFIG, TOASTS, Util::getMillis, UiDraw::width, UI);
		HUD.register(kit);
		BUS.subscribe(DungeonStateChanged.class, e -> kit.onState(e.current()));
		BUS.subscribe(ChatEvent.class, kit::onChat);
		// Floats beside the crosshair, drawn after the others (HudElement.floats); last, so the column's order stays.
		TargetCardFeature targetCard = new TargetCardFeature(CONFIG, Util::getMillis, UiDraw::width, HUD_UI);
		HUD.register(targetCard);
		BUS.subscribe(DungeonStateChanged.class, e -> targetCard.onState(e.current()));
		ClassTagsFeature classTags = new ClassTagsFeature(CONFIG, localPlayer);
		BUS.subscribe(DungeonStateChanged.class, e -> classTags.onState(e.current()));
		LeapClassesFeature leapClasses = new LeapClassesFeature(CONFIG);
		BUS.subscribe(DungeonStateChanged.class, e -> leapClasses.onState(e.current()));
		WantedItems wanted = WantedFile.load();
		WantedItemsFeature wantedItems = new WantedItemsFeature(CONFIG, wanted, sounds);
		TerminalHelperFeature terminals = new TerminalHelperFeature(CONFIG);
		capture = RunCapture.create(tracker::state, TOASTS);
		capture.subscribe(BUS);
		ConfigFile.bind(CONFIG);
		// Before anything draws; the config keeps a missing pack's id either way (docs/DESIGN.md "Theme packs").
		ThemePackFolder.load(CONFIG);
		Map<String, AlertPreview> alertSamples = Map.of(
				RunAlertsFeature.SPEC.id(), option -> beforeBoss.withList(runAlerts.alertSample(option)),
				BeforeBossFeature.SPEC.id(), option -> beforeBoss.alertSample(),
				ScoreHud.SPEC.id(), score::alertSample, ThreeWeirdosFeature.SPEC.id(), option -> weirdos.alertSample(),
				MaxorCrystalsFeature.SPEC.id(), crystals::alertSample, SecondLifeFeature.SPEC.id(), secondLife::alertSample,
				LowHealthFeature.SPEC.id(), option -> lowHealth.alertSample(),
				BloodMobsFeature.SPEC.id(), option -> bloodMobs.alertSample(),
				UltimateMomentFeature.SPEC.id(), ultimate::alertSample);
		Map<String, Supplier<ToastSample>> toastSamples = Map.of(BeforeBossFeature.SPEC.id(), beforeBoss::toastSample,
				SecondLifeFeature.SPEC.id(), secondLife::toastSample, KitCheckFeature.SPEC.id(), kit::toastSample,
				LobbyBriefingFeature.SPEC.id(), briefing::toastSample, PuzzleFailsFeature.SPEC.id(), puzzleFails::toastSample);
		Map<String, Supplier<List<SlotSample>>> slotSamples = Map.of(TerminalHelperFeature.SPEC.id(), terminals::slotSamples);

		new MinecraftBridge(BUS, tracker, debugLogging::enabled).register();
		new WeirdoChestScanner(weirdos).register();
		new TicTacToeScanner(ticTacToe).register();
		new BlazeScanner(blazes).register();
		new CreeperBeamScanner(creeperBeams).register();
		new StarredMobScanner(starredMobs).register();
		new TargetScanner(targetCard, tracker::state).register();
		new TeammateScanner(classTags).register();
		new KitScanner(kit).register(BUS);
		new HealthReader(lowHealth).register(BUS);
		new TerminalOverlay(terminals).register();
		new LeapOverlay(leapClasses).register();
		new WantedOverlay(wantedItems).register();
		TerminalBoardScreen.install(terminals);
		new WorldHighlightRenderer().add(weirdos::highlights).add(ticTacToe::highlights).add(blazes::highlights)
				.add(creeperBeams::highlights).add(starredMobs::highlights, () -> starredMobs.style().outlineWidth())
				.add(livid::highlights, () -> livid.style().outlineWidth()).add(sections::highlights)
				.addLines(creeperBeams::lines).register();
		new LockOnRenderer(() -> !HUD_UI.reduceMotion()).add(starredMobs::bracketed).add(livid::bracketed).register();
		// A blaze's smoke rises through the label over it every tick: those are drawn on top, as the game's own tags.
		new WorldLabelRenderer().addOnTop(blazes::labels).add(creeperBeams::labels).add(classTags::labels)
				.add(arrowAlign::labels).add(openTerminals::labels).register();
		new HudRenderer(HUD, CONFIG, TOASTS, ALERTS, ONBOARDING, tracker::state, HUD_UI, STEP_ASIDE).register(BUS);
		ScreenOpener.register();
		// Screens open on the next tick, after the chat screen has closed.
		Runnable openClassic = () -> ScreenOpener.openNextTick(() -> new ConfigScreen(CONFIG, HUD, UI, alertSamples,
				toastSamples, slotSamples, sounds));
		Runnable openHudEditor = () -> ScreenOpener.openNextTick(() -> new HudEditorScreen(HUD, CONFIG, UI));
		Runnable openClickGui = () -> ScreenOpener.openNextTick(() -> new ClickGuiScreen(CONFIG, UI, clickGui,
				openClassic, openHudEditor));
		// Plain /dk and the key: the ClickGUI, or the classic screen while "ClickGUI" is off (docs/DESIGN.md "ClickGUI").
		Runnable openSettings = () -> (clickGui.enabled() ? openClickGui : openClassic).run();
		SettingsKey.register(openSettings);
		ScreenSkin.actions(openSettings, openHudEditor);
		DkCommand.register(CONFIG, new DkTree.Actions(
				openSettings,
				openHudEditor,
				() -> ONBOARDING.show(Util.getMillis()), tracker::state, BUS::failureCount, MixinReport::missing, versions(), capture,
				() -> RoomCapture.here(tracker.state()), deaths,
				new BestsReset(bestsFile.bests(), splits::onBestsReset), WORDING, lastRun::run,
				runLog, () -> ThemePackFolder.load(CONFIG), ThemePackFolder::write,
				kind -> ScreenOpener.openNextTick(() -> new TerminalPracticeScreen(terminals, kind)),
				openClickGui, openClassic, ClickGuiPlacesFile::reset, wanted));
		LOG.info("DungeonKit loaded");
	}

	/** "0.1.0, Minecraft 26.3", for bug reports. */
	private static String versions() {
		String mod = FabricLoader.getInstance().getModContainer(MOD_ID)
				.map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?");
		return mod + ", Minecraft " + SharedConstants.getCurrentVersion().name();
	}
}
