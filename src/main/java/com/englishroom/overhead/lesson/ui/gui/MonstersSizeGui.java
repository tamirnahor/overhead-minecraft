package com.englishroom.overhead.lesson.ui.gui;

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

public final class MonstersSizeGui {
    public static final String TITLE = "בחירת גודל";
    private final NamespacedKey commandKey;
    private final NamespacedKey amountKey;
    private final NamespacedKey sizeKey;

    public MonstersSizeGui(Plugin plugin) {
        this.commandKey = new NamespacedKey(plugin, "monster-command");
        this.amountKey = new NamespacedKey(plugin, "monster-amount");
        this.sizeKey = new NamespacedKey(plugin, "monster-size");
    }

    public Inventory build(String macroCommand, int amount) {
        Inventory inv = Bukkit.createInventory(null, 9, TITLE);
        this.createSizeItem(inv, 1, Material.SLIME_BALL, ChatColor.GREEN + "קטן", "SMALL", macroCommand, amount);
        this.createSizeItem(inv, 3, Material.IRON_INGOT, ChatColor.WHITE + "רגיל", "NORMAL", macroCommand, amount);
        this.createSizeItem(inv, 5, Material.GOLD_INGOT, ChatColor.GOLD + "גדול", "BIG", macroCommand, amount);
        this.createSizeItem(inv, 7, Material.DIAMOND, ChatColor.AQUA + "גדול במיוחד", "HUGE", macroCommand, amount);
        return inv;
    }

    private void createSizeItem(Inventory inv, int slot, Material material, String displayName, String sizeKeyValue, String macroCommand, int amount) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(displayName);
        meta.setLore(Arrays.asList(ChatColor.GRAY + "קליק ימני לבחירת גודל"));
        meta.getPersistentDataContainer().set(this.commandKey, PersistentDataType.STRING, macroCommand);
        meta.getPersistentDataContainer().set(this.amountKey, PersistentDataType.INTEGER, amount);
        meta.getPersistentDataContainer().set(this.sizeKey, PersistentDataType.STRING, sizeKeyValue);
        item.setItemMeta(meta);
        inv.setItem(slot, item);
    }

    public NamespacedKey getCommandKey() {
        return this.commandKey;
    }

    public NamespacedKey getAmountKey() {
        return this.amountKey;
    }

    public NamespacedKey getSizeKey() {
        return this.sizeKey;
    }
}
