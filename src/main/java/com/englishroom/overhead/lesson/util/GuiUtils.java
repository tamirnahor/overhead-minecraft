package com.englishroom.overhead.lesson.util;

import java.util.ArrayList;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

public final class GuiUtils {
    public static final int DEFAULT_INVENTORY_SIZE = 27;
    public static final String ACTION_LORE_TEXT = ChatColor.GRAY + "לחץ לביצוע הפעולה";

    private GuiUtils() {
    }

    public static ItemStack action(Material mat, String name, String action) {
        return GuiUtils.createActionItem(Bukkit.getPluginManager().getPlugin("OverheadCursor"), mat, name, action);
    }

    public static ItemStack createActionItem(Plugin plugin, Material mat, String name, String action) {
        NamespacedKey keyAction = new NamespacedKey(plugin, "action");
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        ArrayList<String> lore = new ArrayList<String>();
        lore.add(ACTION_LORE_TEXT);
        meta.setLore(lore);
        meta.getPersistentDataContainer().set(keyAction, PersistentDataType.STRING, action);
        item.setItemMeta(meta);
        return item;
    }

    public static NamespacedKey getActionKey(Plugin plugin) {
        return new NamespacedKey(plugin, "action");
    }

    public static Inventory createDefaultInventory(String title) {
        return Bukkit.createInventory(null, 27, title);
    }
}

