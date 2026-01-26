package com.englishroom.overhead.lesson.ui.gui;

import com.englishroom.overhead.lesson.util.GuiUtils;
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

public final class MonstersAmountGui {
    public static final String TITLE = "בחירת כמות";
    private final NamespacedKey commandKey;
    private final NamespacedKey amountKey;

    public MonstersAmountGui(Plugin plugin) {
        this.commandKey = new NamespacedKey(plugin, "monster-command");
        this.amountKey = new NamespacedKey(plugin, "monster-amount");
    }

    public Inventory build(String macroCommand) {
        Inventory inv = Bukkit.createInventory(null, 9, TITLE);
        int[] amounts = new int[]{1, 5, 10, 15, 20, 25, 30, 50, 75, 100};
        for (int i = 0; i < amounts.length && i < inv.getSize(); ++i) {
            int amount = amounts[i];
            ItemStack item = new ItemStack(Material.EGG);
            ItemMeta meta = item.getItemMeta();
            meta.setDisplayName(ChatColor.GOLD + Integer.toString(amount));
            meta.setLore(Arrays.asList(ChatColor.GRAY + "קליק ימני לבחירת כמות"));
            meta.getPersistentDataContainer().set(this.commandKey, PersistentDataType.STRING, macroCommand);
            meta.getPersistentDataContainer().set(this.amountKey, PersistentDataType.INTEGER, amount);
            item.setItemMeta(meta);
            inv.setItem(i, item);
        }
        return inv;
    }

    public NamespacedKey getCommandKey() {
        return this.commandKey;
    }

    public NamespacedKey getAmountKey() {
        return this.amountKey;
    }
}
