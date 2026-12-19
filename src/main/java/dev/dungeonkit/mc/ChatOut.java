package dev.dungeonkit.mc;

import dev.dungeonkit.core.text.RepeatFilter;
import dev.dungeonkit.core.theme.ColourRole;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.command.ChatLine;
import dev.dungeonkit.ui.command.HintBreak;
import dev.dungeonkit.ui.command.Reply;
import java.util.List;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;

/** Shows {@link Reply} lines in the player's own chat. Never sent to the server. */
final class ChatOut {
	private ChatOut() {}

	/** Identical output within 2 s collapses (docs/DESIGN.md "Components"). Client thread only. */
	private static final RepeatFilter REPEATS = new RepeatFilter();

	static void send(FabricClientCommandSource source, Reply reply) {
		if (reply.collapses() && !REPEATS.admit(reply.plain(), System.nanoTime() / 1_000_000L)) return;
		for (ChatLine line : reply.lines()) {
			if (reply.kind() == Reply.Kind.ERROR) source.sendError(component(sent(line)));
			else source.sendFeedback(component(sent(line)));
		}
	}

	/** For a line no command asked for. Local like the rest: it is added to the chat window, nothing is sent. */
	static void show(Reply reply) {
		ChatComponent chat = Minecraft.getInstance().gui.hud.getChat();
		for (ChatLine line : reply.lines()) chat.addClientSystemMessage(component(sent(line)));
	}

	/** The line's pieces as they go out: theme colours, and no hint cut in two by the chat's width ({@link HintBreak}). */
	static List<ChatLine.Span> sent(ChatLine line) {
		List<ChatLine.Span> spans = line.spans(prefix(), Look.current()::chat);
		Minecraft mc = Minecraft.getInstance();
		double scale = mc.options.chatScale().get();
		if (scale <= 0) return spans;
		int room = Mth.floor(ChatComponent.getWidth(mc.options.chatWidth().get()) / scale);
		return HintBreak.keepWhole(spans, room, c -> mc.font.width(Character.toString(c)));
	}

	/** "[DK]" in the theme drawn now (docs/DESIGN.md "Theme packs": everything follows the theme). */
	static int prefix() {
		return Look.current().colour(ColourRole.CHAT_PREFIX);
	}

	static Component component(List<ChatLine.Span> spans) {
		MutableComponent out = Component.empty();
		for (ChatLine.Span span : spans) {
			out.append(Component.literal(span.text()).withStyle(style -> {
				style = style.withColor(Theme.rgb(span.argb()));
				if (!span.hover().isEmpty()) style = style.withHoverEvent(new HoverEvent.ShowText(component(span.hover())));
				if (span.folder() != null) return style.withClickEvent(new ClickEvent.OpenFile(span.folder()));
				return span.command() == null ? style : style.withClickEvent(new ClickEvent.SuggestCommand(span.command()));
			}));
		}
		return out;
	}
}
