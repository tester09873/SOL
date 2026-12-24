package me.sol.lobby;

import me.sol.Main;
import me.sol.Messages;
import me.sol.game.QueueManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;

public final class NpcManager implements Listener {
    private final Messages messages;
    private final QueueManager queue;
    private final NamespacedKey key;

    public NpcManager(Main plugin, Messages messages, QueueManager queue) {
        this.messages = messages;
        this.queue = queue;
        this.key = new NamespacedKey(plugin, "join_npc");
    }

    public boolean isNpc(Entity entity) {
        return entity.getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    public void place(Location at) {
        // Removes the old one if it is loaded
        for (World world : Bukkit.getWorlds()) {
            for (Villager old : world.getEntitiesByClass(Villager.class)) {
                if (isNpc(old)) old.remove();
            }
        }
        at.getWorld().spawn(at, Villager.class, npc -> {
            npc.setAI(false);
            npc.setInvulnerable(true);
            npc.setSilent(true);
            npc.setPersistent(true);
            npc.setRemoveWhenFarAway(false);
            npc.setCollidable(false);
            npc.customName(messages.get("npc-name"));
            npc.setCustomNameVisible(true);
            npc.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        });
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(PlayerInteractEntityEvent event) {
        if (!isNpc(event.getRightClicked())) return;
        event.setCancelled(true);
        // The event fires once per hand
        if (event.getHand() == EquipmentSlot.HAND && event.getPlayer().hasPermission("sol.player")) {
            queue.toggle(event.getPlayer());
        }
    }
}
