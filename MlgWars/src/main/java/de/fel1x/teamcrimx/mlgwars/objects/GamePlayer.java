package de.fel1x.teamcrimx.mlgwars.objects;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.mlgwars.Data;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.enums.Spawns;
import de.fel1x.teamcrimx.mlgwars.kit.rework.InventoryKitManager;
import de.fel1x.teamcrimx.mlgwars.kit.rework.Kit;
import de.fel1x.teamcrimx.mlgwars.kit.rework.KitRegistry;
import de.fel1x.teamcrimx.mlgwars.stats.StatsService;
import de.fel1x.teamcrimx.mlgwars.utils.MlgActionbar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/**
 * Everything MlgWars knows about an online player. The database values are loaded once on join
 * and kept in memory; changes are written back asynchronously.
 */
public class GamePlayer {

    public static final int SLOT_KIT_SELECTION = 0;
    public static final int SLOT_TEAM_SELECTION = 1;
    public static final int SLOT_FORCEMAP = 2;
    public static final int SLOT_MODE_VOTE = 7;
    public static final int SLOT_SELECTED_KIT = 8;

    private static final ItemStack KIT_SELECTION = new ItemBuilder(Material.CHEST_MINECART)
            .setName(Messages.itemName("Kitauswahl", NamedTextColor.GREEN)).toItemStack();
    private static final ItemStack TEAM_SELECTION = new ItemBuilder(Material.AMETHYST_SHARD)
            .setName(Messages.itemName("Teamauswahl", NamedTextColor.YELLOW)).toItemStack();
    private static final ItemStack FORCEMAP = new ItemBuilder(Material.REDSTONE_TORCH)
            .setName(Messages.itemName("Forcemap", NamedTextColor.RED)).toItemStack();
    private static final ItemStack MODE_VOTE = new ItemBuilder(Material.GLOW_BERRIES)
            .setName(Messages.itemName("Für Spielmodus abstimmen", NamedTextColor.WHITE)).toItemStack();
    private static final ItemStack SPECTATOR_COMPASS = new ItemBuilder(Material.COMPASS)
            .setName(Messages.itemName("Spieler beobachten", NamedTextColor.GREEN)).toItemStack();

    private final MlgWars mlgWars;
    private final Data data;
    private final Player player;
    private final MlgActionbar mlgActionbar;

    private boolean loaded;
    private Stats stats = Stats.EMPTY;
    private final Set<KitRegistry> boughtKits = EnumSet.of(KitRegistry.STARTER);
    private KitRegistry selectedKit = KitRegistry.STARTER;
    private Component chatName;

    private @Nullable Kit activeKit;
    private int playerMlgWarsTeamId = -1;
    private int gameKills;
    private boolean hasWrittenGG;
    private boolean actionbarOverridden;

    public GamePlayer(MlgWars mlgWars, Player player) {
        this.mlgWars = mlgWars;
        this.data = mlgWars.getData();
        this.player = player;
        this.mlgActionbar = new MlgActionbar(this);
        this.chatName = Component.text(player.getName(), NamedTextColor.GRAY);
        this.data.getGamePlayers().put(player.getUniqueId(), this);
    }

    // ---------------------------------------------------------------- database

    /**
     * Loads statistics, kits and the rank colored name off the main thread.
     */
    public void load() {
        UUID uniqueId = this.player.getUniqueId();
        String name = this.player.getName();
        boolean allKits = this.player.hasPermission("mlgwars.kits");

        Tasks.async(() -> {
            StatsService.PlayerData playerData = this.mlgWars.getStatsService().load(uniqueId, name, allKits);
            this.chatName = CrimxAPI.get().network().getDisplayName(uniqueId);
            return playerData;
        }, playerData -> {
            this.stats = playerData.stats();
            this.boughtKits.addAll(playerData.boughtKits());
            this.selectedKit = playerData.selectedKit();
            this.loaded = true;

            if (this.player.isOnline() && this.mlgWars.getGamestateHandler().isLobbyPhase()) {
                this.showSelectedKit();
            }
        });
    }

    public boolean isLoaded() {
        return this.loaded;
    }

    public Stats getStats() {
        return this.stats;
    }

