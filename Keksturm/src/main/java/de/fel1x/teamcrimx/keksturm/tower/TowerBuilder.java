package de.fel1x.teamcrimx.keksturm.tower;

import de.fel1x.teamcrimx.crimxpaper.world.BlockPos;
import de.fel1x.teamcrimx.crimxpaper.world.Position;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.config.KtConfig;
import de.fel1x.teamcrimx.keksturm.config.Names;
import de.fel1x.teamcrimx.keksturm.economy.CookieItems;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import de.fel1x.teamcrimx.keksturm.upgrade.Upgrade;
import de.fel1x.teamcrimx.keksturm.util.Effects;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Villager;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The apprentices: one per team, they turn paid cookies into tower blocks. The apprentice stays at
 * its place next to the tower and sets one block after the other, the lowest missing block first.
 */
public final class TowerBuilder {

    private final Keksturm plugin;
    private final KtConfig config;
    private final Map<KtTeam, Villager> apprentices = new HashMap<>();
    private final Map<KtTeam, Integer> cooldowns = new HashMap<>();

    public TowerBuilder(Keksturm plugin) {
        this.plugin = plugin;
        this.config = plugin.getKtConfig();
    }

    /**
     * Spawns the apprentices of all teams with players.
     */
    public void spawn(KtGame game) {
        for (KtTeam team : game.getTeams()) {
            Position position = team.getConfig().getApprentice();
            if (position == null || team.getTower() == null || team.isEmpty()) {
                continue;
            }
            Villager apprentice = game.getWorld().spawn(game.toLocation(position), Villager.class, entity -> {
                entity.setBaby();
                entity.setAgeLock(true);
                entity.setAI(false);
                entity.setInvulnerable(true);
                entity.setSilent(true);
                entity.setCollidable(false);
                entity.setPersistent(false);
                entity.setProfession(Villager.Profession.MASON);
                entity.customName(Component.text(Names.apprentice(), team.getColor().getTextColor()));
                entity.setCustomNameVisible(true);
                this.plugin.getNpcs().mark(entity, team, null);
            });
            this.apprentices.put(team, apprentice);
        }
    }

    public void remove() {
        this.apprentices.values().forEach(Villager::remove);
        this.apprentices.clear();
    }

    /**
     * Called every tick during the round.
     */
    public void tick(KtGame game) {
        for (KtTeam team : game.getTeams()) {
            Tower tower = team.getTower();
            if (tower == null || tower.getCredit() <= 0) {
                continue;
            }
            int cooldown = this.cooldowns.getOrDefault(team, 0) - 1;
            if (cooldown > 0) {
                this.cooldowns.put(team, cooldown);
                continue;
            }
            int speed = this.config.getEffect("build-speed-percent", team.getLevel(Upgrade.BUILD_SPEED));
            this.cooldowns.put(team, Math.max(1, this.config.getBuildTicks() * (100 - speed) / 100));
            this.buildNext(game, team, tower);
            if (this.plugin.getGamestate() != Gamestate.INGAME) {
                return;
            }
        }
    }

    private void buildNext(KtGame game, KtTeam team, Tower tower) {
        int index = tower.nextMissing();
        if (index < 0) {
            this.plugin.finish(team);
            return;
        }
        BlockPos pos = tower.getBlock(index);
        Block block = pos.toBlock(game.getWorld());
        block.setType(CookieItems.getBlockMaterial(), false);
        tower.fill(index);

        int thrift = this.config.getEffect("thrift-chance", team.getLevel(Upgrade.THRIFT));
        if (thrift <= 0 || ThreadLocalRandom.current().nextInt(100) >= thrift) {
            tower.consumeCredit();
        }

        Location center = block.getLocation().add(0.5, 0.5, 0.5);
        Villager apprentice = this.apprentices.get(team);
        if (apprentice != null && apprentice.isValid()) {
            Location from = apprentice.getLocation();
            Vector direction = center.toVector().subtract(from.toVector());
            float yaw = (float) Math.toDegrees(Math.atan2(-direction.getX(), direction.getZ()));
            apprentice.setRotation(yaw, 0);
            apprentice.swingMainHand();
            Effects.particle(game, from.clone().add(0, 1, 0), Particle.HAPPY_VILLAGER, 2, 0.2);
        }
        Effects.particle(game, center, Particle.BLOCK, 12, 0.3, CookieItems.getBlockMaterial().createBlockData());
        game.getWorld().playSound(center, Sound.BLOCK_STONE_PLACE, 0.8f, 1.1f);

        if (tower.isComplete()) {
            this.plugin.finish(team);
        }
    }

}
