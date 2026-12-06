package de.fel1x.teamcrimx.bingo.game;

import de.fel1x.teamcrimx.bingo.BingoMatch;
import de.fel1x.teamcrimx.bingo.item.BingoCard;
import de.fel1x.teamcrimx.bingo.item.BingoItem;
import de.fel1x.teamcrimx.bingo.stats.BingoStats;
import de.fel1x.teamcrimx.bingo.team.BingoTeam;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.sound.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Finds out when a team of a match owns an item of the card. Instead of one listener per way to get an item
 * (pickup, crafting, buckets, furnaces, trading, ...) the inventories are checked: right after
 * anything changed and once per second as safety net.
 */
public final class ItemTracker {

    private static final Sound FOUND_SOUND = Sound.sound(org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, Sound.Source.PLAYER, 1f, 1.5f);

    private final BingoMatch match;
    private final Set<UUID> scheduled = new HashSet<>();

    public ItemTracker(BingoMatch match) {
        this.match = match;
    }

    /**
     * Checks the inventory of the player at the end of the tick (the event that triggered it may
     * not have moved the item yet). Several calls within one tick result in one check.
     */
    public void schedule(Player player) {
        if (this.scheduled.add(player.getUniqueId())) {
            this.match.tasks().run(() -> {
                this.scheduled.remove(player.getUniqueId());
                this.check(player);
            });
        }
    }

    public void checkAll() {
        for (Player player : this.match.getGame().getPlayers()) {
            this.check(player);
        }
    }

    public void check(Player player) {
        BingoGame game = this.match.getGame();
        BingoCard card = game.getCard();
        BingoPlayer bingoPlayer = game.get(player);
        if (card == null || bingoPlayer == null || bingoPlayer.getTeam() == null || !player.isOnline()
                || !game.isPlaying(player) || !this.match.contains(player) || !this.match.getGamestate().isRunning()) {
            return;
        }

        BingoTeam team = bingoPlayer.getTeam();
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null) {
                this.found(bingoPlayer, team, card, card.indexOf(item.getType()));
            }
        }
        this.found(bingoPlayer, team, card, card.indexOf(player.getItemOnCursor().getType()));
        bingoPlayer.getRecentlyCrafted().clear();
    }

    private void found(BingoPlayer bingoPlayer, BingoTeam team, BingoCard card, int index) {
        if (index < 0 || !team.markFound(index)) {
            return;
        }
        Player player = bingoPlayer.getPlayer();
        BingoItem item = card.get(index);

        boolean crafted = bingoPlayer.getRecentlyCrafted().contains(item.material());
        UUID uniqueId = player.getUniqueId();
        Tasks.async(() -> this.match.getPlugin().getStatsService().increment(uniqueId,
                crafted ? BingoStats.ITEMS_CRAFTED : BingoStats.ITEMS_PICKED_UP));

        this.match.broadcast(Messages.info(Prefix.BINGO, player.displayName(), Component.text(" (", NamedTextColor.DARK_GRAY),
                team.getShortName(), Component.text(")", NamedTextColor.DARK_GRAY), " hat ",
                Component.translatable(item.material().translationKey(), NamedTextColor.YELLOW), " gefunden ",
                Component.text("(" + team.getFoundCount() + "/" + BingoCard.SIZE + ")", NamedTextColor.DARK_GRAY)));
        this.match.teamAudience(team).playSound(FOUND_SOUND, Sound.Emitter.self());

        this.match.onItemFound(team);
    }
}
