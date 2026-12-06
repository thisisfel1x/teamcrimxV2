package de.fel1x.teamcrimx.crimxapi.friends;

import com.mongodb.client.model.Filters;
import com.mongodb.client.model.UpdateOptions;
import com.mongodb.client.model.Updates;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.database.MongoDB;
import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import de.fel1x.teamcrimx.crimxapi.match.MatchInfo;
import de.fel1x.teamcrimx.crimxapi.match.MatchRole;
import de.fel1x.teamcrimx.crimxapi.network.NetworkBridge;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bson.Document;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Network wide friend system ({@code friends} collection).
 * <pre>{@code
 * { _id, friends: [uuid], friendRequests: [uuid of players who asked], settings: { SETTING: bool } }
 * }</pre>
 * Lists are only changed with {@code $addToSet} / {@code $pull}, so two servers can modify the
 * same player at the same time. Messages are delivered through the {@link NetworkBridge} and
 * therefore reach players on every server. All methods block.
 */
public final class FriendService {

    private static final String FRIENDS = "friends";
    private static final String REQUESTS = "friendRequests";
    private static final String SETTINGS = "settings";

    private final CrimxAPI api;
    private final MongoDB mongoDB;
    private final NetworkBridge network;

    public FriendService(CrimxAPI api) {
        this.api = api;
        this.mongoDB = api.getMongoDB();
        this.network = api.network();
    }

    /**
     * Creates the friend document of a player if it does not exist yet.
     */
    public void ensureExists(UUID uniqueId) {
        Document settings = new Document();
        for (FriendSetting setting : FriendSetting.values()) {
            settings.put(setting.name(), true);
        }

        this.mongoDB.collection(MongoDBCollection.FRIENDS).updateOne(MongoDB.byId(uniqueId), Updates.combine(
                Updates.setOnInsert(FRIENDS, new ArrayList<String>()),
                Updates.setOnInsert(REQUESTS, new ArrayList<String>()),
                Updates.setOnInsert(SETTINGS, settings)), new UpdateOptions().upsert(true));
    }

    // ---------------------------------------------------------------- queries

    public List<UUID> getFriendIds(UUID uniqueId) {
        return toUniqueIds(this.mongoDB.getStringList(uniqueId, MongoDBCollection.FRIENDS, FRIENDS));
    }

    /**
     * @return players who sent {@code uniqueId} a request which is still open
     */
    public List<UUID> getRequests(UUID uniqueId) {
        return toUniqueIds(this.mongoDB.getStringList(uniqueId, MongoDBCollection.FRIENDS, REQUESTS));
    }

    public boolean areFriends(UUID first, UUID second) {
        return this.contains(first, FRIENDS, second);
    }

    /**
     * @return {@code true} if {@code requester} sent a request to {@code uniqueId} which is still open
     */
    public boolean hasRequestFrom(UUID uniqueId, UUID requester) {
        return this.contains(uniqueId, REQUESTS, requester);
    }

    /**
     * @return all friends, online friends first, then sorted by name
     */
    public List<FriendInfo> getFriends(UUID uniqueId) {
        List<FriendInfo> friends = new ArrayList<>();
        for (UUID friendId : this.getFriendIds(uniqueId)) {
            String name = this.network.getName(friendId);
            String server = this.api.matches().locationOf(friendId, this.network.getServerName(friendId));
            friends.add(new FriendInfo(friendId, name != null ? name : "Unbekannt", server != null, server));
        }

        friends.sort(Comparator.comparing(FriendInfo::online).reversed()
                .thenComparing(FriendInfo::name, String.CASE_INSENSITIVE_ORDER));
        return friends;
    }

    public List<UUID> getOnlineFriends(UUID uniqueId) {
        List<UUID> online = this.getFriendIds(uniqueId);
        online.removeIf(friendId -> !this.network.isOnline(friendId));
        return online;
    }

    // ---------------------------------------------------------------- settings

