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

public final class WeatherGui {
    public static final String TITLE = "מזג אוויר";
    private final NamespacedKey actionKey;
    private final Map<String, String> labels = new HashMap<String, String>();

    public WeatherGui(Plugin plugin) {
        this.actionKey = new NamespacedKey(plugin, "weather-action");
        this.labels.put("day", ChatColor.GREEN + "יום/שמש");
        this.labels.put("night", ChatColor.BLUE + "לילה");
        this.labels.put("rain", ChatColor.AQUA + "גשם וסערה");
    }

    public Inventory build() {
        Inventory inv = Bukkit.createInventory(null, (int)27, (String)TITLE);
        inv.setItem(0, this.action(Material.SUNFLOWER, this.labels.get("day"), "day"));
        inv.setItem(1, this.action(Material.BLACK_WOOL, this.labels.get("night"), "night"));
        inv.setItem(2, this.action(Material.WATER_BUCKET, this.labels.get("rain"), "rain"));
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

