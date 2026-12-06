package de.fel1x.teamcrimx.bingo.game;

import de.fel1x.teamcrimx.bingo.item.BingoCard;
import de.fel1x.teamcrimx.bingo.team.BingoTeam;
import de.fel1x.teamcrimx.bingo.team.TeamColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * State of the round: teams, players, spectators and the card. Main thread only, except the
 * lists which the asynchronous chat reads.
 */
public final class BingoGame {

    private final BingoSize size;
    private final List<BingoTeam> teams = new ArrayList<>();
    private final Map<UUID, BingoPlayer> players = new ConcurrentHashMap<>();
    private final List<Player> playing = new CopyOnWriteArrayList<>();
    private final List<Player> spectators = new CopyOnWriteArrayList<>();
    private final Map<Material, Material> randomizedDrops = new EnumMap<>(Material.class);

    private @Nullable BingoCard card;
    private long startTime;

    public BingoGame(BingoSize size) {
        this.size = size;
        TeamColor[] colors = TeamColor.values();
        for (int i = 0; i < size.getTeams(); i++) {
            this.teams.add(new BingoTeam(i, colors[i], size.getTeamSize()));
        }
    }

    public BingoSize getSize() {
        return this.size;
    }

    // ---------------------------------------------------------------- players

    public BingoPlayer join(Player player) {
        return this.players.computeIfAbsent(player.getUniqueId(), key -> new BingoPlayer(player));
    }

    /**
     * A player comes back into the running round: the new player object replaces the old one in
     * the team, which keeps everything it found.
     */
    public BingoPlayer rejoin(Player player) {
        UUID uniqueId = player.getUniqueId();
        BingoPlayer previous = this.players.get(uniqueId);
        BingoTeam team = previous != null ? previous.getTeam() : null;
        BingoPlayer fresh = new BingoPlayer(player);
        if (previous != null) {
            fresh.setWrittenGG(previous.hasWrittenGG());
        }
        this.players.put(uniqueId, fresh);
        if (team != null) {
            team.getMembers().removeIf(member -> member.getUniqueId().equals(uniqueId));
            fresh.setTeam(team);
        }
        return fresh;
    }

    public @Nullable BingoPlayer get(Player player) {
        return this.players.get(player.getUniqueId());
    }

    public void quit(Player player) {
        BingoPlayer bingoPlayer = this.players.remove(player.getUniqueId());
        if (bingoPlayer != null) {
            bingoPlayer.setTeam(null);
        }
        this.playing.remove(player);
        this.spectators.remove(player);
    }

    /** @return players who take part in the round (before the start: everybody in the waiting lobby) */
    public List<Player> getPlayers() {
        return this.playing;
    }

    public List<Player> getSpectators() {
        return this.spectators;
    }

    public boolean isPlaying(Player player) {
        return this.playing.contains(player);
    }

    // ---------------------------------------------------------------- teams

    public List<BingoTeam> getTeams() {
        return this.teams;
    }

    /** @return teams with at least one player */
    public List<BingoTeam> getActiveTeams() {
        return this.teams.stream().filter(team -> !team.isEmpty()).toList();
    }

    /** @return teams sorted by found items, best first */
    public List<BingoTeam> getRanking() {
        List<BingoTeam> ranking = new ArrayList<>(this.getActiveTeams());
        ranking.sort(Comparator.comparingInt(BingoTeam::getFoundCount).reversed());
        return ranking;
    }

    /**
     * Puts every player without team into one - teams which already have players are filled first.
     */
    public void assignMissingTeams() {
        List<Player> withoutTeam = new ArrayList<>(this.playing);
        withoutTeam.removeIf(player -> this.get(player) == null || this.get(player).getTeam() != null);
        Collections.shuffle(withoutTeam);

        for (Player player : withoutTeam) {
            this.teams.stream().filter(team -> !team.isFull())
                    .max(Comparator.comparingInt((BingoTeam team) -> team.getMembers().size())
                            .thenComparing(team -> -team.getId()))
                    .ifPresent(team -> this.get(player).setTeam(team));
        }
    }

    // ---------------------------------------------------------------- card

    public @Nullable BingoCard getCard() {
        return this.card;
    }

    public void setCard(BingoCard card) {
        this.card = card;
    }

    public long getStartTime() {
        return this.startTime;
    }

    public void setStartTime(long startTime) {
        this.startTime = startTime;
    }

    // ---------------------------------------------------------------- randomizer

    /**
     * Assigns every item a random other item (used by the randomizer settings).
     */
    public void shuffleRandomizer() {
        List<Material> items = Arrays.stream(Material.values())
                .filter(material -> material.isItem() && !material.isAir() && !material.name().startsWith("LEGACY_")
                        && !material.name().endsWith("_SPAWN_EGG") && material != Material.COMMAND_BLOCK)
                .toList();
        List<Material> shuffled = new ArrayList<>(items);
        Collections.shuffle(shuffled);
        for (int i = 0; i < items.size(); i++) {
            this.randomizedDrops.put(items.get(i), shuffled.get(i));
        }
    }

    public Material randomize(Material material) {
        return this.randomizedDrops.getOrDefault(material, material);
    }
}
