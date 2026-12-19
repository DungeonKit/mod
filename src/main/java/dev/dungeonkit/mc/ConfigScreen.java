package dev.dungeonkit.mc;

import com.mojang.blaze3d.platform.InputConstants;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.Entrance;
import dev.dungeonkit.ui.SelectionFrame;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.SlotHighlight;
import dev.dungeonkit.ui.MenuColours;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.core.alerts.SoundOut;
import dev.dungeonkit.ui.config.AlertPreview;
import dev.dungeonkit.ui.config.AlertSample;
import dev.dungeonkit.ui.config.Card;
import dev.dungeonkit.ui.config.ListClip;
import dev.dungeonkit.ui.config.ConfigLayout;
import dev.dungeonkit.ui.config.ConfigScreenModel;
import dev.dungeonkit.ui.config.ConfigScreenModel.Hit;
import dev.dungeonkit.ui.config.ConfigScreenModel.Kind;
import dev.dungeonkit.ui.config.OptionRow;
import dev.dungeonkit.ui.config.SidebarEntry;
import dev.dungeonkit.ui.config.BoardSample;
import dev.dungeonkit.ui.config.SlotPreview;
import dev.dungeonkit.ui.terminal.BoardFeedback;
import dev.dungeonkit.ui.terminal.BoardLayout;
import dev.dungeonkit.ui.terminal.BoardView;
import dev.dungeonkit.ui.config.SlotSample;
import dev.dungeonkit.ui.config.ThemePicker;
import dev.dungeonkit.ui.config.ToastSample;
import dev.dungeonkit.ui.draw.UiDraw;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudRegistry;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;

/**
 * {@code /dk}: the config screen (docs/DESIGN.md "Screens"). Sidebar of categories, search box (typing anywhere filters), feature
 * cards with an animated switch, expandable options, a live Preview of the feature's HUD element and HUD editor / Reset
 * buttons. Changes apply at once and save automatically (slider drags save once, on release). All layout and rules are
 * in {@link ConfigScreenModel}; this class only draws what it reports and forwards input.
 */
public final class ConfigScreen extends Screen implements LeavingScreen.Fading {
	/** Disabled features' previews are drawn at this opacity (same as the HUD editor). */
	private static final float OFF_ALPHA = 0.4f;
	/** Colour swatch size: a small cut stone, with 6 rows of the pure colour between its light and its shade. */
	private static final int SWATCH = 10;

	private final Config config;
	private final HudRegistry hud;
	private final ConfigScreenModel model;
	private final UiPrefs prefs;
	private final Entrance entrance;
	private final SelectionFrame brackets;
	private boolean leaving;
	/** One item per id for the slot previews, built the first time it is drawn. */
	private final Map<String, ItemStack> previewItems = new HashMap<>();
	/** The board preview's feedback: never fed, so tiles are drawn as they are. */
	private final BoardFeedback boardFeedback = new BoardFeedback();

	/**
	 * @param alerts each feature's alert preview by feature id
	 * @param toasts each feature's toast preview by feature id
	 * @param slots each feature's slot preview by feature id
	 * @param sound where "Test sound" plays (the same player as live alerts, so its once-a-second limit is shared)
	 */
	public ConfigScreen(Config config, HudRegistry hud, UiPrefs prefs, Map<String, AlertPreview> alerts,
			Map<String, Supplier<ToastSample>> toasts, Map<String, Supplier<List<SlotSample>>> slots, SoundOut sound) {
		super(Component.literal("DungeonKit settings"));
		this.config = config;
		this.hud = hud;
		this.prefs = prefs;
		this.entrance = new Entrance(prefs);
		this.brackets = new SelectionFrame(prefs);
		Map<String, HudElement> byFeature = new HashMap<>();
		for (HudElement e : hud.all()) byFeature.put(e.id(), e);
		this.model = new ConfigScreenModel(config, byFeature, alerts, toasts, slots, sound, UiDraw::width, prefs)
				.clock(Util::getMillis);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		float in = entrance.progress(Util.getMillis());
		UiDraw.fill(g, 0, 0, width, height, Theme.fade(MenuColours.current().scrim(), in));
		UiDraw.stars(g, Look.current(), width, height, in);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		long now = Util.getMillis();
		model.guiScale(HudRenderer.guiScale());
		model.layout(width, height);
		float open = entrance.progress(now);
		g.pose().pushMatrix();
		g.pose().translate(0, Entrance.offset(open));
		UiDraw.opacity(open);
		try {
			drawWindow(g, mouseX, mouseY, now);
		} finally {
			UiDraw.opacity(1f);
			g.pose().popMatrix();
		}
	}

