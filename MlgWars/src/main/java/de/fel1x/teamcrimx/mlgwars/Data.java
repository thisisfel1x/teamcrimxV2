package de.fel1x.teamcrimx.mlgwars;

import de.fel1x.teamcrimx.crimxpaper.utils.Cuboid;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import de.fel1x.teamcrimx.mlgwars.objects.MlgWarsTeam;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Mutable state of the current round. Main thread only.
 */
public class Data {

    // read by the asynchronous chat event as well
    private final List<Player> players = new java.util.concurrent.CopyOnWriteArrayList<>();
    private final List<Player> spectators = new ArrayList<>();
    private final Map<UUID, GamePlayer> gamePlayers = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<UUID, UUID> lastHit = new HashMap<>();
    private final List<Location> playerSpawns = new ArrayList<>();
    private final Map<Integer, MlgWarsTeam> gameTeams = new LinkedHashMap<>();

    private Cuboid middleRegion;
    private Cuboid mapRegion;

    /** @return every online player, no matter if playing or spectating */
    public Map<UUID, GamePlayer> getGamePlayers() {
        return this.gamePlayers;
    }

    /** @return players who take part in the round (before the start: everybody in the lobby) */
    public List<Player> getPlayers() {
        return this.players;
    }

    public List<Player> getSpectators() {
        return this.spectators;
    }

    /** @return victim -> last player who damaged them */
    public Map<UUID, UUID> getLastHit() {
        return this.lastHit;
    }

    /** @return one spawn per team of the loaded map */
    public List<Location> getPlayerSpawns() {
        return this.playerSpawns;
    }

    /** @return team id -> team. Teams without living members are removed during the round */
    public Map<Integer, MlgWarsTeam> getGameTeams() {
        return this.gameTeams;
    }

    public Cuboid getMiddleRegion() {
        return this.middleRegion;
    }

    public void setMiddleRegion(Cuboid middleRegion) {
        this.middleRegion = middleRegion;
    }

    public Cuboid getMapRegion() {
        return this.mapRegion;
    }

    public void setMapRegion(Cuboid mapRegion) {
        this.mapRegion = mapRegion;
    }
}
