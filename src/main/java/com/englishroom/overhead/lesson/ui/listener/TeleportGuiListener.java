package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.ui.gui.LessonManagementGui;
import com.englishroom.overhead.lesson.ui.gui.TeleportGui;
import java.util.Optional;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.persistence.PersistentDataType;

public final class TeleportGuiListener
implements Listener {
    private final LessonService lessonService;
    private final TeleportGui gui;
    private final LessonManagementGui lessonManagementGui;

    public TeleportGuiListener(LessonService lessonService, TeleportGui gui, LessonManagementGui lessonManagementGui) {
        this.lessonService = lessonService;
        this.gui = gui;
        this.lessonManagementGui = lessonManagementGui;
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
        if (!"טלפורט".equals(event.getView().getTitle())) {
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
            case "to_teacher": {
                this.lessonService.runMacro(teacher, "teleport to teacher");
                break;
            }
            case "to_parkour": {
                this.lessonService.runMacro(teacher, "teleport to parkour");
                break;
            }
            case "to_training": {
                this.lessonService.runMacro(teacher, "training map");
                break;
            }
            case "to_spawn": {
                this.lessonService.runMacro(teacher, "teleport to spawn");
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

