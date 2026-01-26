package com.englishroom.overhead.lesson.ui.gui;

import java.util.ArrayList;
import java.util.Collections;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Confirmation GUI for starting the "Next Student" round.
 * Shows when teacher clicks the recovery compass without an active round.
 */
public final class NextStudentConfirmGui {
    public static final String TITLE = "להתחיל סבב התלמיד הבא?";
    private final NamespacedKey keyConfirm;
    private final NamespacedKey keyCancel;
    private final Plugin plugin;

    public NextStudentConfirmGui(Plugin plugin) {
        this.plugin = plugin;
        this.keyConfirm = new NamespacedKey(plugin, "nextstudent-confirm");
        this.keyCancel = new NamespacedKey(plugin, "nextstudent-cancel");
    }

    public Inventory build() {
        Inventory inv = Bukkit.createInventory(null, 27, TITLE);
        
        // Confirm button (green wool) at slot 11
        inv.setItem(11, this.buildConfirmItem());
        
        // Cancel button (barrier) at slot 15
        inv.setItem(15, this.buildCancelItem());
        
        // Info item in center (slot 13) - compass
        inv.setItem(13, this.buildInfoItem());
        
        return inv;
    }

    private ItemStack buildConfirmItem() {
        ItemStack item = new ItemStack(Material.LIME_WOOL);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.GREEN + "התחל");
        ArrayList<String> lore = new ArrayList<>();
        lore.add(ChatColor.GRAY + "לחץ להתחיל את סבב התלמיד הבא");
        lore.add(ChatColor.GRAY + "ולעבור לתלמיד הראשון");
        meta.setLore(lore);
        meta.getPersistentDataContainer().set(this.keyConfirm, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack buildCancelItem() {
        ItemStack item = new ItemStack(Material.BARRIER);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.RED + "בטל");
        ArrayList<String> lore = new ArrayList<>();
        lore.add(ChatColor.GRAY + "לחץ לביטול");
        meta.setLore(lore);
        meta.getPersistentDataContainer().set(this.keyCancel, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack buildInfoItem() {
        ItemStack item = new ItemStack(Material.RECOVERY_COMPASS);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.GOLD + "סבב התלמיד הבא");
        ArrayList<String> lore = new ArrayList<>();
        lore.add(ChatColor.GRAY + "פעולה זו תתחיל סבב חדש");
        lore.add(ChatColor.GRAY + "שבו תעבור על כל התלמידים בשיעור.");
        lore.add("");
        lore.add(ChatColor.YELLOW + "האם להתחיל?");
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    public NamespacedKey getConfirmKey() {
        return this.keyConfirm;
    }

    public NamespacedKey getCancelKey() {
        return this.keyCancel;
    }
}

