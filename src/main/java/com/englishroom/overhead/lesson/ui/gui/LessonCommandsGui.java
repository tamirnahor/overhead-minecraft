package com.englishroom.overhead.lesson.ui.gui;

import com.englishroom.overhead.lesson.model.LessonGuiCommand;
import com.englishroom.overhead.lesson.model.LessonGuiConfig;
import com.englishroom.overhead.lesson.model.LessonGuiLesson;
import com.englishroom.overhead.lesson.repository.LessonCommandsRepository;
import com.englishroom.overhead.lesson.session.LessonSession;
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

public final class LessonCommandsGui {
    public static final String TITLE = "פקודות לשיעור";
    private final NamespacedKey commandKey;
    private final LessonCommandsRepository repository;

    public LessonCommandsGui(Plugin plugin, LessonCommandsRepository repository) {
        this.commandKey = new NamespacedKey(plugin, "lesson-command-gui");
        this.repository = repository;
    }

    public NamespacedKey getCommandKey() {
        return this.commandKey;
    }

    public Inventory build(LessonSession session) {
        Inventory inv = Bukkit.createInventory(null, 27, TITLE);

        LessonGuiConfig config = this.repository.getConfig();
        if (config == null) {
            return inv;
        }

        String lessonIdStr = String.valueOf(session.getLesson().getId());
        LessonGuiLesson target = null;
        for (LessonGuiLesson lesson : config.getLessons()) {
            if (lesson != null && lessonIdStr.equals(lesson.getId())) {
                target = lesson;
                break;
            }
        }

        if (target != null) {
            List<LessonGuiCommand> entries = target.getCommandGui();
            for (int i = 0; i < entries.size() && i < 27; ++i) {
                LessonGuiCommand entry = entries.get(i);
                inv.setItem(i, this.createCommandItem(entry));
            }
        }

        ItemStack backItem = new ItemStack(Material.ARROW);
        ItemMeta backMeta = backItem.getItemMeta();
        backMeta.setDisplayName(ChatColor.RED + "חזרה");
        backMeta.setLore(Arrays.asList(ChatColor.GRAY + "קליק לחזרה"));
        backMeta.getPersistentDataContainer().set(this.commandKey, PersistentDataType.STRING, "back");
        backItem.setItemMeta(backMeta);
        inv.setItem(26, backItem);

        return inv;
    }

    private ItemStack createCommandItem(LessonGuiCommand entry) {
        Material material = Material.getMaterial(entry.getIcon().toUpperCase());
        if (material == null) {
            material = Material.STONE;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.GOLD + entry.getName());
        // Intentionally no lore here (avoid showing the raw command list)
        meta.getPersistentDataContainer().set(this.commandKey, PersistentDataType.STRING, entry.getName());
        item.setItemMeta(meta);
        return item;
    }
}
