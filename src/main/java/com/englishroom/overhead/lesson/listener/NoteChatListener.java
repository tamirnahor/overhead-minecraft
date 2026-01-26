package com.englishroom.overhead.lesson.listener;

import com.englishroom.overhead.lesson.service.LessonService;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

public class NoteChatListener implements Listener {
    private final LessonService lessonService;

    public NoteChatListener(LessonService lessonService) {
        this.lessonService = lessonService;
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (!player.hasPermission("englishroom.lesson")) {
            return;
        }
        
        Optional<String> pendingAction = this.lessonService.getPendingNoteAction(player.getUniqueId());
        boolean pendingComplete = this.lessonService.isPendingCompleteLesson(player.getUniqueId());
        Optional<Integer> pendingStep = this.lessonService.getPendingStepStatusChange(player.getUniqueId());
        Optional<UUID> pendingStudent = this.lessonService.getPendingStudentNote(player.getUniqueId());
        
        if (pendingAction.isPresent() || pendingComplete || pendingStep.isPresent() || pendingStudent.isPresent()) {
            event.setCancelled(true);
            String note = event.getMessage();
            this.lessonService.clearPendingNote(player.getUniqueId());
            
            if (pendingAction.isPresent()) {
                String action = pendingAction.get();
                if (action.equals("nextstep")) {
                    this.lessonService.nextStep(player.getUniqueId(), note);
                    this.lessonService.getSession(player.getUniqueId())
                        .ifPresent(session -> this.lessonService.openLessonBook(player));
                } else if (action.startsWith("PlayerControl:")) {
                    String[] parts = action.split(":", 5);
                    if (parts.length >= 4) {
                        UUID studentId = UUID.fromString(parts[1]);
                        String function = parts[2];
                        String value = parts[3];
                        this.lessonService.logPlayerControl(player.getUniqueId(), studentId, function, value, note);
                    }
                } else {
                    this.lessonService.logPlayerControl(player.getUniqueId(), player.getUniqueId(), action, "", note);
                }
            } else if (pendingComplete) {
                this.lessonService.endLesson(player.getUniqueId(), true, note);
            } else if (pendingStep.isPresent()) {
                this.lessonService.applyPendingStepStatusChange(player.getUniqueId(), note);
            } else if (pendingStudent.isPresent()) {
                UUID studentId = pendingStudent.get();
                this.lessonService.logNote(player.getUniqueId(), studentId, note);
            }
        }
    }
}

