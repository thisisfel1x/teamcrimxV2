package de.fel1x.teamcrimx.crimxapi.party;

import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.database.MongoDB;
import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import de.fel1x.teamcrimx.crimxapi.match.MatchInfo;
import de.fel1x.teamcrimx.crimxapi.match.MatchRole;
import de.fel1x.teamcrimx.crimxapi.friends.FriendSetting;
import de.fel1x.teamcrimx.crimxapi.network.NetworkBridge;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bson.Document;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Network wide parties ({@code parties} collection).
 * <pre>{@code
 * { _id, leader: uuid, members: [uuid, ...], invites: { uuid: expiresAtMillis } }
 * }</pre>
 * Parties are stored in the database because every server of the network runs in its own JVM.
 * Membership changes are single conditional updates, so an invite can only be accepted once and
 * a party can never exceed {@link #MAX_SIZE}. All methods block.
 */
public final class PartyService {

    public static final int MAX_SIZE = 8;
    public static final long INVITE_LIFETIME_MILLIS = 3 * 60 * 1000L;

    private static final String LEADER = "leader";
    private static final String MEMBERS = "members";
    private static final String INVITES = "invites";

    private final CrimxAPI api;
    private final MongoDB mongoDB;
    private final NetworkBridge network;

    public PartyService(CrimxAPI api) {
        this.api = api;
        this.mongoDB = api.getMongoDB();
        this.network = api.network();
    }

    // ---------------------------------------------------------------- queries

    /**
     * @return the party of the player or {@code null}
     */
    public @Nullable Party getParty(UUID uniqueId) {
        Document document = this.mongoDB.collection(MongoDBCollection.PARTIES)
                .find(Filters.eq(MEMBERS, uniqueId.toString())).first();
        if (document == null) {
            return null;
        }

        Party party = toParty(document);
        if (party.size() <= 1 && !hasOpenInvites(document)) {
            // a party nobody joined - all invites expired
            this.delete(party.id());
            return null;
        }
        return party;
    }

    /**
     * @return members of the player's party without the player, empty if there is no party
     */
    public List<UUID> getOtherMembers(UUID uniqueId) {
        Party party = this.getParty(uniqueId);
        if (party == null) {
            return List.of();
        }
        List<UUID> others = new ArrayList<>(party.members());
        others.remove(uniqueId);
        return others;
    }

    // ---------------------------------------------------------------- invites

    /**
     * Invites a player. Creates the party if the inviter is not in one yet.
     */
    public PartyResult invite(UUID inviter, UUID target) {
        if (inviter.equals(target)) {
            return PartyResult.SELF;
        }
        if (!this.network.isOnline(target)) {
            return PartyResult.TARGET_OFFLINE;
        }
        if (!this.api.friends().getSetting(target, FriendSetting.CAN_INVITE_TO_PARTY)) {
            return PartyResult.NOT_ALLOWED;
        }
        if (this.getParty(target) != null) {
            return PartyResult.TARGET_IN_PARTY;
        }

        Party party = this.getParty(inviter);
        if (party == null) {
            party = new Party(UUID.randomUUID(), inviter, List.of(inviter));
            this.mongoDB.insert(new Document("_id", party.id().toString())
                    .append(LEADER, inviter.toString())
                    .append(MEMBERS, List.of(inviter.toString()))
                    .append(INVITES, new Document()), MongoDBCollection.PARTIES);
        } else if (!party.isLeader(inviter)) {
            return PartyResult.NOT_LEADER;
        } else if (party.size() >= MAX_SIZE) {
            return PartyResult.PARTY_FULL;
        }

        long now = System.currentTimeMillis();
        String inviteKey = INVITES + "." + target;
        boolean invited = this.mongoDB.collection(MongoDBCollection.PARTIES).updateOne(
                Filters.and(MongoDB.byId(party.id()), Filters.not(Filters.gt(inviteKey, now))),
                Updates.set(inviteKey, now + INVITE_LIFETIME_MILLIS)).getModifiedCount() > 0;
        if (!invited) {
            return PartyResult.ALREADY_INVITED;
        }

        String inviterName = this.nameOf(inviter);
        this.network.sendMessage(target, Messages.info(Prefix.PARTY, this.network.getDisplayName(inviter),
                " hat dich in eine Party eingeladen"));
        this.network.sendMessage(target, Component.text().append(Prefix.PARTY)
                .append(button("ANNEHMEN", NamedTextColor.GREEN, "/party accept " + inviterName))
                .append(Prefix.SEPARATOR)
                .append(button("ABLEHNEN", NamedTextColor.RED, "/party deny " + inviterName))
                .build());
        this.broadcast(party, Messages.info(Prefix.PARTY, this.network.getDisplayName(target),
                " wurde in die Party eingeladen"));
        return PartyResult.SUCCESS;
    }

    /**
     * Accepts the invite into the party led by {@code leader}.
     */
    public PartyResult accept(UUID uniqueId, UUID leader) {
        if (this.getParty(uniqueId) != null) {
            return PartyResult.ALREADY_IN_PARTY;
        }

        String inviteKey = INVITES + "." + uniqueId;
        Document joined = this.mongoDB.findAndUpdate(Filters.and(
                        Filters.eq(LEADER, leader.toString()),
                        Filters.gt(inviteKey, System.currentTimeMillis()),
                        // the array has no element at index MAX_SIZE - 1 => there is a free slot
                        Filters.exists(MEMBERS + "." + (MAX_SIZE - 1), false)),
                MongoDBCollection.PARTIES,
                Updates.combine(Updates.unset(inviteKey), Updates.addToSet(MEMBERS, uniqueId.toString())));

        if (joined == null) {
            Party party = this.getParty(leader);
            return party != null && party.isLeader(leader) && party.size() >= MAX_SIZE
                    ? PartyResult.PARTY_FULL : PartyResult.NO_INVITE;
        }

        this.broadcast(toParty(joined), Messages.info(Prefix.PARTY, this.network.getDisplayName(uniqueId),
                " ist der Party beigetreten"));
        return PartyResult.SUCCESS;
    }

    public PartyResult deny(UUID uniqueId, UUID leader) {
        String inviteKey = INVITES + "." + uniqueId;
        boolean removed = this.mongoDB.collection(MongoDBCollection.PARTIES).updateOne(
                Filters.and(Filters.eq(LEADER, leader.toString()), Filters.exists(inviteKey)),
                Updates.unset(inviteKey)).getModifiedCount() > 0;
        if (!removed) {
            return PartyResult.NO_INVITE;
        }

        this.network.sendMessage(uniqueId, Messages.info(Prefix.PARTY, "Du hast die Einladung von ",
                this.network.getDisplayName(leader), " abgelehnt"));
        this.network.sendMessage(leader, Messages.info(Prefix.PARTY, this.network.getDisplayName(uniqueId),
                " hat deine Einladung abgelehnt"));
        return PartyResult.SUCCESS;
    }

    // ---------------------------------------------------------------- membership

    public PartyResult leave(UUID uniqueId) {
        return this.removeMember(uniqueId, " hat die Party verlassen");
    }

    /**
     * Removes a player who left the network from their party. Safe to call from every service.
     */
    public void handleNetworkQuit(UUID uniqueId) {
        this.removeMember(uniqueId, " hat das Netzwerk verlassen");
    }

    public PartyResult kick(UUID leader, UUID target) {
        if (leader.equals(target)) {
            return PartyResult.SELF;
        }
        Party party = this.getParty(leader);
        if (party == null) {
            return PartyResult.NOT_IN_PARTY;
        }
        if (!party.isLeader(leader)) {
            return PartyResult.NOT_LEADER;
        }
        if (!party.isMember(target)) {
            return PartyResult.NOT_MEMBER;
        }

        PartyResult result = this.removeMember(target, " wurde aus der Party geworfen");
        if (result.isSuccess()) {
            this.network.sendMessage(target, Messages.error(Prefix.PARTY, "Du wurdest aus der Party geworfen"));
        }
        return result;
    }

    public PartyResult promote(UUID leader, UUID target) {
        if (leader.equals(target)) {
            return PartyResult.SELF;
        }
        boolean promoted = this.mongoDB.collection(MongoDBCollection.PARTIES).updateOne(
                Filters.and(Filters.eq(LEADER, leader.toString()), Filters.eq(MEMBERS, target.toString())),
                Updates.set(LEADER, target.toString())).getModifiedCount() > 0;
        if (!promoted) {
            Party party = this.getParty(leader);
            if (party == null) {
                return PartyResult.NOT_IN_PARTY;
            }
            return party.isLeader(leader) ? PartyResult.NOT_MEMBER : PartyResult.NOT_LEADER;
        }

        Party party = this.getParty(target);
        if (party != null) {
            this.broadcast(party, Messages.info(Prefix.PARTY, this.network.getDisplayName(target),
                    " ist nun der Partyleiter"));
        }
        return PartyResult.SUCCESS;
    }

    public PartyResult disband(UUID leader) {
        Party party = this.getParty(leader);
        if (party == null) {
            return PartyResult.NOT_IN_PARTY;
        }
        if (!party.isLeader(leader)) {
            return PartyResult.NOT_LEADER;
        }

        if (this.delete(party.id())) {
            this.broadcast(party, Messages.error(Prefix.PARTY, "Die Party wurde aufgelöst"));
        }
        return PartyResult.SUCCESS;
    }

    // ---------------------------------------------------------------- communication

    public PartyResult chat(UUID sender, String message) {
        Party party = this.getParty(sender);
        if (party == null) {
            return PartyResult.NOT_IN_PARTY;
        }

        this.broadcast(party, Component.text().append(Prefix.PARTY)
                .append(this.network.getDisplayName(sender))
                .append(Component.text(": ", NamedTextColor.DARK_GRAY))
                .append(Component.text(message, NamedTextColor.WHITE)).build());
        return PartyResult.SUCCESS;
    }

    /**
     * Sends every member of the leader's party to the given service.
     *
     * @return the party or {@code null} if the player does not lead one
     */
    public @Nullable Party followLeader(UUID leader, String serverName) {
        Party party = this.getParty(leader);
        if (party == null || !party.isLeader(leader) || party.size() <= 1) {
            return null;
        }

        this.broadcast(party, Messages.info(Prefix.PARTY, "Die Party betritt ", Messages.hl(serverName)));
        for (UUID member : party.members()) {
            if (!member.equals(leader) && !serverName.equalsIgnoreCase(this.network.getServerName(member))) {
                this.network.connect(member, serverName);
            }
        }
        return party;
    }

    /**
     * Moves the party of a leader into the match the leader joined (to play). Members already in
     * that match stay where they are.
     *
     * @return the party, {@code null} if the player leads no party with other members
     */
    public @Nullable Party followLeaderIntoMatch(UUID leader, MatchInfo match) {
        Party party = this.getParty(leader);
        if (party == null || !party.isLeader(leader) || party.size() <= 1) {
            return null;
        }

        this.broadcast(party, Messages.info(Prefix.PARTY, "Die Party betritt ", Messages.hl(match.id())));
        List<UUID> members = party.members().stream()
                .filter(member -> !member.equals(leader) && !match.contains(member) && this.network.isOnline(member))
                .toList();
        this.api.matchRouter().send(members, match, MatchRole.PLAY);
        return party;
    }

    public void broadcast(Party party, Component message) {
        party.members().forEach(member -> this.network.sendMessage(member, message));
    }

    // ---------------------------------------------------------------- helper

    private PartyResult removeMember(UUID uniqueId, String reason) {
        // the pull only succeeds for one caller, so messages are never sent twice
        Document before = this.mongoDB.collection(MongoDBCollection.PARTIES).findOneAndUpdate(
                Filters.eq(MEMBERS, uniqueId.toString()), Updates.pull(MEMBERS, uniqueId.toString()));
        if (before == null) {
            return PartyResult.NOT_IN_PARTY;
        }

        Party old = toParty(before);
        List<UUID> remaining = new ArrayList<>(old.members());
        remaining.remove(uniqueId);
        Party party = new Party(old.id(), old.leader(), remaining);

        this.network.sendMessage(uniqueId, Messages.info(Prefix.PARTY, "Du hast die Party verlassen"));
        this.broadcast(party, Messages.info(Prefix.PARTY, this.network.getDisplayName(uniqueId), reason));

        if (remaining.size() <= 1) {
            if (this.delete(party.id())) {
                this.broadcast(party, Messages.error(Prefix.PARTY, "Die Party wurde aufgelöst"));
            }
        } else if (old.isLeader(uniqueId)) {
            UUID newLeader = remaining.getFirst();
            this.mongoDB.collection(MongoDBCollection.PARTIES)
                    .updateOne(MongoDB.byId(party.id()), Updates.set(LEADER, newLeader.toString()));
            this.broadcast(party, Messages.info(Prefix.PARTY, this.network.getDisplayName(newLeader),
                    " ist nun der Partyleiter"));
        }
        return PartyResult.SUCCESS;
    }

    private boolean delete(UUID partyId) {
        return this.mongoDB.collection(MongoDBCollection.PARTIES).deleteOne(MongoDB.byId(partyId)).getDeletedCount() > 0;
    }

    private String nameOf(UUID uniqueId) {
        String name = this.network.getName(uniqueId);
        return name != null ? name : uniqueId.toString();
    }

    private static boolean hasOpenInvites(Document document) {
        if (!(document.get(INVITES) instanceof Document invites)) {
            return false;
        }
        long now = System.currentTimeMillis();
        return invites.values().stream().anyMatch(expires -> expires instanceof Number number && number.longValue() > now);
    }

    private static Party toParty(Document document) {
        List<UUID> members = new ArrayList<>();
        for (String member : MongoDB.stringList(document, MEMBERS)) {
            members.add(UUID.fromString(member));
        }
        return new Party(UUID.fromString(document.getString("_id")), UUID.fromString(document.getString(LEADER)), members);
    }

    private static Component button(String label, NamedTextColor color, String command) {
        return Component.text(label, color, TextDecoration.BOLD)
                .clickEvent(ClickEvent.runCommand(command))
                .hoverEvent(HoverEvent.showText(Component.text("Klicke hier", color)));
    }
}
