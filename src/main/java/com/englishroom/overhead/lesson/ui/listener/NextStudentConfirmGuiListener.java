package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.ui.gui.NextStudentConfirmGui;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * Listener for NextStudentConfirmGui.
 * Handles confirmation or cancellation of starting the next student round.
 */
public final class NextStudentConfirmGuiListener implements Listener {
    private final LessonService lessonService;
    private final NextStudentConfirmGui gui;

    public NextStudentConfirmGuiListener(LessonService lessonService, NextStudentConfirmGui gui) {
        this.lessonService = lessonService;
        this.gui = gui;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player teacher)) {
            return;
        }
        if (!teacher.isOnline()) {
            return;
        }
        if (!teacher.hasPermission("lesson.teacher")) {
            return;
        }
        if (event.getView() == null || event.getView().getTitle() == null) {
            return;
        }
        if (!NextStudentConfirmGui.TITLE.equals(event.getView().getTitle())) {
            return;
        }
        
        event.setCancelled(true);
        
        ItemStack item = event.getCurrentItem();
        if (item == null || item.getType().isAir() || item.getItemMeta() == null) {
            return;
        }
        
        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (sessionOpt.isEmpty()) {
            teacher.closeInventory();
            teacher.sendMessage(ChatColor.RED + "אין לך שיעור פעיל.");
            return;
        }
        
        // Check for confirm button
        Byte confirm = item.getItemMeta().getPersistentDataContainer()
            .get(this.gui.getConfirmKey(), PersistentDataType.BYTE);
        if (confirm != null && confirm == 1) {
            teacher.closeInventory();
            // Start the round and go to first student
            this.lessonService.startNextStudentRound(teacher.getUniqueId());
            Optional<UUID> nextOpt = this.lessonService.nextStudent(teacher.getUniqueId());
            if (nextOpt.isPresent()) {
                this.lessonService.teleportTeacherToStudent(teacher, nextOpt.get());
            }
            return;
        }
        
        // Check for cancel button
        Byte cancel = item.getItemMeta().getPersistentDataContainer()
            .get(this.gui.getCancelKey(), PersistentDataType.BYTE);
        if (cancel != null && cancel == 1) {
            teacher.closeInventory();
            return;
        }
    }
}

