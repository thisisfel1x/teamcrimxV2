package de.fel1x.teamcrimx.bingo.scenario;

import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Implementations of the {@link Scenario}s.
 */
final class Scenarios {

    private static final Set<Material> XRAY_BLOCKS = Set.of(Material.STONE, Material.DIRT, Material.GRASS_BLOCK,
            Material.GRANITE, Material.ANDESITE, Material.DIORITE, Material.DEEPSLATE, Material.TUFF, Material.GRAVEL);
    /** Effects which would ruin the round or make no sense as random event */
    private static final Set<PotionEffectType> EXCLUDED_EFFECTS = Set.of(PotionEffectType.INSTANT_DAMAGE,
            PotionEffectType.INSTANT_HEALTH, PotionEffectType.WITHER, PotionEffectType.BAD_OMEN,
            PotionEffectType.RAID_OMEN, PotionEffectType.TRIAL_OMEN);

    private Scenarios() {
    }

    static void enderGamesTeleport(Bingo bingo) {
        List<Player> players = new ArrayList<>(bingo.getGame().getPlayers());
        if (players.size() < 2) {
            return;
        }
        Collections.shuffle(players);
        List<Location> locations = players.stream().map(Player::getLocation).toList();

        // everybody moves to the location of the next player in the shuffled list
        for (int i = 0; i < players.size(); i++) {
            Player player = players.get(i);
            Player partner = players.get((i + 1) % players.size());
            player.teleportAsync(locations.get((i + 1) % players.size()));
            player.sendMessage(Messages.info(Prefix.BINGO, "Du wurdest mit ", partner.displayName(), " getauscht"));
            player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
        }
    }

    static void inventoryShuffle(Bingo bingo) {
        for (Player player : bingo.getGame().getPlayers()) {
            ItemStack[] storage = player.getInventory().getStorageContents();
            List<ItemStack> items = new ArrayList<>(Arrays.asList(storage));
            // the bingo card keeps its slot
            int cardSlot = -1;
            for (int slot = 0; slot < storage.length; slot++) {
                if (bingo.getCardMaps().isCard(storage[slot])) {
                    cardSlot = slot;
                }
            }
            ItemStack card = cardSlot >= 0 ? items.remove(cardSlot) : null;
            Collections.shuffle(items);
            if (card != null) {
                items.add(cardSlot, card);
            }
            player.getInventory().setStorageContents(items.toArray(new ItemStack[0]));
            player.sendMessage(Messages.info(Prefix.BINGO, "Dein Inventar wurde vertauscht"));
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 0.5f);
        }
    }

    static void randomPotionEffect(Bingo bingo) {
        List<PotionEffectType> effects = RegistryAccess.registryAccess().getRegistry(RegistryKey.MOB_EFFECT).stream()
                .filter(effect -> !EXCLUDED_EFFECTS.contains(effect)).toList();
        ThreadLocalRandom random = ThreadLocalRandom.current();

        for (Player player : bingo.getGame().getPlayers()) {
            PotionEffectType effect = effects.get(random.nextInt(effects.size()));
            player.addPotionEffect(new PotionEffect(effect, (random.nextInt(30) + 45) * 20, random.nextInt(2)));
            player.sendMessage(Messages.info(Prefix.BINGO, "Du hast einen ", Messages.hl("zufälligen Effekt"), " erhalten"));
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 0.5f);
        }
    }

    static void playerXRay(Bingo bingo) {
        for (Player player : bingo.getGame().getPlayers()) {
            Block center = player.getLocation().getBlock();
            for (int x = -3; x <= 3; x++) {
                for (int y = -3; y <= 3; y++) {
                    for (int z = -3; z <= 3; z++) {
                        Block block = center.getRelative(x, y, z);
                        if (XRAY_BLOCKS.contains(block.getType())) {
                            block.setType(Material.AIR, false);
                        }
                    }
                }
            }
            player.sendMessage(Messages.info(Prefix.BINGO, "Um dich herum ist alles ", Messages.hl("durchsichtig"), " geworden"));
        }
    }
}
