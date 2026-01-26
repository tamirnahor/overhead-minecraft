package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.ui.gui.TeleportMenuGui;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * Listener for the TeleportMenuGui.
 * Handles teleport actions for individual students and "teleport all".
 */
public final class TeleportMenuGuiListener implements Listener {
    private final LessonService lessonService;
    private final TeleportMenuGui gui;

    public TeleportMenuGuiListener(LessonService lessonService, TeleportMenuGui gui) {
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
        if (!TeleportMenuGui.TITLE.equals(event.getView().getTitle())) {
            return;
        }
        
        event.setCancelled(true);
        
        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (sessionOpt.isEmpty()) {
            teacher.closeInventory();
            teacher.sendMessage(ChatColor.RED + "אין לך שיעור פעיל.");
            return;
        }
        
        LessonSession session = sessionOpt.get();
        if (!session.getTeacherId().equals(teacher.getUniqueId())) {
            teacher.closeInventory();
            teacher.sendMessage(ChatColor.RED + "אתה לא המורה של השיעור הזה.");
            return;
        }
        
        ItemStack item = event.getCurrentItem();
        if (item == null || item.getType().isAir() || item.getItemMeta() == null) {
            return;
        }
        
        // Check for navigation
        Integer navPage = item.getItemMeta().getPersistentDataContainer()
            .get(this.gui.getPageKey(), PersistentDataType.INTEGER);
        if (navPage != null) {
            teacher.openInventory(this.gui.build(session, navPage));
            return;
        }
        
        // Check for teleport all button
        Byte teleportAll = item.getItemMeta().getPersistentDataContainer()
            .get(this.gui.getTeleportAllKey(), PersistentDataType.BYTE);
        if (teleportAll != null && teleportAll == 1) {
            this.lessonService.runMacro(teacher, "teleport to teacher");
            teacher.closeInventory();
            return;
        }
        
        // Check for student click
        String studentIdStr = item.getItemMeta().getPersistentDataContainer()
            .get(this.gui.getStudentKey(), PersistentDataType.STRING);
        if (studentIdStr == null) {
            return;
        }
        
        UUID studentId = UUID.fromString(studentIdStr);
        Player student = Bukkit.getPlayer(studentId);
        
        if (student == null || !student.isOnline()) {
            teacher.sendMessage(ChatColor.RED + "התלמיד לא מחובר.");
            return;
        }
        
        if (event.getClick() == ClickType.LEFT || event.getClick() == ClickType.SHIFT_LEFT) {
            // Teleport student to teacher
            student.teleport(teacher.getLocation());
            teacher.sendMessage(ChatColor.GREEN + "התלמיד טולפורט אליך.");
        } else if (event.getClick() == ClickType.RIGHT || event.getClick() == ClickType.SHIFT_RIGHT) {
            // Teleport teacher to student
            this.lessonService.teleportTeacherToStudent(teacher, studentId);
        }
    }

    private int resolveCurrentPage(Inventory inventory) {
        // Check previous button at slot 45
        ItemStack prev = inventory.getItem(45);
        if (prev != null && prev.getItemMeta() != null) {
            Integer target = prev.getItemMeta().getPersistentDataContainer()
                .get(this.gui.getPageKey(), PersistentDataType.INTEGER);
            if (target != null) {
                return target + 1;
            }
        }
        // Check next button at slot 53
        ItemStack next = inventory.getItem(53);
        if (next != null && next.getItemMeta() != null) {
            Integer target = next.getItemMeta().getPersistentDataContainer()
                .get(this.gui.getPageKey(), PersistentDataType.INTEGER);
            if (target != null && target > 0) {
                return target - 1;
            }
        }
        return 0;
    }
}

