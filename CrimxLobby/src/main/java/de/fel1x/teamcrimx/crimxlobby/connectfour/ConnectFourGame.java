package de.fel1x.teamcrimx.crimxlobby.connectfour;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.concurrent.ThreadLocalRandom;

/**
 * One round of connect four between two players, played in a shared inventory.
 * Columns 1-7 are the board, column 8 is a separator and column 9 shows the status.
 */
public final class ConnectFourGame {

    private static final int ROWS = 6;
    private static final int COLUMNS = 7;

    private static final ItemStack FREE = new ItemBuilder(Material.WHITE_STAINED_GLASS_PANE)
            .setName(Messages.item("Freies Feld", NamedTextColor.WHITE)).toItemStack();
    private static final ItemStack RED = new ItemBuilder(Material.RED_STAINED_GLASS_PANE)
            .setName(Messages.item("Team Rot", NamedTextColor.RED)).toItemStack();
    private static final ItemStack BLUE = new ItemBuilder(Material.BLUE_STAINED_GLASS_PANE)
            .setName(Messages.item("Team Blau", NamedTextColor.BLUE)).toItemStack();
    private static final ItemStack SEPARATOR = new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE)
            .setName(Component.empty()).toItemStack();

    private final ConnectFourManager manager;
    private final Player red;
    private final Player blue;
    private final Gui gui;

    /** [row][column], row 0 is the top row. 0 = free, 1 = red, 2 = blue */
    private final int[][] board = new int[ROWS][COLUMNS];
    private Player currentTurn;
    private int moves;
    private boolean finished;

    ConnectFourGame(ConnectFourManager manager, Player red, Player blue) {
        this.manager = manager;
        this.red = red;
        this.blue = blue;
        this.currentTurn = ThreadLocalRandom.current().nextBoolean() ? red : blue;

        this.gui = Gui.gui().rows(ROWS).disableAllInteractions().title(Component.text()
                .append(Component.text("VierGewinnt ● ", NamedTextColor.DARK_GRAY))
                .append(red.displayName())
                .append(Component.text(" vs ", NamedTextColor.DARK_GRAY))
                .append(blue.displayName()).build()).create();

        for (int row = 1; row <= ROWS; row++) {
            this.gui.setItem(row, 8, new GuiItem(SEPARATOR));
            this.gui.setItem(row, 9, new GuiItem(SEPARATOR));
            for (int column = 1; column <= COLUMNS; column++) {
                int boardColumn = column - 1;
                this.gui.setItem(row, column, new GuiItem(FREE, event -> {
                    if (event.getWhoClicked() instanceof Player player) {
                        this.drop(player, boardColumn);
                    }
                }));
            }
        }

        this.gui.setItem(3, 9, new GuiItem(new ItemBuilder(Material.PLAYER_HEAD)
                .setSkullProfile(red.getPlayerProfile())
                .setName(Messages.join(NamedTextColor.RED, "Rot: ", red.displayName())).toItemStack()));
        this.gui.setItem(4, 9, new GuiItem(new ItemBuilder(Material.PLAYER_HEAD)
                .setSkullProfile(blue.getPlayerProfile())
                .setName(Messages.join(NamedTextColor.BLUE, "Blau: ", blue.displayName())).toItemStack()));
        this.gui.setItem(6, 9, new GuiItem(new ItemBuilder(Material.BARRIER)
                .setName(Messages.item("Aufgeben", NamedTextColor.RED)).toItemStack(), event -> {
            if (event.getWhoClicked() instanceof Player player) {
                this.finish(this.getOpponent(player), false);
            }
        }));

        // closing the inventory counts as giving up
        this.gui.setCloseGuiAction(event -> {
            if (!this.finished && event.getPlayer() instanceof Player player) {
                this.finish(this.getOpponent(player), false);
            }
        });
        this.updateTurnIndicator();
    }

    void start() {
        this.gui.open(this.red);
        this.gui.open(this.blue);
    }

    public boolean isPlaying(Player player) {
        return player.equals(this.red) || player.equals(this.blue);
    }

    public Player getOpponent(Player player) {
        return player.equals(this.red) ? this.blue : this.red;
    }

    private void drop(Player player, int column) {
        if (this.finished || !player.equals(this.currentTurn)) {
            return;
        }

        // the piece falls to the lowest free row of the column
        int row = ROWS - 1;
        while (row >= 0 && this.board[row][column] != 0) {
            row--;
        }
        if (row < 0) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1.25f);
            return;
        }

        int id = player.equals(this.red) ? 1 : 2;
        this.board[row][column] = id;
        this.moves++;
        this.gui.updateItem(row + 1, column + 1, id == 1 ? RED : BLUE);

        if (this.hasWon(id)) {
            this.finish(player, false);
        } else if (this.moves == ROWS * COLUMNS) {
            this.finish(player, true);
        } else {
            this.currentTurn = this.getOpponent(player);
            this.updateTurnIndicator();
        }
    }

    private void updateTurnIndicator() {
        boolean redTurn = this.currentTurn.equals(this.red);
        this.gui.updateItem(1, 9, new ItemBuilder(redTurn ? Material.RED_STAINED_GLASS_PANE : Material.BLUE_STAINED_GLASS_PANE)
                .setName(Messages.join(NamedTextColor.GRAY, "Team ",
                        Messages.text(redTurn ? "Rot" : "Blau", redTurn ? NamedTextColor.RED : NamedTextColor.BLUE),
                        " ist am Zug"))
                .toItemStack());
    }

    private boolean hasWon(int id) {
        int[][] directions = {{0, 1}, {1, 0}, {1, 1}, {1, -1}};
        for (int row = 0; row < ROWS; row++) {
            for (int column = 0; column < COLUMNS; column++) {
                for (int[] direction : directions) {
                    int count = 0;
                    int r = row;
                    int c = column;
                    while (r >= 0 && r < ROWS && c >= 0 && c < COLUMNS && this.board[r][c] == id) {
                        if (++count == 4) {
                            return true;
                        }
                        r += direction[0];
                        c += direction[1];
                    }
                }
            }
        }
        return false;
    }

    /**
     * Ends the round.
     *
     * @param winner the winner (ignored for a draw)
     */
    void finish(Player winner, boolean draw) {
        if (this.finished) {
            return;
        }
        this.finished = true;
        this.manager.remove(this);

        Player loser = this.getOpponent(winner);
        this.red.closeInventory();
        this.blue.closeInventory();

        if (draw) {
            Component message = Messages.info(ConnectFourManager.PREFIX, "Das Spiel endet ",
                    Messages.hl("unentschieden"));
            winner.sendMessage(message);
            loser.sendMessage(message);
            return;
        }

        winner.sendMessage(Messages.info(ConnectFourManager.PREFIX, "Du hast das Spiel gegen ", loser.displayName(),
                Messages.text(" gewonnen", NamedTextColor.GREEN)));
        winner.playSound(winner.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.75f, 0.5f);
        loser.sendMessage(Messages.info(ConnectFourManager.PREFIX, "Du hast das Spiel gegen ", winner.displayName(),
                Messages.text(" verloren", NamedTextColor.RED)));
        loser.playSound(loser.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.75f, 1f);
    }
}
