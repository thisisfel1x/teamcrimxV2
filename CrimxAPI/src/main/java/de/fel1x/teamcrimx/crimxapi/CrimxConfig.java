package de.fel1x.teamcrimx.crimxapi;

import java.util.Objects;

/**
 * Connection settings of the network database.
 *
 * @param mongoUri     MongoDB connection string, e.g. {@code mongodb://user:pass@host:27017}
 * @param databaseName name of the database which holds all network collections
 */
public record CrimxConfig(String mongoUri, String databaseName) {

    public static final String DEFAULT_URI = "mongodb://localhost:27017";
    public static final String DEFAULT_DATABASE = "network";

    public CrimxConfig {
        Objects.requireNonNull(mongoUri, "mongoUri");
        Objects.requireNonNull(databaseName, "databaseName");
    }

    public static CrimxConfig defaults() {
        return new CrimxConfig(DEFAULT_URI, DEFAULT_DATABASE);
    }
}
