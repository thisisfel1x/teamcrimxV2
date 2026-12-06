package de.fel1x.teamcrimx.mlgwars.inventories;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.GameType;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types.HalloweenGameType;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types.SoloGameType;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types.TntMadnessGameType;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types.Tournament;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types.TournamentTntMadnessGameType;
import de.fel1x.teamcrimx.mlgwars.timer.LobbyTimer;
import de.fel1x.teamcrimx.mlgwars.utils.MlgTextures;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;

/**
 * Vote for the mode of a solo round. One inventory for all players; a vote only rewrites the
 * two icons whose counter changed.
 */
public class GameTypeVoteInventory {

    private final MlgWarsMatch match;
    private final List<ImplementedMode> votableModes;
    private final Map<ImplementedMode, Set<UUID>> votes = new EnumMap<>(ImplementedMode.class);
    private final Gui gui;

    public GameTypeVoteInventory(MlgWarsMatch match) {
        this.match = match;
        this.votableModes = Arrays.stream(ImplementedMode.values()).filter(ImplementedMode::isVotable).toList();
        this.gui = Gui.gui().title(Component.text("● Spielmodus")).rows(1).disableAllInteractions().create();

        for (int slot = 0; slot < this.votableModes.size(); slot++) {
            ImplementedMode mode = this.votableModes.get(slot);
            this.votes.put(mode, new HashSet<>());
            this.gui.setItem(slot, new GuiItem(this.icon(mode), event -> {
                if (event.getWhoClicked() instanceof Player player) {
                    this.vote(player, mode);
                }
            }));
        }
    }

    public void open(Player player) {
        this.gui.open(player);
    }

    private void vote(Player player, ImplementedMode mode) {
        player.closeInventory();
        if (!this.match.getGamestateHandler().isLobbyPhase() || this.match.getLobbyCountdown() <= LobbyTimer.LOCK_SECONDS) {
            player.sendMessage(Messages.error(Prefix.MLGWARS, "Du kannst nicht mehr abstimmen"));
            return;
        }

        this.quit(player);
        this.votes.get(mode).add(player.getUniqueId());
        this.redraw(mode);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
        player.sendMessage(Messages.info(Prefix.MLGWARS, "Du hast für ", mode.getDisplayName(), " gestimmt"));
    }

    /**
     * Removes the vote of a player.
     */
    public void quit(Player player) {
        for (ImplementedMode mode : this.votableModes) {
            if (this.votes.get(mode).remove(player.getUniqueId())) {
                this.redraw(mode);
            }
        }
    }

    /**
     * @return the mode with the most votes (random among ties), {@link ImplementedMode#NORMAL} without votes
     */
    public ImplementedMode calculateMode() {
        int highest = this.votableModes.stream().mapToInt(mode -> this.votes.get(mode).size()).max().orElse(0);
        if (highest == 0) {
            return ImplementedMode.NORMAL;
        }
        List<ImplementedMode> winners = new ArrayList<>(this.votableModes);
        winners.removeIf(mode -> this.votes.get(mode).size() != highest);
        return winners.get(ThreadLocalRandom.current().nextInt(winners.size()));
    }

    private void redraw(ImplementedMode mode) {
        this.gui.updateItem(this.votableModes.indexOf(mode), this.icon(mode));
    }

    private ItemStack icon(ImplementedMode mode) {
        Set<UUID> voters = this.votes.get(mode);
        return ItemBuilder.skull(mode.texture)
                .setName(mode.getDisplayName())
                .setLore(Messages.join(NamedTextColor.GRAY, "Stimmen: ",
                        Messages.text(voters != null ? voters.size() : 0, NamedTextColor.AQUA)))
                .toItemStack();
    }

    public enum ImplementedMode {
        NORMAL("Normal", NamedTextColor.YELLOW, MlgTextures.MODE_NORMAL, true, SoloGameType::new),
        TNT_MADNESS("TNT-Wahnsinn", TextColor.color(0x7F3060), MlgTextures.MODE_TNT, true, TntMadnessGameType::new),
        HALLOWEEN("Halloween", TextColor.color(0xFF7E24), MlgTextures.MODE_HALLOWEEN, true, HalloweenGameType::new),
        TOURNAMENT("Turnier", TextColor.color(0x32B8E7), MlgTextures.MODE_TOURNAMENT, false, Tournament::new),
        TOURNAMENT_TNT("Turnier (TNT-Wahnsinn)", TextColor.color(0x32B8E7), MlgTextures.MODE_TNT, false,
                TournamentTntMadnessGameType::new);

        private final Component displayName;
        private final String texture;
        private final boolean votable;
        private final Function<MlgWarsMatch, GameType> factory;

        ImplementedMode(String name, TextColor color, String texture, boolean votable, Function<MlgWarsMatch, GameType> factory) {
            this.displayName = Messages.item(name, color);
            this.texture = texture;
            this.votable = votable;
            this.factory = factory;
        }

        public Component getDisplayName() {
            return this.displayName;
        }

        public boolean isVotable() {
            return this.votable;
        }

        public GameType create(MlgWarsMatch match) {
            return this.factory.apply(match);
        }
    }
}
