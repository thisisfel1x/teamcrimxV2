package de.fel1x.teamcrimx.forceitembattle.inventory;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.game.team.TeamSelectorGui;
import de.fel1x.teamcrimx.crimxpaper.game.vote.Voting;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.forceitembattle.ForceItemBattle;
import de.fel1x.teamcrimx.forceitembattle.game.FibPlayer;
import de.fel1x.teamcrimx.forceitembattle.settings.Setting;
import de.fel1x.teamcrimx.forceitembattle.team.FibTeam;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * All inventories of ForceItemBattle. Team selection, voting and settings exist once for all players and only
 * the slots that changed are redrawn; the recipe view is built per request.
 */
public final class Inventories {

    private static final ItemStack FILLER = new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE)
            .setName(Component.empty()).toItemStack();
    private static final int[] CRAFTING_SLOTS = {11, 12, 13, 20, 21, 22, 29, 30, 31};

    private final ForceItemBattle plugin;
    private final TeamSelectorGui<FibTeam> teamSelector;
    private final Gui voting;
    private final Gui settings;

    public Inventories(ForceItemBattle plugin) {
        this.plugin = plugin;

        this.teamSelector = new TeamSelectorGui<>(Prefix.FORCE_ITEM_BATTLE, new TeamSelectorGui.Handler<>() {
            @Override
            public @Nullable FibTeam getTeam(Player player) {
                FibPlayer fibPlayer = plugin.getGame().get(player);
                return fibPlayer != null ? fibPlayer.getTeam() : null;
            }

            @Override
            public boolean isKnown(Player player) {
                return plugin.getGame().isPlaying(player);
            }

            @Override
            public boolean isLocked() {
                return plugin.isLocked();
            }

            @Override
            public void setTeam(Player player, FibTeam team) {
                // the selector redraws both teams itself
                FibPlayer fibPlayer = plugin.getGame().get(player);
                if (fibPlayer != null) {
                    fibPlayer.setTeam(team);
                    plugin.getScoreboardHandler().setTeam(player, team);
                }
            }
        }, plugin.getGame().getTeams());

        this.voting = Gui.gui().title(Component.text("● Spielzeit")).rows(3).disableAllInteractions().create();
        this.voting.getFiller().fill(new GuiItem(FILLER));
        plugin.getDurationVoting().getOptions().forEach(this::updateVote);
        this.updateForced();

        this.settings = Gui.gui().title(Component.text("● Einstellungen")).rows(3).disableAllInteractions().create();
        this.settings.getFiller().fill(new GuiItem(FILLER));
        for (Setting setting : Setting.values()) {
            this.updateSetting(setting);
        }
    }

    // ---------------------------------------------------------------- teams

    public void openTeamSelector(Player player) {
        this.teamSelector.open(player);
    }

    public void updateTeam(@Nullable FibTeam team) {
        this.teamSelector.update(team);
    }

    // ---------------------------------------------------------------- voting

    public void openVoting(Player player) {
        this.voting.open(player);
    }

    // the options are centered in the middle row
    private int column(Integer minutes) {
        List<Integer> options = this.plugin.getDurationVoting().getOptions();
        int first = 5 - Math.min(options.size(), 9) / 2;
        return Math.clamp(first + options.indexOf(minutes), 1, 9);
    }

    private void updateVote(Integer minutes) {
        Voting<Integer> voting = this.plugin.getDurationVoting();
        ItemStack item = new ItemBuilder(Material.CLOCK)
                .setName(Messages.itemName(minutes + " Minuten", NamedTextColor.YELLOW))
                .setLore(Component.empty(), Messages.join(NamedTextColor.GRAY, "Stimmen", Prefix.SEPARATOR,
                        Messages.text(voting.getVotes(minutes), NamedTextColor.GREEN)))
                .toItemStack();
        this.voting.updateItem(2, this.column(minutes), new GuiItem(item, event -> {
            if (!(event.getWhoClicked() instanceof Player player)) {
                return;
            }
            player.closeInventory();
            if (this.plugin.isLocked()) {
                player.sendMessage(Messages.error(Prefix.FORCE_ITEM_BATTLE, "Du kannst nicht mehr abstimmen"));
                return;
            }
            Integer previous = voting.vote(player.getUniqueId(), minutes);
            if (previous != null) {
                this.updateVote(previous);
            }
            this.updateVote(minutes);
            this.plugin.getScoreboardHandler().updateDuration();
            player.sendMessage(Messages.info(Prefix.FORCE_ITEM_BATTLE, "Du hast für ", Messages.hl(minutes + " Minuten"), " gestimmt"));
        }));
    }

    /**
     * Removes the vote of a player who left.
     */
    public void removeVote(Player player) {
        Integer vote = this.plugin.getDurationVoting().remove(player.getUniqueId());
        if (vote != null) {
            this.updateVote(vote);
            this.plugin.getScoreboardHandler().updateDuration();
        }
    }

    private void updateForced() {
        Integer forced = this.plugin.getDurationVoting().getForced();
        ItemStack item = new ItemBuilder(forced != null ? Material.CLOCK : Material.BARRIER)
                .setName(Messages.itemName("Spielzeit festlegen", NamedTextColor.RED))
                .setLore(Component.empty(), Messages.join(NamedTextColor.GRAY, "Aktuell", Prefix.SEPARATOR,
                        forced != null ? Messages.hl(forced + " Minuten") : Messages.text("Abstimmung", NamedTextColor.YELLOW)))
                .toItemStack();
        this.voting.updateItem(3, 9, new GuiItem(item, event -> {
            if (event.getWhoClicked() instanceof Player player && player.hasPermission("forceitembattle.force") && !this.plugin.isLocked()) {
                this.plugin.getDurationVoting().cycleForced();
                this.updateForced();
                this.plugin.getScoreboardHandler().updateDuration();
            }
        }));
    }

    // ---------------------------------------------------------------- settings

    public void openSettings(Player player) {
        this.settings.open(player);
    }

    private void updateSetting(Setting setting) {
        boolean enabled = this.plugin.getSettings().isEnabled(setting);
        ItemStack item = new ItemBuilder(setting.getIcon())
                .setName(Component.text().append(Prefix.BULLET).append(Component.text(setting.getDisplayName(), NamedTextColor.YELLOW))
                        .append(Prefix.SEPARATOR).append(Component.text(enabled ? "aktiviert" : "deaktiviert",
                                enabled ? NamedTextColor.GREEN : NamedTextColor.RED)).build())
                .setLore(Component.empty(), Messages.item(setting.getDescription(), NamedTextColor.GRAY),
                        Component.empty(), Messages.join(NamedTextColor.GRAY, Messages.hl("Klicke"), " zum Umschalten"))
                .addGlow(enabled).addFlags(ItemFlag.HIDE_ATTRIBUTES).toItemStack();

        // centered in the middle row
        int column = 5 - Setting.values().length / 2 + setting.ordinal();
        this.settings.updateItem(2, Math.clamp(column, 1, 9), new GuiItem(item, event -> {
            if (!(event.getWhoClicked() instanceof Player player) || !player.hasPermission("forceitembattle.settings")) {
                return;
            }
            if (this.plugin.isLocked()) {
                player.sendMessage(Messages.error(Prefix.FORCE_ITEM_BATTLE, "Die Einstellungen können nicht mehr geändert werden"));
                return;
            }
            this.plugin.getSettings().toggle(setting);
            this.updateSetting(setting);
        }));
    }

    // ---------------------------------------------------------------- recipe

    /**
     * Shows a crafting table recipe of the item.
     *
     * @return {@code false} if the item has no recipe that fits into a crafting table
     */
    public boolean openRecipe(Player player, Material material, List<Recipe> recipes) {
        Recipe recipe = recipes.stream()
                .filter(candidate -> candidate instanceof ShapedRecipe || candidate instanceof ShapelessRecipe)
                .findFirst().orElse(null);
        if (recipe == null) {
            return false;
        }

        Gui gui = Gui.gui().title(Component.text("● Rezept")).rows(6).disableAllInteractions().create();
        gui.getFiller().fill(new GuiItem(FILLER));
        for (int slot : CRAFTING_SLOTS) {
            gui.removeItem(slot);
        }
        gui.setItem(23, new GuiItem(new ItemBuilder(Material.ARROW).setName(Component.empty()).toItemStack()));
        gui.setItem(25, new GuiItem(new ItemStack(material)));

        if (recipe instanceof ShapedRecipe shaped) {
            Map<Character, RecipeChoice> choices = shaped.getChoiceMap();
            String[] shape = shaped.getShape();
            for (int row = 0; row < shape.length && row < 3; row++) {
                for (int column = 0; column < shape[row].length() && column < 3; column++) {
                    this.setIngredient(gui, CRAFTING_SLOTS[row * 3 + column], choices.get(shape[row].charAt(column)));
                }
            }
        } else if (recipe instanceof ShapelessRecipe shapeless) {
            List<RecipeChoice> choices = shapeless.getChoiceList();
            for (int i = 0; i < choices.size() && i < CRAFTING_SLOTS.length; i++) {
                this.setIngredient(gui, CRAFTING_SLOTS[i], choices.get(i));
            }
        }
        gui.open(player);
        return true;
    }

    // one representative item per ingredient, e.g. the first plank type for "any planks"
    private void setIngredient(Gui gui, int slot, @Nullable RecipeChoice choice) {
        ItemStack item = switch (choice) {
            case RecipeChoice.MaterialChoice materialChoice when !materialChoice.getChoices().isEmpty() ->
                    new ItemStack(materialChoice.getChoices().getFirst());
            case RecipeChoice.ExactChoice exactChoice when !exactChoice.getChoices().isEmpty() ->
                    exactChoice.getChoices().getFirst().clone();
            case null, default -> null;
        };
        if (item != null) {
            gui.setItem(slot, new GuiItem(item));
        }
    }
}
