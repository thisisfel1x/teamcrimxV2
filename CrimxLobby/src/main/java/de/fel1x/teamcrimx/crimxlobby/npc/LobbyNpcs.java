package de.fel1x.teamcrimx.crimxlobby.npc;

import com.github.juliarn.npclib.api.Npc;
import com.github.juliarn.npclib.api.event.InteractNpcEvent;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import de.fel1x.teamcrimx.crimxlobby.spawn.Spawn;
import de.fel1x.teamcrimx.crimxlobby.util.LobbyTextures;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.npc.NpcFactory;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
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

    private static final TextColor QUICK_JOIN_COLOR = TextColor.color(0x6D66F8);
    private static final TextColor SERVER_COLOR = TextColor.color(0x4995FB);
    /** the color of the ForceItemBattle prefix */
    private static final TextColor FORCE_ITEM_BATTLE_COLOR = TextColor.color(0xF9A03F);
    /** the color of the Keksturm prefix */
    private static final TextColor KEKSTURM_COLOR = TextColor.color(0xC68642);

    private final CrimxLobby plugin;
    private final List<Entity> entities = new ArrayList<>();
    private final Gui mlgWarsGui;
    private final Gui bingoGui;
    private final Gui bedWarsGui;
    private final Gui forceItemBattleGui;
    private final Gui keksturmGui;

    private @Nullable Npc<World, Player, ItemStack, Plugin> shopNpc;
    private @Nullable Npc<World, Player, ItemStack, Plugin> mlgWarsNpc;
    private @Nullable Npc<World, Player, ItemStack, Plugin> bingoNpc;
    private @Nullable Npc<World, Player, ItemStack, Plugin> bedWarsNpc;
    private @Nullable Npc<World, Player, ItemStack, Plugin> forceItemBattleNpc;
    private @Nullable Npc<World, Player, ItemStack, Plugin> keksturmNpc;
    private @Nullable Entity dealer;

    public LobbyNpcs(CrimxLobby plugin) {
        this.plugin = plugin;
        this.mlgWarsGui = this.createMlgWarsGui();
        this.bingoGui = this.createSizeGui("Bingo", this.plugin.getGameVariants().bingo(), "size",
                org.bukkit.Material.MAP, org.bukkit.Material.FILLED_MAP);
        this.bedWarsGui = this.createSizeGui("BedWars", this.plugin.getGameVariants().bedWars(), "mode",
                org.bukkit.Material.RED_BED, org.bukkit.Material.SANDSTONE);
        this.forceItemBattleGui = this.createSizeGui("ForceItemBattle", this.plugin.getGameVariants().forceItemBattle(), "size",
                org.bukkit.Material.ITEM_FRAME, org.bukkit.Material.GLOW_ITEM_FRAME);
        this.keksturmGui = this.createSizeGui("Keksturm", this.plugin.getGameVariants().keksturm(), "variant",
                org.bukkit.Material.COOKIE, org.bukkit.Material.BRICKS);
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
            this.mlgWarsGui.open(player);
        } else if (this.bingoNpc != null && npc.entityId() == this.bingoNpc.entityId()) {
            this.bingoGui.open(player);
        } else if (this.bedWarsNpc != null && npc.entityId() == this.bedWarsNpc.entityId()) {
            this.bedWarsGui.open(player);
        } else if (this.forceItemBattleNpc != null && npc.entityId() == this.forceItemBattleNpc.entityId()) {
            this.forceItemBattleGui.open(player);
        } else if (this.keksturmNpc != null && npc.entityId() == this.keksturmNpc.entityId()) {
            this.keksturmGui.open(player);
        }
    }

    private Gui createMlgWarsGui() {
        Gui gui = Gui.gui().title(Component.text("● Wähle eine Teamgröße")).rows(3).disableAllInteractions().create();
        gui.getFiller().fill(new GuiItem(new ItemBuilder(org.bukkit.Material.GRAY_STAINED_GLASS_PANE)
                .setName(Component.empty()).toItemStack()));

        gui.setItem(2, 4, this.modeItem(LobbyTextures.SOLO, this.plugin.getGameVariants().mlgWarsSolo()));
        gui.setItem(2, 6, this.modeItem(LobbyTextures.TEAM, this.plugin.getGameVariants().mlgWarsTeam()));
        return gui;
    }

    private GuiItem modeItem(String texture, QuickJoinVariant mode) {
        ItemStack item = ItemBuilder.skull(texture)
                .setName(Messages.join(NamedTextColor.GRAY, "Starte einen ",
                        Messages.text(mode.displayName() + " Server", SERVER_COLOR)))
                .setLore(Messages.join(NamedTextColor.GRAY, "Falls verfügbar ", Messages.text("» ", NamedTextColor.DARK_GRAY),
                        Messages.text("Quickjoin!", QUICK_JOIN_COLOR)))
                .toItemStack();
        return new GuiItem(item, event -> {
            if (event.getWhoClicked() instanceof Player player) {
                player.closeInventory();
                this.plugin.getQuickJoin().request(player, mode);
            }
        });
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

    /**
     * Size selection of a game; the size ({@code <teams>x<players>}) is the start property {@code propertyKey}.
     */
    private Gui createSizeGui(String game, List<QuickJoinVariant> variants, String propertyKey,
                              org.bukkit.Material soloIcon, org.bukkit.Material teamIcon) {
        Gui gui = Gui.gui().title(Component.text("● " + game + " - Wähle eine Größe")).rows(3).disableAllInteractions().create();
        gui.getFiller().fill(new GuiItem(new ItemBuilder(org.bukkit.Material.GRAY_STAINED_GLASS_PANE)
                .setName(Component.empty()).toItemStack()));

        // centered in the middle row
        int column = 5 - variants.size() / 2;
        for (QuickJoinVariant variant : variants) {
            String size = variant.startProperties().get(propertyKey).toString();
            String[] split = size.split("x");
            int teams = Integer.parseInt(split[0]);
            int players = Integer.parseInt(split[1]);

            ItemStack item = new ItemBuilder(players > 1 ? teamIcon : soloIcon,
                    Math.min(teams, 64))
                    .setName(Messages.join(NamedTextColor.GRAY, "Starte einen ", Messages.text(variant.displayName() + " Server", SERVER_COLOR)))
                    .setLore(Component.empty(),
                            Messages.join(NamedTextColor.GRAY, Messages.hl(teams), " Teams", Prefix.SEPARATOR,
                                    Messages.hl(players), players == 1 ? " Spieler" : " Spieler pro Team"),
                            Messages.join(NamedTextColor.GRAY, "Falls verfügbar ", Messages.text("» ", NamedTextColor.DARK_GRAY),
                                    Messages.text("Quickjoin!", QUICK_JOIN_COLOR)))
                    .toItemStack();
            gui.setItem(2, column++, new GuiItem(item, event -> {
                if (event.getWhoClicked() instanceof Player player) {
                    player.closeInventory();
                    this.plugin.getQuickJoin().request(player, variant);
                }
            }));
            if (column == 5 && variants.size() % 2 == 0) {
                column++; // keep the middle slot free for an even number of sizes
            }
        }
        return gui;
    }
}
