package de.fel1x.teamcrimx.keksturm.upgrade;

import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.config.KtConfig;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
import de.fel1x.teamcrimx.keksturm.game.KtPlayer;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import de.fel1x.teamcrimx.keksturm.item.SpecialItem;
import de.fel1x.teamcrimx.keksturm.machine.PlacedMachine;
import de.fel1x.teamcrimx.keksturm.tower.Tower;
import de.fel1x.teamcrimx.keksturm.util.Effects;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * What the upgrades do: items when they are bought, and once per second the effects in the bases,
 * at the towers and at the machines.
 */
public final class UpgradeEffects {

    /** a spotted enemy is reported to the team at most this often */
    private static final long GUARD_WARNING_MILLIS = 10_000;
    /** a guard II removes the invisibility after this warning time */
    private static final long GUARD_INVISIBILITY_MILLIS = 3_000;
    /** effects last a bit longer than the update interval so they never flicker */
    private static final int EFFECT_TICKS = 50;
    private static final net.kyori.adventure.sound.Sound GUARD_WARNING_SOUND = net.kyori.adventure.sound.Sound.sound(
            Sound.BLOCK_NOTE_BLOCK_PLING, net.kyori.adventure.sound.Sound.Source.MASTER, 1f, 1.5f);

    private final KtMatch match;
    private final KtConfig config;
    private int seconds;

    public UpgradeEffects(KtMatch match) {
        this.match = match;
        this.config = match.getKtConfig();
    }

    // ---------------------------------------------------------------- items

    /**
     * Start equipment: pickaxe, progress star and the items of the bought upgrades.
     */
    public void giveKit(Player player, KtTeam team) {
        PlayerInventory inventory = player.getInventory();
        inventory.setItem(0, this.createPickaxe(team));
        inventory.setItem(8, SpecialItem.PROGRESS.create());
        this.applyItems(player, team);
    }

    /**
     * Gives a player everything the upgrades of the team include (after a purchase, respawn or rejoin).
     */
    public void applyItems(Player player, KtTeam team) {
        PlayerInventory inventory = player.getInventory();
        int efficiency = team.getLevel(Upgrade.EFFICIENCY);
        for (ItemStack item : inventory.getContents()) {
            if (item != null && item.getType() == Material.IRON_PICKAXE) {
                item.editMeta(meta -> {
                    meta.removeEnchant(Enchantment.EFFICIENCY);
                    if (efficiency > 0) {
                        meta.addEnchant(Enchantment.EFFICIENCY, efficiency, true);
                    }
                });
            }
        }
        if (team.has(Upgrade.ARMOR)) {
            this.giveArmor(player, team, EquipmentSlot.HEAD, Material.LEATHER_HELMET);
            this.giveArmor(player, team, EquipmentSlot.CHEST, Material.LEATHER_CHESTPLATE);
            this.giveArmor(player, team, EquipmentSlot.LEGS, Material.LEATHER_LEGGINGS);
            this.giveArmor(player, team, EquipmentSlot.FEET, Material.LEATHER_BOOTS);
        }
        if (team.has(Upgrade.TOWER_TELEPORT) && !this.hasSpecial(inventory, SpecialItem.TOWER_TELEPORT)) {
            inventory.addItem(SpecialItem.TOWER_TELEPORT.create());
        }
    }

    private ItemStack createPickaxe(KtTeam team) {
        ItemBuilder builder = new ItemBuilder(Material.IRON_PICKAXE).setUnbreakable();
        int efficiency = team.getLevel(Upgrade.EFFICIENCY);
        if (efficiency > 0) {
            builder.addEnchant(Enchantment.EFFICIENCY, efficiency);
        }
        return builder.toItemStack();
    }

    // only empty slots: a bought chainmail chestplate stays
    private void giveArmor(Player player, KtTeam team, EquipmentSlot slot, Material material) {
        if (!player.getInventory().getItem(slot).isEmpty()) {
            return;
        }
        player.getInventory().setItem(slot, new ItemBuilder(material).setLeatherArmorColor(team.getColor().getArmorColor())
                .setUnbreakable().toItemStack());
    }