    public Map<FriendSetting, Boolean> getSettings(UUID uniqueId) {
        Map<FriendSetting, Boolean> result = new EnumMap<>(FriendSetting.class);
        Object stored = this.mongoDB.getValue(uniqueId, MongoDBCollection.FRIENDS, SETTINGS);

        for (FriendSetting setting : FriendSetting.values()) {
            boolean enabled = !(stored instanceof Document settings) || settings.get(setting.name(), true);
            result.put(setting, enabled);
        }
        return result;
    }

    public boolean getSetting(UUID uniqueId, FriendSetting setting) {
        return this.getSettings(uniqueId).get(setting);
    }

    public void setSetting(UUID uniqueId, FriendSetting setting, boolean enabled) {
        this.mongoDB.upsert(uniqueId, MongoDBCollection.FRIENDS, Updates.set(SETTINGS + "." + setting.name(), enabled));
    }

    // ---------------------------------------------------------------- requests

    /**
     * Sends a friend request. If the target already asked the sender, both become friends right away.
     */
    public FriendResult sendRequest(UUID sender, UUID target) {
        if (sender.equals(target)) {
            return FriendResult.SELF;
        }
        if (this.areFriends(sender, target)) {
            return FriendResult.ALREADY_FRIENDS;
        }
        if (this.hasRequestFrom(sender, target)) {
            return this.acceptRequest(sender, target);
        }

        this.ensureExists(target);
        boolean added = this.mongoDB.collection(MongoDBCollection.FRIENDS)
                .updateOne(MongoDB.byId(target), Updates.addToSet(REQUESTS, sender.toString()))
                .getModifiedCount() > 0;
        if (!added) {
            return FriendResult.ALREADY_REQUESTED;
        }

        String senderName = this.nameOf(sender);
        this.network.sendMessage(target, Messages.info(Prefix.FRIENDS, "Du hast eine Freundschaftsanfrage von ",
                this.network.getDisplayName(sender), " erhalten"));
        this.network.sendMessage(target, Component.text().append(Prefix.FRIENDS)
                .append(button("ANNEHMEN", NamedTextColor.GREEN, "/friend accept " + senderName))
                .append(Prefix.SEPARATOR)
                .append(button("ABLEHNEN", NamedTextColor.RED, "/friend deny " + senderName))
                .build());
        this.network.sendMessage(sender, Messages.info(Prefix.FRIENDS, "Deine Freundschaftsanfrage wurde an ",
                this.network.getDisplayName(target), " versandt"));
        return FriendResult.SUCCESS;
    }

    /**
     * Accepts the open request {@code requester} sent to {@code uniqueId}.
     */
    public FriendResult acceptRequest(UUID uniqueId, UUID requester) {
        // removing the request and adding the friend is one atomic step - it only succeeds once
        boolean accepted = this.mongoDB.collection(MongoDBCollection.FRIENDS).updateOne(
                Filters.and(MongoDB.byId(uniqueId), Filters.eq(REQUESTS, requester.toString())),
                Updates.combine(
                        Updates.pull(REQUESTS, requester.toString()),
                        Updates.addToSet(FRIENDS, requester.toString()))).getModifiedCount() > 0;
        if (!accepted) {
            return this.areFriends(uniqueId, requester) ? FriendResult.ALREADY_FRIENDS : FriendResult.NO_REQUEST;
        }

        this.ensureExists(requester);
        this.mongoDB.update(requester, MongoDBCollection.FRIENDS, Updates.combine(
                Updates.pull(REQUESTS, uniqueId.toString()),
                Updates.addToSet(FRIENDS, uniqueId.toString())));

        this.network.sendMessage(uniqueId, Messages.info(Prefix.FRIENDS, "Du bist nun mit ",
                this.network.getDisplayName(requester), " befreundet"));
        this.network.sendMessage(requester, Messages.info(Prefix.FRIENDS,
                this.network.getDisplayName(uniqueId), " hat deine Freundschaftsanfrage angenommen"));
        return FriendResult.SUCCESS;
    }

