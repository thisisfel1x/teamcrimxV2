package de.fel1x.teamcrimx.crimxapi;

import de.fel1x.teamcrimx.crimxapi.friends.FriendResult;
import de.fel1x.teamcrimx.crimxapi.network.NetworkBridge;
import de.fel1x.teamcrimx.crimxapi.party.Party;
import de.fel1x.teamcrimx.crimxapi.party.PartyResult;
import de.fel1x.teamcrimx.crimxapi.server.ServerType;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Runs the coin, friend and party services against a real MongoDB.
 * <p>
 * Skipped unless {@code CRIMX_TEST_MONGO_URI} is set, e.g.
 * <pre>
 * docker run --rm -p 27017:27017 mongo
 * CRIMX_TEST_MONGO_URI=mongodb://localhost:27017 ./gradlew :CrimxAPI:test
 * </pre>
 * Every run uses its own database which is dropped afterwards.
 */
@EnabledIfEnvironmentVariable(named = "CRIMX_TEST_MONGO_URI", matches = ".+")
class ServicesIntegrationTest {

    private static final FakeNetwork NETWORK = new FakeNetwork();
    private static CrimxAPI api;

    @BeforeAll
    static void connect() {
        String database = "crimx_test_" + UUID.randomUUID().toString().substring(0, 8);
        api = CrimxAPI.init(new CrimxConfig(System.getenv("CRIMX_TEST_MONGO_URI"), database), NETWORK, ServerType.UNKNOWN);
    }

    @AfterAll
    static void disconnect() {
        api.getMongoDB().getNetworkDatabase().drop();
        CrimxAPI.shutdown();
    }

    private static UUID newPlayer(String name) {
        UUID uniqueId = UUID.randomUUID();
        NETWORK.online.put(uniqueId, name);
        api.users().loadOrCreate(uniqueId, name, null, null);
        api.friends().ensureExists(uniqueId);
        return uniqueId;
    }

    // ---------------------------------------------------------------- coins

    @Test
    void coinsNeverGetLostUnderConcurrency() throws InterruptedException {
        UUID player = newPlayer("Rich");
        int threads = 16;
        int perThread = 50;

        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch done = new CountDownLatch(threads);
        for (int i = 0; i < threads; i++) {
            executor.execute(() -> {
                for (int j = 0; j < perThread; j++) {
                    api.coins().add(player, 3);
                    api.coins().remove(player, 1);
                }
                done.countDown();
            });
        }
        assertTrue(done.await(60, TimeUnit.SECONDS));
        executor.shutdown();

        assertEquals(threads * perThread * 2, api.coins().get(player));
    }

    @Test
    void coinsCannotBeOverspent() {
        UUID player = newPlayer("Poor");
        api.coins().set(player, 100);

        assertEquals(OptionalInt.of(40), api.coins().remove(player, 60));
        assertTrue(api.coins().remove(player, 60).isEmpty(), "balance is too low");
        assertEquals(40, api.coins().get(player));
        assertEquals(OptionalInt.of(0), api.coins().removeUpTo(player, 60));
        assertTrue(api.coins().add(UUID.randomUUID(), 5).isEmpty(), "unknown players have no balance");
    }

    @Test
    void firstJoinIsDetectedOnce() {
        UUID player = UUID.randomUUID();
        assertTrue(api.users().loadOrCreate(player, "Newbie", "texture", "signature"));
        assertFalse(api.users().loadOrCreate(player, "Renamed", null, null));

        assertEquals("Renamed", api.users().find(player).name());
        assertEquals("texture", api.users().find(player).skinTexture(), "a missing skin must not erase the stored one");
    }

    // ---------------------------------------------------------------- friends

    @Test
    void friendRequestLifecycle() {
        UUID alice = newPlayer("Alice");
        UUID bob = newPlayer("Bob");

        assertEquals(FriendResult.SELF, api.friends().sendRequest(alice, alice));
        assertEquals(FriendResult.SUCCESS, api.friends().sendRequest(alice, bob));
        assertEquals(FriendResult.ALREADY_REQUESTED, api.friends().sendRequest(alice, bob));
        assertTrue(api.friends().hasRequestFrom(bob, alice));
        assertEquals(FriendResult.NO_REQUEST, api.friends().acceptRequest(alice, bob), "only the receiver can accept");

        assertEquals(FriendResult.SUCCESS, api.friends().acceptRequest(bob, alice));
        assertEquals(FriendResult.ALREADY_FRIENDS, api.friends().acceptRequest(bob, alice));
        assertTrue(api.friends().areFriends(alice, bob));
        assertTrue(api.friends().areFriends(bob, alice));
        assertTrue(api.friends().getRequests(bob).isEmpty());
        assertEquals(FriendResult.ALREADY_FRIENDS, api.friends().sendRequest(bob, alice));

        assertEquals(FriendResult.SUCCESS, api.friends().removeFriend(alice, bob));
        assertFalse(api.friends().areFriends(bob, alice));
        assertEquals(FriendResult.NOT_FRIENDS, api.friends().removeFriend(alice, bob));
    }

    @Test
    void mutualRequestsBecomeAFriendship() {
        UUID alice = newPlayer("Alice2");
        UUID bob = newPlayer("Bob2");

        assertEquals(FriendResult.SUCCESS, api.friends().sendRequest(alice, bob));
        assertEquals(FriendResult.SUCCESS, api.friends().sendRequest(bob, alice));
        assertTrue(api.friends().areFriends(alice, bob));
    }

    @Test
    void networkJoinIsAnnouncedByOneServerOnly() {
        UUID alice = newPlayer("Alice3");
        assertTrue(api.friends().handleNetworkJoin(alice));
        assertFalse(api.friends().handleNetworkJoin(alice), "the second service must not announce again");
    }

