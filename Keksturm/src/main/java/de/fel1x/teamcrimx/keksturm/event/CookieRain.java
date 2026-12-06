package de.fel1x.teamcrimx.keksturm.event;

import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.world.Region;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.config.KtConfig;
import de.fel1x.teamcrimx.keksturm.economy.CookieItems;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
import de.fel1x.teamcrimx.keksturm.util.Effects;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Item;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Now and then cookies rain down at a random place of the rain areas - never above the void.
 */
public final class CookieRain {

    private static final int SEARCH_ATTEMPTS = 30;
    private static final double SPREAD = 3;

    private final KtMatch match;
    private final KtConfig config;
    /** cookie items of a rain, for the progress */
    private final Set<UUID> rainItems = new HashSet<>();
    private int nextRain;
    private int remaining;
    private int perSecond;
    private @Nullable Location location;

    public CookieRain(KtMatch match) {
        this.match = match;
        this.config = match.getKtConfig();
        this.scheduleNext();
    }

    private void scheduleNext() {
        this.nextRain = ThreadLocalRandom.current().nextInt(this.config.getRainMinInterval(), this.config.getRainMaxInterval() + 1);
    }

    /**
     * Called once per second during the round.
     */
    public void tick(KtGame game) {
        if (this.location != null) {
            this.rain(game, this.location);
            return;
        }
        if (--this.nextRain > 0) {
            return;
        }
        this.scheduleNext();
        Location target = this.findLocation(game);
        if (target == null) {
            this.match.getLogger().warning("No place for a cookie rain found - check the rain areas of " + game.getArena().getName());
            return;
        }
        int[] amount = this.config.getRainAmount(game.getArena().getVariant());
        int total = ThreadLocalRandom.current().nextInt(amount[0], amount[1] + 1);
        int duration = this.config.getRainDuration();
        this.location = target;
        this.remaining = duration;
        this.perSecond = Math.max(1, total / duration);
        this.match.broadcast(Messages.info(Keksturm.PREFIX, "Ein ", Messages.hl("Cookie-Regen"), " beginnt bei ",
                Messages.hl(target.getBlockX() + ", " + target.getBlockZ())));
        game.getWorld().playSound(target, Sound.WEATHER_RAIN_ABOVE, 3f, 1.2f);
    }

    private void rain(KtGame game, Location ground) {
        World world = game.getWorld();
        Location sky = ground.clone().add(0, this.config.getRainHeight(), 0);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        // a few stacks per second instead of one entity per cookie
        int stacks = Math.min(this.perSecond, 8);
        int perStack = Math.max(1, this.perSecond / stacks);
        for (int i = 0; i < stacks; i++) {
            Location drop = sky.clone().add(random.nextDouble(-SPREAD, SPREAD), 0, random.nextDouble(-SPREAD, SPREAD));
            Item item = world.dropItem(drop, CookieItems.cookie(perStack));
            item.setVelocity(new Vector(0, -0.2, 0));
            this.rainItems.add(item.getUniqueId());
        }
        Effects.particle(game, sky, Particle.CLOUD, 30, SPREAD);
        world.playSound(ground, Sound.ENTITY_ITEM_PICKUP, 1.5f, 0.6f);
        if (--this.remaining <= 0) {
            this.location = null;
        }
    }

    // a random column of a rain area with solid ground inside the area
    private @Nullable Location findLocation(KtGame game) {
        List<Region> areas = game.getArena().getRain();
        if (areas.isEmpty()) {
            return null;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        World world = game.getWorld();
        for (int attempt = 0; attempt < SEARCH_ATTEMPTS; attempt++) {
            Region area = areas.get(random.nextInt(areas.size()));
            int x = random.nextInt(area.min().x(), area.max().x() + 1);
            int z = random.nextInt(area.min().z(), area.max().z() + 1);
            for (int y = area.max().y(); y >= area.min().y(); y--) {
                Block block = world.getBlockAt(x, y, z);
                if (block.isSolid() && block.getRelative(0, 1, 0).isPassable()) {
                    return block.getLocation().add(0.5, 1, 0.5);
                }
            }
        }
        return null;
    }

    /**
     * @return {@code true} if the item fell from a rain (counted once)
     */
    public boolean takeRainItem(UUID item) {
        return this.rainItems.remove(item);
    }
}
