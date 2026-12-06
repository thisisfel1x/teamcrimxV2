package de.fel1x.teamcrimx.crimxlobby.command;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import de.fel1x.teamcrimx.crimxlobby.npc.QuickJoinService;
import de.fel1x.teamcrimx.crimxpaper.game.SetupMode;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code /setupserver <spiel>} starts a server of a game in setup mode ({@link SetupMode}) and sends
 * the admin there as soon as it is online. Such a server plays no rounds and is never used by the
 * quick join, so no config file has to be changed.
 */
public class SetupServerCommand implements TabExecutor {

    private static final long POLL_TICKS = 40L;

    private final CrimxLobby plugin;
    private final long timeoutMillis;
    /** players waiting for their setup server */
    private final Set<UUID> waiting = ConcurrentHashMap.newKeySet();

    public SetupServerCommand(CrimxLobby plugin) {
        this.plugin = plugin;
        this.timeoutMillis = plugin.getConfig().getLong("quickjoin.start-timeout", 120) * 1000L;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        Map<String, String> tasks = this.plugin.getGameVariants().tasks();
        String task = args.length == 1 ? tasks.get(args[0].toLowerCase(Locale.ROOT)) : null;
        if (task == null) {
            player.sendMessage(Messages.error(QuickJoinService.PREFIX, "Nutzung: /" + label + " <" + String.join("|", tasks.keySet().stream().sorted().toList()) + ">"));
            return true;
        }
        UUID uniqueId = player.getUniqueId();
        if (!this.waiting.add(uniqueId)) {
            player.sendMessage(Messages.error(QuickJoinService.PREFIX, "Dein Setup-Server startet bereits"));
            return true;
        }
        player.sendMessage(Messages.info(QuickJoinService.PREFIX, "Ein ", Messages.hl(task), " Server im Setup-Modus wird gestartet"));
        Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> {
            String server = CrimxAPI.get().network().startServer(task, Map.of(SetupMode.PROPERTY, true));
            if (server == null) {
                this.waiting.remove(uniqueId);
                this.plugin.getLogger().warning("Could not start a setup server of task '" + task + "'");
                CrimxAPI.get().network().sendMessage(uniqueId, Messages.error(QuickJoinService.PREFIX, "Der Server konnte nicht gestartet werden"));
                return;
            }
            this.waitFor(uniqueId, server, System.currentTimeMillis());
        });
        return true;
    }

    // checks every two seconds whether the server is online, then connects the admin
    private void waitFor(UUID uniqueId, String server, long started) {
        BukkitTask[] task = new BukkitTask[1];
        task[0] = Bukkit.getScheduler().runTaskTimerAsynchronously(this.plugin, () -> {
            if (!CrimxAPI.get().network().isOnline(uniqueId)) {
                this.waiting.remove(uniqueId);
                task[0].cancel();
                return;
            }
            boolean online = CrimxAPI.get().network().getServers().stream()
                    .anyMatch(info -> info.name().equals(server) && info.online());
            if (online) {
                this.waiting.remove(uniqueId);
                task[0].cancel();
                CrimxAPI.get().network().sendMessage(uniqueId, Messages.success(QuickJoinService.PREFIX, "Dein Setup-Server ", Messages.hl(server), " ist bereit"));
                CrimxAPI.get().network().connect(uniqueId, server);
            } else if (System.currentTimeMillis() - started > this.timeoutMillis) {
                this.waiting.remove(uniqueId);
                task[0].cancel();
                CrimxAPI.get().network().sendMessage(uniqueId, Messages.error(QuickJoinService.PREFIX, "Der Server ", Messages.hl(server),
                        " ist nicht rechtzeitig gestartet"));
            }
        }, POLL_TICKS, POLL_TICKS);
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String typed = args[0].toLowerCase(Locale.ROOT);
        return this.plugin.getGameVariants().tasks().keySet().stream().filter(game -> game.startsWith(typed)).sorted().toList();
    }
}
