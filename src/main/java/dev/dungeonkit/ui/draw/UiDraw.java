package dev.dungeonkit.ui.draw;

import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.theme.ColourRole;
import dev.dungeonkit.core.terminal.board.Board;
import dev.dungeonkit.core.theme.ThemeSpec;
import dev.dungeonkit.ui.Alerts;
import dev.dungeonkit.ui.Brand;
import dev.dungeonkit.ui.FontVersion;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.MenuColours;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Pill;
import dev.dungeonkit.ui.PlainLayout;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.SlotHighlight;
import dev.dungeonkit.ui.TargetCard;
import dev.dungeonkit.ui.Starfield;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.Toasts;
import dev.dungeonkit.ui.clickgui.ClickGuiLayout;
import dev.dungeonkit.ui.config.TextFit;
import dev.dungeonkit.ui.terminal.BoardFeedback;
import dev.dungeonkit.ui.terminal.BoardLayout;
import dev.dungeonkit.ui.terminal.BoardPaint;
import dev.dungeonkit.ui.terminal.BoardView;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.PlayerSkin;
import org.joml.Matrix3x2fStack;

/**
 * Draws the {@code ui} component models with Minecraft's GUI renderer, to docs/DESIGN.md "Identity" and §4–5: panels as flat slabs
 * (corners cut by 1 px, one border) with a sigil and a header rule, a 2 px edge only for what is on or earned, text on panels
 * without shadow (but for the one big number), pills on a 20% tint. All coordinates are whole GUI pixels. Layout and
 * timing live in the models, and the pixel maths in {@link DrawGeometry} (tested); this class only hands them to
 * vanilla. Untested glue by design: every call here is a one-line pass-through to {@code GuiGraphicsExtractor}.
 *
 * <p>Allocates nothing per frame for unchanged text: vanilla's {@code text(String)} builds a visual-order sequence on
 * every call, so strings go through a {@link TextCache} of those sequences (dropped on a language reload) and the
 * sequence overload is used. Widths are cached the same way, until the font changes. Render thread only.
 */
public final class UiDraw {
	private UiDraw() {}

	/** Distinct strings remembered before the cache starts over; a few screens of HUD text fit comfortably. */
	static final int TEXT_CACHE_SIZE = 512;

	private static final TextCache<FormattedCharSequence> TEXT = new TextCache<>(TEXT_CACHE_SIZE,
			s -> Language.getInstance().getVisualOrder(FormattedText.of(s)));

	/** By sigil, then tone: the built-in set and Orbit's. */
	private static final Identifier[][] SIGILS = textures(ThemeSpec.Icons.SIGILS);
	private static final Identifier[][] ORBIT_SIGILS = textures(ThemeSpec.Icons.ORBIT);

	private static Identifier[][] textures(ThemeSpec.Icons set) {
		Sigil[] all = Sigil.values();
		Sigil.Tone[] tones = Sigil.Tone.values();
		Identifier[][] out = new Identifier[all.length][tones.length];
		for (Sigil s : all) {
			for (Sigil.Tone t : tones) {
				out[s.ordinal()][t.ordinal()] = Identifier.fromNamespaceAndPath(DungeonKit.MOD_ID, s.texture(t, set));
			}
		}
		return out;
	}

	/** Vanilla's fill as a {@link DrawGeometry.FillSink}; one reused instance, pointed at the current extractor. */
	private static final GuiSink SINK = new GuiSink();

	private static final class GuiSink implements DrawGeometry.FillSink {
		private GuiGraphicsExtractor g;

		@Override
		public void fill(int x0, int y0, int x1, int y1, int argb) {
			UiDraw.fill(g, x0, y0, x1, y1, argb);
		}

		@Override
		public void dots(int x, int y, int count, int argb) {
			UiDraw.dots(g, x, y, count, seen(argb));
		}
	}

	/** A white pixel on, a clear one off ({@code tools/strips.py}): a dotted rule is a tinted piece of it. */
	private static final Identifier DOTS = Identifier.fromNamespaceAndPath(DungeonKit.MOD_ID, "textures/gui/dots.png");
	private static final int DOTS_W = 512;
	/** Orbit's star layers ({@link Starfield#LAYERS}), in the same order. */
	private static final Identifier[] STARS = new Identifier[Starfield.LAYERS.length];

	static {
		for (int i = 0; i < STARS.length; i++) STARS[i] = Identifier.fromNamespaceAndPath(DungeonKit.MOD_ID, Starfield.LAYERS[i].texture);
	}

	/**
	 * {@code count} dots on row {@code y} from {@code x}, every second pixel, in {@code argb} as it is (no screen fade): one blit
	 * of the dot strip per 256 dots instead of a fill per dot (a panel's rule is ~60 dots, every frame).
	 */
	public static void dots(GuiGraphicsExtractor g, int x, int y, int count, int argb) {
		if (count <= 0 || argb >>> 24 == 0) return;
		for (int done = 0; done < count; done += DOTS_W / 2) {
			int w = 2 * Math.min(DOTS_W / 2, count - done) - 1;
			g.blit(RenderPipelines.GUI_TEXTURED, DOTS, x + 2 * done, y, 0f, 0f, w, 1, DOTS_W, 1, argb);
		}
	}

	/** The graphics and tint {@link #starTiles} blits with: one sink for every frame, nothing allocated. */
	private static final class StarSink implements Starfield.TileSink {
		GuiGraphicsExtractor g;
		Identifier texture;
		Starfield.Layer layer;
		int tint;

