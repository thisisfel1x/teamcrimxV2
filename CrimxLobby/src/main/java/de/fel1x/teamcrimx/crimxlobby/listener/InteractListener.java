package de.fel1x.teamcrimx.crimxlobby.listener;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import de.fel1x.teamcrimx.crimxlobby.player.LobbyPlayerManager;
import de.fel1x.teamcrimx.crimxpaper.nick.NickManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Hotbar items and clicks on players / the dealer.
 */
public class InteractListener implements Listener {

    private static final Component DEALER_PREFIX = Prefix.of("Dealer", TextColor.color(0x8803FC));
    private static final int DEALER_MAX_CLICKS = 10;
    private static final long DEALER_TIMEOUT_MILLIS = 15_000L;

    private static final String[] DEALER_MESSAGES = {
            "Sein oder nicht sein, dass ist hier die Frage",
            "Was du mir sagst, das vergesse ich. Was du mir zeigst, daran erinnere ich mich. Was du mich tun lässt, das verstehe ich.",
            "Gläubiger haben ein besseres Gedächtnis als Schuldner",
            "Für die Welt bist du irgendjemand, aber für irgendjemand bist du die Welt.",
            "Freundschaft ist wie Geld, leichter gewonnen als erhalten",
            "Wer einen Fehler gemacht hat und ihn nicht korrigiert, begeht einen Zweiten.",
            "Lernen, ohne zu denken, ist eitel; denken, ohne zu lernen, gefährlich",
            "Es ist besser, ein einziges kleines Licht anzuzünden, als die Dunkelheit zu verfluchen",
            "Was nennen die Menschen am liebsten dumm? Das Gescheite, das sie nicht verstehen",
            "Das Wort „Vegetarier“ kommt aus dem Sanskrit und bedeutet “zu blöd zum Jagen“.",
            "Lieber locker vom Hocker, als hektisch über'n Ecktisch!",
            "Wenn eine Frau wütend ist, nimm sie in den Arm.",
            "Wenn das auch nicht hilft, halte Abstand und wirf ihr Schokolade zu.",
            "Das Problem will ich nicht, zeig mir das Nächste!",
            "Ich schlafe im Sommer mit offenem Fenster. 1832 Mücken gefällt das.",
            "Ich spreche drei Sprachen: ironisch, sarkastisch und zweideutig.",
            "Suche neuen Schutzengel. Meiner ist mit den Nerven am Ende.",
            "Niemand ist so uninteressant wie ein Mensch ohne Interesse.",
            "Zickezacke, Hühnerkacke, hoi, hoi, hoi!",
            "Im Wonnemonat Mai, da brat' ich mir ein Ei!",
            "Nachts ist es kälter als draußen.",
            "Wenn der Hahn kräht auf dem Mist, wird das Wetter besser oder es bleibt, wie es ist.",
            "Der frühe Vogel kann mich mal.",
            "Arbeit hat noch niemanden umgebracht, aber ich will kein Risiko eingehen.",
            "Auch ein Traumjob berechtigt nicht zum Schlaf während der Arbeitszeit.",
            "Verrückte Leute wissen nicht, dass sie verrückt sind, aber ich weiß, dass ich verrückt bin. Das bedeutet, dass ich nicht verrückt bin. Ist das nicht verrückt?",
            "Jeder Mensch hat ein Recht auf meine eigene Meinung!",
            "Noch 361 Tage bis Weihnachten und überall hängt schon der Weihnachtsschmuck. Manche Leute übertreiben es echt!",
            "Dass ich in Englisch träume, stört mich nicht, aber mich nerven die deutschen Untertitel!",
            "Nichts ist unmöglich? Dann schlag mal `ne Drehtür zu!",
            "Die Summe der Intelligenz auf unserem Planeten ist konstant, aber die Bevölkerung wächst."
    };

    private final CrimxLobby plugin;
    /** clicks on the dealer per player: [count, blocked until] */
    private final Map<UUID, long[]> dealerClicks = new HashMap<>();

    public InteractListener(CrimxLobby plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void on(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (!event.getAction().isRightClick() || event.getHand() != EquipmentSlot.HAND || !event.hasItem()
                || this.plugin.getPlayers().isBuilding(player)) {
            return;
        }

        int slot = player.getInventory().getHeldItemSlot();
        boolean nick = player.hasPermission(NickManager.PERMISSION);

        switch (slot) {
            case LobbyPlayerManager.SLOT_NAVIGATOR -> this.plugin.getNavigator().open(player);
            case LobbyPlayerManager.SLOT_HIDER -> this.plugin.getPlayers().cycleHiderState(player);
            case LobbyPlayerManager.SLOT_COSMETICS -> this.plugin.getCosmeticInventory().openOwned(player);
            case LobbyPlayerManager.SLOT_SWITCHER -> this.plugin.getLobbySwitcher().open(player);
            case LobbyPlayerManager.SLOT_PROFILE -> this.plugin.getProfile().openFriends(player);
            case LobbyPlayerManager.SLOT_QUEUE -> {
                if (!this.plugin.getQuickJoin().isWaiting(player)) {
                    return;
                }
                this.plugin.getQuickJoin().leave(player);
            }
            case LobbyPlayerManager.SLOT_NICK -> {
                if (!nick) {
                    return; // slot 4 holds the gadget of players without the nick permission
                }
                this.plugin.getPlayers().toggleNick(player);
            }
            default -> {
                return; // gadgets and the duel item handle themselves
            }
        }
        event.setCancelled(true);
    }

    @EventHandler
    public void on(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND || this.plugin.getPlayers().isBuilding(player)) {
            return;
        }
        event.setCancelled(true);

        if (event.getRightClicked() instanceof Player target
                && player.getInventory().getHeldItemSlot() == LobbyPlayerManager.SLOT_DUEL) {
            this.plugin.getConnectFour().invite(player, target);
        } else if (this.plugin.getNpcs().isDealer(event.getRightClicked())) {
            this.talkToDealer(player);
        }
    }

    private void talkToDealer(Player player) {
        long now = System.currentTimeMillis();
        long[] clicks = this.dealerClicks.computeIfAbsent(player.getUniqueId(), key -> new long[2]);

        if (clicks[1] > now) {
            return;
        }
        if (clicks[1] != 0) {
            clicks[0] = 0;
            clicks[1] = 0;
        }

        if (++clicks[0] > DEALER_MAX_CLICKS) {
            clicks[1] = now + DEALER_TIMEOUT_MILLIS;
            player.sendMessage(Messages.error(DEALER_PREFIX, "Jetzt reichts du Knecht"));
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 0.5f, 0.75f);
            return;
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        player.sendMessage(Messages.info(DEALER_PREFIX, DEALER_MESSAGES[random.nextInt(DEALER_MESSAGES.length)]));
        player.playSound(player.getLocation(),
                random.nextBoolean() ? Sound.ENTITY_VILLAGER_YES : Sound.ENTITY_VILLAGER_NO, 1f, 1f);
    }

    @EventHandler
    public void on(PlayerQuitEvent event) {
        this.dealerClicks.remove(event.getPlayer().getUniqueId());
    }
}
