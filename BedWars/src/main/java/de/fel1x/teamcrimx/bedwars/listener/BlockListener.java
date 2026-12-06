package de.fel1x.teamcrimx.bedwars.listener;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.BedWarsMatch;
import de.fel1x.teamcrimx.bedwars.arena.ArenaConfig;
import de.fel1x.teamcrimx.bedwars.game.BedWarsGame;
import de.fel1x.teamcrimx.bedwars.game.BedWarsPlayer;
import de.fel1x.teamcrimx.bedwars.game.BedWarsTeam;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Players may only break what players placed - and the beds of other teams. Blocks may only be
 * placed inside the playable area and not right at spawns or shops.
 */
public class BlockListener implements Listener {

    private static final long COBWEB_TICKS = 20 * 20;
    private static final long FIRE_TICKS = 10 * 20;
    private static final int TNT_FUSE_TICKS = 80;

    private final BedWars bedWars;

    public BlockListener(BedWars bedWars) {
        this.bedWars = bedWars;
    }

    /** @return the match of the player if they may build there right now */
    private @Nullable BedWarsMatch buildMatch(Player player) {
        BedWarsMatch match = this.bedWars.getMatch(player);
        return match != null && match.getGamestate() == Gamestate.INGAME && match.getGame().isAlive(player) ? match : null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void on(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlockPlaced();
        BedWarsMatch match = this.buildMatch(player);
        if (match == null) {
            event.setCancelled(true);
            return;
        }
        BedWarsGame game = match.getGame();
        ArenaConfig arena = game.getArena();
        if (!arena.isInside(block.getX(), block.getY(), block.getZ())) {
            player.sendMessage(Messages.error(BedWars.PREFIX, "Hier kannst du nicht bauen"));
            event.setCancelled(true);
            return;
        }
        double radius = this.bedWars.getConfig().getDouble("protected-radius", 2);
        if (game.isProtectedArea(block, radius)) {
            player.sendMessage(Messages.error(BedWars.PREFIX, "Du kannst nicht direkt am Spawn oder Shop bauen"));
            event.setCancelled(true);
            return;
        }

        if (block.getType() == Material.TNT) {
            // TNT ignites the moment it is placed
            block.setType(Material.AIR, false);
            block.getWorld().spawn(block.getLocation().add(0.5, 0, 0.5), TNTPrimed.class, tnt -> {
                tnt.setFuseTicks(TNT_FUSE_TICKS);
                tnt.setSource(player);
            });
            return;
        }

        game.addPlacedBlock(block);
        if (block.getType() == Material.COBWEB) {
            match.tasks().later(() -> {
                if (block.getType() == Material.COBWEB && game.isPlacedBlock(block)) {
                    block.setType(Material.AIR);
                    game.removePlacedBlock(block);
                }
            }, COBWEB_TICKS);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void on(BlockBreakEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlock();
        BedWarsMatch match = this.buildMatch(player);
        if (match == null) {
            event.setCancelled(true);
            return;
        }
        BedWarsGame game = match.getGame();

        if (Tag.BEDS.isTagged(block.getType())) {
            event.setCancelled(true);
            BedWarsTeam owner = game.getBedOwner(block);
            BedWarsPlayer bedWarsPlayer = game.get(player);
            if (owner == null || bedWarsPlayer == null || !owner.isBedAlive()) {
                return;
            }
            if (owner == bedWarsPlayer.getTeam()) {
                player.sendMessage(Messages.error(BedWars.PREFIX, "Du kannst dein eigenes Bett nicht zerstören"));
                return;
            }
            match.destroyBed(owner, player);
            return;
        }

        if (!game.isPlacedBlock(block)) {
            event.setCancelled(true);
            return;
        }
        game.removePlacedBlock(block);
        // the team chest is part of the team, it does not drop as an item
        if (block.getType() == Material.ENDER_CHEST || block.getType() == Material.COBWEB) {
            event.setDropItems(false);
        }
    }

    // explosions only destroy blocks players placed - never the map and never beds
    @EventHandler(ignoreCancelled = true)
    public void on(EntityExplodeEvent event) {
        this.filterExplosion(event.getEntity().getWorld(), event.blockList());
        event.setYield(0);
    }

    @EventHandler(ignoreCancelled = true)
    public void on(BlockExplodeEvent event) {
        this.filterExplosion(event.getBlock().getWorld(), event.blockList());
        event.setYield(0);
    }

    private void filterExplosion(org.bukkit.World world, List<Block> blocks) {
        BedWarsMatch match = this.bedWars.getMatch(world);
        BedWarsGame game = match != null ? match.getGameOrNull() : null;
        if (game == null) {
            blocks.clear();
            return;
        }
        blocks.removeIf(block -> !game.isPlacedBlock(block) || Tag.BEDS.isTagged(block.getType()));
        blocks.forEach(game::removePlacedBlock);
    }

    // fire from a flint and steel burns out after a few seconds; nothing else catches fire
    @EventHandler(ignoreCancelled = true)
    public void on(BlockIgniteEvent event) {
        BedWarsMatch match = event.getCause() == BlockIgniteEvent.IgniteCause.FLINT_AND_STEEL
                && event.getPlayer() instanceof Player player ? this.buildMatch(player) : null;
        if (match == null) {
            event.setCancelled(true);
            return;
        }
        Block block = event.getBlock();
        match.tasks().later(() -> {
            if (block.getType() == Material.FIRE) {
                block.setType(Material.AIR);
            }
        }, FIRE_TICKS);
    }

    @EventHandler
    public void on(BlockBurnEvent event) {
        event.setCancelled(true);
    }

    @EventHandler
    public void on(BlockSpreadEvent event) {
        if (event.getNewState().getType() == Material.FIRE) {
            event.setCancelled(true);
        }
    }

    // no falling blocks, grass eating sheep or similar change the map
    @EventHandler
    public void on(EntityChangeBlockEvent event) {
        event.setCancelled(true);
    }

    @EventHandler
    public void on(PlayerBucketEmptyEvent event) {
        event.setCancelled(true);
    }
}
