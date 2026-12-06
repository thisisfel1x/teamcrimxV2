package de.fel1x.teamcrimx.mlgwars.kit.rework;

import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;
import de.fel1x.teamcrimx.mlgwars.kit.rework.kits.*;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiFunction;

/**
 * All kits. The enum name is stored in the database.
 */
public enum KitRegistry {

    STARTER(StarterKit::new),
    GRAPPLER(GrapplerKit::new),
    JETPACK(JetPackKit::new),
    EXPLODER(ExploderKit::new),
    ASTRONAUT(AstronautKit::new),
    BOT_PVP(BotPvPKit::new),
    TRAPPER(TrapperKit::new),
    CHICKEN_BRIDGE(ChickenBridge::new),
    PULLER(PullerKit::new),
    FARMER(FarmerKit::new),
    THROWER(ThrowerKit::new),
    BOAT_GLIDER(BoatGliderKit::new),
    KANGAROO(KangarooKit::new),
    THOR(ThorKit::new),
    GHOST(GhostKit::new),
    TORNADO(TornadoKit::new),
    STINKER(StinkerKit::new),
    TANK(TankKit::new),
    DUMP(DumpKit::new),
    CSGO(CounterStrikeKit::new);

    private final BiFunction<Player, MlgWarsMatch, ? extends Kit> factory;

    KitRegistry(BiFunction<Player, MlgWarsMatch, ? extends Kit> factory) {
        this.factory = factory;
    }

    public static @Nullable KitRegistry byName(@Nullable String name) {
        if (name == null) {
            return null;
        }
        try {
            return valueOf(name);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public Kit create(Player player, MlgWarsMatch match) {
        return this.factory.apply(player, match);
    }
}