    public FriendResult denyRequest(UUID uniqueId, UUID requester) {
        boolean removed = this.mongoDB.collection(MongoDBCollection.FRIENDS)
                .updateOne(MongoDB.byId(uniqueId), Updates.pull(REQUESTS, requester.toString()))
                .getModifiedCount() > 0;
        if (!removed) {
            return FriendResult.NO_REQUEST;
        }

        this.network.sendMessage(uniqueId, Messages.info(Prefix.FRIENDS, "Du hast die Freundschaftsanfrage von ",
                this.network.getDisplayName(requester), " abgelehnt"));
        this.network.sendMessage(requester, Messages.info(Prefix.FRIENDS,
                this.network.getDisplayName(uniqueId), " hat deine Freundschaftsanfrage abgelehnt"));
        return FriendResult.SUCCESS;
    }

    /**
     * @return number of requests which were removed
     */
    public int denyAllRequests(UUID uniqueId) {
        int open = this.getRequests(uniqueId).size();
        if (open > 0) {
            this.mongoDB.set(uniqueId, MongoDBCollection.FRIENDS, REQUESTS, new ArrayList<String>());
        }
        return open;
    }

    public FriendResult removeFriend(UUID uniqueId, UUID friend) {
        boolean removed = this.mongoDB.collection(MongoDBCollection.FRIENDS)
                .updateOne(MongoDB.byId(uniqueId), Updates.pull(FRIENDS, friend.toString()))
                .getModifiedCount() > 0;
        this.mongoDB.update(friend, MongoDBCollection.FRIENDS, Updates.pull(FRIENDS, uniqueId.toString()));
        if (!removed) {
            return FriendResult.NOT_FRIENDS;
        }

        this.network.sendMessage(uniqueId, Messages.info(Prefix.FRIENDS, "Deine Freundschaft mit ",
                this.network.getDisplayName(friend), " wurde aufgelöst"));
        this.network.sendMessage(friend, Messages.info(Prefix.FRIENDS,
                this.network.getDisplayName(uniqueId), " hat eure Freundschaft aufgelöst"));
        return FriendResult.SUCCESS;
    }

    // ---------------------------------------------------------------- actions

    /**
     * Sends {@code uniqueId} to the server of a friend.
     *
     * @param force ignore the friend's "jump" setting
     */
    public FriendResult jumpTo(UUID uniqueId, UUID friend, boolean force) {
        if (!this.areFriends(uniqueId, friend)) {
            return FriendResult.NOT_FRIENDS;
        }
        String targetServer = this.network.getServerName(friend);
        if (targetServer == null) {
            return FriendResult.TARGET_OFFLINE;
        }
        if (!force && !this.getSetting(friend, FriendSetting.CAN_JUMP_TO_FRIEND)) {
            return FriendResult.NOT_ALLOWED;
        }
        // on servers with matches the friend is in a match: jump into it, as spectator if it runs
        MatchInfo match = this.api.matches().byPlayer(friend);
        if (match != null) {
            if (match.contains(uniqueId)) {
                return FriendResult.SAME_SERVER;
            }
            this.api.matchRouter().send(uniqueId, match, match.isJoinable() ? MatchRole.PLAY : MatchRole.SPECTATE);
            return FriendResult.SUCCESS;
        }
        if (targetServer.equalsIgnoreCase(this.network.getServerName(uniqueId))) {
            return FriendResult.SAME_SERVER;
        }

        this.network.connect(uniqueId, targetServer);
        return FriendResult.SUCCESS;
    }

    /**
     * Sends a private message to a friend.
     */
    public FriendResult sendPrivateMessage(UUID sender, UUID friend, String message) {
        if (!this.areFriends(sender, friend)) {
            return FriendResult.NOT_FRIENDS;
        }
        if (!this.network.isOnline(friend)) {
            return FriendResult.TARGET_OFFLINE;
        }
        if (!this.getSetting(friend, FriendSetting.CAN_WRITE_PRIVATE)) {
            return FriendResult.NOT_ALLOWED;
        }

        Component arrow = Component.text(" » ", NamedTextColor.DARK_GRAY);
        Component text = Component.text(message, NamedTextColor.WHITE);
        this.network.sendMessage(sender, Component.text().append(Prefix.FRIENDS)
                .append(Component.text("Du", NamedTextColor.GRAY)).append(arrow)
                .append(this.network.getDisplayName(friend)).append(Component.text(": ", NamedTextColor.DARK_GRAY))
                .append(text).build());
        this.network.sendMessage(friend, Component.text().append(Prefix.FRIENDS)
                .append(this.network.getDisplayName(sender)).append(arrow)
                .append(Component.text("Dir", NamedTextColor.GRAY)).append(Component.text(": ", NamedTextColor.DARK_GRAY))
                .append(text).build());
        return FriendResult.SUCCESS;
    }

