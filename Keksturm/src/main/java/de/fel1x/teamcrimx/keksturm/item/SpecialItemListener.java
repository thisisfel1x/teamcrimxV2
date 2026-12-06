package de.fel1x.teamcrimx.keksturm.item;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.world.BlockPos;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.keksturm.config.KtConfig;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
import de.fel1x.teamcrimx.keksturm.game.KtPlayer;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import de.fel1x.teamcrimx.keksturm.listener.BuildRules;
import de.fel1x.teamcrimx.keksturm.tower.Tower;
import de.fel1x.teamcrimx.keksturm.upgrade.Upgrade;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * What the special items of the trader do: tower, teleporter, cookie breaker, mine, trap, tower
 * teleport and the progress star.
 */
public class SpecialItemListener implements Listener {

    private static final float MINE_POWER = 2.5f;

    private final Keksturm plugin;
    private final KtConfig config;

    public SpecialItemListener(Keksturm plugin) {
        this.plugin = plugin;
        this.config = plugin.getKtConfig();
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void on(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        KtMatch match = this.plugin.getMatch(player);
        if (match == null || match.getGamestate() != Gamestate.INGAME) {
            return;
        }
        KtGame game = match.getGame();
        KtTeam team = game.getTeam(player);
        if (team == null) {
            return;
        }
        if (event.getAction() == Action.PHYSICAL) {
            this.stepOn(event, player, game, team);
            return;
        }
        if (event.getHand() != EquipmentSlot.HAND || !event.getAction().isRightClick()) {
            return;
        }
        ItemStack item = event.getItem();
        SpecialItem special = SpecialItem.of(item);
        if (special == null || item == null) {
            return;
        }
        switch (special) {
            case TOWER -> {
                event.setCancelled(true);
                this.buildTower(player, game, team, item);
            }
            case TELEPORTER -> {
                event.setCancelled(true);
                this.startTeleport(match, player, game, team, item);
            }
            case COOKIE_BREAKER -> {
                event.setCancelled(true);
                Block block = event.getClickedBlock();
                if (event.getAction() == Action.RIGHT_CLICK_BLOCK && block != null) {
                    match.getCookieBlocks().useBreaker(game, player, team, block, item);
                }
            }
            case TOWER_TELEPORT -> {
                event.setCancelled(true);
                this.towerTeleport(player, game, team);
            }
            case PROGRESS -> {
                event.setCancelled(true);
                match.getProgress().open(player);
            }
            default -> {
                // mines, traps and cloud blocks are placed normally
            }
        }
    }

    // ---------------------------------------------------------------- tower

    private void buildTower(Player player, KtGame game, KtTeam team, ItemStack item) {
        int height = this.config.getTowerHeight();
        Block base = player.getLocation().getBlock();
        if (!base.getRelative(0, -1, 0).getType().isSolid()) {
            player.sendMessage(Messages.error(Keksturm.PREFIX, "Du musst auf dem Boden stehen"));
            return;
        }
        // the pillar plus two blocks of room for the player above it
        for (int y = 0; y < height + 2; y++) {
            Block block = base.getRelative(0, y, 0);
            if (!block.getType().isAir() || BuildRules.check(game, block, this.config.getProtectedRadius()) != null) {
                player.sendMessage(Messages.error(Keksturm.PREFIX, "Hier ist kein Platz für einen Tower"));
                return;
            }
        }
        Location target = player.getLocation().clone().add(0, height, 0);
        player.teleport(target);
        for (int y = 0; y < height; y++) {
            Block block = base.getRelative(0, y, 0);
            block.setType(team.getColor().getWool());
            game.addPlaced(block);
        }
        item.setAmount(item.getAmount() - 1);
        player.playSound(player.getLocation(), Sound.BLOCK_WOOL_PLACE, 1f, 1f);
    }

    // ---------------------------------------------------------------- teleporter

    private void startTeleport(KtMatch match, Player player, KtGame game, KtTeam team, ItemStack item) {
        KtPlayer ktPlayer = game.get(player);
        if (ktPlayer == null) {
            return;
        }
        if (ktPlayer.getTeleport() != null) {
            player.sendMessage(Messages.error(Keksturm.PREFIX, "Du wirst bereits teleportiert"));
            return;
        }
        int seconds = this.config.getItemSeconds("teleporter-seconds", 3);
        player.sendMessage(Messages.info(Keksturm.PREFIX, "Du wirst in ", Messages.hl(seconds == 1 ? "einer Sekunde" : seconds + " Sekunden"),
                " teleportiert, bewege dich nicht"));
        player.playSound(player.getLocation(), Sound.BLOCK_PORTAL_TRIGGER, 0.3f, 1.6f);
        ktPlayer.setTeleport(match.tasks().later(() -> {
            ktPlayer.setTeleport(null);
            if (match.getGamestate() != Gamestate.INGAME || !player.isOnline() || !match.contains(player)) {
                return;
            }
            ItemStack held = this.find(player, SpecialItem.TELEPORTER);
            if (held == null) {
                return;
            }
            held.setAmount(held.getAmount() - 1);
            player.teleportAsync(match.getSpawn(team));
            player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
        }, seconds * 20L));
    }

    private @org.jetbrains.annotations.Nullable ItemStack find(Player player, SpecialItem special) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (SpecialItem.of(item) == special) {
                return item;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- tower teleport

    private void towerTeleport(Player player, KtGame game, KtTeam team) {
        KtPlayer ktPlayer = game.get(player);
        Tower tower = team.getTower();
        int level = team.getLevel(Upgrade.TOWER_TELEPORT);
        if (ktPlayer == null || tower == null || level <= 0) {
            return;
        }
        long cooldown = ktPlayer.getTowerTeleportCooldown();
        if (cooldown > 0) {
            player.sendMessage(Messages.error(Keksturm.PREFIX, "Du kannst dich erst in ", Messages.hl((cooldown + 999) / 1000 + " Sekunden"),
                    " wieder teleportieren"));
            return;
        }
        ktPlayer.setTowerTeleportCooldown(this.config.getEffect("tower-teleport-cooldown", level) * 1000L);
        Location top = tower.getTop(game.getWorld());
        top.setYaw(player.getLocation().getYaw());
        player.teleportAsync(top);
        player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.2f);
    }

    // ---------------------------------------------------------------- mines and traps

    private void stepOn(PlayerInteractEvent event, Player player, KtGame game, KtTeam team) {
        Block block = event.getClickedBlock();
        if (block == null || block.getType() != Material.STONE_PRESSURE_PLATE) {
            return;
        }
        long key = BlockPos.key(block.getX(), block.getY(), block.getZ());
        KtTeam owner = game.getMines().get(key);
        if (owner == null) {
            return;
        }
        event.setCancelled(true);
        if (owner == team) {
            return;
        }
        game.getMines().remove(key);
        game.removePlaced(block);
        block.setType(Material.AIR);
        Player source = owner.getMembers().stream().findFirst().orElse(null);
        block.getWorld().createExplosion(source, block.getLocation().add(0.5, 0.2, 0.5), MINE_POWER, false, true);
    }

    @EventHandler(ignoreCancelled = true)
    public void on(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()) {
            return;
        }
        Player player = event.getPlayer();
        KtMatch match = this.plugin.getMatch(player);
        if (match == null || match.getGamestate() != Gamestate.INGAME) {
            return;
        }
        KtGame game = match.getGame();
        KtPlayer ktPlayer = game.get(player);
        if (ktPlayer != null) {
            // a teleporter only works while standing still
            if (ktPlayer.getTeleport() != null) {
                ktPlayer.cancelTeleport();
                player.sendMessage(Messages.error(Keksturm.PREFIX, "Der Teleport wurde abgebrochen"));
            }
        }
        if (game.getTraps().isEmpty()) {
            return;
        }
        KtTeam team = game.getTeam(player);
        Block block = event.getTo().getBlock();
        long key = BlockPos.key(block.getX(), block.getY(), block.getZ());
        KtTeam owner = game.getTraps().get(key);
        if (team == null || owner == null || owner == team) {
            return;
        }
        game.getTraps().remove(key);
        game.removePlaced(block);
        block.setType(Material.AIR);
        int ticks = this.config.getItemSeconds("trap-seconds", 9) * 20;
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, 1));
        player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, ticks, 0));
        player.playSound(player.getLocation(), Sound.ENTITY_SPIDER_AMBIENT, 1f, 0.8f);
        owner.audience().sendMessage(Messages.info(Keksturm.PREFIX, player.displayName(), " ist in eure Falle gelaufen"));
    }

    // the progress star and the tower teleport belong to the player
    @EventHandler(ignoreCancelled = true)
    public void on(PlayerDropItemEvent event) {
        SpecialItem special = SpecialItem.of(event.getItemDrop().getItemStack());
        if (special == SpecialItem.PROGRESS || special == SpecialItem.TOWER_TELEPORT) {
            event.setCancelled(true);
        }
    }
}
