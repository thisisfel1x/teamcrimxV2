package de.fel1x.teamcrimx.crimxpaper.game.team;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.party.Party;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Puts parties into one team. The party itself is moved by CrimxAPI (the members follow the leader
 * onto the server); here every arriving member joins the team of the members already there.
 * The first member picks a team with room for the whole party, otherwise the emptiest one.
 *
 * @param <T> team type of the game
 */
public final class PartyTeams<T extends SelectableTeam> {

    /** The game side of the assignment */
    public interface Handler<T> {

        /** @return the team of the player, {@code null} without team */
        @Nullable T getTeam(Player player);

        /** @return {@code false} if the player is unknown to the game (e.g. a spectator) */
        boolean isKnown(Player player);

        /** @return {@code true} once teams can no longer be changed */
        boolean isLocked();

        List<T> getTeams();

        /** Puts the player into the team; team selector, scoreboards etc. are updated here */
        void setTeam(Player player, T team);
    }

    private final Handler<T> handler;
    private final int teamSize;

    /**
     * @param teamSize players per team - parties are ignored in solo modes
     */
    public PartyTeams(Handler<T> handler, int teamSize) {
        this.handler = handler;
        this.teamSize = teamSize;
    }

    /** Call when a player joined the waiting lobby */
    public void handleJoin(Player player) {
        if (this.teamSize <= 1) {
            return;
        }
        UUID uniqueId = player.getUniqueId();
        Tasks.async(() -> CrimxAPI.get().parties().getParty(uniqueId), party -> {
            if (party != null && party.size() > 1 && player.isOnline()) {
                this.assign(player, party);
            }
        });
    }

    private void assign(Player player, Party party) {
        if (!this.handler.isKnown(player) || this.handler.getTeam(player) != null || this.handler.isLocked()) {
            return;
        }

        T partyTeam = this.findPartyTeam(party, player);
        T target;
        if (partyTeam != null) {
            if (partyTeam.isFull()) {
                player.sendMessage(Messages.error(Prefix.PARTY, "Im Team deiner Party ist kein Platz mehr, wähle selbst ein Team"));
                return;
            }
            target = partyTeam;
        } else {
            // first member of the party on this server: a team with room for everybody, else the emptiest
            int partySize = Math.min(party.size(), this.teamSize);
            List<T> teams = this.handler.getTeams();
            target = teams.stream().filter(team -> freeSlots(team) >= partySize).findFirst()
                    .orElseGet(() -> teams.stream().filter(team -> !team.isFull())
                            .max(Comparator.comparingInt(PartyTeams::freeSlots)).orElse(null));
            if (target == null) {
                player.sendMessage(Messages.error(Prefix.PARTY, "Es ist kein Team mehr frei"));
                return;
            }
            if (freeSlots(target) < partySize) {
                player.sendMessage(Messages.error(Prefix.PARTY, "Kein Team hat genug Platz für deine ganze Party"));
            }
        }

        this.handler.setTeam(player, target);
        player.sendMessage(Messages.info(Prefix.PARTY, "Du bist mit deiner Party in ", target.getDisplayName()));
    }

    // the team of the leader wins over the teams of other members
    private @Nullable T findPartyTeam(Party party, Player self) {
        T found = null;
        for (UUID member : party.members()) {
            Player online = Bukkit.getPlayer(member);
            if (online == null || online == self) {
                continue;
            }
            T team = this.handler.getTeam(online);
            if (team == null) {
                continue;
            }
            if (party.isLeader(member)) {
                return team;
            }
            if (found == null) {
                found = team;
            }
        }
        return found;
    }

    private static int freeSlots(SelectableTeam team) {
        return team.getMaxPlayers() - team.getMembers().size();
    }
}
