package de.fel1x.teamcrimx.keksturm.setup;

import com.infernalsuite.asp.api.world.SlimeWorld;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.crimxpaper.world.BlockPos;
import de.fel1x.teamcrimx.crimxpaper.world.Position;
import de.fel1x.teamcrimx.crimxpaper.world.Region;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.arena.ArenaConfig;
import de.fel1x.teamcrimx.keksturm.arena.MachineStructures;
import de.fel1x.teamcrimx.keksturm.arena.NpcType;
import de.fel1x.teamcrimx.keksturm.arena.TeamConfig;
import de.fel1x.teamcrimx.keksturm.arena.Variant;
import de.fel1x.teamcrimx.keksturm.config.KtConfig;
import de.fel1x.teamcrimx.keksturm.config.Names;
import de.fel1x.teamcrimx.keksturm.game.TeamColor;
import de.fel1x.teamcrimx.keksturm.machine.MachineType;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.structure.Structure;
import org.bukkit.util.BlockVector;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * Map setup on the setup server:
 * <ol>
 *     <li>{@code /kt setup import <ordner> <map>} converts a world folder of the server into a slime world in the database</li>
 *     <li>{@code /kt setup create <map> <variante>} creates the configuration and starts the setup</li>
 *     <li>Setup hotbar: areas with the selection wand, per team spawn, NPCs, apprentice, tower and machine areas</li>
 *     <li>{@code /kt setup save} checks everything and saves map and configuration - complete maps are enabled</li>
 * </ol>
 * Machine structures are built once on any map and saved with {@code /kt setup machine <typ>}.
 */
public final class SetupManager {

    private static final Component PREFIX = Prefix.of("Setup", NamedTextColor.RED);
    private static final BlockFace[] NEIGHBOURS = {BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};
    /** the largest machine structure on each axis */
    private static final int MAX_MACHINE_SIZE = 9;
    /** particles drawn along one edge of a region at most */
    private static final int MAX_EDGE_POINTS = 60;

    private final Keksturm plugin;
    private final KtConfig config;
    private final Map<UUID, SetupSession> sessions = new HashMap<>();

    public SetupManager(Keksturm plugin) {
        this.plugin = plugin;
        this.config = plugin.getKtConfig();
        SetupTool.init(plugin, this.config.getTowerMarker());
    }

    public static Component prefix() {
        return PREFIX;
    }

    public @Nullable SetupSession getSession(Player player) {
        return this.sessions.get(player.getUniqueId());
    }

    // ---------------------------------------------------------------- import

    public void importWorld(Player player, String folder, String mapName) {
        File worldFolder = new File(Bukkit.getWorldContainer(), folder);
        if (!worldFolder.isDirectory()) {
            player.sendMessage(Messages.error(PREFIX, "Der Ordner ", Messages.hl(folder), " existiert nicht im Server-Verzeichnis"));
            return;
        }
        if (Bukkit.getWorld(folder) != null) {
            player.sendMessage(Messages.error(PREFIX, "Die Welt ist geladen und kann nicht importiert werden"));
            return;
        }
        player.sendMessage(Messages.info(PREFIX, "Die Welt wird importiert"));
        CrimxAPI.get().async(() -> this.plugin.getMapWorlds().importWorld(worldFolder, mapName)).whenComplete((imported, throwable) -> Tasks.sync(() -> {
            if (throwable != null) {
                this.plugin.getLogger().log(Level.SEVERE, "Import of " + folder + " failed", throwable);
                player.sendMessage(Messages.error(PREFIX, "Der Import ist fehlgeschlagen, siehe Konsole"));
            } else if (!imported) {
                player.sendMessage(Messages.error(PREFIX, "Eine Map mit diesem Namen existiert bereits"));
            } else {
                player.sendMessage(Messages.success(PREFIX, "Die Map ", Messages.hl(mapName), " wurde importiert, weiter mit /kt setup create"));
            }
        }));
    }

    // ---------------------------------------------------------------- create and edit

