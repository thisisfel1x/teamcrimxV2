package de.fel1x.teamcrimx.crimxlobby.npc;

import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import de.fel1x.teamcrimx.crimxlobby.spawn.Spawn;
import de.fel1x.teamcrimx.crimxlobby.util.LobbyTextures;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.event.NpcInteractEvent;
import de.fel1x.teamcrimx.crimxpaper.npc.Npc;
import de.fel1x.teamcrimx.crimxpaper.npc.NpcManager;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.WanderingTrader;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The NPCs of the lobby: coin shop, quick join of MlgWars, Bingo, BedWars, ForceItemBattle and Keksturm and the "Selbsthilfezentrale" trader.
 */
public final class LobbyNpcs implements Listener {

    /** the color of the ForceItemBattle prefix */
    private static final TextColor FORCE_ITEM_BATTLE_COLOR = TextColor.color(0xF9A03F);
    /** the color of the Keksturm prefix */
    private static final TextColor KEKSTURM_COLOR = TextColor.color(0xC68642);

    private final CrimxLobby plugin;
    /** size of the spinning item above the NPC headers */
    private static final float ICON_SCALE = 0.6f;

    private final List<Entity> entities = new ArrayList<>();
    private final List<Npc> spawned = new ArrayList<>();
    private final GameMenu mlgWarsMenu;
    private final GameMenu bingoMenu;
    private final GameMenu bedWarsMenu;
    private final GameMenu forceItemBattleMenu;
    private final GameMenu keksturmMenu;

    private @Nullable Npc shopNpc;
    private @Nullable Npc mlgWarsNpc;
    private @Nullable Npc bingoNpc;
    private @Nullable Npc bedWarsNpc;
    private @Nullable Npc forceItemBattleNpc;
    private @Nullable Npc keksturmNpc;
    private @Nullable Entity dealer;

