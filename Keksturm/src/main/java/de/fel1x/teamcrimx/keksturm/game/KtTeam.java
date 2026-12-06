package de.fel1x.teamcrimx.keksturm.game;

import net.kyori.adventure.audience.Audience;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.game.team.SelectableTeam;
import de.fel1x.teamcrimx.keksturm.arena.TeamConfig;
import de.fel1x.teamcrimx.keksturm.machine.MachineType;
import de.fel1x.teamcrimx.keksturm.tower.Tower;
import de.fel1x.teamcrimx.keksturm.upgrade.Upgrade;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A team of the round: its players, the team account, its upgrades and its tower.
 */
public final class KtTeam implements SelectableTeam {

    private final TeamColor color;
    private TeamConfig config;
    private final int maxPlayers;
    // read by the asynchronous chat
    private final List<KtPlayer> players = new CopyOnWriteArrayList<>();
    private final Map<Upgrade, Integer> upgrades = new EnumMap<>(Upgrade.class);
    private final Map<MachineType, Integer> machinesBought = new EnumMap<>(MachineType.class);
    /** last guard warning per enemy, so the team is not spammed */
    private final Map<UUID, Long> guardWarnings = new HashMap<>();
    private int account;
    private @Nullable Tower tower;

    public KtTeam(TeamColor color, TeamConfig config, int maxPlayers) {
        this.color = color;
        this.config = config;
        this.maxPlayers = maxPlayers;
    }

    public TeamColor getColor() {
        return this.color;
    }

    public TeamConfig getConfig() {
        return this.config;
    }

    /** Another map was forced: same color, new positions */
    public void setConfig(TeamConfig config) {
        this.config = config;
    }

    /** {@code Team Rot} in the team color */
    @Override
    public Component getDisplayName() {
        return Component.text("Team " + this.color.getDisplayName(), this.color.getTextColor());
    }

    /** {@code Rot} in the team color */
    public Component getShortName() {
        return Messages.text(this.color.getDisplayName(), this.color.getTextColor());
    }

    /** @return the online members */
    @Override
    public List<Player> getMembers() {
        return this.players.stream().map(KtPlayer::getPlayer).filter(Objects::nonNull).toList();
    }

    /** @return all members, also those who left during the round */
    public List<KtPlayer> getPlayers() {
        return this.players;
    }

    @Override
    public int getMaxPlayers() {
        return this.maxPlayers;
    }

    @Override
    public boolean isFull() {
        return this.players.size() >= this.maxPlayers;
    }

    public boolean isEmpty() {
        return this.players.isEmpty();
    }

    /** @return the team members in the match, for messages, titles and sounds to the team only */
    public Audience audience() {
        return Audience.audience(this.getMembers());
    }

    /** @return {@code true} if all players of the team left the round */
    public boolean isAbandoned() {
        return this.getMembers().isEmpty();
    }

    @Override
    public ItemStack getIcon() {
        return new ItemStack(this.color.getWool(), Math.max(1, this.players.size()));
    }

    // ---------------------------------------------------------------- account

    public int getAccount() {
        return this.account;
    }

    public void deposit(int cookies) {
        this.account += cookies;
    }

    /** @return {@code false} if the account does not hold enough cookies */
    public boolean withdraw(int cookies) {
        if (this.account < cookies) {
            return false;
        }
        this.account -= cookies;
        return true;
    }

    // ---------------------------------------------------------------- upgrades and machines

    public int getLevel(Upgrade upgrade) {
        return this.upgrades.getOrDefault(upgrade, 0);
    }

    public boolean has(Upgrade upgrade) {
        return this.getLevel(upgrade) > 0;
    }

    public void setLevel(Upgrade upgrade, int level) {
        this.upgrades.put(upgrade, level);
    }

    public int getMachinesBought(MachineType type) {
        return this.machinesBought.getOrDefault(type, 0);
    }

    public void addMachineBought(MachineType type) {
        this.machinesBought.merge(type, 1, Integer::sum);
    }

    /**
     * @return {@code true} if the enemy should be reported again (at most every few seconds)
     */
    public boolean shouldWarn(UUID enemy, long cooldownMillis) {
        long now = System.currentTimeMillis();
        Long last = this.guardWarnings.get(enemy);
        if (last != null && now - last < cooldownMillis) {
            return false;
        }
        this.guardWarnings.put(enemy, now);
        return true;
    }

    // ---------------------------------------------------------------- tower

    /** @return the tower, {@code null} before the round */
    public @Nullable Tower getTower() {
        return this.tower;
    }

    public void setTower(@Nullable Tower tower) {
        this.tower = tower;
    }
}
