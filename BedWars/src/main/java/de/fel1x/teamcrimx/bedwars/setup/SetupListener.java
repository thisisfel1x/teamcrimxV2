package de.fel1x.teamcrimx.bedwars.setup;

import de.fel1x.teamcrimx.bedwars.arena.ArenaConfig;
import de.fel1x.teamcrimx.crimxpaper.world.BlockPos;
import de.fel1x.teamcrimx.crimxpaper.world.Position;
import de.fel1x.teamcrimx.bedwars.arena.SpawnerData;
import de.fel1x.teamcrimx.bedwars.arena.TeamConfig;
import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Bed;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

/**
 * The setup hotbar: every tool captures the block that is broken (the break is cancelled).
 */
public class SetupListener implements Listener {

    private final BedWars bedWars;
    private final SetupManager manager;

    public SetupListener(BedWars bedWars, SetupManager manager) {
        this.bedWars = bedWars;
        this.manager = manager;
    }

    @EventHandler
    public void on(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        player.setGameMode(GameMode.CREATIVE);
        player.sendMessage(Messages.info(SetupManager.prefix(), "Dies ist der BedWars-Setup-Server, alle Befehle unter ", Messages.hl("/bw setup")));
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
        if (!event.getBlock().getWorld().equals(session.getWorld())) {
            player.sendMessage(Messages.error(SetupManager.prefix(), "Du bist nicht in der Welt der Map"));
            return;
        }
        this.apply(player, session, tool, event.getBlock(), true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void on(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        SetupSession session = this.manager.getSession(player);
        SetupTool tool = SetupTool.of(event.getItem());
        if (session == null || tool == null || event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        // tools are never placed or used (bed, armor stand, ...)
        if (event.getAction().isRightClick()) {
            event.setCancelled(true);
            if (tool == SetupTool.TEAM) {
                session.nextTeam();
                this.manager.sendTeam(player, session);
            } else if (tool == SetupTool.BOUNDS && event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null) {
                this.apply(player, session, tool, event.getClickedBlock(), false);
            }
        }
    }

    @EventHandler
    public void on(PlayerDropItemEvent event) {
        if (this.manager.getSession(event.getPlayer()) != null && SetupTool.of(event.getItemDrop().getItemStack()) != null) {
            event.setCancelled(true);
        }
    }

    private void apply(Player player, SetupSession session, SetupTool tool, Block block, boolean leftClick) {
        ArenaConfig arena = session.getArena();
        TeamConfig team = session.getTeam() != null ? arena.getTeams().get(session.getTeam()) : null;
        Component teamName = session.getTeam() != null
                ? Component.text("Team " + session.getTeam().getDisplayName(), session.getTeam().getTextColor())
                : Messages.hl("Global");
        // a position on top of the block, looking where the player looks
        Location location = player.getLocation();
        Position onTop = new Position(block.getX() + 0.5, block.getY() + 1, block.getZ() + 0.5, Math.round(location.getYaw() / 45f) * 45f, 0);

        switch (tool) {
            case BOUNDS -> {
                boolean complete = session.setCorner(leftClick, BlockPos.of(block));
                player.sendMessage(Messages.info(SetupManager.prefix(), "Ecke ", Messages.hl(leftClick ? "1" : "2"), " gesetzt ",
                        Messages.hl("(" + SetupManager.format(block.getLocation()) + ")")));
                if (complete) {
                    player.sendMessage(Messages.success(SetupManager.prefix(), "Der Spielbereich wurde gesetzt"));
                }
            }
            case SPAWN, SHOP, BED -> {
                if (team == null) {
                    player.sendMessage(Messages.error(SetupManager.prefix(), "Wähle zuerst ein Team mit dem Team-Werkzeug"));
                    return;
                }
                if (tool == SetupTool.SPAWN) {
                    team.setSpawn(onTop);
                } else if (tool == SetupTool.SHOP) {
                    team.setShop(onTop);
                } else if (!this.setBed(team, block)) {
                    player.sendMessage(Messages.error(SetupManager.prefix(), "Das ist kein Bett"));
                    return;
                }
                player.sendMessage(Messages.success(SetupManager.prefix(), tool.getName(), " von ", teamName, " gesetzt"));
            }
            case BRONZE, IRON, GOLD -> {
                SpawnerData spawner = new SpawnerData(tool.getResource(), new Position(block.getX() + 0.5, block.getY() + 1, block.getZ() + 0.5, 0, 0));
                session.addSpawner(team != null ? team.getSpawners() : arena.getGlobalSpawners(), spawner);
                player.sendMessage(Messages.success(SetupManager.prefix(), tool.getName(), " für ", teamName, " hinzugefügt ",
                        Messages.hl("(" + SetupManager.format(block.getLocation()) + ")")));
            }
            default -> {
            }
        }
    }

    // either half resolves the whole bed: the bed faces from foot to head
    private boolean setBed(TeamConfig team, Block block) {
        if (!(block.getBlockData() instanceof Bed bed)) {
            return false;
        }
        Block head = bed.getPart() == Bed.Part.HEAD ? block : block.getRelative(bed.getFacing());
        Block foot = bed.getPart() == Bed.Part.HEAD ? block.getRelative(bed.getFacing().getOppositeFace()) : block;
        team.setBed(BlockPos.of(head), BlockPos.of(foot));
        return true;
    }
}
