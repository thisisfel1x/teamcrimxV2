package de.fel1x.teamcrimx.bedwars.game;

import de.fel1x.teamcrimx.bedwars.arena.ArenaConfig;
import de.fel1x.teamcrimx.crimxpaper.world.BlockPos;
import de.fel1x.teamcrimx.crimxpaper.world.Position;
import de.fel1x.teamcrimx.bedwars.arena.TeamConfig;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * State of the round: arena, teams, players and the blocks players placed.
 * Main thread only, except the lists the asynchronous chat reads.
 */
public final class BedWarsGame {

    private ArenaConfig arena;
    private World world;
    private final List<BedWarsTeam> teams = new ArrayList<>();
    private final Map<UUID, BedWarsPlayer> players = new ConcurrentHashMap<>();
    private final List<Player> lobbyPlayers = new CopyOnWriteArrayList<>();
    private final LongSet placedBlocks = new LongOpenHashSet();

    public BedWarsGame(ArenaConfig arena, World world) {
        this.arena = arena;
        this.world = world;
        arena.getTeams().forEach((color, config) -> this.teams.add(new BedWarsTeam(color, config, arena.getMode().getTeamSize())));
    }

    /**
     * Switches to another map of the same mode before the round (forcemap). Teams keep their
     * players, only their positions change.
     */
    public void changeMap(ArenaConfig arena, World world) {
        this.arena = arena;
        this.world = world;
        for (BedWarsTeam team : this.teams) {
            team.setConfig(arena.getTeams().get(team.getColor()));
        }
        this.placedBlocks.clear();
    }

    public ArenaConfig getArena() {
        return this.arena;
    }

    public World getWorld() {
        return this.world;
    }

    public Location toLocation(Position position) {
        return position.toLocation(this.world);
    }

    // ---------------------------------------------------------------- players

    public BedWarsPlayer join(Player player) {
        return this.players.computeIfAbsent(player.getUniqueId(), key -> new BedWarsPlayer(player));
    }

    /**
     * A player comes back into the running round: the entry of the old connection is replaced,
     * team, stats and kills stay.
     *
     * @return the new entry, {@code null} if the player was not in a team of this round
     */
    public @Nullable BedWarsPlayer rejoin(Player player) {
        BedWarsPlayer old = this.players.get(player.getUniqueId());
        if (old == null || old.getTeam() == null) {
            return null;
        }
        BedWarsTeam team = old.getTeam();
        old.setTeam(null);
        team.getMembers().removeIf(member -> member.getUniqueId().equals(player.getUniqueId()));
        BedWarsPlayer fresh = new BedWarsPlayer(player);
        fresh.copyFrom(old);
        fresh.setTeam(team);
        this.players.put(player.getUniqueId(), fresh);
        return fresh;
    }

    public @Nullable BedWarsPlayer get(Player player) {
        return this.players.get(player.getUniqueId());
    }

    public @Nullable BedWarsPlayer get(UUID uniqueId) {
        return this.players.get(uniqueId);
    }

    public void remove(Player player) {
        BedWarsPlayer bedWarsPlayer = this.players.remove(player.getUniqueId());
        if (bedWarsPlayer != null) {
            bedWarsPlayer.setTeam(null);
        }
        this.lobbyPlayers.remove(player);
    }

    /** @return players waiting in the lobby before the round */
    public List<Player> getLobbyPlayers() {
        return this.lobbyPlayers;
    }

    /** @return players who are still in the round */
    public List<BedWarsPlayer> getAlivePlayers() {
        return this.players.values().stream().filter(player -> player.getTeam() != null && player.isAlive()).toList();
    }

    public boolean isAlive(Player player) {
        BedWarsPlayer bedWarsPlayer = this.get(player);
        return bedWarsPlayer != null && bedWarsPlayer.getTeam() != null && bedWarsPlayer.isAlive();
    }

    // ---------------------------------------------------------------- teams

    public List<BedWarsTeam> getTeams() {
        return this.teams;
    }

    public @Nullable BedWarsTeam getTeam(TeamColor color) {
        return this.teams.stream().filter(team -> team.getColor() == color).findFirst().orElse(null);
    }

    /** @return teams which still have living players */
    public List<BedWarsTeam> getAliveTeams() {
        return this.teams.stream().filter(team -> !team.isEliminated() && this.getAliveMembers(team) > 0).toList();
    }

    public int getAliveMembers(BedWarsTeam team) {
        int alive = 0;
        for (Player member : team.getMembers()) {
            BedWarsPlayer bedWarsPlayer = this.get(member);
            if (bedWarsPlayer != null && bedWarsPlayer.isAlive()) {
                alive++;
            }
        }
        return alive;
    }

    /**
     * Puts every player without team into one: teams with players are filled first, so nobody
     * ends up alone against full teams.
     */
    public void assignMissingTeams() {
        List<Player> withoutTeam = new ArrayList<>(this.lobbyPlayers);
        withoutTeam.removeIf(player -> this.get(player) == null || this.get(player).getTeam() != null);
        Collections.shuffle(withoutTeam);

        for (Player player : withoutTeam) {
            this.teams.stream().filter(team -> !team.isFull())
                    .min(Comparator.comparingInt((BedWarsTeam team) -> team.getMembers().size())
                            .thenComparingInt(team -> team.getColor().ordinal()))
                    .ifPresent(team -> this.get(player).setTeam(team));
        }
    }

    /**
     * Clears all teams and spreads the players evenly.
     */
    public void redistribute() {
        for (Player player : this.lobbyPlayers) {
            BedWarsPlayer bedWarsPlayer = this.get(player);
            if (bedWarsPlayer != null) {
                bedWarsPlayer.setTeam(null);
            }
        }
        this.assignMissingTeams();
    }

    /**
     * @return the team whose bed contains the block, or {@code null}
     */
    public @Nullable BedWarsTeam getBedOwner(Block block) {
        BlockPos pos = BlockPos.of(block);
        for (BedWarsTeam team : this.teams) {
            TeamConfig config = team.getConfig();
            if (pos.equals(config.getBedHead()) || pos.equals(config.getBedFoot())) {
                return team;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- blocks

    public void addPlacedBlock(Block block) {
        this.placedBlocks.add(BlockPos.key(block.getX(), block.getY(), block.getZ()));
    }

    public void removePlacedBlock(Block block) {
        this.placedBlocks.remove(BlockPos.key(block.getX(), block.getY(), block.getZ()));
    }

    /** @return {@code true} if a player placed the block (only those may be broken) */
    public boolean isPlacedBlock(Block block) {
        return this.placedBlocks.contains(BlockPos.key(block.getX(), block.getY(), block.getZ()));
    }

    /**
     * @return {@code true} if blocks must not be placed here: too close to a spawn or a shop
     */
    public boolean isProtectedArea(Block block, double radius) {
        double radiusSquared = radius * radius;
        Location center = block.getLocation().add(0.5, 0, 0.5);
        for (BedWarsTeam team : this.teams) {
            Position spawn = team.getConfig().getSpawn();
            Position shop = team.getConfig().getShop();
            if ((spawn != null && distanceSquared(spawn, center) <= radiusSquared)
                    || (shop != null && distanceSquared(shop, center) <= radiusSquared)) {
                return true;
            }
        }
        return false;
    }

    private static double distanceSquared(Position position, Location location) {
        double dx = position.x() - location.getX();
        double dy = position.y() - location.getY();
        double dz = position.z() - location.getZ();
        return dx * dx + dy * dy + dz * dz;
    }
}
