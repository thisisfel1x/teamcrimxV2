package de.fel1x.teamcrimx.keksturm.machine;

import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.crimxpaper.world.BlockPos;
import de.fel1x.teamcrimx.crimxpaper.world.Region;
import de.fel1x.teamcrimx.keksturm.config.KtConfig;
import de.fel1x.teamcrimx.keksturm.economy.CookieItems;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import de.fel1x.teamcrimx.keksturm.upgrade.Upgrade;
import de.fel1x.teamcrimx.keksturm.util.Effects;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Display;
import org.bukkit.entity.Item;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.structure.Structure;
import org.bukkit.util.BlockVector;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Placing machines on the machine areas of the own team, building them up and their production.
 */
public final class MachineManager {

    public enum PlaceResult {
        SUCCESS,
        OUTSIDE_AREA,
        BLOCKED,
        OVERLAPS
    }

    private final KtMatch match;
    private final KtConfig config;
    private final NamespacedKey key;

    public MachineManager(KtMatch match) {
        this.match = match;
        this.config = match.getKtConfig();
        this.key = new NamespacedKey(match.getPlugin(), "kt_machine");
    }

    // ---------------------------------------------------------------- items

    public ItemStack createItem(MachineType type) {
        KtConfig.MachineSettings settings = this.config.getMachine(type);
        return new ItemBuilder(type.getIcon())
                .setName(Messages.itemName(type.getDisplayName(), NamedTextColor.GOLD))
                .setLore(Messages.item(type.getDescription(), NamedTextColor.GRAY),
                        Messages.item("Rechtsklick auf eine Maschinenfläche deiner Basis", NamedTextColor.DARK_GRAY),
                        Messages.join(NamedTextColor.GRAY, "Produktion", Prefix.SEPARATOR,
                                Messages.hl(this.production(type, settings) + " alle " + settings.intervalSeconds() + " Sekunden")))
                .editMeta(meta -> meta.getPersistentDataContainer().set(this.key, PersistentDataType.STRING, type.name()))
                .toItemStack();
    }

    // the fence generator drops fences, all other machines cookies
    private String production(MachineType type, KtConfig.MachineSettings settings) {
        if (type == MachineType.FENCE_GENERATOR) {
            return settings.cookies() == 1 ? "1 Zaun" : settings.cookies() + " Zäune";
        }
        return settings.cookies() == 1 ? "1 Cookie" : settings.cookies() + " Cookies";
    }

    public @Nullable MachineType getType(@Nullable ItemStack item) {
        if (item == null || item.isEmpty() || !item.hasItemMeta()) {
            return null;
        }
        return MachineType.byName(item.getItemMeta().getPersistentDataContainer().get(this.key, PersistentDataType.STRING));
    }

    // ---------------------------------------------------------------- placing

    /**
     * Places a machine on top of the clicked block, centered.
     */
    public PlaceResult place(KtGame game, KtTeam team, MachineType type, Block clicked) {
        World world = game.getWorld();
        Structure structure = this.match.getMachineStructures().get(type);
        List<PlacedMachine.PendingBlock> blocks = new ArrayList<>();
        BlockVector size;
        if (structure != null && !structure.getPalettes().isEmpty()) {
            size = structure.getSize();
        } else {
            size = new BlockVector(1, 1, 1);
        }

        int baseY = clicked.getY() + 1;
        int originX = clicked.getX() - size.getBlockX() / 2;
        int originZ = clicked.getZ() - size.getBlockZ() / 2;
        Region bounds = new Region(new BlockPos(originX, baseY, originZ),
                new BlockPos(originX + size.getBlockX() - 1, baseY + size.getBlockY() - 1, originZ + size.getBlockZ() - 1));

        // the whole floor must be a machine area of the team
        for (int x = bounds.min().x(); x <= bounds.max().x(); x++) {
            for (int z = bounds.min().z(); z <= bounds.max().z(); z++) {
                int floorX = x;
                int floorZ = z;
                boolean inArea = team.getConfig().getMachineAreas().stream()
                        .anyMatch(area -> area.contains(floorX, baseY - 1, floorZ) || area.contains(floorX, baseY, floorZ));
                if (!inArea || !world.getBlockAt(x, baseY - 1, z).isSolid()) {
                    return PlaceResult.OUTSIDE_AREA;
                }
            }
        }
        for (PlacedMachine other : game.getMachines()) {
            if (other.getBounds().intersects(bounds)) {
                return PlaceResult.OVERLAPS;
            }
        }
        for (int x = bounds.min().x(); x <= bounds.max().x(); x++) {
            for (int y = bounds.min().y(); y <= bounds.max().y(); y++) {
                for (int z = bounds.min().z(); z <= bounds.max().z(); z++) {
                    if (!world.getBlockAt(x, y, z).getType().isAir() || game.isTowerBlock(x, y, z)) {
                        return PlaceResult.BLOCKED;
                    }
                }
            }
        }

        if (structure != null && !structure.getPalettes().isEmpty()) {
            for (BlockState state : structure.getPalettes().getFirst().getBlocks()) {
                if (state.getType().isAir() || state.getType() == Material.STRUCTURE_VOID) {
                    continue;
                }
                blocks.add(new PlacedMachine.PendingBlock(new BlockPos(originX + state.getX(), baseY + state.getY(), originZ + state.getZ()),
                        state.getBlockData()));
            }
            blocks.sort(Comparator.comparingInt((PlacedMachine.PendingBlock block) -> block.pos().y())
                    .thenComparingInt(block -> block.pos().x()).thenComparingInt(block -> block.pos().z()));
        } else {
            blocks.add(new PlacedMachine.PendingBlock(bounds.min(), type.getFallbackBlock().createBlockData()));
        }

        KtConfig.MachineSettings settings = this.config.getMachine(type);
        Location labelLocation = bounds.center(world);
        labelLocation.setY(bounds.max().y() + 1.6);
        TextDisplay label = world.spawn(labelLocation, TextDisplay.class, display -> {
            display.setBillboard(Display.Billboard.CENTER);
            display.setPersistent(false);
            display.text(this.label(type, team, 0));
        });
        PlacedMachine machine = new PlacedMachine(type, team, bounds, blocks, settings.buildSeconds() * 20, label);
        game.getMachines().add(machine);
        world.playSound(labelLocation, Sound.BLOCK_ANVIL_PLACE, 0.6f, 1.2f);
        return PlaceResult.SUCCESS;
    }

