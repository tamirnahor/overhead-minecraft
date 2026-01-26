package com.englishroom.overhead.lesson.listener;

import com.englishroom.overhead.lesson.service.LessonService;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class TeacherQuitListener implements Listener {
    private final LessonService lessonService;
    private final Map<UUID, Integer> quitTimers = new HashMap<>();

    public TeacherQuitListener(LessonService lessonService) {
        this.lessonService = lessonService;
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID teacherId = player.getUniqueId();
        this.lessonService.removeTeacherHotbar(player);
        
        if (this.lessonService.getSession(teacherId).isPresent()) {
            // Schedule lesson end after 2 hours (144000 ticks = 7200 seconds = 2 hours)
            int taskId = this.lessonService.getPlugin().getServer().getScheduler().runTaskLater(
                this.lessonService.getPlugin(), 
                () -> {
                    this.quitTimers.remove(teacherId);
                    if (this.lessonService.getSession(teacherId).isPresent()) {
                        this.lessonService.endLesson(teacherId, true, "השיעור נסגר אוטומטית כי המורה יצא.");
                    }
                }, 
                144000L
            ).getTaskId();
            this.quitTimers.put(teacherId, taskId);
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID teacherId = player.getUniqueId();
        Integer taskId = this.quitTimers.remove(teacherId);
        
        if (taskId != null) {
            this.lessonService.getPlugin().getServer().getScheduler().cancelTask(taskId);
        }
        
        if (this.lessonService.getSession(teacherId).isPresent()) {
            this.lessonService.giveTeacherHotbar(player);
        }
    }
}

