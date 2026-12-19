package dev.dungeonkit.mc;

import com.mojang.blaze3d.platform.InputConstants;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.hud.HudScale;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.hud.Snapper;
import dev.dungeonkit.ui.Brand;
import dev.dungeonkit.ui.Entrance;
import dev.dungeonkit.ui.Pill;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.MenuColours;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.draw.UiDraw;
import dev.dungeonkit.ui.hud.ButtonBar;
import dev.dungeonkit.ui.hud.EditorChrome;
import dev.dungeonkit.ui.hud.HudEditor;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudRegistry;
import dev.dungeonkit.ui.hud.HudScene;
import java.util.List;
import java.util.function.ToIntFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/**
 * {@code /dk gui}: the HUD editor (docs/DESIGN.md "Screens"). A 50% scrim over the world, every element of the scene in its Preview state;
 * hover shows a lit frame and a name tag, the selection has brackets, drag moves (snapping to screen edges, the centre and
 * other elements, with accent guides; Shift turns snapping off), scroll scales 0.5–2.0× in steps that stay sharp (shown as a pill), right click or S sets it small (its header line alone, a pill too). Buttons: Reset
 * element, Reset all, Scene, Grid, Done. All of it works by keyboard too ({@link EditorKeys}).
 * Positions are saved once, when the screen closes. All logic is in {@link HudEditor} and {@link EditorChrome}; this class
 * only feeds them input and draws.
 */
public final class HudEditorScreen extends Screen implements LeavingScreen.Fading {
	private static final int RESET_ELEMENT = HudEditor.BUTTON_RESET_ELEMENT;
	private static final int SCENE = HudEditor.BUTTON_SCENE;
	private static final int GRID = HudEditor.BUTTON_GRID;
	private static final int DONE = HudEditor.BUTTON_DONE;
	private static final String OFF = "Off";
	/** The pill of an element set small (its header line alone). */
	private static final String SMALL = "Small";
	/** Disabled elements are shown at this opacity. */
	private static final float OFF_ALPHA = 0.4f;

	private final Config config;
	private final HudEditor editor;
	/** Screen to go back to on close (the config screen when opened from there), or {@code null}. */
	private final Screen parent;
	private final EditorChrome chrome;
	private final Entrance entrance;
	private final ButtonBar buttons = HudEditor.buttonBar();
	private final ToIntFunction<String> textWidth = UiDraw::width;
	private float pillScale = Float.NaN;
	private String pillText = "";
	/** Enter is still down from the press before: holding it presses once. */
	private boolean enterHeld;

	public HudEditorScreen(HudRegistry registry, Config config, UiPrefs prefs) {
		this(registry, config, prefs, null);
	}

	public HudEditorScreen(HudRegistry registry, Config config, UiPrefs prefs, Screen parent) {
		super(Component.literal("DungeonKit HUD editor"));
		this.config = config;
		this.parent = parent;
		this.editor = new HudEditor(registry.all(), config.hud());
		this.chrome = new EditorChrome(prefs, textWidth);
		this.entrance = new Entrance(prefs);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		UiDraw.fill(g, 0, 0, width, height, Theme.fade(MenuColours.current().scrim(), entrance.progress(Util.getMillis())));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		long now = Util.getMillis();
		sync();
		List<HudElement> elements = editor.shown();
		editor.hover(mouseX, mouseY);

		if (editor.grid()) {
			for (int x = HudEditor.GRID; x < width; x += HudEditor.GRID) UiDraw.vLine(g, x, height, MenuColours.current().gridLine());
			for (int y = HudEditor.GRID; y < height; y += HudEditor.GRID) UiDraw.hLine(g, y, width, MenuColours.current().gridLine());
		}

		// Behind the panels and the header, so that no line runs through their text.
		Snapper.Snap snap = editor.snap();
		if (snap != null) {
			if (snap.hasGuideX()) UiDraw.guide(g, Math.clamp(snap.guideX(), 0, width - 1), height, true);
			if (snap.hasGuideY()) UiDraw.guide(g, Math.clamp(snap.guideY(), 0, height - 1), width, false);
		}

		// The panels don't take part in the entrance: they are where they will be in the game.
		for (HudElement e : elements) {
			Rect r = editor.rect(e.id());
			UiDraw.scaledPanel(g, font, editor.panel(e), r.x(), r.y(), editor.drawScale(e.id()), e.enabled() ? 1f : OFF_ALPHA);
		}

		float open = entrance.progress(now);
		String empty = editor.emptyNote();
		if (empty != null) drawEmpty(g, empty, open);
		drawHeader(g, open, chrome.aside(editor, now), now);
		layoutButtons();
		boolean onButton = editor.focusedButton() != HudEditor.NO_BUTTON;
		if (!onButton) drawMarks(g, elements, now);
		drawButtons(g, mouseX, mouseY, open);
		if (onButton) drawMarks(g, elements, now);
		drawTooltip(g, mouseX, mouseY);
	}

