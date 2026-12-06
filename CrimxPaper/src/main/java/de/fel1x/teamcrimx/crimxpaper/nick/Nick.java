package de.fel1x.teamcrimx.crimxpaper.nick;

import com.destroystokyo.paper.profile.ProfileProperty;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.UUID;

/**
 * A nicked player on this server.
 *
 * @param realTextures the own skin, kept for the user document
 * @param party        members of the player's party when they joined; they see the real rank
 */
public record Nick(UUID uniqueId, String realName, String nickName, @Nullable ProfileProperty realTextures, Set<UUID> party) {
}
