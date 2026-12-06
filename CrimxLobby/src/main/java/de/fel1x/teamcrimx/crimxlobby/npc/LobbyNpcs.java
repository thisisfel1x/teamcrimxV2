package de.fel1x.teamcrimx.crimxlobby.npc;

import com.github.juliarn.npclib.api.Npc;
import com.github.juliarn.npclib.api.event.InteractNpcEvent;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import de.fel1x.teamcrimx.crimxlobby.spawn.Spawn;
import de.fel1x.teamcrimx.crimxlobby.util.LobbyTextures;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.npc.NpcFactory;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.WanderingTrader;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The NPCs of the lobby: coin shop, quick join of MlgWars, Bingo, BedWars, ForceItemBattle and Keksturm and the "Selbsthilfezentrale" trader.
 */
public final class LobbyNpcs {

    /** the color of the ForceItemBattle prefix */
    private static final TextColor FORCE_ITEM_BATTLE_COLOR = TextColor.color(0xF9A03F);
    /** the color of the Keksturm prefix */
    private static final TextColor KEKSTURM_COLOR = TextColor.color(0xC68642);

    private final CrimxLobby plugin;
    private final List<Entity> entities = new ArrayList<>();
    private final GameMenu mlgWarsMenu;
    private final GameMenu bingoMenu;
    private final GameMenu bedWarsMenu;
    private final GameMenu forceItemBattleMenu;
    private final GameMenu keksturmMenu;