	/** Nothing is drawn: one quiet line, centred above the crosshair, says why, opening with the screen. */
	private void drawEmpty(GuiGraphicsExtractor g, String line, float open) {
		UiDraw.opacity(open);
		try {
			// A third of the way down, not on the crosshair in the middle.
			UiDraw.text(g, font, line, (width - UiDraw.width(line)) / 2, height / 3, MenuColours.current().textSecondary());
		} finally {
			UiDraw.opacity(1f);
		}
	}

	/** The lit frame of the hovered element, the brackets of the focused button or the selected element, the name tag. */
	private void drawMarks(GuiGraphicsExtractor g, List<HudElement> elements, long now) {
		String hovered = editor.hovered(), selected = editor.selected(), tagged = editor.tagged();
		int button = editor.focusedButton();
		float glow = chrome.hoverGlow(hovered, now);
		if (hovered != null) UiDraw.hoverFrame(g, chrome.hoverFrame(editor.rect(hovered)), glow);
		Rect brackets = button != HudEditor.NO_BUTTON ? chrome.selectionFrame(button, buttons.rect(button), now)
				: chrome.selectionFrame(selected, selected == null ? null : editor.rect(selected), now);
		if (brackets != null) UiDraw.brackets(g, brackets);
		if (tagged == null) return;
		for (int i = 0; i < elements.size(); i++) {
			HudElement e = elements.get(i);
			if (e.id().equals(tagged)) nameTag(g, e, editor.rect(tagged));
		}
	}

	/**
	 * Feeds the editor the current screen size, HUD scale and element sizes. Called each frame and before each input,
	 * so a resize between frames (GUI scale change, window resize) never handles input against the old size.
	 */
	private void sync() {
		chrome.layout(width, height);
		editor.frame(width, height, HudRenderer.globalScale(config), HudRenderer.guiScale());
		editor.measure();
	}

	/** A small slab with the element's sigil and name, "Off" when the feature is disabled, the scale, and "Small" when set small. */
	private void nameTag(GuiGraphicsExtractor g, HudElement e, Rect element) {
		String scale = scaleLabel(editor.scale(e.id()));
		int nameW = UiDraw.width(e.name());
		int offW = e.enabled() ? 0 : Pill.width(UiDraw.width(OFF)) + Theme.PAD_Y;
		boolean small = editor.isSmall(e.id());
		int scaleW = Pill.width(UiDraw.width(scale)) + Theme.PAD_Y;
		int smallW = small ? Pill.width(UiDraw.width(SMALL)) + Theme.PAD_Y : 0;
		int w = EditorChrome.TAG_TEXT_X + nameW + Theme.PAD_X + offW + scaleW + smallW;
		Rect t = chrome.tag(element, w);
		UiDraw.slab(g, t, MenuColours.current().raised(), MenuColours.current().border());
		UiDraw.sigil(g, Look.current(), e.preview().sigil(), e.enabled() ? Sigil.Tone.BASE : Sigil.Tone.MUTED, t.x() + 1, t.y() + 1, 1f);
		int x = t.x() + EditorChrome.TAG_TEXT_X;
		UiDraw.text(g, font, e.name(), x, t.y() + Theme.PAD_Y + 1, MenuColours.current().textPrimary());
		x += nameW + Theme.PAD_X;
		if (!e.enabled()) UiDraw.pill(g, font, OFF, MenuColours.current().textMuted(), x, t.y() + Theme.PAD_Y, 1f);
		UiDraw.pill(g, font, scale, MenuColours.current().accent(), x + offW, t.y() + Theme.PAD_Y, 1f);
		if (small) UiDraw.pill(g, font, SMALL, MenuColours.current().textSecondary(), x + offW + scaleW, t.y() + Theme.PAD_Y, 1f);
	}

