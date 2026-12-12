package de.fel1x.teamcrimx.mlgwars.kit.rework.kits;

import de.fel1x.teamcrimx.crimxpaper.utils.Titles;
import de.fel1x.teamcrimx.crimxpaper.utils.ProgressBar;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.mlgwars.utils.MlgActionbar;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.Component;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;
import de.fel1x.teamcrimx.mlgwars.kit.rework.Kit;
import de.fel1x.teamcrimx.mlgwars.kit.rework.KitRegistry;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public class DumpKit extends Kit {

    private int counter;

    public DumpKit(Player player, MlgWarsMatch match) {
        super(player, match);
    }

    @Override
    public void initializeKit() {
        super.initializeKit();

        // mutable: every material is handed out only once
        List<Material> mats = Arrays.stream(Material.values()).filter(material -> material.isItem() && !material.isAir())
                .collect(Collectors.toCollection(ArrayList::new));

        for (int i = 0; i < 40; i++) {
            Material selectedMat = mats.get(this.random.nextInt(mats.size()));
            int amount = 1 + this.random.nextInt(Math.max(1, selectedMat.getMaxStackSize()));

            ItemStack toSet = new ItemBuilder(selectedMat, amount).toItemStack();

            this.player.getInventory().setItem(i, toSet);
            mats.remove(selectedMat);
        }

        this.runTaskTimer(0L, 20L);
    }

    @Override
    protected void onInteract(PlayerInteractEvent event) {

    }

    @Override
    public void run() {
        if(this.counter % 20 != 0) {
            return;
        }

        for (Player nearbyPlayer : this.player.getWorld().getNearbyPlayers(this.player.getLocation(), 5, 2, 5)) {
            GamePlayer gamePlayer = this.match.getData().getGamePlayers().get(nearbyPlayer.getUniqueId());

            if (gamePlayer == null || gamePlayer.isSpectator() || this.player.getUniqueId().equals(nearbyPlayer.getUniqueId())
                    || gamePlayer.getPlayerMlgWarsTeamId() == this.gamePlayer.getPlayerMlgWarsTeamId()) {
                continue;
            }

            if (gamePlayer.getSelectedKit() != KitRegistry.DUMP) {
                ItemStack[] inventoryContents = this.player.getInventory().getContents();
                Collections.shuffle(Arrays.asList(inventoryContents));

                this.player.getInventory().setContents(inventoryContents);

                this.player.dropItem(true);

                this.player.sendMessage(Messages.info(Prefix.MLGWARS, "Dein Inventar wurde vertauscht"));
                this.player.playSound(this.player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1, 0.5f);
            }
        }

        this.counter++;
    }
}
