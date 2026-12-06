package de.fel1x.teamcrimx.crimxpaper.cosmetic;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.server.ServerType;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.nick.NickManager;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * A cosmetic the player holds in the hotbar and uses by clicking.
 */
public abstract class Gadget extends BaseCosmetic {

    private static final long COOLDOWN_MILLIS = 5_000;

    private long nextUse;

    public Gadget(Player player, CrimxPaper plugin) {
        super(player, plugin);
    }

    public ItemStack getGadgetItemStack() {
        return new ItemBuilder(this.getDisplayMaterial())
                .setName(Component.text().append(Prefix.BULLET).append(this.getDisplayName()).build())
                .setLore(this.getDescription())
                .toItemStack();
    }

    public int getSlot(Player player) {
        if (CrimxAPI.get().getServerType() == ServerType.LOBBY_SERVER) {
            // slot 4 holds the nick item of players who may nick themselves
            return player.hasPermission(NickManager.PERMISSION) ? 2 : 4;
        }
        return 4;
    }

    @Override
    public void startCosmetic(Player player) {
        player.getInventory().setItem(this.getSlot(player), this.getGadgetItemStack());
        super.startCosmetic(player);
    }

    @Override
    public void stopCosmetic(Player player) {
        player.getInventory().setItem(this.getSlot(player), null);
        super.stopCosmetic(player);
    }

    protected void onRightClickInteract(Player player) {
    }

    protected void onLeftClickInteract(Player player) {
    }

    public boolean shouldListenToInteractEvent() {
        return true;
    }

    @EventHandler
    public void on(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (!this.shouldListenToInteractEvent() || !player.equals(this.player)
                || event.getHand() != EquipmentSlot.HAND || !event.hasItem()
                || player.getInventory().getHeldItemSlot() != this.getSlot(player)) {
            return;
        }

        event.setCancelled(true);

        long now = System.currentTimeMillis();
        if (this.nextUse > now) {
            player.sendMessage(Messages.error(Prefix.GADGETS, "Bitte warte einen Moment"));
            return;
        }
        this.nextUse = now + COOLDOWN_MILLIS;

        if (event.getAction().isRightClick()) {
            this.onRightClickInteract(player);
        } else if (event.getAction().isLeftClick()) {
            this.onLeftClickInteract(player);
        }
    }
}
