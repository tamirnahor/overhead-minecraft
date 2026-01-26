package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.model.SoundboardSound;
import com.englishroom.overhead.lesson.ui.gui.SoundboardGui;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.persistence.PersistentDataType;

public final class SoundboardGuiListener
implements Listener {
    private final LessonService lessonService;
    private final SoundboardGui gui;

    public SoundboardGuiListener(LessonService lessonService, SoundboardGui gui) {
        this.lessonService = lessonService;
        this.gui = gui;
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
        if (!this.gui.matchesTitle(event.getView().getTitle())) {
            return;
        }
        event.setCancelled(true);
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

        Integer page = (Integer)event.getCurrentItem().getItemMeta().getPersistentDataContainer().get(this.gui.getPageKey(), PersistentDataType.INTEGER);
        int currentPage = page != null ? page.intValue() : 0;

        if ("nav_prev".equalsIgnoreCase(action)) {
            boolean showStop = this.lessonService.getActiveSoundboardSound(teacher.getUniqueId()) != null;
            teacher.openInventory(this.gui.build(currentPage - 1, showStop));
            return;
        }
        if ("nav_next".equalsIgnoreCase(action)) {
            boolean showStop = this.lessonService.getActiveSoundboardSound(teacher.getUniqueId()) != null;
            teacher.openInventory(this.gui.build(currentPage + 1, showStop));
            return;
        }
        if ("nav_page".equalsIgnoreCase(action)) {
            return;
        }

        if ("stop_sound".equalsIgnoreCase(action)) {
            Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
            if (sessionOpt.isEmpty()) {
                return;
            }

            String active = this.lessonService.getActiveSoundboardSound(teacher.getUniqueId());
            if (active == null || active.trim().isEmpty()) {
                teacher.openInventory(this.gui.build(currentPage, false));
                return;
            }

            LessonSession session = sessionOpt.get();
            teacher.stopSound(active);
            for (UUID sid : session.getStudents()) {
                Player student = teacher.getServer().getPlayer(sid);
                if (student == null || !student.isOnline()) {
                    continue;
                }
                student.stopSound(active);
            }

            this.lessonService.setActiveSoundboardSound(teacher.getUniqueId(), null);
            teacher.openInventory(this.gui.build(currentPage, false));
            return;
        }

        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (sessionOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            return;
        }

        SoundboardSound sound = this.gui.findSoundById(action);
        if (sound == null || sound.getSound() == null || sound.getSound().trim().isEmpty()) {
            teacher.sendMessage(ChatColor.YELLOW + "סאונד לא נמצא: " + action);
            return;
        }

        String soundKey = sound.getSound().trim();
        float volume = sound.getVolumeOrDefault(1.0f);
        float pitch = sound.getPitchOrDefault(1.0f);

        LessonSession session = sessionOpt.get();

        // Stop any previously-active sound for this lesson (prevents layering)
        String previous = this.lessonService.getActiveSoundboardSound(teacher.getUniqueId());
        if (previous != null && !previous.trim().isEmpty() && !previous.equalsIgnoreCase(soundKey)) {
            teacher.stopSound(previous);
            for (UUID sid : session.getStudents()) {
                Player student = teacher.getServer().getPlayer(sid);
                if (student == null || !student.isOnline()) {
                    continue;
                }
                student.stopSound(previous);
            }
        }

        // teacher
        teacher.playSound(teacher.getLocation(), soundKey, volume, pitch);

        // students
        for (UUID sid : session.getStudents()) {
            Player student = teacher.getServer().getPlayer(sid);
            if (student == null || !student.isOnline()) {
                continue;
            }
            student.playSound(student.getLocation(), soundKey, volume, pitch);
        }

        this.lessonService.setActiveSoundboardSound(teacher.getUniqueId(), soundKey);
        teacher.openInventory(this.gui.build(currentPage, true));
    }
}