    private Component label(MachineType type, KtTeam team, int percent) {
        Component name = Messages.text(type.getDisplayName(), team.getColor().getTextColor());
        return percent >= 100 ? name : Component.text().append(name)
                .append(Messages.text(" " + percent + "%", NamedTextColor.GRAY)).build();
    }

    // ---------------------------------------------------------------- production

    /**
     * Called every tick during the round.
     */
    public void tick(KtGame game, long tick) {
        World world = game.getWorld();
        for (PlacedMachine machine : game.getMachines()) {
            KtConfig.MachineSettings settings = this.config.getMachine(machine.getType());
            if (!machine.isBuilt()) {
                boolean done = machine.build(world);
                TextDisplay label = machine.getLabel();
                if (label != null && (done || tick % 10 == 0)) {
                    label.text(this.label(machine.getType(), machine.getTeam(), machine.getBuildPercent()));
                }
                if (done) {
                    machine.setNextDrop(tick + this.interval(machine, settings));
                    world.playSound(machine.getDropLocation(world), Sound.BLOCK_BEACON_ACTIVATE, 0.6f, 1.4f);
                }
                continue;
            }
            if (tick < machine.getNextDrop()) {
                continue;
            }
            machine.setNextDrop(tick + this.interval(machine, settings));
            if (machine.getTeam().isAbandoned() && ThreadLocalRandom.current().nextInt(100) >= this.config.getAbandonedProduction()) {
                continue;
            }
            this.produce(game, machine, settings);
        }
    }

    private long interval(PlacedMachine machine, KtConfig.MachineSettings settings) {
        int quickSpawn = this.config.getEffect("quick-spawn-percent", machine.getTeam().getLevel(Upgrade.QUICK_SPAWN));
        return Math.max(1, (long) settings.intervalSeconds() * 20 * (100 - quickSpawn) / 100);
    }

    private void produce(KtGame game, PlacedMachine machine, KtConfig.MachineSettings settings) {
        World world = game.getWorld();
        Location location = machine.getDropLocation(world);
        ItemStack product;
        if (machine.getType() == MachineType.FENCE_GENERATOR) {
            product = new ItemStack(ThreadLocalRandom.current().nextInt(100) < 10 ? Material.OAK_FENCE_GATE : Material.OAK_FENCE);
        } else if (settings.blockChance() > 0 && ThreadLocalRandom.current().nextInt(100) < settings.blockChance()) {
            product = CookieItems.cookieBlock(1);
        } else {
            product = CookieItems.cookie(settings.cookies());
        }
        Item item = world.dropItem(location, product);
        item.setVelocity(new Vector(0, 0.1, 0));
        Effects.particle(game, location, Particle.HAPPY_VILLAGER, 3, 0.3);
    }

    /** @return the number of finished machines of all teams */
    public int countMachines(KtGame game) {
        return game.getMachines().size();
    }

    public void removeLabels(KtGame game) {
        game.getMachines().forEach(machine -> {
            if (machine.getLabel() != null) {
                machine.getLabel().remove();
            }
        });
    }
}
