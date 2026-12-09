package de.fel1x.teamcrimx.crimxpaper.npc;

import com.destroystokyo.paper.profile.ProfileProperty;
import de.fel1x.teamcrimx.crimxpaper.event.NpcInteractEvent;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Spawns and tracks all {@link Npc}s of this server: turns their heads towards players, lets them
 * imitate sneaking and swinging, spins their icons, keeps their chunks loaded and turns clicks into
 * {@link NpcInteractEvent}s. One instance per server, owned by the CrimxAPI plugin.
 */
public final class NpcManager implements Listener {

    /** default distance in blocks in which players are followed and imitated */
    public static final double DEFAULT_LOOK_RANGE = 8;
    private static final int LOOK_INTERVAL_TICKS = 2;
    private static final int SPIN_INTERVAL_TICKS = 20;

    private final Plugin plugin;
    private final Map<UUID, Npc> byEntity = new HashMap<>();
    // stored on spawn: the world of an NPC may already be gone when it is unregistered
    private final Map<UUID, ChunkRef> chunkOf = new HashMap<>();
    private final Map<ChunkRef, Integer> chunkUsers = new HashMap<>();
    private long ticks;

    public NpcManager(Plugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    /** Starts a new NPC at a position; the rotation of the location is the resting rotation */
    public Builder builder(Location location) {
        return new Builder(location);
    }

    /** @return the NPC of a mannequin, if it is one */
    public @Nullable Npc get(Entity entity) {
        return this.byEntity.get(entity.getUniqueId());
    }

    public Collection<Npc> all() {
        return List.copyOf(this.byEntity.values());
    }

    /** Removes every NPC, e.g. when the plugin shuts down */
    public void removeAll() {
        this.all().forEach(Npc::remove);
    }

    Plugin plugin() {
        return this.plugin;
    }

    // ---------------------------------------------------------------- registry

    private void register(Npc npc) {
        this.byEntity.put(npc.uniqueId(), npc);
        // non persistent entities vanish with their chunk - keep it loaded while an NPC stands there
        ChunkRef chunk = ChunkRef.of(npc.home());
        this.chunkOf.put(npc.uniqueId(), chunk);
        if (this.chunkUsers.merge(chunk, 1, Integer::sum) == 1) {
            npc.home().getChunk().addPluginChunkTicket(this.plugin);
        }
    }

    void unregister(Npc npc) {
        ChunkRef chunk = this.chunkOf.remove(npc.uniqueId());
        if (this.byEntity.remove(npc.uniqueId()) == null || chunk == null) {
            return;
        }
        Integer users = this.chunkUsers.computeIfPresent(chunk, (key, count) -> count > 1 ? count - 1 : null);
        if (users == null) {
            World world = Bukkit.getWorld(chunk.world());
            if (world != null) {
                world.removePluginChunkTicket(chunk.x(), chunk.z(), this.plugin);
            }
        }
    }

    // ---------------------------------------------------------------- ticking

    private void tick() {
        this.ticks++;
        boolean look = this.ticks % LOOK_INTERVAL_TICKS == 0;
        boolean spin = this.ticks % SPIN_INTERVAL_TICKS == 0;
        if (!look && !spin) {
            return;
        }
        for (Npc npc : this.all()) {
            if (!npc.isValid()) {
                // killed by a command or its world is gone
                npc.remove();
                continue;
            }
            if (look && npc.lookAtPlayer()) {
                Player nearest = this.nearestViewer(npc);
                if (nearest != null) {
                    npc.lookAt(nearest);
                } else if (npc.lookingAt() != null) {
                    npc.resetRotation();
                }
            }
            if (spin) {
                npc.spinIcon(SPIN_INTERVAL_TICKS);
            }
        }
    }

    private @Nullable Player nearestViewer(Npc npc) {
        Location location = npc.entity().getLocation();
        Player nearest = null;
        double best = npc.lookRange() * npc.lookRange();
        for (Player player : location.getWorld().getPlayers()) {
            double distance = player.getLocation().distanceSquared(location);
            if (distance <= best && player.canSee(npc.entity())) {
                best = distance;
                nearest = player;
            }
        }
        return nearest;
    }

    private List<Npc> npcsNear(Player player, boolean sneak) {
        List<Npc> result = new ArrayList<>();
        for (Npc npc : this.all()) {
            if (!(sneak ? npc.imitateSneak() : npc.imitateSwing()) || !npc.isValid()
                    || !npc.entity().getWorld().equals(player.getWorld())) {
                continue;
            }
            double range = npc.lookRange();
            if (npc.entity().getLocation().distanceSquared(player.getLocation()) <= range * range && player.canSee(npc.entity())) {
                result.add(npc);
            }
        }
        return result;
    }

    // ---------------------------------------------------------------- events

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent event) {
        Npc npc = this.get(event.getRightClicked());
        if (npc == null) {
            return;
        }
        event.setCancelled(true);
        // the client sends one interaction per hand
        if (event.getHand() == EquipmentSlot.HAND) {
            Bukkit.getPluginManager().callEvent(new NpcInteractEvent(event.getPlayer(), npc, NpcInteractEvent.Click.RIGHT));
        }
    }

