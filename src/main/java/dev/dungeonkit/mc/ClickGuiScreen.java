package dev.dungeonkit.mc;

import com.mojang.blaze3d.platform.InputConstants;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.theme.ThemeSpec;
import dev.dungeonkit.feature.clickgui.ClickGuiSettings;
import dev.dungeonkit.ui.Entrance;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.MenuColours;
import dev.dungeonkit.ui.SelectionFrame;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.clickgui.ClickGuiLayout;
import dev.dungeonkit.ui.clickgui.ClickGuiModel;
import dev.dungeonkit.ui.clickgui.ClickGuiModel.Hit;
import dev.dungeonkit.ui.clickgui.ClickGuiModel.Kind;
import dev.dungeonkit.ui.clickgui.ClickModule;
import dev.dungeonkit.ui.clickgui.ClickPanel;
import dev.dungeonkit.ui.clickgui.SavedPlaces;
import dev.dungeonkit.ui.config.ConfigScreenModel;
import dev.dungeonkit.ui.config.OptionEdits;
import dev.dungeonkit.ui.config.OptionRow;
import dev.dungeonkit.ui.config.TextFit;
import dev.dungeonkit.ui.draw.CycleMarks;
import dev.dungeonkit.ui.draw.UiDraw;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;

/**
 * {@code /dk clickgui}: the settings as draggable category panels (docs/DESIGN.md "ClickGUI"), the second front end
 * over the same {@link Config} as {@link ConfigScreen}. Rules and layout are {@link ClickGuiModel}; option edits go
 * through {@link OptionEdits}, as in the classic screen. This class only draws what the model reports, in the
 * current {@link Look} and {@link MenuColours}, and forwards input. Not a pause screen.
 */
public final class ClickGuiScreen extends Screen {
	/** Colour swatch of a colour option. */
	private static final int SWATCH = ClickGuiLayout.SWATCH;

	/** The soft click of a switch ("Click sound"): the game's button click, quiet and a little high. */
	private static final float CLICK_PITCH = 1.4f;
	private static final float CLICK_VOLUME = 0.3f;

	private final ClickGuiModel model;
	/** Each choice's slot width ({@link #choiceWidth}). */
	private final Map<OptionSpec<?>, Integer> choiceWidths = new IdentityHashMap<>();
	private final ClickGuiSettings settings;
	private final Runnable openClassic;
	private final Runnable openHudEditor;
	private final Entrance entrance;
	/** Brackets round what has the keyboard focus, as in the classic screen. */
	private final SelectionFrame brackets;
	/** The tooltip's lines for {@link #tipFor}, wrapped once, not per frame. */
	private Object tipFor;
	private List<String> tip = List.of();

	/**
	 * @param openClassic   opens the classic settings screen (the "Classic" button)
	 * @param openHudEditor opens the HUD editor (the "HUD editor" button)
	 */
	public ClickGuiScreen(Config config, UiPrefs prefs, ClickGuiSettings settings, Runnable openClassic,
			Runnable openHudEditor) {
		super(Component.literal("DungeonKit ClickGUI"));
		this.model = new ClickGuiModel(config, prefs, UiDraw::width);
		this.settings = settings;
		this.openClassic = openClassic;
		this.openHudEditor = openHudEditor;
		this.entrance = new Entrance(prefs);
		this.brackets = new SelectionFrame(prefs);
		if (settings.remember()) model.restore(ClickGuiPlacesFile.get().saved());
	}

	/** For the game test: the model the screen draws. */
	public ClickGuiModel model() {
		return model;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** Blur (not in Competitive) and the scrim behind the panels. */
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		Look look = Look.current();
		if (!look.plain() && settings.blur() && minecraft.level != null) extractBlurredBackground(g);
		UiDraw.fill(g, 0, 0, width, height, Theme.fade(MenuColours.current().scrim(), open(look)));
		UiDraw.stars(g, look, width, height, open(look));
	}

