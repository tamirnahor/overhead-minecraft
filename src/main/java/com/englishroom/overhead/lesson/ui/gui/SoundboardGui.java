package com.englishroom.overhead.lesson.ui.gui;

import com.englishroom.overhead.lesson.model.SoundboardConfig;
import com.englishroom.overhead.lesson.model.SoundboardSound;
import com.englishroom.overhead.lesson.repository.SoundboardRepository;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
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

public final class SoundboardGui {
    public static final String DEFAULT_TITLE = "לוח צלילים";
    private final NamespacedKey actionKey;
    private final NamespacedKey pageKey;
    private final SoundboardRepository repository;
    private final Map<String, String> labels = new HashMap<String, String>();

    public SoundboardGui(Plugin plugin, SoundboardRepository repository) {
        this.actionKey = new NamespacedKey(plugin, "soundboard-action");
        this.pageKey = new NamespacedKey(plugin, "soundboard-page");
        this.repository = repository;
    }

    public Inventory build() {
        return this.build(0, false);
    }

    public Inventory build(int page) {
        return this.build(page, false);
    }

    public Inventory build(int page, boolean showStop) {
        SoundboardConfig config = this.repository != null ? this.repository.getConfig() : null;
        String title = config != null && config.getTitle() != null && !config.getTitle().trim().isEmpty() ? config.getTitle().trim() : DEFAULT_TITLE;
        int rows = config != null ? config.getRowsOrDefault(6) : 6;
        int size = rows * 9;

        List<SoundboardSound> sounds = (config != null && config.getSounds() != null) ? config.getSounds() : List.of();

        // Always reserve the bottom row for controls (stop + pagination).
        int controlsRowStart = Math.max(0, size - 9);
        int perPage = Math.max(1, controlsRowStart);
        int totalPages = Math.max(1, (int)Math.ceil((double)sounds.size() / (double)perPage));
        int safePage = page;
        if (safePage < 0) {
            safePage = 0;
        }
        if (safePage >= totalPages) {
            safePage = totalPages - 1;
        }

        String fullTitle = totalPages > 1 ? title + " (" + (safePage + 1) + "/" + totalPages + ")" : title;
        Inventory inv = Bukkit.createInventory(null, size, fullTitle);

        int start = safePage * perPage;
        int end = Math.min(sounds.size(), start + perPage);

        boolean[] usedSlots = new boolean[size];
        for (int i = controlsRowStart; i < size; i++) {
            usedSlots[i] = true;
        }

        int autoSlot = 0;
        for (int i = start; i < end; i++) {
            SoundboardSound sound = sounds.get(i);
            if (sound == null) {
                continue;
            }

            String id = sound.getId();
            String displayName = sound.getName();
            String soundKey = sound.getSound();
            if (id == null || id.trim().isEmpty() || soundKey == null || soundKey.trim().isEmpty()) {
                continue;
            }

            Material icon = Material.NOTE_BLOCK;
            if (sound.getIcon() != null && !sound.getIcon().trim().isEmpty()) {
                Material parsed = Material.matchMaterial(sound.getIcon().trim());
                if (parsed != null) {
                    icon = parsed;
                }
            }

            int slot = -1;
            if (sound.getSlot() != null) {
                int s = sound.getSlot().intValue();
                if (s >= 0 && s < controlsRowStart && !usedSlots[s]) {
                    slot = s;
                }
            }

            if (slot == -1) {
                while (autoSlot < size && usedSlots[autoSlot]) {
                    autoSlot++;
                }
                if (autoSlot >= controlsRowStart) {
                    break;
                }
                slot = autoSlot;
                autoSlot++;
            }

            usedSlots[slot] = true;

            ItemStack item = new ItemStack(icon);
            ItemMeta meta = item.getItemMeta();
            meta.setDisplayName(ChatColor.AQUA + (displayName == null || displayName.trim().isEmpty() ? id : displayName));
            meta.getPersistentDataContainer().set(this.actionKey, PersistentDataType.STRING, id);
            meta.getPersistentDataContainer().set(this.pageKey, PersistentDataType.INTEGER, safePage);
            List<String> lore = new ArrayList<String>();
            lore.add(ChatColor.GRAY + "קליק להשמעה");
            if (sound.getLore() != null && !sound.getLore().isEmpty()) {
                lore.addAll(sound.getLore());
            }
            meta.setLore(lore);
            item.setItemMeta(meta);
            inv.setItem(slot, item);
        }

        // Controls row
        int prevSlot = controlsRowStart + 2;
        int stopSlot = controlsRowStart + 4;
        int nextSlot = controlsRowStart + 6;
        int pageSlot = controlsRowStart + 8;

        if (totalPages > 1) {
            inv.setItem(prevSlot, this.navItem(Material.ARROW, ChatColor.YELLOW + "הקודם", "nav_prev", safePage));
            inv.setItem(nextSlot, this.navItem(Material.SPECTRAL_ARROW, ChatColor.YELLOW + "הבא", "nav_next", safePage));
            inv.setItem(pageSlot, this.navItem(Material.PAPER, ChatColor.GRAY + "עמוד " + (safePage + 1) + "/" + totalPages, "nav_page", safePage));
        }

        if (showStop) {
            inv.setItem(stopSlot, this.navItem(Material.RED_WOOL, ChatColor.RED + "לעצור את הסאונד", "stop_sound", safePage));
        }

        return inv;
    }

    public NamespacedKey getActionKey() {
        return this.actionKey;
    }

    public NamespacedKey getPageKey() {
        return this.pageKey;
    }

    public boolean matchesTitle(String inventoryTitle) {
        if (inventoryTitle == null) {
            return false;
        }
        SoundboardConfig config = this.repository != null ? this.repository.getConfig() : null;
        String title = config != null && config.getTitle() != null && !config.getTitle().trim().isEmpty() ? config.getTitle().trim() : DEFAULT_TITLE;
        return inventoryTitle.equals(title) || inventoryTitle.startsWith(title + " (");
    }

    public SoundboardSound findSoundById(String id) {
        if (id == null || id.trim().isEmpty()) {
            return null;
        }
        SoundboardConfig config = this.repository != null ? this.repository.getConfig() : null;
        if (config == null || config.getSounds() == null) {
            return null;
        }
        for (SoundboardSound s : config.getSounds()) {
            if (s != null && s.getId() != null && s.getId().equalsIgnoreCase(id)) {
                return s;
            }
        }
        return null;
    }

    private ItemStack navItem(Material material, String name, String actionId, int page) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.getPersistentDataContainer().set(this.actionKey, PersistentDataType.STRING, actionId);
        meta.getPersistentDataContainer().set(this.pageKey, PersistentDataType.INTEGER, page);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack action(Material material, String name, String actionId) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName((String)(name == null ? ChatColor.WHITE + actionId : name));
        meta.getPersistentDataContainer().set(this.actionKey, PersistentDataType.STRING, actionId);
        meta.setLore(Arrays.asList(ChatColor.GRAY + "קליק להשמעה"));
        item.setItemMeta(meta);
        return item;
    }
}

