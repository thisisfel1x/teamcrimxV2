package de.fel1x.teamcrimx.crimxapi.party;

import java.util.List;
import java.util.UUID;

/**
 * Snapshot of a party.
 *
 * @param members all members including the leader, in join order
 */
public record Party(UUID id, UUID leader, List<UUID> members) {

    public Party {
        members = List.copyOf(members);
    }

    public boolean isLeader(UUID uniqueId) {
        return this.leader.equals(uniqueId);
    }

    public boolean isMember(UUID uniqueId) {
        return this.members.contains(uniqueId);
    }

    public int size() {
        return this.members.size();
    }
}
