package dev.dungeonkit.core.life;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.SecondLife;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.splits.SplitStates;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SecondLifeTimersTest {
	private static final long T = 50_000;

	private final SecondLifeTimers timers = new SecondLifeTimers();

	private static DungeonState in(RunPhase phase) {
		return SplitStates.at(SplitStates.F7, phase, phase == RunPhase.LOBBY ? null : 100, true, true);
	}

	private Optional<SecondLife> save(SecondLife by, long now) {
		return timers.onChat(new ChatEvent.LifeSaved(by), now);
	}

	@Test
	void aSaveStartsItsOwnCooldown() {
		timers.onState(in(RunPhase.BOSS));
		assertEquals(Optional.of(SecondLife.BONZO_MASK), save(SecondLife.BONZO_MASK, T));
		save(SecondLife.SPIRIT_MASK, T);
		save(SecondLife.PHOENIX_PET, T);
		assertEquals(180, timers.secondsLeft(SecondLife.BONZO_MASK, T));
		assertEquals(30, timers.secondsLeft(SecondLife.SPIRIT_MASK, T));
		assertEquals(60, timers.secondsLeft(SecondLife.PHOENIX_PET, T));
	}

	@Test
	void secondsAreRoundedUpSoZeroMeansReady() {
		timers.onState(in(RunPhase.BOSS));
		save(SecondLife.SPIRIT_MASK, T);
		assertEquals(30, timers.secondsLeft(SecondLife.SPIRIT_MASK, T + 999));
		assertEquals(29, timers.secondsLeft(SecondLife.SPIRIT_MASK, T + 1_000));
		assertEquals(1, timers.secondsLeft(SecondLife.SPIRIT_MASK, T + 29_999));
		assertEquals(0, timers.secondsLeft(SecondLife.SPIRIT_MASK, T + 30_000));
		assertEquals(0, timers.secondsLeft(SecondLife.SPIRIT_MASK, T + 90_000));
	}

	@Test
	void youAreSafeForThreeSecondsAfterAMaskAndFourAfterThePhoenix() {
		timers.onState(in(RunPhase.BOSS));
		save(SecondLife.BONZO_MASK, T);
		save(SecondLife.PHOENIX_PET, T);
		assertEquals(3, timers.safeSecondsLeft(SecondLife.BONZO_MASK, T));
		assertEquals(1, timers.safeSecondsLeft(SecondLife.BONZO_MASK, T + 2_999));
		assertEquals(0, timers.safeSecondsLeft(SecondLife.BONZO_MASK, T + 3_000));
		assertEquals(1, timers.safeSecondsLeft(SecondLife.PHOENIX_PET, T + 3_999));
		assertEquals(0, timers.safeSecondsLeft(SecondLife.PHOENIX_PET, T + 4_000));
		assertEquals(0, timers.safeSecondsLeft(SecondLife.SPIRIT_MASK, T), "never used");
	}

	@Test
	void eachBecomesReadyOnce() {
		timers.onState(in(RunPhase.BOSS));
		save(SecondLife.SPIRIT_MASK, T);
		save(SecondLife.PHOENIX_PET, T);
		assertEquals(List.of(), timers.tick(T + 29_999));
		assertEquals(List.of(SecondLife.SPIRIT_MASK), timers.tick(T + 30_000));
		assertEquals(List.of(), timers.tick(T + 30_001));
		assertEquals(List.of(SecondLife.PHOENIX_PET), timers.tick(T + 60_000));
		assertEquals(List.of(), timers.tick(T + 500_000));
	}

	@Test
	void twoThatAreReadyTogetherAreBothNamed() {
		timers.onState(in(RunPhase.BOSS));
		save(SecondLife.PHOENIX_PET, T);
		save(SecondLife.SPIRIT_MASK, T + 30_000);
		assertEquals(List.of(SecondLife.SPIRIT_MASK, SecondLife.PHOENIX_PET), timers.tick(T + 60_000));
	}

	/** The clock may run ahead of a lagging server; its line is right. */
	@Test
	void aSecondSaveRestartsTheCooldown() {
		timers.onState(in(RunPhase.BOSS));
		save(SecondLife.SPIRIT_MASK, T);
		save(SecondLife.SPIRIT_MASK, T + 20_000);
		assertEquals(30, timers.secondsLeft(SecondLife.SPIRIT_MASK, T + 20_000));
		assertEquals(3, timers.safeSecondsLeft(SecondLife.SPIRIT_MASK, T + 20_000));
		assertEquals(List.of(), timers.tick(T + 30_000));
		assertEquals(List.of(SecondLife.SPIRIT_MASK), timers.tick(T + 50_000));
	}

	@Test
	void theBossFightKeepsTheCooldownsOfTheClear() {
		timers.onState(in(RunPhase.CLEARING));
		save(SecondLife.BONZO_MASK, T);
		timers.onState(in(RunPhase.BOSS));
		assertEquals(170, timers.secondsLeft(SecondLife.BONZO_MASK, T + 10_000));
	}

	@Test
	void onlyCountsDuringARun() {
		assertEquals(Optional.empty(), save(SecondLife.BONZO_MASK, T), "outside a dungeon");
		for (RunPhase phase : List.of(RunPhase.LOBBY, RunPhase.END)) {
			timers.onState(in(phase));
			assertEquals(Optional.empty(), save(SecondLife.BONZO_MASK, T), phase.name());
			assertEquals(0, timers.secondsLeft(SecondLife.BONZO_MASK, T), phase.name());
		}
	}

	@Test
	void theEndOfTheRunForgetsEverything() {
		forgetsAt(in(RunPhase.END));
	}

	@Test
	void leavingAndWorldChangesForgetEverything() {
		forgetsAt(DungeonState.OUTSIDE);
		forgetsAt(null);
	}

	@Test
	void aNewRunForgetsEverything() {
		forgetsAt(in(RunPhase.LOBBY));
		forgetsAt(SplitStates.at(SplitStates.M3, RunPhase.CLEARING, 5, false, false));
	}

	private void forgetsAt(DungeonState next) {
		timers.onState(in(RunPhase.BOSS));
		save(SecondLife.BONZO_MASK, T);
		assertEquals(180, timers.secondsLeft(SecondLife.BONZO_MASK, T));
		timers.onState(next);
		assertEquals(0, timers.secondsLeft(SecondLife.BONZO_MASK, T));
		assertEquals(0, timers.safeSecondsLeft(SecondLife.BONZO_MASK, T));
		assertEquals(List.of(), timers.tick(T + 180_000), "and nothing is called ready later");
	}

	@Test
	void otherLinesDoNothing() {
		timers.onState(in(RunPhase.BOSS));
		assertEquals(Optional.empty(), timers.onChat(new ChatEvent.PlayerDied("You", "Necron"), T));
		for (SecondLife item : SecondLife.values()) assertEquals(0, timers.secondsLeft(item, T), item.name());
	}
}
