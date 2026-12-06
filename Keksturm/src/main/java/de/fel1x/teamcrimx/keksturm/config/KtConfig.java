package de.fel1x.teamcrimx.keksturm.config;

import de.fel1x.teamcrimx.keksturm.arena.Variant;
import de.fel1x.teamcrimx.keksturm.event.ProgressType;
import de.fel1x.teamcrimx.keksturm.machine.MachineType;
import de.fel1x.teamcrimx.keksturm.shop.TraderItem;
import de.fel1x.teamcrimx.keksturm.upgrade.Upgrade;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

/**
 * All values of the {@code config.yml} the game reads during a round, parsed once at the start.
 */
public final class KtConfig {

    public record MachineSettings(int price, int limit, int buildSeconds, int intervalSeconds, int cookies, int blockChance) {
    }

    /**
     * Prices of an upgrade.
     *
     * @param perPlayer added for every further online player of the team
     * @param max       upper limit per level, empty for none
     */
    public record UpgradeSettings(List<Integer> prices, int perPlayer, List<Integer> max) {

        public int maxLevel() {
            return this.prices.size();
        }

        /**
         * @param level   the level to buy (1 based)
         * @param players online players of the team
         */
        public int price(int level, int players) {
            int price = this.prices.get(level - 1) + this.perPlayer * Math.max(0, players - 1);
            if (level - 1 < this.max.size()) {
                price = Math.min(price, this.max.get(level - 1));
            }
            return price;
        }
    }

    public record ProgressSettings(String id, String name, String description, ProgressType type, int target, int reward,
                                   boolean team) {
    }

    public record Tip(int minWins, String text) {
    }

    private final FileConfiguration config;
    private final Material cookieBlock;
    private final Material towerMarker;
    private final Material goldMaterial;
    private final Map<TraderItem, Integer> traderPrices = new EnumMap<>(TraderItem.class);
    private final Map<MachineType, MachineSettings> machines = new EnumMap<>(MachineType.class);
    private final Map<Upgrade, UpgradeSettings> upgrades = new EnumMap<>(Upgrade.class);
    private final List<ProgressSettings> progress = new ArrayList<>();
    private final List<Tip> tips = new ArrayList<>();

    private KtConfig(FileConfiguration config, Logger logger) {
        this.config = config;
        Names.init(config.getString("names.builder", "Baumeister"), config.getString("names.apprentice", "Lehrling"));
        this.cookieBlock = material(config.getString("cookie-block"), Material.BRICKS, logger);
        this.towerMarker = material(config.getString("setup.tower-marker"), Material.MAGENTA_GLAZED_TERRACOTTA, logger);
        this.goldMaterial = material(config.getString("gold.material"), Material.GOLD_BLOCK, logger);

        for (TraderItem item : TraderItem.values()) {
            this.traderPrices.put(item, config.getInt("trader." + item.name(), 10));
        }
        for (MachineType type : MachineType.values()) {
            String path = "machines." + type.name() + ".";
            this.machines.put(type, new MachineSettings(config.getInt(path + "price", 50), config.getInt(path + "limit", 5),
                    Math.max(1, config.getInt(path + "build-seconds", 10)), Math.max(1, config.getInt(path + "interval-seconds", 10)),
                    config.getInt(path + "cookies", 1), config.getInt(path + "block-chance", 0)));
        }
        for (Upgrade upgrade : Upgrade.values()) {
            String path = "witch." + upgrade.name() + ".";
            List<Integer> prices = config.getIntegerList(path + "prices");
            if (prices.isEmpty()) {
                logger.warning("No prices for upgrade " + upgrade.name() + " - it costs 100 cookies");
                prices = List.of(100);
            }
            this.upgrades.put(upgrade, new UpgradeSettings(List.copyOf(prices), config.getInt(path + "per-player", 0),
                    List.copyOf(config.getIntegerList(path + "max"))));
        }
        for (Map<?, ?> entry : config.getMapList("progress")) {
            try {
                this.progress.add(new ProgressSettings(String.valueOf(entry.get("id")), String.valueOf(entry.get("name")),
                        String.valueOf(entry.get("description")), ProgressType.valueOf(String.valueOf(entry.get("type")).toUpperCase(Locale.ROOT)),
                        toInt(entry.get("target"), 1), toInt(entry.get("reward"), 0), Boolean.parseBoolean(String.valueOf(entry.get("team")))));
            } catch (IllegalArgumentException exception) {
                logger.warning("Invalid progress entry " + entry + ": " + exception.getMessage());
            }
        }
        for (Map<?, ?> entry : config.getMapList("tips")) {
            this.tips.add(new Tip(toInt(entry.get("min-wins"), 0), String.valueOf(entry.get("text"))));
        }
    }

