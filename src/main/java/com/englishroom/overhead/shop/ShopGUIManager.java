package com.englishroom.overhead.shop;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.shop.model.PlayerPurchase;
import com.englishroom.overhead.shop.model.ShopCategory;
import com.englishroom.overhead.shop.model.ShopItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Manages shop GUI interfaces.
 */
public class ShopGUIManager {
    
    private final OverheadCursorPlugin plugin;
    private final ShopManager shopManager;
    
    // GUI Titles
    public static final String MAIN_SHOP_TITLE = "חנות הגיבורים";
    public static final String CATEGORY_PREFIX = "חנות - ";
    public static final String CONFIRM_TITLE = "אישור קניה";
    
    public ShopGUIManager(OverheadCursorPlugin plugin, ShopManager shopManager) {
        this.plugin = plugin;
        this.shopManager = shopManager;
    }
    
    /**
     * Open the main shop GUI for a player.
     */
    public void openMainShop(Player player) {
        UUID playerUUID = player.getUniqueId();
        long playerCC = plugin.getStoredCC(playerUUID);
        String currentWorld = player.getWorld().getName().toLowerCase();
        
        // Create 54-slot inventory (6 rows) to fit all categories
        Inventory gui = Bukkit.createInventory(null, 54, Component.text(MAIN_SHOP_TITLE)
                .color(NamedTextColor.GOLD)
                .decoration(TextDecoration.BOLD, true));
        
        // Fill with glass panes
        ItemStack filler = createFillerPane();
        for (int i = 0; i < gui.getSize(); i++) {
            gui.setItem(i, filler);
        }
        
        // Player info header (slot 4 - top center) - clickable to open quests
        ItemStack infoItem = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta infoMeta = infoItem.getItemMeta();
        if (infoMeta != null) {
            infoMeta.displayName(Component.text("המטבעות שלך")
                    .color(NamedTextColor.GOLD)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            infoMeta.lore(List.of(
                    Component.text("§6" + plugin.formatCC(playerCC) + " ¢¢"),
                    Component.empty(),
                    Component.text("§e► רוצים עוד נקודות? השלימו אתגרים!")
                            .decoration(TextDecoration.ITALIC, false),
                    Component.text("§7לחץ לפתיחת משימות האומץ")
                            .decoration(TextDecoration.ITALIC, false)
            ));
            infoItem.setItemMeta(infoMeta);
        }
        gui.setItem(4, infoItem);
        
        // Category buttons layout:
        // Row 2 (slots 10-16): First 4 categories
        // Row 3 (slots 19-25): Next 5 categories
        // Row 4 (slots 28-34): Additional if needed
        int[] categorySlots = {10, 12, 14, 16, 19, 21, 23, 25, 28};
        ShopCategory[] categories = ShopCategory.values();
        
        for (int i = 0; i < categories.length && i < categorySlots.length; i++) {
            ShopCategory category = categories[i];
            ItemStack categoryItem = createCategoryItem(category, playerCC, currentWorld);
            gui.setItem(categorySlots[i], categoryItem);
        }
        
        // Back button (slot 49 - bottom center)
        gui.setItem(49, createBackButton());
        
        player.openInventory(gui);
        player.playSound(player.getLocation(), Sound.BLOCK_CHEST_OPEN, 0.5f, 1.2f);
    }
    
    /**
     * Open a category view.
     */
    public void openCategoryShop(Player player, ShopCategory category) {
        UUID playerUUID = player.getUniqueId();
        long playerCC = plugin.getStoredCC(playerUUID);
        
        List<ShopItem> items = shopManager.getItemsByCategory(category);
        
        // Calculate needed rows (min 3, max 6)
        int rows = Math.max(3, Math.min(6, (items.size() / 7) + 2));
        int size = rows * 9;
        
        Inventory gui = Bukkit.createInventory(null, size, Component.text(CATEGORY_PREFIX + category.getDisplayName())
                .color(NamedTextColor.GOLD)
                .decoration(TextDecoration.BOLD, true));
        
        // Fill with glass panes
        ItemStack filler = createFillerPane();
        for (int i = 0; i < gui.getSize(); i++) {
            gui.setItem(i, filler);
        }
        
        // CC display (top right corner)
        ItemStack ccItem = new ItemStack(Material.GOLD_NUGGET);
        ItemMeta ccMeta = ccItem.getItemMeta();
        if (ccMeta != null) {
            ccMeta.displayName(Component.text(plugin.formatCC(playerCC) + " ¢¢")
                    .color(NamedTextColor.GOLD)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            ccItem.setItemMeta(ccMeta);
        }
        gui.setItem(8, ccItem);
        
        // Place items (starting at slot 10, avoiding edges)
        int slot = 10;
        for (ShopItem item : items) {
            if (slot >= size - 9) break; // Leave room for back button
            
            // Skip edge slots
            while (slot % 9 == 0 || slot % 9 == 8) {
                slot++;
                if (slot >= size - 9) break;
            }
            
            ItemStack itemStack = createShopItemDisplay(item, playerCC, playerUUID);
            gui.setItem(slot, itemStack);
            slot++;
        }
        
        // Back button (bottom center)
        gui.setItem(size - 5, createBackToMainButton());
        
        player.openInventory(gui);
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.0f);
    }
    
    /**
     * Open purchase confirmation dialog.
     */
    public void openConfirmation(Player player, ShopItem item) {
        UUID playerUUID = player.getUniqueId();
        long playerCC = plugin.getStoredCC(playerUUID);
        boolean canAfford = playerCC >= item.getPrice();
        
        Inventory gui = Bukkit.createInventory(null, 27, Component.text(CONFIRM_TITLE)
                .color(NamedTextColor.YELLOW)
                .decoration(TextDecoration.BOLD, true));
        
        // Fill with glass panes
        ItemStack filler = createFillerPane();
        for (int i = 0; i < gui.getSize(); i++) {
            gui.setItem(i, filler);
        }
        
        // Item preview (center, slot 4)
        ItemStack preview = createShopItemDisplay(item, playerCC, playerUUID);
        gui.setItem(4, preview);
        
        // Confirm button (slot 11) - green if can afford, red if not
        ItemStack confirmItem = new ItemStack(canAfford ? Material.LIME_WOOL : Material.RED_WOOL);
        ItemMeta confirmMeta = confirmItem.getItemMeta();
        if (confirmMeta != null) {
            if (canAfford) {
                confirmMeta.displayName(Component.text("✓ אישור קניה")
                        .color(NamedTextColor.GREEN)
                        .decoration(TextDecoration.BOLD, true)
                        .decoration(TextDecoration.ITALIC, false));
                confirmMeta.lore(List.of(
                        Component.text("§7לחץ לקנות את הפריט"),
                        Component.empty(),
                        Component.text("§6מחיר: " + plugin.formatCC(item.getPrice()) + " ¢¢"),
                        Component.text("§7יתרה לאחר קניה: §e" + plugin.formatCC(playerCC - item.getPrice()) + " ¢¢")
                ));
            } else {
                long needed = item.getPrice() - playerCC;
                confirmMeta.displayName(Component.text("✗ אין מספיק מטבעות")
                        .color(NamedTextColor.RED)
                        .decoration(TextDecoration.BOLD, true)
                        .decoration(TextDecoration.ITALIC, false));
                confirmMeta.lore(List.of(
                        Component.text("§cחסרים לך " + plugin.formatCC(needed) + " ¢¢"),
                        Component.empty(),
                        Component.text("§6מחיר: " + plugin.formatCC(item.getPrice()) + " ¢¢"),
                        Component.text("§7יש לך: §c" + plugin.formatCC(playerCC) + " ¢¢")
                ));
            }
            confirmItem.setItemMeta(confirmMeta);
        }
        gui.setItem(11, confirmItem);
        
        // Cancel button (slot 15)
        ItemStack cancelItem = new ItemStack(Material.BARRIER);
        ItemMeta cancelMeta = cancelItem.getItemMeta();
        if (cancelMeta != null) {
            cancelMeta.displayName(Component.text("✗ ביטול")
                    .color(NamedTextColor.RED)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            cancelMeta.lore(List.of(
                    Component.text("§7לחץ לחזור לחנות")
            ));
            cancelItem.setItemMeta(cancelMeta);
        }
        gui.setItem(15, cancelItem);
        
        // Store item ID in slot 22 for reference (hidden)
        ItemStack idHolder = new ItemStack(Material.PAPER);
        ItemMeta idMeta = idHolder.getItemMeta();
        if (idMeta != null) {
            idMeta.displayName(Component.text(item.getId()));
            idHolder.setItemMeta(idMeta);
        }
        gui.setItem(22, idHolder);
        
        player.openInventory(gui);
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.5f, 1.0f);
    }
    
    /**
     * Create a shop item display for the GUI.
     */
    private ItemStack createShopItemDisplay(ShopItem item, long playerCC, UUID playerUUID) {
        ItemStack itemStack = new ItemStack(item.getMaterial());
        ItemMeta meta = itemStack.getItemMeta();
        
        if (meta != null) {
            boolean canAfford = playerCC >= item.getPrice();
            boolean alreadyOwned = shopManager.getPurchaseRepository().hasActivePurchase(playerUUID, item.getId());
            
            // Name color based on affordability
            NamedTextColor nameColor = alreadyOwned ? NamedTextColor.AQUA : 
                    (canAfford ? NamedTextColor.GREEN : NamedTextColor.RED);
            
            meta.displayName(Component.text(item.getDisplayName())
                    .color(nameColor)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            
            // Build lore
            List<Component> lore = new ArrayList<>();
            
            // Description
            for (String line : item.getDescription()) {
                lore.add(Component.text(line).decoration(TextDecoration.ITALIC, false));
            }
            
            lore.add(Component.empty());
            
            // Price
            String priceColor = canAfford ? "§a" : "§c";
            lore.add(Component.text(priceColor + "מחיר: " + plugin.formatCC(item.getPrice()) + " ¢¢")
                    .decoration(TextDecoration.ITALIC, false));
            
            // Show "need X more" if can't afford
            if (!canAfford && !alreadyOwned) {
                long needed = item.getPrice() - playerCC;
                lore.add(Component.text("§c(חסרים " + plugin.formatCC(needed) + " ¢¢)")
                        .decoration(TextDecoration.ITALIC, false));
            }
            
            // Already owned indicator
            if (alreadyOwned) {
                lore.add(Component.empty());
                Optional<PlayerPurchase> purchase = shopManager.getPurchaseRepository().getPurchase(playerUUID, item.getId());
                if (purchase.isPresent()) {
                    PlayerPurchase p = purchase.get();
                    lore.add(Component.text("§b✓ כבר יש לך פריט זה!")
                            .decoration(TextDecoration.ITALIC, false));
                    if (p.hasTimeLimit()) {
                        lore.add(Component.text("§7⏱ נותרו: " + p.getTimeRemainingFormatted())
                                .decoration(TextDecoration.ITALIC, false));
                    }
                    if (!p.hasUnlimitedUses()) {
                        lore.add(Component.text("§7🔢 שימושים: " + p.getUsesRemaining())
                                .decoration(TextDecoration.ITALIC, false));
                    }
                }
            } else {
                lore.add(Component.empty());
                lore.add(Component.text("§7לחץ לקנות")
                        .decoration(TextDecoration.ITALIC, false));
            }
            
            meta.lore(lore);
            itemStack.setItemMeta(meta);
        }
        
        return itemStack;
    }
    
    /**
     * Create a category button item.
     */
    private ItemStack createCategoryItem(ShopCategory category, long playerCC, String currentWorld) {
        boolean isAvailable = category.isAvailableInWorld(currentWorld);
        
        // Use barrier for unavailable categories
        ItemStack item = new ItemStack(isAvailable ? category.getIcon() : Material.BARRIER);
        ItemMeta meta = item.getItemMeta();
        
        if (meta != null) {
            NamedTextColor titleColor = isAvailable ? NamedTextColor.YELLOW : NamedTextColor.DARK_GRAY;
            
            meta.displayName(Component.text(category.getEmoji() + " " + category.getDisplayName())
                    .color(titleColor)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            
            // Count items in category
            int itemCount = shopManager.getItemsByCategory(category).size();
            
            List<Component> lore = new ArrayList<>();
            lore.add(Component.text("§7פריטים: " + itemCount));
            lore.add(Component.empty());
            
            if (isAvailable) {
                lore.add(Component.text("§eלחץ לצפייה"));
            } else {
                lore.add(Component.text(category.getWorldRestrictionMessage())
                        .decoration(TextDecoration.ITALIC, false));
            }
            
            meta.lore(lore);
            item.setItemMeta(meta);
        }
        
        return item;
    }
    
    /**
     * Create a filler glass pane.
     */
    private ItemStack createFillerPane() {
        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = pane.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.empty());
            pane.setItemMeta(meta);
        }
        return pane;
    }
    
    /**
     * Create back button (to book menu).
     */
    private ItemStack createBackButton() {
        ItemStack back = new ItemStack(Material.ARROW);
        ItemMeta meta = back.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("חזרה לספר האומץ")
                    .color(NamedTextColor.RED)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            back.setItemMeta(meta);
        }
        return back;
    }
    
    /**
     * Create back button (to main shop).
     */
    private ItemStack createBackToMainButton() {
        ItemStack back = new ItemStack(Material.ARROW);
        ItemMeta meta = back.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("חזרה לחנות הראשית")
                    .color(NamedTextColor.YELLOW)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            back.setItemMeta(meta);
        }
        return back;
    }
}