    private boolean hasSpecial(PlayerInventory inventory, SpecialItem special) {
        for (ItemStack item : inventory.getContents()) {
            if (SpecialItem.of(item) == special) {
                return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- effects

    /**
     * Called once per second during the round.
     */
    public void tick(KtGame game) {
        this.seconds++;
        long now = System.currentTimeMillis();
        for (Player player : game.getPlaying()) {
            KtPlayer ktPlayer = game.get(player);
            KtTeam team = game.getTeam(player);
            if (ktPlayer == null || team == null || player.isDead()) {
                continue;
            }
            Location location = player.getLocation();

            int speed = team.getLevel(Upgrade.SPEED);
            if (speed > 0) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, EFFECT_TICKS, speed - 1, true, false));
            }
            if (team.has(Upgrade.HEALING) && this.seconds % this.config.getHealingSeconds() == 0 && this.isInBase(game, team, location)) {
                var maxHealth = player.getAttribute(Attribute.MAX_HEALTH);
                player.setHealth(Math.min(maxHealth != null ? maxHealth.getValue() : 20, player.getHealth() + 1));
            }

            boolean spotted = false;
            for (KtTeam enemy : game.getTeams()) {
                if (enemy == team || enemy.isEmpty()) {
                    continue;
                }
                if (this.isInBase(game, enemy, location)) {
                    if (enemy.has(Upgrade.SLOWNESS)) {
                        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, EFFECT_TICKS, 0, true, false));
                    }
                    if (enemy.has(Upgrade.WEAKNESS)) {
                        player.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, EFFECT_TICKS, 0, true, false));
                    }
                }
                if (enemy.has(Upgrade.SECURITY) && this.isNearMachine(game, enemy, location)) {
                    player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, EFFECT_TICKS, 0, true, false));
                }
                Tower tower = enemy.getTower();
                if (tower != null && tower.getArea().contains(location)) {
                    spotted |= this.atEnemyTower(player, ktPlayer, team, enemy, now);
                }
            }
            if (!spotted) {
                ktPlayer.setGuardSpottedSince(0);
            }
        }
        this.showSecurity(game);
    }

    /**
     * @return {@code true} if a guard of the tower sees the player
     */
    private boolean atEnemyTower(Player player, KtPlayer ktPlayer, KtTeam team, KtTeam enemy, long now) {
        int resistance = enemy.getLevel(Upgrade.RESISTANCE);
        if (resistance > 0) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, EFFECT_TICKS, resistance - 1, true, false));
        }
        int guard = enemy.getLevel(Upgrade.GUARD);
        if (guard <= 0) {
            return false;
        }
        Tower tower = enemy.getTower();
        if (tower != null) {
            tower.setLastAttack(now);
        }
        if (enemy.shouldWarn(player.getUniqueId(), GUARD_WARNING_MILLIS)) {
            Component message = Messages.info(Keksturm.PREFIX, player.displayName(), " aus ", team.getDisplayName(), " ist an eurem Turm");
            enemy.audience().sendMessage(message);
            enemy.audience().playSound(GUARD_WARNING_SOUND, net.kyori.adventure.sound.Sound.Emitter.self());
        }
        if (guard >= 2) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, EFFECT_TICKS, 0, true, false));
            if (player.hasPotionEffect(PotionEffectType.INVISIBILITY)) {
                if (ktPlayer.getGuardSpottedSince() == 0) {
                    ktPlayer.setGuardSpottedSince(now);
                    player.sendMessage(Messages.error(Keksturm.PREFIX, "Der Wächter hat dich entdeckt, deine Unsichtbarkeit verschwindet gleich"));
                } else if (now - ktPlayer.getGuardSpottedSince() >= GUARD_INVISIBILITY_MILLIS) {
                    player.removePotionEffect(PotionEffectType.INVISIBILITY);
                }
            }
        }
        return true;
    }

    private boolean isInBase(KtGame game, KtTeam team, Location location) {
        var spawn = team.getConfig().getSpawn();
        if (spawn == null || !location.getWorld().equals(game.getWorld())) {
            return false;
        }
        double radius = this.config.getBaseRadius();
        return game.toLocation(spawn).distanceSquared(location) <= radius * radius;
    }

    private boolean isNearMachine(KtGame game, KtTeam team, Location location) {
        int radius = this.config.getMachineRadius();
        for (PlacedMachine machine : game.getMachines()) {
            if (machine.getTeam() == team && machine.isNear(location, radius)) {
                return true;
            }
        }
        return false;
    }

    private void showSecurity(KtGame game) {
        for (PlacedMachine machine : game.getMachines()) {
            if (machine.getTeam().has(Upgrade.SECURITY) && machine.isBuilt()) {
                Location location = machine.getDropLocation(game.getWorld()).add(0, 0.5, 0);
                Effects.particle(game, location, Particle.DUST, 3, 0.3,
                        new Particle.DustOptions(machine.getTeam().getColor().getArmorColor(), 1.2f));
            }
        }
    }

    /** Text for the witch: the name of the next level */
    public static Component levelName(Upgrade upgrade, int level) {
        return Messages.text(upgrade.getDisplayName(level), NamedTextColor.YELLOW);
    }
}
