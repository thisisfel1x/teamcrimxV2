package de.fel1x.teamcrimx.crimxutils.world;

import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * How a world is generated. Stored with the world, so it is loaded with the same generator again.
 */
public enum WorldPreset {

    NORMAL("normal", World.Environment.NORMAL, WorldType.NORMAL, false),
    FLAT("flat", World.Environment.NORMAL, WorldType.FLAT, false),
    VOID("void", World.Environment.NORMAL, WorldType.NORMAL, true),
    AMPLIFIED("amplified", World.Environment.NORMAL, WorldType.AMPLIFIED, false),
    LARGE_BIOMES("largebiomes", World.Environment.NORMAL, WorldType.LARGE_BIOMES, false),
    NETHER("nether", World.Environment.NETHER, WorldType.NORMAL, false),
    END("end", World.Environment.THE_END, WorldType.NORMAL, false);

    private final String id;
    private final World.Environment environment;
    private final WorldType type;
    private final boolean empty;

    WorldPreset(String id, World.Environment environment, WorldType type, boolean empty) {
        this.id = id;
        this.environment = environment;
        this.type = type;
        this.empty = empty;
    }

    public String id() {
        return this.id;
    }

    public boolean isVoid() {
        return this.empty;
    }

    public WorldCreator apply(WorldCreator creator) {
        creator.environment(this.environment).type(this.type);
        if (this.empty) {
            creator.generator(new VoidGenerator()).generateStructures(false);
        }
        return creator;
    }

    public static @Nullable WorldPreset byId(String id) {
        String lower = id.toLowerCase(Locale.ROOT);
        for (WorldPreset preset : values()) {
            if (preset.id.equals(lower) || preset.name().equalsIgnoreCase(lower)) {
                return preset;
            }
        }
        return null;
    }
}