    /**
     * Counts a kill, death, played or won game - in memory and in the database.
     *
     * @param field one of the field constants of {@link StatsService}
     */
    public void incrementStat(String field) {
        this.stats = switch (field) {
            case StatsService.KILLS -> new Stats(this.stats.kills() + 1, this.stats.deaths(), this.stats.gamesPlayed(),
                    this.stats.gamesWon(), this.stats.placement());
            case StatsService.DEATHS -> new Stats(this.stats.kills(), this.stats.deaths() + 1, this.stats.gamesPlayed(),
                    this.stats.gamesWon(), this.stats.placement());
            case StatsService.GAMES_PLAYED -> new Stats(this.stats.kills(), this.stats.deaths(),
                    this.stats.gamesPlayed() + 1, this.stats.gamesWon(), this.stats.placement());
            case StatsService.GAMES_WON -> new Stats(this.stats.kills(), this.stats.deaths(), this.stats.gamesPlayed(),
                    this.stats.gamesWon() + 1, this.stats.placement());
            default -> throw new IllegalArgumentException(field);
        };

        UUID uniqueId = this.player.getUniqueId();
        Tasks.async(() -> this.mlgWars.getStatsService().increment(uniqueId, field));
    }

    public void addTournamentPoints(int points) {
        UUID uniqueId = this.player.getUniqueId();
        String name = this.player.getName();
        Tasks.async(() -> this.mlgWars.getStatsService().addTournamentPoints(uniqueId, name, points));
    }

    /**
     * Gives coins to the player (off the main thread, atomic).
     */
    public void addCoins(int amount) {
        UUID uniqueId = this.player.getUniqueId();
        Tasks.async(() -> CrimxAPI.get().coins().add(uniqueId, amount));
    }

    // ---------------------------------------------------------------- kits

    public Set<KitRegistry> getBoughtKits() {
        return this.boughtKits;
    }

    public KitRegistry getSelectedKit() {
        return this.selectedKit;
    }

    public InventoryKitManager.InventoryKit getSelectedInventoryKit() {
        return this.mlgWars.getInventoryKitManager().get(this.selectedKit);
    }

    public void setSelectedKit(KitRegistry kit) {
        this.selectedKit = kit;
        this.showSelectedKit();

        UUID uniqueId = this.player.getUniqueId();
        Tasks.async(() -> this.mlgWars.getStatsService().setSelectedKit(uniqueId, kit));
    }

    private void showSelectedKit() {
        this.player.getInventory().setItem(SLOT_SELECTED_KIT, this.getSelectedInventoryKit().toItemStack());
        this.mlgWars.getScoreboardHandler().updateKit(this.player);
    }

    /**
     * Buys a kit. The coins are only removed if the balance is high enough.
     */
    public void unlockKit(KitRegistry kit) {
        this.player.closeInventory();
        if (this.boughtKits.contains(kit)) {
            return;
        }

        InventoryKitManager.InventoryKit inventoryKit = this.mlgWars.getInventoryKitManager().get(kit);
        UUID uniqueId = this.player.getUniqueId();

        Tasks.async(() -> {
            boolean paid = CrimxAPI.get().coins().remove(uniqueId, inventoryKit.getKitCost()).isPresent();
            if (paid) {
                this.mlgWars.getStatsService().unlockKit(uniqueId, kit);
            }
            return paid;
        }, paid -> {
            if (!paid) {
                this.player.playSound(this.player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 2, 0.5f);
                this.player.sendMessage(Messages.error(Prefix.MLGWARS, "Du hast nicht genügend Coins"));
                return;
            }

            this.boughtKits.add(kit);
            this.mlgWars.getKitInventory().invalidate(this.player);
            this.player.playSound(this.player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 2, 0.5f);
            this.player.sendMessage(Messages.info(Prefix.MLGWARS, "Du hast erfolgreich [",
                    inventoryKit.getKitName(), "] freigeschaltet"));
            if (this.mlgWars.getGamestateHandler().isLobbyPhase()) {
                this.setSelectedKit(kit);
            }
        });
    }

    public @Nullable Kit getActiveKit() {
        return this.activeKit;
    }

    public void setActiveKit(@Nullable Kit activeKit) {
        this.activeKit = activeKit;
    }

    public void disableKit() {
        if (this.activeKit != null) {
            try {
                this.activeKit.disableKit();
            } catch (RuntimeException exception) {
                this.mlgWars.getSLF4JLogger().warn("Could not disable kit of {}", this.player.getName(), exception);
            }
            this.activeKit = null;
        }
    }

    // ---------------------------------------------------------------- teams

    public int getPlayerMlgWarsTeamId() {
        return this.playerMlgWarsTeamId;
    }

    public @Nullable MlgWarsTeam getTeam() {
        return this.data.getGameTeams().get(this.playerMlgWarsTeamId);
    }

    /**
     * Moves the player into a team.
     *
     * @return {@code false} if the team is full or the player is already a member
     */
    public boolean setTeam(MlgWarsTeam team) {
        if (team.getId() == this.playerMlgWarsTeamId || team.isFull()) {
            return false;
        }
        this.leaveTeam();
        this.playerMlgWarsTeamId = team.getId();
        team.getTeamPlayers().add(this.player);
        return true;
    }

