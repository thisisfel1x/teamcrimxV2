package de.fel1x.teamcrimx.crimxapi.queue;

import java.util.UUID;

/**
 * A player (or party leader) waiting for a game.
 *
 * @param variant id of the quick join variant, e.g. {@code bedwars-8x1}
 * @param size    players that come along: 1, or the size of the party
 * @param lobby   server the player waits on; an entry is dropped once the player is somewhere else
 */
public record QueueEntry(UUID uniqueId, String variant, int size, String lobby, long since) {
}
