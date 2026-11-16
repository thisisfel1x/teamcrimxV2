package de.fel1x.teamcrimx.crimxapi.friends;

import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A friend as shown in lists and inventories.
 *
 * @param serverName the service the friend is connected to, {@code null} if offline
 */
public record FriendInfo(UUID uniqueId, String name, boolean online, @Nullable String serverName) {
}