	private float open(Look look) {
		return look.motion() && settings.animations() ? entrance.progress(Util.getMillis()) : 1f;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		Look look = Look.current();
		model.guiScale(HudRenderer.guiScale());
		// Modules and folds ease in every look with any motion (Vigil too); only Competitive (none) snaps.
		model.now(Util.getMillis(), look.spec().motion() != ThemeSpec.Motion.NONE && settings.animations());
		model.layout(width, height);
		float open = open(look);
		Hit hover = model.hit(mouseX, mouseY);
		g.pose().pushMatrix();
		g.pose().translate(0, Entrance.offset(open));
		UiDraw.opacity(open);
		try {
			// The panels come in with the screen (its fade and 2 px rise), all at once: no cascade.
			for (ClickPanel p : model.drawOrder()) {
				if (model.shows(p)) drawPanel(g, look, p, hover);
			}
			if (model.noMatch()) {
				String note = model.noMatchText(width - 2 * ClickGuiLayout.MARGIN - 2 * Theme.PAD_X, UiDraw::width);
				int noteW = UiDraw.width(note);
				Rect plate = ClickGuiLayout.noMatchPlate(width, height, noteW);
				UiDraw.plate(g, look, plate.x(), plate.y(), plate.w(), plate.h());
				UiDraw.text(g, font, note, (width - noteW) / 2, ClickGuiLayout.noMatchY(height, Theme.LINE_HEIGHT),
						MenuColours.current().textSecondary());
			}
			drawSearch(g, hover);
			drawButtons(g, hover);
			drawFocus(g);
		} finally {
			UiDraw.opacity(1f);
			g.pose().popMatrix();
		}
		drawTooltip(g, hover, mouseX, mouseY);
	}

	/** Brackets round what has the keyboard focus; on a panel they are cut off at its edges (a row may be scrolled away). */
	private void drawFocus(GuiGraphicsExtractor g) {
		Rect r = model.focusRect();
		Hit focus = model.focus();
		Rect frame = brackets.at(r == null ? null : focus, r, width, height, Util.getMillis());
		if (frame == null) return;
		ClickPanel p = focus.panel();
		if (p != null) {
			Rect box = p.box();
			g.enableScissor(box.x(), box.y(), box.right(), box.bottom());
		}
		UiDraw.brackets(g, frame);
		if (p != null) g.disableScissor();
	}

	private void drawPanel(GuiGraphicsExtractor g, Look look, ClickPanel p, Hit hover) {
		Rect box = p.box();
		boolean under = settings.glow() && (hover.panel() == p || model.dragging() == p);
		UiDraw.clickPanel(g, font, look, box, ClickGuiLayout.HEADER_H, p.title(), under ? 1f : 0f);
		Rect body = p.body();
		if (body.h() <= 0) return;
		g.enableScissor(body.x(), body.y(), body.right(), body.bottom());
		// Rows are placed by walking down once, as ClickPanel.moduleRow/optionRow do for one row (asking those per row
		// would walk from the top each time).
		int top = body.y() - p.scroll();
		for (ClickModule m : p.shown()) {
			int rowY = top;
			int bottom = rowY + m.height();
			top = bottom;
			if (rowY >= body.bottom()) break;
			if (bottom <= body.y()) continue;
			Rect row = new Rect(box.x(), rowY, box.w(), ClickGuiLayout.MODULE_H);
			boolean hot = hover.module() == m && hover.kind() == Kind.MODULE;
			UiDraw.clickModule(g, font, look, row, m.title(), m.on(), !m.rows().isEmpty(), m.expanded(), hot);
			if (!m.showsRows()) continue;
			MenuColours colours = MenuColours.current();
			UiDraw.fill(g, row.x() + 1, row.bottom(), row.right() - 1, bottom, colours.inset());
			// While it opens or closes only the uncovered part of the rows shows: clip to the eased height (vanilla
			// scissors nest by intersection and follow the pose), and skip the rows wholly below it.
			g.enableScissor(row.x(), row.bottom(), row.right(), bottom);
			int rowTop = row.bottom();
			for (OptionRow r : m.rows()) {
				if (rowTop >= bottom) break;
				int h = ClickGuiLayout.rowHeight(r.spec());
				drawOption(g, new Rect(box.x(), rowTop, box.w(), h), m, r, hover);
				rowTop += h;
			}
			g.disableScissor();
		}
		g.disableScissor();
		drawScrollbar(g, p, body);
	}

