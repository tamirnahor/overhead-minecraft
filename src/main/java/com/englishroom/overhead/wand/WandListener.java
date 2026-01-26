package com.englishroom.overhead.wand;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.gui.GUIManager;

/**
 * Listens for wand interactions with players.
 */
public class WandListener implements Listener {
    
    private final OverheadCursorPlugin plugin;
    private final WandManager wandManager;
    private final GUIManager guiManager;
    
    public WandListener(OverheadCursorPlugin plugin, WandManager wandManager, GUIManager guiManager) {
        this.plugin = plugin;
        this.wandManager = wandManager;
        this.guiManager = guiManager;
    }
    
    @EventHandler
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
        // Only handle main hand interactions
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        
        Player player = event.getPlayer();
        Entity target = event.getRightClicked();
        
        // Must be OP
        if (!player.isOp()) {
            return;
        }
        
        // Check if player is holding the wand
        if (!wandManager.isWand(player.getInventory().getItemInMainHand())) {
            return;
        }
        
        // Target must be a player
        if (!(target instanceof Player targetPlayer)) {
            return;
        }
        
        // Cancel the event to prevent other interactions
        event.setCancelled(true);
        
        // Open the player details GUI
        guiManager.openPlayerDetailsGUI(player, targetPlayer);
    }
    
    /**
     * Prevent dropping the wand.
     */
    @EventHandler
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        ItemStack droppedItem = event.getItemDrop().getItemStack();
        if (wandManager.isWand(droppedItem)) {
            event.setCancelled(true);
        }
    }
    
    /**
     * Prevent swapping the wand to offhand.
     */
    @EventHandler
    public void onPlayerSwapHandItems(PlayerSwapHandItemsEvent event) {
        if (wandManager.isWand(event.getMainHandItem()) || wandManager.isWand(event.getOffHandItem())) {
            event.setCancelled(true);
        }
    }
    
    /**
     * Prevent moving the wand in inventory clicks (throwing from inventory).
     */
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getClick().isKeyboardClick()) {
            // Check if the wand is being number-keyed out or thrown
            ItemStack currentItem = event.getCurrentItem();
            if (currentItem != null && wandManager.isWand(currentItem)) {
                // Allow moving within inventory but not throwing
                if (event.getClickedInventory() == null || 
                    event.getClickedInventory() != event.getWhoClicked().getInventory()) {
                    event.setCancelled(true);
                }
            }
        }
        
        // Prevent clicking the wand outside inventory (which would throw it)
        if (event.getClickedInventory() == null) {
            ItemStack cursor = event.getCursor();
            if (cursor != null && wandManager.isWand(cursor)) {
                event.setCancelled(true);
            }
        }
    }
}

