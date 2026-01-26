package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.AttendanceStatus;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.ui.gui.ParticipantsGui;
import com.englishroom.overhead.lesson.ui.gui.StudentDetailGui;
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

public final class ParticipantsGuiListener
implements Listener {
    private final LessonService lessonService;
    private final ParticipantsGui gui;
    private final StudentDetailGui detailGui;

    public ParticipantsGuiListener(LessonService lessonService, ParticipantsGui gui, StudentDetailGui detailGui) {
        this.lessonService = lessonService;
        this.gui = gui;
        this.detailGui = detailGui;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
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
        if (!"ניהול משתתפים".equals(event.getView().getTitle())) {
            return;
        }
        event.setCancelled(true);
        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (!sessionOpt.isPresent()) {
            teacher.closeInventory();
            return;
        }
        LessonSession session = sessionOpt.get();
        if (!session.getTeacherId().equals(teacher.getUniqueId())) {
            teacher.closeInventory();
            teacher.sendMessage(ChatColor.RED + "אתה לא המורה של השיעור הזה.");
            return;
        }
        int currentPage = this.resolveCurrentPage(event.getInventory());
        ItemStack item = event.getCurrentItem();
        if (item == null || item.getType().isAir() || item.getItemMeta() == null) {
            return;
        }
        Integer navPage = (Integer)item.getItemMeta().getPersistentDataContainer().get(this.gui.getPageKey(), PersistentDataType.INTEGER);
        if (navPage != null) {
            teacher.openInventory(this.gui.build(sessionOpt.get(), navPage));
            return;
        }
        String studentIdStr = (String)item.getItemMeta().getPersistentDataContainer().get(this.gui.getStudentKey(), PersistentDataType.STRING);
        if (studentIdStr == null) {
            return;
        }
        UUID studentId = UUID.fromString(studentIdStr);
        if (event.getClick() == ClickType.SHIFT_RIGHT) {
            Player student = Bukkit.getPlayer((UUID)studentId);
            if (student != null) {
                student.teleport(teacher.getLocation());
            } else {
                teacher.sendMessage(ChatColor.RED + "התלמיד לא מחובר");
            }
            return;
        }
        if (event.getClick() == ClickType.RIGHT) {
            teacher.openInventory(this.detailGui.build(session, studentId));
            return;
        }
        if (event.getClick() == ClickType.LEFT || event.getClick() == ClickType.SHIFT_LEFT) {
            AttendanceStatus current = session.getAttendance(studentId);
            AttendanceStatus next = this.nextStatus(current);
            this.lessonService.setAttendance(teacher.getUniqueId(), studentId, next);
            teacher.openInventory(this.gui.build(session, currentPage));
        }
    }

    private AttendanceStatus nextStatus(AttendanceStatus status) {
        switch (status) {
            case UNKNOWN: {
                return AttendanceStatus.PRESENT;
            }
            case PRESENT: {
                return AttendanceStatus.ABSENT;
            }
        }
        return AttendanceStatus.UNKNOWN;
    }

    private int resolveCurrentPage(Inventory inventory) {
        Integer target;
        Integer target2;
        ItemStack prev = inventory.getItem(45);
        if (prev != null && prev.getItemMeta() != null && (target2 = (Integer)prev.getItemMeta().getPersistentDataContainer().get(this.gui.getPageKey(), PersistentDataType.INTEGER)) != null) {
            return target2 + 1;
        }
        ItemStack next = inventory.getItem(53);
        if (next != null && next.getItemMeta() != null && (target = (Integer)next.getItemMeta().getPersistentDataContainer().get(this.gui.getPageKey(), PersistentDataType.INTEGER)) != null && target > 0) {
            return target - 1;
        }
        return 0;
    }
}

