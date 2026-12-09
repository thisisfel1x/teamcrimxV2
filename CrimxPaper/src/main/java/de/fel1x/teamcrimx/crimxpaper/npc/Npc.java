package de.fel1x.teamcrimx.crimxpaper.npc;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.Nullable;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * A player-like NPC: a server side {@link Mannequin} with an optional {@link TextDisplay} header
 * and an optional floating {@link ItemDisplay} icon above it. Real entities instead of packets,
 * so every player sees the same state and clicks arrive as normal Bukkit events
 * ({@link de.fel1x.teamcrimx.crimxpaper.event.NpcInteractEvent}).
 * <p>
 * Created through {@link NpcManager#builder(Location)}; use only on the main thread.
 */
public final class Npc {

    /** height of the header's bottom edge above the feet - just over the head */
    private static final double HEADER_OFFSET = 2.0;
    /** height of one text line of a text display */
    private static final double LINE_HEIGHT = 0.27;
    /** space between the header and the icon */
    private static final double ICON_GAP = 0.5;
    /** degrees the icon turns per spin step; below 180 so the interpolation turns the right way */
    private static final float ICON_STEP = 90;

    private final NpcManager manager;
    private final Mannequin entity;
    private final Location home;
    private final boolean visibleByDefault;
    private final Set<UUID> shownTo = new HashSet<>();
    private final Set<UUID> hiddenFrom = new HashSet<>();

    private boolean lookAtPlayer;
    private boolean imitateSneak;
    private boolean imitateSwing;
    private double lookRange;
    private @Nullable UUID lookingAt;

    private @Nullable TextDisplay header;
    private int headerLines;
    private @Nullable ItemDisplay icon;
    private float iconScale;
    private float iconAngle;

    Npc(NpcManager manager, Mannequin entity, Location home, boolean visibleByDefault) {
        this.manager = manager;
        this.entity = entity;
        this.home = home.clone();
        this.visibleByDefault = visibleByDefault;
    }

    /** @return the mannequin, e.g. to compare it with the entity of an event */
    public Mannequin entity() {
        return this.entity;
    }

    public UUID uniqueId() {
        return this.entity.getUniqueId();
    }

    /** @return the position the NPC was spawned at, with its original rotation */
    public Location home() {
        return this.home.clone();
    }

    public boolean isValid() {
        return this.entity.isValid();
    }

    /** @return the armor and hand items of the NPC */
    public EntityEquipment equipment() {
        return this.entity.getEquipment();
    }

    // ---------------------------------------------------------------- behaviour

    public boolean lookAtPlayer() {
        return this.lookAtPlayer;
    }

    /** Whether the NPC follows the nearest player with its head */
    public void lookAtPlayer(boolean lookAtPlayer) {
        this.lookAtPlayer = lookAtPlayer;
        if (!lookAtPlayer) {
            this.resetRotation();
        }
    }

    public boolean imitateSneak() {
        return this.imitateSneak;
    }

    /** Whether the NPC sneaks when a player near it sneaks */
    public void imitateSneak(boolean imitateSneak) {
        this.imitateSneak = imitateSneak;
    }

    public boolean imitateSwing() {
        return this.imitateSwing;
    }

    /** Whether the NPC swings its arm when a player near it swings */
    public void imitateSwing(boolean imitateSwing) {
        this.imitateSwing = imitateSwing;
    }

    public double lookRange() {
        return this.lookRange;
    }

    /** Distance in blocks in which players are followed and imitated */
    public void lookRange(double lookRange) {
        this.lookRange = lookRange;
    }

    /** Turns head and body towards a position (e.g. a player's eye location) */
    public void lookAt(Location target) {
        Location eye = this.entity.getEyeLocation();
        double dx = target.getX() - eye.getX();
        double dy = target.getY() - eye.getY();
        double dz = target.getZ() - eye.getZ();
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        this.rotate(yaw, pitch);
    }

    /** Turns back to the rotation the NPC was spawned with */
    public void resetRotation() {
        this.lookingAt = null;
        this.rotate(this.home.getYaw(), this.home.getPitch());
    }

    public void setSneaking(boolean sneaking) {
        Pose pose = sneaking ? Pose.SNEAKING : Pose.STANDING;
        if (this.entity.getPose() != pose && Mannequin.validPoses().contains(pose)) {
            this.entity.setPose(pose, true);
        }
    }

    public boolean isSneaking() {
        return this.entity.getPose() == Pose.SNEAKING;
    }

    public void swingMainHand() {
        this.entity.swingMainHand();
    }

    // ---------------------------------------------------------------- header and icon

    /**
     * Sets the floating text above the NPC; the first line is the topmost one. No lines remove it.
     */
    public void header(Component... lines) {
        this.header(List.of(lines));
    }

    /** @see #header(Component...) */
    public void header(List<Component> lines) {
        if (lines.isEmpty()) {
            if (this.header != null) {
                this.header.remove();
                this.header = null;
            }
            this.headerLines = 0;
            this.placeIcon();
            return;
        }
        Component text = Component.join(JoinConfiguration.newlines(), lines);
        if (this.header == null || !this.header.isValid()) {
            // a text display grows upwards from its position, so the bottom line stays above the head
            this.header = this.home.getWorld().spawn(this.home.clone().add(0, HEADER_OFFSET, 0), TextDisplay.class, display -> {
                display.setBillboard(Display.Billboard.CENTER);
                display.setPersistent(false);
                display.setSeeThrough(false);
                this.prepare(display);
            });
        }
        this.header.text(text);
        this.headerLines = lines.size();
        this.placeIcon();
    }

    /**
     * Sets an item that floats and spins above the header, e.g. the icon of a game. {@code null} removes it.
     *
     * @param scale size of the item, 1 is a full block
     */
    public void icon(@Nullable ItemStack item, float scale) {
        if (item == null || item.isEmpty()) {
            if (this.icon != null) {
                this.icon.remove();
                this.icon = null;
            }
            return;
        }
        this.iconScale = scale;
        if (this.icon == null || !this.icon.isValid()) {
            this.icon = this.home.getWorld().spawn(this.iconLocation(), ItemDisplay.class, display -> {
                display.setBillboard(Display.Billboard.FIXED);
                display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                display.setPersistent(false);
                display.setTransformation(this.iconTransformation());
                this.prepare(display);
            });
        }
        this.icon.setItemStack(item);
    }

    // ---------------------------------------------------------------- visibility

    /** Hides the NPC with header and icon from a player */
    public void hideFrom(Player player) {
        this.hiddenFrom.add(player.getUniqueId());
        this.shownTo.remove(player.getUniqueId());
        this.entities().forEach(entity -> player.hideEntity(this.manager.plugin(), entity));
    }

    /** Shows the NPC to a player again, or to one player if it was spawned invisible by default */
    public void showTo(Player player) {
        this.hiddenFrom.remove(player.getUniqueId());
        this.shownTo.add(player.getUniqueId());
        this.entities().forEach(entity -> player.showEntity(this.manager.plugin(), entity));
    }

    /** Removes the NPC with header and icon */
    public void remove() {
        this.entities().forEach(Entity::remove);
        this.header = null;
        this.icon = null;
        this.manager.unregister(this);
    }

    // ---------------------------------------------------------------- package

    /** @return the player the NPC looks at right now, if any */
    @Nullable UUID lookingAt() {
        return this.lookingAt;
    }

    void lookAt(Player player) {
        this.lookingAt = player.getUniqueId();
        this.lookAt(player.getEyeLocation());
    }

    void spinIcon(int durationTicks) {
        if (this.icon == null || !this.icon.isValid()) {
            return;
        }
        this.iconAngle = (this.iconAngle + ICON_STEP) % 360;
        this.icon.setInterpolationDelay(0);
        this.icon.setInterpolationDuration(durationTicks);
        this.icon.setTransformation(this.iconTransformation());
    }

    /** @return the mannequin and its displays */
    List<Entity> entities() {
        return Stream.of(this.entity, this.header, this.icon).filter(entity -> entity != null).map(Entity.class::cast).toList();
    }

    // ---------------------------------------------------------------- helper

    // a display spawned later has to follow the visibility of the mannequin
    private void prepare(Display display) {
        display.setVisibleByDefault(this.visibleByDefault);
        for (UUID uniqueId : this.visibleByDefault ? this.hiddenFrom : this.shownTo) {
            Player player = this.entity.getServer().getPlayer(uniqueId);
            if (player == null) {
                continue;
            }
            if (this.visibleByDefault) {
                player.hideEntity(this.manager.plugin(), display);
            } else {
                player.showEntity(this.manager.plugin(), display);
            }
        }
    }

    private void rotate(float yaw, float pitch) {
        if (Math.abs(this.entity.getYaw() - yaw) < 0.5f && Math.abs(this.entity.getPitch() - pitch) < 0.5f) {
            return;
        }
        this.entity.setRotation(yaw, pitch);
        this.entity.setBodyYaw(yaw);
    }

    private Location iconLocation() {
        double headerHeight = this.headerLines * LINE_HEIGHT;
        return this.home.clone().add(0, HEADER_OFFSET + headerHeight + ICON_GAP, 0);
    }

    private void placeIcon() {
        if (this.icon != null && this.icon.isValid()) {
            this.icon.teleport(this.iconLocation());
        }
    }

    private Transformation iconTransformation() {
        Quaternionf rotation = new Quaternionf(new AxisAngle4f((float) Math.toRadians(this.iconAngle), 0, 1, 0));
        return new Transformation(new Vector3f(), rotation, new Vector3f(this.iconScale), new Quaternionf());
    }
}
