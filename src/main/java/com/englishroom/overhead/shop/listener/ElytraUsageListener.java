package com.englishroom.overhead.shop.listener;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.shop.ShopManager;
import com.englishroom.overhead.shop.model.PlayerPurchase;
import com.englishroom.overhead.shop.model.ShopItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks elytra usage for purchased elytras.
 * Counts uses and handles expiration.
 */
public class ElytraUsageListener implements Listener {
    
    private final OverheadCursorPlugin plugin;
    private final ShopManager shopManager;
    
    // Track players who are currently gliding to count usage
    private final Map<UUID, Long> glideStartTime = new ConcurrentHashMap<>();
    
    // Track last use count notification to prevent spam
    private final Map<UUID, Integer> lastNotifiedUses = new ConcurrentHashMap<>();
    
    public ElytraUsageListener(OverheadCursorPlugin plugin, ShopManager shopManager) {
        this.plugin = plugin;
        this.shopManager = shopManager;
    }
    
    /**
     * Handle player starting or stopping gliding.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onToggleGlide(EntityToggleGlideEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        
        UUID playerUUID = player.getUniqueId();
        
        if (event.isGliding()) {
            // Player started gliding
            handleGlideStart(player);
        } else {
            // Player stopped gliding
            handleGlideStop(player);
        }
    }
    
    /**
     * Handle when a player starts gliding.
     */
    private void handleGlideStart(Player player) {
        UUID playerUUID = player.getUniqueId();
        
        // Check if player has an active elytra purchase
        if (!shopManager.hasActiveElytra(playerUUID)) {
            // Player is using their own elytra (not from shop) - allow it
            // Or they have no elytra purchase at all
            return;
        }
        
        // Check if the elytra being used is shop-purchased
        // For now, we track all elytra usage if they have a purchase
        
        // Record start time
        glideStartTime.put(playerUUID, System.currentTimeMillis());
        
        // Count this as one use (starting a glide session)
        boolean stillValid = shopManager.recordElytraUse(playerUUID);
        
        if (!stillValid) {
            // Elytra has expired (no uses left)
            handleElytraExpired(player);
        } else {
            // Notify player of remaining uses (every 10 uses)
            notifyRemainingUses(player);
        }
    }
    
    /**
     * Handle when a player stops gliding.
     */
    private void handleGlideStop(Player player) {
        UUID playerUUID = player.getUniqueId();
        
        // Remove from tracking
        glideStartTime.remove(playerUUID);
    }
    
    /**
     * Handle when an elytra purchase expires.
     */
    private void handleElytraExpired(Player player) {
        // Get the item for the expiration message
        ShopItem elytraItem = shopManager.getItem("elytra");
        if (elytraItem != null) {
            shopManager.handleItemExpiration(player, elytraItem);
        }
        
        // Remove the elytra
        removeElytraFromPlayer(player);
        
        // Stop the player's glide
        player.setGliding(false);
    }
    
    /**
     * Notify player of remaining uses (but not too frequently).
     */
    private void notifyRemainingUses(Player player) {
        UUID playerUUID = player.getUniqueId();
        
        Optional<PlayerPurchase> purchaseOpt = shopManager.getPurchaseRepository()
                .getPurchase(playerUUID, "elytra");
        
        if (purchaseOpt.isEmpty()) return;
        
        int remaining = purchaseOpt.get().getUsesRemaining();
        if (remaining < 0) return; // Unlimited
        
        Integer lastNotified = lastNotifiedUses.get(playerUUID);
        
        // Notify at specific thresholds
        if (shouldNotify(remaining, lastNotified)) {
            lastNotifiedUses.put(playerUUID, remaining);
            
            // Different messages based on remaining uses
            if (remaining <= 5) {
                player.sendMessage(Component.text("⚠ נותרו לך רק " + remaining + " טיסות עם האליטרה!")
                        .color(NamedTextColor.RED));
            } else if (remaining <= 20) {
                player.sendMessage(Component.text("נותרו לך " + remaining + " טיסות עם האליטרה")
                        .color(NamedTextColor.YELLOW));
            } else if (remaining % 25 == 0) {
                player.sendMessage(Component.text("נותרו לך " + remaining + " טיסות עם האליטרה")
                        .color(NamedTextColor.GRAY));
            }
        }
    }
    
    /**
     * Determine if we should notify based on remaining uses.
     */
    private boolean shouldNotify(int remaining, Integer lastNotified) {
        if (lastNotified == null) return remaining <= 5 || remaining % 25 == 0;
        
        // Always notify at low counts
        if (remaining <= 5 && remaining != lastNotified) return true;
        
        // Notify every 25 uses
        if (remaining % 25 == 0 && remaining != lastNotified) return true;
        
        // Notify when crossing threshold from above
        if (lastNotified > 20 && remaining <= 20) return true;
        if (lastNotified > 5 && remaining <= 5) return true;
        
        return false;
    }
    
    /**
     * Remove elytra from player.
     */
    private void removeElytraFromPlayer(Player player) {
        // Check chestplate slot
        if (player.getInventory().getChestplate() != null && 
            player.getInventory().getChestplate().getType() == Material.ELYTRA) {
            player.getInventory().setChestplate(null);
            return;
        }
        
        // Check inventory
        for (int i = 0; i < player.getInventory().getSize(); i++) {
            var item = player.getInventory().getItem(i);
            if (item != null && item.getType() == Material.ELYTRA) {
                player.getInventory().setItem(i, null);
                return;
            }
        }
    }
    
    /**
     * Check player's elytra status when they join.
     */
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID playerUUID = player.getUniqueId();
        
        // Schedule a check after a short delay
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            
            // Check if their elytra purchase has expired
            shopManager.checkExpirations(player);
            
            // If they have an elytra but no active purchase, remove it
            // (This handles cases where elytra was kept after expiration)
            if (!shopManager.hasActiveElytra(playerUUID)) {
                // Check if they're wearing/holding a shop elytra
                // For simplicity, we only track purchased elytras
            }
        }, 20L);
    }
    
    /**
     * Clean up when player quits.
     */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID playerUUID = event.getPlayer().getUniqueId();
        glideStartTime.remove(playerUUID);
        lastNotifiedUses.remove(playerUUID);
    }
}