    public void create(Player player, String mapName, Variant variant) {
        CrimxAPI.get().async(() -> {
            if (this.plugin.getArenas().find(mapName) != null) {
                return "exists";
            }
            if (!this.plugin.getMapWorlds().exists(mapName)) {
                return "missing";
            }
            this.plugin.getArenas().save(new ArenaConfig(mapName, variant), false);
            return "ok";
        }).whenComplete((result, throwable) -> Tasks.sync(() -> {
            if (throwable != null) {
                this.plugin.getLogger().log(Level.SEVERE, "Map " + mapName + " could not be created", throwable);
                player.sendMessage(Messages.error(PREFIX, "Die Map konnte nicht angelegt werden, siehe Konsole"));
                return;
            }
            switch (result) {
                case "exists" -> player.sendMessage(Messages.error(PREFIX, "Die Map existiert bereits, nutze /kt setup edit"));
                case "missing" -> player.sendMessage(Messages.error(PREFIX, "Importiere die Welt zuerst mit /kt setup import"));
                default -> this.edit(player, mapName);
            }
        }));
    }

    public void edit(Player player, String mapName) {
        if (this.sessions.containsKey(player.getUniqueId())) {
            player.sendMessage(Messages.error(PREFIX, "Beende zuerst dein aktuelles Setup mit /kt setup leave"));
            return;
        }
        player.sendMessage(Messages.info(PREFIX, "Die Map wird geladen"));
        CrimxAPI.get().async(() -> {
            ArenaConfig arena = this.plugin.getArenas().find(mapName);
            if (arena == null) {
                throw new IllegalArgumentException("unknown map");
            }
            World loaded = Bukkit.getWorld(arena.getWorldName());
            SlimeWorld world = loaded == null ? this.plugin.getMapWorlds().read(arena.getName(), false) : null;
            return Map.entry(arena, Optional.ofNullable(world));
        }).whenComplete((result, throwable) -> Tasks.sync(() -> {
            if (throwable != null) {
                player.sendMessage(Messages.error(PREFIX, "Die Map konnte nicht geladen werden ", Messages.hl("(" + rootMessage(throwable) + ")")));
                return;
            }
            ArenaConfig arena = result.getKey();
            World world = result.getValue().map(this.plugin.getMapWorlds()::load).orElseGet(() -> Bukkit.getWorld(arena.getWorldName()));
            if (world == null || !player.isOnline()) {
                return;
            }
            world.setAutoSave(false);
            world.setGameRule(GameRules.ADVANCE_TIME, false);
            world.setGameRule(GameRules.ADVANCE_WEATHER, false);
            world.setGameRule(GameRules.SPAWN_MOBS, false);
            world.setTime(6000);

            SetupSession session = new SetupSession(arena, world);
            this.sessions.put(player.getUniqueId(), session);
            this.giveTools(player);
            player.setGameMode(org.bukkit.GameMode.CREATIVE);
            Position spectator = arena.getSpectator();
            player.teleportAsync(spectator != null ? spectator.toLocation(world) : world.getSpawnLocation());
            player.sendMessage(Messages.success(PREFIX, "Du richtest ", Messages.hl(arena.getName()), " (" + arena.getVariant().getName() + ") ein"));
            player.sendMessage(Messages.info(PREFIX, "Turmblöcke markierst du mit ", Messages.hl(this.config.getTowerMarker().name()),
                    ", empfohlen sind ", Messages.hl(this.config.getRecommendedTowerBlocks(arena.getVariant()) + " Blöcke")));
            this.sendTeam(player, session);
            this.sendMissing(player, session);
        }));
    }

    private void giveTools(Player player) {
        player.getInventory().clear();
        for (SetupTool tool : SetupTool.values()) {
            player.getInventory().setItem(tool.getSlot(), tool.createItem());
        }
    }

    // ---------------------------------------------------------------- positions

