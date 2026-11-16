package de.fel1x.teamcrimx.crimxpaper.npc;

import com.github.juliarn.npclib.api.Npc;
import com.github.juliarn.npclib.api.Platform;
import com.github.juliarn.npclib.api.profile.Profile;
import com.github.juliarn.npclib.api.profile.ProfileProperty;
import com.github.juliarn.npclib.bukkit.util.BukkitPlatformUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Creates packet based player NPCs (npc-lib v3) with optional text lines above their head.
 */
public final class NpcFactory {

    private final Platform<World, Player, ItemStack, Plugin> platform;

    public NpcFactory(Platform<World, Player, ItemStack, Plugin> platform) {
        this.platform = platform;
    }

    public Platform<World, Player, ItemStack, Plugin> getPlatform() {
        return this.platform;
    }

    /**
     * Spawns an NPC with the given skin.
     *
     * @param texture   base64 texture value of the skin
     * @param signature signature of the texture
     * @param lookAtPlayer whether the NPC should follow nearby players with its head
     */
    public Npc<World, Player, ItemStack, Plugin> spawn(Location location, String texture, String signature,
                                                       boolean lookAtPlayer) {
        Profile.Resolved profile = Profile.resolved("", UUID.randomUUID(),
                Set.of(ProfileProperty.property("textures", texture, signature)));

        return this.platform.newNpcBuilder()
                .position(BukkitPlatformUtil.positionFromBukkitLegacy(location))
                .profile(profile)
                .flag(Npc.LOOK_AT_PLAYER, lookAtPlayer)
                .flag(Npc.SNEAK_WHEN_PLAYER_SNEAKS, false)
                .flag(Npc.HIT_WHEN_PLAYER_HITS, false)
                .buildAndTrack();
    }

    /**
     * Spawns floating text above an NPC position. The first line is the topmost one.
     *
     * @return the spawned displays - remove them together with the NPC
     */
    public List<TextDisplay> spawnHeader(Location npcLocation, Component... lines) {
        List<TextDisplay> displays = new ArrayList<>(lines.length);
        for (int i = 0; i < lines.length; i++) {
            Component line = lines[lines.length - 1 - i];
            Location location = npcLocation.clone().add(0, 2.05 + 0.28 * i, 0);
            displays.add(npcLocation.getWorld().spawn(location, TextDisplay.class, display -> {
                display.text(line);
                display.setBillboard(Display.Billboard.CENTER);
                display.setPersistent(false);
                display.setSeeThrough(false);
            }));
        }
        return displays;
    }
}
