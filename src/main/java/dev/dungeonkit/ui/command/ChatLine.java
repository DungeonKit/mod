package dev.dungeonkit.ui.command;

import dev.dungeonkit.ui.Theme;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/**
 * One local chat line (docs/DESIGN.md "Chat line") as coloured pieces, without Minecraft types; {@code mc.ChatOut} turns
 * it into a component. Every line starts with {@code [DK]}, in the drawn theme's {@code chatPrefix} when it is sent
 * ({@link #spans(int)}). Built once per reply by chaining the methods.
 */
public final class ChatLine {
	/**
	 * A piece of text in one colour. {@code hover} is the tooltip (empty = none); {@code command} is put in the chat box
	 * when the piece is clicked, never run; {@code folder} is opened in the file manager instead ({@code null} = neither).
	 */
	public record Span(String text, int argb, List<Span> hover, String command, Path folder) {
		public Span(String text, int argb, List<Span> hover, String command) {
			this(text, argb, hover, command, null);
		}
	}

	private final List<Span> spans = new ArrayList<>();
	private boolean prefixed;

	private ChatLine() {}

	/** {@code [DK] } and nothing else yet. */
	public static ChatLine start() {
		ChatLine line = new ChatLine().text(Theme.CHAT_PREFIX, Theme.ACCENT).text(" ", Theme.TEXT_PRIMARY);
		line.prefixed = true;
		return line;
	}

	/** {@code [DK] message} in primary text. */
	public static ChatLine of(String message) {
		return start().text(message, Theme.TEXT_PRIMARY);
	}

	/** {@code [DK] Title} as a section heading in accent. */
	public static ChatLine heading(String title) {
		return start().text(title, Theme.ACCENT);
	}

	/** {@code [DK] label value}: label secondary, value primary (or muted when unknown). */
	public static ChatLine row(String label, String value, boolean unknown) {
		return start().text(label + " ", Theme.TEXT_SECONDARY)
				.text(value, unknown ? Theme.TEXT_MUTED : Theme.TEXT_PRIMARY);
	}

	public ChatLine text(String text, int argb) {
		if (!text.isEmpty()) spans.add(new Span(text, argb, List.of(), null));
		return this;
	}

	/**
	 * On/off pill: "On" in accent, "Off" in muted (chat has no background tint, so colour + word). Sentence case, the
	 * same word the HUD editor's "Off" pill uses.
	 */
	public ChatLine pill(boolean on) {
		return on ? text("On", Theme.ACCENT) : text("Off", Theme.TEXT_MUTED);
	}

	/** A muted {@code · text} that types {@code command}, e.g. {@code · undo}. */
	public ChatLine hint(String text, String command) {
		int from = spans.size();
		return text(" · " + text, Theme.TEXT_MUTED).link(from, null, "Click to type " + command.strip(), command);
	}

	/**
	 * Makes every piece from index {@code from} on clickable, with {@code description} (may be null) and a muted
	 * {@code action} line as the tooltip.
	 */
	ChatLine link(int from, String description, String action, String command) {
		List<Span> hover = new ArrayList<>();
		if (description != null) hover.add(new Span(description + "\n", Theme.TEXT_PRIMARY, List.of(), null));
		hover.add(new Span(action, Theme.TEXT_MUTED, List.of(), null));
		List<Span> tooltip = List.copyOf(hover);
		spans.subList(from, spans.size()).replaceAll(s -> new Span(s.text(), s.argb(), tooltip, command));
		return this;
	}

	/** Makes every piece from index {@code from} on open {@code folder} in the file manager when clicked. */
	ChatLine opens(int from, Path folder) {
		List<Span> tooltip = List.of(new Span("Click to open the folder", Theme.TEXT_MUTED, List.of(), null));
		spans.subList(from, spans.size()).replaceAll(s -> new Span(s.text(), s.argb(), tooltip, null, folder));
		return this;
	}

	/** Number of pieces so far (where the next one goes, for {@link #link}). */
	int size() {
		return spans.size();
	}

	public List<Span> spans() {
		return List.copyOf(spans);
	}

	/** The pieces with {@code [DK]} in {@code prefix} (the theme's {@code chatPrefix}), as the line is sent. */
	public List<Span> spans(int prefix) {
		return spans(prefix, IntUnaryOperator.identity());
	}

	/**
	 * The pieces as the line is sent: {@code [DK]} in {@code prefix}, every other piece (and its tooltip) in
	 * {@code colour} of what it was built with (the theme's {@code Look.chat}).
	 */
	public List<Span> spans(int prefix, IntUnaryOperator colour) {
		List<Span> out = new ArrayList<>(spans.size());
		for (int i = 0; i < spans.size(); i++) {
			Span s = spans.get(i);
			int argb = i == 0 && prefixed ? prefix : colour.applyAsInt(s.argb());
			out.add(new Span(s.text(), argb, recolour(s.hover(), colour), s.command(), s.folder()));
		}
		return List.copyOf(out);
	}

	private static List<Span> recolour(List<Span> hover, IntUnaryOperator colour) {
		if (hover.isEmpty()) return hover;
		List<Span> out = new ArrayList<>(hover.size());
		for (Span h : hover) out.add(new Span(h.text(), colour.applyAsInt(h.argb()), recolour(h.hover(), colour), h.command(), h.folder()));
		return List.copyOf(out);
	}

	/** The text alone. */
	public String plain() {
		StringBuilder b = new StringBuilder();
		for (Span s : spans) b.append(s.text());
		return b.toString();
	}

	@Override
	public String toString() {
		return plain();
	}
}
