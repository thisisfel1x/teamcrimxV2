package de.fel1x.teamcrimx.crimxpaper.game.scoreboard;

import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.megavex.scoreboardlibrary.api.team.ScoreboardTeam;
import net.megavex.scoreboardlibrary.api.team.TeamDisplay;
import net.megavex.scoreboardlibrary.api.team.TeamManager;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Team prefixes in the tab list and above the heads ({@code Rot | Name}), the same for every viewer.
 * The tab list is sorted in the order the teams were added.
 *
 * @param <K> key of a team (the team object or its color)
 */
public final class TeamTabList<K> {

    private final TeamManager teamManager = CrimxPaper.getInstance().getScoreboardLibrary().createTeamManager();
    private final Map<K, ScoreboardTeam> teams = new LinkedHashMap<>();

    /**
     * @param name        shown in front of the player name, followed by {@code  | }
     * @param playerColor color of the player names
     */
    public void addTeam(K key, Component name, NamedTextColor playerColor) {
        // the client sorts the tab list by team name
        ScoreboardTeam team = this.teamManager.createIfAbsent(String.format("%02d_team", this.teams.size()));
        TeamDisplay display = team.defaultDisplay();
        display.prefix(Component.text().append(name).append(Component.text(" | ", NamedTextColor.DARK_GRAY)).build());
        display.playerColor(playerColor);
        display.friendlyFire(false);
        this.teams.put(key, team);
    }

    /** Lets the player see the prefixes */
    public void addViewer(Player player) {
        this.teamManager.addPlayer(player);
    }

    public void removeViewer(Player player) {
        this.setTeam(player, null);
        this.teamManager.removePlayer(player);
    }

    /** Moves the name of the player into a team, {@code null} removes the prefix */
    public void setTeam(Player player, @Nullable K key) {
        this.teams.values().forEach(team -> team.defaultDisplay().removeEntry(player.getName()));
        ScoreboardTeam team = key != null ? this.teams.get(key) : null;
        if (team != null) {
            team.defaultDisplay().addEntry(player.getName());
        }
    }

    /** Text behind the player names of a team (e.g. the item the team searches), {@code null} removes it */
    public void setSuffix(K key, @Nullable Component suffix) {
        ScoreboardTeam team = this.teams.get(key);
        if (team != null) {
            team.defaultDisplay().suffix(suffix != null ? suffix : Component.empty());
        }
    }

    public void close() {
        this.teamManager.close();
    }
}
