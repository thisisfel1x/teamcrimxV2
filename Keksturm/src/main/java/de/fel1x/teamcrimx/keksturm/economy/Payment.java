package de.fel1x.teamcrimx.keksturm.economy;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/**
 * The payment rule: if the cookies in the inventory cover the whole price, they are used; otherwise
 * the whole price is taken from the team account. The two are never mixed.
 */
public final class Payment {

    public enum Result {
        INVENTORY,
        ACCOUNT,
        NOT_ENOUGH;

        public boolean isPaid() {
            return this != NOT_ENOUGH;
        }
    }

    private Payment() {
    }

    public static boolean canAfford(Player player, KtTeam team, int price) {
        return price <= 0 || CookieItems.countCookies(player) >= price || team.getAccount() >= price;
    }

    public static Result pay(Player player, KtTeam team, int price) {
        if (price <= 0) {
            return Result.INVENTORY;
        }
        if (CookieItems.countCookies(player) >= price) {
            CookieItems.removeCookies(player, price);
            return Result.INVENTORY;
        }
        if (team.withdraw(price)) {
            return Result.ACCOUNT;
        }
        return Result.NOT_ENOUGH;
    }

    /**
     * Pays and tells the player if it did not work.
     *
     * @return {@code true} if the price was paid
     */
    public static boolean payOrTell(Player player, KtTeam team, int price) {
        Result result = pay(player, team, price);
        if (!result.isPaid()) {
            player.sendMessage(Messages.error(Keksturm.PREFIX, "Du hast nicht genug Cookies ",
                    Messages.hl("(" + price + " benötigt)")));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return false;
        }
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1f, 1.2f);
        return true;
    }
}
