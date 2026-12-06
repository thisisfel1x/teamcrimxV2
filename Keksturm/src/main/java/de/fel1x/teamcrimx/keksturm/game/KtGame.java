package de.fel1x.teamcrimx.keksturm.game;

import de.fel1x.teamcrimx.crimxpaper.world.BlockPos;
import de.fel1x.teamcrimx.crimxpaper.world.Position;
import de.fel1x.teamcrimx.keksturm.arena.ArenaConfig;
import de.fel1x.teamcrimx.keksturm.arena.TeamConfig;
import de.fel1x.teamcrimx.keksturm.machine.PlacedMachine;
import de.fel1x.teamcrimx.keksturm.tower.Tower;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * State of one round on one map: players, teams and everything placed on the map.
 */
public final class KtGame {

    /** A cookie block placed by a player; it drops cookies until it is broken */
    public static final class CookieBlock {
        private final BlockPos pos;
        private final KtTeam team;
        private long nextDrop;

        public CookieBlock(BlockPos pos, KtTeam team, long nextDrop) {
            this.pos = pos;
            this.team = team;
            this.nextDrop = nextDrop;
        }

        public BlockPos getPos() {
            return this.pos;
        }

        public KtTeam getTeam() {
            return this.team;
        }

        public long getNextDrop() {
            return this.nextDrop;
        }

        public void setNextDrop(long nextDrop) {
            this.nextDrop = nextDrop;
        }
    }

    private ArenaConfig arena;
    private World world;
    private final List<KtTeam> teams = new ArrayList<>();
    // read by the asynchronous chat
    private final Map<UUID, KtPlayer> players = new ConcurrentHashMap<>();

    /** blocks placed by players: only these (and a few special blocks) can be broken */
    private final Set<Long> placed = new HashSet<>();
    private final Map<Long, CookieBlock> cookieBlocks = new HashMap<>();
    private final Map<Long, KtTeam> mines = new HashMap<>();
    private final Map<Long, KtTeam> traps = new HashMap<>();
    private final Map<Long, KtTeam> towerOwners = new HashMap<>();
    private final List<PlacedMachine> machines = new ArrayList<>();

    public KtGame(ArenaConfig arena, World world) {
        this.arena = arena;
        this.world = world;
        arena.getTeams().forEach((color, config) -> this.teams.add(new KtTeam(color, config, arena.getVariant().getTeamSize())));
    }

    /**
     * Another map of the same variant was forced before the round: teams keep their players.
     */
    public void changeMap(ArenaConfig arena, World world) {
        this.arena = arena;
        this.world = world;
        for (KtTeam team : this.teams) {
            TeamConfig config = arena.getTeams().get(team.getColor());
            if (config != null) {
                team.setConfig(config);
            }
        }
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

    public List<KtTeam> getTeams() {
        return this.teams;
    }

    public @Nullable KtTeam getTeam(TeamColor color) {
        return this.teams.stream().filter(team -> team.getColor() == color).findFirst().orElse(null);
    }

    // ---------------------------------------------------------------- players

    public KtPlayer join(Player player) {
        return this.players.computeIfAbsent(player.getUniqueId(), key -> new KtPlayer(player));
    }

    public @Nullable KtPlayer get(Player player) {
        return this.players.get(player.getUniqueId());
    }

    public @Nullable KtPlayer get(UUID uniqueId) {
        return this.players.get(uniqueId);
    }

    public void remove(Player player) {
        KtPlayer ktPlayer = this.players.remove(player.getUniqueId());
        if (ktPlayer != null) {
            ktPlayer.setTeam(null);
        }
    }

    public java.util.Collection<KtPlayer> getPlayers() {
        return this.players.values();
    }

    /** @return the team of the player, {@code null} for spectators and unknown players */
    public @Nullable KtTeam getTeam(Player player) {
        KtPlayer ktPlayer = this.get(player);
        return ktPlayer != null && !ktPlayer.isSpectator() ? ktPlayer.getTeam() : null;
    }

    /** @return {@code true} if the player takes part in the round (has a team and does not watch) */
    public boolean isPlaying(Player player) {
        return this.getTeam(player) != null;
    }

    /** @return online players who take part in the round */
    public List<Player> getPlaying() {
        return this.players.values().stream()
                .filter(player -> player.getTeam() != null && !player.isSpectator())
                .map(KtPlayer::getPlayer).filter(Objects::nonNull).toList();
    }

    /** @return online players in the waiting lobby (everybody who did not choose to watch) */
    public int getLobbyCount() {
        return (int) this.players.values().stream().filter(player -> !player.isSpectator() && player.getPlayer() != null).count();
    }

    /** @return teams with at least one player */
    public List<KtTeam> getActiveTeams() {
        return this.teams.stream().filter(team -> !team.isEmpty()).toList();
    }

    /**
     * Puts every player without team into the team with the fewest players.
     */
    public void assignMissingTeams() {
        for (KtPlayer player : this.players.values()) {
            if (player.getTeam() != null || player.isSpectator() || player.getPlayer() == null) {
                continue;
            }
            this.teams.stream().filter(team -> !team.isFull())
                    .min(Comparator.comparingInt(team -> team.getPlayers().size()))
                    .ifPresent(player::setTeam);
        }
    }

    /**
     * Spreads everybody over the teams again (everybody chose the same team).
     */
    public void redistribute() {
        List<KtPlayer> all = this.players.values().stream().filter(player -> player.getTeam() != null).toList();
        all.forEach(player -> player.setTeam(null));
        int index = 0;
        for (KtPlayer player : all) {
            player.setTeam(this.teams.get(index++ % this.teams.size()));
        }
    }

    // ---------------------------------------------------------------- placed blocks

    public boolean isPlaced(Block block) {
        return this.placed.contains(BlockPos.key(block.getX(), block.getY(), block.getZ()));
    }

    public void addPlaced(Block block) {
        this.placed.add(BlockPos.key(block.getX(), block.getY(), block.getZ()));
    }

    public void removePlaced(Block block) {
        long key = BlockPos.key(block.getX(), block.getY(), block.getZ());
        this.placed.remove(key);
        this.mines.remove(key);
        this.traps.remove(key);
    }

    public Map<Long, CookieBlock> getCookieBlocks() {
        return this.cookieBlocks;
    }

    public @Nullable CookieBlock getCookieBlock(Block block) {
        return this.cookieBlocks.get(BlockPos.key(block.getX(), block.getY(), block.getZ()));
    }

    public Map<Long, KtTeam> getMines() {
        return this.mines;
    }

    public Map<Long, KtTeam> getTraps() {
        return this.traps;
    }

    public List<PlacedMachine> getMachines() {
        return this.machines;
    }

    // ---------------------------------------------------------------- towers

    /**
     * Creates the towers of all teams with players; called when the round starts.
     */
    public void createTowers(int cost, int areaRadius) {
        this.towerOwners.clear();
        for (KtTeam team : this.teams) {
            if (team.getConfig().getTower().isEmpty()) {
                continue;
            }
            Tower tower = new Tower(team.getConfig().getTower(), cost, areaRadius);
            team.setTower(tower);
            for (BlockPos pos : team.getConfig().getTower()) {
                this.towerOwners.put(pos.key(), team);
            }
        }
    }

    /** @return the team whose tower the block belongs to, {@code null} if none */
    public @Nullable KtTeam getTowerOwner(Block block) {
        return this.towerOwners.get(BlockPos.key(block.getX(), block.getY(), block.getZ()));
    }

    public boolean isTowerBlock(int x, int y, int z) {
        return this.towerOwners.containsKey(BlockPos.key(x, y, z));
    }
}
