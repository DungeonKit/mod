package dev.dungeonkit.ui.config;

import dev.dungeonkit.core.alerts.Severity;
import dev.dungeonkit.core.alerts.Subtitle;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.OptionValues;
import dev.dungeonkit.core.hud.HudTheme;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.theme.BuiltinThemes;
import dev.dungeonkit.core.theme.ThemeProblem;
import dev.dungeonkit.core.theme.ThemeRegistry;
import dev.dungeonkit.core.theme.ThemeSpec;
import dev.dungeonkit.ui.Alerts;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * The option "Theme" as pictures (docs/DESIGN.md "Themes", Choosing): the same small panel and alert once in every theme, side by
 * side, in rows of as many as fit, or one below the other without the room. Each sample is laid out and drawn in its own look, whichever one the HUD has.
 * The installed packs follow the built-ins (docs/DESIGN.md "Theme packs"): one with problems says how many under its name (the list is its
 * tooltip), one that was left out is listed greyed with the reason and can't be picked. {@link ConfigLayout} lays it out when something
 * changed, and the samples are made again when the packs were read again; nothing here runs per frame but {@link #at}.
 */
public final class ThemePicker {
	/** From a sample's top to the plate below its name. The sample has no box of its own: the name stands over
	 * the plate, flush with its left edge, and the plate is as wide as the column. */
	private static final int NAME_HEIGHT = 14;
	/** Inside the plate; a panel's sigil already stands above its slab. */
	private static final int PLATE_PAD = 3;
	/** The line under the names ("2 problems", "left out") when some sample has one. */
	private static final int NOTE_HEIGHT = 10;
	/** A pack's {@code pack.png} on its name line, and the room from it to the name. */
	public static final int ICON = 16;
	private static final int ICON_GAP = 2;
	/** A name line with icons is this much taller, so the icon clears the plate. */
	private static final int ICON_EXTRA = 6;
	/** From the bottom of the name (or its note) to the plate, and from an icon to the plate. */
	private static final int TEXT_ABOVE_PLATE = 10;
	private static final int ICON_ABOVE_PLATE = 4;

	private static final AlertSample ALERT = new AlertSample(Sigil.KEY, "Wither key", Subtitle.detail("Picked up by Steve"),
			Theme.TEXT_PRIMARY, Severity.INFO);

	private final OptionValues global;
	private final ToIntFunction<String> textWidth;
	private final UiPrefs prefs;
	private ThemeRegistry registry;
	private List<Sample> samples;

	ThemePicker(OptionValues global, ToIntFunction<String> textWidth, UiPrefs prefs) {
		this.global = global;
		this.textWidth = textWidth;
		this.prefs = prefs;
		samples(ThemeRegistry.installed());
	}

	/** A sample per theme of {@code r}, built-ins first, then one per left-out pack. */
	private void samples(ThemeRegistry r) {
		registry = r;
		List<Sample> out = new ArrayList<>();
		for (ThemeSpec t : r.themes()) {
			out.add(new Sample(t, t.id(), t.name(), new Panel(textWidth), r.problems(t.id()), null, r.hasIcon(t.id())));
		}
		for (ThemeProblem p : r.leftOut()) {
			if (out.stream().noneMatch(s -> s.id.equals(p.theme()))) {
				out.add(new Sample(null, p.theme(), p.theme(), null, List.of(), p.message(), false));
			}
		}
		samples = List.copyOf(out);
	}

	/** Lays the samples out from (x, y) in {@code room} px; returns their bottom. */
	int layout(int x, int y, int room) {
		if (registry != ThemeRegistry.installed()) samples(ThemeRegistry.installed());
		int panelH = 0, widest = textWidth.applyAsInt(ALERT.subtitle().text());
		widest = Math.max(widest, Math.round(textWidth.applyAsInt(ALERT.title()) * Theme.DISPLAY_SCALE));
		boolean notes = false, icons = false;
		for (Sample s : samples) {
			notes |= s.note() != null;
			icons |= s.icon;
			if (!s.usable()) continue;
			s.look = Look.of(s.spec, global.bool(Config.PANEL_BACKGROUND));
			fill(s.panel, prefs.colourblind());
			s.panel.layout(s.look);
			widest = Math.max(widest, s.panel.width());
		}
		int nameH = NAME_HEIGHT + (notes ? NOTE_HEIGHT : 0) + (icons ? ICON_EXTRA : 0);
		int around = 2 * PLATE_PAD;
		int columns = columns(widest + around, room);
		int w = (room - (columns - 1) * Theme.SECTION_GAP) / columns, inner = Math.max(1, w - around);
		for (Sample s : samples) {
			if (!s.usable()) continue;
			s.panelScale = ConfigLayout.previewScale(s.panel, inner);
			panelH = Math.max(panelH, (int) Math.ceil(s.panel.height() * s.panelScale));
		}
		int plateH = PLATE_PAD + panelH + Theme.SECTION_GAP + Alerts.HEIGHT + PLATE_PAD;
		int h = nameH + plateH;
		int bottom = y;
		for (int i = 0; i < samples.size(); i++) {
			Sample s = samples.get(i);
			int sx = x + i % columns * (w + Theme.SECTION_GAP);
			int sy = y + i / columns * (h + Theme.SECTION_GAP);
			s.box = new Rect(sx, sy, w, h);
			// The name (and its note) stands just over its own plate, not at the top of a line made tall by another sample's icon
			// or note; beside an icon it is centred on it, or starts with it when a note goes under it.
			int plateY = sy + nameH;
			s.iconX = sx;
			s.iconY = plateY - ICON_ABOVE_PLATE - ICON;
			s.textX = sx + (s.icon ? ICON + ICON_GAP : 0);
			boolean noted = s.note() != null;
			s.nameY = !s.icon ? plateY - TEXT_ABOVE_PLATE - (noted ? NOTE_HEIGHT : 0)
					: noted ? s.iconY + 1 : s.iconY + (ICON - 8) / 2;
			int nameRoom = sx + w - s.textX;
			s.shownName = TextFit.ellipsize(s.name, Math.max(1, nameRoom), textWidth);
			s.plate = new Rect(sx, plateY, w, plateH);
			if (!s.usable()) {
				List<String> why = TextFit.wrap(s.leftOut, inner, textWidth);
				int most = Math.max(1, (plateH - 2 * PLATE_PAD) / NOTE_HEIGHT);
				s.reasonLines = why.size() <= most ? why : why.subList(0, most);
				bottom = Math.max(bottom, s.box.bottom());
				continue;
			}
			s.panelX = s.plate.centreX() - (int) Math.ceil(s.panel.width() * s.panelScale) / 2;
			// A shorter panel (Competitive's) stands in the middle of the panels' room, not at its top; the alert stays put.
			s.panelY = s.plate.y() + PLATE_PAD + (panelH - (int) Math.ceil(s.panel.height() * s.panelScale)) / 2;
			s.alertTop = s.plate.y() + PLATE_PAD + panelH + Theme.SECTION_GAP;
			s.titleScale = Math.min(Theme.DISPLAY_SCALE, inner / (float) Math.max(1, textWidth.applyAsInt(ALERT.title())));
			s.alertSubtitle = TextFit.ellipsize(s.look.subtitle(ALERT.subtitle()), inner, textWidth);
			bottom = Math.max(bottom, s.box.bottom());
		}
		return bottom;
	}

	/**
	 * As many samples side by side as fit at real size ({@code need} px each) in {@code room}, all in a row if they can; when they
	 * take more than one row, the rows are as even as they can be (four that fit three a row stand 2 × 2, not 3 + 1).
	 */
	private int columns(int need, int room) {
		return columns(samples.size(), need, room);
	}

	/** {@link #columns(int, int)} for {@code count} samples. */
	static int columns(int count, int need, int room) {
		int fit = 1;
		for (int n = count; n > 1; n--) {
			if (need <= (room - (n - 1) * Theme.SECTION_GAP) / n) {
				fit = n;
				break;
			}
		}
		int rows = (count + fit - 1) / fit;
		return Math.max(1, (count + rows - 1) / rows);
	}

	/** A run as the Run panel shows it, cut down to what tells the themes apart: a title, the big number, a plain row, one with a meaning. */
	private static void fill(Panel p, boolean colourblind) {
		p.header("Run", "F7", Theme.TEXT_SECONDARY).sigil(Sigil.RUN_INFO).clearRows();
		// As in core.sample.SampleRun while clearing: the HUD editor shows the same run.
		p.hero("3:05", "Clear");
		p.row("Secrets", "24/45");
		p.row("Deaths", Theme.verdictPrefix(false, colourblind) + "2").valueColour(Theme.verdict(false, colourblind));
	}

	/** Built-ins in the order of {@link HudTheme}, then the packs, then the packs that were left out. */
	public List<Sample> samples() {
		return samples;
	}

	public boolean isChosen(Sample s) {
		return s.usable() && global.themeId(Config.THEME).equals(s.id());
	}

	/** The chosen theme's sample; Cryptlight's while a chosen pack is missing (it is drawn as Cryptlight). */
	Sample chosen() {
		for (Sample s : samples) if (isChosen(s)) return s;
		return samples.getFirst();
	}

	/** The one before (-1) or after (1) the chosen one, of those that can be picked; at the ends that is itself. */
	Sample beside(int dir) {
		List<Sample> usable = samples.stream().filter(Sample::usable).toList();
		return usable.get(Math.clamp(usable.indexOf(chosen()) + dir, 0, usable.size() - 1));
	}

	/** The sample that can be picked at (mx, my), or {@code null} (a left-out pack can't). */
	Sample at(double mx, double my) {
		for (int i = 0; i < samples.size(); i++) {
			Sample s = samples.get(i);
			if (s.usable() && s.box != null && s.box.contains(mx, my)) return s;
		}
		return null;
	}

	/** One theme to click on. The places are valid after the layout. */
	public static final class Sample {
		private final ThemeSpec spec;
		private final String id;
		private final String name;
		private final Panel panel;
		private final List<ThemeProblem> problems;
		private final String leftOut;
		private final boolean icon;
		private List<String> reasonLines = List.of();
		private int iconX;
		private int iconY;
		private int textX;
		private int nameY;
		private String shownName;
		private Look look;
		private Rect box;
		private Rect plate;
		private int panelX;
		private int panelY;
		private float panelScale;
		private int alertTop;
		private float titleScale;
		private String alertSubtitle;

		private Sample(ThemeSpec spec, String id, String name, Panel panel, List<ThemeProblem> problems, String leftOut,
				boolean icon) {
			this.icon = icon;
			this.spec = spec;
			this.id = id;
			this.name = name;
			this.panel = panel;
			this.problems = List.copyOf(problems);
			this.leftOut = leftOut;
		}

		/** The built-in this is, or {@code null} for a pack. */
		public HudTheme theme() {
			return spec == null ? null : BuiltinThemes.hudTheme(spec).orElse(null);
		}

		/** The theme drawn, or {@code null} for a pack that was left out. */
		public ThemeSpec spec() {
			return spec;
		}

		/** The theme's id, as the config saves it. */
		public String id() {
			return id;
		}

		/** It can be picked: not a pack that was left out. */
		public boolean usable() {
			return spec != null;
		}

		/** What was wrong with the pack; it is still used. Empty for a built-in and a clean pack. */
		public List<ThemeProblem> problems() {
			return problems;
		}

		/** Why the pack was left out, or {@code null}. */
		public String leftOut() {
			return leftOut;
		}

		/** The reason it was left out, wrapped to the plate (as many lines as fit). */
		public List<String> reasonLines() {
			return reasonLines;
		}

		/** The line under the name: "left out", "1 problem", "3 problems", or {@code null}. */
		public String note() {
			if (!usable()) return "left out";
			if (problems.isEmpty()) return null;
			return problems.size() == 1 ? "1 problem" : problems.size() + " problems";
		}

		public String name() {
			return name;
		}

		/** The name as drawn: cut with "…" where it would reach the chosen mark. */
		public String shownName() {
			return shownName == null ? name : shownName;
		}

		/** The pack has a {@code pack.png} to show left of its name ({@link #ICON} px at {@link #iconX()}, {@link #iconY()}). */
		public boolean icon() {
			return icon;
		}

		public int iconX() {
			return iconX;
		}

		public int iconY() {
			return iconY;
		}

		/** Where the name and the note start: right of the icon when there is one. */
		public int textX() {
			return textX;
		}

		/** The name's top; the note is {@link #NOTE_HEIGHT} below it. */
		public int nameY() {
			return nameY;
		}

		public int noteY() {
			return nameY + NOTE_HEIGHT;
		}

		/** How this theme looks with the current "Panel background". */
		public Look look() {
			return look;
		}

		/** The whole sample (name and plate), which is what one clicks on; it is not drawn. */
		public Rect box() {
			return box;
		}

		/** What the panel and the alert stand on: the sample's only box, with the accent border when chosen. */
		public Rect plate() {
			return plate;
		}

		/** The sample panel, laid out in {@link #look()}; {@code null} for a pack that was left out. */
		public Panel panel() {
			return panel;
		}

		public int panelX() {
			return panelX;
		}

		public int panelY() {
			return panelY;
		}

		public float panelScale() {
			return panelScale;
		}

		public AlertSample alert() {
			return ALERT;
		}

		/** {@link Alerts#top} of the alert: its title stands at the same height in every sample, as in the game. */
		public int alertTop() {
			return alertTop;
		}

		public float titleScale() {
			return titleScale;
		}

		public String alertSubtitle() {
			return alertSubtitle;
		}
	}
}
