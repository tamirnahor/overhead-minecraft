package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.ui.gui.AddStudentConfirmGui;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public final class AddStudentConfirmGuiListener implements Listener {
    private final LessonService lessonService;
    private final AddStudentConfirmGui gui;

    public AddStudentConfirmGuiListener(LessonService lessonService, AddStudentConfirmGui gui) {
        this.lessonService = lessonService;
        this.gui = gui;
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

        if (!AddStudentConfirmGui.TITLE.equals(event.getView().getTitle())) {
            return;
        }

        event.setCancelled(true);

        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (!sessionOpt.isPresent()) {
            teacher.closeInventory();
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל");
            return;
        }

        LessonSession session = sessionOpt.get();
        if (!session.getTeacherId().equals(teacher.getUniqueId())) {
            teacher.closeInventory();
            teacher.sendMessage(ChatColor.RED + "אתה לא המורה של השיעור הזה.");
            return;
        }

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType().isAir() || clicked.getItemMeta() == null) {
            return;
        }

        String studentIdStr = clicked.getItemMeta().getPersistentDataContainer().get(this.gui.getStudentKey(), PersistentDataType.STRING);
        if (studentIdStr == null) {
            return;
        }

        UUID studentId = UUID.fromString(studentIdStr);

        switch (clicked.getType()) {
            case LIME_WOOL:
                this.lessonService.addPlayer(teacher.getUniqueId(), studentId, "");
                Player student = Bukkit.getPlayer(studentId);
                if (student != null && student.isOnline()) {
                    teacher.sendMessage(ChatColor.GREEN + "התלמיד " + student.getName() + " נוסף לשיעור.");
                } else {
                    teacher.sendMessage(ChatColor.GREEN + "התלמיד נוסף לשיעור.");
                }
                teacher.closeInventory();
                break;
            case RED_WOOL:
                teacher.closeInventory();
                break;
            default:
                break;
        }
    }
}
