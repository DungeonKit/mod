package dev.dungeonkit.ui.command;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.dungeonkit.core.theme.ColourRole;
import dev.dungeonkit.core.theme.ThemePacks;
import dev.dungeonkit.core.theme.ThemeRegistry;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Theme;
import java.util.List;
import org.junit.jupiter.api.Test;

/** "[DK]" takes the drawn theme's {@code chatPrefix} when a line is sent; nothing else in the line changes. */
class ChatLineTest {
	@Test
	void thePrefixTakesTheColourItIsGiven() {
		ChatLine line = ChatLine.row("Floor", "F7", false);
		List<ChatLine.Span> sent = line.spans(0xFFFF8A3D);
		assertEquals(Theme.CHAT_PREFIX, sent.getFirst().text());
		assertEquals(0xFFFF8A3D, sent.getFirst().argb());
		assertEquals(line.spans().subList(1, line.spans().size()), sent.subList(1, sent.size()));
		assertEquals(Theme.ACCENT, line.spans().getFirst().argb(), "the line itself is untouched");
	}

	@Test
	void aPacksChatPrefixIsWhatItsLookGives() {
		ThemeRegistry r = ThemePacks.read(List.of(new ThemePacks.Source("Ember",
				"{\"name\": \"Ember\", \"colours\": {\"chatPrefix\": \"#FF8A3D\"}}")));
		Look ember = Look.of(r.byId("ember"), true);
		assertEquals(0xFFFF8A3D, ember.colour(ColourRole.CHAT_PREFIX));
		assertEquals(Theme.ACCENT, Look.CRYPTLIGHT.colour(ColourRole.CHAT_PREFIX), "Cryptlight's stays its violet");
		assertEquals(0xFFFF8A3D, ChatLine.of("hi").spans(ember.colour(ColourRole.CHAT_PREFIX)).getFirst().argb());
	}

	@Test
	void everyPieceAndItsTooltipTakeTheLooksChatColour() {
		ChatLine line = ChatLine.heading("Theme").text(" bad", Theme.DANGER).hint("undo", "/dk undo ");
		List<ChatLine.Span> sent = line.spans(0xFF000001, c -> c == Theme.ACCENT ? 0xFF000002 : c == Theme.DANGER ? 0xFF000003 : c);
		assertEquals(0xFF000001, sent.get(0).argb(), "[DK] takes the prefix, not the accent's mapping");
		assertEquals(0xFF000002, sent.get(2).argb(), "the heading in the accent");
		assertEquals(0xFF000003, sent.get(3).argb());
		assertEquals(Theme.TEXT_MUTED, sent.get(4).argb());
		assertEquals("/dk undo ", sent.get(4).command(), "links stay");
		assertEquals(Theme.TEXT_MUTED, sent.get(4).hover().getFirst().argb());
	}

	@org.junit.jupiter.params.ParameterizedTest
	@org.junit.jupiter.params.provider.MethodSource("dev.dungeonkit.ui.Looks#all")
	void aBuiltInSendsTheColoursItAlwaysSent(Look look) {
		ChatLine line = ChatLine.heading("Theme").text(" ok", Theme.SUCCESS).text(" so-so", Theme.WARNING)
				.text(" bad", Theme.DANGER).text(" off", Theme.TEXT_MUTED).text(" label", Theme.TEXT_SECONDARY).pill(true);
		// Every state stays; the accent is the theme's (Orbit's starlight, soul fire in the others).
		List<ChatLine.Span> want = line.spans().stream()
				.map(s -> s.argb() == Theme.ACCENT ? new ChatLine.Span(s.text(), look.paint(Theme.ACCENT), s.hover(), s.command(),
						s.folder()) : s)
				.toList();
		assertEquals(want.subList(1, want.size()), line.spans(Theme.ACCENT, look::chat).subList(1, want.size()), look.name());
	}

	@Test
	void aPacksAccentAndStatesReachTheChat() {
		ThemeRegistry r = ThemePacks.read(List.of(new ThemePacks.Source("Ember",
				"{\"name\": \"Ember\", \"panel\": {\"style\": \"lines\"}, \"colours\": {\"accent\": \"#FF8A3D\", \"danger\": \"#FF2BD6\"}}")));
		Look ember = Look.of(r.byId("ember"), true);
		List<ChatLine.Span> sent = ChatLine.heading("Theme").text(" bad", Theme.DANGER).text(" plain", Theme.TEXT_PRIMARY)
				.spans(Theme.ACCENT, ember::chat);
		assertEquals(0xFFFF8A3D, sent.get(2).argb(), "the accent's fill colour, not a lines theme's white text accent");
		assertEquals(0xFFFF2BD6, sent.get(3).argb());
		assertEquals(Theme.TEXT_PRIMARY, sent.get(4).argb(), "text stays Cryptlight's, as in the menus");
	}
}
