package dev.dungeonkit.mc;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.command.ChatLine;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;

/** The one step between a tested {@link ChatLine} and the chat: text, colour, tooltip and click survive it. */
class ChatOutTest {
	@Test
	void everyPieceKeepsItsTextColourTooltipAndClick() {
		ChatLine line = ChatLine.of("Run splits ").pill(false).hint("undo", "/dk toggle run_splits");
		Component c = ChatOut.component(line.spans());
		assertEquals("[DK] Run splits Off · undo", c.getString());
		List<Component> parts = c.getSiblings();
		assertEquals(line.spans().size(), parts.size());
		for (int i = 0; i < parts.size(); i++) {
			assertEquals(Theme.rgb(line.spans().get(i).argb()), parts.get(i).getStyle().getColor().getValue());
		}
		Style plain = parts.getFirst().getStyle();
		assertNull(plain.getClickEvent());
		assertNull(plain.getHoverEvent());
		Style hint = parts.getLast().getStyle();
		assertEquals("/dk toggle run_splits", assertInstanceOf(ClickEvent.SuggestCommand.class, hint.getClickEvent()).command(),
				"typed into the chat box, never run");
		assertEquals("Click to type /dk toggle run_splits",
				assertInstanceOf(HoverEvent.ShowText.class, hint.getHoverEvent()).value().getString());
	}

	@Test
	void aFolderIsOpenedByTheClickNotTyped() {
		ChatLine.Span span = new ChatLine.Span("open", Theme.ACCENT, List.of(), null, Path.of("captures", "x"));
		Style style = ChatOut.component(List.of(span)).getSiblings().getFirst().getStyle();
		assertEquals(Path.of("captures", "x").toFile(),
				assertInstanceOf(ClickEvent.OpenFile.class, style.getClickEvent()).file());
	}
}
