package com.englishroom.overhead.lesson.ui.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.InputStreamReader;

public final class AutomationsGui {
    public static final String TITLE = "אוטומציות";
    private final NamespacedKey keyAutomationId;
    private final NamespacedKey keyStudentId;
    private final Plugin plugin;
    private final Map<String, AutomationEntry> automations = new HashMap<>();

    public static class AutomationEntry {
        public final String id;
        public final String label;
        public final String description;
        public final Material item;

        public AutomationEntry(String id, String label, String description, Material item) {
            this.id = id;
            this.label = label;
            this.description = description;
            this.item = item;
        }
    }

    public AutomationsGui(Plugin plugin) {
        this.plugin = plugin;
        this.keyAutomationId = new NamespacedKey(plugin, "automation-id");
        this.keyStudentId = new NamespacedKey(plugin, "automation-student-id");
        this.loadAutomations();
    }

    private void loadAutomations() {
        this.automations.clear();
        File file = new File(this.plugin.getDataFolder(), "StudentsAutomations.yml");
        FileConfiguration config;
        
        if (file.exists()) {
            config = YamlConfiguration.loadConfiguration(file);
        } else {
            // Load from resources
            if (this.plugin.getResource("StudentsAutomations.yml") != null) {
                config = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(this.plugin.getResource("StudentsAutomations.yml"))
                );
                // Save default to data folder
                try {
                    this.plugin.saveResource("StudentsAutomations.yml", false);
                } catch (Exception ignored) {}
            } else {
                this.plugin.getLogger().warning("StudentsAutomations.yml not found!");
                return;
            }
        }

        ConfigurationSection automationsSection = config.getConfigurationSection("automations");
        if (automationsSection == null) {
            this.plugin.getLogger().warning("No automations section found in StudentsAutomations.yml");
            return;
        }

        for (String key : automationsSection.getKeys(false)) {
            ConfigurationSection entry = automationsSection.getConfigurationSection(key);
            if (entry == null) continue;

            String label = entry.getString("label", key);
            String description = entry.getString("description", "");
            String itemName = entry.getString("item", "PAPER");
            
            Material material;
            try {
                material = Material.valueOf(itemName.toUpperCase());
            } catch (IllegalArgumentException e) {
                material = Material.PAPER;
            }

            this.automations.put(key, new AutomationEntry(key, label, description, material));
        }

        this.plugin.getLogger().info("Loaded " + this.automations.size() + " automations");
    }

    public void reload() {
        this.loadAutomations();
    }

    public Inventory build(UUID studentId) {
        int size = Math.min(54, ((this.automations.size() + 8) / 9) * 9);
        if (size < 9) size = 9;
        
        Inventory inv = Bukkit.createInventory(null, size, TITLE);
        
        int slot = 0;
        for (AutomationEntry entry : this.automations.values()) {
            if (slot >= size - 1) break;
            inv.setItem(slot++, this.buildAutomationItem(entry, studentId));
        }
        
        // Back button at last slot
        ItemStack backItem = new ItemStack(Material.BARRIER);
        ItemMeta backMeta = backItem.getItemMeta();
        backMeta.setDisplayName(ChatColor.RED + "חזרה");
        backMeta.getPersistentDataContainer().set(this.keyStudentId, PersistentDataType.STRING, studentId.toString());
        backItem.setItemMeta(backMeta);
        inv.setItem(size - 1, backItem);
        
        return inv;
    }

    private ItemStack buildAutomationItem(AutomationEntry entry, UUID studentId) {
        ItemStack item = new ItemStack(entry.item);
        ItemMeta meta = item.getItemMeta();
        
        meta.setDisplayName(ChatColor.GOLD + entry.label);
        
        List<String> lore = new ArrayList<>();
        // Split description into lines if too long
        String[] words = entry.description.split(" ");
        StringBuilder line = new StringBuilder();
        for (String word : words) {
            if (line.length() + word.length() > 35) {
                lore.add(ChatColor.GRAY + line.toString().trim());
                line = new StringBuilder();
            }
            line.append(word).append(" ");
        }
        if (line.length() > 0) {
            lore.add(ChatColor.GRAY + line.toString().trim());
        }
        
        lore.add("");
        lore.add(ChatColor.YELLOW + "קליק ימני לבחירה");
        
        meta.setLore(lore);
        meta.getPersistentDataContainer().set(this.keyAutomationId, PersistentDataType.STRING, entry.id);
        meta.getPersistentDataContainer().set(this.keyStudentId, PersistentDataType.STRING, studentId.toString());
        item.setItemMeta(meta);
        
        return item;
    }

    public NamespacedKey getAutomationKey() {
        return this.keyAutomationId;
    }

    public NamespacedKey getStudentKey() {
        return this.keyStudentId;
    }

    public AutomationEntry getAutomation(String id) {
        return this.automations.get(id);
    }

    public Map<String, AutomationEntry> getAutomations() {
        return this.automations;
    }
}

