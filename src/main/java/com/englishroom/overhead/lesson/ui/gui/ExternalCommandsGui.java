package com.englishroom.overhead.lesson.ui.gui;

import com.englishroom.overhead.lesson.model.Batch;
import com.englishroom.overhead.lesson.model.ExternalComms;
import com.englishroom.overhead.lesson.repository.ExternalCommsRepository;
import java.util.Arrays;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

public final class ExternalCommandsGui {
    public static final String TITLE = "פקודות נוספות";
    private final NamespacedKey batchKey;
    private final ExternalCommsRepository repository;

    public ExternalCommandsGui(Plugin plugin, ExternalCommsRepository repository) {
        this.batchKey = new NamespacedKey(plugin, "external-batch");
        this.repository = repository;
    }

    public Inventory build() {
        Inventory inv = Bukkit.createInventory(null, (int)27, (String)TITLE);
        ExternalComms externalComms = this.repository.getExternalComms();
        List<Batch> batches = externalComms.getBatches();
        for (int i = 0; i < batches.size() && i < 27; ++i) {
            Batch batch = batches.get(i);
            inv.setItem(i, this.createBatchItem(batch));
        }
        ItemStack backItem = new ItemStack(Material.ARROW);
        ItemMeta backMeta = backItem.getItemMeta();
        backMeta.setDisplayName(ChatColor.RED + "חזרה");
        backMeta.setLore(Arrays.asList(ChatColor.GRAY + "קליק לחזרה"));
        backMeta.getPersistentDataContainer().set(this.batchKey, PersistentDataType.STRING, "back");
        backItem.setItemMeta(backMeta);
        inv.setItem(26, backItem);
        return inv;
    }

    private ItemStack createBatchItem(Batch batch) {
        Material material = Material.getMaterial((String)batch.getIcon().toUpperCase());
        if (material == null) {
            material = Material.STONE;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.GOLD + batch.getName());
        // Intentionally no lore here (avoid showing the raw command list)
        meta.getPersistentDataContainer().set(this.batchKey, PersistentDataType.STRING, batch.getName());
        item.setItemMeta(meta);
        return item;
    }

    public NamespacedKey getBatchKey() {
        return this.batchKey;
    }
}

