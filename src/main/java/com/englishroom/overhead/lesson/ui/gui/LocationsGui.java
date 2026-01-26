package com.englishroom.overhead.lesson.ui.gui;

import com.englishroom.overhead.lesson.model.MapLocation;
import com.englishroom.overhead.lesson.repository.MapLocationsRepository;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.util.GuiUtils;
import java.util.Arrays;
import java.util.List;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

public final class LocationsGui {
    public static final String TITLE = "מיקומים";
    private final Plugin plugin;
    private final MapLocationsRepository repository;

    public LocationsGui(Plugin plugin, MapLocationsRepository repository) {
        this.plugin = plugin;
        this.repository = repository;
    }

    public Inventory build(Player teacher, LessonService lessonService) {
        Inventory inv = GuiUtils.createDefaultInventory(TITLE);
        List<MapLocation> locations = this.repository.getLocations();
        NamespacedKey key = this.getActionKey();
        int slot = 0;
        for (MapLocation location : locations) {
            if (slot >= inv.getSize()) {
                break;
            }
            Material material = Material.getMaterial(location.getIcon().toUpperCase());
            if (material == null) {
                material = Material.STONE;
            }
            ItemStack item = new ItemStack(material);
            ItemMeta meta = item.getItemMeta();
            meta.setDisplayName(ChatColor.GOLD + location.getName());
            meta.setLore(Arrays.asList(ChatColor.GRAY + "קליק ימני לבחירת מיקום"));
            meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, location.getName());
            item.setItemMeta(meta);
            inv.setItem(slot++, item);
        }
        return inv;
    }

    public NamespacedKey getActionKey() {
        return GuiUtils.getActionKey(this.plugin);
    }
}