    /**
     * A position tool captured a block.
     */
    public void applyTool(Player player, SetupSession session, SetupTool tool, Block block) {
        TeamConfig team = session.getTeamConfig();
        Component teamName = this.teamName(session.getTeam());
        Location location = player.getLocation();
        // on top of the block, looking where the player looks
        Position onTop = new Position(block.getX() + 0.5, block.getY() + 1, block.getZ() + 0.5, Math.round(location.getYaw() / 45f) * 45f, 0);

        switch (tool) {
            case SPAWN -> {
                Position old = team.getSpawn();
                team.setSpawn(onTop);
                session.record("Spawn von Team " + session.getTeam().getDisplayName(), () -> team.setSpawn(old));
                player.sendMessage(Messages.success(PREFIX, "Spawn von ", teamName, " gesetzt"));
            }
            case APPRENTICE -> {
                Position old = team.getApprentice();
                team.setApprentice(onTop);
                session.record("Startpunkt " + Names.apprentice(), () -> team.setApprentice(old));
                player.sendMessage(Messages.success(PREFIX, "Startpunkt ", Messages.hl(Names.apprentice()), " von ", teamName, " gesetzt"));
            }
            case SPECTATOR -> {
                Position old = session.getArena().getSpectator();
                session.getArena().setSpectator(new Position(onTop.x(), onTop.y() + 1, onTop.z(), onTop.yaw(), 0));
                session.record("Spectator-Spawn", () -> session.getArena().setSpectator(old));
                player.sendMessage(Messages.success(PREFIX, "Der Spectator-Spawn wurde gesetzt"));
            }
            case NPC -> this.openNpcMenu(player, session, onTop);
            case TOWER -> this.captureTower(player, session, block);
            default -> {
            }
        }
    }

    private void openNpcMenu(Player player, SetupSession session, Position position) {
        Gui gui = Gui.gui().title(Component.text("● NPC wählen")).rows(1).disableAllInteractions().create();
        int slot = 2;
        for (NpcType type : NpcType.values()) {
            boolean set = session.getTeamConfig().getNpcs().containsKey(type);
            gui.setItem(slot, new GuiItem(new ItemBuilder(type.getIcon())
                    .setName(Messages.itemName(type.getDisplayName(), type.getColor()))
                    .setLore(Messages.item(set ? "Bereits gesetzt, wird ersetzt" : "Noch nicht gesetzt", set ? NamedTextColor.YELLOW : NamedTextColor.GRAY))
                    .toItemStack(), event -> {
                player.closeInventory();
                Map<NpcType, Position> npcs = session.getTeamConfig().getNpcs();
                Position old = npcs.put(type, position);
                session.record(type.getDisplayName(), () -> {
                    if (old != null) {
                        npcs.put(type, old);
                    } else {
                        npcs.remove(type);
                    }
                });
                player.sendMessage(Messages.success(PREFIX, Messages.hl(type.getDisplayName()), " von ", this.teamName(session.getTeam()), " gesetzt"));
            }));
            slot += 2;
        }
        gui.open(player);
    }

    /**
     * Takes all marker blocks connected to the block as the tower of the team. They are built bottom
     * up, on each layer starting next to the apprentice.
     */
    private void captureTower(Player player, SetupSession session, Block start) {
        Material marker = this.config.getTowerMarker();
        if (start.getType() != marker) {
            player.sendMessage(Messages.error(PREFIX, "Das ist kein Markierungsblock ", Messages.hl("(" + marker.name() + ")")));
            return;
        }
        int max = this.config.getMaxTowerBlocks();
        Set<Long> visited = new HashSet<>();
        List<BlockPos> blocks = new ArrayList<>();
        Deque<Block> queue = new ArrayDeque<>();
        queue.add(start);
        visited.add(BlockPos.key(start.getX(), start.getY(), start.getZ()));
        while (!queue.isEmpty()) {
            Block block = queue.poll();
            blocks.add(BlockPos.of(block));
            if (blocks.size() > max) {
                player.sendMessage(Messages.error(PREFIX, "Der Turm hat mehr als ", Messages.hl(max + " Blöcke"), ", siehe setup.max-tower-blocks"));
                return;
            }
            for (BlockFace face : NEIGHBOURS) {
                Block next = block.getRelative(face);
                if (next.getType() == marker && visited.add(BlockPos.key(next.getX(), next.getY(), next.getZ()))) {
                    queue.add(next);
                }
            }
        }

        for (Map.Entry<TeamColor, TeamConfig> entry : session.getArena().getTeams().entrySet()) {
            if (entry.getKey() != session.getTeam() && entry.getValue().getTower().stream().anyMatch(pos -> visited.contains(pos.key()))) {
                player.sendMessage(Messages.error(PREFIX, "Diese Blöcke gehören schon zum Turm von ", this.teamName(entry.getKey())));
                return;
            }
        }

        Position apprentice = session.getTeamConfig().getApprentice();
        BlockPos reference = apprentice != null ? new BlockPos((int) Math.floor(apprentice.x()), (int) Math.floor(apprentice.y()),
                (int) Math.floor(apprentice.z())) : BlockPos.of(start);
        blocks.sort(Comparator.comparingInt(BlockPos::y).thenComparingDouble(pos -> distanceSquared(pos, reference)));

        TeamConfig team = session.getTeamConfig();
        List<BlockPos> old = List.copyOf(team.getTower());
        team.setTower(blocks);
        session.record("Turm von Team " + session.getTeam().getDisplayName(), () -> team.setTower(old));
        player.sendMessage(Messages.success(PREFIX, "Turm von ", this.teamName(session.getTeam()), " gesetzt ",
                Messages.hl("(" + blocks.size() + " Blöcke)")));
        if (apprentice == null) {
            player.sendMessage(Messages.info(PREFIX, "Setze zuerst den Startpunkt des Lehrlings, damit er neben sich zu bauen beginnt"));
        }
        int other = session.getArena().getTeams().values().stream().mapToInt(config -> config.getTower().size()).filter(size -> size > 0)
                .filter(size -> size != blocks.size()).findFirst().orElse(-1);
        if (other > 0) {
            player.sendMessage(Messages.error(PREFIX, "Ein anderer Turm hat ", Messages.hl(other + " Blöcke"), ", alle Türme brauchen gleich viele"));
        }
    }

