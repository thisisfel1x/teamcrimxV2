package de.fel1x.teamcrimx.keksturm.economy;

import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.config.KtConfig;
import de.fel1x.teamcrimx.keksturm.event.ProgressType;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import de.fel1x.teamcrimx.keksturm.upgrade.Upgrade;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.concurrent.ThreadLocalRandom;

/**
 * The gold blocks of the middle: mining one drops cookies, the block comes back after a moment.
 */
public final class GoldBlocks {

    private static final long RETRY_TICKS = 20;

    private final Keksturm plugin;
    private final KtConfig config;

    public GoldBlocks(Keksturm plugin) {
        this.plugin = plugin;
        this.config = plugin.getKtConfig();
    }

    /** @return {@code true} if the block is a gold block of a middle area */
    public boolean isGold(KtGame game, Block block) {
        return block.getType() == this.config.getGoldMaterial()
                && game.getArena().getMiddle().stream().anyMatch(region -> region.contains(block.getX(), block.getY(), block.getZ()));
    }

    /**
     * A player mined a gold block: cookies drop and the block respawns.
     */
    public void mine(KtGame game, Player player, KtTeam team, Block block) {
        Material material = block.getType();
        block.setType(Material.AIR, false);

        ThreadLocalRandom random = ThreadLocalRandom.current();
        int cookies = random.nextInt(this.config.getGoldCookiesMin(), this.config.getGoldCookiesMax() + 1);
        int bonus = this.config.getEffect("drop-bonus-chance", team.getLevel(Upgrade.DROP_BONUS));
        if (bonus > 0 && random.nextInt(100) < bonus) {
            cookies *= 2;
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.4f, 2f);
        }
        Location center = block.getLocation().add(0.5, 0.5, 0.5);
        if (cookies > 0) {
            block.getWorld().dropItemNaturally(center, CookieItems.cookie(cookies));
        }
        this.plugin.getProgress().add(player, ProgressType.GOLD_MINED, 1);
        this.respawn(game, block, material, this.config.getGoldRespawnSeconds() * 20L);
    }

    private void respawn(KtGame game, Block block, Material material, long delay) {
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (this.plugin.getGamestate() != Gamestate.INGAME || this.plugin.getGameOrNull() != game) {
                return;
            }
            // never inside a player
            boolean occupied = !block.getWorld().getNearbyPlayers(block.getLocation().add(0.5, 0.5, 0.5), 0.9).isEmpty();
            if (occupied || !block.getType().isAir()) {
                if (block.getType().isAir()) {
                    this.respawn(game, block, material, RETRY_TICKS);
                }
                return;
            }
            block.setType(material, false);
        }, Math.max(1, delay));
    }
}
