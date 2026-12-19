package dev.dungeonkit.ui.config;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.config.OptionValues;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.Alerts;
import dev.dungeonkit.ui.Motion;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.Tween;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.hud.HudElement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

/** One card: a feature (with toggle) or the global options (no toggle). Layout fields are valid after layout. */
public final class Card {
	final String id;
	final String title;
	final String description;
	final Category category;
	final FeatureSettings feature;
	final OptionValues options;
	final HudElement element;
	final AlertPreview alert;
	final Supplier<ToastSample> toast;
	final Supplier<List<SlotSample>> slots;
	private final UiPrefs prefs;
	private final Tween knob;
	private final Tween hover;
	final List<OptionRow> rows = new ArrayList<>();
	final List<OptionRow> rowsView = Collections.unmodifiableList(rows);
	/** Lower-case text the search looks through. */
	final String haystack;

	boolean expandedNow;
	/** How open the card is, 0 (closed) … 1 (open); eases on expand/collapse when the model has a clock. */
	final Tween open;
	/** Opening or closing right now: the box is between its two heights and clips what is inside it. */
	boolean clipping;
	/** Options, previews and buttons are laid out (open, or still closing): draw them, clipped to the box. */
	boolean contentShown;
	Rect box;
	Rect header;
	Rect toggle;
	int headerY;
	int chevronX;
	int titleX;
	String shownTitle;
	int descY;
	List<String> descLines = List.of();
	Rect preview;
	float previewScale = 1f;
	int previewLabelY;
	Rect altPreview;
	float altPreviewScale = 1f;
	String altCaption;
	int altCaptionY;
	Rect alertPreview;
	float alertTitleScale = Theme.DISPLAY_SCALE;
	String alertSubtitle;
	int alertTop;
	AlertSample alertSample;
	/** The option whose alert is previewed, {@code null} for the first that is on. */
	private String alertOption;
	Rect toastPreview;
	/** The sample with its lines shortened to the card. */
	ToastSample toastSample;
	List<SlotPreview> slotPreviews = List.of();
	private boolean replayPending;
	private long replayStart = Long.MIN_VALUE;
	Rect moveHud;
	Rect reset;
	Rect testSound;

	Card(String id, String title, String description, Category category, FeatureSettings feature,
			OptionValues options, HudElement element, AlertPreview alert, Supplier<ToastSample> toast,
			Supplier<List<SlotSample>> slots, UiPrefs prefs) {
		this.id = id;
		this.title = title;
		this.description = description;
		this.category = category;
		this.feature = feature;
		this.options = options;
		this.element = element;
		this.alert = alert;
		this.toast = toast;
		this.slots = slots;
		this.prefs = prefs;
		this.knob = new Tween(prefs, feature != null && feature.enabled() ? 1 : 0);
		this.hover = new Tween(prefs, Theme.MOTION_ENTER_MS, 0);
		this.open = new Tween(prefs, ConfigScreenModel.GLOBAL_ID.equals(id) ? 1 : 0);
		for (OptionSpec<?> spec : options.specs()) rows.add(new OptionRow(spec, options, prefs));
		this.haystack = SettingsSearch.haystack(title, description, category, options.specs());
	}

	/** Nothing on it differs from its defaults. */
	boolean isDefault() {
		return feature != null ? feature.isDefault() : options.allDefault();
	}

	boolean matches(String lowerQuery) {
		return SettingsSearch.matches(haystack, lowerQuery);
	}

	// Motion, by frame time

	/** Switch knob position 0 (off) .. 1 (on); 0 for the global card, which has none. */
	public float switchPosition(long nowMs) {
		return knob.towards(feature != null && feature.enabled(), nowMs);
	}

	/** How lit the card is, 0 (off) .. 1 (on), in step with its switch; the global card is always lit. */
	public float lit(long nowMs) {
		return feature == null ? 1f : switchPosition(nowMs);
	}

	/**
	 * How far the hover outline has faded in, 0..1: towards 1 while the mouse is on the card and back to 0 after
	 * ({@link Theme#MOTION_ENTER_MS}, instant with Reduce motion). Call once per drawn card per frame.
	 */
	public float hover(boolean on, long nowMs) {
		return hover.towards(on, nowMs);
	}

	/**
	 * Previews the alert that an option switches on, until another one's is asked for. False if that changes nothing: the
	 * option has no alert or is off (the way to "Test sound" leads over Sound and Volume), or it is shown already.
	 */
	boolean previewAlertOf(String option) {
		if (alert == null || option.equals(alertOption)) return false;
		AlertSample sample = alert.sample(option);
		if (sample == null) return false;
		alertOption = option;
		if (sample.equals(alertSample)) return false;
		replayAlert();
		return true;
	}

	/** The alert to preview now, {@code null} for none. */
	AlertSample currentAlert() {
		if (alert == null) return null;
		AlertSample chosen = alertOption == null ? null : alert.sample(alertOption);
		return chosen != null ? chosen : alert.sample(null);
	}

	/** The alert preview comes in again, from the next frame on. */
	void replayAlert() {
		replayPending = true;
	}