	/** {@link ClickGuiLayout#choiceWidth}, kept per option once worked out (a choice's values don't change; a theme's name does). */
	private int choiceWidth(OptionRow r) {
		if (!(r.spec() instanceof OptionSpec.EnumOption<?>)) return UiDraw.width(r.valueText());
		Integer w = choiceWidths.get(r.spec());
		if (w == null) {
			w = ClickGuiLayout.choiceWidth(r.spec(), r.valueText(), UiDraw::width);
			choiceWidths.put(r.spec(), w);
		}
		return w;
	}

	private void drawOption(GuiGraphicsExtractor g, Rect row, ClickModule m, OptionRow r, Hit hover) {
		MenuColours colours = MenuColours.current();
		boolean hot = hover.row() == r && hover.kind() == Kind.OPTION;
		int ty = row.y() + (ClickGuiLayout.OPTION_H - Theme.LINE_HEIGHT) / 2 + 1;
		int labelX = row.x() + ClickGuiLayout.INDENT;
		int right = row.right() - ClickGuiLayout.PAD;
		if (m.changed(r)) {
			boolean resetHot = hover.row() == r && hover.kind() == Kind.OPTION_RESET;
			// Whole pixels, as in the classic screen; primary under the mouse, not the accent: accent means on.
			UiDraw.resetMark(g, ClickGuiLayout.reset(row).x(), ty, resetHot ? colours.textPrimary() : colours.textMuted());
		}
		int labelRight;
		switch (r.spec()) {
			case OptionSpec.BoolOption b -> {
				Rect sw = ClickGuiLayout.switchBox(row);
				UiDraw.toggleSwitch(g, sw, r.switchPosition(Util.getMillis()), hot);
				labelRight = sw.x() - ClickGuiLayout.CONTROL_GAP;
			}
			case OptionSpec.IntOption i -> {
				String unit = r.spec().unit();
				int unitW = unit.isEmpty() ? 0 : UiDraw.width(unit);
				String v = r.valueText();
				int vx = right - unitW - UiDraw.width(v);
				UiDraw.text(g, font, v, vx, ty, MenuColours.current().textPrimary());
				if (unitW > 0) UiDraw.text(g, font, unit, right - unitW, ty, MenuColours.current().textMuted());
				labelRight = vx - ClickGuiLayout.LABEL_GAP;
				float f = OptionEdits.sliderFraction(i, m.options().integer(i.key()));
				UiDraw.slider(g, ClickGuiLayout.track(row), f, hot || model.sliding() == r);
			}
			case OptionSpec.ColourOption col -> {
				Rect sw = new Rect(right - SWATCH, row.y() + (ClickGuiLayout.OPTION_H - SWATCH) / 2, SWATCH, SWATCH);
				UiDraw.slab(g, sw, m.options().integer(col.key()), hot ? colours.accent() : colours.border());
				labelRight = sw.x() - ClickGuiLayout.CONTROL_GAP;
			}
			default -> {
				// A choice: its value centred in a slot as wide as its widest value, between ‹ › that say a click turns it
				// over (as the classic screen's box); the marks take the hover, the value stays primary.
				int slot = choiceWidth(r);
				int room = ClickGuiLayout.valueRoom(UiDraw.width(r.spec().name()), slot, right - labelX - ClickGuiLayout.CYCLE);
				String v = TextFit.ellipsize(r.valueText(), room, UiDraw::width);
				int slotRight = right - CycleMarks.WIDTH - CycleMarks.GAP;
				int slotLeft = slotRight - room;
				UiDraw.text(g, font, v, slotLeft + (room - UiDraw.width(v) + 1) / 2, ty, colours.textPrimary());
				int marksLeft = slotLeft - ClickGuiLayout.CYCLE_LEFT;
				UiDraw.cycleMarks(g, marksLeft - CycleMarks.INSET, right + CycleMarks.INSET, ty, hot ? colours.textPrimary() : colours.textSecondary());
				labelRight = marksLeft - ClickGuiLayout.LABEL_GAP;
			}
		}
		String label = TextFit.ellipsize(r.spec().name(), labelRight - labelX, UiDraw::width);
		UiDraw.text(g, font, label, labelX, ty, hot ? MenuColours.current().textPrimary() : MenuColours.current().textSecondary());
	}