	private void drawWindow(GuiGraphicsExtractor g, int mouseX, int mouseY, long now) {
		Hit hover = model.hit(mouseX, mouseY);
		Rect w = model.window();
		UiDraw.window(g, w, model.seamY());
		UiDraw.brand(g, font, w, model.brandKitX(), true);
		drawSearch(g, hover);

		int footer = model.footerSeamY(), side = w.x() + ConfigLayout.SIDEBAR_WIDTH;
		UiDraw.fill(g, side, model.seamY() + 1, side + 1, footer, Theme.SHADE);
		UiDraw.fill(g, w.x() + 1, footer, w.right() - 1, footer + 1, Theme.SHADE);
		drawSidebar(g, hover, now);

		Rect list = model.list();
		Rect clip = ListClip.rect(list);
		g.enableScissor(clip.x(), clip.y(), clip.right(), clip.bottom());
		for (Card c : model.cards()) {
			if (!ListClip.shows(c.box(), list)) continue;
			float hot = c.hover(hover.card() == c, now);
			drawCard(g, c, hover, hot, now, c != model.cards().getFirst());
		}
		g.disableScissor();
		drawScrollbar(g, list);

		String empty = model.emptyMessage();
		if (empty != null) {
			UiDraw.text(g, font, empty, list.centreX() - UiDraw.width(empty) / 2, list.y() + Theme.SECTION_GAP * 2,
					MenuColours.current().textMuted());
		}

		button(g, model.editHudButton(), ConfigScreenModel.EDIT_HUD, MenuColours.current().textPrimary(), hover.kind() == Kind.EDIT_HUD);
		button(g, model.doneButton(), ConfigScreenModel.DONE, MenuColours.current().accent(), hover.kind() == Kind.DONE);

		drawFocus(g, list, now);
		drawTooltip(g, mouseX, mouseY);
	}

	/** Brackets round what has the keyboard focus; in the list they are cut off where it ends. */
	private void drawFocus(GuiGraphicsExtractor g, Rect list, long now) {
		Rect r = model.focusRect();
		Rect frame = brackets.at(r == null ? null : model.focus(), r, width, height, now);
		if (frame == null) return;
		boolean inList = model.focus().card() != null;
		int out = SelectionFrame.OUT;
		if (inList) g.enableScissor(list.x() - out, list.y() - out, list.right() + out, list.bottom() + out);
		UiDraw.brackets(g, frame);
		if (inList) g.disableScissor();
	}

