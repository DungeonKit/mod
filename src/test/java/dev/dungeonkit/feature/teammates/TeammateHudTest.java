package dev.dungeonkit.feature.teammates;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.deaths.DeathLog;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.PartyMember;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.Toasts;
import dev.dungeonkit.ui.UiPrefs;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.Test;

class TeammateHudTest {
	private static final ToIntFunction<String> WIDTH = s -> s.length() * 6;

	private static PartyMember alive(String name, DungeonClass c, int level) {
		return new PartyMember(name, Optional.of(c), OptionalInt.of(level), false);
	}

	private static PartyMember dead(String name) {
		return new PartyMember(name, Optional.empty(), OptionalInt.empty(), true);
	}

	private static DungeonState state(Floor floor, RunPhase phase, List<PartyMember> party) {
		return new DungeonState(true, true, Optional.of(floor), phase, OptionalInt.of(40), OptionalInt.of(90), party,
				Optional.empty(), OptionalInt.empty(), OptionalDouble.empty(), OptionalInt.empty(), OptionalInt.empty(),
				OptionalInt.empty(), List.of(), 0, false, false, false, Optional.empty(),
				Optional.empty(), OptionalInt.empty(),
				Optional.empty());
	}

	private static DungeonState state(List<PartyMember> party) {
		return state(new Floor(false, 7), RunPhase.CLEARING, party);
	}

	/** A HUD fed {@code s} through the bus path and shown live. */
	private static final class Harness {
		final AtomicReference<DungeonState> state = new AtomicReference<>(DungeonState.OUTSIDE);
		final AtomicBoolean colourblind = new AtomicBoolean();
		final AtomicInteger measures = new AtomicInteger();
		final TeammateHud hud;
		final DeathLog deaths = new DeathLog(() -> "Steve");
		final Toasts toasts;

		Harness() {
			this(new Config());
		}

		Harness(Config config) {
			UiPrefs prefs = new UiPrefs() {
				@Override
				public boolean reduceMotion() {
					return true; // the clock stands still here, so nothing would ever arrive
				}

				@Override
				public boolean colourblind() {
					return colourblind.get();
				}
			};
			toasts = new Toasts(prefs);
			hud = new TeammateHud(config, state::get, s -> {
				measures.incrementAndGet();
				return WIDTH.applyAsInt(s);
			}, prefs, () -> 0, deaths, () -> "Steve", toasts);
		}

		Panel feed(DungeonState s) {
			state.set(s);
			deaths.onState(s); // before the HUD, as DungeonKit wires them
			hud.onState(s);
			return hud.live();
		}
	}

	@Test
	void oneRowPerMemberWithClassDotAndLevel() {
		Panel p = new Harness().feed(state(List.of(alive("Steve", DungeonClass.MAGE, 42),
				alive("Alex", DungeonClass.HEALER, 38))));
		assertEquals("Party", p.title());
		assertEquals("2/2 alive", p.status());
		assertEquals(Theme.TEXT_SECONDARY, p.statusColour());
		assertEquals(2, p.rowCount());
		Panel.Row r = p.rowAt(0);
		assertEquals("Steve", r.label());
		assertEquals("Mage 42", r.shownValue());
		assertEquals(Theme.TEXT_PRIMARY, r.shownColour());
		assertEquals(Theme.CLASS_MAGE, r.dot());
		assertEquals(Theme.TEXT_SECONDARY, r.labelColour());
		assertEquals(Theme.CLASS_HEALER, p.rowAt(1).dot());
	}

	@Test
	void classWithoutLevelShowsClassOnly() {
		Panel p = new Harness().feed(state(List.of(
				new PartyMember("Dinnerbone", Optional.of(DungeonClass.TANK), OptionalInt.empty(), false))));
		assertEquals("Tank", p.rowAt(0).shownValue());
	}

	@Test
	void unknownClassIsMutedDotAndDash() {
		Panel p = new Harness().feed(state(List.of(
				new PartyMember("Steve", Optional.empty(), OptionalInt.of(3), false))));
		Panel.Row r = p.rowAt(0);
		assertEquals(Theme.UNKNOWN, r.shownValue());
		assertEquals(Theme.TEXT_MUTED, r.shownColour());
		assertEquals(Theme.TEXT_MUTED, r.dot());
	}

