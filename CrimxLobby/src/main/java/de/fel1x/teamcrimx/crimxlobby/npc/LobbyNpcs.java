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
 * The NPCs of the lobby: coin shop, MlgWars quick join and the "Selbsthilfezentrale" trader.
 */
public final class LobbyNpcs {

    private static final TextColor QUICK_JOIN_COLOR = TextColor.color(0x6D66F8);
    private static final TextColor SERVER_COLOR = TextColor.color(0x4995FB);

    private final CrimxLobby plugin;
    private final List<Entity> entities = new ArrayList<>();
    private final Gui mlgWarsGui;
    private final Gui bingoGui;

    private @Nullable Npc<World, Player, ItemStack, Plugin> shopNpc;
    private @Nullable Npc<World, Player, ItemStack, Plugin> mlgWarsNpc;
    private @Nullable Npc<World, Player, ItemStack, Plugin> bingoNpc;
    private @Nullable Entity dealer;

    public LobbyNpcs(CrimxLobby plugin) {
        this.plugin = plugin;
        this.mlgWarsGui = this.createMlgWarsGui();
        this.bingoGui = this.createBingoGui();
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
            String texture = this.plugin.getConfig().getString("bingo.npc-skin.texture", "");
            String signature = this.plugin.getConfig().getString("bingo.npc-skin.signature", "");
            if (texture.isEmpty() || signature.isEmpty()) {
                texture = LobbyTextures.MLGWARS_NPC_TEXTURE;
                signature = LobbyTextures.MLGWARS_NPC_SIGNATURE;
            }
            this.bingoNpc = factory.spawn(bingo, texture, signature, true);
            this.entities.addAll(factory.spawnHeader(bingo,
                    Component.text("Bingo", NamedTextColor.GREEN),
                    Component.text("Quickjoin!", TextColor.color(0x7417E4)),
                    Component.text("Wähle deine Größe", NamedTextColor.GRAY)));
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

    private Gui createBingoGui() {
        List<QuickJoinVariant> variants = this.plugin.getGameVariants().bingo();
        Gui gui = Gui.gui().title(Component.text("● Bingo - Wähle eine Größe")).rows(3).disableAllInteractions().create();
        gui.getFiller().fill(new GuiItem(new ItemBuilder(org.bukkit.Material.GRAY_STAINED_GLASS_PANE)
                .setName(Component.empty()).toItemStack()));

        // centered in the middle row
        int column = 5 - variants.size() / 2;
        for (QuickJoinVariant variant : variants) {
            String size = variant.startProperties().get("size").toString();
            String[] split = size.split("x");
            int teams = Integer.parseInt(split[0]);
            int players = Integer.parseInt(split[1]);

            ItemStack item = new ItemBuilder(players > 1 ? org.bukkit.Material.FILLED_MAP : org.bukkit.Material.MAP,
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
