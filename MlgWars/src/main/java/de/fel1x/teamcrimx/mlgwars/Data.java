package de.fel1x.teamcrimx.mlgwars;

import de.fel1x.teamcrimx.crimxpaper.utils.Cuboid;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import de.fel1x.teamcrimx.mlgwars.objects.MlgWarsTeam;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Mutable state of one round ({@link MlgWarsMatch}). Main thread only.
 */
public class Data {

    // read by the asynchronous chat event as well
    private final List<Player> players = new java.util.concurrent.CopyOnWriteArrayList<>();
    private final List<Player> spectators = new ArrayList<>();
    private final Map<UUID, GamePlayer> gamePlayers = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<UUID, UUID> lastHit = new HashMap<>();
    private final List<Location> playerSpawns = new ArrayList<>();
    private final Map<Integer, MlgWarsTeam> gameTeams = new LinkedHashMap<>();
    /** everybody who started the round - they may come back as spectators */
    private final Set<UUID> participants = new HashSet<>();

    private @Nullable Location spectatorSpawn;
    private Cuboid middleRegion;
    private Cuboid mapRegion;

    /** @return every member of the match, no matter if playing or spectating */
    public Map<UUID, GamePlayer> getGamePlayers() {
        return this.gamePlayers;
    }

    public @Nullable GamePlayer get(Player player) {
        return this.gamePlayers.get(player.getUniqueId());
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

    public Set<UUID> getParticipants() {
        return this.participants;
    }

    /** @return the spectator spawn of the loaded map, the middle of the map */
    public @Nullable Location getSpectatorSpawn() {
        return this.spectatorSpawn;
    }

    public void setSpectatorSpawn(@Nullable Location spectatorSpawn) {
        this.spectatorSpawn = spectatorSpawn;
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
