package com.englishroom.overhead.lesson.listener;

import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.potion.PotionEffect;

/**
 * Listener that preserves potion effects for players participating in a lesson
 * when they die and respawn. Effects are saved on death and re-applied on respawn.
 */
public final class LessonEffectsPersistenceListener implements Listener {
    private final LessonService lessonService;
    private final Map<UUID, List<PotionEffect>> savedEffects = new HashMap<>();

    public LessonEffectsPersistenceListener(LessonService lessonService) {
        this.lessonService = lessonService;
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (!this.isParticipantInActiveLesson(player)) {
            return;
        }

        List<PotionEffect> effects = new ArrayList<>(player.getActivePotionEffects());
        if (effects.isEmpty()) {
            this.savedEffects.remove(player.getUniqueId());
            return;
        }

        this.savedEffects.put(player.getUniqueId(), effects);
    }

    @EventHandler
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();

        List<PotionEffect> effects = this.savedEffects.get(playerId);
        if (effects == null || effects.isEmpty()) {
            return;
        }

        if (!this.isParticipantInActiveLesson(player)) {
            this.savedEffects.remove(playerId);
            return;
        }

        // Schedule effect restoration after respawn (effects might be cleared during respawn)
        this.lessonService.getPlugin().getServer().getScheduler().runTaskLater(
            this.lessonService.getPlugin(), 
            () -> {
                if (!player.isOnline()) {
                    this.savedEffects.remove(playerId);
                    return;
                }

                boolean allApplied = true;
                for (PotionEffect effect : effects) {
                    allApplied &= player.addPotionEffect(effect, true);
                }

                final boolean finalAllApplied = allApplied;
                final List<PotionEffect> finalEffects = new ArrayList<>(effects);

                // Verify effects were applied
                this.lessonService.getPlugin().getServer().getScheduler().runTaskLater(
                    this.lessonService.getPlugin(),
                    () -> {
                        if (!player.isOnline()) {
                            this.savedEffects.remove(playerId);
                            return;
                        }

                        boolean allPresent = true;
                        for (PotionEffect effect : finalEffects) {
                            if (!player.hasPotionEffect(effect.getType())) {
                                allPresent = false;
                                break;
                            }
                        }

                        if (finalAllApplied && allPresent) {
                            player.sendMessage("האפקטים שלך חזרו");
                        }

                        this.savedEffects.remove(playerId);
                    }, 
                    1L
                );
            }, 
            1L
        );
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        this.savedEffects.remove(event.getPlayer().getUniqueId());
    }

    private boolean isParticipantInActiveLesson(Player player) {
        UUID playerId = player.getUniqueId();

        // Check if player is a teacher with an active session
        if (player.hasPermission("lesson.teacher")) {
            Optional<LessonSession> sessionOpt = this.lessonService.getSession(playerId);
            if (sessionOpt.isPresent()) {
                return true;
            }
        }

        // Check if player is a student in someone's lesson
        Optional<UUID> teacherIdOpt = this.lessonService.findTeacherForStudent(playerId);
        return teacherIdOpt.isPresent() && this.lessonService.getSession(teacherIdOpt.get()).isPresent();
    }
}

