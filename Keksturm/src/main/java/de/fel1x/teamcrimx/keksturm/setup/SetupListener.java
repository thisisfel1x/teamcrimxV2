package de.fel1x.teamcrimx.keksturm.setup;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.world.BlockPos;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

/**
 * The setup hotbar: position tools capture the block that is broken (the break is cancelled), the
 * selection wand works with left and right click.
 */
public class SetupListener implements Listener {

    private final SetupManager manager;

    public SetupListener(SetupManager manager) {
        this.manager = manager;
    }

    @EventHandler
    public void on(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        player.setGameMode(GameMode.CREATIVE);
        player.sendMessage(Messages.info(SetupManager.prefix(), "Dies ist der Keksturm-Setup-Server, alle Befehle unter ", Messages.hl("/kt setup")));
    }

    @EventHandler
    public void on(PlayerQuitEvent event) {
        this.manager.handleQuit(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void on(BlockBreakEvent event) {
        Player player = event.getPlayer();
        SetupSession session = this.manager.getSession(player);
        SetupTool tool = SetupTool.of(player.getInventory().getItemInMainHand());
        if (session == null || tool == null) {
            return;
        }
        event.setCancelled(true);
        Block block = event.getBlock();
        if (!block.getWorld().equals(session.getWorld())) {
            player.sendMessage(Messages.error(SetupManager.prefix(), "Du bist nicht in der Welt der Map"));
            return;
        }
        if (tool == SetupTool.SELECTION) {
            this.corner(player, session, block, true);
        } else if (tool != SetupTool.DISPLAY && tool != SetupTool.TEAM) {
            this.manager.applyTool(player, session, tool, block);
        }
    }

    // the tower tool is a marker block itself, everything else is never placed
    @EventHandler(priority = EventPriority.LOWEST)
    public void on(BlockPlaceEvent event) {
        if (SetupTool.of(event.getItemInHand()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void on(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        SetupSession session = this.manager.getSession(player);
        SetupTool tool = SetupTool.of(event.getItem());
        if (session == null || tool == null || event.getHand() != EquipmentSlot.HAND || !event.getAction().isRightClick()) {
            return;
        }
        event.setCancelled(true);
        switch (tool) {
            case TEAM -> {
                session.nextTeam();
                this.manager.sendTeam(player, session);
            }
            case DISPLAY -> this.manager.toggleDisplay(player, session);
            case SELECTION -> {
                if (player.isSneaking()) {
                    this.manager.openSelectionMenu(player, session);
                } else if (event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null) {
                    this.corner(player, session, event.getClickedBlock(), false);
                }
            }
            default -> {
            }
        }
    }

    private void corner(Player player, SetupSession session, Block block, boolean first) {
        session.setCorner(first, BlockPos.of(block));
        player.sendMessage(Messages.info(SetupManager.prefix(), "Ecke ", Messages.hl(first ? "1" : "2"), " gesetzt ",
                Messages.hl("(" + SetupManager.format(block.getLocation()) + ")")));
        if (session.getSelection() != null) {
            player.sendMessage(Messages.info(SetupManager.prefix(), "Sneak-Rechtsklick mit dem Werkzeug verwendet die Auswahl"));
        }
    }

    @EventHandler
    public void on(PlayerDropItemEvent event) {
        if (this.manager.getSession(event.getPlayer()) != null && SetupTool.of(event.getItemDrop().getItemStack()) != null) {
            event.setCancelled(true);
        }
    }
}
