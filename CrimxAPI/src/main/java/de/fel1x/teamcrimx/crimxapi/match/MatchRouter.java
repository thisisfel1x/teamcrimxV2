package de.fel1x.teamcrimx.crimxapi.match;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.network.NetworkBridge;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The one way to send players into a match. Writes the assignment first, then connects; players who
 * already are on the target server get a server message instead, the server then picks up the
 * assignment itself. Blocks.
 */
public final class MatchRouter {

    /** server message: a player on this server has a new assignment, payload {@code player} */
    public static final String CHANNEL_ASSIGN = "crimx:match-assign";

    private final CrimxAPI api;

    public MatchRouter(CrimxAPI api) {
        this.api = api;
    }

    /** Sends a player into an existing match (or onto a server without matches) */
    public void send(UUID uniqueId, MatchInfo match, MatchRole role) {
        this.send(List.of(uniqueId), match, role);
    }

    public void send(Collection<UUID> players, MatchInfo match, MatchRole role) {
        if (match.isServer()) {
            // a server without matches has nobody to read an assignment
            players.forEach(uniqueId -> this.api.network().connect(uniqueId, match.server()));
            return;
        }
        this.sendTo(players, match.server(), match.id(), role, match.variant(), match.properties());
    }

    /**
     * Sends players into a match that may not exist yet; the server creates it from the variant and
     * the properties when the first of them arrives.
     */
    public void sendTo(Collection<UUID> players, String server, String matchId, MatchRole role, String variant,
                       Map<String, Object> properties) {
        NetworkBridge network = this.api.network();
        for (UUID uniqueId : players) {
            this.api.assignments().assign(uniqueId, server, matchId, role, variant, properties);
            if (server.equalsIgnoreCase(network.getServerName(uniqueId))) {
                network.sendServerMessage(server, CHANNEL_ASSIGN, Map.of("player", uniqueId.toString()));
            } else {
                network.connect(uniqueId, server);
            }
        }
    }
}
