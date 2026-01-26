package com.englishroom.overhead.lesson.ui.gui;

import com.englishroom.overhead.lesson.model.LessonGuiCommand;
import java.util.ArrayList;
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

/**
 * GUI for lesson command prompt.
 * Shows green wool (good), red wool (bad), and barrier (cancel) options.
 */
public final class LessonCommandPromptGui {
    public static final String TITLE = "איך עבר השלב?";
    private final NamespacedKey choiceKey;

    public LessonCommandPromptGui(Plugin plugin) {
        this.choiceKey = new NamespacedKey(plugin, "lesson-command-choice");
    }

    public Inventory build(LessonGuiCommand command) {
        Inventory inv = Bukkit.createInventory(null, 9, TITLE);

        // Filler glass
        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta fillerMeta = filler.getItemMeta();
        fillerMeta.setDisplayName(" ");
        filler.setItemMeta(fillerMeta);
        for (int i = 0; i < inv.getSize(); ++i) {
            inv.setItem(i, filler);
        }

        String commandName = command != null ? command.getName() : "פקודה";

        // Info item (top left, slot 0) - Shows what will happen next
        ItemStack info = new ItemStack(Material.BOOK);
        ItemMeta infoMeta = info.getItemMeta();
        infoMeta.setDisplayName(ChatColor.AQUA + "הפקודה הבאה:");
        List<String> infoLore = new ArrayList<>();
        infoLore.add(ChatColor.WHITE + commandName);
        infoLore.add("");
        infoLore.add(ChatColor.GRAY + "פקודות שיתבצעו:");
        if (command != null && command.getCommands() != null && !command.getCommands().isEmpty()) {
            for (String cmd : command.getCommands()) {
                if (cmd != null && !cmd.trim().isEmpty()) {
                    // Truncate long commands for display
                    String displayCmd = cmd.length() > 35 ? cmd.substring(0, 32) + "..." : cmd;
                    infoLore.add(ChatColor.DARK_GRAY + "• " + ChatColor.GRAY + displayCmd);
                }
            }
        } else {
            infoLore.add(ChatColor.DARK_GRAY + "(אין פקודות)");
        }
        infoMeta.setLore(infoLore);
        info.setItemMeta(infoMeta);

        // Green wool - Good
        ItemStack good = new ItemStack(Material.LIME_WOOL);
        ItemMeta goodMeta = good.getItemMeta();
        goodMeta.setDisplayName(ChatColor.GREEN + "טוב");
        List<String> goodLore = new ArrayList<>();
        goodLore.add(ChatColor.GRAY + "השלב עבר בהצלחה");
        goodLore.add(ChatColor.DARK_GRAY + "בחר כדי להמשיך לפקודה הבאה");
        goodMeta.setLore(goodLore);
        goodMeta.getPersistentDataContainer().set(this.choiceKey, PersistentDataType.STRING, "good");
        good.setItemMeta(goodMeta);

        // Red wool - Bad
        ItemStack bad = new ItemStack(Material.RED_WOOL);
        ItemMeta badMeta = bad.getItemMeta();
        badMeta.setDisplayName(ChatColor.GOLD + "לא טוב");
        List<String> badLore = new ArrayList<>();
        badLore.add(ChatColor.GRAY + "השלב לא עבר טוב");
        badLore.add(ChatColor.DARK_GRAY + "בחר כדי להמשיך לפקודה הבאה");
        badMeta.setLore(badLore);
        badMeta.getPersistentDataContainer().set(this.choiceKey, PersistentDataType.STRING, "bad");
        bad.setItemMeta(badMeta);

        // Barrier - Cancel
        ItemStack cancel = new ItemStack(Material.BARRIER);
        ItemMeta cancelMeta = cancel.getItemMeta();
        cancelMeta.setDisplayName(ChatColor.RED + "בטל");
        List<String> cancelLore = new ArrayList<>();
        cancelLore.add(ChatColor.GRAY + "בטל את הפקודה הנוכחית");
        cancelLore.add(ChatColor.DARK_GRAY + "לא תתבצע שום פעולה");
        cancelMeta.setLore(cancelLore);
        cancelMeta.getPersistentDataContainer().set(this.choiceKey, PersistentDataType.STRING, "cancel");
        cancel.setItemMeta(cancelMeta);

        // Layout: [info] [filler] [cancel] [filler] [filler] [filler] [bad] [filler] [good]
        inv.setItem(0, info);
        inv.setItem(2, cancel);
        inv.setItem(6, bad);
        inv.setItem(8, good);

        return inv;
    }

    public NamespacedKey getChoiceKey() {
        return this.choiceKey;
    }
}