    // ---------------------------------------------------------------- selection

    public void openSelectionMenu(Player player, SetupSession session) {
        Region selection = session.getSelection();
        if (selection == null) {
            player.sendMessage(Messages.error(PREFIX, "Setze zuerst beide Ecken mit dem Auswahl-Werkzeug"));
            return;
        }
        Gui gui = Gui.gui().title(Component.text("● Auswahl verwenden")).rows(1).disableAllInteractions().create();
        gui.setItem(0, this.selectionItem(Material.BARRIER, "Spielbereich", "Bauen und Kämpfen nur hier, darunter stirbt man",
                () -> this.setBounds(player, session, selection)));
        gui.setItem(2, this.selectionItem(Material.GOLD_BLOCK, "Mitte hinzufügen", "Goldblöcke hier liefern Cookies",
                () -> this.addRegion(player, session, session.getArena().getMiddle(), "Mitte", selection)));
        gui.setItem(4, this.selectionItem(Material.WATER_BUCKET, "Regenbereich hinzufügen", "Hier fällt der Cookie-Regen",
                () -> this.addRegion(player, session, session.getArena().getRain(), "Regenbereich", selection)));
        gui.setItem(6, this.selectionItem(Material.IRON_BLOCK, "Maschinenfläche hinzufügen", "Für das aktuelle Team",
                () -> this.addRegion(player, session, session.getTeamConfig().getMachineAreas(),
                        "Maschinenfläche von Team " + session.getTeam().getDisplayName(), selection)));
        gui.setItem(8, this.selectionItem(Material.STRUCTURE_BLOCK, "Maschine speichern", "Die Blöcke der Auswahl werden zur Maschine",
                () -> this.openMachineMenu(player)));
        gui.open(player);
    }

    private GuiItem selectionItem(Material icon, String name, String description, Runnable action) {
        return new GuiItem(new ItemBuilder(icon)
                .setName(Messages.itemName(name, NamedTextColor.YELLOW))
                .setLore(Messages.item(description, NamedTextColor.GRAY))
                .toItemStack(), event -> action.run());
    }

    private void setBounds(Player player, SetupSession session, Region selection) {
        player.closeInventory();
        Region old = session.getArena().getBounds();
        session.getArena().setBounds(selection);
        session.record("Spielbereich", () -> session.getArena().setBounds(old));
        player.sendMessage(Messages.success(PREFIX, "Der Spielbereich wurde gesetzt ", Messages.hl("(" + format(selection) + ")")));
    }

    private void addRegion(Player player, SetupSession session, List<Region> regions, String name, Region selection) {
        player.closeInventory();
        regions.add(selection);
        session.record(name, () -> regions.remove(selection));
        player.sendMessage(Messages.success(PREFIX, Messages.hl(name), " hinzugefügt ", Messages.hl("(" + format(selection) + ")")));
    }

