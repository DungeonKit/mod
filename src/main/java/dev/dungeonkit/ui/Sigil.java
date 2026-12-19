package dev.dungeonkit.ui;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.theme.ThemeSpec;
import java.util.Locale;

/**
 * The 16×16 pixel icons (docs/DESIGN.md "Identity"), drawn as text in {@code tools/sigils.py}, which also writes the PNGs.
 * Only the ones something shows are listed; the tool has more.
 */
public enum Sigil {
	/** The mod itself: a keystone with a flame in its keyhole. */
	MARK,
	// Categories; RUN_INFO and ALERTS are two more.
	GENERAL,
	PUZZLES,
	BOSS,
	HUD,
	/** A magnifying glass, smaller than the others: it stands in a text box. */
	SEARCH,
	RUN_INFO,
	SPLITS,
	SEAL(true),
	PARTY,
	/** A banner with five pips: the party gathers. */
	LINEUP,
	/** A backpack: what you bring to the run. */
	KIT(true),
	SECRETS,
	EYE(true),
	CRYSTAL(true),
	WEIRDOS(true),
	BLAZE,
	TICTACTOE,
	CREEPER,
	/** A list with two ticks and a cross. */
	CHECKLIST,
	/** A screen with a cursor. */
	TERMINAL,
	/** A dragon's head: the M7 dragons. */
	DRAGON,
	// Alert kinds; those above that are {@code true} stand for one too.
	KEY(true),
	/** The blood door. */
	DOOR(true),
	MIMIC(true),
	LASER(true),
	/** A stopwatch: speed points are about to go. */
	SPEED(true),
	/** A mask with a grin: something that saved your life. */
	MASK(true),
	/** A heart drained to its last third: low health. */
	HEART(true),
	/** An hourglass with the last grains running out: no more blood mobs will come. */
	HOURGLASS(true),
	/** A sword held up: the boss can be hurt now. */
	SWORD(true),
	/** A bell: something needs attention. */
	ALERTS(true);

	/** What a sigil can be drawn in: the palettes {@code tools/sigils.py} writes, each from one theme colour. */
	public enum Tone {
		/** Two tones, the body in secondary text: a sigil that names something. */
		BASE("", Theme.TEXT_SECONDARY),
		/** Earned. */
		GOLD("_gold", Theme.GOLD),
		/** Off, or not chosen. */
		MUTED("_muted", Theme.TEXT_MUTED),
		// For alerts, whose colour is a state. INFO is also success in the colourblind palette.
		PRIMARY("_primary", Theme.TEXT_PRIMARY),
		SUCCESS("_success", Theme.SUCCESS),
		INFO("_info", Theme.INFO),
		WARNING("_warning", Theme.WARNING),
		DANGER("_danger", Theme.DANGER);

		private static final Tone[] ALL = values();

		private final String suffix;
		private final int colour;

		Tone(String suffix, int colour) {
			this.suffix = suffix;
			this.colour = colour;
		}

		public int colour() {
			return colour;
		}

		/** The tone of a theme colour; {@link #BASE} for one that has none. */
		public static Tone of(int colour) {
			for (Tone t : ALL) {
				if (t.colour == colour) return t;
			}
			return BASE;
		}
	}

	private final boolean states;
	private final String[] textures = new String[Tone.ALL.length];
	private final String[] orbit = new String[Tone.ALL.length];

	Sigil() {
		this(false);
	}

	/** @param states whether it stands for an alert, so it has the state colours too */
	Sigil(boolean states) {
		this.states = states;
		for (Tone t : Tone.ALL) {
			String suffix = has(t) ? t.suffix : Tone.BASE.suffix;
			textures[t.ordinal()] = "textures/gui/sigil/" + name().toLowerCase(Locale.ROOT) + suffix + ".png";
			orbit[t.ordinal()] = "textures/gui/sigil/orbit/" + name().toLowerCase(Locale.ROOT) + suffix + ".png";
		}
	}

	/** The sigil of a category of settings. */
	public static Sigil of(Category category) {
		return switch (category) {
			case GENERAL -> GENERAL;
			case RUN_INFO -> RUN_INFO;
			case PUZZLES -> PUZZLES;
			case BOSS -> BOSS;
			case ALERTS -> ALERTS;
			case HUD -> HUD;
		};
	}

	/** Whether there is a picture in this tone. */
	public boolean has(Tone tone) {
		return states || tone == Tone.BASE || tone == Tone.GOLD || tone == Tone.MUTED;
	}

	/** Path of the picture in the mod's assets; the base one if there is none in {@code tone}. */
	public String texture(Tone tone) {
		return textures[tone.ordinal()];
	}

	/**
	 * Path of the picture in the set {@code icons} names: Orbit's own ({@code sigil/orbit/}: its text colours and shade, and
	 * a planet, rocket, satellite and comet for {@link #RUN_INFO}, {@link #SPLITS}, {@link #PARTY} and {@link #ALERTS}), else
	 * the built-in one.
	 */
	public String texture(Tone tone, ThemeSpec.Icons icons) {
		return icons == ThemeSpec.Icons.ORBIT ? orbit[tone.ordinal()] : textures[tone.ordinal()];
	}
}
