package com.englishroom.overhead.lesson.ui.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

public final class TeachersGui {
    public static final String TITLE = "ניהול מורים";
    private final NamespacedKey actionKey;
    private final Map<String, String> labels = new HashMap<String, String>();

    public TeachersGui(Plugin plugin) {
        this.actionKey = new NamespacedKey(plugin, "teachers-action");
        this.labels.put("toggle_gamemode", ChatColor.LIGHT_PURPLE + "שינוי מצב משחק");
        this.labels.put("toggle_nametags", ChatColor.GOLD + "הסתרת שמות");
        this.labels.put("toggle_timer", ChatColor.AQUA + "הסתר טיימר");
        this.labels.put("back", ChatColor.GRAY + "חזרה לתפריט הראשי");
    }

    public Inventory build() {
        return this.build(null);
    }
    
    public Inventory build(Player teacher) {
        Inventory inv = Bukkit.createInventory(null, (int)27, (String)TITLE);
        inv.setItem(10, this.gamemodeAction(teacher, Material.DIAMOND_SWORD, this.labels.get("toggle_gamemode"), "toggle_gamemode"));
        inv.setItem(12, this.action(Material.NAME_TAG, this.labels.get("toggle_nametags"), "toggle_nametags"));
        inv.setItem(14, this.action(Material.CLOCK, this.labels.get("toggle_timer"), "toggle_timer"));
        inv.setItem(16, this.action(Material.BARRIER, this.labels.get("back"), "back"));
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
    
    private ItemStack gamemodeAction(Player teacher, Material material, String name, String actionId) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName((String)(name == null ? ChatColor.WHITE + actionId : name));
        meta.getPersistentDataContainer().set(this.actionKey, PersistentDataType.STRING, actionId);
        
        ArrayList<String> lore = new ArrayList<>();
        lore.add(ChatColor.GRAY + "קליק להחלפה");
        
        if (teacher != null) {
            String gamemodeDisplay = translateGamemode(teacher.getGameMode());
            lore.add(ChatColor.GREEN + "נוכחי: " + gamemodeDisplay);
        }
        
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }
    
    private String translateGamemode(GameMode gameMode) {
        return switch (gameMode) {
            case SURVIVAL -> "הישרדות";
            case CREATIVE -> "יצירתי";
            case ADVENTURE -> "הרפתקה";
            case SPECTATOR -> "צפייה";
        };
    }
}

