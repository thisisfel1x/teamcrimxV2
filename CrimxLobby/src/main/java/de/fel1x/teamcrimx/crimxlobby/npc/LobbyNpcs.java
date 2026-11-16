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

    private @Nullable Npc<World, Player, ItemStack, Plugin> shopNpc;
    private @Nullable Npc<World, Player, ItemStack, Plugin> mlgWarsNpc;
    private @Nullable Entity dealer;

    public LobbyNpcs(CrimxLobby plugin) {
        this.plugin = plugin;
        this.mlgWarsGui = this.createMlgWarsGui();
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
        }
    }

    private Gui createMlgWarsGui() {
        Gui gui = Gui.gui().title(Component.text("● Wähle eine Teamgröße")).rows(3).disableAllInteractions().create();
        gui.getFiller().fill(new GuiItem(new ItemBuilder(org.bukkit.Material.GRAY_STAINED_GLASS_PANE)
                .setName(Component.empty()).toItemStack()));

        gui.setItem(2, 4, this.modeItem(LobbyTextures.SOLO, MlgWarsQuickJoin.Mode.SOLO));
        gui.setItem(2, 6, this.modeItem(LobbyTextures.TEAM, MlgWarsQuickJoin.Mode.TEAM));
        return gui;
    }

    private GuiItem modeItem(String texture, MlgWarsQuickJoin.Mode mode) {
        ItemStack item = ItemBuilder.skull(texture)
                .setName(Messages.join(NamedTextColor.GRAY, "Starte einen ",
                        Messages.text(mode.getDisplayName() + " Server", SERVER_COLOR)))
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
}