    public static KtConfig load(FileConfiguration config, Logger logger) {
        return new KtConfig(config, logger);
    }

    private static Material material(@Nullable String name, Material fallback, Logger logger) {
        Material material = name != null ? Material.matchMaterial(name) : null;
        if (material == null || !material.isBlock()) {
            logger.warning("Invalid block " + name + " - using " + fallback.name());
            return fallback;
        }
        return material;
    }

    private static int toInt(@Nullable Object value, int fallback) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return value != null ? Integer.parseInt(value.toString()) : fallback;
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    // ---------------------------------------------------------------- general

    public boolean isSetupServer() {
        return this.config.getBoolean("setup-server", false);
    }

    public String getLobbyTask() {
        return this.config.getString("lobby-task", "Lobby");
    }

    public int getLobbyCountdown() {
        return this.config.getInt("lobby-countdown", 60);
    }

    public int getMaxGameMinutes() {
        return Math.max(1, this.config.getInt("max-game-minutes", 45));
    }

    public long getSpawnProtectionMillis() {
        return this.config.getLong("spawn-protection-seconds", 2) * 1000;
    }

    public int getProtectedRadius() {
        return this.config.getInt("protected-radius", 2);
    }

    public boolean isLegacyCombat() {
        return this.config.getBoolean("legacy-combat", true);
    }

    public int getWinCoins() {
        return this.config.getInt("coins.win", 100);
    }

    public int getGoodGameCoins() {
        return this.config.getInt("coins.gg", 10);
    }

    public Material getCookieBlock() {
        return this.cookieBlock;
    }

    // ---------------------------------------------------------------- setup and tower

    public Material getTowerMarker() {
        return this.towerMarker;
    }

    public int getMaxTowerBlocks() {
        return this.config.getInt("setup.max-tower-blocks", 2000);
    }

    public int getTowerCost(Variant variant) {
        return this.config.getInt("tower.cost." + variant.getName(), 750);
    }

    public int getRecommendedTowerBlocks(Variant variant) {
        return this.config.getInt("tower.recommended-blocks." + variant.getName(), 150);
    }

    public int getBuildTicks() {
        return Math.max(1, this.config.getInt("tower.build-ticks", 20));
    }

    public int getTowerAreaRadius() {
        return this.config.getInt("tower.area-radius", 8);
    }

    // ---------------------------------------------------------------- economy

    public Material getGoldMaterial() {
        return this.goldMaterial;
    }

    public int getGoldCookiesMin() {
        return this.config.getInt("gold.cookies-min", 1);
    }

    public int getGoldCookiesMax() {
        return Math.max(this.getGoldCookiesMin(), this.config.getInt("gold.cookies-max", 3));
    }

    public int getGoldRespawnSeconds() {
        return this.config.getInt("gold.respawn-seconds", 2);
    }

    public int getDeathDropPercent() {
        return this.config.getInt("death-drop-percent", 50);
    }

    public int getCookieBlockGrowSeconds() {
        return Math.max(1, this.config.getInt("cookie-blocks.grow-seconds", 30));
    }

