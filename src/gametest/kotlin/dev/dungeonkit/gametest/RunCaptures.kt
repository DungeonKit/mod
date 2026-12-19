package dev.dungeonkit.gametest

import dev.dungeonkit.DungeonKit
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext
import net.fabricmc.loader.api.FabricLoader
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.isDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readLines

/**
 * `/dk capture` through the first staged run, as a player would use it: armed in the hub, it records the run
 * (chat, sidebar, tab list, the leap menu and the reward chest; this run has no action bar) and saves by itself once the last menu was shut
 * for 10 s. The toast is pictured at GUI scales 4 and 2 (`<name>capture-saved-s<scale>`), and the folder under the game's
 * `config/dungeonkit/captures/` is read back: one file per kind, comments where they belong, and no teammate's name anywhere.
 */
internal object RunCaptures {
	/** The saving waits 10 s after the last menu closed; the chests' pictures come first. */
	private const val SAVE_TICKS = 40 * 20

	/** Armed before the dungeon's sidebar is up, so it starts with the lobby. The chat is cleared: the reply isn't in a picture. */
	@JvmStatic
	fun arm(context: ClientGameTestContext) {
		GameSteps.command(context, "dk capture")
		val stage = context.computeOnClient<String?, RuntimeException> { _ -> DungeonKit.capture().status().stage().name }
		GameSteps.check(stage == "ARMED", "Capture after /dk capture in the hub: $stage")
		context.runOnClient<RuntimeException> { mc -> mc.gui.hud.getChat().clearMessages(false) }
	}

	/** Typed again mid-run, it only says how far it is. */
	@JvmStatic
	fun again(context: ClientGameTestContext) {
		GameSteps.command(context, "dk capture")
		val stage = context.computeOnClient<String?, RuntimeException> { _ -> DungeonKit.capture().status().stage().name }
		GameSteps.check(stage == "RECORDING", "Capture after /dk capture mid-run: $stage")
		context.runOnClient<RuntimeException> { mc -> mc.gui.hud.getChat().clearMessages(false) }
	}

	@JvmStatic
	fun saved(context: ClientGameTestContext, name: String, party: List<String>) {
		var folder: String? = null
		for (i in 0 until SAVE_TICKS) {
			folder = context.computeOnClient<String?, RuntimeException> { _ -> DungeonKit.TOASTS.visible().firstOrNull { it.title() == "Capture saved" }?.body() }
			if (folder != null) break
			context.waitTick()
		}
		GameSteps.check(folder != null, "No \"Capture saved\" toast within ${SAVE_TICKS / 20} s of the end")
		val stage = context.computeOnClient<String?, RuntimeException> { _ -> DungeonKit.capture().status().stage().name }
		GameSteps.check(stage == "IDLE", "Capture after saving: $stage")
		for (scale in intArrayOf(4, 2)) {
			GameSteps.guiScale(context, scale)
			context.waitTicks(GameSteps.SETTLE_TICKS)
			context.takeScreenshot("${name}capture-saved-s$scale")
		}
		GameSteps.guiScale(context, 4)
		context.runOnClient<RuntimeException> { mc -> mc.gui.hud.getChat().clearMessages(false) }
		read(FabricLoader.getInstance().configDir.resolve("dungeonkit").resolve("captures").resolve(folder!!), party)
	}

	private fun read(folder: Path, party: List<String>) {
		GameSteps.check(folder.isDirectory(), "No capture folder $folder")
		val files = folder.listDirectoryEntries().associate { it.name to it.readLines() }
		println("[dk-gametest] capture ${folder.name}: " + files.entries.joinToString { "${it.key} ${it.value.size}" })
		for (kind in listOf("chat.txt", "scoreboard_lobby.txt", "scoreboard_clearing.txt", "scoreboard_boss.txt",
			"scoreboard_end.txt", "tab_lobby.txt", "tab_clearing.txt", "tab_boss.txt", "tab_end.txt")) {
			GameSteps.check(kind in files, "No $kind in the capture: ${files.keys.sorted()}")
		}
		for ((file, lines) in files) {
			GameSteps.check(lines.first().startsWith("# capture: F7, "), "$file starts with \"${lines.first()}\"")
			for (who in party) {
				val line = lines.firstOrNull { it.contains(who) }
				GameSteps.check(line == null, "$who is still in $file: $line")
			}
		}
		val chat = files.getValue("chat.txt")
		GameSteps.check(chat.any { it.startsWith("# +") }, "chat.txt has no times")
		for (said in listOf("Mort", "BLOOD DOOR", "Team Score")) {
			GameSteps.check(chat.any { said in it }, "chat.txt has no line with \"$said\"")
		}
		// "Picked up by Steve" in the sample's key line: the name is replaced, the line kept.
		GameSteps.check(chat.any { "Player" in it }, "chat.txt names nobody as PlayerN")
		val menus = files.filterKeys { it.startsWith("menu_") }.values
		for (title in listOf("Spirit Leap", "Bedrock Chest")) {
			GameSteps.check(menus.any { m -> m.any { title in it } }, "No menu file for \"$title\" (${menus.size} menus)")
		}
		GameSteps.check(Files.notExists(folder.resolveSibling(folder.name + "-2")), "Saved twice")
	}
}