    private void openMachineMenu(Player player) {
        Gui gui = Gui.gui().title(Component.text("● Maschine speichern")).rows(1).disableAllInteractions().create();
        int slot = 0;
        for (MachineType type : MachineType.values()) {
            boolean saved = this.plugin.getMachineStructures().get(type) != null;
            gui.setItem(slot++, new GuiItem(new ItemBuilder(type.getIcon())
                    .setName(Messages.itemName(type.getDisplayName(), NamedTextColor.YELLOW))
                    .setLore(Messages.item(saved ? "Gespeichert, wird ersetzt" : "Noch nicht gespeichert", saved ? NamedTextColor.GREEN : NamedTextColor.GRAY))
                    .toItemStack(), event -> {
                player.closeInventory();
                this.saveMachine(player, type);
            }));
        }
        gui.open(player);
    }

    /**
     * Saves the blocks of the selection as the structure of a machine. The selection holds only the
     * machine itself, not the floor below it: in the game it is placed on top of the clicked block.
     */
    public void saveMachine(Player player, MachineType type) {
        SetupSession session = this.getSession(player);
        Region selection = session != null ? session.getSelection() : null;
        if (session == null || selection == null) {
            player.sendMessage(Messages.error(PREFIX, "Setze zuerst beide Ecken mit dem Auswahl-Werkzeug"));
            return;
        }
        if (selection.sizeX() > MAX_MACHINE_SIZE || selection.sizeY() > MAX_MACHINE_SIZE || selection.sizeZ() > MAX_MACHINE_SIZE) {
            player.sendMessage(Messages.error(PREFIX, "Eine Maschine darf höchstens ", Messages.hl(MAX_MACHINE_SIZE + " Blöcke"), " je Richtung groß sein"));
            return;
        }
        Structure structure = Bukkit.getStructureManager().createStructure();
        Location origin = new Location(session.getWorld(), selection.min().x(), selection.min().y(), selection.min().z());
        structure.fill(origin, new BlockVector(selection.sizeX(), selection.sizeY(), selection.sizeZ()), false);
        byte[] data;
        try {
            data = MachineStructures.serialize(structure);
        } catch (RuntimeException exception) {
            this.plugin.getLogger().log(Level.SEVERE, "Structure of " + type.name() + " could not be serialized", exception);
            player.sendMessage(Messages.error(PREFIX, "Die Maschine konnte nicht gespeichert werden, siehe Konsole"));
            return;
        }
        this.plugin.getMachineStructures().put(type, structure);
        Tasks.async(() -> {
            this.plugin.getMachineStructures().save(type, data);
            return true;
        }, saved -> player.sendMessage(Messages.success(PREFIX, Messages.hl(type.getDisplayName()), " wurde gespeichert ",
                Messages.hl("(" + structure.getPalettes().getFirst().getBlockCount() + " Blöcke)"))));
    }

    // ---------------------------------------------------------------- display

    /**
     * Shows labels at all positions and draws areas and towers with particles, or hides them again.
     */
    public void toggleDisplay(Player player, SetupSession session) {
        if (session.isDisplaying()) {
            session.hideDisplay();
            player.sendMessage(Messages.info(PREFIX, "Die Anzeige wurde ausgeblendet"));
            return;
        }
        World world = session.getWorld();
        ArenaConfig arena = session.getArena();
        if (arena.getSpectator() != null) {
            session.getMarkers().show(arena.getSpectator().toLocation(world), Component.text("Spectator", NamedTextColor.WHITE));
        }
        for (Region region : arena.getMiddle()) {
            session.getMarkers().show(region.center(world), Component.text("Mitte", NamedTextColor.GOLD));
        }
        for (Region region : arena.getRain()) {
            session.getMarkers().show(region.center(world), Component.text("Regenbereich", NamedTextColor.AQUA));
        }
        arena.getTeams().forEach((color, team) -> {
            if (team.getSpawn() != null) {
                session.getMarkers().show(team.getSpawn().toLocation(world), Component.text("Spawn " + color.getDisplayName(), color.getTextColor()));
            }
            if (team.getApprentice() != null) {
                session.getMarkers().show(team.getApprentice().toLocation(world), Component.text(Names.apprentice() + " " + color.getDisplayName(),
                        color.getTextColor()));
            }
            team.getNpcs().forEach((type, position) -> session.getMarkers().show(position.toLocation(world),
                    Component.text(type.getDisplayName() + " " + color.getDisplayName(), color.getTextColor())));
            for (Region region : team.getMachineAreas()) {
                session.getMarkers().show(region.center(world), Component.text("Maschinen " + color.getDisplayName(), color.getTextColor()));
            }
        });
        session.setDisplayTask(Bukkit.getScheduler().runTaskTimer(this.plugin, () -> this.drawParticles(player, session), 0L, 10L));
        player.sendMessage(Messages.info(PREFIX, "Die Anzeige wird eingeblendet, erneuter Rechtsklick blendet sie aus"));
    }

