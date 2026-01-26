package com.englishroom.overhead.shop.listener;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.shop.ShopGUIManager;
import com.englishroom.overhead.shop.ShopManager;
import com.englishroom.overhead.shop.model.ShopCategory;
import com.englishroom.overhead.shop.model.ShopItem;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Handles GUI click events for the shop system.
 */
public class ShopGUIListener implements Listener {
    
    private final OverheadCursorPlugin plugin;
    private final ShopManager shopManager;
    private final ShopGUIManager guiManager;
    
    // Track which category each player was viewing (for back navigation)
    private final Map<UUID, ShopCategory> playerLastCategory = new HashMap<>();
    
    // Track which item is being confirmed
    private final Map<UUID, String> playerConfirmingItem = new HashMap<>();
    
    public ShopGUIListener(OverheadCursorPlugin plugin, ShopManager shopManager, ShopGUIManager guiManager) {
        this.plugin = plugin;
        this.shopManager = shopManager;
        this.guiManager = guiManager;
    }
    
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        
        String title = getPlainTitle(event);
        
        // Handle main shop GUI
        if (title.equals(ShopGUIManager.MAIN_SHOP_TITLE)) {
            event.setCancelled(true);
            handleMainShopClick(player, event);
            return;
        }
        
        // Handle category shop GUI
        if (title.startsWith(ShopGUIManager.CATEGORY_PREFIX)) {
            event.setCancelled(true);
            handleCategoryShopClick(player, event, title);
            return;
        }
        
        // Handle confirmation GUI
        if (title.equals(ShopGUIManager.CONFIRM_TITLE)) {
            event.setCancelled(true);
            handleConfirmationClick(player, event);
            return;
        }
    }
    
    /**
     * Handle clicks in the main shop GUI.
     */
    private void handleMainShopClick(Player player, InventoryClickEvent event) {
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.GRAY_STAINED_GLASS_PANE) {
            return;
        }
        
        String currentWorld = player.getWorld().getName().toLowerCase();
        
        // Player head clicked - open quests GUI
        if (clicked.getType() == Material.PLAYER_HEAD) {
            player.closeInventory();
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.0f);
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (plugin.getBookGUIManager() != null) {
                    plugin.getBookGUIManager().openQuestsGUI(player);
                }
            }, 1L);
            return;
        }
        
        // Check for category buttons
        for (ShopCategory category : ShopCategory.values()) {
            // Check by icon OR by barrier (for unavailable categories)
            if (clicked.getType() == category.getIcon() || 
                (clicked.getType() == Material.BARRIER && isCategoryButton(clicked, category))) {
                
                // Check world restriction
                if (!category.isAvailableInWorld(currentWorld)) {
                    player.sendMessage(net.kyori.adventure.text.Component.text(category.getWorldRestrictionMessage()));
                    player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 0.8f);
                    return;
                }
                
                player.closeInventory();
                playerLastCategory.put(player.getUniqueId(), category);
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> 
                    guiManager.openCategoryShop(player, category), 1L);
                return;
            }
        }
        
        // Back button (arrow)
        if (clicked.getType() == Material.ARROW) {
            player.closeInventory();
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.0f);
            // Return to Book of Courage
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (plugin.getBookGUIManager() != null) {
                    plugin.getBookGUIManager().openMainGUI(player);
                }
            }, 1L);
        }
    }
    
    /**
     * Check if a barrier item is representing a specific category button.
     */
    private boolean isCategoryButton(ItemStack item, ShopCategory category) {
        if (item == null || !item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta == null || !meta.hasDisplayName()) return false;
        
        String displayName = PlainTextComponentSerializer.plainText().serialize(meta.displayName());
        return displayName.contains(category.getDisplayName());
    }
    
    /**
     * Handle clicks in a category shop GUI.
     */
    private void handleCategoryShopClick(Player player, InventoryClickEvent event, String title) {
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.GRAY_STAINED_GLASS_PANE) {
            return;
        }
        
        // Back button
        if (clicked.getType() == Material.ARROW) {
            player.closeInventory();
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.0f);
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> 
                guiManager.openMainShop(player), 1L);
            return;
        }
        
        // CC display (gold nugget) - do nothing
        if (clicked.getType() == Material.GOLD_NUGGET) {
            return;
        }
        
        // Find which item was clicked
        String categoryName = title.replace(ShopGUIManager.CATEGORY_PREFIX, "");
        ShopCategory category = findCategoryByName(categoryName);
        
        if (category != null) {
            List<ShopItem> items = shopManager.getItemsByCategory(category);
            
            // Find matching item by material and display name
            ItemMeta clickedMeta = clicked.getItemMeta();
            if (clickedMeta != null && clickedMeta.hasDisplayName()) {
                String clickedName = PlainTextComponentSerializer.plainText().serialize(clickedMeta.displayName());
                
                for (ShopItem item : items) {
                    if (item.getMaterial() == clicked.getType() && 
                        clickedName.contains(item.getDisplayName())) {
                        
                        // Check if already owned (for tracked items)
                        if (shopManager.getPurchaseRepository().hasActivePurchase(
                                player.getUniqueId(), item.getId())) {
                            player.sendMessage("§eכבר יש לך פריט זה!");
                            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.5f, 1.0f);
                            return;
                        }
                        
                        // Open confirmation
                        player.closeInventory();
                        playerConfirmingItem.put(player.getUniqueId(), item.getId());
                        plugin.getServer().getScheduler().runTaskLater(plugin, () -> 
                            guiManager.openConfirmation(player, item), 1L);
                        return;
                    }
                }
            }
        }
    }
    
    /**
     * Handle clicks in the confirmation GUI.
     */
    private void handleConfirmationClick(Player player, InventoryClickEvent event) {
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.GRAY_STAINED_GLASS_PANE) {
            return;
        }
        
        String itemId = playerConfirmingItem.get(player.getUniqueId());
        
        // Confirm button (lime wool)
        if (clicked.getType() == Material.LIME_WOOL) {
            player.closeInventory();
            
            if (itemId != null) {
                boolean success = shopManager.purchaseItem(player, itemId);
                playerConfirmingItem.remove(player.getUniqueId());
                
                if (success) {
                    // Optionally reopen shop after purchase
                    ShopCategory lastCategory = playerLastCategory.get(player.getUniqueId());
                    if (lastCategory != null) {
                        plugin.getServer().getScheduler().runTaskLater(plugin, () -> 
                            guiManager.openCategoryShop(player, lastCategory), 40L);
                    }
                }
            }
            return;
        }
        
        // Cancel button (barrier) or red wool (can't afford)
        if (clicked.getType() == Material.BARRIER || clicked.getType() == Material.RED_WOOL) {
            player.closeInventory();
            playerConfirmingItem.remove(player.getUniqueId());
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.0f);
            
            // Go back to category
            ShopCategory lastCategory = playerLastCategory.get(player.getUniqueId());
            if (lastCategory != null) {
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> 
                    guiManager.openCategoryShop(player, lastCategory), 1L);
            } else {
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> 
                    guiManager.openMainShop(player), 1L);
            }
            return;
        }
    }
    
    /**
     * Find category by display name.
     */
    private ShopCategory findCategoryByName(String name) {
        for (ShopCategory category : ShopCategory.values()) {
            if (category.getDisplayName().equals(name)) {
                return category;
            }
        }
        return null;
    }
    
    /**
     * Get plain text title from inventory.
     */
    private String getPlainTitle(InventoryClickEvent event) {
        try {
            return PlainTextComponentSerializer.plainText().serialize(event.getView().title());
        } catch (Exception e) {
            return "";
        }
    }
}

