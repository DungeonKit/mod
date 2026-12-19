package dev.dungeonkit.core.mobs;

/** What kind of marked dungeon mob a name tag belongs to; decides the highlight colour and style. */
public enum MobKind {
	/** A regular starred mob ({@code ✯} before its name): counts toward the room's clear. */
	STARRED,
	/** A Fel: the starred enderman that hides as a head until someone walks close. */
	FEL,
	/** A miniboss (Lost Adventurer, Shadow Assassin, ...): starred or not, always worth a look. */
	MINIBOSS
}
