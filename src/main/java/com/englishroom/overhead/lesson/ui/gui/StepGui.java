package com.englishroom.overhead.lesson.ui.gui;

import com.englishroom.overhead.lesson.model.LessonStep;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.session.StepStatus;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

public final class StepGui {
    public static final String TITLE = "ניהול שיעור";
    private static final int PAGE_SIZE = 18;
    private static final int INVENTORY_SIZE = 27;
    private final Plugin plugin;
    private final NamespacedKey keyStepId;

    public StepGui(Plugin plugin) {
        this.plugin = plugin;
        this.keyStepId = new NamespacedKey(plugin, "step-id");
    }

    public Inventory build(LessonSession session) {
        return this.build(session, 0);
    }

    public Inventory build(LessonSession session, int page) {
        Inventory inv = Bukkit.createInventory(null, (int)27, (String)TITLE);
        List<LessonStep> steps = session.getLesson().getSteps();
        int totalSteps = steps.size();
        int totalPages = Math.max(1, (int)Math.ceil((double)totalSteps / 18.0));
        int pageIndex = Math.max(0, Math.min(page, totalPages - 1));
        int start = pageIndex * 18;
        int end = Math.min(start + 18, totalSteps);
        int slot = 0;
        for (int i = start; i < end; ++i) {
            LessonStep step = steps.get(i);
            inv.setItem(slot++, this.stepItem(step, session.getStepStatus(step.getStepId())));
        }
        inv.setItem(21, this.navItem(pageIndex > 0, ChatColor.YELLOW + "עמוד קודם", pageIndex - 1));
        inv.setItem(23, this.navItem(pageIndex < totalPages - 1, ChatColor.YELLOW + "עמוד הבא", pageIndex + 1));
        return inv;
    }

    private ItemStack stepItem(LessonStep step, StepStatus status) {
        Material material;
        ChatColor color = switch (status) {
            case COMPLETED -> {
                material = Material.GREEN_STAINED_GLASS_PANE;
                yield ChatColor.GREEN;
            }
            case PARTIAL -> {
                material = Material.YELLOW_STAINED_GLASS_PANE;
                yield ChatColor.YELLOW;
            }
            default -> {
                material = Material.RED_STAINED_GLASS_PANE;
                yield ChatColor.RED;
            }
        };
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.BOLD + "" + color + "שלב " + (step.getStepId() + 1) + ": " + step.getStepName());
        ArrayList<String> lore = new ArrayList<String>();
        lore.add(ChatColor.GRAY + step.getDisplayText());
        lore.add(ChatColor.BLUE + "סוג: " + step.getStepType());
        if (step.getStepAction() != null && !step.getStepAction().trim().isEmpty()) {
            lore.add(ChatColor.BLUE + "פעולה: " + step.getStepAction());
        }
        if (step.getStepTimer() != null && !step.getStepTimer().equals("0")) {
            lore.add(ChatColor.BLUE + "טיימר: " + step.getStepTimer());
        }
        lore.add("");
        lore.add(ChatColor.YELLOW + "לחץ לשינוי סטטוס");
        meta.setLore(lore);
        if (status == StepStatus.COMPLETED) {
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ENCHANTS});
        }
        meta.getPersistentDataContainer().set(this.keyStepId, PersistentDataType.INTEGER, step.getStepId());
        item.setItemMeta(meta);
        return item;
    }

    public NamespacedKey getStepKey() {
        return this.keyStepId;
    }

    private ItemStack navItem(boolean enabled, String name, int targetPage) {
        ItemStack item = new ItemStack(enabled ? Material.ARROW : Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        if (enabled) {
            meta.getPersistentDataContainer().set(new NamespacedKey(this.plugin, "step-page"), PersistentDataType.INTEGER, targetPage);
            meta.setLore(Collections.singletonList(ChatColor.GRAY + "קליק לדפדוף"));
        }
        item.setItemMeta(meta);
        return item;
    }
}

