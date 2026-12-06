package de.fel1x.teamcrimx.keksturm.listener;

import de.fel1x.teamcrimx.crimxpaper.world.Position;
import de.fel1x.teamcrimx.crimxpaper.world.Region;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Where players may build: inside the playable area, never in a tower and not right next to spawns,
 * NPCs and apprentices.
 */
public final class BuildRules {

    private BuildRules() {
    }

    /**
     * @return why the block may not be placed here, {@code null} if it may
     */
    public static @Nullable String check(KtGame game, Block block, int protectedRadius) {
        Region bounds = game.getArena().getBounds();
        if (bounds == null || !bounds.contains(block.getX(), block.getY(), block.getZ())) {
            return "Du kannst hier nicht bauen";
        }
        if (game.isTowerBlock(block.getX(), block.getY(), block.getZ())) {
            return "Hier entsteht ein Turm";
        }
        Location center = block.getLocation().add(0.5, 0, 0.5);
        for (KtTeam team : game.getTeams()) {
            for (Position position : protectedPositions(team)) {
                Location location = game.toLocation(position);
                if (Math.abs(location.getX() - center.getX()) <= protectedRadius + 0.5
                        && Math.abs(location.getZ() - center.getZ()) <= protectedRadius + 0.5
                        && center.getY() >= location.getY() - 1 && center.getY() <= location.getY() + 2) {
                    return "Du kannst hier nicht bauen";
                }
            }
        }
        return null;
    }

    private static List<Position> protectedPositions(KtTeam team) {
        List<Position> positions = new ArrayList<>(team.getConfig().getNpcs().values());
        if (team.getConfig().getSpawn() != null) {
            positions.add(team.getConfig().getSpawn());
        }
        if (team.getConfig().getApprentice() != null) {
            positions.add(team.getConfig().getApprentice());
        }
        return positions;
    }
}
