package de.fel1x.teamcrimx.keksturm.shop;

import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.crimxpaper.world.Position;
import de.fel1x.teamcrimx.keksturm.arena.NpcType;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import de.fel1x.teamcrimx.keksturm.game.TeamColor;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Villager;
import org.bukkit.entity.Witch;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The NPCs of the bases: trader, witch, banker and builder of every team with players. They are
 * entities without AI, marked in their data with type and team.
 */
public final class NpcManager {

    private final NamespacedKey typeKey;
    private final NamespacedKey teamKey;
    private final List<Entity> entities = new ArrayList<>();

    public NpcManager(KtMatch match) {
        this.typeKey = new NamespacedKey(match.getPlugin(), "kt_npc");
        this.teamKey = new NamespacedKey(match.getPlugin(), "kt_npc_team");
    }

    public void spawn(KtGame game) {
        for (KtTeam team : game.getTeams()) {
            if (team.isEmpty()) {
                continue;
            }
            for (Map.Entry<NpcType, Position> entry : team.getConfig().getNpcs().entrySet()) {
                NpcType type = entry.getKey();
                Class<? extends LivingEntity> entityClass = type == NpcType.WITCH ? Witch.class : Villager.class;
                LivingEntity entity = game.getWorld().spawn(game.toLocation(entry.getValue()), entityClass, npc -> {
                    npc.setAI(false);
                    npc.setInvulnerable(true);
                    npc.setSilent(true);
                    npc.setCollidable(false);
                    npc.setPersistent(false);
                    if (npc instanceof org.bukkit.entity.Mob mob) {
                        mob.setPersistenceRequired(true);
                    }
                    npc.customName(Component.text(type.getDisplayName(), type.getColor()));
                    npc.setCustomNameVisible(true);
                    if (npc instanceof Villager villager) {
                        villager.setProfession(switch (type) {
                            case BANKER -> Villager.Profession.LIBRARIAN;
                            case BUILDER -> Villager.Profession.MASON;
                            default -> Villager.Profession.TOOLSMITH;
                        });
                    }
                    this.mark(npc, team, type);
                });
                this.entities.add(entity);
            }
        }
    }

    /**
     * Marks an entity as NPC of a team.
     *
     * @param type {@code null} for entities without menu (the apprentice)
     */
    public void mark(Entity entity, KtTeam team, @Nullable NpcType type) {
        PersistentDataContainer container = entity.getPersistentDataContainer();
        container.set(this.teamKey, PersistentDataType.STRING, team.getColor().name());
        if (type != null) {
            container.set(this.typeKey, PersistentDataType.STRING, type.name());
        }
    }

    public boolean isNpc(Entity entity) {
        return entity.getPersistentDataContainer().has(this.teamKey);
    }

    public @Nullable NpcType getType(Entity entity) {
        String value = entity.getPersistentDataContainer().get(this.typeKey, PersistentDataType.STRING);
        if (value == null) {
            return null;
        }
        try {
            return NpcType.valueOf(value);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    public @Nullable TeamColor getTeam(Entity entity) {
        return TeamColor.byName(entity.getPersistentDataContainer().get(this.teamKey, PersistentDataType.STRING));
    }

    public void remove() {
        this.entities.forEach(Entity::remove);
        this.entities.clear();
    }
}
