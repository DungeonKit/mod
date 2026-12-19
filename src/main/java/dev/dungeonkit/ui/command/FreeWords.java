package dev.dungeonkit.ui.command;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The rest of the line, unless its first word is the name of a subcommand that stands beside it. Brigadier gives such a word to
 * the subcommand anyway, but it can't know that a plain greedy string would never see one, and the game logs each pair as an
 * "Ambiguity" on every world join.
 *
 * @param taken names of the subcommands beside this argument
 */
record FreeWords(Set<String> taken) implements ArgumentType<String> {
	FreeWords {
		taken = Set.copyOf(taken);
	}

	/** Beside {@code siblings}, of which only the subcommands matter. */
	static FreeWords beside(Collection<? extends CommandNode<?>> siblings) {
		return new FreeWords(siblings.stream().filter(n -> n instanceof LiteralCommandNode<?>).map(CommandNode::getName)
				.collect(Collectors.toSet()));
	}

	@Override
	public String parse(StringReader reader) throws CommandSyntaxException {
		String rest = reader.getRemaining();
		int space = rest.indexOf(' ');
		if (taken.contains(space < 0 ? rest : rest.substring(0, space))) {
			throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownArgument().createWithContext(reader);
		}
		reader.setCursor(reader.getTotalLength());
		return rest;
	}

	@Override
	public Collection<String> getExamples() {
		return List.of("word", "words with spaces");
	}
}
