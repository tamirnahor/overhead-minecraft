package com.englishroom.overhead.lesson.ui.gui;

import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.util.GuiUtils;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.plugin.Plugin;

public final class ConfettiMenuGui {
    public static final String TITLE = "תפריט קונפטי";
    private final Plugin plugin;

    public ConfettiMenuGui(Plugin plugin) {
        this.plugin = plugin;
    }

    public Inventory build(Player teacher, LessonService lessonService) {
        Inventory inv = GuiUtils.createDefaultInventory(TITLE);
        // Extended firework show (10 seconds) in top left corner
        inv.setItem(0, GuiUtils.action(Material.NETHER_STAR, ChatColor.LIGHT_PURPLE + "🎆 " + ChatColor.GOLD + "מופע זיקוקים מורחב" + ChatColor.GRAY + " (10 שניות)" + ChatColor.LIGHT_PURPLE + " 🎆", "firework_show_long"));
        // Regular firework show (5 seconds) in top right corner
        inv.setItem(8, GuiUtils.action(Material.NETHER_STAR, ChatColor.GOLD + "✨ " + ChatColor.AQUA + "מופע זיקוקים" + ChatColor.GRAY + " (5 שניות)" + ChatColor.GOLD + " ✨", "firework_show"));
        inv.setItem(10, GuiUtils.action(Material.FIREWORK_ROCKET, ChatColor.LIGHT_PURPLE + "זיקוק קשת", "firework_rainbow"));
        inv.setItem(11, GuiUtils.action(Material.FIREWORK_ROCKET, ChatColor.YELLOW + "זיקוק כוכב", "firework_star"));
        inv.setItem(12, GuiUtils.action(Material.FIREWORK_ROCKET, ChatColor.GREEN + "זיקוק קריפר", "firework_creeper"));
        inv.setItem(13, GuiUtils.action(Material.FIREWORK_ROCKET, ChatColor.AQUA + "זיקוק פיצוץ", "firework_burst"));
        inv.setItem(14, GuiUtils.action(Material.FIREWORK_ROCKET, ChatColor.BLUE + "זיקוק גדול", "firework_large"));
        inv.setItem(15, GuiUtils.action(Material.FIREWORK_ROCKET, ChatColor.RED + "זיקוק כפול", "firework_double"));
        inv.setItem(16, GuiUtils.action(Material.FIREWORK_ROCKET, ChatColor.GOLD + "זיקוק מורכב", "firework_complex"));
        inv.setItem(22, GuiUtils.action(Material.FIREWORK_ROCKET, ChatColor.DARK_PURPLE + "זיקוק על", "firework_ultra"));
        inv.setItem(26, GuiUtils.action(Material.BARRIER, ChatColor.RED + "חזרה", "back"));
        return inv;
    }

    public NamespacedKey getActionKey() {
        return GuiUtils.getActionKey(this.plugin);
    }
}