    private @Nullable Npc<World, Player, ItemStack, Plugin> shopNpc;
    private @Nullable Npc<World, Player, ItemStack, Plugin> mlgWarsNpc;
    private @Nullable Npc<World, Player, ItemStack, Plugin> bingoNpc;
    private @Nullable Npc<World, Player, ItemStack, Plugin> bedWarsNpc;
    private @Nullable Npc<World, Player, ItemStack, Plugin> forceItemBattleNpc;
    private @Nullable Npc<World, Player, ItemStack, Plugin> keksturmNpc;
    private @Nullable Entity dealer;
    private boolean handlerRegistered;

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
    }

    public void spawn() {
        NpcFactory factory = CrimxPaper.getInstance().getNpcFactory();

        Location shop = this.plugin.getSpawnManager().get(Spawn.SHOP_NPC);
        if (shop != null) {
            this.shopNpc = factory.spawn(shop, LobbyTextures.SHOP_NPC_TEXTURE, LobbyTextures.SHOP_NPC_SIGNATURE, true);
            this.entities.addAll(factory.spawnHeader(shop,
                    Component.text().append(Component.text("teamcrimx", NamedTextColor.AQUA))
                            .append(Component.text("DE", NamedTextColor.AQUA, TextDecoration.BOLD))
                            .append(Prefix.SEPARATOR).append(Component.text("Coinshop", NamedTextColor.AQUA)).build(),
                    Component.text("Heute gute Pleis", NamedTextColor.GRAY)));
        }

        Location mlgWars = this.plugin.getSpawnManager().get(Spawn.MLGWARS_NPC);
        if (mlgWars != null) {
            this.mlgWarsNpc = factory.spawn(mlgWars, LobbyTextures.MLGWARS_NPC_TEXTURE, LobbyTextures.MLGWARS_NPC_SIGNATURE, true);
            this.entities.addAll(factory.spawnHeader(mlgWars,
                    Component.text("Keine Zeit?", NamedTextColor.GRAY),
                    Component.text("Quickjoin!", TextColor.color(0x7417E4)),
                    Component.text("Falsche Größe?", NamedTextColor.GRAY),
                    Component.text("Server starten!", TextColor.color(0x03F102))));
        }

        Location bingo = this.plugin.getSpawnManager().get(Spawn.BINGO_NPC);
        if (bingo != null) {
            this.bingoNpc = this.spawnGameNpc(factory, bingo, "bingo", Component.text("Bingo", NamedTextColor.GREEN));
        }

        Location bedWars = this.plugin.getSpawnManager().get(Spawn.BEDWARS_NPC);
        if (bedWars != null) {
            this.bedWarsNpc = this.spawnGameNpc(factory, bedWars, "bedwars", Component.text("BedWars", NamedTextColor.RED));
        }

        Location forceItemBattle = this.plugin.getSpawnManager().get(Spawn.FORCE_ITEM_BATTLE_NPC);
        if (forceItemBattle != null) {
            this.forceItemBattleNpc = this.spawnGameNpc(factory, forceItemBattle, "forceitembattle",
                    Component.text("ForceItemBattle", FORCE_ITEM_BATTLE_COLOR));
        }

        Location keksturm = this.plugin.getSpawnManager().get(Spawn.KEKSTURM_NPC);
        if (keksturm != null) {
            this.keksturmNpc = this.spawnGameNpc(factory, keksturm, "keksturm", Component.text("Keksturm", KEKSTURM_COLOR));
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

        if (this.handlerRegistered) {
            return;
        }
        this.handlerRegistered = true;
        // npc-lib fires its events off the main thread
        factory.getPlatform().eventManager().registerEventHandler(InteractNpcEvent.class, event -> {
            Npc<World, Player, ItemStack, Plugin> npc = event.npc();
            Player player = event.player();
            if (event.hand() != InteractNpcEvent.Hand.MAIN_HAND) {
                return;
            }
            Tasks.sync(() -> this.handleInteract(player, npc));
        });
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
        if (this.shopNpc != null) {
            this.shopNpc.unlink();
        }
        if (this.mlgWarsNpc != null) {
            this.mlgWarsNpc.unlink();
        }
        if (this.bingoNpc != null) {
            this.bingoNpc.unlink();
        }
        if (this.bedWarsNpc != null) {
            this.bedWarsNpc.unlink();
        }
        if (this.forceItemBattleNpc != null) {
            this.forceItemBattleNpc.unlink();
        }
        if (this.keksturmNpc != null) {
            this.keksturmNpc.unlink();
        }
        this.entities.forEach(Entity::remove);
        this.entities.clear();
    }

    public boolean isDealer(Entity entity) {
        return entity.equals(this.dealer);
    }

    private void handleInteract(Player player, Npc<World, Player, ItemStack, Plugin> npc) {
        if (!player.isOnline() || this.plugin.getPlayers().isBuilding(player)) {
            return;
        }
        if (this.shopNpc != null && npc.entityId() == this.shopNpc.entityId()) {
            this.plugin.getCosmeticInventory().openShop(player);
        } else if (this.mlgWarsNpc != null && npc.entityId() == this.mlgWarsNpc.entityId()) {
            this.mlgWarsMenu.open(player);
        } else if (this.bingoNpc != null && npc.entityId() == this.bingoNpc.entityId()) {
            this.bingoMenu.open(player);
        } else if (this.bedWarsNpc != null && npc.entityId() == this.bedWarsNpc.entityId()) {
            this.bedWarsMenu.open(player);
        } else if (this.forceItemBattleNpc != null && npc.entityId() == this.forceItemBattleNpc.entityId()) {
            this.forceItemBattleMenu.open(player);
        } else if (this.keksturmNpc != null && npc.entityId() == this.keksturmNpc.entityId()) {
            this.keksturmMenu.open(player);
        }
    }

    /**
     * NPC of a game with sizes. The skin comes from {@code <configKey>.npc-skin}, the MlgWars skin is the fallback.
     */
    private Npc<World, Player, ItemStack, Plugin> spawnGameNpc(NpcFactory factory, Location location, String configKey, Component name) {
        String texture = this.plugin.getConfig().getString(configKey + ".npc-skin.texture", "");
        String signature = this.plugin.getConfig().getString(configKey + ".npc-skin.signature", "");
        if (texture.isEmpty() || signature.isEmpty()) {
            texture = LobbyTextures.MLGWARS_NPC_TEXTURE;
            signature = LobbyTextures.MLGWARS_NPC_SIGNATURE;
        }
        Npc<World, Player, ItemStack, Plugin> npc = factory.spawn(location, texture, signature, true);
        this.entities.addAll(factory.spawnHeader(location, name,
                Component.text("Quickjoin!", TextColor.color(0x7417E4)),
                Component.text("Wähle deine Größe", NamedTextColor.GRAY)));
        return npc;
    }
}
