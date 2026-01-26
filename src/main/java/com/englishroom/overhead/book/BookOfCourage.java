package com.englishroom.overhead.book;

import com.englishroom.overhead.OverheadCursorPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/**
 * Manages the "Book of Courage" item that sits in each player's hotbar.
 */
public class BookOfCourage {
    
    private final OverheadCursorPlugin plugin;
    private final NamespacedKey bookKey;
    
    // Default slot is 9 (index 8)
    private int bookSlot = 8;
    private boolean enabled = true;
    
    public BookOfCourage(OverheadCursorPlugin plugin) {
        this.plugin = plugin;
        this.bookKey = new NamespacedKey(plugin, "book_of_courage");
    }
    
    /**
     * Configure the book settings.
     */
    public void configure(boolean enabled, int slot) {
        this.enabled = enabled;
        this.bookSlot = slot;
    }
    
    /**
     * Create the Book of Courage item.
     */
    public ItemStack createBook() {
        ItemStack book = new ItemStack(Material.BOOK);
        ItemMeta meta = book.getItemMeta();
        
        if (meta != null) {
            // Set display name - "ספר האומץ" (Book of Courage in Hebrew)
            meta.displayName(Component.text("ספר האומץ")
                    .color(NamedTextColor.GOLD)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            
            // Set lore
            meta.lore(List.of(
                    Component.text("לחץ ימני לפתיחה")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.empty(),
                    Component.text("מסע האומץ")
                            .color(NamedTextColor.YELLOW)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            
            // Add persistent data to identify the book
            meta.getPersistentDataContainer().set(bookKey, PersistentDataType.BYTE, (byte) 1);
            
            book.setItemMeta(meta);
        }
        
        return book;
    }
    
    /**
     * Check if an item is the Book of Courage.
     */
    public boolean isBookOfCourage(ItemStack item) {
        if (item == null || item.getType() != Material.BOOK) {
            return false;
        }
        
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }
        
        return meta.getPersistentDataContainer().has(bookKey, PersistentDataType.BYTE);
    }
    
    /**
     * Give the book to a player in the configured slot.
     * Only gives the book if the player has an overhead name (not a new/deleted player).
     * Does NOT give book to unverified players.
     */
    public void giveBook(Player player) {
        if (!enabled) return;
        
        // Don't give book to unverified players (they get verification book instead)
        if (!plugin.isVerified(player.getUniqueId())) {
            return;
        }
        
        // Don't give book to new/deleted players (no overhead name)
        if (!playerHasOverheadName(player)) {
            return;
        }
        
        // Check if they already have the book in the correct slot
        ItemStack currentItem = player.getInventory().getItem(bookSlot);
        if (isBookOfCourage(currentItem)) {
            return; // Already has it
        }
        
        // Create and give the book
        ItemStack book = createBook();
        player.getInventory().setItem(bookSlot, book);
    }
    
    /**
     * Check if a player has an overhead name set (is not a new/deleted player).
     */
    public boolean playerHasOverheadName(Player player) {
        String overheadName = plugin.getStoredText(player.getUniqueId());
        return overheadName != null && !overheadName.isEmpty();
    }
    
    /**
     * Ensure the player has the book (call periodically and on events).
     * Only gives the book if the player has an overhead name (not a new/deleted player).
     * Does NOT give book to unverified players.
     */
    public void ensureBook(Player player) {
        if (!enabled) return;
        
        // Don't give book to unverified players (they get verification book instead)
        if (!plugin.isVerified(player.getUniqueId())) {
            return;
        }
        
        // Don't give book to new/deleted players (no overhead name)
        if (!playerHasOverheadName(player)) {
            return;
        }
        
        ItemStack currentItem = player.getInventory().getItem(bookSlot);
        
        // If slot is empty or doesn't have our book, place the book
        if (currentItem == null || !isBookOfCourage(currentItem)) {
            // If there's an item there, try to move it
            if (currentItem != null && currentItem.getType() != Material.AIR) {
                // Find an empty slot to move the item to
                int emptySlot = player.getInventory().firstEmpty();
                if (emptySlot != -1) {
                    player.getInventory().setItem(emptySlot, currentItem);
                } else {
                    // No space - drop the item
                    player.getWorld().dropItemNaturally(player.getLocation(), currentItem);
                }
            }
            
            // Place the book
            player.getInventory().setItem(bookSlot, createBook());
        }
    }
    
    /**
     * Check if the book exists anywhere in the player's inventory.
     */
    public boolean hasBookAnywhere(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (isBookOfCourage(item)) {
                return true;
            }
        }
        return false;
    }
    
    /**
     * Get the configured book slot.
     */
    public int getBookSlot() {
        return bookSlot;
    }
    
    /**
     * Check if the book system is enabled.
     */
    public boolean isEnabled() {
        return enabled;
    }
    
    /**
     * Get the book key for identification.
     */
    public NamespacedKey getBookKey() {
        return bookKey;
    }
}

