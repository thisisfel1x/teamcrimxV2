package de.fel1x.teamcrimx.keksturm.arena;

import com.mongodb.client.model.ReplaceOptions;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.database.MongoDB;
import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import de.fel1x.teamcrimx.keksturm.machine.MachineType;
import org.bson.Document;
import org.bson.types.Binary;
import org.bukkit.Bukkit;
import org.bukkit.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.EnumMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The look of the machines: vanilla structures (NBT) in the {@code keksturm_machines} collection, one
 * document per machine type. They are saved on the setup server and loaded by every game server.
 */
public final class MachineStructures {

    private final MongoDB mongoDB = CrimxAPI.get().getMongoDB();
    private final Map<MachineType, Structure> structures = new EnumMap<>(MachineType.class);

    /**
     * Reads the saved structures. Blocks.
     */
    public Map<MachineType, byte[]> read() {
        Map<MachineType, byte[]> data = new EnumMap<>(MachineType.class);
        for (Document document : this.mongoDB.collection(MongoDBCollection.KEKSTURM_MACHINES).find()) {
            MachineType type = MachineType.byName(document.getString("_id"));
            if (type != null && document.get("data") instanceof Binary binary) {
                data.put(type, binary.getData());
            }
        }
        return data;
    }

    /**
     * Turns the read data into structures. Main thread.
     */
    public void apply(Map<MachineType, byte[]> data, Logger logger) {
        data.forEach((type, bytes) -> {
            try {
                this.structures.put(type, Bukkit.getStructureManager().loadStructure(new ByteArrayInputStream(bytes)));
            } catch (IOException exception) {
                logger.log(Level.WARNING, "Structure of machine " + type.name() + " could not be read", exception);
            }
        });
        logger.info(this.structures.size() + " of " + MachineType.values().length + " machine structures loaded");
    }

    /** @return the structure of the machine, {@code null} if none was saved */
    public @Nullable Structure get(MachineType type) {
        return this.structures.get(type);
    }

    /**
     * Saves the structure of a machine. Blocks.
     */
    public void save(MachineType type, byte[] data) {
        this.mongoDB.collection(MongoDBCollection.KEKSTURM_MACHINES).replaceOne(MongoDB.byId(type.name()),
                new Document("_id", type.name()).append("data", new Binary(data)), new ReplaceOptions().upsert(true));
    }

    /** Main thread */
    public void put(MachineType type, Structure structure) {
        this.structures.put(type, structure);
    }

    public static byte[] serialize(Structure structure) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try {
            Bukkit.getStructureManager().saveStructure(output, structure);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return output.toByteArray();
    }
}