	private void drawSearch(GuiGraphicsExtractor g, Hit hover) {
		Rect s = model.search();
		if (s.w() == 0) return; // the window is too narrow for it
		boolean active = model.searching();
		MenuColours m = MenuColours.current();
		int border = active ? m.accent() : hover.kind() == Kind.SEARCH ? m.borderHover() : m.border();
		UiDraw.inset(g, s, m.inset(), border);
		Rect room = model.searchText();
		int ty = room.y() + Theme.PAD_Y + 1;
		g.enableScissor(room.x(), room.y(), room.right(), room.bottom());
		if (active) {
			UiDraw.text(g, font, model.query(), room.x() - model.searchShift(), ty, MenuColours.current().textPrimary());
			int cx = room.x() + model.searchCaretLine();
			UiDraw.fill(g, cx, ty - 1, cx + 1, ty + Theme.LINE_HEIGHT - 1, MenuColours.current().accent());
		} else {
			UiDraw.text(g, font, ConfigScreenModel.SEARCH_PLACEHOLDER, room.x(), ty, MenuColours.current().textMuted());
		}
		g.disableScissor();
		if (active) {
			int colour = hover.kind() == Kind.SEARCH_CLEAR ? MenuColours.current().accent() : MenuColours.current().textSecondary();
			UiDraw.text(g, font, ConfigScreenModel.CLEAR, model.searchClear().x() + Theme.PAD_X, ty, colour);
		}
	}

	private void drawSidebar(GuiGraphicsExtractor g, Hit hover, long now) {
		List<SidebarEntry> entries = model.sidebar();
		if (model.highlightShown()) {
			Rect first = entries.get(0).rect();
			UiDraw.chosen(g, first.x(), model.highlightY(now), first.w(), first.h());
		}
		for (int i = 0; i < entries.size(); i++) {
			SidebarEntry e = entries.get(i);
			Rect r = e.rect();
			boolean selected = model.isSelected(e);
			boolean hot = hover.kind() == Kind.SIDEBAR && hover.entry() == e;
			UiDraw.sigil(g, Look.current(), e.sigil(), selected ? Sigil.Tone.BASE : Sigil.Tone.MUTED, r.x() + ConfigLayout.ENTRY_SIGIL_X,
					r.y() + 1, 1f);
			int colour = selected || hot ? MenuColours.current().textPrimary() : e.count() == 0 ? MenuColours.current().textMuted() : MenuColours.current().textSecondary();
			UiDraw.text(g, font, e.label(), r.x() + ConfigLayout.ENTRY_TEXT_X, r.y() + (r.h() - Theme.LINE_HEIGHT) / 2 + 1,
					colour);
		}
	}

	private void drawCard(GuiGraphicsExtractor g, Card c, Hit hover, float hot, long now, boolean ruleAbove) {
		Rect b = c.box();
		boolean hotCard = hover.card() == c;
		float lit = c.lit(now);
		UiDraw.card(g, b, c.headerBottom(), hot, c.expanded(), ruleAbove);
		UiDraw.text(g, font, c.shownTitle(), c.titleX(), c.headerY(), Theme.mix(MenuColours.current().textSecondary(), MenuColours.current().textPrimary(), lit));
		boolean headerHot = hotCard && hover.kind() == Kind.CARD_HEADER;
		UiDraw.chevron(g, c.chevronX(), c.headerY(), c.expanded(),
				headerHot ? MenuColours.current().textPrimary() : MenuColours.current().textSecondary());
		if (c.toggle() != null) {
			UiDraw.toggleSwitch(g, c.toggle(), c.switchPosition(now), hotCard && hover.kind() == Kind.TOGGLE);
		}
		List<String> desc = c.descLines();
		int descColour = Theme.mix(MenuColours.current().textMuted(), MenuColours.current().textSecondary(), lit);
		for (int i = 0; i < desc.size(); i++) {
			UiDraw.text(g, font, desc.get(i), c.titleX(), c.descY() + i * Theme.LINE_HEIGHT, descColour);
		}
		if (!c.contentShown()) return;
		// Opening or closing: everything below the description is cut off at the card's current bottom edge.
		if (c.clipping()) g.enableScissor(b.x(), b.y(), b.right(), b.bottom() - 1);
		drawContent(g, c, hover, hotCard, now);
		if (c.clipping()) g.disableScissor();
	}