	/**
	 * Opacity 0..1 of the alert preview: fully shown at rest; after "Test sound" it fades in again like a live alert
	 * ({@link Theme#MOTION_ENTER_MS}, instant with Reduce motion).
	 */
	public float alertAlpha(long nowMs) {
		long t = replayTime(nowMs);
		return t < 0 ? 1f : Motion.eased(t, Theme.MOTION_ENTER_MS);
	}

	/** How far the alert preview is from its place during a replay ({@link Alerts#dropAt}), else 0. */
	public int alertDrop(long nowMs) {
		long t = replayTime(nowMs);
		return t < 0 ? 0 : Alerts.dropAt(t);
	}

	/** Time into the current replay, or -1 when none is running, or when the live alert wouldn't move either. */
	private long replayTime(long nowMs) {
		if (replayPending) {
			replayPending = false;
			replayStart = nowMs;
		}
		if (replayStart == Long.MIN_VALUE || UiPrefs.hud(prefs).reduceMotion()) return -1;
		long t = nowMs - replayStart;
		if (t < 0 || t >= Theme.MOTION_MOVE_MS) {
			replayStart = Long.MIN_VALUE;
			return -1;
		}
		return t;
	}

	// What to draw

	public String id() {
		return id;
	}

	public String title() {
		return title;
	}

	/** Title shortened with "…" to fit next to the switch. */
	public String shownTitle() {
		return shownTitle;
	}

	public String description() {
		return description;
	}

	public Category category() {
		return category;
	}

	/** {@code null} for the global options card. */
	public FeatureSettings feature() {
		return feature;
	}

	public OptionValues options() {
		return options;
	}

	/** HUD element owned by this feature, or {@code null}. */
	public HudElement element() {
		return element;
	}

	public boolean expanded() {
		return expandedNow;
	}

	/** Whether to draw the card's options, previews and buttons (open, or still closing). */
	public boolean contentShown() {
		return contentShown;
	}

	/** Opening or closing: draw the inside clipped to {@link #box()}; its options take no clicks yet. */
	public boolean clipping() {
		return clipping;
	}

	public List<OptionRow> rows() {
		return rowsView;
	}

	public Rect box() {
		return box;
	}

	/** Switch rectangle, or {@code null} for the global card. */
	public Rect toggle() {
		return toggle;
	}

	public int headerY() {
		return headerY;
	}

	/** Bottom of the lit part with the title and the description; a closed card ends there. */
	public int headerBottom() {
		return header.bottom();
	}

	public int chevronX() {
		return chevronX;
	}

	public int titleX() {
		return titleX;
	}

	public int descY() {
		return descY;
	}

	public List<String> descLines() {
		return descLines;
	}

	/** Where the preview panel goes (scaled), or {@code null} when collapsed or there is no HUD element. */
	public Rect preview() {
		return preview;
	}

	public float previewScale() {
		return previewScale;
	}

	public int previewLabelY() {
		return previewLabelY;
	}

	/**
	 * This feature's alert preview data, or {@code null} for a feature without one, a closed card, or while its options
	 * leave nothing to show. Read once per layout, not per frame.
	 */
	public AlertSample alertSample() {
		return alertSample;
	}

	/** The alert preview plate, or {@code null} when there is no {@link #alertSample()}. */
	public Rect alertPreview() {
		return alertPreview;
	}

	/** Display scale of the preview title: {@link Theme#DISPLAY_SCALE}, smaller only if the card is too narrow. */
	public float alertTitleScale() {
		return alertTitleScale;
	}

	/** Preview subtitle shortened to fit the plate, or {@code null}, also if the theme leaves it out. */
	public String alertSubtitle() {
		return alertSubtitle;
	}

	/** {@link Alerts#top} of the preview: what is drawn first stands a section gap below the plate's top. */
	public int alertTop() {
		return alertTop;
	}

	/**
	 * Where the toast preview goes, or {@code null} when collapsed, for a feature without one, or while its options leave
	 * nothing to show.
	 */
	public Rect toastPreview() {
		return toastPreview;
	}

	/** What to draw at {@link #toastPreview()}, its lines shortened to the card; read once per layout. */
	public ToastSample toastSample() {
		return toastSample;
	}

	/** Where the element's second form goes (scaled), or {@code null} when collapsed or it has none right now. */
	public Rect altPreview() {
		return altPreview;
	}

	public float altPreviewScale() {
		return altPreviewScale;
	}

	/** Caption above {@link #altPreview()}, shortened to the card. */
	public String altCaption() {
		return altCaption;
	}

	public int altCaptionY() {
		return altCaptionY;
	}

	/** This feature's slot previews (read once per layout); empty when collapsed or the feature marks no slots. */
	public List<SlotPreview> slotPreviews() {
		return slotPreviews;
	}

	public Rect moveHud() {
		return moveHud;
	}

	/** "Test sound" button, or {@code null} when collapsed or the feature has no alert sound. */
	public Rect testSound() {
		return testSound;
	}

	public Rect reset() {
		return reset;
	}
}
