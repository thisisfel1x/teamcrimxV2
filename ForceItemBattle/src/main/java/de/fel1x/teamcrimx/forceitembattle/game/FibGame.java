package de.fel1x.teamcrimx.forceitembattle.game;

import de.fel1x.teamcrimx.forceitembattle.team.FibTeam;
import de.fel1x.teamcrimx.forceitembattle.team.TeamColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * State of the round: teams and players. Main thread only, except the reads of the asynchronous chat.
 */
public final class FibGame {

    private final GameSize size;
    private final List<FibTeam> teams = new ArrayList<>();
    private final Map<UUID, FibPlayer> players = new ConcurrentHashMap<>();

    public FibGame(GameSize size) {
        this.size = size;
        TeamColor[] colors = TeamColor.values();
        for (int i = 0; i < size.teams(); i++) {
            this.teams.add(new FibTeam(i, colors[i], size.teamSize()));
        }
    }

    public GameSize getSize() {
        return this.size;
    }

    // ---------------------------------------------------------------- players

    /** @return the known player or a new one */
    public FibPlayer join(Player player) {
        return this.players.computeIfAbsent(player.getUniqueId(), key -> new FibPlayer(player));
    }

    public @Nullable FibPlayer get(Player player) {
        return this.players.get(player.getUniqueId());
    }

    public @Nullable FibPlayer get(UUID uniqueId) {
        return this.players.get(uniqueId);
    }

    /** Forgets the player completely (left the waiting lobby, spectator left) */
    public void remove(UUID uniqueId) {
        FibPlayer fibPlayer = this.players.remove(uniqueId);
        if (fibPlayer != null) {
            fibPlayer.setTeam(null);
        }
    }

    public Collection<FibPlayer> getPlayers() {
        return this.players.values();
    }

    /** @return {@code true} if the player takes part in the round (before the start: everybody in the waiting lobby) */
    public boolean isPlaying(Player player) {
        FibPlayer fibPlayer = this.get(player);
        return fibPlayer != null && !fibPlayer.isSpectator();
    }

    /** @return online players who take part in the round */
    public List<Player> getPlaying() {
        return this.players.values().stream().filter(fibPlayer -> !fibPlayer.isSpectator())
                .map(FibPlayer::getPlayer).filter(Objects::nonNull).toList();
    }

    // ---------------------------------------------------------------- teams

    public List<FibTeam> getTeams() {
        return this.teams;
    }

    /** @return teams with at least one member */
    public List<FibTeam> getActiveTeams() {
        return this.teams.stream().filter(team -> !team.isEmpty()).toList();
    }

    /**
     * @return active teams, best first: most items, on a tie the team that reached its score earlier
     */
    public List<FibTeam> getRanking() {
        return this.getActiveTeams().stream()
                .sorted(Comparator.comparingInt(FibTeam::getFoundCount).reversed()
                        .thenComparingLong(FibTeam::getLastFoundTimestamp))
                .toList();
    }

    /**
     * Puts every player without a team into the team with the fewest members, so players are spread across
     * empty teams first and teams are only filled up when no empty team is left.
     *
     * @return players for whom no team had room
     */
    public List<FibPlayer> assignMissingTeams() {
        List<FibPlayer> withoutTeam = new ArrayList<>(this.players.values().stream()
                .filter(fibPlayer -> !fibPlayer.isSpectator() && fibPlayer.getTeam() == null).toList());
        Collections.shuffle(withoutTeam);
        List<FibTeam> shuffledTeams = new ArrayList<>(this.teams);
        Collections.shuffle(shuffledTeams);

        List<FibPlayer> withoutSpace = new ArrayList<>();
        for (FibPlayer fibPlayer : withoutTeam) {
            // min() returns the first of equally small teams, the shuffled order keeps it random
            Optional<FibTeam> target = shuffledTeams.stream().filter(team -> !team.isFull())
                    .min(Comparator.comparingInt(team -> team.getPlayers().size()));
            if (target.isPresent()) {
                fibPlayer.setTeam(target.get());
            } else {
                withoutSpace.add(fibPlayer);
            }
        }
        return withoutSpace;
    }
}
