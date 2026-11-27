package de.fel1x.teamcrimx.bedwars.game;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.party.Party;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.UUID;

/**
 * Puts parties into one team. The party itself is moved by CrimxAPI (the members follow the leader
 * onto the server); here every arriving member joins the team of the members already there.
 * The first member picks a team with room for the whole party, otherwise the emptiest one.
 */
public final class PartyTeams {

    private final BedWars bedWars;

    public PartyTeams(BedWars bedWars) {
        this.bedWars = bedWars;
    }

    public void handleJoin(Player player) {
        if (this.bedWars.getMode().getTeamSize() <= 1) {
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
        BedWarsGame game = this.bedWars.getGame();
        BedWarsPlayer bedWarsPlayer = game.get(player);
        if (bedWarsPlayer == null || bedWarsPlayer.getTeam() != null || this.bedWars.isLocked()) {
            return;
        }

        BedWarsTeam partyTeam = this.findPartyTeam(game, party, player);
        BedWarsTeam target;
        if (partyTeam != null) {
            if (partyTeam.isFull()) {
                player.sendMessage(Messages.error(Prefix.PARTY, "Im Team deiner Party ist kein Platz mehr, wähle selbst ein Team"));
                return;
            }
            target = partyTeam;
        } else {
            // first member of the party on this server: a team with room for everybody, else the emptiest
            int partySize = Math.min(party.size(), this.bedWars.getMode().getTeamSize());
            target = game.getTeams().stream().filter(team -> team.getFreeSlots() >= partySize).findFirst()
                    .orElseGet(() -> game.getTeams().stream().filter(team -> !team.isFull())
                            .max(Comparator.comparingInt(BedWarsTeam::getFreeSlots)).orElse(null));
            if (target == null) {
                player.sendMessage(Messages.error(Prefix.PARTY, "Es ist kein Team mehr frei"));
                return;
            }
            if (target.getFreeSlots() < partySize) {
                player.sendMessage(Messages.error(Prefix.PARTY, "Kein Team hat genug Platz für deine ganze Party"));
            }
        }

        bedWarsPlayer.setTeam(target);
        this.bedWars.getTeamSelector().update(target);
        this.bedWars.getScoreboardHandler().setTeam(player, target);
        player.sendMessage(Messages.info(Prefix.PARTY, "Du bist mit deiner Party in ", target.getDisplayName()));
    }

    // the team of the leader wins over the teams of other members
    private @Nullable BedWarsTeam findPartyTeam(BedWarsGame game, Party party, Player self) {
        BedWarsTeam found = null;
        for (UUID member : party.members()) {
            Player online = Bukkit.getPlayer(member);
            if (online == null || online == self) {
                continue;
            }
            BedWarsPlayer other = game.get(online);
            if (other == null || other.getTeam() == null) {
                continue;
            }
            if (party.isLeader(member)) {
                return other.getTeam();
            }
            if (found == null) {
                found = other.getTeam();
            }
        }
        return found;
    }
}
