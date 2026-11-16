package de.fel1x.teamcrimx.crimxapi.clan;

import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.database.MongoDB;
import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import de.fel1x.teamcrimx.crimxapi.friends.FriendSetting;
import de.fel1x.teamcrimx.crimxapi.network.NetworkBridge;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bson.Document;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Clans ({@code clan} collection). The membership of a player is stored twice: in the clan's
 * member list and as {@code currentClan} in the user document (used for fast lookups).
 * <pre>{@code
 * clan:  { _id, clanName, clanTag, owner: uuid, members: [uuid] }
 * users: { currentClan: clanId | null, clanRequests: [clanId] }
 * }</pre>
 * All methods block.
 */
public final class ClanService {

    private static final Pattern NAME_PATTERN = Pattern.compile("[A-Za-z0-9_]{3,16}");
    private static final Pattern TAG_PATTERN = Pattern.compile("[A-Za-z0-9]{2,5}");

    private final CrimxAPI api;
    private final MongoDB mongoDB;
    private final NetworkBridge network;

    public ClanService(CrimxAPI api) {
        this.api = api;
        this.mongoDB = api.getMongoDB();
        this.network = api.network();
    }

    // ---------------------------------------------------------------- queries

    public @Nullable Clan getClan(UUID clanId) {
        Document document = this.mongoDB.collection(MongoDBCollection.CLAN).find(MongoDB.byId(clanId)).first();
        return document != null ? toClan(document) : null;
    }

    public @Nullable Clan getClanOf(UUID uniqueId) {
        Document document = this.mongoDB.collection(MongoDBCollection.CLAN)
                .find(Filters.eq("members", uniqueId.toString())).first();
        return document != null ? toClan(document) : null;
    }

    public @Nullable Clan getClanByTag(String tag) {
        Document document = this.mongoDB.collection(MongoDBCollection.CLAN)
                .find(Filters.regex("clanTag", "^" + Pattern.quote(tag) + "$", "i")).first();
        return document != null ? toClan(document) : null;
    }

    /**
     * @return clans which invited the player
     */
    public List<Clan> getInvites(UUID uniqueId) {
        List<Clan> clans = new ArrayList<>();
        for (String clanId : this.mongoDB.getStringList(uniqueId, MongoDBCollection.USERS, "clanRequests")) {
            Clan clan = this.getClan(UUID.fromString(clanId));
            if (clan != null) {
                clans.add(clan);
            }
        }
        return clans;
    }

    // ---------------------------------------------------------------- lifecycle

    public ClanResult create(UUID owner, String name, String tag) {
        if (!NAME_PATTERN.matcher(name).matches() || !TAG_PATTERN.matcher(tag).matches()) {
            return ClanResult.INVALID_NAME;
        }
        if (this.getClanOf(owner) != null) {
            return ClanResult.ALREADY_IN_CLAN;
        }
        if (this.getClanByTag(tag) != null) {
            return ClanResult.TAG_TAKEN;
        }

        UUID clanId = UUID.randomUUID();
        this.mongoDB.insert(new Document("_id", clanId.toString())
                .append("clanName", name)
                .append("clanTag", tag)
                .append("owner", owner.toString())
                .append("members", List.of(owner.toString())), MongoDBCollection.CLAN);
        this.mongoDB.set(owner, MongoDBCollection.USERS, "currentClan", clanId.toString());
        return ClanResult.SUCCESS;
    }

    public ClanResult invite(UUID inviter, UUID target) {
        if (inviter.equals(target)) {
            return ClanResult.SELF;
        }
        Clan clan = this.getClanOf(inviter);
        if (clan == null) {
            return ClanResult.NOT_IN_CLAN;
        }
        if (!clan.isOwner(inviter)) {
            return ClanResult.NOT_OWNER;
        }
        if (this.getClanOf(target) != null) {
            return ClanResult.TARGET_IN_CLAN;
        }
        if (!this.api.friends().getSetting(target, FriendSetting.CAN_INVITE_TO_CLAN)) {
            return ClanResult.NOT_ALLOWED;
        }

        boolean invited = this.mongoDB.collection(MongoDBCollection.USERS)
                .updateOne(MongoDB.byId(target), Updates.addToSet("clanRequests", clan.id().toString()))
                .getModifiedCount() > 0;
        if (!invited) {
            return ClanResult.ALREADY_INVITED;
        }

        this.network.sendMessage(target, Messages.info(Prefix.CLAN, "Du wurdest in den Clan ", describe(clan),
                " eingeladen ", Component.text("BEITRETEN", NamedTextColor.GREEN, TextDecoration.BOLD)
                        .clickEvent(ClickEvent.runCommand("/clan join " + clan.tag()))));
        return ClanResult.SUCCESS;
    }

