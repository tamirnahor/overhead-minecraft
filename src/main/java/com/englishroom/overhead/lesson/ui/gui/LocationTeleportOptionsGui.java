package com.englishroom.overhead.lesson.ui.gui;

import com.englishroom.overhead.lesson.util.GuiUtils;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

public final class LocationTeleportOptionsGui {
    public static final String TITLE_PREFIX = "שיגור: ";
    private final Plugin plugin;

    public LocationTeleportOptionsGui(Plugin plugin) {
        this.plugin = plugin;
    }

    public Inventory build(String locationName) {
        Inventory inv = Bukkit.createInventory(null, 9, TITLE_PREFIX + locationName);
        NamespacedKey key = GuiUtils.getActionKey(this.plugin);

        ItemStack aloneItem = new ItemStack(Material.ENDER_PEARL);
        ItemMeta aloneMeta = aloneItem.getItemMeta();
        aloneMeta.setDisplayName(ChatColor.GREEN + "לשגר רק אותי");
        aloneMeta.setLore(java.util.Arrays.asList(GuiUtils.ACTION_LORE_TEXT));
        aloneMeta.getPersistentDataContainer().set(key, PersistentDataType.STRING, "teleport_alone:" + locationName);
        aloneItem.setItemMeta(aloneMeta);
        inv.setItem(3, aloneItem);

        ItemStack withStudentsItem = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta withMeta = withStudentsItem.getItemMeta();
        withMeta.setDisplayName(ChatColor.AQUA + "לשגר אותי והתלמידים");
        withMeta.setLore(java.util.Arrays.asList(GuiUtils.ACTION_LORE_TEXT));
        withMeta.getPersistentDataContainer().set(key, PersistentDataType.STRING, "teleport_with_students:" + locationName);
        withStudentsItem.setItemMeta(withMeta);
        inv.setItem(5, withStudentsItem);

        return inv;
    }

    public NamespacedKey getActionKey() {
        return GuiUtils.getActionKey(this.plugin);
    }
}
