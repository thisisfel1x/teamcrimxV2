package de.fel1x.teamcrimx.bingo.inventory;

import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.bingo.game.BingoPlayer;
import de.fel1x.teamcrimx.bingo.item.BingoCard;
import de.fel1x.teamcrimx.bingo.item.BingoDifficulty;
import de.fel1x.teamcrimx.bingo.item.BingoItem;
import de.fel1x.teamcrimx.bingo.scenario.Scenario;
import de.fel1x.teamcrimx.bingo.settings.Setting;
import de.fel1x.teamcrimx.bingo.team.BingoTeam;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import dev.triumphteam.gui.components.GuiType;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * All inventories of Bingo. Team selection, voting, settings and events exist once for all
 * players and only the slots that changed are redrawn.
 */
public final class Inventories {

    private static final ItemStack FILLER = new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE)
            .setName(Component.empty()).toItemStack();
    private static final int[] DIFFICULTY_COLUMNS = {3, 5, 7};

    private final Bingo bingo;
    private final Gui teamSelector;
    private final Gui voting;
    private final Gui settings;
    private final Gui scenarios;

    public Inventories(Bingo bingo) {
        this.bingo = bingo;

        int teamRows = Math.max(1, (bingo.getGame().getTeams().size() + 8) / 9);
        this.teamSelector = Gui.gui().title(Component.text("● Wähle dein Team")).rows(teamRows).disableAllInteractions().create();
        for (BingoTeam team : bingo.getGame().getTeams()) {
            this.updateTeam(team);
        }

        this.voting = Gui.gui().title(Component.text("● Schwierigkeit")).rows(3).disableAllInteractions().create();
        this.voting.getFiller().fill(new GuiItem(FILLER));
        for (BingoDifficulty difficulty : BingoDifficulty.values()) {
            this.updateVote(difficulty);
        }
        this.updateForced();

        this.settings = Gui.gui().title(Component.text("● Einstellungen")).rows(3).disableAllInteractions().create();
        this.settings.getFiller().fill(new GuiItem(FILLER));
        for (Setting setting : Setting.values()) {
            this.updateSetting(setting);
        }

        this.scenarios = Gui.gui().title(Component.text("● Events")).rows(3).disableAllInteractions().create();
        this.scenarios.getFiller().fill(new GuiItem(FILLER));
        for (Scenario scenario : Scenario.values()) {
            this.updateScenario(scenario);
        }
    }

    // ---------------------------------------------------------------- teams

    public void openTeamSelector(Player player) {
        this.teamSelector.open(player);
    }

    public void updateTeam(BingoTeam team) {
        List<Component> lore = new ArrayList<>();
        lore.add(Component.empty());
        for (int i = 0; i < team.getMaxPlayers(); i++) {
            Component member = i < team.getMembers().size() ? team.getMembers().get(i).displayName()
                    : Component.text("-", NamedTextColor.DARK_GRAY);
            lore.add(Messages.join(NamedTextColor.GRAY, "» ", member));
        }
        lore.add(Component.empty());
        lore.add(Messages.join(NamedTextColor.GRAY, "Klicke, um ", team.getDisplayName(), " beizutreten"));

        ItemStack item = new ItemBuilder(Material.LEATHER_BOOTS)
                .setLeatherArmorColor(team.getColor().getBukkitColor())
                .setName(Messages.join(NamedTextColor.GRAY, team.getDisplayName(),
                        " (" + team.getMembers().size() + "/" + team.getMaxPlayers() + ")"))
                .setLore(lore).addFlags(org.bukkit.inventory.ItemFlag.HIDE_DYE).toItemStack();

        this.teamSelector.updateItem(team.getId(), new GuiItem(item, event -> {
            if (event.getWhoClicked() instanceof Player player) {
                this.joinTeam(player, team);
            }
        }));
    }

    private void joinTeam(Player player, BingoTeam team) {
        player.closeInventory();
        BingoPlayer bingoPlayer = this.bingo.getPlayer(player);
        if (bingoPlayer == null || this.bingo.isLocked()) {
            player.sendMessage(Messages.error(Prefix.BINGO, "Du kannst dein Team nicht mehr wechseln"));
            return;
        }
        if (bingoPlayer.getTeam() == team) {
            player.sendMessage(Messages.error(Prefix.BINGO, "Du bist bereits in diesem Team"));
            return;
        }
        if (team.isFull()) {
            player.sendMessage(Messages.error(Prefix.BINGO, "Dieses Team ist bereits voll"));
            return;
        }

        BingoTeam previous = bingoPlayer.getTeam();
        bingoPlayer.setTeam(team);
        if (previous != null) {
            this.updateTeam(previous);
        }
        this.updateTeam(team);
        this.bingo.getScoreboardHandler().setTeam(player, team);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
        player.sendMessage(Messages.info(Prefix.BINGO, "Du bist nun in ", team.getDisplayName()));
    }

    // ---------------------------------------------------------------- voting

    public void openVoting(Player player) {
        this.voting.open(player);
    }

    private void updateVote(BingoDifficulty difficulty) {
        ItemStack item = new ItemBuilder(difficulty.getIcon())
                .setName(Messages.itemName(difficulty.getDisplayName(), difficulty.getColor()))
                .setLore(Component.empty(), Messages.join(NamedTextColor.GRAY, "Stimmen", Prefix.SEPARATOR,
                        Messages.text(this.bingo.getVoting().getVotes(difficulty), NamedTextColor.GREEN)))
                .toItemStack();
        this.voting.updateItem(2, DIFFICULTY_COLUMNS[difficulty.ordinal()], new GuiItem(item, event -> {
            if (event.getWhoClicked() instanceof Player player) {
                player.closeInventory();
                if (this.bingo.isLocked()) {
                    player.sendMessage(Messages.error(Prefix.BINGO, "Du kannst nicht mehr abstimmen"));
                    return;
                }
                BingoDifficulty previous = this.bingo.getVoting().getVote(player.getUniqueId());
                this.bingo.getVoting().vote(player.getUniqueId(), difficulty);
                if (previous != null) {
                    this.updateVote(previous);
                }
                this.updateVote(difficulty);
                player.sendMessage(Messages.info(Prefix.BINGO, "Du hast für ",
                        Messages.text(difficulty.getDisplayName(), difficulty.getColor()), " gestimmt"));
            }
        }));
    }

    /**
     * Removes the vote of a player who left.
     */
    public void removeVote(Player player) {
        BingoDifficulty vote = this.bingo.getVoting().getVote(player.getUniqueId());
        this.bingo.getVoting().remove(player.getUniqueId());
        if (vote != null) {
            this.updateVote(vote);
        }
    }

    private void updateForced() {
        BingoDifficulty forced = this.bingo.getVoting().getForced();
        ItemStack item = new ItemBuilder(forced != null ? forced.getIcon() : Material.BARRIER)
                .setName(Messages.itemName("Schwierigkeit festlegen", NamedTextColor.RED))
                .setLore(Component.empty(), Messages.join(NamedTextColor.GRAY, "Aktuell", Prefix.SEPARATOR,
                        forced != null ? Messages.text(forced.getDisplayName(), forced.getColor())
                                : Messages.text("Abstimmung", NamedTextColor.YELLOW)))
                .toItemStack();
        this.voting.updateItem(3, 9, new GuiItem(item, event -> {
            if (event.getWhoClicked() instanceof Player player && player.hasPermission("bingo.force") && !this.bingo.isLocked()) {
                this.bingo.getVoting().cycleForced();
                this.updateForced();
            }
        }));
    }

    // ---------------------------------------------------------------- settings

    public void openSettings(Player player) {
        this.settings.open(player);
    }

    private void updateSetting(Setting setting) {
        boolean enabled = this.bingo.getSettings().isEnabled(setting);
        List<Component> lore = new ArrayList<>(List.of(Component.empty(), Messages.item(setting.getDescription(), NamedTextColor.GRAY),
                Component.empty(), Messages.join(NamedTextColor.GRAY, Messages.hl("Linksklick"), " zum Umschalten")));
        if (setting == Setting.EVENTS) {
            lore.add(Messages.join(NamedTextColor.GRAY, Messages.hl("Rechtsklick"), " um Events auszuwählen"));
        }

        ItemStack item = new ItemBuilder(setting.getIcon())
                .setName(toggleName(setting.getDisplayName(), enabled))
                .setLore(lore).addGlow(enabled).addFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES).toItemStack();

        this.settings.updateItem(2, 1 + setting.ordinal(), new GuiItem(item, event -> {
            if (!(event.getWhoClicked() instanceof Player player) || !player.hasPermission("bingo.settings")) {
                return;
            }
            if (setting == Setting.EVENTS && event.isRightClick()) {
                this.scenarios.open(player);
                return;
            }
            if (this.bingo.isLocked()) {
                player.sendMessage(Messages.error(Prefix.BINGO, "Die Einstellungen können nicht mehr geändert werden"));
                return;
            }
            this.bingo.getSettings().toggle(setting);
            this.updateSetting(setting);
        }));
    }

    private void updateScenario(Scenario scenario) {
        boolean enabled = this.bingo.getSettings().isEnabled(scenario);
        ItemStack item = new ItemBuilder(scenario.getIcon())
                .setName(toggleName(scenario.getDisplayName(), enabled))
                .setLore(Component.empty(), Messages.item(scenario.getDescription(), NamedTextColor.GRAY))
                .addGlow(enabled).addFlags(org.bukkit.inventory.ItemFlag.HIDE_ADDITIONAL_TOOLTIP).toItemStack();
        this.scenarios.updateItem(2, 3 + scenario.ordinal(), new GuiItem(item, event -> {
            if (event.getWhoClicked() instanceof Player player && player.hasPermission("bingo.settings") && !this.bingo.isLocked()) {
                this.bingo.getSettings().toggle(scenario);
                this.updateScenario(scenario);
            }
        }));
    }

    // ---------------------------------------------------------------- card

    /**
     * The card as inventory (same content as the map, for players who prefer a list).
     */
    public void openItems(Player player) {
        BingoCard card = this.bingo.getGame().getCard();
        if (card == null) {
            player.sendMessage(Messages.error(Prefix.BINGO, "Die Items werden kurz vor dem Start ausgewählt"));
            return;
        }
        BingoPlayer bingoPlayer = this.bingo.getPlayer(player);
        BingoTeam team = bingoPlayer != null ? bingoPlayer.getTeam() : null;

        Gui gui = Gui.gui(GuiType.DISPENSER).title(Component.text("● Bingo-Karte")).disableAllInteractions().create();
        for (int index = 0; index < BingoCard.SIZE; index++) {
            BingoItem item = card.get(index);
            boolean found = team != null && team.hasFound(index);
            gui.setItem(index, new GuiItem(new ItemBuilder(item.material())
                    .setName(Component.text().append(Component.translatable(item.material().translationKey(),
                            found ? NamedTextColor.GREEN : NamedTextColor.YELLOW)).build())
                    .setLore(Component.empty(),
                            Messages.join(NamedTextColor.GRAY, "Schwierigkeit", Prefix.SEPARATOR,
                                    Messages.text(item.difficulty().getDisplayName(), item.difficulty().getColor())),
                            found ? Messages.item("Gefunden", NamedTextColor.GREEN) : Messages.item("Noch nicht gefunden", NamedTextColor.RED))
                    .addGlow(found).toItemStack()));
        }
        gui.open(player);
    }

    /**
     * Lets players with permission replace items of the card before the round starts.
     */
    public void openSkip(Player player) {
        BingoCard card = this.bingo.getGame().getCard();
        if (card == null) {
            player.sendMessage(Messages.error(Prefix.BINGO, "Die Items wurden noch nicht ausgewählt"));
            return;
        }
        Gui gui = Gui.gui(GuiType.DISPENSER).title(Component.text("● Items austauschen")).disableAllInteractions().create();
        for (int index = 0; index < BingoCard.SIZE; index++) {
            this.setSkipItem(gui, card, index);
        }
        gui.open(player);
    }

    private void setSkipItem(Gui gui, BingoCard card, int index) {
        BingoItem item = card.get(index);
        gui.updateItem(index, new GuiItem(new ItemBuilder(item.material())
                .setLore(Component.empty(), Messages.join(NamedTextColor.GRAY, Messages.hl("Klicke"), " zum Austauschen"))
                .toItemStack(), event -> {
            if (this.bingo.getGamestate() != de.fel1x.teamcrimx.bingo.game.Gamestate.PREGAME) {
                event.getWhoClicked().closeInventory();
                return;
            }
            card.reroll(index);
            this.bingo.getCardMaps().setCard(card);
            this.setSkipItem(gui, card, index);
        }));
    }

    // ---------------------------------------------------------------- helper

    private static Component toggleName(String name, boolean enabled) {
        return Component.text().append(Prefix.BULLET).append(Component.text(name, NamedTextColor.YELLOW)).append(Prefix.SEPARATOR)
                .append(Component.text(enabled ? "aktiviert" : "deaktiviert", enabled ? NamedTextColor.GREEN : NamedTextColor.RED))
                .build();
    }
}
