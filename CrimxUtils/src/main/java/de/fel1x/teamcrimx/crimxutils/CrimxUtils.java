package de.fel1x.teamcrimx.crimxutils;

import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxutils.command.WorldCommand;
import de.fel1x.teamcrimx.crimxutils.world.WorldRegistry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;

/**
 * Admin utilities for every server of the network. For now: world management ({@code /world}),
 * a small replacement for Multiverse.
 */
public final class CrimxUtils extends JavaPlugin {

    public static final Component PREFIX = Prefix.of("Welten", NamedTextColor.DARK_GREEN);

    private WorldRegistry registry;

    @Override
    public void onEnable() {
        this.saveDefaultConfig();
        this.registry = new WorldRegistry(this);
        this.registry.loadAutoloaded();

        WorldCommand worldCommand = new WorldCommand(this);
        PluginCommand command = Objects.requireNonNull(this.getCommand("world"));
        command.setExecutor(worldCommand);
        command.setTabCompleter(worldCommand);
    }

    public WorldRegistry getRegistry() {
        return this.registry;
    }
}
