package de.fel1x.teamcrimx.crimxlobby.player;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * In-memory state of a player while they are on the lobby. Loaded once on join, written back on
 * quit - nothing in between touches the database for these values.
 */
public final class LobbyPlayer {

    /** Who is visible to the player */
    public enum HiderState {
        ALL, VIP_ONLY, NOBODY;

        public HiderState next() {
            return values()[(this.ordinal() + 1) % values().length];
        }

        public static HiderState byId(int id) {
            return id >= 0 && id < values().length ? values()[id] : ALL;
        }
    }

    private final UUID uniqueId;

    private boolean loaded;
    private boolean building;
    private HiderState hiderState = HiderState.ALL;
    private boolean spawnAtLastLocation = true;
    private boolean nick;

    // values shown on the scoreboard
    private int coins;
    private long onlineTime;
    private String clanLine;
    private final Set<UUID> friends = new HashSet<>();
    private int onlineFriends;

    public LobbyPlayer(UUID uniqueId) {
        this.uniqueId = uniqueId;
    }

    public UUID getUniqueId() {
        return this.uniqueId;
    }

    /** @return {@code true} once the database values have arrived */
    public boolean isLoaded() {
        return this.loaded;
    }

    public void setLoaded(boolean loaded) {
        this.loaded = loaded;
    }

    public boolean isBuilding() {
        return this.building;
    }

    public void setBuilding(boolean building) {
        this.building = building;
    }

    public HiderState getHiderState() {
        return this.hiderState;
    }

    public void setHiderState(HiderState hiderState) {
        this.hiderState = hiderState;
    }

    public boolean isSpawnAtLastLocation() {
        return this.spawnAtLastLocation;
    }

    public void setSpawnAtLastLocation(boolean spawnAtLastLocation) {
        this.spawnAtLastLocation = spawnAtLastLocation;
    }

    public boolean isNick() {
        return this.nick;
    }

    public void setNick(boolean nick) {
        this.nick = nick;
    }

    public int getCoins() {
        return this.coins;
    }

    public void setCoins(int coins) {
        this.coins = coins;
    }

    public long getOnlineTime() {
        return this.onlineTime;
    }

    public void setOnlineTime(long onlineTime) {
        this.onlineTime = onlineTime;
    }

    public String getClanLine() {
        return this.clanLine;
    }

    public void setClanLine(String clanLine) {
        this.clanLine = clanLine;
    }

    public Set<UUID> getFriends() {
        return this.friends;
    }

    public int getOnlineFriends() {
        return this.onlineFriends;
    }

    public void setOnlineFriends(int onlineFriends) {
        this.onlineFriends = onlineFriends;
    }
}