    public int getCookieBlockCookies() {
        return this.config.getInt("cookie-blocks.cookies", 1);
    }

    public int getCookieBlockChance() {
        return this.config.getInt("cookie-blocks.block-chance", 10);
    }

    public int getCookieBlockBreakCookies() {
        return this.config.getInt("cookie-blocks.break-cookies", 1);
    }

    public int getCookieBlockValue() {
        return this.config.getInt("cookie-blocks.value", 2);
    }

    public int getBreakerChance() {
        return this.config.getInt("cookie-blocks.breaker-chance", 25);
    }

    public int getBreakerUses() {
        return this.config.getInt("cookie-blocks.breaker-uses", 20);
    }

    public int getAbandonedProduction() {
        return this.config.getInt("abandoned-production", 50);
    }

    // ---------------------------------------------------------------- rain

    public int getRainMinInterval() {
        return Math.max(10, this.config.getInt("rain.min-interval-seconds", 180));
    }

    public int getRainMaxInterval() {
        return Math.max(this.getRainMinInterval(), this.config.getInt("rain.max-interval-seconds", 360));
    }

    public int getRainDuration() {
        return Math.max(1, this.config.getInt("rain.duration-seconds", 10));
    }

    public int getRainHeight() {
        return this.config.getInt("rain.height", 12);
    }

    /** @return [min, max] cookies of one rain */
    public int[] getRainAmount(Variant variant) {
        List<Integer> amount = this.config.getIntegerList("rain.amount." + variant.getName());
        if (amount.size() < 2) {
            return new int[]{150, 250};
        }
        return new int[]{amount.get(0), Math.max(amount.get(0), amount.get(1))};
    }

    // ---------------------------------------------------------------- radii and items

    public int getBaseRadius() {
        return this.config.getInt("radius.base", 12);
    }

    public int getMachineRadius() {
        return this.config.getInt("radius.machine", 5);
    }

    public int getItemSeconds(String key, int fallback) {
        return this.config.getInt("items." + key, fallback);
    }

    public int getTntFuseTicks() {
        return this.config.getInt("items.tnt-fuse-ticks", 40);
    }

    public int getTowerHeight() {
        return this.config.getInt("items.tower-height", 4);
    }

    public TraderItem.ItemSettings getItemSettings() {
        return new TraderItem.ItemSettings(this.getItemSeconds("invisibility-seconds", 30), this.getBreakerUses());
    }

    // ---------------------------------------------------------------- shops

    public int getTraderPrice(TraderItem item) {
        return this.traderPrices.get(item);
    }

    public MachineSettings getMachine(MachineType type) {
        return this.machines.get(type);
    }

    public UpgradeSettings getUpgrade(Upgrade upgrade) {
        return this.upgrades.get(upgrade);
    }

    /**
     * @return the value of an upgrade effect at the given level (1 based), 0 below level one
     */
    public int getEffect(String key, int level) {
        if (level <= 0) {
            return 0;
        }
        List<Integer> values = this.config.getIntegerList("upgrade-effects." + key);
        if (values.isEmpty()) {
            return this.config.getInt("upgrade-effects." + key, 0);
        }
        return values.get(Math.min(level, values.size()) - 1);
    }

    public int getDiscountPercent() {
        return this.config.getInt("upgrade-effects.discount-percent", 30);
    }

    public int getHealingSeconds() {
        return Math.max(1, this.config.getInt("upgrade-effects.healing-seconds", 4));
    }

    public int getStrengthBonusPercent() {
        return this.config.getInt("upgrade-effects.strength-bonus-percent", 50);
    }

    // ---------------------------------------------------------------- progress and tips

    public List<ProgressSettings> getProgress() {
        return this.progress;
    }

    public List<Tip> getTips() {
        return this.tips;
    }

    public int getTipsInterval() {
        return Math.max(5, this.config.getInt("tips-interval-seconds", 30));
    }
}