	private void drawContent(GuiGraphicsExtractor g, Card c, Hit hover, boolean hotCard, long now) {
		int cx = c.box().x() + Theme.PAD_X;
		for (OptionRow r : c.rows()) drawOption(g, c, r, hover, now);

		HudElement element = c.element();
		if (c.previewLabelY() >= 0 && (c.preview() != null || c.alertPreview() != null || c.toastPreview() != null)) {
			UiDraw.text(g, font, ConfigScreenModel.PREVIEW_LABEL, cx, c.previewLabelY(), MenuColours.current().textMuted());
		}
		if (c.preview() != null && element != null) {
			Rect p = c.preview();
			float alpha = element.enabled() ? 1f : OFF_ALPHA;
			UiDraw.scaledPanel(g, font, element.preview(), p.x(), p.y(), c.previewScale(), alpha);
			HudElement.AltPreview alt = c.altPreview() == null ? null : element.altPreview();
			if (alt != null) {
				Rect a = c.altPreview();
				UiDraw.text(g, font, c.altCaption(), a.x(), c.altCaptionY(), MenuColours.current().textSecondary());
				UiDraw.scaledPanel(g, font, alt.panel(), a.x(), a.y(), c.altPreviewScale(), alpha);
			}
		}
		if (c.moveHud() != null) {
			button(g, c.moveHud(), ConfigScreenModel.MOVE_HUD, MenuColours.current().textPrimary(),
					hotCard && hover.kind() == Kind.MOVE_HUD);
		}
		drawAlertPreview(g, c, now);
		Rect toast = c.toastPreview();
		if (toast != null) {
			ToastSample t = c.toastSample();
			UiDraw.toast(g, font, t.title(), t.body(), t.colour(), toast.x(), toast.y(), toast.w(),
					c.feature() == null || c.feature().enabled() ? 1f : OFF_ALPHA);
		}
		List<SlotPreview> slots = c.slotPreviews();
		for (int i = 0; i < slots.size(); i++) drawSlotPreview(g, slots.get(i), c.feature().enabled(), now);
		if (model.isDefault(c)) UiDraw.buttonOff(g, font, c.reset(), ConfigScreenModel.RESET);
		else button(g, c.reset(), ConfigScreenModel.RESET, MenuColours.current().textPrimary(), hotCard && hover.kind() == Kind.FEATURE_RESET);
		if (c.testSound() != null) {
			if (!model.canTestSound(c)) UiDraw.buttonOff(g, font, c.testSound(), ConfigScreenModel.TEST_SOUND);
			else button(g, c.testSound(), ConfigScreenModel.TEST_SOUND, MenuColours.current().textPrimary(),
					hotCard && hover.kind() == Kind.TEST_SOUND);
		}
	}

	/** The card's centred alert on a scrim plate (the world behind a live alert), dimmed while the feature is off. */
	private void drawAlertPreview(GuiGraphicsExtractor g, Card c, long now) {
		Rect r = c.alertPreview();
		AlertSample a = c.alertSample();
		if (r == null || a == null) return;
		UiDraw.inset(g, r, Theme.SCRIM, MenuColours.current().border());
		float alpha = c.alertAlpha(now) * (c.feature() == null || c.feature().enabled() ? 1f : OFF_ALPHA);
		g.enableScissor(r.x() + 1, r.y() + 1, r.right() - 1, r.bottom() - 1); // it comes in from above the plate
		UiDraw.alert(g, font, a.title(), c.alertSubtitle(), a.colour(), r.centreX(),
				c.alertTop() + c.alertDrop(now), c.alertTitleScale(), alpha);
		g.disableScissor();
	}

