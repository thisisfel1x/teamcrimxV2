package de.fel1x.teamcrimx.bedwars.special;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.BedWarsMatch;
import de.fel1x.teamcrimx.bedwars.game.BedWarsGame;
import de.fel1x.teamcrimx.bedwars.game.BedWarsPlayer;
import de.fel1x.teamcrimx.bedwars.game.BedWarsTeam;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Rescue platform, warp powder, parachute and TNT sheep.
 */
public class SpecialItemListener implements Listener {

    private static final int PLATFORM_RADIUS = 1;
    private static final long PLATFORM_TICKS = 12 * 20;
    private static final int PLATFORM_COOLDOWN_TICKS = 10 * 20;
    private static final int WARP_TICKS = 3 * 20;

    private final BedWars bedWars;
    private final Map<UUID, BukkitTask> warps = new HashMap<>();
    private final Map<UUID, BukkitTask> parachutes = new HashMap<>();

    public SpecialItemListener(BedWars bedWars) {
        this.bedWars = bedWars;
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void on(PlayerInteractEvent event) {
        if (!event.getAction().isRightClick() || event.getHand() == null) {
            return;
        }
        ItemStack item = event.getItem();
        SpecialItem special = SpecialItem.of(item);
        if (special == null || special == SpecialItem.TEAM_CHEST) {
            return;
        }
        // the items must never do their vanilla thing (spawn eggs, ...)
        event.setCancelled(true);

        Player player = event.getPlayer();
        BedWarsMatch match = this.bedWars.getMatch(player);
        if (match == null || match.getGamestate() != Gamestate.INGAME) {
            return;
        }
        BedWarsGame game = match.getGame();
        BedWarsPlayer bedWarsPlayer = game.get(player);
        if (bedWarsPlayer == null || bedWarsPlayer.getTeam() == null || !bedWarsPlayer.isAlive()) {
            return;
        }
        BedWarsTeam team = bedWarsPlayer.getTeam();
        EquipmentSlot hand = event.getHand();

        switch (special) {
            case RESCUE_PLATFORM -> this.rescuePlatform(match, player, team, hand);
            case WARP_POWDER -> this.startWarp(match, player, team);
            case PARACHUTE -> this.parachute(player, hand);
            case TNT_SHEEP -> {
                Block clicked = event.getClickedBlock();
                if (event.getAction() != Action.RIGHT_CLICK_BLOCK || clicked == null) {
                    return;
                }
                Block spawn = clicked.getRelative(Objects.requireNonNullElse(event.getBlockFace(), BlockFace.UP));
                consume(player, hand);
                TntSheep.spawn(match, player, team, spawn.getLocation().add(0.5, 0, 0.5));
            }
            default -> {
            }
        }
    }

    // ---------------------------------------------------------------- rescue platform

    private void rescuePlatform(BedWarsMatch match, Player player, BedWarsTeam team, EquipmentSlot hand) {
        if (isOnGround(player)) {
            player.sendMessage(Messages.error(BedWars.PREFIX, "Die Rettungsplattform funktioniert nur in der Luft"));
            return;
        }
        if (player.hasCooldown(Material.BLAZE_ROD)) {
            return;
        }
        BedWarsGame game = match.getGame();
        Block center = player.getLocation().getBlock().getRelative(BlockFace.DOWN, 2);
        Material glass = team.getColor().getGlass();
        List<Block> placed = new ArrayList<>();
        for (int x = -PLATFORM_RADIUS; x <= PLATFORM_RADIUS; x++) {
            for (int z = -PLATFORM_RADIUS; z <= PLATFORM_RADIUS; z++) {
                Block block = center.getRelative(x, 0, z);
                if (block.getType().isAir() && game.getArena().isInside(block.getX(), block.getY(), block.getZ())) {
                    block.setType(glass, false);
                    game.addPlacedBlock(block);
                    placed.add(block);
                }
            }
        }
        if (placed.isEmpty()) {
            return;
        }
        consume(player, hand);
        player.setFallDistance(0);
        player.setCooldown(Material.BLAZE_ROD, PLATFORM_COOLDOWN_TICKS);
        player.playSound(player.getLocation(), Sound.BLOCK_GLASS_PLACE, 1f, 1f);

        match.tasks().later(() -> {
            for (Block block : placed) {
                if (block.getType() == glass && game.isPlacedBlock(block)) {
                    block.setType(Material.AIR);
                    game.removePlacedBlock(block);
                }
            }
        }, PLATFORM_TICKS);
    }

    // ---------------------------------------------------------------- warp powder

    private void startWarp(BedWarsMatch match, Player player, BedWarsTeam team) {
        if (this.warps.containsKey(player.getUniqueId())) {
            return;
        }
        Location start = player.getLocation();
        Location target = match.getGame().toLocation(Objects.requireNonNull(team.getConfig().getSpawn()));
        player.sendMessage(Messages.info(BedWars.PREFIX, "Du wirst in ", Messages.hl("3 Sekunden"), " teleportiert, bewege dich nicht"));

        int[] ticks = {0};
        BukkitTask task = this.bedWars.getServer().getScheduler().runTaskTimer(this.bedWars, () -> {
            if (!player.isOnline() || match.isClosed() || !match.contains(player) || !match.getGame().isAlive(player)) {
                this.cancelWarp(player, false);
                return;
            }
            Location now = player.getLocation();
            if (now.getBlockX() != start.getBlockX() || now.getBlockY() != start.getBlockY() || now.getBlockZ() != start.getBlockZ()) {
                this.cancelWarp(player, true);
                return;
            }
            ticks[0] += 2;
            double angle = ticks[0] * 0.5;
            double height = (double) ticks[0] / WARP_TICKS * 2;
            player.getWorld().spawnParticle(Particle.PORTAL, now.clone().add(Math.cos(angle) * 0.8, height, Math.sin(angle) * 0.8), 3, 0, 0, 0, 0);
            player.getWorld().spawnParticle(Particle.PORTAL, now.clone().add(-Math.cos(angle) * 0.8, height, -Math.sin(angle) * 0.8), 3, 0, 0, 0, 0);

            if (ticks[0] >= WARP_TICKS) {
                this.warps.remove(player.getUniqueId()).cancel();
                if (removeOne(player, SpecialItem.WARP_POWDER)) {
                    player.teleportAsync(target);
                    player.playSound(target, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
                }
            }
        }, 0L, 2L);
        this.warps.put(player.getUniqueId(), task);
    }

    private void cancelWarp(Player player, boolean message) {
        BukkitTask task = this.warps.remove(player.getUniqueId());
        if (task == null) {
            return;
        }
        task.cancel();
        if (message && player.isOnline()) {
            player.sendMessage(Messages.error(BedWars.PREFIX, "Der Teleport wurde abgebrochen"));
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void on(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player) {
            this.cancelWarp(player, true);
        }
    }

    // ---------------------------------------------------------------- parachute

    private void parachute(Player player, EquipmentSlot hand) {
        if (isOnGround(player) || player.getFallDistance() <= 0 || this.parachutes.containsKey(player.getUniqueId())) {
            player.sendMessage(Messages.error(BedWars.PREFIX, "Der Fallschirm funktioniert nur im Fall"));
            return;
        }
        consume(player, hand);
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 60 * 20, 0, false, false, true));
        player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_ELYTRA, 1f, 1f);

        // slow falling also prevents the fall damage; it ends with the landing
        BukkitTask task = this.bedWars.getServer().getScheduler().runTaskTimer(this.bedWars, () -> {
            if (!player.isOnline() || player.isDead() || isOnGround(player)) {
                player.removePotionEffect(PotionEffectType.SLOW_FALLING);
                player.setFallDistance(0);
                BukkitTask running = this.parachutes.remove(player.getUniqueId());
                if (running != null) {
                    running.cancel();
                }
            }
        }, 5L, 2L);
        this.parachutes.put(player.getUniqueId(), task);
    }

    @EventHandler
    public void on(PlayerQuitEvent event) {
        this.cancelWarp(event.getPlayer(), false);
        BukkitTask parachute = this.parachutes.remove(event.getPlayer().getUniqueId());
        if (parachute != null) {
            parachute.cancel();
        }
    }

    // ---------------------------------------------------------------- helper

    // the client decides whether a player is on ground, so the block below is checked instead
    private static boolean isOnGround(Player player) {
        Location feet = player.getLocation();
        return feet.clone().subtract(0, 0.1, 0).getBlock().isSolid() || feet.getBlock().isSolid();
    }

    private static void consume(Player player, EquipmentSlot hand) {
        ItemStack item = player.getInventory().getItem(hand);
        item.setAmount(item.getAmount() - 1);
        player.getInventory().setItem(hand, item.getAmount() > 0 ? item : null);
    }

    private static boolean removeOne(Player player, SpecialItem special) {
        ItemStack[] contents = player.getInventory().getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (SpecialItem.of(item) == special) {
                item.setAmount(item.getAmount() - 1);
                player.getInventory().setItem(slot, item.getAmount() > 0 ? item : null);
                return true;
            }
        }
        return false;
    }
}
