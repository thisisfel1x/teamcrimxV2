package de.fel1x.teamcrimx.crimxpaper.command;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.nick.NickSkin;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.nick.Nick;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * {@code /nickskin <add [spieler]|count|clear>}: the skin pool of the nick system. A skin is taken
 * from an online player (their real skin, also if they are nicked) or looked up by name.
 */
public class NickSkinCommand implements TabExecutor {

    private final CrimxPaper plugin;

    public NickSkinCommand(CrimxPaper plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        String sub = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        switch (sub) {
            case "add" -> this.add(sender, args.length > 1 ? args[1] : null);
            case "count" -> Tasks.async(() -> CrimxAPI.get().nicks().countSkins(), count ->
                    sender.sendMessage(Messages.info(Prefix.NICK, "Im Skin-Pool sind ", Messages.hl(count + " Skins"))));
            case "clear" -> Tasks.async(() -> CrimxAPI.get().nicks().clearSkins(), removed ->
                    sender.sendMessage(Messages.info(Prefix.NICK, Messages.hl(removed + " Skins"), " wurden entfernt")));
            default -> sender.sendMessage(Messages.error(Prefix.NICK, "Nutzung: /" + label + " <add [spieler]|count|clear>"));
        }
        return true;
    }

    private void add(CommandSender sender, @Nullable String name) {
        Player online = name != null ? Bukkit.getPlayerExact(name) : sender instanceof Player player ? player : null;
        if (name == null && online == null) {
            sender.sendMessage(Messages.error(Prefix.NICK, "Gib einen Spieler an"));
            return;
        }
        String addedBy = sender.getName();
        if (online != null) {
            Nick nick = this.plugin.getNickManager().get(online.getUniqueId());
            ProfileProperty textures = nick != null ? nick.realTextures() : textures(online.getPlayerProfile()).orElse(null);
            this.save(sender, textures, addedBy);
            return;
        }
        // looked up through Paper's profile API
        sender.sendMessage(Messages.info(Prefix.NICK, "Der Skin von ", Messages.hl(name), " wird gesucht"));
        PlayerProfile profile = Bukkit.createProfile(name);
        Tasks.async(() -> profile.complete(true) ? textures(profile).orElse(null) : null, textures -> this.save(sender, textures, addedBy));
    }

    private void save(CommandSender sender, @Nullable ProfileProperty textures, String addedBy) {
        if (textures == null || textures.getSignature() == null) {
            sender.sendMessage(Messages.error(Prefix.NICK, "Für diesen Spieler wurde kein signierter Skin gefunden"));
            return;
        }
        NickSkin skin = new NickSkin(textures.getValue(), textures.getSignature());
        Tasks.async(() -> CrimxAPI.get().nicks().addSkin(skin, addedBy), added -> sender.sendMessage(added
                ? Messages.success(Prefix.NICK, "Der Skin wurde zum Skin-Pool hinzugefügt")
                : Messages.error(Prefix.NICK, "Dieser Skin ist bereits im Skin-Pool")));
    }

    private static Optional<ProfileProperty> textures(PlayerProfile profile) {
        return profile.getProperties().stream().filter(property -> property.getName().equals("textures")).findFirst();
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return Stream.of("add", "count", "clear").filter(value -> value.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("add")) {
            String typed = args[1].toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).filter(value -> value.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
        }
        return List.of();
    }
}
