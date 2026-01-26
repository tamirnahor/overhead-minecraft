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

public final class MonstersGui {
    public static final String TITLE = "מונסטרים";
    private final NamespacedKey actionKey;
    private final Map<String, String> labels = new HashMap<String, String>();

    public MonstersGui(Plugin plugin) {
        this.actionKey = new NamespacedKey(plugin, "monsters-action");
        // Hostile mobs (left side)
        this.labels.put("zombie_apocalypse", ChatColor.RED + "מתקפת זומבים");
        this.labels.put("skeleton_apocalypse", ChatColor.WHITE + "מתקפת שלדים");
        this.labels.put("creeper_apocalypse", ChatColor.GREEN + "מתקפת קריפרים");
        this.labels.put("pillager_apocalypse", ChatColor.GOLD + "מתקפת פילג'רים");
        this.labels.put("silverfish_apocalypse", ChatColor.GRAY + "מתקפת סילברפיש");
        this.labels.put("ghast_apocalypse", ChatColor.WHITE + "מתקפת גאסטים");
        this.labels.put("blaze_apocalypse", ChatColor.GOLD + "מתקפת בלייזים");
        this.labels.put("enderman_apocalypse", ChatColor.DARK_PURPLE + "מתקפת אנדרמנים");
        
        // Friendly mobs (right side)
        this.labels.put("cow_apocalypse", ChatColor.GREEN + "מתקפת פרות");
        this.labels.put("chicken_apocalypse", ChatColor.YELLOW + "מתקפת תרנגולות");
        this.labels.put("pig_apocalypse", ChatColor.LIGHT_PURPLE + "מתקפת חזירים");
        this.labels.put("villager_apocalypse", ChatColor.GREEN + "מתקפת כפריים");

        this.labels.put("back", ChatColor.GRAY + "חזרה לתפריט הראשי");
    }

    public Inventory build() {
        Inventory inv = Bukkit.createInventory(null, (int)27, (String)TITLE);
        
        // Hostile mobs - left side (slots 0, 1, 2, 9, 10, 11, 18, 19)
        inv.setItem(0, this.action(Material.ROTTEN_FLESH, this.labels.get("zombie_apocalypse"), "zombie_apocalypse"));
        inv.setItem(1, this.action(Material.BONE, this.labels.get("skeleton_apocalypse"), "skeleton_apocalypse"));
        inv.setItem(2, this.action(Material.GUNPOWDER, this.labels.get("creeper_apocalypse"), "creeper_apocalypse"));
        inv.setItem(9, this.action(Material.CROSSBOW, this.labels.get("pillager_apocalypse"), "pillager_apocalypse"));
        inv.setItem(10, this.action(Material.STONE, this.labels.get("silverfish_apocalypse"), "silverfish_apocalypse"));
        inv.setItem(11, this.action(Material.GHAST_TEAR, this.labels.get("ghast_apocalypse"), "ghast_apocalypse"));
        inv.setItem(18, this.action(Material.BLAZE_ROD, this.labels.get("blaze_apocalypse"), "blaze_apocalypse"));
        inv.setItem(19, this.action(Material.ENDER_PEARL, this.labels.get("enderman_apocalypse"), "enderman_apocalypse"));

        // Center divider
        inv.setItem(13, this.action(Material.BLACK_STAINED_GLASS_PANE, ChatColor.BOLD + "" + ChatColor.AQUA  + "חיות / מפלצות", "null"));

        // Friendly mobs - right side (slots 6, 7, 8, 15, 16, 17)
        inv.setItem(6, this.action(Material.LEATHER, this.labels.get("cow_apocalypse"), "cow_apocalypse"));
        inv.setItem(7, this.action(Material.FEATHER, this.labels.get("chicken_apocalypse"), "chicken_apocalypse"));
        inv.setItem(8, this.action(Material.PORKCHOP, this.labels.get("pig_apocalypse"), "pig_apocalypse"));
        inv.setItem(15, this.action(Material.EMERALD, this.labels.get("villager_apocalypse"), "villager_apocalypse"));
        
        inv.setItem(26, this.action(Material.BARRIER, this.labels.get("back"), "back"));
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

