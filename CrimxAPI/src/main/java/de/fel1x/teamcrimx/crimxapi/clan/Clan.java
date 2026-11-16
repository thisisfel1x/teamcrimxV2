package de.fel1x.teamcrimx.crimxapi.clan;

import java.util.List;
import java.util.UUID;

/**
 * Snapshot of a clan.
 *
 * @param members all members including the owner
 */
public record Clan(UUID id, String name, String tag, UUID owner, List<UUID> members) {

    public Clan {
        members = List.copyOf(members);
    }

    public boolean isOwner(UUID uniqueId) {
        return this.owner.equals(uniqueId);
    }

    public boolean isMember(UUID uniqueId) {
        return this.members.contains(uniqueId);
    }
}
