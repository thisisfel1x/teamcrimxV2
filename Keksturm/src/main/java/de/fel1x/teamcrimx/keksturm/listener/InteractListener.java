package de.fel1x.teamcrimx.keksturm.listener;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.game.LobbyTransfer;
import de.fel1x.teamcrimx.crimxpaper.game.vote.MapVote;
import de.fel1x.teamcrimx.keksturm.Keksturm;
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
        Gamestate gamestate = this.plugin.getGamestate();

        if (gamestate.isLobbyPhase() || gamestate == Gamestate.ENDING) {
            event.setCancelled(true);
            if (event.getHand() != EquipmentSlot.HAND || !event.getAction().isRightClick()) {
                return;
            }
            ItemStack item = event.getItem();
            if (ConnectionListener.TEAMS.isSimilar(item)) {
                this.plugin.getTeamSelector().open(player);
            } else if (ConnectionListener.FORCEMAP.isSimilar(item) && player.hasPermission(ForcemapInventory.PERMISSION)) {
                this.plugin.getForcemapInventory().open(player);
            } else if (MapVote.HOTBAR_ITEM.isSimilar(item) && this.plugin.getMapVote() != null) {
                this.plugin.getMapVote().open(player);
            } else if (ConnectionListener.PARTICLES.isSimilar(item)) {
                player.performCommand("toggleparticle");
            } else if (ConnectionListener.LEAVE.isSimilar(item)) {
                LobbyTransfer.send(player.getUniqueId(), this.plugin.getKtConfig().getLobbyTask());
            }
            return;
        }

        KtGame game = this.plugin.getGame();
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
            MachineType type = this.plugin.getMachineManager().getType(event.getItem());
            if (type != null) {
                event.setCancelled(true);
                this.placeMachine(player, game, team, type, block, event.getItem());
                return;
            }
            // chests, furnaces etc. of the map are decoration
            if (block.getState(false) instanceof InventoryHolder) {
                event.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
            }
        }
    }

    private void placeMachine(Player player, KtGame game, KtTeam team, MachineType type, Block block, @Nullable ItemStack item) {
        if (item == null) {
            return;
        }
        MachineManager.PlaceResult result = this.plugin.getMachineManager().place(game, team, type, block);
        switch (result) {
            case SUCCESS -> {
                item.setAmount(item.getAmount() - 1);
                team.getMembers().forEach(member -> member.sendMessage(Messages.info(Keksturm.PREFIX, player.displayName(), " baut ",
                        Messages.hl(type.getDisplayName()))));
                this.plugin.getProgress().add(player, ProgressType.MACHINE_PLACED, 1);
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
        if (!this.plugin.getNpcs().isNpc(entity)) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        KtTeam team = this.ownTeam(player, entity);
        NpcType type = this.plugin.getNpcs().getType(entity);
        if (team == null || type == null) {
            return;
        }
        switch (type) {
            case TRADER -> this.plugin.getTraderGui().open(player, team);
            case WITCH -> this.plugin.getWitchGui().open(player, team);
            case BANKER -> this.plugin.getBankerGui().open(player, team);
            case BUILDER -> this.plugin.getBuilderGui().open(player, team);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void on(PlayerInteractAtEntityEvent event) {
        if (this.plugin.getNpcs().isNpc(event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    // left click on the banker deposits everything with "Einfaches Einzahlen"
    @EventHandler(priority = EventPriority.LOWEST)
    public void on(EntityDamageByEntityEvent event) {
        Entity entity = event.getEntity();
        if (!this.plugin.getNpcs().isNpc(entity)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getDamager() instanceof Player player) || this.plugin.getNpcs().getType(entity) != NpcType.BANKER) {
            return;
        }
        KtTeam team = this.ownTeam(player, entity);
        if (team != null && team.has(Upgrade.EASY_DEPOSIT)) {
            this.plugin.getBankerGui().deposit(player, team);
        }
    }

    /**
     * @return the team of the player if the NPC belongs to it and the round is running
     */
    private @Nullable KtTeam ownTeam(Player player, Entity npc) {
        if (this.plugin.getGamestate() != Gamestate.INGAME) {
            return null;
        }
        KtGame game = this.plugin.getGame();
        KtPlayer ktPlayer = game.get(player);
        KtTeam team = game.getTeam(player);
        TeamColor npcTeam = this.plugin.getNpcs().getTeam(npc);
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
