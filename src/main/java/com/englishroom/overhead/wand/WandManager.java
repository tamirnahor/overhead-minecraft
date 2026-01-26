package com.englishroom.overhead.wand;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import com.englishroom.overhead.OverheadCursorPlugin;

import java.util.List;

/**
 * Manages the overhead wand item.
 */
public class WandManager {
    
    // The slot to place the wand in (6th slot = index 5, 0-indexed)
    private static final int WAND_SLOT = 5;
    
    private final OverheadCursorPlugin plugin;
    private final NamespacedKey wandKey;
    
    public WandManager(OverheadCursorPlugin plugin) {
        this.plugin = plugin;
        this.wandKey = new NamespacedKey(plugin, "overhead_wand");
    }
    
    /**
     * Give the wand item to a player's 6th hotbar slot (index 5).
     */
    public void giveWand(Player player) {
        ItemStack wand = createWand();
        player.getInventory().setItem(WAND_SLOT, wand);
    }
    
    /**
     * Create the wand item.
     */
    public ItemStack createWand() {
        ItemStack wand = new ItemStack(Material.DIAMOND);
        ItemMeta meta = wand.getItemMeta();
        
        if (meta != null) {
            // Set display name
            meta.displayName(Component.text("שרביט ניהול")
                    .color(NamedTextColor.AQUA)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            
            // Set lore
            meta.lore(List.of(
                    Component.text("לחץ ימני על שחקן כדי לנהל")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.text("את פרטי ה-Overhead שלו")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            
            // Add persistent data to identify the wand
            meta.getPersistentDataContainer().set(wandKey, PersistentDataType.BYTE, (byte) 1);
            
            wand.setItemMeta(meta);
        }
        
        return wand;
    }
    
    /**
     * Check if an item is the overhead wand.
     */
    public boolean isWand(ItemStack item) {
        if (item == null || item.getType() != Material.DIAMOND) {
            return false;
        }
        
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }
        
        return meta.getPersistentDataContainer().has(wandKey, PersistentDataType.BYTE);
    }
}