	/** "Reset" (while a panel is moved or folded), "Classic" and "HUD editor" on the search's line. */
	private void drawButtons(GuiGraphicsExtractor g, Hit hover) {
		for (Kind k : ClickGuiModel.BUTTONS) {
			Rect b = model.button(k);
			if (b == null) continue;
			String label = switch (k) {
				case CLASSIC -> "Classic";
				case HUD_EDITOR -> "HUD editor";
				default -> "Reset";
			};
			// Centred, with at least PILL_PAD_X on each side: the label never touches the edge at any scale.
			String shown = TextFit.ellipsize(label, b.w() - 2 * Theme.PILL_PAD_X, UiDraw::width);
			UiDraw.button(g, font, b, "", MenuColours.current().textPrimary(), hover.kind() == k);
			UiDraw.text(g, font, shown, b.x() + (b.w() - UiDraw.width(shown)) / 2, b.y() + Theme.PAD_Y + 1, MenuColours.current().textPrimary());
		}
	}

	/** A thin thumb at the panel's right edge while its modules scroll. */
	private void drawScrollbar(GuiGraphicsExtractor g, ClickPanel p, Rect body) {
		int max = p.maxScroll();
		if (max <= 0) return;
		int content = p.contentHeight();
		int h = Math.max(8, body.h() * body.h() / content);
		int y = body.y() + (body.h() - h) * p.scroll() / max;
		int x = body.right() - 2;
		UiDraw.fill(g, x, body.y(), x + 1, body.bottom(), Theme.TRACK);
		UiDraw.fill(g, x, y, x + 1, y + h, MenuColours.current().textMuted());
	}

	private void drawSearch(GuiGraphicsExtractor g, Hit hover) {
		Rect s = model.search();
		if (s.w() <= 2 * Theme.PAD_X) return;
		boolean active = model.searching();
		MenuColours m = MenuColours.current();
		int border = active ? m.accent() : hover.kind() == Kind.SEARCH ? m.borderHover() : m.border();
		UiDraw.inset(g, s, m.inset(), border);
		// No sigil: the box says "Search" (icons only where they name something you scan for).
		int tx = s.x() + Theme.PAD_X;
		int ty = s.y() + (s.h() - Theme.LINE_HEIGHT) / 2 + 1;
		int room = s.right() - 4 - tx;
		if (active) {
			// The end of a long query shows: cut from the left (worked out once per query and room, not per frame).
			String shown = model.queryShown(room, UiDraw::width);
			UiDraw.text(g, font, shown, tx, ty, MenuColours.current().textPrimary());
			int cx = tx + UiDraw.width(shown) + 1;
			UiDraw.fill(g, cx, ty - 1, cx + 1, ty + Theme.LINE_HEIGHT - 1, m.accent());
		} else {
			UiDraw.text(g, font, TextFit.ellipsize(ConfigScreenModel.SEARCH_PLACEHOLDER, room, UiDraw::width), tx, ty,
					MenuColours.current().textMuted());
		}
	}

	/** The description of the module or option under the mouse; none while something is dragged. */
	private void drawTooltip(GuiGraphicsExtractor g, Hit hover, int mouseX, int mouseY) {
		if (model.sliding() != null && !model.keysLead() || model.dragging() != null) return;
		Rect focusRect = model.keysLead() ? model.focusRect() : null;
		if (focusRect != null) hover = model.focus();
		Object key = hover.row() != null ? hover.row() : hover.kind() == Kind.MODULE ? hover.module() : null;
		if (key == null) return;
		if (key != tipFor) {
			tipFor = key;
			String text = hover.row() != null ? hover.row().spec().description() : hover.module().description();
			tip = text == null || text.isBlank() ? List.of() : TextFit.wrap(text, ConfigScreenModel.TOOLTIP_WIDTH, UiDraw::width);
		}
		if (tip.isEmpty()) return;
		// Led by the keys, the tooltip stands beside the brackets, never over them (docs/DESIGN.md "Controls").
		if (focusRect != null) UiDraw.tooltip(g, font, tip, focusRect, width, height);
		else UiDraw.tooltip(g, font, tip, mouseX, mouseY, width, height);
	}

