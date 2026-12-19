package dev.dungeonkit.feature.secondlife;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.Samples;
import dev.dungeonkit.core.alerts.Severity;
import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.DungeonTracker;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.event.ChatLineEvent;
import dev.dungeonkit.core.event.DungeonStateChanged;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.TrackerBinding;
import dev.dungeonkit.core.event.WorldChangeEvent;
import dev.dungeonkit.core.model.SecondLife;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.splits.SplitStates;
import dev.dungeonkit.ui.Alerts;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.Toasts;
import dev.dungeonkit.ui.UiPrefs;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class SecondLifeFeatureTest {
	private static final long T = 50_000;

	private final Config config = new Config();
	private final AtomicBoolean colourblind = new AtomicBoolean();
	private final UiPrefs prefs = new UiPrefs() {
		@Override
		public boolean reduceMotion() {
			return false;
		}

		@Override
		public boolean colourblind() {
			return colourblind.get();
		}
	};
	private final Alerts alerts = new Alerts(prefs);
	private final Toasts toasts = new Toasts(prefs);
	private final List<Severity> played = new ArrayList<>();
	private final AtomicLong clock = new AtomicLong(T);
	private final AtomicInteger measures = new AtomicInteger();
	private final SecondLifeFeature feature = new SecondLifeFeature(config, alerts, (s, v) -> played.add(s), toasts,
			clock::get, s -> {
				measures.incrementAndGet();
				return s.length() * 6;
			}, prefs);

	private FeatureSettings settings() {
		return config.feature("second_life").orElseThrow();
	}

	private void in(RunPhase phase) {
		feature.onState(SplitStates.at(SplitStates.F7, phase, 100, true, true));
	}

	private void save(SecondLife by) {
		feature.onChat(new ChatEvent.LifeSaved(by));
	}

	private void at(long now) {
		clock.set(now);
		feature.onTick();
	}

	private List<String> toastTitles() {
		toasts.update(clock.get());
		return toasts.visible().stream().map(Toasts.Toast::title).toList();
	}

	private static String rows(Panel p) {
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < p.rowCount(); i++) {
			if (i > 0) b.append(", ");
			b.append(p.rowAt(i).label()).append(' ').append(p.rowAt(i).shownValue());
		}
		return b.toString();
	}

	@Test
	void specIsARunInfoFeatureThatIsOn() {
		assertEquals(Category.RUN_INFO, SecondLifeFeature.SPEC.category());
		assertTrue(feature.enabled());
		assertEquals(List.of("while_clearing", "used_alert", "ready_toast", "boss_waits", "livid_alert", "sound", "volume"),
				SecondLifeFeature.SPEC.options().stream().map(o -> o.key()).toList());
	}

	@Test
	void theRowSaysSafeFirstAndThenCountsDown() {
		in(RunPhase.BOSS);
		assertNull(feature.live(), "nothing on cooldown");
		save(SecondLife.BONZO_MASK);
		Panel p = feature.live();
		assertEquals("Cooldowns", p.title());
		assertEquals(Sigil.MASK, p.sigil());
		assertEquals("Bonzo Safe 3s", rows(p));
		assertEquals(Theme.SUCCESS, p.rowAt(0).shownColour());
		at(T + 2_999);
		assertEquals("Bonzo Safe 1s", rows(feature.live()));
		at(T + 3_000);
		p = feature.live();
		assertEquals("Bonzo 2:57", rows(p));
		assertEquals(Theme.TEXT_PRIMARY, p.rowAt(0).shownColour());
		at(T + 179_999);
		assertEquals("Bonzo 0:01", rows(feature.live()));
		at(T + 180_000);
		assertNull(feature.live(), "ready again");
	}

	@Test
	void aSecondRowGrowsThePanelAndAPanelThatWasGoneIsThereAtOnce() {
		in(RunPhase.BOSS);
		save(SecondLife.SPIRIT_MASK);
		int one = feature.live().height();
		clock.addAndGet(100);
		save(SecondLife.BONZO_MASK);
		assertEquals(one, feature.live().height());
		clock.addAndGet(Theme.MOTION_MOVE_MS);
		assertEquals(one + Theme.LINE_HEIGHT + Theme.ROW_GAP, feature.live().height());
		at(T + 300_000);
		assertNull(feature.live(), "both ready");
		save(SecondLife.BONZO_MASK);
		assertEquals(one, feature.live().height(), "nothing to shrink from");
	}

	@Test
	void rowsKeepTheirOrderWhateverIsReadyFirst() {
		in(RunPhase.BOSS);
		save(SecondLife.PHOENIX_PET);
		at(T + 10_000);
		save(SecondLife.BONZO_MASK);
		save(SecondLife.SPIRIT_MASK);
		at(T + 20_000);
		assertEquals("Bonzo 2:50, Spirit 0:20, Phoenix 0:40", rows(feature.live()));
		at(T + 40_000);
		assertEquals("Bonzo 2:30, Phoenix 0:20", rows(feature.live()));
	}

	/** Another row, a longer name and the change from "Safe" to a time all happen while somebody looks at the panel. */
	@Test
	void theWidthNeverChanges() {
		for (boolean cb : new boolean[] {false, true}) {
			colourblind.set(cb);
			clock.set(T);
			in(RunPhase.LOBBY);
			assertNull(feature.live());
			in(RunPhase.BOSS);
			save(SecondLife.SPIRIT_MASK);
			at(T + 10_000);
			int width = feature.live().width();
			save(SecondLife.PHOENIX_PET);
			assertEquals(width, feature.live().width());
			save(SecondLife.BONZO_MASK);
			assertEquals(width, feature.live().width());
			at(T + 100_000);
			assertEquals(width, feature.live().width());
		}
	}

	@Test
	void whileClearingThePanelNeedsItsOption() {
		in(RunPhase.CLEARING);
		save(SecondLife.BONZO_MASK);
		assertNull(feature.live());
		settings().options().set(SecondLifeFeature.CLEAR_KEY, true);
		assertEquals("Bonzo Safe 3s", rows(feature.live()));
		settings().options().set(SecondLifeFeature.CLEAR_KEY, false);
		at(T + 60_000);
		in(RunPhase.BOSS);
		assertEquals("Bonzo 2:00", rows(feature.live()), "the boss fight knows what was used before it");
	}

	@Test
	void alertSaysWhatWasUsedAndHowLongYouAreSafe() {
		in(RunPhase.CLEARING);
		save(SecondLife.BONZO_MASK);
		assertEquals("Bonzo's Mask used", alerts.title());
		assertEquals("You can't die for 3 seconds", alerts.subtitle());
		assertEquals(Sigil.MASK, alerts.sigil());
		assertEquals(Theme.INFO, alerts.colour());
		save(SecondLife.PHOENIX_PET);
		assertEquals("Phoenix Pet used", alerts.title());
		assertEquals("You can't die for 4 seconds", alerts.subtitle());
		assertEquals(List.of(Severity.INFO, Severity.INFO), played);
	}

	@Test
	void toastOnceWhenReadyAgain() {
		in(RunPhase.BOSS);
		save(SecondLife.SPIRIT_MASK);
		at(T + 29_999);
		assertEquals(List.of(), toastTitles());
		at(T + 30_000);
		assertEquals(List.of("Spirit Mask ready"), toastTitles());
		at(T + 30_050);
		assertEquals(List.of("Spirit Mask ready"), toastTitles());
		assertEquals(1, played.size(), "the toast is quiet");
		Toasts.Toast toast = toasts.visible().getFirst();
		assertEquals(Sigil.MASK, toast.sigil());
		assertEquals(Theme.ACCENT, toast.colour());
		assertNull(toast.body());
	}

	@Test
	void alertToastAndSoundHaveAnOptionEach() {
		in(RunPhase.BOSS);
		settings().options().set(SecondLifeFeature.USED_KEY, false);
		save(SecondLife.SPIRIT_MASK);
		assertFalse(alerts.visible(clock.get()));
		assertEquals(List.of(), played, "no alert, no sound");
		settings().options().set(SecondLifeFeature.READY_KEY, false);
		at(T + 30_000);
		assertEquals(List.of(), toastTitles());
		settings().options().set(SecondLifeFeature.USED_KEY, true);
		settings().options().set("sound", false);
		save(SecondLife.SPIRIT_MASK);
		assertTrue(alerts.visible(clock.get()));
		assertEquals(List.of(), played);
	}

	@Test
	void offIsSilentButKeepsCounting() {
		settings().setEnabled(false);
		in(RunPhase.BOSS);
		save(SecondLife.SPIRIT_MASK);
		save(SecondLife.BONZO_MASK);
		at(T + 30_000);
		assertFalse(alerts.visible(clock.get()));
		assertEquals(List.of(), played);
		assertEquals(List.of(), toastTitles());
		settings().setEnabled(true);
		feature.onTick();
		assertEquals(List.of(), toastTitles(), "what was ready before stays unsaid");
		assertEquals("Bonzo 2:30", rows(feature.live()));
	}

	@Test
	void theEndOfTheRunHidesThePanelAndSaysNothingLater() {
		in(RunPhase.BOSS);
		save(SecondLife.BONZO_MASK);
		assertNotNull(feature.live());
		in(RunPhase.END);
		assertNull(feature.live());
		at(T + 180_000);
		assertEquals(List.of(), toastTitles());
	}

	@Test
	void rowsAreBuiltOncePerSecond() {
		in(RunPhase.BOSS);
		save(SecondLife.BONZO_MASK);
		at(T + 10_000);
		String shown = feature.live().rowAt(0).shownValue();
		int before = measures.get();
		at(T + 10_900);
		assertSame(shown, feature.live().rowAt(0).shownValue());
		assertEquals(before, measures.get());
	}

	@Test
	void colourblindModeChangesTheColourAtOnceAndTheWordStays() {
		in(RunPhase.BOSS);
		save(SecondLife.BONZO_MASK);
		feature.live();
		colourblind.set(true);
		assertEquals("Bonzo Safe 3s", rows(feature.live()));
		assertEquals(Theme.success(true), feature.live().rowAt(0).shownColour());
		assertEquals(Theme.success(true), feature.preview().rowAt(1).shownColour());
	}

	@Test
	void previewAndSamplesShowBothForms() {
		Panel p = feature.preview();
		assertEquals("Cooldowns", p.title());
		assertEquals("Bonzo 2:14, Phoenix Safe 4s", rows(p));
		assertEquals("Bonzo's Mask used", feature.alertSample(null).title());
		assertEquals(Severity.INFO, feature.alertSample(null).severity());
		assertEquals("Bonzo's Mask ready", feature.toastSample().title());
		settings().options().set(SecondLifeFeature.READY_KEY, false);
		assertNull(feature.toastSample(), "turned off, so there is nothing to show");
	}

	/** From the raw chat line to panel, alert and toast, over the same bus as in the game. */
	@Test
	void fromTheChatLineToTheScreen() {
		EventBus bus = new EventBus((event, ex) -> {
			throw new AssertionError(ex);
		});
		TrackerBinding tracker = new TrackerBinding(new DungeonTracker(), bus);
		bus.subscribe(DungeonStateChanged.class, e -> feature.onState(e.current()));
		bus.subscribe(ChatEvent.class, feature::onChat);
		List<String> lines = Samples.lines("chat_second_life.txt");
		bus.post(ChatLineEvent.of(lines.get(2)));
		assertFalse(alerts.visible(clock.get()), "not in a dungeon");
		bus.post(new ChatLineEvent("[NPC] Mort: Here, I found this map when I first entered the dungeon."));
		bus.post(new ChatLineEvent("[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!"));
		bus.post(new ChatLineEvent("Party > Steve: Your Bonzo's Mask saved your life!"));
		assertEquals("Maxor 0:04.2", rows(feature.live()), "only Maxor's wait (First boss countdowns), no Bonzo row");
		bus.post(ChatLineEvent.of(lines.get(2)));
		assertEquals("Spirit Mask used", alerts.title());
		assertEquals("Spirit Safe 3s, Maxor 0:04.2", rows(feature.live()));
		at(T + 30_000);
		assertEquals(List.of("Spirit Mask ready"), toastTitles());
		bus.post(ChatLineEvent.of(lines.get(0)));
		assertNotNull(feature.live());
		bus.post(WorldChangeEvent.INSTANCE);
		assertNull(feature.live());
		assertEquals(DungeonState.OUTSIDE, tracker.state());
	}

	@Test
	void theAlertPreviewFollowsItsOption() {
		settings().options().set(SecondLifeFeature.USED_KEY, false);
		settings().options().set(SecondLifeFeature.LIVID_KEY, false);
		assertNull(feature.alertSample(null));
	}
}
