package de.fel1x.teamcrimx.crimxpaper.cosmetic.cosmetics.win;

import com.github.juliarn.npclib.api.Npc;
import com.github.juliarn.npclib.api.protocol.meta.EntityMetadataFactory;
import com.github.juliarn.npclib.bukkit.util.BukkitPlatformUtil;
import de.fel1x.teamcrimx.crimxapi.cosmetic.CosmeticCategory;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.cosmetic.WinAnimationCosmetic;
import de.fel1x.teamcrimx.crimxpaper.utils.MathUtils;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;

/**
 * Five NPCs dance (sneak) around the winner for ten seconds.
 */
public class FortniteWinEffect extends WinAnimationCosmetic {

    private final List<Npc<World, Player, ItemStack, Plugin>> npcs = new ArrayList<>();
    private final List<Entity> headers = new ArrayList<>();
    private int countdown = 10;

    private static final String VALUE = "ewogICJ0aW1lc3RhbXAiIDogMTU5Mzg1OTcyMDU5NSwKICAicHJvZmlsZUlkIiA6ICI5MWYwNGZlOTBmMzY0M2I1OGYyMGUzMzc1Zjg2ZDM5ZSIsCiAgInByb2ZpbGVOYW1lIiA6ICJTdG9ybVN0b3JteSIsCiAgInNpZ25hdHVyZVJlcXVpcmVkIiA6IHRydWUsCiAgInRleHR1cmVzIiA6IHsKICAgICJTS0lOIiA6IHsKICAgICAgInVybCIgOiAiaHR0cDovL3RleHR1cmVzLm1pbmVjcmFmdC5uZXQvdGV4dHVyZS9kZjVjZTk2NmQ5ZjU2MDM0MjVkMjBiMTMxMzgwMWUwNDNlODMyZjE5YjU5ZDMyMzU2Mjg3MDEyOWUzMjU5NzcyIiwKICAgICAgIm1ldGFkYXRhIiA6IHsKICAgICAgICAibW9kZWwiIDogInNsaW0iCiAgICAgIH0KICAgIH0KICB9Cn0=";
    private static final String SIGNATURE = "dJvehJskt3QemL1vUx+ILEG+sbn+qwmyappjrMmm+syHdhv7YjmcbZmobFE8aiP7qMGMiFS8jX/Mj1OQD5x1RPhSfdIOn87bIbgCZhw8v1RR+KWy5xqFIVHUX15W4Ybkb1BiGasGLtZp5Q/ERGifckWbnWJG/fm/HEuefm147RRDxj6Dt/fdOKONDc84UoLmHFP9ckgVnRIpw8AsLhuqwXG6wKvpmququHrqts9lZSIosSTr4UMgo77qdQ8DdBmzDstzy1DKgAc8WqPptB8SftyF6WygnfsflPtev3+93vk4yxN+aUsQTHLymWaruRe+F1/TN3GeYbKoR+IGQ7exF9K9IZ03fa7msTpFCj+tl2qke4FXNaZlVmNwO9LEF4Kn06FCn3RFbukz0EV/gDbHsAMb5aM356258GvQEHxulh6iAtbG8hXNR5PEqm7llaLXs5qGaO63yZQci/WhgqGHh/J/GqKIEYbf4/P3iaURxPcX1w7gT3oMnKVC0zxNd7nKLAyPjVH41RneFfrnXIF0UohxdcyPRmvfNKi0y0y3R5TQ+OKk41q2FGi8HTTSikDmQt3n3TSXNF7g73txTwqn5GkzOhdH4D02Vsf1wNX067jHAPBFlzPc4JfeyH8jETTV71uPKbf+qMyJQJGxHUVo4wiJEqH0sm8vIlUhnXqUEvY=";

    public FortniteWinEffect(Player player, CrimxPaper plugin) {
        super(player, plugin);
    }

    @Override
    public Component getDisplayName() {
        return Messages.item("Fortnut", NamedTextColor.YELLOW);
    }

    @Override
    public Component[] getDescription() {
        return new Component[]{
                Component.empty(), Messages.item("Epic Win", NamedTextColor.GRAY), Component.empty()
        };
    }

    @Override
    public Material getDisplayMaterial() {
        return Material.PAPER;
    }

    @Override
    public CosmeticCategory getCosmeticCategory() {
        return CosmeticCategory.WIN_ANIMATION;
    }

    @Override
    public int getCost() {
        return 1000;
    }

    @Override
    public double maxDiscount() {
        return 0.2;
    }

    @Override
    public void win() {
        for (Location point : MathUtils.getCirclePoints(this.player.getLocation(), 2.5, 5)) {
            this.npcs.add(this.plugin.getNpcFactory().spawn(point, VALUE, SIGNATURE, false));
            this.headers.addAll(this.plugin.getNpcFactory().spawnHeader(point,
                    Component.text("EPIC WIN", NamedTextColor.AQUA, TextDecoration.BOLD)));
        }
        this.runTaskTimer(this.plugin, 10L, 10L);
    }

    @Override
    public void run() {
        if (this.countdown-- <= 0 || !this.player.isOnline()) {
            this.npcs.forEach(Npc::unlink);
            this.headers.forEach(Entity::remove);
            this.cancel();
            return;
        }

        for (Npc<World, Player, ItemStack, Plugin> npc : this.npcs) {
            npc.changeMetadata(EntityMetadataFactory.sneakingMetaFactory(), this.random.nextBoolean()).scheduleForTracked();
            npc.lookAt(BukkitPlatformUtil.positionFromBukkitLegacy(this.player.getEyeLocation())).scheduleForTracked();
        }
    }
}
