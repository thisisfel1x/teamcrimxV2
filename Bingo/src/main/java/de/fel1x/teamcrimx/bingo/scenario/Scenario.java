package de.fel1x.teamcrimx.bingo.scenario;

import de.fel1x.teamcrimx.bingo.Bingo;
import org.bukkit.Material;

import java.util.function.Consumer;

/**
 * Random events during a round.
 */
public enum Scenario {

    ENDERGAMES_TELEPORT("EnderGames Teleport", Material.ENDER_PEARL,
            "Jeder Spieler wird mit einem anderen vertauscht", Scenarios::enderGamesTeleport),
    INVENTORY_SHUFFLE("Inventory Shuffle", Material.REDSTONE,
            "Die Items im Inventar werden vertauscht", Scenarios::inventoryShuffle),
    RANDOM_POTION_EFFECT("Zufälliger Effekt", Material.POTION,
            "Alle Spieler erhalten einen zufälligen Effekt", Scenarios::randomPotionEffect),
    PLAYER_XRAY("Spieler X-Ray", Material.DIAMOND,
            "Um jeden Spieler verschwinden Stein und Erde", Scenarios::playerXRay);

    private final String displayName;
    private final Material icon;
    private final String description;
    private final Consumer<Bingo> action;

    Scenario(String displayName, Material icon, String description, Consumer<Bingo> action) {
        this.displayName = displayName;
        this.icon = icon;
        this.description = description;
        this.action = action;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public Material getIcon() {
        return this.icon;
    }

    public String getDescription() {
        return this.description;
    }

    public void execute(Bingo bingo) {
        this.action.accept(bingo);
    }
}