    public void leaveTeam() {
        MlgWarsTeam team = this.getTeam();
        if (team != null) {
            team.getTeamPlayers().remove(this.player);
            team.getAlivePlayers().remove(this.player);
        }
        this.playerMlgWarsTeamId = -1;
    }

    /** Forgets the team without touching it - used when all teams were rebuilt. */
    public void clearTeam() {
        this.playerMlgWarsTeamId = -1;
    }

    // ---------------------------------------------------------------- state

    public Player getPlayer() {
        return this.player;
    }

    public boolean isPlayer() {
        return this.data.getPlayers().contains(this.player);
    }

    public boolean isSpectator() {
        return this.data.getSpectators().contains(this.player);
    }

    public int getGameKills() {
        return this.gameKills;
    }

    public void addGameKill() {
        this.gameKills++;
    }

    public Component getChatName() {
        return this.chatName;
    }

    public MlgActionbar getMlgActionbar() {
        return this.mlgActionbar;
    }

    public boolean isActionbarOverridden() {
        return this.actionbarOverridden;
    }

    public void setActionbarOverridden(boolean actionbarOverridden) {
        this.actionbarOverridden = actionbarOverridden;
    }

    public boolean hasWrittenGG() {
        return this.hasWrittenGG;
    }

    public void setHasWrittenGG(boolean hasWrittenGG) {
        this.hasWrittenGG = hasWrittenGG;
    }

    // ---------------------------------------------------------------- player handling

    /**
     * Resets inventory, health, effects and visibility.
     */
    public void reset() {
        this.player.getInventory().clear();
        this.player.getInventory().setArmorContents(null);
        this.player.setGameMode(GameMode.ADVENTURE);
        this.player.setHealth(this.player.getAttribute(Attribute.MAX_HEALTH).getValue());
        this.player.setFoodLevel(20);
        this.player.setLevel(0);
        this.player.setExp(0);
        this.player.setFireTicks(0);
        this.player.setGlowing(false);
        this.player.setAllowFlight(false);
        this.player.setFlying(false);
        this.player.getActivePotionEffects().forEach(effect -> this.player.removePotionEffect(effect.getType()));

        for (Player other : Bukkit.getOnlinePlayers()) {
            other.showPlayer(this.mlgWars, this.player);
            this.player.showPlayer(this.mlgWars, other);
        }
    }

    public void setJoinItems() {
        this.player.getInventory().setItem(SLOT_KIT_SELECTION, KIT_SELECTION);
        this.player.getInventory().setItem(SLOT_TEAM_SELECTION, TEAM_SELECTION);
        if (this.player.hasPermission("mlgwars.forcemap")) {
            this.player.getInventory().setItem(SLOT_FORCEMAP, FORCEMAP);
        }
        if (this.mlgWars.getTeamSize() == 1) {
            this.player.getInventory().setItem(SLOT_MODE_VOTE, MODE_VOTE);
        }
        this.player.getInventory().setItem(SLOT_SELECTED_KIT, this.getSelectedInventoryKit().toItemStack());
    }

    public void teleport(Spawns spawn) {
        Location location = spawn.getLocation();
        if (location == null) {
            this.player.sendMessage(Messages.error(Prefix.MLGWARS, "Dieser Spawn wurde nicht gesetzt"));
            return;
        }
        this.player.teleport(location);
    }

    /**
     * Turns the player into an invisible, flying spectator who is hidden from living players.
     */
    public void activateSpectatorMode() {
        this.data.getPlayers().remove(this.player);
        if (!this.data.getSpectators().contains(this.player)) {
            this.data.getSpectators().add(this.player);
        }

        this.reset();
        this.player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0, true, false));
        this.player.setAllowFlight(true);
        this.player.setFlying(true);
        this.player.getInventory().setItem(0, SPECTATOR_COMPASS);
        this.player.playerListName(Component.text().decorate(TextDecoration.ITALIC)
                .append(Component.text("[", NamedTextColor.DARK_GRAY))
                .append(Component.text("✖", NamedTextColor.DARK_RED))
                .append(Component.text("] ", NamedTextColor.DARK_GRAY))
                .append(Component.text(this.player.getName(), NamedTextColor.GRAY)).build());

        for (Player alive : this.data.getPlayers()) {
            alive.hidePlayer(this.mlgWars, this.player);
        }
        for (Player spectator : this.data.getSpectators()) {
            this.player.showPlayer(this.mlgWars, spectator);
        }
    }
}
