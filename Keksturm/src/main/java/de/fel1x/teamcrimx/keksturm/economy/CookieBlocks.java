package de.fel1x.teamcrimx.keksturm.economy;

import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.world.BlockPos;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.config.KtConfig;
import de.fel1x.teamcrimx.keksturm.event.ProgressType;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import de.fel1x.teamcrimx.keksturm.item.SpecialItem;
import de.fel1x.teamcrimx.keksturm.upgrade.Upgrade;
import de.fel1x.teamcrimx.keksturm.util.Effects;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.Iterator;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Placed cookie blocks: they drop cookies (and now and then a new cookie block) until they are broken.
 * The own team breaks them by hand, enemies need a cookie breaker.
 */
public final class CookieBlocks {

    private final KtMatch match;
    private final KtConfig config;
    private int seconds;

    public CookieBlocks(KtMatch match) {
        this.match = match;
        this.config = match.getKtConfig();
    }

    public void place(KtGame game, Player player, KtTeam team, Block block) {
        long key = BlockPos.key(block.getX(), block.getY(), block.getZ());
        game.getCookieBlocks().put(key, new KtGame.CookieBlock(BlockPos.of(block), team, this.seconds + this.interval(team)));
        this.match.getProgress().add(player, ProgressType.COOKIE_BLOCK_PLACED, 1);
    }

    /**
     * Called once per second during the round.
     */
    public void tick(KtGame game) {
        this.seconds++;
        Iterator<KtGame.CookieBlock> iterator = game.getCookieBlocks().values().iterator();
        while (iterator.hasNext()) {
            KtGame.CookieBlock cookieBlock = iterator.next();
            Block block = cookieBlock.getPos().toBlock(game.getWorld());
            if (block.getType() != CookieItems.getBlockMaterial()) {
                iterator.remove();
                continue;
            }
            if (this.seconds < cookieBlock.getNextDrop()) {
                continue;
            }
            cookieBlock.setNextDrop(this.seconds + this.interval(cookieBlock.getTeam()));
            ItemStack product = ThreadLocalRandom.current().nextInt(100) < this.config.getCookieBlockChance()
                    ? CookieItems.cookieBlock(1) : CookieItems.cookie(this.config.getCookieBlockCookies());
            Location top = block.getLocation().add(0.5, 1.1, 0.5);
            Item item = game.getWorld().dropItem(top, product);
            item.setVelocity(new Vector(0, 0.1, 0));
            Effects.particle(game, top, Particle.HAPPY_VILLAGER, 2, 0.2);
        }
    }

    private int interval(KtTeam team) {
        int quickSpawn = this.config.getEffect("quick-spawn-percent", team.getLevel(Upgrade.QUICK_SPAWN));
        return Math.max(1, this.config.getCookieBlockGrowSeconds() * (100 - quickSpawn) / 100);
    }

    /**
     * A player broke a cookie block of the own team by hand.
     *
     * @return {@code false} if the block belongs to an enemy - it can only be destroyed with a cookie breaker
     */
    public boolean breakOwn(KtGame game, Player player, KtTeam team, Block block, KtGame.CookieBlock cookieBlock) {
        if (cookieBlock.getTeam() != team) {
            player.sendMessage(Messages.error(Keksturm.PREFIX, "Gegnerische Cookie-Blöcke zerstörst du nur mit einem Cookiebreaker"));
            return false;
        }
        this.remove(game, block);
        int cookies = this.config.getCookieBlockBreakCookies();
        if (cookies > 0) {
            block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.5, 0.5), CookieItems.cookie(cookies));
        }
        return true;
    }

    /**
     * A player used a cookie breaker on a cookie block.
     */
    public void useBreaker(KtGame game, Player player, KtTeam team, Block block, ItemStack breaker) {
        KtGame.CookieBlock cookieBlock = game.getCookieBlock(block);
        if (cookieBlock == null) {
            player.sendMessage(Messages.error(Keksturm.PREFIX, "Der Cookiebreaker wirkt nur auf platzierte Cookie-Blöcke"));
            return;
        }
        if (cookieBlock.getTeam() == team) {
            player.sendMessage(Messages.error(Keksturm.PREFIX, "Das ist ein Cookie-Block deines Teams"));
            return;
        }
        this.remove(game, block);
        block.getWorld().playSound(block.getLocation(), Sound.BLOCK_STONE_BREAK, 1f, 0.8f);
        Effects.particle(game, block.getLocation().add(0.5, 0.5, 0.5), Particle.BLOCK, 20, 0.3, block.getBlockData());
        if (ThreadLocalRandom.current().nextInt(100) < this.config.getBreakerChance()) {
            block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.5, 0.5), CookieItems.cookie(this.config.getCookieBlockBreakCookies()));
        }
        block.setType(Material.AIR, false);

        int uses = SpecialItem.getUses(breaker) - 1;
        if (uses <= 0) {
            breaker.setAmount(breaker.getAmount() - 1);
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 1f, 1f);
        } else {
            SpecialItem.setUses(breaker, uses);
        }
    }

    private void remove(KtGame game, Block block) {
        game.getCookieBlocks().remove(BlockPos.key(block.getX(), block.getY(), block.getZ()));
        game.removePlaced(block);
    }
}
