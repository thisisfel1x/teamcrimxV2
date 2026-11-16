package de.fel1x.teamcrimx.mlgwars.utils;

import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Action bar of a player during a round: {@code Team #x ● <kit status>}.
 */
public class MlgActionbar {

    private final GamePlayer gamePlayer;

    public MlgActionbar(GamePlayer gamePlayer) {
        this.gamePlayer = gamePlayer;
    }

    /** {@code Kit ● value} - the usual content of a kit status */
    public static Component status(String kit, net.kyori.adventure.text.format.TextColor color, Component value) {
        return Component.text().append(Component.text(kit, color)).append(Prefix.SEPARATOR).append(value).build();
    }

    /**
     * @param content status of the kit, {@code null} to only show the team
     */
    public void sendActionbar(Player player, @Nullable Component content) {
        Component message = Component.text().append(Component.text("Team ", NamedTextColor.GRAY))
                .append(Component.text("#" + (this.gamePlayer.getPlayerMlgWarsTeamId() + 1), NamedTextColor.GREEN)).build();
        if (content != null) {
            message = message.append(Prefix.SEPARATOR).append(content);
        }
        player.sendActionBar(message);
    }
}