		@Override
		public void tile(int x, int y, int u, int v, int w, int h) {
			g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, w, h, layer.w, layer.h, tint);
		}
	}

	private static final StarSink STAR_SINK = new StarSink();

	/**
	 * Orbit's stars over a {@code w}×{@code h} backdrop, each layer drifted as it is at {@code now} ms (0: standing still), one
	 * blit per piece of a layer ({@link Starfield#tiles}), at {@code alpha} as it is (no screen fade).
	 */
	public static void starTiles(GuiGraphicsExtractor g, int w, int h, long now, float alpha) {
		if (alpha <= 0f) return;
		STAR_SINK.g = g;
		STAR_SINK.tint = Theme.fade(0xFFFFFFFF, alpha);
		for (int i = 0; i < STARS.length; i++) {
			Starfield.Layer layer = Starfield.LAYERS[i];
			STAR_SINK.texture = STARS[i];
			STAR_SINK.layer = layer;
			Starfield.tiles(layer, w, h, Starfield.shift(layer, now), STAR_SINK);
		}
	}

	private static DrawGeometry.FillSink sink(GuiGraphicsExtractor g) {
		SINK.g = g;
		return SINK;
	}

	/** Opacity of everything drawn here, 1 but for the moment a screen fades in. */
	private static float opacity = 1f;

	/**
	 * Fades everything drawn through this class from now on, for a screen that opens. Whoever sets it puts it back to 1 in a
	 * {@code finally}. Items are vanilla's and can't be faded.
	 */
	public static void opacity(float value) {
		opacity = value;
	}

	private static int seen(int argb) {
		return opacity >= 1f ? argb : Theme.fade(argb, opacity);
	}

	/** Plain rectangle (x0, y0) .. (x1, y1), for lines and knobs. */
	public static void fill(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int argb) {
		g.fill(x0, y0, x1, y1, seen(argb));
	}

	/** {@code s} as a cached visual-order sequence ({@code null} stays {@code null}). */
	private static FormattedCharSequence seq(String s) {
		return TEXT.get(s, Language.getInstance());
	}

	/** Text through the cache, with or without a shadow; {@code null} draws nothing, like vanilla. */
	private static void draw(GuiGraphicsExtractor g, Font font, String s, int x, int y, int colour, boolean shadow) {
		FormattedCharSequence q = seq(s);
		if (q != null) g.text(font, q, x, y, seen(colour), shadow);
	}

	/** The game has one font for all of this; a change of its glyphs starts the cache over. */
	private static final TextCache<Integer> WIDTHS = new TextCache<>(TEXT_CACHE_SIZE,
			s -> Minecraft.getInstance().font.width(s));

	/** Width of {@code s} in the game's font, walked through once per text and font; 0 for {@code null}. */
	public static int width(String s) {
		return s == null ? 0 : WIDTHS.get(s, FontVersion.current());
	}

	/** Panel at (x, y): call {@link Panel#layout()} first. {@code alpha} fades the whole panel (1 = normal). */
	private static void panel(GuiGraphicsExtractor g, Font font, Panel p, int x, int y, float alpha) {
		if (p.card() != null) {
			targetCard(g, font, p.look(), p.card(), x, y, alpha);
			return;
		}
		if (p.look().plain()) {
			plainPanel(g, font, p, x, y, alpha);
			return;
		}
		Look look = p.look();
		int w = p.width(), h = p.height();
		int slabY = y + p.slabY();
		boolean flat = look.flat();
		boolean gold = p.gold();
		if (flat) {
			// Vigil: flat and square, no border and no edge.
			fill(g, x, slabY, x + w, y + h, Theme.fade(look.surface(), alpha));
		} else {
			// No edge on a HUD panel: one that earned gold turns gold as a whole (border and title), nothing else does.
			int border = gold ? look.paint(Theme.GOLD) : look.colour(ColourRole.BORDER);
			DrawGeometry.slab(sink(g), x, slabY, w, h - p.slabY(), Theme.fade(look.surface(), alpha), Theme.fade(border, alpha),
					look.square());
		}

		int left = x + p.contentX(), right = x + p.contentRight();
		if (p.title() != null) {
			int hy = y + p.headerY(), seam = y + p.seamY();
			// A header is a label over a 1 px rule, not a lamp.
			DrawGeometry.rule(sink(g), x + (flat ? 0 : 1), x + w - (flat ? 0 : 1), seam, Theme.fade(look.rule(), alpha), look.dotted());
			text(g, font, p.title(), x + p.titleX(), hy, Theme.fade(look.title(p.gold()), alpha));
			if (p.status() != null) {
				text(g, font, p.status(), right - p.statusWidth(), hy, Theme.fade(look.text(p.statusColour()), alpha));
			}
			if (p.columnName() != null) {
				text(g, font, p.columnName(), x + p.columnRight() - p.columnNameWidth(), hy,
						Theme.fade(look.text(Theme.TEXT_SECONDARY), alpha));
			}
		}
		if (p.hero() != null && p.heroShown() > 0f) hero(g, font, p, x, y, alpha * p.heroShown());
		for (int i = 0; i < p.rowCount(); i++) {
			Panel.Row r = p.rowAt(i);
			int ry = y + p.rowY(i);
			float a = alpha * p.rowShown(i);
			if (a <= 0f) continue;
			if (r.isBar()) {
				DrawGeometry.bar(sink(g), left, ry, right - left, Theme.BAR_HEIGHT, r.barFill(),
						Theme.fade(look.paint(r.barColour()), a), Theme.fade(look.colour(ColourRole.TRACK), a));
				continue;
			}
			if (r.dot() != 0) {
				int dy = DrawGeometry.dotY(ry);
				DrawGeometry.dot(sink(g), left, dy, r.dotShape(), Theme.fade(look.paint(r.dot()), a));
			}
			if (r.label() != null && !r.label().isEmpty()) {
				text(g, font, r.label(), left + r.labelOffset(), ry, Theme.fade(look.text(r.labelColour()), a));
			}
			text(g, font, r.shownValue(), right - r.valueWidth(), ry, Theme.fade(look.text(r.shownColour()), a));
			if (r.note() != null) {
				int nx = DrawGeometry.noteX(right, r.valueWidth(), r.noteWidth());
				text(g, font, r.note(), nx, ry, Theme.fade(look.text(r.noteColour()), a));
			}
			if (r.column() != null) {
				text(g, font, r.column(), x + p.columnRight() - r.columnWidth(), ry,
						Theme.fade(look.text(r.columnColour()), a));
			}
		}
	}

	/** Skins by entity id, for faces on the target card; {@code null} when the entity is gone or no player. Set by the glue. */
	private static volatile IntFunction<PlayerSkin> skins = id -> null;

	public static void skins(IntFunction<PlayerSkin> source) {
		skins = source;
	}

	/**
	 * The target card (docs/DESIGN.md "Target card"), laid out: a plate with the corners cut and no border, a teammate's
	 * face, the name, and the bar with its number in the middle, or the line that stands in for the bar. A plain look draws
	 * its rectangle (or nothing, then text with the game's shadow), no picture.
	 */
	public static void targetCard(GuiGraphicsExtractor g, Font font, Look look, TargetCard c, int x, int y, float alpha) {
		boolean plain = look.plain();
		boolean shadow = plain && !look.background();
		// Cryptlight cuts the corners as on every slab; Vigil and Orbit are square; plain looks have their own rectangle.
		if (plain) plainBox(g, look, x, y, c.width(), c.height(), alpha);
		else if (look.flat() || look.square()) fill(g, x, y, x + c.width(), y + c.height(), Theme.fade(look.surface(), alpha));
		else roundedFill(g, x, y, c.width(), c.height(), Theme.fade(look.surface(), alpha));
		if (c.hasPicture()) {
			int px = x + c.pictureX(), py = y + c.pictureY();
			PlayerSkin skin = c.hasFace() ? skins.apply(c.face()) : null;
			if (skin != null) {
				PlayerFaceExtractor.extractRenderState(g, skin, px, py, TargetCard.PICTURE, seen(Theme.fade(0xFFFFFFFF, alpha)));
			} else {
				sigil(g, look, c.sigil(), Sigil.Tone.BASE, px, py, alpha);
			}
		}
		int tx = x + c.textX();
		draw(g, font, c.name(), tx, y + c.nameY(), Theme.fade(look.text(c.nameColour()), alpha), shadow);
		if (c.hasBar()) {
			int by = y + c.barY();
			// The fill at half strength over the track: the number in the middle reads on it and on the track alike.
			int track = Theme.fade(look.colour(ColourRole.TRACK), alpha);
			int filled = Theme.fade(look.paint(c.barColour()), alpha * BAR_FILL);
			DrawGeometry.bar(sink(g), tx, by, c.barWidth(), TargetCard.BAR_HEIGHT, c.fill(), filled, track);
			draw(g, font, c.number(), x + c.numberX(), y + c.numberY(), Theme.fade(look.text(c.numberColour()), alpha), shadow);
		} else if (c.line() != null) {
			draw(g, font, c.line(), tx, y + c.numberY(), Theme.fade(look.text(c.lineColour()), alpha), shadow);
		}
	}

	/** How strong the target card's bar fill is: enough to carry the kind colour, little enough for white digits on it. */
	private static final float BAR_FILL = 0.5f;

	/** Competitive: a flat rectangle, or none and a shadow instead, and the panel's lines. */
	private static void plainPanel(GuiGraphicsExtractor g, Font font, Panel p, int x, int y, float alpha) {
		plainBox(g, p.look(), x, y, p.width(), p.height(), alpha);
		p.texts(plainText(g, font, p.look(), x, y, alpha));
	}

	private static void plainBox(GuiGraphicsExtractor g, Look look, int x, int y, int w, int h, float alpha) {
		if (look.background()) fill(g, x, y, x + w, y + h, Theme.fade(look.surface(), alpha));
	}

	/** Draws what it gets relative to (x, y), with the game's shadow where there is no rectangle behind it. */
	private static PlainText plainText(GuiGraphicsExtractor g, Font font, Look look, int x, int y, float alpha) {
		PLAIN.g = g;
		PLAIN.font = font;
		PLAIN.x = x;
		PLAIN.y = y;
		PLAIN.alpha = alpha;
		PLAIN.shadow = !look.background();
		return PLAIN;
	}

	/** One reused instance, pointed at the panel or toast being drawn. */
	private static final PlainText PLAIN = new PlainText();

	private static final class PlainText implements PlainLayout.TextSink {
		private GuiGraphicsExtractor g;
		private Font font;
		private int x;
		private int y;
		private float alpha;
		private boolean shadow;

		@Override
		public void text(String text, int dx, int dy, int argb) {
			draw(g, font, text, x + dx, y + dy, Theme.fade(argb, alpha), shadow);
		}
	}

	/** The panel's one big number with its shadow, and the unit on the same baseline. */
	private static void hero(GuiGraphicsExtractor g, Font font, Panel p, int x, int y, float alpha) {
		Panel.Row hero = p.hero();
		int top = y + p.heroY();
		Look look = p.look();
		big(g, font, hero.shownValue(), x + p.contentX(), top, Theme.DISPLAY_SCALE, Theme.fade(look.text(hero.shownColour()), alpha),
				alpha);
		if (hero.label() != null) {
			text(g, font, hero.label(), x + p.heroUnitX(), DrawGeometry.heroUnitY(top),
					Theme.fade(look.text(hero.labelColour()), alpha));
		}
	}

	/** Scaled text with a 1-unit {@link Theme#SHADE} shadow; {@code alpha} is the shadow's, {@code colour} has its own. */
	private static void big(GuiGraphicsExtractor g, Font font, String s, int x, int y, float scale, int colour, float alpha) {
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(x, y);
		pose.scale(scale, scale);
		text(g, font, s, 1, 1, Theme.fade(Theme.SHADE, alpha));
		text(g, font, s, 0, 0, colour);
		pose.popMatrix();
	}

	/** Display-size text with its shadow: the wordmark. */
	private static void display(GuiGraphicsExtractor g, Font font, String s, int x, int y, int colour) {
		big(g, font, s, x, y, Theme.DISPLAY_SCALE, colour, 1f);
	}

	/** The brand in the header of slab {@code r}: the mark and, if {@code wordmark}, the name, whose "Kit" starts at {@code kitX}. */
	public static void brand(GuiGraphicsExtractor g, Font font, Rect r, int kitX, boolean wordmark) {
		sigil(g, Look.current(), Sigil.MARK, Sigil.Tone.BASE, r.x() + Brand.MARK_X, r.y() + Brand.MARK_Y, 1f);
		if (!wordmark) return;
		int y = r.y() + Brand.TEXT_Y;
		display(g, font, Brand.DUNGEON, r.x() + Brand.TEXT_X, y, MenuColours.current().textPrimary());
		display(g, font, Brand.KIT, kitX, y, MenuColours.current().accent());
	}

	/** A screen's window: a slab with a 1 px rule under its header at {@code seamY}. */
	public static void window(GuiGraphicsExtractor g, Rect r, int seamY) {
		window(g, r, seamY, MenuColours.current());
	}

	private static void window(GuiGraphicsExtractor g, Rect r, int seamY, MenuColours m) {
		DrawGeometry.slab(sink(g), r.x(), r.y(), r.w(), r.h(), m.raised(), m.border(), m.square());
		DrawGeometry.rule(sink(g), r.x() + 1, r.right() - 1, seamY, m.rule(), m.dotted());
	}

	/** A slab with a 1 px rule down it at {@code seamX}: the HUD editor's header, its title left of the rule. */
	public static void banner(GuiGraphicsExtractor g, Rect r, int seamX) {
		MenuColours m = MenuColours.current();
		slab(g, r, m.raised(), m.border());
		if (seamX < r.right() - 1) fill(g, seamX, r.y() + 2, seamX + 1, r.bottom() - 2, m.rule());
	}

	/** Orbit's stars ({@link Starfield}) over a {@code w}×{@code h} backdrop at {@code alpha}; nothing in another look. */
	public static void stars(GuiGraphicsExtractor g, Look look, int w, int h, float alpha) {
		if (!look.stars()) return;
		starTiles(g, w, h, 0L, opacity >= 1f ? alpha : alpha * opacity);
	}

	/** Hover mark: the accent's 1 px line just inside {@code r}, faded in by {@code glow} 0..1. Nothing outside it. */
	public static void hoverFrame(GuiGraphicsExtractor g, Rect r, float glow) {
		MenuColours m = MenuColours.current();
		DrawGeometry.slab(sink(g), r.x() + 1, r.y() + 1, r.w() - 2, r.h() - 2, 0, Theme.fade(m.accent(), glow), m.square());
	}

	/** Selection mark: four brackets in the accent. */
	public static void brackets(GuiGraphicsExtractor g, Rect r) {
		MenuColours m = MenuColours.current();
		DrawGeometry.brackets(sink(g), r.x(), r.y(), r.w(), r.h(), m.accent(), m.accent());
	}

	/** Accent guide across a screen side that is {@code length} long, at {@code line}: one line, no halo. */
	public static void guide(GuiGraphicsExtractor g, int line, int length, boolean vertical) {
		MenuColours m = MenuColours.current();
		DrawGeometry.guide(sink(g), line, length, vertical, m.accent(), 0);
	}

	/** A slab: {@code fill} inside one {@code border}, corners cut by 1 px. */
	public static void slab(GuiGraphicsExtractor g, Rect r, int fill, int border) {
		DrawGeometry.slab(sink(g), r.x(), r.y(), r.w(), r.h(), fill, border, MenuColours.current().square());
	}

	/** A slab cut into what it lies on (text box, preview plate); named for what it is. */
	public static void inset(GuiGraphicsExtractor g, Rect r, int fill, int border) {
		slab(g, r, fill, border);
	}

	/**
	 * A card has no border (no box inside the window's box). A shut card lies on the window and is parted from the one
	 * above by a 1 px rule in the gap ({@code ruleAbove}: all but the first); an {@code open} one stands on the raised surface, its header over a
	 * 1 px rule at {@code headerBottom}. On or off is said by its switch and its title's colour. {@code hover} (0..1) washes it in the accent.
	 */
	public static void card(GuiGraphicsExtractor g, Rect r, int headerBottom, float hover, boolean open, boolean ruleAbove) {
		MenuColours m = MenuColours.current();
		if (ruleAbove) {
			int y = r.y() - Theme.SECTION_GAP / 2 - 1;
			DrawGeometry.rule(sink(g), r.x(), r.right(), y, m.rule(), m.dotted());
		}
		if (open) slab(g, r, m.raised(), m.raised());
		if (hover > 0f) DrawGeometry.slab(sink(g), r.x(), r.y(), r.w(), r.h(), Theme.fade(m.hover(), hover), Theme.fade(m.hover(), hover),
				m.square());
		int bottom = Math.min(headerBottom, r.bottom()) - 2;
		if (open && headerBottom < r.bottom() - 2) DrawGeometry.rule(sink(g), r.x() + 1, r.right() - 1, bottom, m.rule(), m.dotted());
	}

	/**
	 * A ClickGUI panel (docs/DESIGN.md "ClickGUI", look per theme): {@code box} is the whole panel, the top
	 * {@code headerH} its header with the category's name over a 1 px rule (no sigil). Cryptlight: a raised slab whose border
	 * turns towards the hover border as {@code glow} (0..1, the panel under the mouse). Vigil: the same, square, with the
	 * name in the accent. Competitive: a plain title.
	 */
	public static void clickPanel(GuiGraphicsExtractor g, Font font, Look look, Rect box, int headerH, String title,
			float glow) {
		MenuColours m = MenuColours.current();
		int seam = box.y() + headerH;
		boolean stone = !look.flat() && !look.plain();
		slab(g, box, m.raised(), stone ? Theme.mix(m.border(), m.borderHover(), glow) : m.border());
		if (seam < box.bottom() - 1) {
			DrawGeometry.rule(sink(g), box.x() + 1, box.right() - 1, seam - 1, stone ? m.rule() : m.border(), stone && m.dotted());
		}
		int ty = box.y() + (headerH - Theme.LINE_HEIGHT) / 2 + 1;
		int tx = box.x() + ClickGuiLayout.NAME_X;
		int colour = look.flat() ? m.accent() : m.textPrimary();
		text(g, font, TextFit.ellipsize(title, box.right() - ClickGuiLayout.NAME_PAD - tx, UiDraw::width), tx, ty, colour);
	}

	/**
	 * A ClickGUI module's row: its name and, if it has options, a chevron ({@link Chevron}) at the right. An {@code on} module has
	 * its name in primary text (Competitive: in the accent), an off one recedes to muted. No edge. {@code hot}: under the mouse,
	 * the one wash, and the chevron in primary text (not the accent: accent means on).
	 */
	public static void clickModule(GuiGraphicsExtractor g, Font font, Look look, Rect row, String name, boolean on,
			boolean hasOptions, boolean expanded, boolean hot) {
		MenuColours m = MenuColours.current();
		if (hot) fill(g, row.x() + 1, row.y(), row.right() - 1, row.bottom(), m.hover());
		int ty = row.y() + (row.h() - Theme.LINE_HEIGHT) / 2 + 1;
		int right = row.right() - ClickGuiLayout.NAME_PAD;
		if (hasOptions) {
			right -= ClickGuiLayout.CHEVRON_W;
			Chevron.draw(sink(g), right, ty, expanded, hot ? m.textPrimary() : m.textMuted());
			right -= ClickGuiLayout.CHEVRON_GAP;
		}
		int colour = on ? (look.plain() ? look.text(Theme.ACCENT) : m.textPrimary()) : m.textMuted();
		int tx = row.x() + ClickGuiLayout.NAME_X;
		text(g, font, TextFit.ellipsize(name, right - tx, UiDraw::width), tx, ty, colour);
	}

	/** The chosen one of a list: the hover wash, held (its name is primary text; no edge). */
	public static void chosen(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		fill(g, x, y, x + w, y + h, MenuColours.current().hover());
	}

	/** A pack's own picture of a sigil as a texture, or {@code null}; {@code mc.PackTextures} makes them. */
	@FunctionalInterface
	public interface PackSigils {
		Identifier sigil(String packId, Sigil sigil);
	}

	private static volatile PackSigils packSigils = (id, s) -> null;

	/** Where a pack's sigils come from (the glue sets it once at start). */
	public static void packSigils(PackSigils source) {
		packSigils = java.util.Objects.requireNonNull(source);
	}

	/** A sigil with its top left at (x, y), the built-in picture. */
	public static void sigil(GuiGraphicsExtractor g, Sigil sigil, Sigil.Tone tone, int x, int y, float alpha) {
		builtInSigil(g, SIGILS, sigil, tone, x, y, alpha);
	}

	/**
	 * A sigil in {@code look}: a pack with {@code "icons": "pack"} draws its own picture where it has one, in its own colours
	 * ({@link Sigil.Tone#MUTED}, off, at half strength); else the built-in one in {@code tone}.
	 */
	public static void sigil(GuiGraphicsExtractor g, Look look, Sigil sigil, Sigil.Tone tone, int x, int y, float alpha) {
		if (look.spec().icons() == ThemeSpec.Icons.PACK) {
			Identifier own = packSigils.sigil(look.spec().id(), sigil);
			if (own != null) {
				float a = tone == Sigil.Tone.MUTED ? alpha * 0.5f : alpha;
				g.blit(RenderPipelines.GUI_TEXTURED, own, x, y, 0f, 0f, Theme.SIGIL, Theme.SIGIL, Theme.SIGIL, Theme.SIGIL,
						seen(Theme.fade(0xFFFFFFFF, a)));
				return;
			}
		}
		builtInSigil(g, look.spec().icons() == ThemeSpec.Icons.ORBIT ? ORBIT_SIGILS : SIGILS, sigil, tone, x, y, alpha);
	}

	/** {@code size} px square picture {@code texture}, all of it, with its top left at (x, y). */
	public static void picture(GuiGraphicsExtractor g, Identifier texture, int x, int y, int size, float alpha) {
		g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0f, 0f, size, size, size, size, size, size, seen(Theme.fade(0xFFFFFFFF, alpha)));
	}

	private static void builtInSigil(GuiGraphicsExtractor g, Identifier[][] set, Sigil sigil, Sigil.Tone tone, int x, int y,
			float alpha) {
		g.blit(RenderPipelines.GUI_TEXTURED, set[sigil.ordinal()][tone.ordinal()], x, y, 0f, 0f, Theme.SIGIL,
				Theme.SIGIL, Theme.SIGIL, Theme.SIGIL, seen(Theme.fade(0xFFFFFFFF, alpha)));
	}

	/** Pill with its top-left at (x, y); returns its width so callers can lay pills out in a line. */
	public static int pill(GuiGraphicsExtractor g, Font font, String text, int colour, int x, int y, float alpha) {
		int tw = width(text);
		int w = Pill.width(tw);
		roundedFill(g, x, y, w, Pill.HEIGHT, Theme.fade(Pill.background(colour), alpha));
		text(g, font, text, x + Theme.PILL_PAD_X, y + Pill.TEXT_Y, Theme.fade(colour, alpha));
		return w;
	}

	/** The current alert, centred on {@code centreX} with its title's top at {@code top} ({@link Alerts#top}). */
	public static void alert(GuiGraphicsExtractor g, Font font, Alerts alerts, int centreX, int top, long nowMs) {
		if (!alerts.visible(nowMs)) return;
		float a = alerts.alpha(nowMs);
		if (a <= 0f) return;
		alert(g, font, alerts.title(), alerts.subtitle(), alerts.colour(), centreX, top + alerts.drop(nowMs), Theme.DISPLAY_SCALE, a);
	}

	/**
	 * {@link #alert(GuiGraphicsExtractor, Font, Look, String, String, int, int, int, float, float)} in the chosen look.
	 */
	public static void alert(GuiGraphicsExtractor g, Font font, String title, String subtitle, int colour, int centreX, int top,
			float titleScale, float alpha) {
		alert(g, font, Look.current(), title, subtitle, colour, centreX, top, titleScale, alpha);
	}

	/**
	 * An alert, live or in a preview: {@code title} at {@code titleScale} in its colour and {@code subtitle} ({@code null} for none)
	 * {@link Alerts#SUBTITLE_Y} below in {@link Theme#TEXT_SECONDARY}, nothing else. On a slab look the title has the big
	 * number's shadow in its own colour; on plain lines the game's. Drawn over the world, so the subtitle has vanilla's shadow.
	 */
	public static void alert(GuiGraphicsExtractor g, Font font, Look look, String title, String subtitle, int colour,
			int centreX, int top, float titleScale, float alpha) {
		int titleW = Math.round(width(title) * titleScale);
		int titleY = DrawGeometry.alertTitleY(top, titleScale);
		if (look.plain()) {
			Matrix3x2fStack pose = g.pose();
			pose.pushMatrix();
			pose.translate(centreX - titleW / 2, titleY);
			pose.scale(titleScale, titleScale);
			draw(g, font, title, 0, 0, Theme.fade(look.text(colour), alpha), true);
			pose.popMatrix();
		} else {
			big(g, font, title, centreX - titleW / 2, titleY, titleScale, Theme.fade(look.paint(colour), alpha), alpha);
		}
		if (subtitle != null && !subtitle.isEmpty()) {
			draw(g, font, subtitle, centreX - width(subtitle) / 2, top + Alerts.SUBTITLE_Y,
					Theme.fade(look.text(Theme.TEXT_SECONDARY), alpha), true);
		}
	}

	/**
	 * Visible toasts, each where {@link Toasts#place} put it: a slab and the title in the toast's colour (no edge, no sigil). {@link Toasts#update} first.
	 */
	public static void toasts(GuiGraphicsExtractor g, Font font, Toasts toasts, long nowMs) {
		List<Toasts.Toast> shown = toasts.visible();
		for (int i = 0; i < shown.size(); i++) {
			Toasts.Toast t = shown.get(i);
			float a = toasts.alpha(t, nowMs);
			if (a > 0f) {
				toast(g, font, t.title(), t.body(), t.colour(), t.x() + toasts.slide(t, nowMs), t.y(), t.width(), a);
			}
		}
	}

	/**
	 * One toast card with its top-left at ({@code x}, {@code y}), {@code w} px wide ({@link Toasts#cardWidth(int)}); live
	 * toasts and the settings cards' samples are both drawn here. {@code body} may be {@code null}.
	 */
	public static void toast(GuiGraphicsExtractor g, Font font, String title, String body, int colour, int x,
			int y, int w, float alpha) {
		boolean hasBody = body != null && !body.isEmpty();
		Look look = Look.current();
		if (look.plain()) {
			plainBox(g, look, x, y, w, Toasts.cardHeight(hasBody), alpha);
			PlainLayout.toast(title, body, colour, look, plainText(g, font, look, x, y, alpha));
			return;
		}
		int h = DrawGeometry.toastHeight(hasBody);
		if (look.flat()) {
			// Vigil: the panels' flat surface; the title in the toast's colour says its kind.
			fill(g, x, y, x + w, y + h, Theme.fade(look.surface(), alpha));
		} else {
			DrawGeometry.slab(sink(g), x, y, w, h, Theme.fade(look.colour(ColourRole.RAISED), alpha),
					Theme.fade(look.colour(ColourRole.BORDER), alpha), look.square());
		}
		int ty = y + DrawGeometry.toastTitleY(hasBody);
		text(g, font, title, x + Toasts.TEXT_X, ty, Theme.fade(look.text(colour), alpha));
		if (hasBody) {
			text(g, font, body, x + Toasts.TEXT_X, ty + Theme.LINE_HEIGHT, Theme.fade(look.text(Theme.TEXT_SECONDARY), alpha));
		}
	}

	/**
	 * Text button, shared by every screen: a small slab of the theme's inset ({@link MenuColours}) whose border lightens and which is
	 * washed while {@code hot}, label padded {@link Theme#PAD_X}/{@link Theme#PAD_Y} in {@code colour}.
	 */
	public static void button(GuiGraphicsExtractor g, Font font, Rect r, String label, int colour, boolean hot) {
		button(g, font, r, label, colour, hot, false);
	}

	/**
	 * {@link #button} for something that stays {@code on}: then its border is the accent, whatever the mouse does. An accent
	 * border means on and nothing else (hover only lightens it).
	 */
	public static void button(GuiGraphicsExtractor g, Font font, Rect r, String label, int colour, boolean hot, boolean on) {
		MenuColours m = MenuColours.current();
		slab(g, r, m.inset(), on ? m.accent() : hot ? m.borderHover() : m.border());
		if (hot) fill(g, r.x() + 1, r.y() + 1, r.right() - 1, r.bottom() - 1, m.hover());
		text(g, font, label, r.x() + Theme.PAD_X, r.y() + Theme.PAD_Y + 1, colour);
	}

	/** A button that does nothing now (a card's Reset at its defaults): muted words on the stone, no edge but the rule's, no hover. */
	public static void buttonOff(GuiGraphicsExtractor g, Font font, Rect r, String label) {
		MenuColours m = MenuColours.current();
		slab(g, r, m.inset(), m.rule());
		text(g, font, label, r.x() + Theme.PAD_X, r.y() + Theme.PAD_Y + 1, m.textMuted());
	}

	/** A card's open/shut mark ({@link Chevron}) in its column from {@code x}, on the letters of the line at {@code y}. */
	public static void chevron(GuiGraphicsExtractor g, int x, int y, boolean open, int argb) {
		Chevron.draw(sink(g), x, y, open, argb);
	}

	/** A choice box's ‹ › ({@link CycleMarks}) inside {@code r}, on the letters of the line at {@code y}. */
	public static void cycleMarks(GuiGraphicsExtractor g, Rect r, int y, int argb) {
		CycleMarks.draw(sink(g), r.x(), r.right(), y, argb);
	}

	/** {@link #cycleMarks(GuiGraphicsExtractor, Rect, int, int)} from {@code left} to {@code right} (exclusive), no box. */
	public static void cycleMarks(GuiGraphicsExtractor g, int left, int right, int y, int argb) {
		CycleMarks.draw(sink(g), left, right, y, argb);
	}

	/** An option's reset mark ({@link ResetMark}) centred in its column from {@code x}, on the letters of the line at {@code y}. */
	public static void resetMark(GuiGraphicsExtractor g, int x, int y, int argb) {
		ResetMark.draw(sink(g), x, y, argb);
	}

	/**
	 * Toggle switch in {@code r}: a cut slab that fills with the theme's deep accent as its square knob glides with
	 * {@code pos} (0 off .. 1 on, eased by the caller); the edge is brighter while {@code hot}. The knob's place says on or
	 * off, not only the colour.
	 */
	public static void toggleSwitch(GuiGraphicsExtractor g, Rect r, float pos, boolean hot) {
		MenuColours m = MenuColours.current();
		int border = hot ? Theme.mix(m.borderHover(), m.textPrimary(), pos) : Theme.mix(m.border(), m.accent(), pos);
		inset(g, r, Theme.mix(m.inset(), m.accentDeep(), pos), border);
		int knob = DrawGeometry.knobSize(r);
		int kx = DrawGeometry.knobX(r, pos);
		int ky = r.y() + DrawGeometry.KNOB_INSET;
		fill(g, kx, ky, kx + knob, ky + knob, Theme.mix(m.textMuted(), m.textPrimary(), pos));
	}

	/**
	 * Slider over {@code track} at {@code f} (0..1): a groove cut into the stone, flat deep accent in it up to the knob (none at
	 * 0), and the knob, a narrow slab that is accent while {@code hot}.
	 */
	public static void slider(GuiGraphicsExtractor g, Rect track, float f, boolean hot) {
		Rect groove = DrawGeometry.sliderGroove(track);
		MenuColours m = MenuColours.current();
		inset(g, groove, m.inset(), hot ? m.borderHover() : m.border());
		int kx = DrawGeometry.sliderKnobX(track, f), from = groove.x() + 2;
		int filled = kx + DrawGeometry.SLIDER_KNOB / 2 - from;
		if (filled > 0) fill(g, from, groove.y() + 1, from + filled, groove.bottom() - 1, m.accentDeep());
		DrawGeometry.slab(sink(g), kx, track.y() + 1, DrawGeometry.SLIDER_KNOB, track.h() - 2,
				hot ? m.accent() : m.textPrimary(), m.shade(), m.square());
	}

	/**
	 * Our own tooltip plate (a raised slab, primary text) next to the mouse, flipped to the other side
	 * when it would leave the screen, drawn on a new stratum so it sits above everything drawn before it.
	 */
	public static void tooltip(GuiGraphicsExtractor g, Font font, List<String> lines, int mouseX, int mouseY,
			int screenW, int screenH) {
		if (lines.isEmpty()) return;
		int w = tooltipWidth(lines), h = tooltipHeight(lines);
		tooltipPlate(g, font, lines, DrawGeometry.tooltipX(mouseX, w, screenW), DrawGeometry.tooltipY(mouseY, h, screenH), w, h);
	}

	/**
	 * The same plate for the control at {@code r} that has the keyboard focus: below or above it, never over it, in line with
	 * one of its edges and not past {@code right} (the window's right edge, or the screen's).
	 */
	public static void tooltip(GuiGraphicsExtractor g, Font font, List<String> lines, Rect r, int right, int screenH) {
		if (lines.isEmpty()) return;
		int w = tooltipWidth(lines), h = tooltipHeight(lines);
		tooltipPlate(g, font, lines, DrawGeometry.tooltipX(r, w, right), DrawGeometry.tooltipY(r, h, screenH), w, h);
	}

	private static int tooltipWidth(List<String> lines) {
		int w = 0;
		for (int i = 0; i < lines.size(); i++) w = Math.max(w, width(lines.get(i)));
		return w + Theme.PAD_X * 2;
	}

	private static int tooltipHeight(List<String> lines) {
		return lines.size() * Theme.LINE_HEIGHT + Theme.PAD_Y * 2;
	}

	private static void tooltipPlate(GuiGraphicsExtractor g, Font font, List<String> lines, int x, int y, int w, int h) {
		g.nextStratum();
		MenuColours m = MenuColours.current();
		DrawGeometry.slab(sink(g), x, y, w, h, m.raised(), m.border(), m.square());
		for (int i = 0; i < lines.size(); i++) {
			text(g, font, lines.get(i), x + Theme.PAD_X, y + Theme.PAD_Y + 1 + i * Theme.LINE_HEIGHT, m.textPrimary());
		}
	}

	/** Text on a panel: no shadow (docs/DESIGN.md "Type and spacing"). */
	public static void text(GuiGraphicsExtractor g, Font font, String s, int x, int y, int colour) {
		draw(g, font, s, x, y, colour, false);
	}

	/** Solid fill with the four corner pixels left out (no border). */
	public static void roundedFill(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill) {
		DrawGeometry.roundedFill(sink(g), x, y, w, h, fill);
	}

	/** Container slot mark around the item at (x, y), see {@link SlotHighlight}. */
	public static void slotHighlight(GuiGraphicsExtractor g, Font font, SlotHighlight h, int x, int y) {
		Look look = Look.current();
		DrawGeometry.slotMark(sink(g), x, y, look.labelTint(h.fill()), look.labelTint(h.outline()), look.labelTint(h.line()));
		if (h.label() == null) return;
		roundedFill(g, x, y, SlotHighlight.labelPlateWidth(width(h.label())), SlotHighlight.LABEL_PLATE_HEIGHT,
				MenuColours.current().inset());
		text(g, font, h.label(), x + SlotHighlight.LABEL_PAD, y + SlotHighlight.LABEL_PAD,
				MenuColours.current().textPrimary());
	}

	/**
	 * A terminal board (docs/DESIGN.md "Terminal board"): the frame and header in {@code look}, then every tile with its label.
	 * {@code hover} is the tile under the mouse, or {@code null}.
	 */
	public static void terminalBoard(GuiGraphicsExtractor g, Font font, Look look, Board board, BoardLayout layout,
			Board.Tile hover, BoardView view) {
		MenuColours m = MenuColours.of(look);
		Rect f = layout.frame(), h = layout.header();
		if (look.plain()) {
			if (look.background()) fill(g, f.x(), f.y(), f.right(), f.bottom(), look.surface());
		} else if (look.flat()) {
			DrawGeometry.slab(sink(g), f.x(), f.y(), f.w(), f.h(), m.raised(), m.border(), m.square());
			DrawGeometry.rule(sink(g), f.x() + 1, f.right() - 1, h.bottom() - 1, m.rule(), m.dotted());
		} else {
			window(g, f, h.bottom(), m);
		}
		int pad = BoardLayout.measures(look).pad();
		int textY = h.y() + (h.h() - 8) / 2 + (look.plain() ? 1 : 0);
		int x = f.x() + pad;
		text(g, font, board.heading(), x, textY, BoardPaint.headingColour(look));
		String progress = board.progress();
		if (!progress.isEmpty()) {
			text(g, font, progress, f.right() - pad - width(progress), textY, look.text(Theme.TEXT_SECONDARY));
		}
		boolean big = bigLabels(layout, view.marks());
		trackRail(g, layout, m);
		BoardFeedback feedback = view.feedback();
		for (BoardLayout.Placed p : layout.placed()) {
			Rect r = p.rect();
			Board.Tile shown = BoardPaint.shown(p.tile(), view.marks());
			BoardPaint.TilePaint t = BoardPaint.tile(look, shown, view.hover() && p.tile().equals(hover));
			int slot = p.tile().slot();
			float done = feedback.done(slot, view.now());
			if (done < 1f && feedback.from(slot).isPresent()) {
				Board.Tile before = BoardPaint.shown(BoardPaint.as(p.tile(), p.tile().face(), feedback.from(slot).get()),
						view.marks());
				t = BoardPaint.between(BoardPaint.tile(look, before, false), t, done);
			}
			if (feedback.flashing(slot, view.now())) t = t.flashed(view.flash());
			if (t.glow() != 0) DrawGeometry.slab(sink(g), r.x() - 1, r.y() - 1, r.w() + 2, r.h() + 2, 0, t.glow(), m.square());
			DrawGeometry.slab(sink(g), r.x(), r.y(), r.w(), r.h(), t.fill(), t.edge(), m.square());
			if (t.label().isEmpty()) continue;
			int w = width(t.label());
			if (big) {
				Matrix3x2fStack pose = g.pose();
				pose.pushMatrix();
				// A glyph is a pixel narrower than its advance and 7 px tall: centre what is seen.
				pose.translate(r.x() + (r.w() - 2 * w + 2) / 2, r.y() + (r.h() - 14) / 2);
				pose.scale(2f, 2f);
				text(g, font, t.label(), 0, 0, t.labelColour());
				pose.popMatrix();
			} else {
				text(g, font, t.label(), r.x() + (r.w() - w + 1) / 2, r.y() + (r.h() - 7) / 2, t.labelColour());
			}
		}
	}

	private static BoardLayout labelsMeasuredFor;
	private static boolean labelsMeasuredWithMarks, labelsBig;

	/**
	 * One size for every label on the board: big only if the widest fits, so "4" and "14" never differ. Measured once per
	 * layout, which is new whenever the board changes.
	 */
	private static boolean bigLabels(BoardLayout layout, boolean marks) {
		if (layout == labelsMeasuredFor && marks == labelsMeasuredWithMarks) return labelsBig;
		int widest = 0;
		for (BoardLayout.Placed p : layout.placed()) {
			widest = Math.max(widest, width(BoardPaint.label(BoardPaint.shown(p.tile(), marks))));
		}
		labelsMeasuredFor = layout;
		labelsMeasuredWithMarks = marks;
		labelsBig = BoardPaint.bigLabel(layout.tile(), widest);
		return labelsBig;
	}

	/**
	 * The on-time terminal's live lane as a track: a 2 px rail through the middle of its cells, seen in the gaps between
	 * them, from the first cell to the last. Nothing on any other board.
	 */
	private static void trackRail(GuiGraphicsExtractor g, BoardLayout layout, MenuColours m) {
		int left = Integer.MAX_VALUE, right = Integer.MIN_VALUE, mid = 0;
		for (BoardLayout.Placed p : layout.placed()) {
			Board.Tile t = p.tile();
			if (t.face() != Board.Face.LANE || t.status() == Board.Status.DONE || t.status() == Board.Status.IDLE) continue;
			left = Math.min(left, p.rect().x());
			right = Math.max(right, p.rect().right());
			mid = p.rect().y() + p.rect().h() / 2;
		}
		if (left < right) fill(g, left, mid - 1, right, mid + 1, m.borderHover());
	}

	/**
	 * A small plate in the theme under a few lines of text that stand on the world (the practice board's footer): the inset
	 * with the border in a slab theme, the surface in a lines theme.
	 */
	public static void plate(GuiGraphicsExtractor g, Look look, int x, int y, int w, int h) {
		if (look.plain()) {
			fill(g, x, y, x + w, y + h, look.surface());
			return;
		}
		MenuColours m = MenuColours.of(look);
		DrawGeometry.slab(sink(g), x, y, w, h, m.inset() | 0xFF000000, m.border(), m.square());
	}

	/** Full-height 1px vertical line at {@code x}. */
	public static void vLine(GuiGraphicsExtractor g, int x, int height, int colour) {
		fill(g, x, 0, x + 1, height, colour);
	}

	/** Full-width 1px horizontal line at {@code y}. */
	public static void hLine(GuiGraphicsExtractor g, int y, int width, int colour) {
		fill(g, 0, y, width, y + 1, colour);
	}

	/** Panel drawn with its top-left at (x, y) and scaled by {@code scale} around that corner. */
	public static void scaledPanel(GuiGraphicsExtractor g, Font font, Panel p, int x, int y, float scale, float alpha) {
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(x, y);
		pose.scale(scale, scale);
		panel(g, font, p, 0, 0, alpha);
		pose.popMatrix();
	}
}
