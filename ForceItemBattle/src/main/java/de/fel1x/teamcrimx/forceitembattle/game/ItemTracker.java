package de.fel1x.teamcrimx.forceitembattle.game;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.forceitembattle.ForceItemBattle;
import de.fel1x.teamcrimx.forceitembattle.stats.FibStats;
import de.fel1x.teamcrimx.forceitembattle.team.FibTeam;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Finds out when a team owns its current item and advances it to the next one. Instead of one listener per way to
 * get an item (pickup, crafting, buckets, furnaces, trading, ...) the inventories are checked: right after anything
 * changed and once per second as safety net. Also handles the jokers.
 */
public final class ItemTracker {

    /**
     * Upper bound of items a team can complete within one check, in case several upcoming items are already in
     * the inventory
     */
    private static final int MAX_CHAIN = 10;

    private final ForceItemBattle plugin;
    private final Set<UUID> scheduled = new HashSet<>();

    public ItemTracker(ForceItemBattle plugin) {
        this.plugin = plugin;
    }

    /**
     * Checks the team of the player at the end of the tick (the event that triggered it may not have moved the
     * item yet). Several calls within one tick result in one check.
     */
    public void schedule(Player player) {
        if (this.scheduled.add(player.getUniqueId())) {
            Bukkit.getScheduler().runTask(this.plugin, () -> {
                this.scheduled.remove(player.getUniqueId());
                FibPlayer fibPlayer = this.plugin.getGame().get(player);
                if (fibPlayer != null && !fibPlayer.isSpectator() && fibPlayer.getTeam() != null) {
                    this.check(fibPlayer.getTeam());
                }
            });
        }
    }

    public void checkAll() {
        for (FibTeam team : this.plugin.getGame().getActiveTeams()) {
            this.check(team);
        }
    }

    public void check(FibTeam team) {
        if (this.plugin.getGamestate() != Gamestate.INGAME) {
            return;
        }
        for (int i = 0; i < MAX_CHAIN; i++) {
            Material target = team.getCurrentItem();
            if (target == null || team.getMembers().stream().noneMatch(member -> hasItem(member, target))) {
                return;
            }
            this.complete(team, team.complete(false));
        }
    }

    private static boolean hasItem(Player player, Material material) {
        // getContents() includes armor and off hand
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.getType() == material) {
                return true;
            }
        }
        return player.getItemOnCursor().getType() == material;
    }

    private void complete(FibTeam team, Material found) {
        Material next = team.getCurrentItem();
        Component message = next != null
                ? Messages.info(Prefix.FORCE_ITEM_BATTLE, Component.translatable(found.translationKey(), NamedTextColor.GREEN),
                " gefunden, nächstes Item: ", Component.translatable(next.translationKey(), NamedTextColor.YELLOW))
                : Messages.success(Prefix.FORCE_ITEM_BATTLE, "Dein Team hat alle Items gefunden");
        for (Player member : team.getMembers()) {
            member.sendMessage(message);
            member.playSound(member.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.5f);
        }
        this.plugin.updateTeamDisplay(team);
    }

    /**
     * Skips the current item of the team. The skipped item is given to the player.
     *
     * @param joker the joker stack in the hand of the player, one joker is consumed
     * @return {@code true} if a joker was used
     */
    public boolean useJoker(Player player, ItemStack joker) {
        FibPlayer fibPlayer = this.plugin.getGame().get(player);
        FibTeam team = fibPlayer != null && !fibPlayer.isSpectator() ? fibPlayer.getTeam() : null;
        if (team == null || this.plugin.getGamestate() != Gamestate.INGAME || team.getCurrentItem() == null) {
            return false;
        }

        joker.setAmount(joker.getAmount() - 1);
        Material skipped = team.complete(true);
        if (skipped == null) {
            return false;
        }
        player.getInventory().addItem(new ItemStack(skipped)).values()
                .forEach(leftover -> player.getWorld().dropItemNaturally(player.getLocation(), leftover));

        Material next = team.getCurrentItem();
        Component used = Messages.info(Prefix.FORCE_ITEM_BATTLE, player.displayName(), " hat einen Joker für ",
                Component.translatable(skipped.translationKey(), NamedTextColor.YELLOW), " eingesetzt");
        for (Player member : team.getMembers()) {
            member.sendMessage(used);
            if (next != null) {
                member.sendMessage(Messages.info(Prefix.FORCE_ITEM_BATTLE, "Nächstes Item: ",
                        Component.translatable(next.translationKey(), NamedTextColor.YELLOW)));
            }
            member.playSound(member.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
        }

        UUID uniqueId = player.getUniqueId();
        Tasks.async(() -> this.plugin.getStatsService().increment(uniqueId, FibStats.JOKERS_USED));
        this.plugin.updateTeamDisplay(team);
        return true;
    }
}
