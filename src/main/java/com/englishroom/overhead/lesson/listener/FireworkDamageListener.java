package com.englishroom.overhead.lesson.listener;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Listener that prevents damage from "safe" fireworks spawned by the lesson system.
 * Also marks fireworks launched from safe firework items as safe.
 */
public final class FireworkDamageListener implements Listener {
    private final Plugin plugin;
    private final NamespacedKey safeFireworkKey;

    public FireworkDamageListener(Plugin plugin) {
        this.plugin = plugin;
        this.safeFireworkKey = new NamespacedKey(plugin, "safe_firework");
    }

    @EventHandler
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (event.getDamager().getType() != EntityType.FIREWORK_ROCKET) {
            return;
        }
        
        Firework firework = (Firework) event.getDamager();
        if (firework.hasMetadata("safe_firework")) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (event.getEntity().getType() != EntityType.FIREWORK_ROCKET) {
            return;
        }
        
        Firework firework = (Firework) event.getEntity();
        
        if (!(event.getEntity().getShooter() instanceof Player player)) {
            return;
        }
        
        ItemStack itemInHand = player.getInventory().getItemInMainHand();
        if (itemInHand == null || itemInHand.getType() != Material.FIREWORK_ROCKET) {
            return;
        }
        
        if (!(itemInHand.getItemMeta() instanceof FireworkMeta meta)) {
            return;
        }
        
        if (meta.getPersistentDataContainer().has(this.safeFireworkKey, PersistentDataType.BYTE)) {
            firework.setMetadata("safe_firework", new FixedMetadataValue(this.plugin, true));
        }
    }
}

