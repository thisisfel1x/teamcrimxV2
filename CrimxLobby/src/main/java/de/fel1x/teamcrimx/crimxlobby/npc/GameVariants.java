package de.fel1x.teamcrimx.crimxlobby.npc;

import de.fel1x.teamcrimx.crimxapi.network.ServerInfo;
import java.util.stream.Stream;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * The quick join variants of all games, built from the lobby configuration.
 */
public final class GameVariants {

    private final QuickJoinVariant mlgWarsSolo;
    private final QuickJoinVariant mlgWarsTeam;
    private final List<QuickJoinVariant> bingo;
    private final List<QuickJoinVariant> bedWars;
    private final String forceItemBattleTask;
    private final List<QuickJoinVariant> forceItemBattle;
    private final List<QuickJoinVariant> keksturm;
    /** game name -> task, for servers started in setup mode */
    private final Map<String, String> tasks;

    public GameVariants(FileConfiguration config) {
        String mlgWarsTask = config.getString("mlgwars.task", "MlgWars");
        this.mlgWarsSolo = mlgWars(mlgWarsTask, false);
        this.mlgWarsTeam = mlgWars(mlgWarsTask, true);

        String bingoTask = config.getString("bingo.task", "Bingo");
        // Bingo publishes its size as "size" and reads the requested size from the same key
        this.bingo = config.getStringList("bingo.sizes").stream()
                .map(size -> QuickJoinVariant.byProperty("bingo-" + size, bingoTask, "Bingo " + size, "size", size))
                .toList();

        String bedWarsTask = config.getString("bedwars.task", "BedWars");
        // BedWars publishes its mode as "mode" and reads the requested mode from the same key
        this.bedWars = config.getStringList("bedwars.modes").stream()
                .map(mode -> QuickJoinVariant.byProperty("bedwars-" + mode, bedWarsTask, "BedWars " + mode, "mode", mode))
                .toList();

        this.forceItemBattleTask = config.getString("forceitembattle.task", "ForceItemBattle");
        // ForceItemBattle publishes its size as "size" and reads the requested size from the same key
        this.forceItemBattle = config.getStringList("forceitembattle.sizes").stream()
                .map(this::forceItemBattle)
                .toList();

        String keksturmTask = config.getString("keksturm.task", "Keksturm");
        // Keksturm publishes its variant as "variant" and reads the requested variant from the same key
        this.tasks = Map.of("mlgwars", mlgWarsTask, "bingo", bingoTask, "bedwars", bedWarsTask,
                "forceitembattle", this.forceItemBattleTask, "keksturm", keksturmTask);
        this.keksturm = config.getStringList("keksturm.variants").stream()
                .map(variant -> QuickJoinVariant.byProperty("keksturm-" + variant, keksturmTask, "Keksturm " + variant, "variant", variant))
                .toList();
    }

    /**
     * A ForceItemBattle variant of any size, also custom sizes admins start with {@code /forceitembattle}.
     *
     * @param size {@code <teams>x<players per team>}
     */
    public QuickJoinVariant forceItemBattle(String size) {
        return QuickJoinVariant.byProperty("forceitembattle-" + size, this.forceItemBattleTask, "ForceItemBattle " + size, "size", size);
    }

    /**
     * A running MlgWars server publishes its team size ("teamSize"); a server which is still booting
     * is only known by the mode it was requested with ("team").
     */
    private static QuickJoinVariant mlgWars(String task, boolean team) {
        return new QuickJoinVariant(team ? "mlgwars-team" : "mlgwars-solo", task, team ? "Team" : "Solo",
                Map.of("team", team), server -> server.task().equalsIgnoreCase(task) && isTeam(server) == team);
    }

    private static boolean isTeam(ServerInfo server) {
        if (server.hasProperty("teamSize")) {
            return server.intProperty("teamSize", 1) > 1;
        }
        return server.booleanProperty("team", false);
    }

    public QuickJoinVariant mlgWarsSolo() {
        return this.mlgWarsSolo;
    }

    public QuickJoinVariant mlgWarsTeam() {
        return this.mlgWarsTeam;
    }

    public List<QuickJoinVariant> bingo() {
        return this.bingo;
    }

    public List<QuickJoinVariant> bedWars() {
        return this.bedWars;
    }

    public List<QuickJoinVariant> forceItemBattle() {
        return this.forceItemBattle;
    }

    public List<QuickJoinVariant> keksturm() {
        return this.keksturm;
    }

    /**
     * @return the variant with the given id, also custom ForceItemBattle sizes, {@code null} if unknown
     */
    public @Nullable QuickJoinVariant byId(String id) {
        if (id.startsWith("forceitembattle-")) {
            return this.forceItemBattle(id.substring("forceitembattle-".length()));
        }
        return Stream.of(List.of(this.mlgWarsSolo, this.mlgWarsTeam), this.bingo, this.bedWars, this.keksturm)
                .flatMap(List::stream).filter(variant -> variant.id().equals(id)).findFirst().orElse(null);
    }

    /** @return the tasks of all games by their lower case name */
    public Map<String, String> tasks() {
        return this.tasks;
    }
}
