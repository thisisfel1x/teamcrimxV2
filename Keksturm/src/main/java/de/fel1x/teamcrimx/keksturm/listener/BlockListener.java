package de.fel1x.teamcrimx.keksturm.listener;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.world.BlockPos;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.keksturm.config.KtConfig;
import de.fel1x.teamcrimx.keksturm.economy.CookieItems;
import de.fel1x.teamcrimx.keksturm.event.ProgressType;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import de.fel1x.teamcrimx.keksturm.item.SpecialItem;
import de.fel1x.teamcrimx.keksturm.tower.Tower;
import de.fel1x.teamcrimx.keksturm.upgrade.Upgrade;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Building and breaking. The map itself is protected: only gold blocks of the middle, blocks placed
 * by players, cookie blocks and enemy towers can be broken.
 */
public class BlockListener implements Listener {

    private final Keksturm plugin;
    private final KtConfig config;

    public BlockListener(Keksturm plugin) {
        this.plugin = plugin;
        this.config = plugin.getKtConfig();
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void on(BlockBreakEvent event) {
        Player player = event.getPlayer();
        KtMatch match = this.plugin.getMatch(player);
        if (match == null || match.getGamestate() != Gamestate.INGAME) {
            event.setCancelled(true);
            return;
        }
        KtGame game = match.getGame();
        KtTeam team = game.getTeam(player);
        Block block = event.getBlock();
        if (match.getGamestate() != Gamestate.INGAME || team == null) {
            event.setCancelled(true);
            return;
        }

        if (match.getGoldBlocks().isGold(game, block)) {
            event.setCancelled(true);
            match.getGoldBlocks().mine(game, player, team, block);
            return;
        }

        KtTeam owner = game.getTowerOwner(block);
        if (owner != null) {
            this.breakTower(match, event, player, team, owner, block);
            return;
        }

        KtGame.CookieBlock cookieBlock = game.getCookieBlock(block);
        if (cookieBlock != null) {
            if (match.getCookieBlocks().breakOwn(game, player, team, block, cookieBlock)) {
                event.setDropItems(false);
            } else {
                event.setCancelled(true);
            }
            return;
        }

        if (game.isPlaced(block)) {
            game.removePlaced(block);
            // mines, traps and cloud blocks would drop as normal blocks
            Material type = block.getType();
            if (type == Material.STONE_PRESSURE_PLATE || type == Material.TRIPWIRE || type == Material.WHITE_WOOL) {
                event.setDropItems(false);
            }
            return;
        }
        event.setCancelled(true);
    }

    private void breakTower(KtMatch match, BlockBreakEvent event, Player player, KtTeam team, KtTeam owner, Block block) {
        if (owner == team) {
            event.setCancelled(true);
            player.sendMessage(Messages.error(Keksturm.PREFIX, "Du kannst euren eigenen Turm nicht abbauen"));
            return;
        }
        Tower tower = owner.getTower();
        int index = tower != null ? tower.indexOf(block.getX(), block.getY(), block.getZ()) : -1;
        if (tower == null || index < 0 || !tower.clear(index)) {
            event.setCancelled(true);
            return;
        }
        event.setDropItems(false);
        if (owner.has(Upgrade.GUARD)) {
            tower.setLastAttack(System.currentTimeMillis());
        }
        match.getProgress().add(player, ProgressType.TOWER_BLOCK_BROKEN, 1);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void on(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        KtMatch match = this.plugin.getMatch(player);
        if (match == null || match.getGamestate() != Gamestate.INGAME) {
            event.setCancelled(true);
            return;
        }
        KtGame game = match.getGame();
        KtTeam team = game.getTeam(player);
        Block block = event.getBlockPlaced();
        ItemStack item = event.getItemInHand();
        if (match.getGamestate() != Gamestate.INGAME || team == null) {
            event.setCancelled(true);
            return;
        }
        if (match.getMachineManager().getType(item) != null) {
            // machines are placed by the interact listener
            event.setCancelled(true);
            return;
        }
        String denied = BuildRules.check(game, block, this.config.getProtectedRadius());
        if (denied != null) {
            event.setCancelled(true);
            player.sendMessage(Messages.error(Keksturm.PREFIX, denied));
            return;
        }

        if (block.getType() == Material.TNT) {
            event.setCancelled(true);
            item.setAmount(item.getAmount() - 1);
            Location location = block.getLocation().add(0.5, 0, 0.5);
            block.getWorld().spawn(location, TNTPrimed.class, tnt -> {
                tnt.setFuseTicks(this.config.getTntFuseTicks());
                tnt.setSource(player);
            });
            return;
        }

        game.addPlaced(block);
        match.getProgress().add(player, ProgressType.BLOCKS_PLACED, 1);
        if (CookieItems.isCookieBlock(item)) {
            match.getCookieBlocks().place(game, player, team, block);
            return;
        }
        SpecialItem special = SpecialItem.of(item);
        if (special == SpecialItem.MINE) {
            game.getMines().put(key(block), team);
        } else if (special == SpecialItem.TRAP) {
            game.getTraps().put(key(block), team);
        } else if (special == SpecialItem.CLOUD_BLOCK) {
            this.removeLater(match, game, block, Material.WHITE_WOOL, this.config.getItemSeconds("cloud-seconds", 8));
        } else if (block.getType() == Material.COBWEB) {
            this.removeLater(match, game, block, Material.COBWEB, this.config.getItemSeconds("cobweb-seconds", 5));
        }
    }

    private void removeLater(KtMatch match, KtGame game, Block block, Material type, int seconds) {
        match.tasks().later(() -> {
            if (block.getType() == type && game.isPlaced(block)) {
                block.setType(Material.AIR);
                game.removePlaced(block);
            }
        }, seconds * 20L);
    }

    private static long key(Block block) {
        return BlockPos.key(block.getX(), block.getY(), block.getZ());
    }

    // ---------------------------------------------------------------- explosions

    /**
     * TNT and mines destroy blocks placed by players, cookie blocks and towers (less with "Resistenz"),
     * never the map.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void on(EntityExplodeEvent event) {
        event.setYield(0);
        this.filterExplosion(event.getEntity().getWorld(), event.blockList());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void on(BlockExplodeEvent event) {
        event.setYield(0);
        this.filterExplosion(event.getBlock().getWorld(), event.blockList());
    }

    private void filterExplosion(org.bukkit.World world, List<Block> blocks) {
        KtMatch match = this.plugin.getMatch(world);
        if (match == null || match.getGamestate() != Gamestate.INGAME) {
            blocks.clear();
            return;
        }
        KtGame game = match.getGame();
        Iterator<Block> iterator = blocks.iterator();
        while (iterator.hasNext()) {
            Block block = iterator.next();
            KtTeam owner = game.getTowerOwner(block);
            if (owner != null) {
                Tower tower = owner.getTower();
                int index = tower != null ? tower.indexOf(block.getX(), block.getY(), block.getZ()) : -1;
                int resistance = this.config.getEffect("resistance-tnt-percent", owner.getLevel(Upgrade.RESISTANCE));
                if (tower == null || index < 0 || !tower.isFilled(index) || ThreadLocalRandom.current().nextInt(100) < resistance) {
                    iterator.remove();
                    continue;
                }
                tower.clear(index);
                if (owner.has(Upgrade.GUARD)) {
                    tower.setLastAttack(System.currentTimeMillis());
                }
                continue;
            }
            if (game.isPlaced(block)) {
                game.removePlaced(block);
                game.getCookieBlocks().remove(key(block));
                continue;
            }
            iterator.remove();
        }
    }
}