    public LobbyNpcs(CrimxLobby plugin) {
        this.plugin = plugin;
        GameVariants variants = this.plugin.getGameVariants();
        this.mlgWarsMenu = new GameMenu(plugin, "MlgWars - Wähle eine Teamgröße", List.of(
                new GameMenu.Option(variants.mlgWarsSolo(), 2, 4, () -> ItemBuilder.skull(LobbyTextures.SOLO), List.of()),
                new GameMenu.Option(variants.mlgWarsTeam(), 2, 6, () -> ItemBuilder.skull(LobbyTextures.TEAM), List.of())));
        this.bingoMenu = new GameMenu(plugin, "Bingo - Wähle eine Größe",
                GameMenu.sizeOptions(variants.bingo(), "size", org.bukkit.Material.MAP, org.bukkit.Material.FILLED_MAP));
        this.bedWarsMenu = new GameMenu(plugin, "BedWars - Wähle eine Größe",
                GameMenu.sizeOptions(variants.bedWars(), "mode", org.bukkit.Material.RED_BED, org.bukkit.Material.SANDSTONE));
        this.forceItemBattleMenu = new GameMenu(plugin, "ForceItemBattle - Wähle eine Größe",
                GameMenu.sizeOptions(variants.forceItemBattle(), "size", org.bukkit.Material.ITEM_FRAME, org.bukkit.Material.GLOW_ITEM_FRAME));
        this.keksturmMenu = new GameMenu(plugin, "Keksturm - Wähle eine Größe",
                GameMenu.sizeOptions(variants.keksturm(), "variant", org.bukkit.Material.COOKIE, org.bukkit.Material.BRICKS));

        // waiting players and servers change all the time: open menus follow every second
        List<GameMenu> menus = List.of(this.mlgWarsMenu, this.bingoMenu, this.bedWarsMenu, this.forceItemBattleMenu, this.keksturmMenu);
        Bukkit.getScheduler().runTaskTimer(plugin, () -> menus.forEach(GameMenu::tick), 20L, 20L);
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void spawn() {
        NpcManager npcs = CrimxPaper.getInstance().getNpcManager();

        Location shop = this.plugin.getSpawnManager().get(Spawn.SHOP_NPC);
        if (shop != null) {
            this.shopNpc = this.track(npcs.builder(shop)
                    .skin(LobbyTextures.SHOP_NPC_TEXTURE, LobbyTextures.SHOP_NPC_SIGNATURE)
                    .header(Component.text().append(Component.text("teamcrimx", NamedTextColor.AQUA))
                                    .append(Component.text("DE", NamedTextColor.AQUA, TextDecoration.BOLD))
                                    .append(Prefix.SEPARATOR).append(Component.text("Coinshop", NamedTextColor.AQUA)).build(),
                            Component.text("Heute gute Pleis", NamedTextColor.GRAY))
                    .icon(new ItemStack(Material.GOLD_INGOT), ICON_SCALE)
                    .spawn());
        }

        Location mlgWars = this.plugin.getSpawnManager().get(Spawn.MLGWARS_NPC);
        if (mlgWars != null) {
            this.mlgWarsNpc = this.track(npcs.builder(mlgWars)
                    .skin(LobbyTextures.MLGWARS_NPC_TEXTURE, LobbyTextures.MLGWARS_NPC_SIGNATURE)
                    .header(Component.text("Keine Zeit?", NamedTextColor.GRAY),
                            Component.text("Quickjoin!", TextColor.color(0x7417E4)),
                            Component.text("Falsche Größe?", NamedTextColor.GRAY),
                            Component.text("Server starten!", TextColor.color(0x03F102)))
                    .icon(new ItemStack(Material.WATER_BUCKET), ICON_SCALE)
                    .spawn());
        }

        Location bingo = this.plugin.getSpawnManager().get(Spawn.BINGO_NPC);
        if (bingo != null) {
            this.bingoNpc = this.spawnGameNpc(npcs, bingo, "bingo", Component.text("Bingo", NamedTextColor.GREEN), Material.FILLED_MAP);
        }

        Location bedWars = this.plugin.getSpawnManager().get(Spawn.BEDWARS_NPC);
        if (bedWars != null) {
            this.bedWarsNpc = this.spawnGameNpc(npcs, bedWars, "bedwars", Component.text("BedWars", NamedTextColor.RED), Material.RED_BED);
        }

        Location forceItemBattle = this.plugin.getSpawnManager().get(Spawn.FORCE_ITEM_BATTLE_NPC);
        if (forceItemBattle != null) {
            this.forceItemBattleNpc = this.spawnGameNpc(npcs, forceItemBattle, "forceitembattle",
                    Component.text("ForceItemBattle", FORCE_ITEM_BATTLE_COLOR), Material.ITEM_FRAME);
        }

        Location keksturm = this.plugin.getSpawnManager().get(Spawn.KEKSTURM_NPC);
        if (keksturm != null) {
            this.keksturmNpc = this.spawnGameNpc(npcs, keksturm, "keksturm", Component.text("Keksturm", KEKSTURM_COLOR), Material.COOKIE);
        }

        Location profile = this.plugin.getSpawnManager().get(Spawn.PROFILE_NPC);
        if (profile != null) {
            this.dealer = profile.getWorld().spawn(profile, WanderingTrader.class, trader -> {
                trader.setAI(false);
                trader.setSilent(true);
                trader.setInvulnerable(true);
                trader.setPersistent(false);
                trader.setCustomNameVisible(true);
                trader.customName(Component.text("Selbsthilfezentrale", TextColor.color(0x09A0DB)));
            });
            this.entities.add(this.dealer);
        }
    }

    /** Spawns all NPCs again, e.g. after a position was changed in the setup */
    public void respawn() {
        this.remove();
        this.shopNpc = null;
        this.mlgWarsNpc = null;
        this.bingoNpc = null;
        this.bedWarsNpc = null;
        this.forceItemBattleNpc = null;
        this.keksturmNpc = null;
        this.dealer = null;
        this.spawn();
    }

    public void remove() {
        this.spawned.forEach(Npc::remove);
        this.spawned.clear();
        this.entities.forEach(Entity::remove);
        this.entities.clear();
    }

    public boolean isDealer(Entity entity) {
        return entity.equals(this.dealer);
    }

    @EventHandler
    public void onNpcInteract(NpcInteractEvent event) {
        Player player = event.getPlayer();
        Npc npc = event.getNpc();
        if (this.plugin.getPlayers().isBuilding(player)) {
            return;
        }
        if (npc == this.shopNpc) {
            this.plugin.getCosmeticInventory().openShop(player);
        } else if (npc == this.mlgWarsNpc) {
            this.mlgWarsMenu.open(player);
        } else if (npc == this.bingoNpc) {
            this.bingoMenu.open(player);
        } else if (npc == this.bedWarsNpc) {
            this.bedWarsMenu.open(player);
        } else if (npc == this.forceItemBattleNpc) {
            this.forceItemBattleMenu.open(player);
        } else if (npc == this.keksturmNpc) {
            this.keksturmMenu.open(player);
        }
    }

    /**
     * NPC of a game with sizes. The skin comes from {@code <configKey>.npc-skin}, the MlgWars skin is the fallback.
     */
    private Npc spawnGameNpc(NpcManager npcs, Location location, String configKey, Component name, Material icon) {
        String texture = this.plugin.getConfig().getString(configKey + ".npc-skin.texture", "");
        String signature = this.plugin.getConfig().getString(configKey + ".npc-skin.signature", "");
        if (texture.isEmpty() || signature.isEmpty()) {
            texture = LobbyTextures.MLGWARS_NPC_TEXTURE;
            signature = LobbyTextures.MLGWARS_NPC_SIGNATURE;
        }
        return this.track(npcs.builder(location)
                .skin(texture, signature)
                .header(name,
                        Component.text("Quickjoin!", TextColor.color(0x7417E4)),
                        Component.text("Wähle deine Größe", NamedTextColor.GRAY))
                .icon(new ItemStack(icon), ICON_SCALE)
                .spawn());
    }

    private Npc track(Npc npc) {
        this.spawned.add(npc);
        return npc;
    }
}