	/**
	 * A captioned piece of a container GUI with the feature's marks over the items, as in the real one. Items can't be
	 * drawn translucent, so while the feature is off a scrim over the plate dims them.
	 */
	private void drawSlotPreview(GuiGraphicsExtractor g, SlotPreview p, boolean enabled, long now) {
		Rect r = p.plate();
		SlotSample s = p.sample();
		UiDraw.text(g, font, p.caption(), r.x(), p.captionY(), MenuColours.current().textSecondary());
		if (p.board() != null) {
			drawBoardPreview(g, s.board(), p.board(), enabled, now);
			return;
		}
		UiDraw.inset(g, r, Theme.SCRIM, MenuColours.current().border());
		List<SlotSample.Cell> cells = s.cells();
		for (int i = 0; i < cells.size(); i++) {
			SlotSample.Cell cell = cells.get(i);
			int x = p.itemX(i), y = p.itemY(i);
			UiDraw.fill(g, x, y, x + SlotHighlight.ITEM, y + SlotHighlight.ITEM, Theme.TRACK);
			ItemStack stack = previewItems.computeIfAbsent(cell.itemId(), ConfigScreen::previewItem);
			if (leaving) continue; // items can't fade: they go first
			g.fakeItem(stack, x, y);
			g.itemDecorations(font, stack, x, y, cell.count());
		}
		List<SlotHighlight> marks = s.marks();
		for (int i = 0; i < marks.size(); i++) {
			SlotHighlight h = marks.get(i);
			UiDraw.slotHighlight(g, font, h, p.itemX(h.slot()), p.itemY(h.slot()));
		}
		if (!enabled) UiDraw.roundedFill(g, r.x() + 1, r.y() + 1, r.w() - 2, r.h() - 2, Theme.SCRIM);
	}

	/**
	 * The terminal board as the custom GUI draws it, in the current look with the card's options (no hover, no feedback:
	 * nothing is clicked here), under a scrim while the feature is off. Items are never drawn on a board, so it can fade.
	 */
	private void drawBoardPreview(GuiGraphicsExtractor g, BoardSample s, BoardLayout layout, boolean enabled, long now) {
		Look look = Look.current();
		BoardView view = new BoardView(s.marks(), false, boardFeedback, now, look.paint(Theme.DANGER));
		UiDraw.terminalBoard(g, font, look, s.board(), layout, null, view);
		Rect r = layout.frame();
		if (!enabled) UiDraw.roundedFill(g, r.x() + 1, r.y() + 1, r.w() - 2, r.h() - 2, Theme.SCRIM);
	}

