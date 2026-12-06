package de.fel1x.teamcrimx.crimxpaper.game.match;

import org.bukkit.plugin.Plugin;

/**
 * Everything a new match gets from the {@link MatchManager}.
 *
 * @param id   network wide name of the match, also the base of its world names
 * @param spec what the match should be
 */
public record MatchContext(Plugin plugin, MatchManager<?> manager, String id, MatchSpec spec) {
}
