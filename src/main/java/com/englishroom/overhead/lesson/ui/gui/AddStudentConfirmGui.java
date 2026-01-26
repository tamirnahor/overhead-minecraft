package com.englishroom.overhead.lesson.ui.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

public final class AddStudentConfirmGui {
    public static final String TITLE = "הוספת תלמיד";

    private final NamespacedKey studentKey;

    public AddStudentConfirmGui(Plugin plugin) {
        this.studentKey = new NamespacedKey(plugin, "add-student-id");
    }

    public Inventory build(Player target) {
        Inventory inv = Bukkit.createInventory(null, 9, TITLE);

        // Filler glass
        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta fillerMeta = filler.getItemMeta();
        fillerMeta.setDisplayName(" ");
        filler.setItemMeta(fillerMeta);
        for (int i = 0; i < inv.getSize(); ++i) {
            inv.setItem(i, filler);
        }

        String playerName = target.getName();

        // Yes button
        ItemStack yes = new ItemStack(Material.LIME_WOOL);
        ItemMeta yesMeta = yes.getItemMeta();
        yesMeta.setDisplayName(ChatColor.GREEN + "להוסיף את " + playerName + " לשיעור?");
        List<String> yesLore = new ArrayList<String>();
        yesLore.add(ChatColor.GRAY + "לחץ כדי להוסיף את התלמיד לשיעור הנוכחי");
        yesMeta.setLore(yesLore);
        yesMeta.getPersistentDataContainer().set(this.studentKey, PersistentDataType.STRING, target.getUniqueId().toString());
        yes.setItemMeta(yesMeta);

        // No button
        ItemStack no = new ItemStack(Material.RED_WOOL);
        ItemMeta noMeta = no.getItemMeta();
        noMeta.setDisplayName(ChatColor.RED + "לא להוסיף");
        List<String> noLore = new ArrayList<String>();
        noLore.add(ChatColor.GRAY + "לחץ כדי לבטל");
        noMeta.setLore(noLore);
        noMeta.getPersistentDataContainer().set(this.studentKey, PersistentDataType.STRING, target.getUniqueId().toString());
        no.setItemMeta(noMeta);

        inv.setItem(3, yes);
        inv.setItem(5, no);

        return inv;
    }

    public NamespacedKey getStudentKey() {
        return this.studentKey;
    }
}