	// Input

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int button = switch (event.button()) {
			case InputConstants.MOUSE_BUTTON_LEFT -> ClickGuiModel.LEFT;
			case InputConstants.MOUSE_BUTTON_RIGHT -> ClickGuiModel.RIGHT;
			default -> -1;
		};
		if (button < 0) return super.mouseClicked(event, doubleClick);
		Hit h = model.hit(event.x(), event.y());
		model.press(event.x(), event.y(), button);
		if (button == ClickGuiModel.LEFT) pressed(h);
		return true;
	}

	/** After a left click or Enter on {@code h}: the click of a switch, and the screens the buttons open. */
	private void pressed(Hit h) {
		boolean switched = h.kind() == Kind.MODULE && h.module().switchable()
				|| h.kind() == Kind.OPTION && h.row().spec() instanceof OptionSpec.BoolOption;
		if (switched) click();
		if (h.kind() == Kind.CLASSIC) openClassic.run();
		if (h.kind() == Kind.HUD_EDITOR) openHudEditor.run();
	}

	private void click() {
		if (!settings.sounds()) return;
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), CLICK_PITCH,
				CLICK_VOLUME));
	}

	@Override
	public void mouseMoved(double x, double y) {
		model.mouseMoved();
		super.mouseMoved(x, y);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (model.sliding() == null && model.dragging() == null) return super.mouseDragged(event, dx, dy);
		model.drag(event.x(), event.y());
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		model.release();
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		return model.scroll(x, y, scrollY) || super.mouseScrolled(x, y, scrollX, scrollY);
	}

	/** Typing anywhere goes into the search. */
	@Override
	public boolean charTyped(CharacterEvent event) {
		return model.type(event.codepoint()) || super.charTyped(event);
	}

	/**
	 * Tab and Shift+Tab move the keyboard focus, Up and Down past option rows; Enter does what a left click does (a header
	 * folds), Left and Right fold, open or step an option (Ctrl: a tenth of a slider). Esc first empties the search, then
	 * closes; Backspace and paste edit the search.
	 */
	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isCycleFocus()) {
			model.focusNext(event.hasShiftDown() ? -1 : 1);
			return true;
		}
		if (event.isUp() || event.isDown()) {
			model.focusHead(event.isUp() ? -1 : 1);
			return true;
		}
		if (event.isConfirmation()) {
			Hit h = model.enterPressed();
			if (h != null) {
				pressed(h);
				return true;
			}
		}
		if ((event.isLeft() || event.isRight()) && model.adjust(event.isLeft() ? -1 : 1, event.hasControlDown())) {
			Hit f = model.focus();
			if (f.kind() == Kind.OPTION && f.row().spec() instanceof OptionSpec.BoolOption) click();
			return true;
		}
		if (event.key() == InputConstants.KEY_ESCAPE && model.clearSearch()) return true;
		if (event.isPaste() && model.paste(minecraft.keyboardHandler.getClipboard())) return true;
		if (event.key() == InputConstants.KEY_BACKSPACE && model.backspace(event.hasControlDown())) return true;
		return super.keyPressed(event);
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		model.keyReleased();
		if (event.isConfirmation()) model.enterReleased();
		return super.keyReleased(event);
	}

	@Override
	public void added() {
		super.added();
		entrance.progress(Util.getMillis());
	}

	/** Ends a slider drag (saving it) when the screen goes away for any reason. */
	@Override
	public void removed() {
		model.close();
		ClickGuiPlacesFile.get().save(settings.remember() ? SavedPlaces.of(model) : SavedPlaces.NONE);
		super.removed();
	}
}
