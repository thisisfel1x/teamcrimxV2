package de.fel1x.teamcrimx.mlgwars.kit.rework;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.EnumMap;
import java.util.Map;

/**
 * Display data (name, price, icon, description) of every kit. Everything is created once.
 */
public class InventoryKitManager {

    private final Map<KitRegistry, InventoryKit> availableKits = new EnumMap<>(KitRegistry.class);

    public InventoryKitManager() {
        this.register(KitRegistry.STARTER, "Starter", 0, Material.IRON_PICKAXE,
                gray("Jeder fängt mal klein an..."), gray("Aber hiermit will keiner anfangen!"));
        this.register(KitRegistry.GRAPPLER, "Grappler", 3000, Material.FISHING_ROD,
                gray("Ziehe dich von einer Insel zur anderen!"), red("Achtung: kann nur 8x verwendet werden!"));
        this.register(KitRegistry.JETPACK, "Jetpack", 3000, Material.BREWING_STAND,
                gray("Fliege durch die Lüfte"));
        this.register(KitRegistry.EXPLODER, "Sprengmeister", 5000, Material.LEVER,
                gray("Sprenge platziertes TNT"), gray("mit deinem Fernzünder in die Luft!"));
        this.register(KitRegistry.ASTRONAUT, "Astronaut", 5000, Material.FIREWORK_ROCKET,
                gray("Einmal ins All - der Traum..."), gray("...der mit diesem Kit erreicht werden kann!"));
        this.register(KitRegistry.BOT_PVP, "BotPvP", 6000, Material.IRON_SWORD,
                Messages.join(NamedTextColor.GRAY, "Lasse deine ", Messages.text("NPCs", NamedTextColor.GREEN)),
                Messages.join(NamedTextColor.GRAY, "für dich ", Messages.text("kämpfen", NamedTextColor.RED)));
        this.register(KitRegistry.TRAPPER, "Fallenleger", 5000, Material.PAPER,
                gray("Lege Fallen wie ein echter"), gray("Fortnut Battle Royale Spieler!"));
        this.register(KitRegistry.CHICKEN_BRIDGE, "Brückenbauer", 5000, Material.SCAFFOLDING,
                gray("Bob der Baumeister"), gray("Jo, wir schaffen das!"));
        this.register(KitRegistry.PULLER, "Grabber", 4000, Material.CARROT_ON_A_STICK,
                gray("Ziehe Gegner an dich heran"));
        this.register(KitRegistry.FARMER, "Farmer", 4500, Material.HAY_BLOCK,
                gray("Willkommen auf deiner Farm!"), gray("Züchte Tiere und werde selbst zum Tier!"), Component.empty(),
                red("Achtung: Du hast weniger Leben bei einer Verwandlung"));
        this.register(KitRegistry.THROWER, "Werfer", 5000, Material.STICK,
                gray("Achtung, Beschuss!"), gray("Werfe mit allem um dich was nur geht"));
        this.register(KitRegistry.TORNADO, "Tornado", 8000, Material.DEAD_BUSH,
                gray("Mit diesem Kit eskalierst du komplett!"), gray("Lass deinen Frust raus!"), Component.empty(),
                gold("[für feyju]"));
        this.register(KitRegistry.STINKER, "Stinker", 6500, Material.POISONOUS_POTATO,
                gray("Mist, das Deo hat versagt!"), gray("Betäube deine Mitspieler mit deinem Geruch"),
                red("(andere Stinker sind immun!)"), Component.empty(), gold("[für Boerek_Obama]"));
        this.register(KitRegistry.TANK, "Tank", 8000, Material.NETHERITE_CHESTPLATE,
                gray("Stärke, weniger Knockback & Langsamkeit"), gray("Das sind deine Fähigkeiten"), Component.empty(),
                gold("[für Xx_LP_KottPvP_xX]"));
        this.register(KitRegistry.BOAT_GLIDER, "Boatglider", 4000, Material.OAK_BOAT,
                gray("Katapultiere dich mit"), gray("einem Stoß in die Luft"));
        this.register(KitRegistry.DUMP, "Pure Dummheit", 3000, Material.BREAD,
                gray("Wer mit diesem Kit spielt"), gray("erhält automatisch Dummheit Stufe 1000"), Component.empty(),
                gold("[für Pilzkuuh]"));
        this.register(KitRegistry.KANGAROO, "Känguru", 5000, Material.SLIME_BALL,
                gray("Springe höher als die höchsten,"), gray("und weiter als die weitesten!"));
        this.register(KitRegistry.THOR, "Thor", 5000, Material.GOLDEN_AXE,
                gray("Lasse Blitze auf deine Gegner regnen"));
        this.register(KitRegistry.GHOST, "Geist", 6500, Material.QUARTZ_BLOCK,
                gray("Es wird gruselig!"), gray("Laufe unsichtbar mit deiner Sense durch die Gegend!"));
        this.register(KitRegistry.CSGO, "CounterStone", 5000, Material.FLINT_AND_STEEL,
                gray("Heute ruhiger Stream,"), gray("denn hier wirst du nicht gesniped!"), Component.empty(),
                gold("[für TurbomikLP]"));
    }

    private void register(KitRegistry kit, String name, int cost, Material material, Component... description) {
        Component[] lore = new Component[description.length + 2];
        lore[0] = Component.empty();
        System.arraycopy(description, 0, lore, 1, description.length);
        lore[lore.length - 1] = Component.empty();
        this.availableKits.put(kit, new InventoryKit(name, cost, material, lore));
    }

    public Map<KitRegistry, InventoryKit> getAvailableKits() {
        return this.availableKits;
    }

    public InventoryKit get(KitRegistry kit) {
        return this.availableKits.get(kit);
    }

    private static Component gray(String text) {
        return Messages.item(text, NamedTextColor.GRAY);
    }

    private static Component red(String text) {
        return Messages.item(text, NamedTextColor.RED);
    }

    private static Component gold(String text) {
        return Messages.item(text, NamedTextColor.GOLD);
    }

    public static class InventoryKit {

        private static final TextColor SCOREBOARD_COLOR = TextColor.color(0xC10B8A);

        private final String plainName;
        private final Component[] kitDescription;
        private final int kitCost;
        private final Material kitMaterial;
        private final ItemStack hotbarItem;
        private final Component scoreboardName;

        InventoryKit(String plainName, int kitCost, Material kitMaterial, Component[] kitDescription) {
            this.plainName = plainName;
            this.kitCost = kitCost;
            this.kitMaterial = kitMaterial;
            this.kitDescription = kitDescription;
            this.hotbarItem = new ItemBuilder(kitMaterial)
                    .setName(Messages.itemName(plainName, NamedTextColor.GOLD))
                    .setLore(kitDescription).toItemStack();
            this.scoreboardName = Component.text().append(Prefix.BULLET)
                    .append(Component.text(plainName, SCOREBOARD_COLOR)).build();
        }

        public String getPlainName() {
            return this.plainName;
        }

        public Component getKitName() {
            return Component.text(this.plainName, NamedTextColor.YELLOW);
        }

        public Component[] getKitDescription() {
            return this.kitDescription;
        }

        public int getKitCost() {
            return this.kitCost;
        }

        public Material getKitMaterial() {
            return this.kitMaterial;
        }

        /** @return the item shown in the lobby hotbar while this kit is selected */
        public ItemStack toItemStack() {
            return this.hotbarItem;
        }

        public Component getScoreboardName() {
            return this.scoreboardName;
        }
    }
}
