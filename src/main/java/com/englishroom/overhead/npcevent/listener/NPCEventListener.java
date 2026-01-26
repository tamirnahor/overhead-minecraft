package com.englishroom.overhead.npcevent.listener;

import com.englishroom.overhead.npcevent.NPCEventManager;
import com.englishroom.overhead.npcevent.model.NPCEventConfig;
import com.englishroom.overhead.npcevent.model.NPCEventSession;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

import java.util.Optional;

/**
 * Listener for NPC Event protection and mechanics.
 */
public class NPCEventListener implements Listener {
    
    private final NPCEventManager manager;
    
    public NPCEventListener(NPCEventManager manager) {
        this.manager = manager;
    }
    
    // ==================== Block Protection ====================
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        Optional<NPCEventSession> sessionOpt = manager.getPlayerSession(player.getUniqueId());
        
        if (sessionOpt.isEmpty()) return;
        
        NPCEventConfig config = sessionOpt.get().getConfig();
        if (!config.isAllowBreak()) {
            event.setCancelled(true);
        }
    }
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        Optional<NPCEventSession> sessionOpt = manager.getPlayerSession(player.getUniqueId());
        
        if (sessionOpt.isEmpty()) return;
        
        NPCEventConfig config = sessionOpt.get().getConfig();
        if (!config.isAllowBuild()) {
            event.setCancelled(true);
        }
    }
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        Player player = event.getPlayer();
        Optional<NPCEventSession> sessionOpt = manager.getPlayerSession(player.getUniqueId());
        
        if (sessionOpt.isEmpty()) return;
        
        NPCEventConfig config = sessionOpt.get().getConfig();
        if (!config.isAllowBuild()) {
            event.setCancelled(true);
        }
    }
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onBucketFill(PlayerBucketFillEvent event) {
        Player player = event.getPlayer();
        Optional<NPCEventSession> sessionOpt = manager.getPlayerSession(player.getUniqueId());
        
        if (sessionOpt.isEmpty()) return;
        
        NPCEventConfig config = sessionOpt.get().getConfig();
        if (!config.isAllowBreak()) {
            event.setCancelled(true);
        }
    }
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onItemDrop(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        Optional<NPCEventSession> sessionOpt = manager.getPlayerSession(player.getUniqueId());
        
        if (sessionOpt.isEmpty()) return;
        
        // Prevent item drops during events
        event.setCancelled(true);
    }
    
    // ==================== PVP Control ====================
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        // Check if damage is player vs player
        if (!(event.getEntity() instanceof Player)) return;
        
        Player victim = (Player) event.getEntity();
        Optional<NPCEventSession> sessionOpt = manager.getPlayerSession(victim.getUniqueId());
        
        if (sessionOpt.isEmpty()) return;
        
        NPCEventSession session = sessionOpt.get();
        
        // Get the actual attacker (could be through projectile)
        Player attacker = null;
        if (event.getDamager() instanceof Player) {
            attacker = (Player) event.getDamager();
        } else if (event.getDamager() instanceof org.bukkit.entity.Projectile) {
            org.bukkit.entity.Projectile proj = (org.bukkit.entity.Projectile) event.getDamager();
            if (proj.getShooter() instanceof Player) {
                attacker = (Player) proj.getShooter();
            }
        }
        
        // If PVP is disabled and attacker is a player in the same session
        if (attacker != null && !session.getConfig().isAllowPvp()) {
            if (session.getPlayers().contains(attacker.getUniqueId())) {
                event.setCancelled(true);
            }
        }
    }
    
    // ==================== NPC Damage Protection ====================
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onNPCDamage(EntityDamageEvent event) {
        Entity entity = event.getEntity();
        
        // Check if this is an NPC from any session
        for (NPCEventSession session : manager.getActiveSessions()) {
            if (session.getNpcEntity() != null && session.getNpcEntity().equals(entity)) {
                // NPC is immortal - heal it
                if (entity instanceof org.bukkit.entity.LivingEntity) {
                    org.bukkit.entity.LivingEntity living = (org.bukkit.entity.LivingEntity) entity;
                    living.setHealth(living.getMaxHealth());
                }
                // Don't cancel the event so knockback still works
                return;
            }
        }
    }
    
    // ==================== Death Handling ====================
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        Optional<NPCEventSession> sessionOpt = manager.getPlayerSession(player.getUniqueId());
        
        if (sessionOpt.isEmpty()) return;
        
        NPCEventSession session = sessionOpt.get();
        
        // Clear drops
        event.getDrops().clear();
        event.setDroppedExp(0);
        
        // Handle death based on session config
        manager.getEventService().handlePlayerDeath(session, player);
    }
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Optional<NPCEventSession> sessionOpt = manager.getPlayerSession(player.getUniqueId());
        
        if (sessionOpt.isEmpty()) return;
        
        // Player died in an NPC event - respawn at t_hub
        // (The handlePlayerDeath method will teleport them properly after delay)
        org.bukkit.World hubWorld = org.bukkit.Bukkit.getWorld("t_hub");
        if (hubWorld != null) {
            event.setRespawnLocation(hubWorld.getSpawnLocation());
        }
    }
    
    // ==================== Mob Death Tracking ====================
    
    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        Entity entity = event.getEntity();
        
        // Check if this is a mob from any session
        for (NPCEventSession session : manager.getActiveSessions()) {
            if (session.getSpawnedMobs().contains(entity)) {
                session.removeSpawnedMob(entity);
                return;
            }
        }
    }
    
    // ==================== Player Quit ====================
    
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        Optional<NPCEventSession> sessionOpt = manager.getPlayerSession(player.getUniqueId());
        
        if (sessionOpt.isEmpty()) return;
        
        NPCEventSession session = sessionOpt.get();
        
        // Use the new disconnect handling method which:
        // - Marks player as LEFT (game over for them)
        // - Notifies remaining players
        // - Checks if all players are dead/disconnected to abort session
        manager.getEventService().handlePlayerDisconnect(session, player);
    }
}

