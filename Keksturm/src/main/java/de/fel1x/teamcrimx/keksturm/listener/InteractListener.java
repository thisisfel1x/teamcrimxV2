package de.fel1x.teamcrimx.keksturm.listener;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.game.LobbyTransfer;
import de.fel1x.teamcrimx.crimxpaper.game.vote.MapVote;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.keksturm.arena.NpcType;
import de.fel1x.teamcrimx.keksturm.event.ProgressType;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
import de.fel1x.teamcrimx.keksturm.game.KtPlayer;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import de.fel1x.teamcrimx.keksturm.game.TeamColor;
import de.fel1x.teamcrimx.keksturm.inventory.ForcemapInventory;
import de.fel1x.teamcrimx.keksturm.machine.MachineManager;
import de.fel1x.teamcrimx.keksturm.machine.MachineType;
import de.fel1x.teamcrimx.keksturm.upgrade.Upgrade;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;


/**
 * Lobby items, the NPCs of the bases and placing machines.
 */
public class InteractListener implements Listener {

    private final Keksturm plugin;

    public InteractListener(Keksturm plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void on(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        KtMatch match = this.plugin.getMatch(player);
        if (match == null || match.getGameOrNull() == null) {
            event.setCancelled(true);
            return;
        }
        Gamestate gamestate = match.getGamestate();

        if (gamestate.isLobbyPhase() || gamestate == Gamestate.ENDING) {
            event.setCancelled(true);
            if (event.getHand() != EquipmentSlot.HAND || !event.getAction().isRightClick()) {
                return;
            }
            ItemStack item = event.getItem();
            if (LobbyItems.TEAMS.isSimilar(item)) {
                match.getTeamSelector().open(player);
            } else if (LobbyItems.FORCEMAP.isSimilar(item) && player.hasPermission(ForcemapInventory.PERMISSION)) {
                match.getForcemapInventory().open(player);
            } else if (MapVote.HOTBAR_ITEM.isSimilar(item) && match.getMapVote() != null) {
                match.getMapVote().open(player);
            } else if (LobbyItems.PARTICLES.isSimilar(item)) {
                player.performCommand("toggleparticle");
            } else if (LobbyItems.LEAVE.isSimilar(item)) {
                LobbyTransfer.send(player.getUniqueId(), this.plugin.getKtConfig().getLobbyTask());
            }
            return;
        }

        KtGame game = match.getGame();
        KtTeam team = game.getTeam(player);
        if (team == null) {
            event.setCancelled(true);
            return;
        }
        if (event.getAction() == Action.PHYSICAL) {
            return;
        }
        Block block = event.getClickedBlock();
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && block != null && event.getHand() == EquipmentSlot.HAND) {
            MachineType type = match.getMachineManager().getType(event.getItem());
            if (type != null) {
                event.setCancelled(true);
                this.placeMachine(match, player, game, team, type, block, event.getItem());
                return;
            }
            // chests, furnaces etc. of the map are decoration
            if (block.getState(false) instanceof InventoryHolder) {
                event.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
            }
        }
    }

    private void placeMachine(KtMatch match, Player player, KtGame game, KtTeam team, MachineType type, Block block, @Nullable ItemStack item) {
        if (item == null) {
            return;
        }
        MachineManager.PlaceResult result = match.getMachineManager().place(game, team, type, block);
        switch (result) {
            case SUCCESS -> {
                item.setAmount(item.getAmount() - 1);
                team.audience().sendMessage(Messages.info(Keksturm.PREFIX, player.displayName(), " baut ",
                        Messages.hl(type.getDisplayName())));
                match.getProgress().add(player, ProgressType.MACHINE_PLACED, 1);
            }
            case OUTSIDE_AREA -> player.sendMessage(Messages.error(Keksturm.PREFIX, "Maschinen kannst du nur auf den Maschinenflächen deiner Basis bauen"));
            case BLOCKED -> player.sendMessage(Messages.error(Keksturm.PREFIX, "Hier ist nicht genug Platz für die Maschine"));
            case OVERLAPS -> player.sendMessage(Messages.error(Keksturm.PREFIX, "Hier steht schon eine Maschine"));
        }
    }

    // ---------------------------------------------------------------- NPCs

    @EventHandler(priority = EventPriority.LOW)
    public void on(PlayerInteractEntityEvent event) {
        Entity entity = event.getRightClicked();
        KtMatch match = this.plugin.getMatch(entity);
        if (match == null || !match.getNpcs().isNpc(entity)) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        KtTeam team = this.ownTeam(match, player, entity);
        NpcType type = match.getNpcs().getType(entity);
        if (team == null || type == null) {
            return;
        }
        switch (type) {
            case TRADER -> match.getTraderGui().open(player, team);
            case WITCH -> match.getWitchGui().open(player, team);
            case BANKER -> match.getBankerGui().open(player, team);
            case BUILDER -> match.getBuilderGui().open(player, team);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void on(PlayerInteractAtEntityEvent event) {
        KtMatch match = this.plugin.getMatch(event.getRightClicked());
        if (match != null && match.getNpcs().isNpc(event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    // left click on the banker deposits everything with "Einfaches Einzahlen"
    @EventHandler(priority = EventPriority.LOWEST)
    public void on(EntityDamageByEntityEvent event) {
        Entity entity = event.getEntity();
        KtMatch match = this.plugin.getMatch(entity);
        if (match == null || !match.getNpcs().isNpc(entity)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getDamager() instanceof Player player) || match.getNpcs().getType(entity) != NpcType.BANKER) {
            return;
        }
        KtTeam team = this.ownTeam(match, player, entity);
        if (team != null && team.has(Upgrade.EASY_DEPOSIT)) {
            match.getBankerGui().deposit(player, team);
        }
    }

    /**
     * @return the team of the player if the NPC belongs to it and the round is running
     */
    private @Nullable KtTeam ownTeam(KtMatch match, Player player, Entity npc) {
        if (match.getGamestate() != Gamestate.INGAME || !match.contains(player)) {
            return null;
        }
        KtGame game = match.getGame();
        KtPlayer ktPlayer = game.get(player);
        KtTeam team = game.getTeam(player);
        TeamColor npcTeam = match.getNpcs().getTeam(npc);
        if (ktPlayer == null || team == null) {
            return null;
        }
        if (npcTeam != team.getColor()) {
            player.sendMessage(Messages.error(Keksturm.PREFIX, "Das ist nicht die Basis deines Teams"));
            return null;
        }
        return team;
    }

    @EventHandler
    public void on(PlayerArmorStandManipulateEvent event) {
        event.setCancelled(true);
    }
}
