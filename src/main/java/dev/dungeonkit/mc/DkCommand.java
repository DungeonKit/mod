package dev.dungeonkit.mc;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.ThemeSwitch;
import dev.dungeonkit.ui.command.DkReplies;
import dev.dungeonkit.ui.command.DkTree;
import dev.dungeonkit.ui.command.Reply;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/**
 * Registers {@code /dungeonkit} and its alias {@code /dk}, client-side only. The tree is {@link DkTree}, the answers are
 * {@link DkReplies}; {@link ChatOut} shows them. Also offers a new theme's defaults when the theme changes.
 */
public final class DkCommand {
	private DkCommand() {}

	public static void register(Config config, DkTree.Actions actions) {
		DkReplies replies = new DkReplies(config, HudRenderer::guiScale);
		DkTree<FabricClientCommandSource> tree = new DkTree<>(replies, actions, ChatOut::send);
		// A new theme with defaults of its own offers them in the chat, a tick later: after "/dk set theme"'s own answer.
		ThemeSwitch themes = new ThemeSwitch(config);
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (!themes.takeSwitch()) return;
			Reply offer = replies.themeOffer();
			if (offer != null) ChatOut.show(offer);
		});
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> {
			dispatcher.register(tree.build("dungeonkit"));
			dispatcher.register(tree.build("dk"));
		});
	}
}