    // ---------------------------------------------------------------- parties

    @Test
    void partyLifecycle() {
        UUID leader = newPlayer("Leader");
        UUID member = newPlayer("Member");
        UUID outsider = newPlayer("Outsider");

        assertEquals(PartyResult.NOT_IN_PARTY, api.parties().leave(leader));
        assertEquals(PartyResult.SUCCESS, api.parties().invite(leader, member));
        assertEquals(PartyResult.ALREADY_INVITED, api.parties().invite(leader, member));
        assertEquals(PartyResult.NO_INVITE, api.parties().accept(outsider, leader));
        assertEquals(PartyResult.SUCCESS, api.parties().accept(member, leader));
        assertEquals(PartyResult.ALREADY_IN_PARTY, api.parties().accept(member, leader), "an invite works once");

        Party party = api.parties().getParty(member);
        assertNotNull(party);
        assertEquals(leader, party.leader());
        assertEquals(List.of(leader, member), party.members());

        assertEquals(PartyResult.NOT_LEADER, api.parties().invite(member, outsider));
        assertEquals(PartyResult.TARGET_IN_PARTY, api.parties().invite(leader, member));
        assertEquals(PartyResult.SUCCESS, api.parties().promote(leader, member));
        assertEquals(member, api.parties().getParty(leader).leader());

        // the party dissolves when only one player is left
        assertEquals(PartyResult.SUCCESS, api.parties().leave(member));
        assertNull(api.parties().getParty(leader));
        assertNull(api.parties().getParty(member));
    }

    @Test
    void partyNeverExceedsItsLimit() throws InterruptedException {
        UUID leader = newPlayer("BigLeader");
        List<UUID> invited = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            UUID player = newPlayer("Guest" + i);
            invited.add(player);
            // the size limit counts members, so all invites go out while the party is small
            assertEquals(PartyResult.SUCCESS, api.parties().invite(leader, player));
        }

        ExecutorService executor = Executors.newFixedThreadPool(invited.size());
        CountDownLatch done = new CountDownLatch(invited.size());
        for (UUID player : invited) {
            executor.execute(() -> {
                api.parties().accept(player, leader);
                done.countDown();
            });
        }
        assertTrue(done.await(60, TimeUnit.SECONDS));
        executor.shutdown();

        assertEquals(8, api.parties().getParty(leader).size());
    }

    @Test
    void leaderQuitHandsThePartyOver() {
        UUID leader = newPlayer("QuitLeader");
        UUID second = newPlayer("Second");
        UUID third = newPlayer("Third");
        api.parties().invite(leader, second);
        api.parties().invite(leader, third);
        api.parties().accept(second, leader);
        api.parties().accept(third, leader);

        api.parties().handleNetworkQuit(leader);
        api.parties().handleNetworkQuit(leader); // delivered by a second service - must be a no-op

        Party party = api.parties().getParty(second);
        assertNotNull(party);
        assertEquals(second, party.leader());
        assertEquals(Set.of(second, third), Set.copyOf(party.members()));
    }

    /** Network without a cloud: everybody who was registered is online on "Test-1". */
    private static final class FakeNetwork implements NetworkBridge {

        private final Map<UUID, String> online = new ConcurrentHashMap<>();

        @Override
        public boolean isOnline(UUID uniqueId) {
            return this.online.containsKey(uniqueId);
        }

        @Override
        public String getName(UUID uniqueId) {
            return this.online.get(uniqueId);
        }

        @Override
        public UUID getUniqueId(String name) {
            return this.online.entrySet().stream().filter(entry -> entry.getValue().equalsIgnoreCase(name))
                    .map(Map.Entry::getKey).findFirst().orElse(null);
        }

        @Override
        public String getServerName(UUID uniqueId) {
            return this.isOnline(uniqueId) ? "Test-1" : null;
        }

        @Override
        public String getTaskName(UUID uniqueId) {
            return this.isOnline(uniqueId) ? "Test" : null;
        }

        @Override
        public void sendMessage(UUID uniqueId, Component message) {
        }

        @Override
        public void broadcastMessage(Component message) {
        }

        @Override
        public void connect(UUID uniqueId, String serverName) {
        }

        @Override
        public void connectToFallback(UUID uniqueId) {
        }

        @Override
        public List<de.fel1x.teamcrimx.crimxapi.network.ServerInfo> getServers() {
            return List.of();
        }

        @Override
        public String startServer(String taskName, Map<String, Object> properties) {
            return null;
        }

        @Override
        public void startPreparedServer(String serverName) {
        }

        @Override
        public Map<String, Object> getStartProperties() {
            return Map.of();
        }

        @Override
        public void publishServerState(String motd, int maxPlayers, boolean joinable, Map<String, Object> properties) {
        }

        @Override
        public void sendServerMessage(String serverName, String channel, Map<String, String> payload) {
        }

        @Override
        public void addServerMessageListener(String channel, java.util.function.Consumer<Map<String, String>> listener) {
        }

        @Override
        public boolean isJoinable() {
            return false;
        }

        @Override
        public void addListener(de.fel1x.teamcrimx.crimxapi.network.NetworkListener listener) {
        }

        @Override
        public void removeListener(de.fel1x.teamcrimx.crimxapi.network.NetworkListener listener) {
        }

        @Override
        public Component getDisplayName(UUID uniqueId) {
            return Component.text(String.valueOf(this.online.get(uniqueId)));
        }

        @Override
        public String getCurrentServerName() {
            return "Test-1";
        }

        @Override
        public String getCurrentTaskName() {
            return "Test";
        }
    }
}