	/** Cached "1.0×", so an idle frame builds no string. */
	private String scaleLabel(float scale) {
		if (scale != pillScale) {
			pillScale = scale;
			pillText = HudScale.label(scale);
		}
		return pillText;
	}

	/** The header, as far {@code open} as the screen is; it steps {@code aside} for the element under it. */
	private void drawHeader(GuiGraphicsExtractor g, float open, boolean aside, long now) {
		g.pose().pushMatrix();
		g.pose().translate(0, Entrance.offset(open));
		UiDraw.opacity(open * chrome.headerAlpha(aside, now));
		try {
			drawHeader(g);
		} finally {
			UiDraw.opacity(1f);
			g.pose().popMatrix();
		}
	}

	private void drawButtons(GuiGraphicsExtractor g, int mouseX, int mouseY, float open) {
		g.pose().pushMatrix();
		g.pose().translate(0, Entrance.offset(open));
		UiDraw.opacity(open);
		try {
			drawButtons(g, mouseX, mouseY);
		} finally {
			UiDraw.opacity(1f);
			g.pose().popMatrix();
		}
	}

	private void drawHeader(GuiGraphicsExtractor g) {
		Rect h = chrome.header();
		UiDraw.banner(g, h, chrome.seamX());
		UiDraw.brand(g, font, h, chrome.kitX(), chrome.wordmark());
		if (!chrome.hintShown()) return;
		List<String> hints = EditorChrome.hints(editor.keysLead());
		for (int i = 0; i < hints.size(); i++) {
			UiDraw.text(g, font, hints.get(i), chrome.hintX(), chrome.hintY(i), MenuColours.current().textSecondary());
		}
	}

	/** The row stands under the header while an element is where it would be (so that element stays reachable). */
	private void layoutButtons() {
		buttons.say(SCENE, editor.scene().ordinal());
		buttons.room(width - EditorChrome.MARGIN * 2);
		buttons.measure(textWidth);
		int bottom = editor.buttonRowBottom(buttons.slabWidth(), ButtonBar.SLAB_HEIGHT, EditorChrome.MARGIN,
				EditorChrome.MARGIN + Brand.HEIGHT);
		buttons.layout(textWidth, width / 2, bottom - ButtonBar.SLAB_PAD);
	}

	private void drawButtons(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		UiDraw.slab(g, buttons.slab(), MenuColours.current().raised(), MenuColours.current().border());
		int hot = buttons.hit(mouseX, mouseY);
		for (int i = 0; i < buttons.size(); i++) {
			boolean enabled = i != RESET_ELEMENT || editor.selected() != null;
			int colour = !enabled ? MenuColours.current().textMuted() : i == DONE ? MenuColours.current().accent() : MenuColours.current().textPrimary();
			boolean on = i == GRID && editor.grid() || i == SCENE && editor.scene() != HudScene.ALL;
			UiDraw.button(g, font, buttons.rect(i), buttons.label(i), colour, enabled && i == hot, on);
		}
	}