	@Test
	void deadMemberIsDangerWithDimmedNameAndRememberedClass() {
		Harness h = new Harness();
		h.feed(state(List.of(alive("Steve", DungeonClass.MAGE, 42), alive("jeb_", DungeonClass.ARCHER, 40))));
		Panel p = h.feed(state(List.of(alive("Steve", DungeonClass.MAGE, 42), dead("jeb_"))));
		assertEquals("1/2 alive", p.status());
		assertEquals(Theme.DANGER, p.statusColour());
		Panel.Row r = p.rowAt(1);
		assertEquals("Dead", r.shownValue());
		assertEquals(Theme.DANGER, r.shownColour());
		assertEquals(Theme.TEXT_MUTED, r.labelColour());
		assertEquals(Theme.CLASS_ARCHER, r.dot(), "class colour remembered from before the death");
	}

	@Test
	void deadColourblindUsesOrangeAndDownGlyph() {
		Harness h = new Harness();
		h.colourblind.set(true);
		Panel p = h.feed(state(List.of(dead("jeb_"))));
		assertEquals(Theme.verdictPrefix(false, true) + "Dead", p.rowAt(0).shownValue());
		assertEquals(Theme.DANGER_CB, p.rowAt(0).shownColour());
		assertEquals(Theme.DANGER_CB, p.statusColour());
		assertEquals("0/1 alive", p.status());
		assertEquals(Theme.TEXT_MUTED, p.rowAt(0).dot(), "never seen alive: class unknown");
	}

	@Test
	void revivedRowDoesNotKeepDeadStyling() {
		Harness h = new Harness();
		h.feed(state(List.of(dead("jeb_"))));
		Panel p = h.feed(state(List.of(alive("jeb_", DungeonClass.ARCHER, 40))));
		assertEquals("Archer 40", p.rowAt(0).shownValue());
		assertEquals(Theme.TEXT_PRIMARY, p.rowAt(0).shownColour());
		assertEquals(Theme.TEXT_SECONDARY, p.rowAt(0).labelColour());
	}

	@Test
	void hiddenOutsideAndUnknownWithEmptyParty() {
		Harness h = new Harness();
		assertNull(h.feed(DungeonState.OUTSIDE));
		Panel p = h.feed(state(new Floor(false, 3), RunPhase.LOBBY, List.of()));
		assertEquals(Theme.UNKNOWN, p.status());
		assertEquals(Theme.TEXT_MUTED, p.statusColour());
		assertEquals(0, p.rowCount());
	}

	@Test
	void newRunForgetsRememberedClasses() {
		Harness h = new Harness();
		h.feed(state(List.of(alive("jeb_", DungeonClass.ARCHER, 40))));
		// Requeue: back to the lobby of the next run, jeb_ shows dead before being seen alive.
		h.feed(state(new Floor(false, 7), RunPhase.LOBBY, List.of()));
		Panel p = h.feed(state(List.of(dead("jeb_"))));
		assertEquals(Theme.TEXT_MUTED, p.rowAt(0).dot());
	}

	@Test
	void leavingTheDungeonForgetsAndShrinks() {
		Harness h = new Harness();
		Panel wide = h.feed(state(List.of(alive("ABCDEFGHIJKLMNOP", DungeonClass.MAGE, 50))));
		int w = wide.width();
		h.feed(DungeonState.OUTSIDE);
		Panel p = h.feed(state(List.of(alive("Al", DungeonClass.MAGE, 5))));
		assertTrue(p.width() < w);
	}

	@Test
	void widthHeldWithinARun() {
		Harness h = new Harness();
		int w = h.feed(state(List.of(alive("ABCDEFGHIJKLMNOP", DungeonClass.MAGE, 50)))).width();
		assertEquals(w, h.feed(state(List.of(alive("Al", DungeonClass.MAGE, 5)))).width());
	}

	@Test
	void requeueShrinksToTheNewParty() {
		Harness h = new Harness();
		int w = h.feed(state(List.of(alive("ABCDEFGHIJKLMNOP", DungeonClass.MAGE, 50)))).width();
		h.feed(state(new Floor(false, 7), RunPhase.LOBBY, List.of(alive("Al", DungeonClass.MAGE, 5))));
		assertTrue(h.hud.live().width() < w);
	}

