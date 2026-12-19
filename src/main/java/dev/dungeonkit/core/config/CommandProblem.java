package dev.dungeonkit.core.config;

/**
 * A {@code /dk} command that changed nothing. Reads as "{@code message} {@code subject}" (subject may be empty), followed
 * by a clickable hint {@code hintText} that types {@code hintCommand}.
 */
public record CommandProblem(String message, String subject, String hintText, String hintCommand)
		implements SetCommand.Result, ResetCommand.Result {}