    // fired before the attack, also for invulnerable targets
    @EventHandler(priority = EventPriority.LOW)
    public void onAttack(PrePlayerAttackEntityEvent event) {
        Npc npc = this.get(event.getAttacked());
        if (npc == null) {
            return;
        }
        event.setCancelled(true);
        Bukkit.getPluginManager().callEvent(new NpcInteractEvent(event.getPlayer(), npc, NpcInteractEvent.Click.LEFT));
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onDamage(EntityDamageEvent event) {
        if (this.get(event.getEntity()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSneak(PlayerToggleSneakEvent event) {
        for (Npc npc : this.npcsNear(event.getPlayer(), true)) {
            npc.setSneaking(event.isSneaking());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwing(PlayerAnimationEvent event) {
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING) {
            return;
        }
        for (Npc npc : this.npcsNear(event.getPlayer(), false)) {
            npc.swingMainHand();
        }
    }

    @EventHandler
    public void onWorldUnload(WorldUnloadEvent event) {
        UUID world = event.getWorld().getUID();
        for (Npc npc : this.all()) {
            ChunkRef chunk = this.chunkOf.get(npc.uniqueId());
            if (chunk != null && chunk.world().equals(world)) {
                npc.remove();
            }
        }
    }

    // ---------------------------------------------------------------- builder

    /** Configures and spawns one NPC */
    public final class Builder {

        private final Location location;
        private @Nullable String texture;
        private @Nullable String signature;
        private boolean lookAtPlayer = true;
        private boolean imitateSneak;
        private boolean imitateSwing;
        private double lookRange = DEFAULT_LOOK_RANGE;
        private boolean visibleByDefault = true;
        private List<Component> header = List.of();
        private @Nullable ItemStack icon;
        private float iconScale = 0.6f;

        private Builder(Location location) {
            this.location = location.clone();
        }

        /** Skin as base64 texture value with its signature; without one the NPC gets a default skin */
        public Builder skin(String texture, String signature) {
            this.texture = texture;
            this.signature = signature;
            return this;
        }

        /** Whether the NPC follows the nearest player with its head (default: yes) */
        public Builder lookAtPlayer(boolean lookAtPlayer) {
            this.lookAtPlayer = lookAtPlayer;
            return this;
        }

        public Builder imitateSneak(boolean imitateSneak) {
            this.imitateSneak = imitateSneak;
            return this;
        }

        public Builder imitateSwing(boolean imitateSwing) {
            this.imitateSwing = imitateSwing;
            return this;
        }

        public Builder lookRange(double lookRange) {
            this.lookRange = lookRange;
            return this;
        }

        /** Invisible NPCs are shown to single players with {@link Npc#showTo(Player)} (default: visible) */
        public Builder visibleByDefault(boolean visibleByDefault) {
            this.visibleByDefault = visibleByDefault;
            return this;
        }

        /** Floating text above the NPC, the first line is the topmost one */
        public Builder header(Component... lines) {
            this.header = List.of(lines);
            return this;
        }

        /** Spinning item above the header */
        public Builder icon(ItemStack icon, float scale) {
            this.icon = icon;
            this.iconScale = scale;
            return this;
        }

        public Npc spawn() {
            Mannequin mannequin = this.location.getWorld().spawn(this.location, Mannequin.class, entity -> {
                if (this.texture != null && this.signature != null && !this.texture.isEmpty()) {
                    entity.setProfile(ResolvableProfile.resolvableProfile()
                            .uuid(UUID.randomUUID())
                            .addProperty(new ProfileProperty("textures", this.texture, this.signature))
                            .build());
                }
                entity.setDescription(null);
                entity.setCustomNameVisible(false);
                entity.setImmovable(true);
                entity.setInvulnerable(true);
                entity.setSilent(true);
                entity.setGravity(false);
                entity.setCollidable(false);
                entity.setPersistent(false);
                entity.setBodyYaw(this.location.getYaw());
                entity.setVisibleByDefault(this.visibleByDefault);
            });
            Npc npc = new Npc(NpcManager.this, mannequin, this.location, this.visibleByDefault);
            npc.lookAtPlayer(this.lookAtPlayer);
            npc.imitateSneak(this.imitateSneak);
            npc.imitateSwing(this.imitateSwing);
            npc.lookRange(this.lookRange);
            NpcManager.this.register(npc);
            if (!this.header.isEmpty()) {
                npc.header(this.header);
            }
            if (this.icon != null) {
                npc.icon(this.icon, this.iconScale);
            }
            return npc;
        }
    }

    private record ChunkRef(UUID world, int x, int z) {

        static ChunkRef of(Location location) {
            return new ChunkRef(location.getWorld().getUID(), location.getBlockX() >> 4, location.getBlockZ() >> 4);
        }
    }
}