	@Test
	void noRemeasureWhileNothingChanges() {
		Harness h = new Harness();
		h.feed(state(List.of(alive("Steve", DungeonClass.MAGE, 42), dead("jeb_"))));
		// New state instances with an equal party (other fields changing) and repeated frames.
		h.feed(state(List.of(alive("Steve", DungeonClass.MAGE, 42), dead("jeb_"))));
		int before = h.measures.get();
		for (int i = 0; i < 100; i++) h.hud.live();
		h.feed(state(new Floor(false, 7), RunPhase.BOSS, List.of(alive("Steve", DungeonClass.MAGE, 42), dead("jeb_"))));
		for (int i = 0; i < 100; i++) h.hud.live();
		assertEquals(before, h.measures.get());
	}

	@Test
	void colourblindFlipRebuilds() {
		Harness h = new Harness();
		h.feed(state(List.of(dead("jeb_"))));
		h.colourblind.set(true);
		assertEquals(Theme.verdictPrefix(false, true) + "Dead", h.hud.live().rowAt(0).shownValue());
		h.colourblind.set(false);
		assertEquals("Dead", h.hud.live().rowAt(0).shownValue());
	}

	@Test
	void turnedOffForgetsRoster() {
		Config config = new Config();
		Harness h = new Harness(config);
		h.feed(state(List.of(alive("jeb_", DungeonClass.ARCHER, 40))));
		config.feature(TeammateHud.SPEC.id()).orElseThrow().setEnabled(false);
		h.feed(state(List.of(dead("jeb_"))));
		config.feature(TeammateHud.SPEC.id()).orElseThrow().setEnabled(true);
		Panel p = h.feed(state(List.of(dead("jeb_"))));
		assertEquals(Theme.TEXT_MUTED, p.rowAt(0).dot());
	}

	@Test
	void previewHasEveryClassAndOneDead() {
		Harness h = new Harness();
		Panel p = h.hud.preview();
		assertEquals("4/5 alive", p.status());
		assertEquals(5, p.rowCount());
		java.util.Set<Integer> dots = new java.util.HashSet<>();
		int deadRows = 0;
		for (int i = 0; i < p.rowCount(); i++) {
			dots.add(p.rowAt(i).dot());
			if (p.rowAt(i).shownValue().endsWith("Dead")) deadRows++;
		}
		assertEquals(java.util.Set.of(Theme.CLASS_HEALER, Theme.CLASS_MAGE, Theme.CLASS_BERSERK, Theme.CLASS_ARCHER,
				Theme.CLASS_TANK), dots);
		assertEquals(1, deadRows);
		h.colourblind.set(true);
		assertTrue(h.hud.preview().rowAt(3).shownValue().startsWith(Theme.GLYPH_BAD));
	}

	private static final List<PartyMember> PARTY = List.of(alive("Steve", DungeonClass.MAGE, 42),
			alive("jeb_", DungeonClass.ARCHER, 40));

	private static void die(Harness h, String player) {
		h.deaths.onChat(new ChatEvent.PlayerDied(player, "Zombie"));
	}

	private static void option(Config config, String key, boolean on) {
		config.feature(TeammateHud.SPEC.id()).orElseThrow().options().set(key, on);
	}

	@Test
	void deathsAreCountedLeftOfTheClassWithoutMovingAnything() {
		Harness h = new Harness();
		Panel p = h.feed(state(PARTY));
		int width = p.width();
		assertNull(p.rowAt(0).note());
		die(h, "You");
		die(h, "jeb_");
		die(h, "jeb_");
		p = h.hud.live(); // the chat line alone is enough
		assertEquals("☠ 1", p.rowAt(0).note(), "\"You\" is Steve");
		assertEquals("☠ 2", p.rowAt(1).note());
		assertEquals(Theme.DANGER, p.rowAt(1).noteColour());
		assertEquals("Archer 40", p.rowAt(1).shownValue());
		assertEquals(width, p.width(), "room was kept from the start");
		h.colourblind.set(true);
		assertEquals(Theme.DANGER_CB, h.hud.live().rowAt(1).noteColour());
	}

	@Test
	void deadMemberKeepsTheCount() {
		Harness h = new Harness();
		h.feed(state(PARTY));
		die(h, "jeb_");
		Panel p = h.feed(state(List.of(PARTY.get(0), dead("jeb_"))));
		assertEquals("☠ 1", p.rowAt(1).note());
		assertEquals("Dead", p.rowAt(1).shownValue());
	}