    private void drawParticles(Player player, SetupSession session) {
        if (!player.isOnline() || !player.getWorld().equals(session.getWorld())) {
            return;
        }
        ArenaConfig arena = session.getArena();
        if (arena.getBounds() != null) {
            this.outline(player, arena.getBounds(), Color.WHITE);
        }
        arena.getMiddle().forEach(region -> this.outline(player, region, Color.ORANGE));
        arena.getRain().forEach(region -> this.outline(player, region, Color.AQUA));
        Region selection = session.getSelection();
        if (selection != null) {
            this.outline(player, selection, Color.LIME);
        }
        arena.getTeams().forEach((color, team) -> {
            Particle.DustOptions dust = new Particle.DustOptions(color.getArmorColor(), 1.2f);
            team.getMachineAreas().forEach(region -> this.outline(player, region, color.getArmorColor()));
            // the towers only of the current team, they can have a lot of blocks
            if (color == session.getTeam()) {
                for (BlockPos pos : team.getTower()) {
                    player.spawnParticle(Particle.DUST, pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5, 1, 0, 0, 0, 0, dust);
                }
            }
        });
    }

    // the twelve edges of the region
    private void outline(Player player, Region region, Color color) {
        Particle.DustOptions dust = new Particle.DustOptions(color, 1f);
        double x1 = region.min().x();
        double y1 = region.min().y();
        double z1 = region.min().z();
        double x2 = region.max().x() + 1;
        double y2 = region.max().y() + 1;
        double z2 = region.max().z() + 1;
        Consumer<double[]> line = points -> {
            double length = Math.max(Math.abs(points[3] - points[0]), Math.max(Math.abs(points[4] - points[1]), Math.abs(points[5] - points[2])));
            int steps = (int) Math.max(1, Math.min(MAX_EDGE_POINTS, length));
            for (int i = 0; i <= steps; i++) {
                double t = (double) i / steps;
                player.spawnParticle(Particle.DUST, points[0] + (points[3] - points[0]) * t, points[1] + (points[4] - points[1]) * t,
                        points[2] + (points[5] - points[2]) * t, 1, 0, 0, 0, 0, dust);
            }
        };
        for (double y : new double[]{y1, y2}) {
            line.accept(new double[]{x1, y, z1, x2, y, z1});
            line.accept(new double[]{x1, y, z2, x2, y, z2});
            line.accept(new double[]{x1, y, z1, x1, y, z2});
            line.accept(new double[]{x2, y, z1, x2, y, z2});
        }
        for (double[] corner : new double[][]{{x1, z1}, {x2, z1}, {x1, z2}, {x2, z2}}) {
            line.accept(new double[]{corner[0], y1, corner[1], corner[0], y2, corner[1]});
        }
    }

    // ---------------------------------------------------------------- save and leave

