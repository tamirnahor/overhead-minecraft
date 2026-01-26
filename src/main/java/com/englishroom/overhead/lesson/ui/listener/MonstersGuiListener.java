package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.ui.gui.LessonManagementGui;
import com.englishroom.overhead.lesson.ui.gui.MonstersAmountGui;
import com.englishroom.overhead.lesson.ui.gui.MonstersGui;
import java.util.Optional;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.persistence.PersistentDataType;

public final class MonstersGuiListener
implements Listener {
    private final LessonService lessonService;
    private final MonstersGui gui;
    private final LessonManagementGui lessonManagementGui;
    private final MonstersAmountGui monstersAmountGui;

    public MonstersGuiListener(LessonService lessonService, MonstersGui gui, LessonManagementGui lessonManagementGui, MonstersAmountGui monstersAmountGui) {
        this.lessonService = lessonService;
        this.gui = gui;
        this.lessonManagementGui = lessonManagementGui;
        this.monstersAmountGui = monstersAmountGui;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        Player teacher = (Player)event.getWhoClicked();
        if (!teacher.isOnline()) {
            return;
        }
        if (!teacher.hasPermission("lesson.teacher")) {
            return;
        }
        if (event.getView() == null || event.getView().getTitle() == null) {
            return;
        }
        if (!"מונסטרים".equals(event.getView().getTitle())) {
            return;
        }
        event.setCancelled(true);
        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (!sessionOpt.isPresent()) {
            teacher.closeInventory();
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל." + ChatColor.GRAY + " הפעלת מאקרו מחייבת שיעור פעיל.");
            return;
        }
        LessonSession session = sessionOpt.get();
        if (!session.getTeacherId().equals(teacher.getUniqueId())) {
            teacher.closeInventory();
            teacher.sendMessage(ChatColor.RED + "אין לך הרשאה לבצע פעולה זו.");
            return;
        }
        if (event.getCurrentItem() == null || event.getCurrentItem().getType().isAir() || event.getCurrentItem().getItemMeta() == null) {
            return;
        }
        if (event.getClick() != ClickType.RIGHT) {
            return;
        }
        String action = (String)event.getCurrentItem().getItemMeta().getPersistentDataContainer().get(this.gui.getActionKey(), PersistentDataType.STRING);
        if (action == null || action.trim().isEmpty()) {
            return;
        }
        switch (action) {
            case "zombie_apocalypse": {
                teacher.openInventory(this.monstersAmountGui.build("zombie apocalypse"));
                break;
            }
            case "cow_apocalypse": {
                teacher.openInventory(this.monstersAmountGui.build("cow apocalypse"));
                break;
            }
            case "chicken_apocalypse": {
                teacher.openInventory(this.monstersAmountGui.build("chicken apocalypse"));
                break;
            }
            case "skeleton_apocalypse": {
                teacher.openInventory(this.monstersAmountGui.build("skeleton apocalypse"));
                break;
            }
            case "creeper_apocalypse": {
                teacher.openInventory(this.monstersAmountGui.build("creeper apocalypse"));
                break;
            }
            case "pig_apocalypse": {
                teacher.openInventory(this.monstersAmountGui.build("pig apocalypse"));
                break;
            }
            case "pillager_apocalypse": {
                teacher.openInventory(this.monstersAmountGui.build("pillager apocalypse"));
                break;
            }
            case "silverfish_apocalypse": {
                teacher.openInventory(this.monstersAmountGui.build("silverfish apocalypse"));
                break;
            }
            case "villager_apocalypse": {
                teacher.openInventory(this.monstersAmountGui.build("villager apocalypse"));
                break;
            }
            case "ghast_apocalypse": {
                teacher.openInventory(this.monstersAmountGui.build("ghast apocalypse"));
                break;
            }
            case "blaze_apocalypse": {
                teacher.openInventory(this.monstersAmountGui.build("blaze apocalypse"));
                break;
            }
            case "enderman_apocalypse": {
                teacher.openInventory(this.monstersAmountGui.build("enderman apocalypse"));
                break;
            }
            case "back": {
                if (sessionOpt.isPresent()) {
                    teacher.openInventory(this.lessonManagementGui.build(sessionOpt.get()));
                    break;
                }
                teacher.closeInventory();
                break;
            }
            default: {
                teacher.sendMessage(ChatColor.YELLOW + "פעולה לא מוכרת: " + action);
            }
        }
    }
}