    // ---------------------------------------------------------------- network join / quit

    /**
     * Tells the player which friends are online and informs those friends about the join.
     * CloudNet fires the login event on every service - only the first caller does the work.
     *
     * @return {@code false} if another service already handled this login
     */
    public boolean handleNetworkJoin(UUID uniqueId) {
        if (!this.mongoDB.tryClaim("friend-join:" + uniqueId, 5_000)) {
            return false;
        }

        List<UUID> onlineFriends = this.getOnlineFriends(uniqueId);
        Component joinMessage = Messages.info(Prefix.FRIENDS, this.network.getDisplayName(uniqueId), " ist nun ",
                Messages.text("online", NamedTextColor.GREEN));
        onlineFriends.forEach(friend -> this.network.sendMessage(friend, joinMessage));

        List<Object> parts = new ArrayList<>();
        if (onlineFriends.isEmpty()) {
            parts.add("Keiner deiner Freunde ist online");
        } else {
            parts.add(onlineFriends.size() == 1 ? "Momentan ist " : "Momentan sind ");
            int shown = Math.min(3, onlineFriends.size());
            for (int i = 0; i < shown; i++) {
                if (i > 0) {
                    parts.add(i == shown - 1 && onlineFriends.size() <= 3 ? " und " : ", ");
                }
                parts.add(this.network.getDisplayName(onlineFriends.get(i)));
            }
            if (onlineFriends.size() > 3) {
                int more = onlineFriends.size() - 3;
                parts.add(" und ");
                parts.add(Messages.hl(more));
                parts.add(more == 1 ? " weiterer Freund" : " weitere Freunde");
            }
            parts.add(" online");
        }
        this.network.sendMessage(uniqueId, Messages.info(Prefix.FRIENDS, parts.toArray()));

        int openRequests = this.getRequests(uniqueId).size();
        if (openRequests > 0) {
            this.network.sendMessage(uniqueId, Messages.info(Prefix.FRIENDS, "Du hast ", Messages.hl(openRequests),
                    openRequests == 1 ? " offene Freundschaftsanfrage" : " offene Freundschaftsanfragen"));
        }
        return true;
    }

    /**
     * Informs all online friends that the player left the network (handled by one service only).
     */
    public boolean handleNetworkQuit(UUID uniqueId) {
        if (!this.mongoDB.tryClaim("friend-quit:" + uniqueId, 5_000)) {
            return false;
        }

        Component quitMessage = Messages.info(Prefix.FRIENDS, this.network.getDisplayName(uniqueId), " ist nun ",
                Messages.text("offline", NamedTextColor.RED));
        this.getOnlineFriends(uniqueId).forEach(friend -> this.network.sendMessage(friend, quitMessage));
        return true;
    }

    // ---------------------------------------------------------------- helper

    private boolean contains(UUID owner, String listKey, UUID entry) {
        return this.mongoDB.collection(MongoDBCollection.FRIENDS)
                .countDocuments(Filters.and(MongoDB.byId(owner), Filters.eq(listKey, entry.toString()))) > 0;
    }

    private String nameOf(UUID uniqueId) {
        String name = this.network.getName(uniqueId);
        return name != null ? name : uniqueId.toString();
    }

    private static Component button(String label, NamedTextColor color, String command) {
        return Component.text(label, color, TextDecoration.BOLD)
                .clickEvent(ClickEvent.runCommand(command))
                .hoverEvent(HoverEvent.showText(Component.text("Klicke hier", color)));
    }

    private static List<UUID> toUniqueIds(List<String> values) {
        List<UUID> result = new ArrayList<>(values.size());
        for (String value : values) {
            try {
                result.add(UUID.fromString(value));
            } catch (IllegalArgumentException ignored) {
                // skip corrupt entries instead of breaking the whole list
            }
        }
        return result;
    }
}