    /**
     * Saves configuration and world. The tower markers become air first: the apprentice builds there.
     * The map is enabled for game servers only if it is complete.
     */
    public void save(Player player) {
        SetupSession session = this.getSession(player);
        if (session == null) {
            player.sendMessage(Messages.error(PREFIX, "Du richtest gerade keine Map ein"));
            return;
        }
        ArenaConfig arena = session.getArena();
        World world = session.getWorld();
        List<String> missing = arena.validate(world, this.config.getGoldMaterial());
        Material marker = this.config.getTowerMarker();
        for (TeamConfig team : arena.getTeams().values()) {
            for (BlockPos pos : team.getTower()) {
                Block block = pos.toBlock(world);
                if (block.getType() == marker) {
                    block.setType(Material.AIR, false);
                }
            }
        }
        SlimeWorld snapshot = this.plugin.getMapWorlds().snapshot(world);

        CrimxAPI.get().async(() -> {
            this.plugin.getMapWorlds().save(snapshot);
            this.plugin.getArenas().save(arena, missing.isEmpty());
            return true;
        }).whenComplete((saved, throwable) -> Tasks.sync(() -> {
            if (throwable != null) {
                this.plugin.getLogger().log(Level.SEVERE, "Map " + arena.getName() + " could not be saved", throwable);
                player.sendMessage(Messages.error(PREFIX, "Die Map konnte nicht gespeichert werden, siehe Konsole"));
                return;
            }
            if (missing.isEmpty()) {
                player.sendMessage(Messages.success(PREFIX, "Die Map wurde gespeichert und ist nun spielbar"));
            } else {
                player.sendMessage(Messages.info(PREFIX, "Die Map wurde gespeichert, ist aber noch nicht spielbar"));
                this.sendList(player, missing);
            }
        }));
    }

    /**
     * Ends the setup without saving. The world stays loaded until nobody uses it.
     */
    public void leave(Player player) {
        SetupSession session = this.sessions.remove(player.getUniqueId());
        if (session == null) {
            player.sendMessage(Messages.error(PREFIX, "Du richtest gerade keine Map ein"));
            return;
        }
        session.hideDisplay();
        player.getInventory().clear();
        player.teleportAsync(Bukkit.getWorlds().getFirst().getSpawnLocation()).thenRun(() -> Tasks.sync(() -> this.unloadIfUnused(session.getWorld())));
        player.sendMessage(Messages.info(PREFIX, "Du hast das Setup verlassen, nicht gespeicherte Änderungen sind verloren"));
    }

    public void handleQuit(Player player) {
        SetupSession session = this.sessions.remove(player.getUniqueId());
        if (session != null) {
            session.hideDisplay();
            Bukkit.getScheduler().runTask(this.plugin, () -> this.unloadIfUnused(session.getWorld()));
        }
    }

    private void unloadIfUnused(World world) {
        boolean used = this.sessions.values().stream().anyMatch(other -> other.getWorld().equals(world));
        if (!used && world.getPlayers().isEmpty()) {
            Bukkit.unloadWorld(world, false);
        }
    }

    public void closeAll() {
        this.sessions.values().forEach(SetupSession::hideDisplay);
        this.sessions.clear();
    }

    // ---------------------------------------------------------------- info

    public void sendTeam(Player player, SetupSession session) {
        player.sendMessage(Messages.info(PREFIX, "Du richtest nun ", this.teamName(session.getTeam()), " ein"));
    }

    public void sendMissing(Player player, SetupSession session) {
        List<String> missing = session.getArena().validate(session.getWorld(), this.config.getGoldMaterial());
        if (missing.isEmpty()) {
            player.sendMessage(Messages.success(PREFIX, "Die Map ist vollständig, speichere sie mit /kt setup save"));
            return;
        }
        this.sendList(player, missing);
    }

    private void sendList(Player player, List<String> missing) {
        player.sendMessage(Messages.info(PREFIX, "Es fehlt noch:"));
        for (String entry : missing) {
            player.sendMessage(Component.text().append(Prefix.BULLET).append(Component.text(entry, NamedTextColor.GRAY)).build());
        }
    }

    private Component teamName(TeamColor color) {
        return Component.text("Team " + color.getDisplayName(), color.getTextColor());
    }

    public static String format(Location location) {
        return location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ();
    }

    private static double distanceSquared(BlockPos a, BlockPos b) {
        double dx = a.x() - b.x();
        double dy = a.y() - b.y();
        double dz = a.z() - b.z();
        return dx * dx + dy * dy + dz * dz;
    }

    private static String format(Region region) {
        return region.sizeX() + "x" + region.sizeY() + "x" + region.sizeZ();
    }

    private static String rootMessage(Throwable throwable) {
        Throwable root = throwable;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        return root.getMessage() != null ? root.getMessage() : root.getClass().getSimpleName();
    }
}
