package com.englishroom.overhead.lesson.ui.gui;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

public final class TeleportGui {
    public static final String TITLE = "טלפורט";
    private final NamespacedKey actionKey;
    private final Map<String, String> labels = new HashMap<String, String>();

    public TeleportGui(Plugin plugin) {
        this.actionKey = new NamespacedKey(plugin, "teleport-action");
        this.labels.put("to_teacher", ChatColor.GREEN + "טלפורט תלמידים למורה");
        this.labels.put("to_parkour", ChatColor.YELLOW + "טלפורט לפארקור");
        this.labels.put("to_training", ChatColor.YELLOW + "טלפורט למפת אימונים");
        this.labels.put("to_spawn", ChatColor.AQUA + "טלפורט לנקודת ההתחלה");
        this.labels.put("back", ChatColor.GRAY + "חזרה לתפריט הראשי");
    }

    public Inventory build() {
        Inventory inv = Bukkit.createInventory(null, (int)27, (String)TITLE);
        inv.setItem(10, this.action(Material.ENDER_PEARL, this.labels.get("to_teacher"), "to_teacher"));
        inv.setItem(11, this.action(Material.EMERALD, this.labels.get("to_parkour"), "to_parkour"));
        inv.setItem(12, this.action(Material.IRON_SWORD, this.labels.get("to_training"), "to_training"));
        inv.setItem(13, this.action(Material.COMPASS, this.labels.get("to_spawn"), "to_spawn"));
        return inv;
    }

    public NamespacedKey getActionKey() {
        return this.actionKey;
    }

    private ItemStack action(Material material, String name, String actionId) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName((String)(name == null ? ChatColor.WHITE + actionId : name));
        meta.getPersistentDataContainer().set(this.actionKey, PersistentDataType.STRING, actionId);
        meta.setLore(Arrays.asList(ChatColor.GRAY + "קליק להפעלה"));
        item.setItemMeta(meta);
        return item;
    }
}

