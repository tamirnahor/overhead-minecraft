package com.englishroom.overhead.lesson.ui.gui;

import com.englishroom.overhead.lesson.session.LessonSession;
import java.util.Arrays;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

public final class QuickCommandsGui {
    public static final String TITLE = "פקודות מהירות";
    private final NamespacedKey commandKey;

    public QuickCommandsGui(Plugin plugin) {
        this.commandKey = new NamespacedKey(plugin, "quick-command");
    }

    public Inventory build(LessonSession session) {
        Inventory inv = Bukkit.createInventory(null, (int)27, (String)TITLE);
        inv.setItem(10, this.command(Material.LIME_WOOL, ChatColor.GREEN + "סמן כבוצע", "complete-step"));
        inv.setItem(11, this.command(Material.YELLOW_WOOL, ChatColor.YELLOW + "סמן כבוצע חלקית", "partial-step"));
        inv.setItem(12, this.command(Material.ARROW, ChatColor.AQUA + "שלב קודם", "prev-step"));
        inv.setItem(13, this.command(Material.SPECTRAL_ARROW, ChatColor.AQUA + "שלב הבא", "next-step"));
        inv.setItem(14, this.command(Material.WRITTEN_BOOK, ChatColor.GOLD + "פתח ספר", "open-book"));
        inv.setItem(15, this.command(Material.PLAYER_HEAD, ChatColor.GOLD + "ניהול משתתפים", "open-participants"));
        inv.setItem(22, this.command(Material.RECOVERY_COMPASS, ChatColor.GREEN + "הדגש תלמיד הבא", "next-student"));
        inv.setItem(23, this.command(Material.CLOCK, ChatColor.YELLOW + "אפס טיימר", "reset-cycle"));
        return inv;
    }

    public NamespacedKey getCommandKey() {
        return this.commandKey;
    }

    private ItemStack command(Material mat, String name, String commandId) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(Arrays.asList(ChatColor.GRAY + "קליק לביצוע"));
        meta.getPersistentDataContainer().set(this.commandKey, PersistentDataType.STRING, commandId);
        item.setItemMeta(meta);
        return item;
    }
}