	/** Of the focused button while the keys lead, otherwise of the one under the mouse; none during a drag. */
	private void drawTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		if (editor.dragging() != null) return;
		boolean hasSelection = editor.selected() != null;
		int focused = editor.focusedButton();
		if (editor.keysLead()) {
			if (focused != HudEditor.NO_BUTTON) {
				UiDraw.tooltip(g, font, HudEditor.buttonTooltip(focused, hasSelection, editor.scene()), buttons.rect(focused), width, height);
			}
			return;
		}
		int hot = buttons.hit(mouseX, mouseY);
		if (hot >= 0) UiDraw.tooltip(g, font, HudEditor.buttonTooltip(hot, hasSelection, editor.scene()), mouseX, mouseY, width, height);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		EditorKeys.Action action = EditorKeys.action(event);
		if (action == EditorKeys.Action.NONE) return super.keyPressed(event);
		sync();
		boolean fast = event.hasShiftDown();
		switch (action) {
			case NEXT -> editor.selectNext(1);
			case PREVIOUS -> editor.selectNext(-1);
			case LEFT -> editor.arrow(-1, 0, fast);
			case RIGHT -> editor.arrow(1, 0, fast);
			case UP -> editor.arrow(0, -1, fast);
			case DOWN -> editor.arrow(0, 1, fast);
			case LARGER -> editor.scaleSelected(1);
			case SMALLER -> editor.scaleSelected(-1);
			case SMALL_FORM -> editor.toggleSelectedSmall();
			case UNDO -> editor.undo();
			case REDO -> editor.redo();
			case ENTER -> {
				if (enterHeld) return true;
				enterHeld = true;
				if (editor.pressButton(editor.enter())) onClose();
			}
			case NONE -> { }
		}
		return true;
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		if (event.isConfirmation()) enterHeld = false;
		return super.keyReleased(event);
	}

	@Override
	public void added() {
		super.added();
		enterHeld = EditorKeys.enterDown();
	}

	@Override
	public void mouseMoved(double x, double y) {
		editor.mouseMoved();
		super.mouseMoved(x, y);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		sync();
		if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			return editor.toggleSmallAt(event.x(), event.y()) || super.mouseClicked(event, doubleClick);
		}
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);
		int b = buttons.hit(event.x(), event.y());
		if (b >= 0) {
			if (editor.clickButton(b)) onClose();
			return true;
		}
		editor.press(event.x(), event.y());
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (editor.dragging() == null) return super.mouseDragged(event, dx, dy);
		sync();
		// Live Shift state: the event's modifiers are from when the button went down.
		editor.drag(event.x(), event.y(), !minecraft.hasShiftDown());
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (editor.dragging() != null) {
			editor.release();
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		sync();
		return editor.scroll(x, y, scrollY) || super.mouseScrolled(x, y, scrollX, scrollY);
	}

	/** Done / Escape: back to the screen that opened the editor, if any. */
	@Override
	public void onClose() {
		if (parent != null) {
			minecraft.gui.setScreen(parent);
			return;
		}
		super.onClose();
		entrance.leave(Util.getMillis());
		LeavingScreen.show(this);
	}

	@Override
	public boolean gone(long nowMs) {
		return entrance.gone(nowMs);
	}

	/** Its scrim must not dim the panels, which were in front of it. */
	@Override
	public boolean underPanels() {
		return true;
	}

	/** Only the editor's own things: the panels are the live ones again. */
	@Override
	public void extractLeaving(GuiGraphicsExtractor g) {
		long now = Util.getMillis();
		extractBackground(g, NOWHERE, NOWHERE, 0f);
		float open = entrance.progress(now);
		drawHeader(g, open, false, now);
		if (buttons.slab() != null) drawButtons(g, NOWHERE, NOWHERE, open);
	}

	/** Saves once on close (Done, Escape, or anything else replacing the screen). */
	@Override
	public void removed() {
		editor.release();
		config.hud().apply(editor.changes());
		super.removed();
	}
}