	@Test
	void nextLobbyStartsWithoutCounts() {
		Harness h = new Harness();
		h.feed(state(PARTY));
		die(h, "jeb_");
		assertEquals("☠ 1", h.hud.live().rowAt(1).note());
		assertNull(h.feed(state(new Floor(false, 7), RunPhase.LOBBY, PARTY)).rowAt(1).note());
	}

	@Test
	void deathCountCanBeTurnedOffAndTakesNoRoomThen() {
		Config config = new Config();
		Harness h = new Harness(config);
		int width = h.feed(state(PARTY)).width();
		int preview = h.hud.preview().width();
		die(h, "jeb_");
		assertEquals("☠ 1", h.hud.live().rowAt(1).note());
		option(config, TeammateHud.DEATHS_KEY, false);
		assertNull(h.hud.live().rowAt(1).note());
		assertTrue(h.hud.live().width() < width);
		assertTrue(h.hud.preview().width() < preview);
		option(config, TeammateHud.DEATHS_KEY, true);
		assertEquals("☠ 1", h.hud.live().rowAt(1).note());
		assertEquals(width, h.hud.live().width());
	}

	@Test
	void previewShowsCounts() {
		Panel p = new Harness().hud.preview();
		assertNull(p.rowAt(0).note());
		assertEquals("☠ 1", p.rowAt(2).note(), "alive again");
		assertEquals("☠ 2", p.rowAt(3).note(), "dead now");
	}

	private static List<String> titles(Harness h) {
		return h.toasts.visible().stream().map(Toasts.Toast::title).toList();
	}

	@Test
	void toastSaysWhoIsBack() {
		Harness h = new Harness();
		h.feed(state(List.of(PARTY.get(0), dead("jeb_"))));
		assertEquals(List.of(), titles(h));
		h.feed(state(PARTY));
		h.feed(state(PARTY));
		assertEquals(List.of("jeb_ is back"), titles(h));
		assertNull(h.toasts.visible().getFirst().body());
		assertEquals(Theme.ACCENT, h.toasts.visible().getFirst().colour());
	}

	@Test
	void severalBackAtOnceShareOneToast() {
		PartyMember alex = alive("Alex", DungeonClass.HEALER, 38);
		PartyMember notch = alive("Notch", DungeonClass.TANK, 38);
		Harness two = new Harness();
		two.feed(state(List.of(dead("Alex"), dead("jeb_"))));
		two.feed(state(List.of(alex, PARTY.get(1))));
		assertEquals(List.of("Alex and jeb_ are back"), titles(two));
		Harness three = new Harness();
		three.feed(state(List.of(dead("Alex"), dead("jeb_"), dead("Notch"))));
		three.feed(state(List.of(alex, PARTY.get(1), notch)));
		assertEquals(List.of("3 teammates are back"), titles(three));
	}

	@Test
	void backToastFollowsItsOptionTheFeatureAndTheRun() {
		Config config = new Config();
		Harness h = new Harness(config);
		option(config, TeammateHud.BACK_KEY, false);
		h.feed(state(List.of(dead("jeb_"))));
		h.feed(state(PARTY));
		option(config, TeammateHud.BACK_KEY, true);
		h.feed(state(PARTY));
		assertEquals(List.of(), titles(h), "nothing is made up for");
		h.feed(state(List.of(dead("jeb_"))));
		config.feature(TeammateHud.SPEC.id()).orElseThrow().setEnabled(false);
		h.feed(state(List.of(dead("jeb_"))));
		config.feature(TeammateHud.SPEC.id()).orElseThrow().setEnabled(true);
		h.feed(state(PARTY));
		assertEquals(List.of(), titles(h), "it wasn't watching");
		h.feed(state(List.of(dead("jeb_"))));
		h.feed(state(new Floor(false, 5), RunPhase.CLEARING, PARTY));
		assertEquals(List.of(), titles(h), "another run");
	}

	@Test
	void defaultsOnInTheColumn() {
		Harness h = new Harness();
		assertTrue(h.hud.enabled());
		assertEquals("teammates", h.hud.id());
		assertEquals(HudStack.COLUMN, h.hud.defaultPosition());
		assertFalse(h.hud.name().isEmpty());
	}
}
