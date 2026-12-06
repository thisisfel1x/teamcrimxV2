package de.fel1x.teamcrimx.bingo.listener;

import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.bingo.BingoMatch;
import de.fel1x.teamcrimx.bingo.game.BingoPlayer;
import de.fel1x.teamcrimx.bingo.game.Gamestate;
import de.fel1x.teamcrimx.bingo.settings.Setting;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Triggers the item check whenever a player may have received an item, and applies the randomizers.
 */
public class GameListener implements Listener {

    private final Bingo bingo;

    public GameListener(Bingo bingo) {
        this.bingo = bingo;
    }

    // the running match of the player, null outside a round
    private @Nullable BingoMatch ingame(Player player) {
        BingoMatch match = this.bingo.getMatch(player);
        return match != null && match.getGamestate() == Gamestate.INGAME ? match : null;
    }

    private @Nullable BingoMatch ingame(World world) {
        BingoMatch match = this.bingo.getMatch(world);
        return match != null && match.getGamestate() == Gamestate.INGAME ? match : null;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void on(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player && this.ingame(player) instanceof BingoMatch match) {
            match.getItemTracker().schedule(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void on(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player && this.ingame(player) instanceof BingoMatch match) {
            match.getItemTracker().schedule(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void on(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !(this.ingame(player) instanceof BingoMatch match)) {
            return;
        }
        BingoPlayer bingoPlayer = match.getPlayer(player);
        if (bingoPlayer != null) {
            bingoPlayer.getRecentlyCrafted().add(event.getRecipe().getResult().getType());
        }
        match.getItemTracker().schedule(player);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void on(PlayerBucketFillEvent event) {
        if (this.ingame(event.getPlayer()) instanceof BingoMatch match) {
            match.getItemTracker().schedule(event.getPlayer());
        }
    }

    // ---------------------------------------------------------------- randomizer

    @EventHandler(ignoreCancelled = true)
    public void on(BlockDropItemEvent event) {
        BingoMatch match = this.ingame(event.getBlock().getWorld());
        if (match == null || !match.getSettings().isEnabled(Setting.RANDOMIZER)) {
            return;
        }
        event.getItems().forEach(item -> {
            ItemStack stack = item.getItemStack();
            item.setItemStack(new ItemStack(match.getGame().randomize(stack.getType()), stack.getAmount()));
        });
    }

    // blocks without normal drop (e.g. glass) still drop their random item
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void on(BlockBreakEvent event) {
        BingoMatch match = this.ingame(event.getBlock().getWorld());
        if (match == null || !match.getSettings().isEnabled(Setting.RANDOMIZER)) {
            return;
        }
        Block block = event.getBlock();
        if (block.getDrops(event.getPlayer().getInventory().getItemInMainHand(), event.getPlayer()).isEmpty()
                && block.getType().isItem() && block.getType() != Material.AIR) {
            block.getWorld().dropItemNaturally(block.getLocation().toCenterLocation(),
                    new ItemStack(match.getGame().randomize(block.getType())));
        }
    }

    @EventHandler
    public void on(PrepareItemCraftEvent event) {
        if (!(event.getView().getPlayer() instanceof Player player)) {
            return;
        }
        BingoMatch match = this.ingame(player);
        if (match == null || !match.getSettings().isEnabled(Setting.CRAFT_RANDOMIZER) || event.getRecipe() == null || event.isRepair()) {
            return;
        }
        ItemStack result = event.getRecipe().getResult();
        event.getInventory().setResult(new ItemStack(match.getGame().randomize(result.getType()), result.getAmount()));
    }
}
