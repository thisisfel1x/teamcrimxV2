package de.fel1x.teamcrimx.keksturm.command;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
import de.fel1x.teamcrimx.keksturm.game.KtPlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * {@code /toggleparticle} and {@code /toggledescription}: particles of machines and the apprentice,
 * descriptions in the shops. Only for this round.
 */
public class ToggleCommand implements TabExecutor {

    private final Keksturm plugin;
    private final boolean particles;

    /**
     * @param particles {@code true} for the particles, {@code false} for the shop descriptions
     */
    public ToggleCommand(Keksturm plugin, boolean particles) {
        this.plugin = plugin;
        this.particles = particles;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        KtMatch match = this.plugin.getMatch(player);
        KtGame game = match != null ? match.getGameOrNull() : null;
        KtPlayer ktPlayer = game != null ? game.get(player) : null;
        if (ktPlayer == null) {
            player.sendMessage(Messages.error(Keksturm.PREFIX, "Das geht gerade nicht"));
            return true;
        }
        if (this.particles) {
            ktPlayer.setParticles(!ktPlayer.hasParticles());
            player.sendMessage(ktPlayer.hasParticles()
                    ? Messages.success(Keksturm.PREFIX, "Partikel sind nun eingeschaltet")
                    : Messages.info(Keksturm.PREFIX, "Partikel sind nun ausgeschaltet"));
        } else {
            ktPlayer.setDescriptions(!ktPlayer.hasDescriptions());
            player.sendMessage(ktPlayer.hasDescriptions()
                    ? Messages.success(Keksturm.PREFIX, "Beschreibungen in den Shops sind nun eingeschaltet")
                    : Messages.info(Keksturm.PREFIX, "Beschreibungen in den Shops sind nun ausgeschaltet"));
        }
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        return List.of();
    }
}