	/** The item for a registry id; an unknown id gives the registry's default (air), which draws nothing. */
	private static ItemStack previewItem(String id) {
		return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)));
	}

	private void drawOption(GuiGraphicsExtractor g, Card c, OptionRow r, Hit hover, long now) {
		int ty = r.y() + (ConfigLayout.OPTION_HEIGHT - Theme.LINE_HEIGHT) / 2 + 1;
		UiDraw.text(g, font, r.label(), c.box().x() + Theme.PAD_X, ty, MenuColours.current().textSecondary());
		boolean hot = hover.row() == r && hover.kind() == Kind.OPTION;
		Rect ctl = r.control();
		if (r.picker() != null) drawThemes(g, r.picker());
		else switch (r.spec()) {
			case OptionSpec.BoolOption b -> {
				UiDraw.toggleSwitch(g, r.switchRect(), r.switchPosition(now), hot);
			}
			case OptionSpec.IntOption i -> {
				Rect t = r.track();
				float f = ConfigScreenModel.sliderFraction(i, c.options().integer(i.key()));
				UiDraw.slider(g, t, f, hot || model.sliding() == r);
				valueWithUnit(g, r, ctl.right(), ty);
			}
			case OptionSpec.EnumOption<?> e -> {
				MenuColours m = MenuColours.current();
				// Hover lightens the edge and washes the box, like a button: the accent edge means on.
				UiDraw.inset(g, ctl, m.inset(), hot ? m.borderHover() : m.border());
				if (hot) UiDraw.fill(g, ctl.x() + 1, ctl.y() + 1, ctl.right() - 1, ctl.bottom() - 1, m.hover());
				// ‹ › say it turns over on a click; every value fits between them (CycleMarksTest).
				UiDraw.cycleMarks(g, ctl, ty, hot ? m.textPrimary() : m.textSecondary());
				String v = r.valueText();
				UiDraw.text(g, font, v, ctl.centreX() - UiDraw.width(v) / 2, ty, m.textPrimary());
			}
			case OptionSpec.ThemeOption t -> { } // always a picker
			case OptionSpec.ColourOption col -> {
				String v = r.valueText();
				int vx = ctl.right() - UiDraw.width(v);
				UiDraw.text(g, font, v, vx, ty, hot ? MenuColours.current().textPrimary() : MenuColours.current().textSecondary());
				int sx = vx - Theme.DOT_GAP - SWATCH;
				int sy = r.y() + (ConfigLayout.OPTION_HEIGHT - SWATCH) / 2;
				UiDraw.slab(g, new Rect(sx, sy, SWATCH, SWATCH), c.options().integer(col.key()),
						hot ? MenuColours.current().accent() : MenuColours.current().border());
			}
		}
		if (!c.options().isDefault(r.spec().key())) {
			boolean resetHot = hover.row() == r && hover.kind() == Kind.OPTION_RESET;
			Rect rr = r.reset();
			// Whole pixels, not the font's speck; primary under the mouse, not the accent: accent means on.
			UiDraw.resetMark(g, rr.x(), ty, resetHot ? MenuColours.current().textPrimary() : MenuColours.current().textMuted());
		}
	}

	/**
	 * The themes to pick from: a name over a plate with the sample panel and alert, no box round the two.
	 * The chosen one has its name in {@code text.primary} and the accent border on its plate; the hovered one a lighter border.
	 */
	private void drawThemes(GuiGraphicsExtractor g, ThemePicker picker) {
		List<ThemePicker.Sample> samples = picker.samples();
		MenuColours m = MenuColours.current();
		for (int i = 0; i < samples.size(); i++) {
			ThemePicker.Sample s = samples.get(i);
			boolean chosen = picker.isChosen(s), hot = model.hoveredTheme() == s;
			Identifier icon = s.icon() ? PackTextures.icon(s.id()) : null;
			if (icon != null) UiDraw.picture(g, icon, s.iconX(), s.iconY(), ThemePicker.ICON, 1f);
			UiDraw.text(g, font, s.shownName(), s.textX(), s.nameY(),
					chosen || hot ? MenuColours.current().textPrimary() : s.usable() ? MenuColours.current().textSecondary() : MenuColours.current().textMuted());
			if (s.note() != null) {
				UiDraw.text(g, font, s.note(), s.textX(), s.noteY(), s.usable() ? Theme.WARNING : MenuColours.current().textMuted());
			}
			UiDraw.inset(g, s.plate(), Theme.SAMPLE_WORLD, chosen ? m.accent() : hot ? m.borderHover() : m.border());
			if (!s.usable()) {
				int ly = s.plate().y() + 4;
				for (String line : s.reasonLines()) {
					UiDraw.text(g, font, line, s.plate().x() + 4, ly, MenuColours.current().textMuted());
					ly += 10;
				}
				continue;
			}
			UiDraw.scaledPanel(g, font, s.panel(), s.panelX(), s.panelY(), s.panelScale(), 1f);
			AlertSample a = s.alert();
			UiDraw.alert(g, font, s.look(), a.title(), s.alertSubtitle(), a.colour(), s.plate().centreX(), s.alertTop(),
					s.titleScale(), 1f);
		}
	}

	/** Value right-aligned at {@code right} in primary, its unit after it in muted (docs/DESIGN.md "Type and spacing"). */
	private void valueWithUnit(GuiGraphicsExtractor g, OptionRow r, int right, int y) {
		String unit = r.spec().unit();
		int unitW = unit.isEmpty() ? 0 : UiDraw.width(unit);
		if (unitW > 0) UiDraw.text(g, font, unit, right - unitW, y, MenuColours.current().textMuted());
		String v = r.valueText();
		UiDraw.text(g, font, v, right - unitW - UiDraw.width(v), y, MenuColours.current().textPrimary());
	}

	private void button(GuiGraphicsExtractor g, Rect r, String label, int colour, boolean hot) {
		UiDraw.button(g, font, r, label, colour, hot);
	}

	private void drawScrollbar(GuiGraphicsExtractor g, Rect list) {
		Rect thumb = model.scrollThumb();
		if (thumb == null) return;
		UiDraw.fill(g, thumb.x(), list.y(), thumb.right(), list.bottom(), Theme.TRACK);
		UiDraw.fill(g, thumb.x(), thumb.y(), thumb.right(), thumb.bottom(), MenuColours.current().textMuted());
	}

	/** Our own tooltip plate, on top of everything, kept on screen (none while a slider moves or the screen closes). */
	private void drawTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		if (model.sliding() != null || leaving) return;
		if (model.keysLead()) {
			if (model.focusRect() != null) UiDraw.tooltip(g, font, model.focusTooltip(), model.focusRect(), model.window().right(), height);
			return;
		}
		UiDraw.tooltip(g, font, model.tooltip(mouseX, mouseY), mouseX, mouseY, width, height);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		boolean left = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
		boolean right = event.button() == InputConstants.MOUSE_BUTTON_RIGHT;
		if (!left && !right) return super.mouseClicked(event, doubleClick);
		run(model.press(event.x(), event.y(), right));
		return true;
	}

	private void run(ConfigScreenModel.Action action) {
		switch (action) {
			case OPEN_HUD_EDITOR -> minecraft.gui.setScreen(new HudEditorScreen(hud, config, prefs, this));
			case CLOSE -> onClose();
			case NONE -> { }
		}
	}

	@Override
	public void mouseMoved(double x, double y) {
		model.mouseMoved();
		super.mouseMoved(x, y);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (model.sliding() == null) return super.mouseDragged(event, dx, dy);
		model.drag(event.x());
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (model.sliding() != null) {
			model.release();
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		return model.scrollBy(scrollY) || super.mouseScrolled(x, y, scrollX, scrollY);
	}

	/** Typing anywhere goes into the search box ("filters cards as you type"). */
	@Override
	public boolean charTyped(CharacterEvent event) {
		return model.type(event.codepoint()) || super.charTyped(event);
	}

	/** Keys nobody here uses ({@link ConfigKeys}) are vanilla's. */
	@Override
	public boolean keyPressed(KeyEvent event) {
		ConfigScreenModel.Action action = ConfigKeys.press(model, event, () -> minecraft.keyboardHandler.getClipboard());
		if (action == null) return super.keyPressed(event);
		run(action);
		return true;
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		model.keyReleased();
		if (event.isConfirmation()) model.enterHeld(false);
		return super.keyReleased(event);
	}

	/** Closed by the player: the game has the input back at once, what is left of the screen fades out over it. */
	@Override
	public void onClose() {
		super.onClose();
		leaving = true;
		entrance.leave(Util.getMillis());
		LeavingScreen.show(this);
	}

	@Override
	public boolean gone(long nowMs) {
		return entrance.gone(nowMs);
	}

	/** The panels were behind it while it was open. */
	@Override
	public boolean underPanels() {
		return false;
	}

	@Override
	public void extractLeaving(GuiGraphicsExtractor g) {
		extractBackground(g, NOWHERE, NOWHERE, 0f);
		extractRenderState(g, NOWHERE, NOWHERE, 0f);
	}

	/** Shown, also when the HUD editor gives it back. */
	@Override
	public void added() {
		super.added();
		model.enterHeld(EditorKeys.enterDown()); // let go in the HUD editor, or held since its Done
		model.open();
	}

	/** Ends a slider drag (saving it) when the screen goes away for any reason. */
	@Override
	public void removed() {
		model.close();
		super.removed();
	}
}