    /**
     * Joins a clan the player was invited to.
     */
    public ClanResult join(UUID uniqueId, UUID clanId) {
        if (this.getClanOf(uniqueId) != null) {
            return ClanResult.ALREADY_IN_CLAN;
        }

        // consuming the invite is atomic - it can only be used once
        boolean invited = this.mongoDB.collection(MongoDBCollection.USERS).updateOne(
                Filters.and(MongoDB.byId(uniqueId), Filters.eq("clanRequests", clanId.toString())),
                Updates.combine(Updates.pull("clanRequests", clanId.toString()),
                        Updates.set("currentClan", clanId.toString()))).getModifiedCount() > 0;
        if (!invited) {
            return ClanResult.NO_INVITE;
        }

        Document joined = this.mongoDB.findAndUpdate(MongoDB.byId(clanId), MongoDBCollection.CLAN,
                Updates.addToSet("members", uniqueId.toString()));
        if (joined == null) {
            // the clan was deleted in the meantime
            this.mongoDB.set(uniqueId, MongoDBCollection.USERS, "currentClan", null);
            return ClanResult.NO_INVITE;
        }

        this.broadcast(toClan(joined), Messages.info(Prefix.CLAN, this.network.getDisplayName(uniqueId),
                " ist dem Clan beigetreten"));
        return ClanResult.SUCCESS;
    }

    /**
     * Leaves the clan. If the owner leaves, the clan is deleted.
     */
    public ClanResult leave(UUID uniqueId) {
        Clan clan = this.getClanOf(uniqueId);
        if (clan == null) {
            return ClanResult.NOT_IN_CLAN;
        }

        if (clan.isOwner(uniqueId)) {
            this.mongoDB.collection(MongoDBCollection.CLAN).deleteOne(MongoDB.byId(clan.id()));
            this.mongoDB.collection(MongoDBCollection.USERS).updateMany(
                    Filters.eq("currentClan", clan.id().toString()), Updates.set("currentClan", null));
            this.mongoDB.collection(MongoDBCollection.USERS).updateMany(
                    Filters.eq("clanRequests", clan.id().toString()), Updates.pull("clanRequests", clan.id().toString()));
            this.broadcast(clan, Messages.error(Prefix.CLAN, "Der Clan ", describe(clan), " wurde aufgelöst"));
            return ClanResult.SUCCESS;
        }

        this.removeMember(clan, uniqueId);
        this.broadcast(clan, Messages.info(Prefix.CLAN, this.network.getDisplayName(uniqueId),
                " hat den Clan verlassen"));
        return ClanResult.SUCCESS;
    }

    public ClanResult kick(UUID owner, UUID target) {
        if (owner.equals(target)) {
            return ClanResult.SELF;
        }
        Clan clan = this.getClanOf(owner);
        if (clan == null) {
            return ClanResult.NOT_IN_CLAN;
        }
        if (!clan.isOwner(owner)) {
            return ClanResult.NOT_OWNER;
        }
        if (!clan.isMember(target)) {
            return ClanResult.NOT_MEMBER;
        }

        this.removeMember(clan, target);
        this.broadcast(clan, Messages.info(Prefix.CLAN, this.network.getDisplayName(target),
                " wurde aus dem Clan geworfen"));
        return ClanResult.SUCCESS;
    }

    /**
     * @return number of invites which were removed
     */
    public int deleteAllInvites(UUID uniqueId) {
        int open = this.mongoDB.getStringList(uniqueId, MongoDBCollection.USERS, "clanRequests").size();
        if (open > 0) {
            this.mongoDB.set(uniqueId, MongoDBCollection.USERS, "clanRequests", new ArrayList<String>());
        }
        return open;
    }

    public void broadcast(Clan clan, Component message) {
        clan.members().forEach(member -> this.network.sendMessage(member, message));
    }

    /** {@code Name (Tag)} */
    public static Component describe(Clan clan) {
        return Component.text().append(Messages.hl(clan.name()))
                .append(Component.text(" (", NamedTextColor.DARK_GRAY))
                .append(Component.text(clan.tag(), NamedTextColor.GOLD))
                .append(Component.text(")", NamedTextColor.DARK_GRAY)).build();
    }

    private void removeMember(Clan clan, UUID member) {
        this.mongoDB.collection(MongoDBCollection.CLAN)
                .updateOne(MongoDB.byId(clan.id()), Updates.pull("members", member.toString()));
        this.mongoDB.set(member, MongoDBCollection.USERS, "currentClan", null);
    }

    private static Clan toClan(Document document) {
        List<UUID> members = new ArrayList<>();
        for (String member : MongoDB.stringList(document, "members")) {
            members.add(UUID.fromString(member));
        }
        return new Clan(UUID.fromString(document.getString("_id")), document.getString("clanName"),
                document.getString("clanTag"), UUID.fromString(document.getString("owner")), members);
    }
}
