package me.sol.lobby;

import me.sol.Messages;
import me.sol.game.QueueManager;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.player.*;

public final class LobbyProtection implements Listener {
    private final LobbyManager lobby;
    private final QueueManager queue;
    private final Messages messages;

    public LobbyProtection(LobbyManager lobby, QueueManager queue, Messages messages) {
        this.lobby = lobby;
        this.queue = queue;
        this.messages = messages;
    }

    /** Admins in creative mode can still build the lobby. */
    private void guard(Entity who, Cancellable event) {
        if (!lobby.isLobby(who.getWorld())) return;
        if (who instanceof Player p && p.getGameMode() == GameMode.CREATIVE && p.hasPermission("sol.admin")) return;
        event.setCancelled(true);
    }

    @EventHandler public void onBreak(BlockBreakEvent e) { guard(e.getPlayer(), e); }
    @EventHandler public void onPlace(BlockPlaceEvent e) { guard(e.getPlayer(), e); }
    @EventHandler public void onInteract(PlayerInteractEvent e) {
        if (e.getClickedBlock() != null) guard(e.getPlayer(), e);
    }
    @EventHandler public void onEntity(PlayerInteractEntityEvent e) { guard(e.getPlayer(), e); }
    @EventHandler public void onArmorStand(PlayerArmorStandManipulateEvent e) { guard(e.getPlayer(), e); }
    @EventHandler public void onFill(PlayerBucketFillEvent e) { guard(e.getPlayer(), e); }
    @EventHandler public void onEmpty(PlayerBucketEmptyEvent e) { guard(e.getPlayer(), e); }
    @EventHandler public void onDrop(PlayerDropItemEvent e) { guard(e.getPlayer(), e); }
    @EventHandler public void onHanging(HangingBreakByEntityEvent e) {
        if (e.getRemover() != null) guard(e.getRemover(), e);
    }
    @EventHandler public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player)) guard(e.getDamager(), e);
    }
    @EventHandler public void onHunger(FoodLevelChangeEvent e) {
        if (lobby.isLobby(e.getEntity().getWorld())) e.setCancelled(true);
    }
    @EventHandler public void onExplode(EntityExplodeEvent e) {
        if (lobby.isLobby(e.getEntity().getWorld())) e.blockList().clear();
    }
    @EventHandler public void onBlockExplode(BlockExplodeEvent e) {
        if (lobby.isLobby(e.getBlock().getWorld())) e.blockList().clear();
    }

    @EventHandler
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player player) || !lobby.isLobby(player.getWorld())) return;
        // Let /kill work
        if (e.getCause() == EntityDamageEvent.DamageCause.KILL) return;
        e.setCancelled(true);
        Location spawn = lobby.spawn();
        if (e.getCause() == EntityDamageEvent.DamageCause.VOID && spawn != null) {
            player.setFallDistance(0);
            player.teleportAsync(spawn);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Location spawn = lobby.spawn();
        if (spawn != null) e.getPlayer().teleportAsync(spawn);
        messages.send(e.getPlayer(), "welcome");
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Location spawn = lobby.spawn();
        if (spawn != null) e.setRespawnLocation(spawn);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        queue.leave(e.getPlayer(), false);
    }
}
