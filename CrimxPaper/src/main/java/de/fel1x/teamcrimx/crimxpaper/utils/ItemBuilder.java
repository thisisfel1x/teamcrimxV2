package de.fel1x.teamcrimx.crimxpaper.utils;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Fluent builder for item stacks. Names and lore are Adventure components only; the default
 * italic style of custom names is removed unless a component asks for it explicitly.
 */
public class ItemBuilder {

    private final ItemStack itemStack;

    public ItemBuilder(Material material) {
        this(material, 1);
    }

    public ItemBuilder(Material material, int amount) {
        this.itemStack = new ItemStack(material, amount);
    }

    /**
     * Continues to build the given stack (the stack itself is modified, not a copy).
     */
    public ItemBuilder(ItemStack itemStack) {
        this.itemStack = itemStack;
    }

    /**
     * Creates a player head with a custom texture.
     *
     * @param base64Texture the base64 encoded texture value
     */
    public static ItemBuilder skull(String base64Texture) {
        return new ItemBuilder(Material.PLAYER_HEAD).setSkullTexture(base64Texture);
    }

    @Override
    public ItemBuilder clone() {
        return new ItemBuilder(this.itemStack.clone());
    }

    public ItemBuilder setAmount(int amount) {
        this.itemStack.setAmount(amount);
        return this;
    }

    public ItemBuilder setName(Component name) {
        return this.editMeta(meta -> meta.displayName(plain(name)));
    }

    public ItemBuilder setLore(Component... lore) {
        return this.setLore(Arrays.asList(lore));
    }

    public ItemBuilder setLore(List<? extends Component> lore) {
        List<Component> lines = new ArrayList<>(lore.size());
        lore.forEach(line -> lines.add(plain(line)));
        return this.editMeta(meta -> meta.lore(lines));
    }

    public ItemBuilder addLoreLine(Component line) {
        return this.editMeta(meta -> {
            List<Component> lore = meta.lore() != null ? new ArrayList<>(meta.lore()) : new ArrayList<>();
            lore.add(plain(line));
            meta.lore(lore);
        });
    }

    public ItemBuilder addEnchant(Enchantment enchantment, int level) {
        return this.editMeta(meta -> meta.addEnchant(enchantment, level, true));
    }

    public ItemBuilder addUnsafeEnchantment(Enchantment enchantment, int level) {
        return this.addEnchant(enchantment, level);
    }

    public ItemBuilder addGlow() {
        return this.addGlow(true);
    }

    public ItemBuilder addGlow(boolean glow) {
        return this.editMeta(meta -> meta.setEnchantmentGlintOverride(glow ? Boolean.TRUE : null));
    }

    public ItemBuilder setUnbreakable() {
        return this.editMeta(meta -> meta.setUnbreakable(true));
    }

    public ItemBuilder addFlags(ItemFlag... flags) {
        return this.editMeta(meta -> meta.addItemFlags(flags));
    }

    public ItemBuilder setLeatherArmorColor(Color color) {
        return this.editMeta(meta -> {
            if (meta instanceof LeatherArmorMeta leatherArmorMeta) {
                leatherArmorMeta.setColor(color);
            }
        });
    }

    /**
     * Sets the base potion type of potions and tipped arrows.
     */
    public ItemBuilder setPotionEffect(PotionType potionType) {
        return this.editMeta(meta -> {
            if (meta instanceof PotionMeta potionMeta) {
                potionMeta.setBasePotionType(potionType);
            }
        });
    }

    public ItemBuilder setArrowEffect(PotionType potionType) {
        return this.setPotionEffect(potionType);
    }

    public ItemBuilder setSkullTexture(String base64Texture) {
        PlayerProfile profile = Bukkit.createProfile(UUID.nameUUIDFromBytes(base64Texture.getBytes()), null);
        profile.setProperty(new ProfileProperty("textures", base64Texture));
        return this.setSkullProfile(profile);
    }

    /**
     * Uses the skin of a player. Pass the profile of an online player ({@code player.getPlayerProfile()})
     * to avoid lookups; unknown profiles are completed lazily by the client.
     */
    public ItemBuilder setSkullProfile(PlayerProfile profile) {
        return this.editMeta(meta -> {
            if (meta instanceof SkullMeta skullMeta) {
                skullMeta.setPlayerProfile(profile);
            }
        });
    }

    public ItemBuilder setSkullOwner(UUID uniqueId, String name) {
        return this.setSkullProfile(Bukkit.createProfile(uniqueId, name));
    }

    public ItemBuilder setPDC(Plugin plugin, String key, String value) {
        return this.editMeta(meta -> meta.getPersistentDataContainer()
                .set(new NamespacedKey(plugin, key), PersistentDataType.STRING, value));
    }

    public ItemBuilder editMeta(Consumer<ItemMeta> editor) {
        this.itemStack.editMeta(editor);
        return this;
    }

    public ItemStack toItemStack() {
        return this.itemStack;
    }

    private static Component plain(Component component) {
        return component.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }
}
