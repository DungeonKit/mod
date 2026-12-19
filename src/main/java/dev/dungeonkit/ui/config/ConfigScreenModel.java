package dev.dungeonkit.ui.config;

import dev.dungeonkit.core.theme.ThemeRegistry;
import dev.dungeonkit.core.alerts.AlertSounds;
import dev.dungeonkit.core.alerts.SoundOut;
import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.hud.HudScale;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.FontVersion;
import dev.dungeonkit.ui.SelectionFrame;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.Tween;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.hud.HudElement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * State and rules of the config screen (docs/DESIGN.md "Screens"), without any drawing (where things go is {@link ConfigLayout}): a sidebar of categories ("All"
 * plus every {@link Category}), a search box that filters as you type, and a scrolling list of feature cards (name,
 * description, toggle switch, expandable options, live Preview of the feature's HUD element, centred alert or slot marks,
 * HUD editor, Reset and, for features with an alert sound, Test sound). The
 * global options live on a "General settings" card in General. Every edit applies to the {@link Config} at once; a
 * slider drag is wrapped in a {@link Config#beginBatch() batch} so the file is written once, on release.
 *
 * <p>The screen calls {@link #layout} each frame (cheap: it only recomputes when something changed), draws what the
 * getters report, and forwards mouse and key input. All coordinates are GUI pixels on the screen.
 */
public final class ConfigScreenModel {
	/** What a mouse position is over. */
	public enum Kind {
		NONE, SIDEBAR, SEARCH, SEARCH_CLEAR, CARD_HEADER, TOGGLE, OPTION, OPTION_RESET, FEATURE_RESET, MOVE_HUD,
		TEST_SOUND, EDIT_HUD, DONE, CARD
	}

	/** What the screen should do after a click. */
	public enum Action {
		NONE, OPEN_HUD_EDITOR, CLOSE
	}

	/** Pixels per scroll-wheel notch. */
	public static final int SCROLL_STEP = 20;
	public static final int MAX_QUERY = 32;
	/** Tooltip text width before wrapping. */
	public static final int TOOLTIP_WIDTH = 180;

	public static final String ALL = "All";
	public static final String SEARCH_PLACEHOLDER = "Search settings";
	public static final String CLEAR = "×";
	public static final String PREVIEW_LABEL = "Preview";
	public static final String MOVE_HUD = "HUD editor";
	public static final String RESET = "Reset";
	public static final String TEST_SOUND = "Test sound";
	public static final String EDIT_HUD = "HUD editor";
	public static final String DONE = "Done";
	public static final String GLOBAL_ID = "*global";
	static final String GLOBAL_TITLE = Config.GLOBAL_NAME;

	/** Colours a colour option cycles through (left click forward, right click back). */
	public static final List<Integer> PALETTE = OptionEdits.PALETTE;

	private final Config config;
	/** One object, so that {@link #close} can take it back. */
	private final Runnable onConfigChange = this::changed;
	private boolean listening;
	private final ToIntFunction<String> textWidth;
	private final ConfigLayout layout;
	private final UiPrefs prefs;
	private final SoundOut sound;
	/** Every card, globals first, then features by category and registration order. */
	private final List<Card> allCards = new ArrayList<>();
	private final List<SidebarEntry> sidebar = new ArrayList<>();
	private final Set<String> expanded = new HashSet<>();

	private final SearchField field = new SearchField(MAX_QUERY);
	/**
	 * Goes up on anything that can change what is under the mouse or what a tooltip says: a relayout, any config change
	 * (listener), a press, a slider drag. The hit and tooltip caches are keyed on it.
	 */
	private int version;

	private Category category;
	private int scroll;
	/** The scroll the cards' boxes were last laid out at. */
	private int laidScroll;
	private final ScrollAnchor anchor = new ScrollAnchor();
	private final SliderGrip<Card> grip;

	private final ConfigFocus focus = new ConfigFocus();
	private Rect focusRect;
	/** The list still has to scroll to the focus: at the next layout, and until no card opens or closes any more. */
	private boolean reveal;
	/** A key was used after the mouse last moved, so the tooltip is the focus's. */
	private boolean keysLead;
	private boolean enterHeld;
	private boolean dirty = true;
	/**
	 * Frame clock for the card open/close ease (docs/DESIGN.md "Motion"); {@code null} = cards open and close in one step (tests,
	 * until the screen sets it). Read once per {@link #layout}.
	 */
	private LongSupplier clock;
	private long now;
	/** Real pixels per GUI pixel: decides where "HUD scale" stops. */
	private int guiScale = 1;

	private List<Card> visible = List.of();
	/** Read-only views handed to the draw pass, built when the lists change (not per frame). */
	private final List<SidebarEntry> sidebarView = Collections.unmodifiableList(sidebar);
	private List<Card> visibleView = List.of();
	private int screenW = -1;
	private int screenH = -1;
	/** The font everything was measured with. */
	private Object font;
	/** Which sidebar entry the light is on; between two while it slides. */
	private final Tween choice;

	private final ConfigHits hits;

	private final ConfigTooltips tooltips;

	private int emptyFor = -1;
	private String emptyText;
	private final SearchCaret caret;

	/**
	 * @param elements HUD elements by owning feature id (their preview is shown on that feature's card)
	 */
	public ConfigScreenModel(Config config, Map<String, HudElement> elements, ToIntFunction<String> textWidth,
			UiPrefs prefs) {
		this(config, elements, Map.of(), Map.of(), Map.of(), null, textWidth, prefs);
	}

	/**
	 * @param elements HUD elements by owning feature id (their preview is shown on that feature's card)
	 * @param alerts preview data of each feature's centred alert, by feature id (read again on every config
	 *     change, so colourblind changes show at once)
	 * @param toasts preview data of each feature's toast, by feature id (read like {@code alerts}); a supplier gives
	 *     {@code null} while the feature's options leave nothing to show
	 * @param slots preview data of each feature's slot marks, by feature id (read like {@code alerts})
	 * @param sound where "Test sound" plays; {@code null} for silent (tests)
	 */
	public ConfigScreenModel(Config config, Map<String, HudElement> elements, Map<String, AlertPreview> alerts,
			Map<String, Supplier<ToastSample>> toasts, Map<String, Supplier<List<SlotSample>>> slots, SoundOut sound,
			ToIntFunction<String> textWidth, UiPrefs prefs) {
		this.config = config;
		this.textWidth = textWidth;
		this.layout = new ConfigLayout(textWidth);
		this.tooltips = new ConfigTooltips(textWidth);
		this.caret = new SearchCaret(field, textWidth);
		this.prefs = prefs;
		this.sound = sound;
		this.grip = new SliderGrip<>(config);
		this.hits = new ConfigHits(layout, sidebarView);
		this.choice = new Tween(prefs, 0);
		open();
		for (Category c : Category.values()) {
			if (c == Category.GENERAL) {
				Card general = new Card(GLOBAL_ID, GLOBAL_TITLE, "", c, null, config.global(), null, null,
						null, null, prefs);
				for (OptionRow r : general.rows) {
					if (r.spec.key().equals(Config.THEME)) r.picker = new ThemePicker(config.global(), textWidth, prefs);
					r.sharpOnly = r.spec.key().equals(Config.HUD_SCALE);
				}
				// The theme samples last: at GUI scale 3 and 4 they took the whole first screen and pushed General's switches
				// below the fold; a picker under one-line options reads as the card's end, not as its door.
				general.rows.sort(java.util.Comparator.comparing(r -> r.picker != null));
				allCards.add(general);
			}
			for (FeatureSettings f : config.features(c)) {
				allCards.add(new Card(f.id(), f.spec().name(), f.spec().description(), c, f, f.options(),
						elements.get(f.id()), alerts.get(f.id()), toasts.get(f.id()), slots.get(f.id()),
						prefs));
			}
		}
		expanded.add(GLOBAL_ID);
		sidebar.add(new SidebarEntry(null, ALL));
		for (Category c : Category.values()) sidebar.add(new SidebarEntry(c, c.label()));
		for (SidebarEntry e : sidebar) {
			for (Card card : allCards) {
				if (e.category == null || card.category == e.category) e.count++;
			}
		}
	}

	/**
	 * Something a card shows may have changed: the caches are stale, and the next {@link #layout} reads every preview
	 * again (a palette or option change can change its text and size).
	 */
	private void changed() {
		version++;
		dirty = true;
	}

	// State

	/** Selected category, or {@code null} for All. */
	public Category category() {
		return category;
	}

	/** Shows one category ({@code null} = All). Clears the search and scrolls to the top. */
	public void selectCategory(Category c) {
		int entry = c == null ? 0 : 1 + c.ordinal();
		// Out of a search there is no light to slide from.
		if (clock == null || searching()) choice.snap(entry);
		else choice.target(entry, clock.getAsLong());
		category = c;
		field.clear();
		scroll = 0;
		dirty = true;
	}

	public String query() {
		return field.text();
	}

	public boolean searching() {
		return !field.isEmpty();
	}

	/** Cursor in the search box, as a UTF-16 index into {@link #query()}. */
	public int searchCursor() {
		return field.cursor();
	}

	/** Pixels from the start of the search text to the cursor. */
	public int searchCaretX() {
		caret.measure(layout.searchText.w());
		return caret.x();
	}

	/** Where the search cursor's line goes, from the left of {@link #searchText()} ({@link SearchCaret#line}). */
	public int searchCaretLine() {
		caret.measure(layout.searchText.w());
		return caret.line();
	}

	/** How far the search text is moved to the left, so that the cursor of a text longer than the box stays in sight. */
	public int searchShift() {
		caret.measure(layout.searchText.w());
		return caret.shift();
	}

	/** Types one character into the search box at the cursor (printable only, up to {@link #MAX_QUERY}). */
	public boolean type(int codepoint) {
		return searchEdited(field.type(codepoint));
	}

	/** Pastes text into the search box at the cursor (line breaks become spaces, cut to fit). */
	public boolean paste(String text) {
		return searchEdited(field.paste(text));
	}

	/** Deletes the character before the cursor (a whole word with {@code word}). False if there was nothing to delete. */
	public boolean backspace(boolean word) {
		return searchEdited(field.backspace(word));
	}

	/** Deletes the character after the cursor (a whole word with {@code word}). */
	public boolean deleteForward(boolean word) {
		return searchEdited(field.delete(word));
	}

	/**
	 * Moves the search cursor: {@code dir} -1 left, +1 right ({@code word}: by words), or {@link Integer#MIN_VALUE} /
	 * {@link Integer#MAX_VALUE} for Home / End. False while the box is empty (so the keys can go elsewhere) or when it
	 * didn't move.
	 */
	public boolean moveCursor(int dir, boolean word) {
		if (field.isEmpty()) return false;
		return switch (dir) {
			case Integer.MIN_VALUE -> field.home();
			case Integer.MAX_VALUE -> field.end();
			default -> dir < 0 ? field.left(word) : field.right(word);
		};
	}

	/** Empties the search box. Returns false if it was already empty (so Escape can close the screen instead). */
	public boolean clearSearch() {
		return searchEdited(field.clear());
	}

	private boolean searchEdited(boolean changed) {
		if (changed) {
			releaseKey();
			focus.drop(Hit.NONE);
			keysLead = false;
			scroll = 0;
			dirty = true;
		}
		return changed;
	}

	public boolean isExpanded(String cardId) {
		return expanded.contains(cardId);
	}

	public void toggleExpanded(String cardId) {
		boolean open = !expanded.remove(cardId);
		if (open) expanded.add(cardId);
		for (Card c : allCards) {
			if (!c.id.equals(cardId)) continue;
			if (clock != null) c.open.target(open ? 1 : 0, clock.getAsLong());
			else c.open.snap(open ? 1 : 0);
		}
		dirty = true;
	}

	/**
	 * Lets cards ease open and closed ({@link Theme#MOTION_MOVE_MS}, instant with Reduce motion): the card's height
	 * grows or shrinks, the cards below move with it, and its contents are clipped to the card ({@link Card#clipping}).
	 * Options inside a moving card take no clicks until it settles, so a click never lands on a row that is sliding.
	 */
	public ConfigScreenModel clock(LongSupplier clock) {
		this.clock = clock;
		return this;
	}

	/** The window's GUI scale, each frame. */
	public void guiScale(int guiScale) {
		if (guiScale == this.guiScale) return;
		this.guiScale = guiScale;
		changed();
	}

	public int scroll() {
		return scroll;
	}

	public int maxScroll() {
		return Math.max(0, layout.contentHeight - layout.list.h());
	}

	/** The part of the scrollbar that shows where the list is, or {@code null} while all of it fits. */
	public Rect scrollThumb() {
		return maxScroll() == 0 ? null : layout.scrollThumb(scroll, maxScroll());
	}

	/** Scrolls the card list; positive {@code notches} = wheel up = towards the top. Returns true if it moved. */
	public boolean scrollBy(double notches) {
		int next = Math.clamp(scroll - Math.round(notches * SCROLL_STEP), 0, maxScroll());
		if (next == scroll) return false;
		reveal = false;
		keysLead = false;
		scroll = next;
		dirty = true;
		return true;
	}

	/** Option row being dragged (a slider), or {@code null}. */
	public OptionRow sliding() {
		return grip.getRow();
	}

	// Layout

	/** Recomputes rectangles if the screen size or any state changed. Call at the start of each frame. */
	private ThemeRegistry themes = ThemeRegistry.installed();

	public void layout(int screenW, int screenH) {
		// The packs were read again (/dk theme reload with the screen open): the picker makes its samples again.
		if (themes != ThemeRegistry.installed()) {
			themes = ThemeRegistry.installed();
			dirty = true;
		}
		if (!dirty && screenW == this.screenW && screenH == this.screenH && font == FontVersion.current()) return;
		boolean resized = screenW != this.screenW || screenH != this.screenH || font != FontVersion.current();
		if (resized && keysLead()) reveal = true;
		else if (resized && this.screenW >= 0 && scroll > 0) anchor.take(visible, layout.list, laidScroll, scroll);
		font = FontVersion.current();
		this.screenW = screenW;
		this.screenH = screenH;
		dirty = false;
		version++;
		if (clock != null) now = clock.getAsLong();

		layout.frame(screenW, screenH, sidebar, searching());
		visible = filteredCards();
		visibleView = Collections.unmodifiableList(visible);
		layout.cards(visible, expanded, scroll, now);
		laidScroll = scroll;
		// A card still opening or closing needs next frame's layout too; once every card settles this stops, and
		// layout goes back to running only on a change.
		for (Card c : visible) {
			if (c.clipping) dirty = true;
		}
		int clamped = Math.clamp(anchor.scroll(visible, layout.list, scroll), 0, maxScroll());
		if (clamped != scroll) {
			scroll = clamped;
			dirty = true;
			layout(screenW, screenH);
			return;
		}
		focus.settle(visible);
		focusRect = focus.rect(layout);
		if (keysLead()) previewAlertAt(focus.at());
		if (reveal) scrollToFocus();
	}

	/** Scrolls as little as it takes to show the focused control with its brackets; its top first if it is too tall. */
	private void scrollToFocus() {
		if (!dirty) reveal = false; // else a card is still moving, and the room may not be there yet
		if (focus.at().card == null) return;
		int above = layout.list.y() - (focusRect.y() - SelectionFrame.OUT);
		int below = focusRect.bottom() + SelectionFrame.OUT - layout.list.bottom();
		int by = above > 0 ? -above : Math.max(0, Math.min(below, -above));
		int to = Math.clamp(scroll + by, 0, maxScroll());
		if (to == scroll) return;
		scroll = to;
		dirty = true;
		layout(screenW, screenH);
	}

	private List<Card> filteredCards() {
		List<Card> out = new ArrayList<>();
		String q = SettingsSearch.normalise(field.text());
		for (Card c : allCards) {
			if (q.isEmpty() ? (category == null || c.category == category) : c.matches(q)) out.add(c);
		}
		return out;
	}

	// Hit testing and input

	/**
	 * What is under (mx, my) ({@link ConfigHits}). Cached: asking again for the same point with nothing changed (the draw pass,
	 * then the tooltip) returns the same {@link Hit} without allocating.
	 */
	public Hit hit(double mx, double my) {
		if (hits.holds(mx, my, version)) return hits.getLast();
		Hit h = hits.find(mx, my, version, searching(), visible);
		if (!keysLead()) previewAlertAt(h);
		return h;
	}

	/** A card with several alerts previews the one whose option the mouse or the focus was on last. */
	private void previewAlertAt(Hit h) {
		if (h.kind == Kind.OPTION && h.card.previewAlertOf(h.row.spec.key())) dirty = true;
	}

	/** The theme's sample under the mouse ({@link #hit} first), or {@code null}. */
	public ThemePicker.Sample hoveredTheme() {
		Hit last = hits.getLast();
		return last.kind == Kind.OPTION && last.row.picker != null ? last.row.picker.at(hits.getX(), hits.getY()) : null;
	}

	/**
	 * A mouse press. {@code secondary} = right button (enum and colour options cycle backwards; nothing else reacts).
	 */
	public Action press(double mx, double my, boolean secondary) {
		Hit h = hit(mx, my);
		releaseKey();
		changed();
		focus.drop(h);
		keysLead = false;
		ThemePicker.Sample sample = hoveredTheme();
		if (sample != null) {
			if (!secondary) h.card.options.set(h.row.spec.key(), sample.id());
			return Action.NONE;
		}
		if (secondary) {
			if (h.kind == Kind.OPTION) cycle(h.card, h.row, -1);
			return Action.NONE;
		}
		if (h.kind == Kind.OPTION && h.row.spec instanceof OptionSpec.IntOption) {
			if (mx >= h.row.track.right() + Theme.DOT) return Action.NONE; // on the number, which is not the slider's end
			grip.hold(h.row, h.card, h.row.track);
			slideTo(mx);
			return Action.NONE;
		}
		return act(h);
	}

	/** What a click or Enter does there. */
	private Action act(Hit h) {
		switch (h.kind) {
			case SEARCH_CLEAR -> clearSearch();
			case SIDEBAR -> selectCategory(h.entry.category);
			case CARD_HEADER -> toggleExpanded(h.card.id);
			case TOGGLE -> h.card.feature.toggle();
			case OPTION -> pressOption(h.card, h.row);
			case OPTION_RESET -> OptionEdits.reset(h.card.options, h.row.spec);
			case FEATURE_RESET -> {
				if (h.card.feature != null) h.card.feature.reset();
				else h.card.options.reset();
			}
			case TEST_SOUND -> testSound(h.card);
			case MOVE_HUD, EDIT_HUD -> {
				return Action.OPEN_HUD_EDITOR;
			}
			case DONE -> {
				return Action.CLOSE;
			}
			default -> { }
		}
		return Action.NONE;
	}

	/**
	 * Plays the card's alert sound at its volume (through the same {@link AlertSounds} path as a real alert, so the
	 * once-a-second limit applies) and replays the preview's entrance. Inert while the sound is off or at 0%.
	 */
	private void testSound(Card c) {
		if (!canTestSound(c)) return;
		AlertSounds.play(c.options, sound, c.alertSample.severity());
		c.replayAlert();
	}

	/** The card's "Test sound" button does something (Sound on, volume above 0). */
	public boolean canTestSound(Card c) {
		return c.testSound != null && AlertSounds.audible(c.options);
	}

	private void pressOption(Card c, OptionRow r) {
		OptionEdits.press(c.options, r.spec);
	}

	/** Mouse moved with the button held: moves the slider being dragged, if any. */
	public void drag(double mx) {
		if (grip.getRow() == null || grip.getByKey()) return;
		slideTo(mx);
		changed(); // a drag is batched, so the config listener stays quiet until release
	}

	/** Button released: ends a slider drag; the config saves once now. */
	public void release() {
		grip.release();
	}

	/** The screen is shown, for the first time or again (back from the HUD editor, where anything may have changed). */
	public void open() {
		if (listening) return;
		listening = true;
		config.addListener(onConfigChange);
		changed();
	}

	/** The screen goes away: ends any drag so pending changes are saved, and stops listening to the config, which outlives it. */
	public void close() {
		release();
		listening = false;
		config.removeListener(onConfigChange);
	}

	// Keyboard

	/** The control with the keyboard focus, as the mouse would hit it; {@link Hit#NONE} for none. */
	public Hit focus() {
		return focus.at();
	}

	/** What the focus's brackets stand round, or {@code null}. In the list it may be scrolled away. */
	public Rect focusRect() {
		return focusRect;
	}

	/** Whether the tooltip to show is the focus's ({@link #focusTooltip}): a key was used after the mouse last moved. */
	public boolean keysLead() {
		return keysLead && focus.at() != Hit.NONE;
	}

	public void mouseMoved() {
		keysLead = false;
	}

	/** Tab ({@code dir} 1) or Shift+Tab (-1): to the next control in reading order. */
	public void focusNext(int dir) {
		moveFocus(dir, false);
	}

	/** Down (1) or Up (-1): to the next card, category or button of the footer, past what is inside the cards. */
	public void focusCard(int dir) {
		moveFocus(dir, true);
	}

	private void moveFocus(int dir, boolean heads) {
		layout(screenW, screenH);
		focus.move(dir, heads, sidebar, visible, chosenEntry());
		focused();
	}

	/** The focus went somewhere by a key. */
	private void focused() {
		releaseKey();
		reveal = true;
		keysLead = true;
		dirty = true;
	}

	/**
	 * A key changed something where the focus is. The list follows, because the control can move with what it does: another sample
	 * is chosen, or Reset brings a preview back above its own button.
	 */
	private void keyUsed() {
		reveal = true;
		keysLead = true;
		changed();
	}

	/** The chosen category's entry, or {@code null} while searching. */
	private SidebarEntry chosenEntry() {
		return searching() ? null : sidebar.get(category == null ? 0 : 1 + category.ordinal());
	}

	/**
	 * Enter went down: {@link #activate}, but only once until it is let go, like a held mouse button. {@code null} without
	 * focus, when the key belongs to somebody else.
	 */
	public Action enterPressed() {
		if (focus.at() == Hit.NONE) return null;
		if (enterHeld) return Action.NONE;
		enterHeld = true;
		return activate();
	}

	/** Whether Enter is down: let go, or still held from the screen before this one, whose button it pressed. */
	public void enterHeld(boolean held) {
		enterHeld = held;
	}

	/** Enter: what a click on the focused control does. */
	public Action activate() {
		layout(screenW, screenH);
		Hit h = focus.at();
		if (h == Hit.NONE) return Action.NONE;
		releaseKey();
		keyUsed();
		return act(h);
	}

	/**
	 * Left (-1) or Right (1): sets a switch off or on, moves a slider by a step ({@code big}: a tenth of its range; "HUD scale" goes on to the next sharp size), cycles a
	 * choice, shuts or opens a card, and crosses between sidebar and cards. False if the focused control has no use for it.
	 */
	public boolean adjust(int dir, boolean big) {
		layout(screenW, screenH);
		Hit h = focus.at();
		switch (h.kind) {
			case SIDEBAR -> {
				if (dir < 0 || visible.isEmpty()) return true;
				focus.set(ConfigFocus.header(visible.get(0)));
				focused();
			}
			case CARD_HEADER -> {
				SidebarEntry chosen = chosenEntry();
				if (h.card.expandedNow != dir > 0) {
					toggleExpanded(h.card.id);
				} else if (dir < 0 && chosen != null) {
					focus.set(ConfigFocus.entry(chosen));
					focused();
				}
			}
			case TOGGLE -> h.card.feature.setEnabled(dir > 0);
			case OPTION -> adjustOption(h.card, h.row, dir, big);
			default -> {
				return false;
			}
		}
		keyUsed(); // a held slider is batched, so the config listener stays quiet
		return true;
	}

	private void adjustOption(Card c, OptionRow r, int dir, boolean big) {
		switch (r.spec) {
			case OptionSpec.BoolOption b -> c.options.set(b.key(), dir > 0);
			case OptionSpec.IntOption i -> {
				if (grip.getRow() != null && !grip.getByKey()) return; // the mouse has it
				grip.hold(r, c, null);
				int step = big ? Math.max(1, (i.max() - i.min()) / 10) : 1;
				int value = c.options.integer(i.key());
				c.options.set(i.key(), r.sharpOnly ? HudScale.stepPercent(value, dir * step, guiScale)
						: Math.clamp(value + dir * step, i.min(), i.max()));
			}
			default -> {
				if (r.picker != null) c.options.set(r.spec.key(), r.picker.beside(dir).id());
				else cycle(c, r, dir);
			}
		}
	}

	/** A key was let go: a slider moved by the arrows saves once now. */
	public void keyReleased() {
		releaseKey();
	}

	private void releaseKey() {
		if (grip.getByKey()) release();
	}

	private void slideTo(double mx) {
		OptionRow r = grip.getRow();
		OptionEdits.slide(grip.getOwner().options, (OptionSpec.IntOption) r.spec, r.track, mx, r.sharpOnly, guiScale);
	}

	/** Value for a mouse x over a slider track: the track's ends are min and max, rounded to whole steps. */
	public static int sliderValue(OptionSpec.IntOption spec, Rect track, double mx) {
		return OptionEdits.sliderValue(spec, track, mx);
	}

	/** Knob position 0..1 for an int option's current value. */
	public static float sliderFraction(OptionSpec.IntOption spec, int value) {
		return OptionEdits.sliderFraction(spec, value);
	}

	private void cycle(Card c, OptionRow r, int dir) {
		OptionEdits.cycle(c.options, r.spec, dir);
	}

	/** Nothing on this card differs from its defaults (the Reset button is muted and inert). */
	public boolean isDefault(Card c) {
		return c.isDefault();
	}

	// Tooltips

	/** Tooltip lines for whatever is under the mouse, wrapped to {@link #TOOLTIP_WIDTH}; empty for none. */
	public List<String> tooltip(double mx, double my) {
		Hit h = hit(mx, my);
		return tooltips.lines(h, false, hoveredTheme(), guiScale, version);
	}

	/** The same for the control with the keyboard focus; it names keys instead of clicks. */
	public List<String> focusTooltip() {
		return tooltips.lines(focus.at(), true, null, guiScale, version);
	}

	// Getters for drawing

	public Rect window() {
		return layout.window;
	}

	/** Left edge of the wordmark's second part. */
	public int brandKitX() {
		return layout.brandKitX;
	}

	/** Where the wordmark ends. */
	public int brandRight() {
		return layout.brandRight;
	}

	/** The dark line below the header. */
	public int seamY() {
		return layout.seamY();
	}

	/** The dark line above the buttons at the bottom; the list ends there. */
	public int footerSeamY() {
		return layout.footerSeamY();
	}

	public Rect search() {
		return layout.search;
	}

	/** Where the search text is drawn and cut off: between its sigil and the clear button, if there is one. */
	public Rect searchText() {
		return layout.searchText;
	}

	public Rect searchClear() {
		return layout.searchClear;
	}

	public Rect list() {
		return layout.list;
	}

	public int footerY() {
		return layout.footerY;
	}

	public Rect editHudButton() {
		return layout.editHud;
	}

	public Rect doneButton() {
		return layout.done;
	}

	public List<SidebarEntry> sidebar() {
		return sidebarView;
	}

	/** Cards currently shown (after category/search filtering), laid out. */
	public List<Card> cards() {
		return visibleView;
	}

	public int contentHeight() {
		return layout.contentHeight;
	}

	/** Sidebar entry drawn as selected: the chosen category, or none while searching. */
	public boolean isSelected(SidebarEntry e) {
		return !searching() && e.category == category;
	}

	/** Whether the sidebar's light is on an entry: not while searching, which looks through all of them. */
	public boolean highlightShown() {
		return !searching();
	}

	/** Top of the sidebar's light, as tall as an entry: it slides to the one chosen last ({@link Theme#MOTION_MOVE_MS}). */
	public int highlightY(long nowMs) {
		return sidebar.get(0).rect.y() + (int) Math.round(choice.value(nowMs) * (ConfigLayout.ENTRY_HEIGHT + Theme.ROW_GAP));
	}

	/** Message for an empty list, or {@code null} when there are cards. */
	public String emptyMessage() {
		if (!visible.isEmpty()) return null;
		if (emptyFor != version) {
			emptyFor = version;
			emptyText = buildEmptyMessage();
		}
		return emptyText;
	}

	/** The end of a long search is cut off, so that the message stays in the list. */
	private String buildEmptyMessage() {
		if (!searching()) return "Nothing in " + labelOf(category) + " yet";
		String before = "No settings match \"";
		int room = layout.list.w() - textWidth.applyAsInt(before) - textWidth.applyAsInt("\"");
		return before + TextFit.ellipsize(field.text().strip(), room, textWidth) + '"';
	}

	private static String labelOf(Category c) {
		return c == null ? ALL : c.label();
	}

	/** Result of a hit test. */
	public record Hit(Kind kind, Card card, OptionRow row, SidebarEntry entry) {
		public static final Hit NONE = new Hit(Kind.NONE, null, null, null);
	}
}
