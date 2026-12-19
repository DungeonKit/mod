package dev.dungeonkit.ui.hud;

import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.ui.Panel;
import java.util.Set;

/**
 * Something DungeonKit draws on the HUD, as the HUD editor and the live renderer see it. Content is a laid-out
 * {@link Panel}, so one renderer draws every element the same way (docs/DESIGN.md "Components").
 */
public interface HudElement {
	/** {@link #scenes()} of a panel that is up all through a run. */
	Set<HudScene> WHOLE_RUN = Set.of(HudScene.CLEARING, HudScene.BOSS, HudScene.AFTER_RUN);
	/** {@link #turn()} of the panels that belong to one puzzle room. */
	String PUZZLE_ROOM = "puzzle room";
	/** {@link #turn()} of the panels that belong to one phase of the boss. */
	String BOSS_PHASE = "boss phase";

	/** Stable lower_snake_case id; the key in the config file's {@code "hud"} section. */
	String id();

	/** Sentence-case name for the editor's name tag. */
	String name();

	/** Where the element goes until the player moves it. Must not cover the crosshair, hotbar, boss bar or chat. */
	HudPosition defaultPosition();

	/** The owning feature's toggle. A disabled element is hidden live and shown dimmed in the editor. */
	boolean enabled();

	/** Laid-out panel with realistic sample data (docs/DESIGN.md "Preview"), for the editor and config screen. */
	Panel preview();

	/**
	 * {@link #preview()} as it would be in {@code scene}, for a panel whose content depends on the moment: the same sample run
	 * ({@link dev.dungeonkit.core.sample.SampleRun}) then. Always the usual form, never {@link #altPreview()}'s. A panel object of its
	 * own per moment, because both can be on screen. Asked every frame.
	 */
	default Panel preview(HudScene scene) {
		return preview();
	}

	/**
	 * The moments of a run at which {@link #live()} can be up, for the HUD editor; never {@link HudScene#ALL}. Empty for a
	 * panel that is only up outside a run. Asked every frame, so it must not allocate.
	 */
	default Set<HudScene> scenes() {
		return WHOLE_RUN;
	}

	/**
	 * Elements with the same turn take turns: one of them is up at a time (as a rule: a {@link #PUZZLE_ROOM} panel is up only
	 * while its room is in sight, and two such rooms can be close enough), so a scene shows one. {@code null} for an element that is up
	 * whatever the others do.
	 */
	default String turn() {
		return null;
	}

	/**
	 * A second form the element takes at times, shown below {@link #preview()} on the config card and in its scene in the HUD
	 * editor; {@code null} for an element without one.
	 */
	default AltPreview altPreview() {
		return null;
	}

	/** {@code panel} is laid out; the element looks like this in {@code scene}. {@code narrow} is its {@link #narrow()}, or {@code null}. */
	record AltPreview(HudScene scene, Panel panel, Panel narrow) {
		public AltPreview(HudScene scene, Panel panel) {
			this(scene, panel, null);
		}

		/** When that is, in words. */
		public String caption() {
			return scene.label();
		}
	}

	/** Laid-out panel for the current frame, or {@code null} when hidden (not relevant right now). */
	Panel live();

	/**
	 * How opaque {@link #live()} is drawn this frame, 0..1: below 1 only while an element that leaves on its own fades out
	 * (the target card after its linger). Asked after {@link #live()} in the same frame; must not allocate.
	 */
	default float opacity() {
		return 1f;
	}

	/**
	 * Whether the element floats over the others, as the alert does: it is up for moments only (the target card), is drawn
	 * after the rest, and a panel it lies on steps back while it is up (docs/DESIGN.md "Type and spacing"). The layout tests let it lie on panels.
	 */
	default boolean floats() {
		return false;
	}

	/**
	 * While {@link #live()} is a form the element takes for a short time: the laid-out panel it usually is, whose room the
	 * other panels keep leaving (docs/DESIGN.md "Type and spacing"), so they don't move. {@code null} when {@link #live()} is the usual form.
	 * Asked after {@link #live()} in the same frame.
	 */
	default Panel usual() {
		return null;
	}

	/**
	 * While {@link #live()} is such a form: a narrower version of it, laid out, drawn instead where the full one has no spot
	 * clear of the chat and this one has; {@code null} for none. Asked after {@link #usual()}, only if that one isn't {@code null}.
	 */
	default Panel narrow() {
		return null;
	}
}
