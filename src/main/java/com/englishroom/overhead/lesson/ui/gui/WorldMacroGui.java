package com.englishroom.overhead.lesson.ui.gui;

import com.englishroom.overhead.lesson.session.LessonSession;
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

public final class WorldMacroGui {
    public static final String TITLE = "ניהול עולם";
    private final NamespacedKey actionKey;
    private final Map<String, String> labels = new HashMap<String, String>();

    public WorldMacroGui(Plugin plugin) {
        this.actionKey = new NamespacedKey(plugin, "world-action");
        this.labels.put("lesson", ChatColor.GOLD + "ניהול שיעור");
        this.labels.put("participants", ChatColor.GREEN + "ניהול תלמידים");
        this.labels.put("teachers", ChatColor.BLUE + "ניהול מורים");
        this.labels.put("weather", ChatColor.AQUA + "מזג אוויר");
        this.labels.put("soundboard", ChatColor.LIGHT_PURPLE + "לוח צלילים");
        this.labels.put("locations", ChatColor.YELLOW + "מיקומים במפה");
        this.labels.put("monsters", ChatColor.RED + "ניהול מפלצות");
        this.labels.put("item-commands", ChatColor.DARK_PURPLE + "פקודות חפצים");
        this.labels.put("external-commands", ChatColor.DARK_PURPLE + "פקודות נוספות");
        this.labels.put("schematic-commands", ChatColor.DARK_PURPLE + "פקודות סכמות");
        this.labels.put("confetti", ChatColor.LIGHT_PURPLE + "קונפטי");
    }

    public Inventory build(LessonSession session) {
        Inventory inv = Bukkit.createInventory(null, (int)27, (String)TITLE);
        inv.setItem(0, this.action(Material.WRITTEN_BOOK, this.labels.get("lesson"), "lesson"));
        inv.setItem(4, this.action(Material.PLAYER_HEAD, this.labels.get("participants"), "participants"));
        inv.setItem(8, this.action(Material.ENCHANTING_TABLE, this.labels.get("teachers"), "teachers"));
        inv.setItem(9, this.action(Material.SUNFLOWER, this.labels.get("weather"), "weather"));
        inv.setItem(12, this.action(Material.COMMAND_BLOCK, this.labels.get("item-commands"), "item-commands"));
        inv.setItem(13, this.action(Material.COMMAND_BLOCK, this.labels.get("external-commands"), "external-commands"));
        inv.setItem(14, this.action(Material.COMMAND_BLOCK, this.labels.get("schematic-commands"), "schematic-commands"));
        inv.setItem(17, this.action(Material.MUSIC_DISC_11, this.labels.get("soundboard"), "soundboard"));
        inv.setItem(18, this.action(Material.COMPASS, this.labels.get("locations"), "locations"));
        inv.setItem(22, this.action(Material.CREEPER_HEAD, this.labels.get("monsters"), "monsters"));
        inv.setItem(26, this.action(Material.FIREWORK_ROCKET, this.labels.get("confetti"), "confetti"));
        return inv;
    }
    
    /**
     * Build a limited world macro GUI for co-teachers.
     * Co-teachers don't have access to lesson management (steps) or teacher management.
     */
    public Inventory buildForCoTeacher(LessonSession session) {
        Inventory inv = Bukkit.createInventory(null, (int)27, (String)(TITLE + " (עזר)"));
        // No lesson management (step controls)
        inv.setItem(4, this.action(Material.PLAYER_HEAD, this.labels.get("participants"), "participants"));
        // No teacher management
        inv.setItem(9, this.action(Material.SUNFLOWER, this.labels.get("weather"), "weather"));
        inv.setItem(12, this.action(Material.COMMAND_BLOCK, this.labels.get("item-commands"), "item-commands"));
        inv.setItem(13, this.action(Material.COMMAND_BLOCK, this.labels.get("external-commands"), "external-commands"));
        inv.setItem(14, this.action(Material.COMMAND_BLOCK, this.labels.get("schematic-commands"), "schematic-commands"));
        inv.setItem(17, this.action(Material.MUSIC_DISC_11, this.labels.get("soundboard"), "soundboard"));
        inv.setItem(18, this.action(Material.COMPASS, this.labels.get("locations"), "locations"));
        inv.setItem(22, this.action(Material.CREEPER_HEAD, this.labels.get("monsters"), "monsters"));
        inv.setItem(26, this.action(Material.FIREWORK_ROCKET, this.labels.get("confetti"), "confetti"));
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

