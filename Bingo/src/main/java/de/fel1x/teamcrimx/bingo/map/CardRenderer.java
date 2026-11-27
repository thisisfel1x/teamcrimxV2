package de.fel1x.teamcrimx.bingo.map;

import de.fel1x.teamcrimx.bingo.item.BingoCard;
import de.fel1x.teamcrimx.bingo.item.BingoItem;
import de.fel1x.teamcrimx.bingo.team.BingoTeam;
import org.bukkit.entity.Player;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;
import org.bukkit.map.MinecraftFont;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.awt.Color;
import java.awt.image.BufferedImage;

/**
 * Draws the bingo card of one team on a map: a 3x3 grid with the item icons, found items get a
 * green field and a check mark.
 * <p>
 * The canvas is shared by everybody looking at the map, so it is only redrawn when something
 * changed ({@link #markDirty()}), not every tick.
 */
public final class CardRenderer extends MapRenderer {

    /** 128 pixels = 4 grid lines + 3 cells of 41 pixels */
    private static final int CELL = 41;
    private static final int ICON = 32;
    private static final int ICON_OFFSET = (CELL - ICON) / 2;

    private static final Color BACKGROUND = new Color(0x3B, 0x30, 0x25);
    private static final Color CELL_OPEN = new Color(0xC6, 0xB0, 0x88);
    private static final Color CELL_FOUND = new Color(0x5F, 0xA0, 0x3A);
    private static final Color CHECK = new Color(0x1E, 0x5A, 0x14);

    private final BingoTeam team;
    private final ItemTextures textures;
    private @Nullable BingoCard card;
    private volatile boolean dirty = true;

    public CardRenderer(BingoTeam team, ItemTextures textures) {
        super(false);
        this.team = team;
        this.textures = textures;
    }

    public void setCard(@Nullable BingoCard card) {
        this.card = card;
        this.markDirty();
    }

    public void markDirty() {
        this.dirty = true;
    }

    @Override
    public void render(@NotNull MapView map, @NotNull MapCanvas canvas, @NotNull Player player) {
        if (!this.dirty) {
            return;
        }
        this.dirty = false;

        fill(canvas, 0, 0, 128, 128, BACKGROUND);
        BingoCard card = this.card;
        for (int index = 0; index < BingoCard.SIZE; index++) {
            int x = 1 + (index % 3) * (CELL + 1);
            int y = 1 + (index / 3) * (CELL + 1);
            boolean found = this.team.hasFound(index);

            fill(canvas, x, y, CELL, CELL, found ? CELL_FOUND : CELL_OPEN);
            if (card == null) {
                canvas.drawText(x + 17, y + 16, MinecraftFont.Font, "?");
                continue;
            }

            BingoItem item = card.get(index);
            BufferedImage icon = this.textures.get(item.material());
            if (icon != null) {
                this.drawIcon(canvas, x + ICON_OFFSET, y + ICON_OFFSET, icon);
            } else {
                this.drawName(canvas, x, y, item);
            }
            if (found) {
                drawCheck(canvas, x + CELL - 12, y + CELL - 10);
            }
        }
    }

    // scales the texture up to 32x32 (nearest neighbour), transparent pixels keep the field color
    private void drawIcon(MapCanvas canvas, int x, int y, BufferedImage icon) {
        int size = icon.getWidth();
        for (int dy = 0; dy < ICON; dy++) {
            for (int dx = 0; dx < ICON; dx++) {
                int argb = icon.getRGB(dx * size / ICON, dy * size / ICON);
                if ((argb >>> 24) >= 128) {
                    canvas.setPixelColor(x + dx, y + dy, new Color(argb, false));
                }
            }
        }
    }

    // fallback without texture: up to three short lines of the item name
    private void drawName(MapCanvas canvas, int x, int y, BingoItem item) {
        String[] words = item.material().getKey().getKey().split("_");
        int line = 0;
        for (String word : words) {
            if (line == 3) {
                break;
            }
            String text = word.length() > 7 ? word.substring(0, 7) : word;
            canvas.drawText(x + 2, y + 6 + line * 10, MinecraftFont.Font, text);
            line++;
        }
    }

    private static void drawCheck(MapCanvas canvas, int x, int y) {
        int[][] pixels = {{0, 4}, {1, 5}, {2, 6}, {3, 5}, {4, 4}, {5, 3}, {6, 2}, {7, 1}, {8, 0}};
        for (int[] pixel : pixels) {
            for (int thickness = 0; thickness < 2; thickness++) {
                canvas.setPixelColor(x + pixel[0], y + pixel[1] + thickness, CHECK);
            }
        }
    }

    private static void fill(MapCanvas canvas, int x, int y, int width, int height, Color color) {
        for (int dx = 0; dx < width; dx++) {
            for (int dy = 0; dy < height; dy++) {
                canvas.setPixelColor(x + dx, y + dy, color);
            }
        }
    }
}
