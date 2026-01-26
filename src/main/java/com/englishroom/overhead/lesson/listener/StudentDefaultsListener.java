package com.englishroom.overhead.lesson.listener;

import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;

public final class StudentDefaultsListener implements Listener {
    private final LessonService lessonService;
    private final Set<String> lessonWorlds;
    private final boolean keepInventoryEnabled;
    private final boolean immediateRespawnEnabled;

    public StudentDefaultsListener(LessonService lessonService, Set<String> lessonWorlds, 
                                   boolean keepInventoryEnabled, boolean immediateRespawnEnabled) {
        this.lessonService = lessonService;
        this.lessonWorlds = new HashSet<>();
        lessonWorlds.forEach(name -> this.lessonWorlds.add(name.toLowerCase(Locale.ROOT)));
        this.keepInventoryEnabled = keepInventoryEnabled;
        this.immediateRespawnEnabled = immediateRespawnEnabled;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Optional<LessonSession> sessionOpt;
        Player player = event.getPlayer();
        
        Optional<Location> mappedTeacher = this.lessonService.findTeacherForStudent(player.getUniqueId())
            .flatMap(id -> Optional.ofNullable(player.getServer().getPlayer(id)))
            .map(OfflinePlayer::getLocation);
            
        if (mappedTeacher.isPresent()) {
            player.setCompassTarget(mappedTeacher.get());
            return;
        }
        
        Optional<Location> anyTeacher = player.getWorld().getPlayers().stream()
            .filter(p -> p.hasPermission("englishroom.lesson"))
            .findFirst()
            .map(OfflinePlayer::getLocation);
        player.setCompassTarget(anyTeacher.orElse(player.getWorld().getSpawnLocation()));
        
        if (player.hasPermission("englishroom.lesson") && 
            !(sessionOpt = this.lessonService.getSession(player.getUniqueId())).isPresent()) {
            this.lessonService.removeTeacherHotbar(player);
        }
        
        // Default gamemode is Adventure for non-teachers not in a lesson
        // (handled by StudentConnectionListener)
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        Optional<UUID> teacherIdOpt = this.lessonService.findTeacherForStudent(player.getUniqueId());
        
        if (teacherIdOpt.isPresent()) {
            UUID teacherId = teacherIdOpt.get();
            Player teacher = this.lessonService.getPlugin().getServer().getPlayer(teacherId);
            Location spawnerLocation = null;
            Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacherId);
            if (sessionOpt.isPresent()) {
                spawnerLocation = sessionOpt.get().getRespawnLocation();
            }
            
            if (this.keepInventoryEnabled) {
                event.setKeepInventory(true);
                event.getDrops().clear();
                event.setKeepLevel(true);
                event.setDroppedExp(0);
            }
            
            final Player finalPlayer = player;
            final Player finalTeacher = teacher;
            final UUID finalTeacherId = teacherId;
            final Location targetLocation = spawnerLocation != null ? spawnerLocation.clone() : null;
            
            if (this.immediateRespawnEnabled) {
                this.lessonService.getPlugin().getServer().getScheduler().runTaskLater(
                    this.lessonService.getPlugin(), 
                    () -> {
                        if (finalPlayer.isOnline()) {
                            finalPlayer.spigot().respawn();
                            if (targetLocation != null) {
                                finalPlayer.teleport(targetLocation);
                            } else if (finalTeacher != null && finalTeacher.isOnline() && 
                                       this.lessonService.getSession(finalTeacherId).isPresent()) {
                                this.lessonService.teleportToTeacher(finalTeacher, finalPlayer.getUniqueId());
                            }
                        }
                    }, 
                    1L
                );
            } else {
                this.lessonService.getPlugin().getServer().getScheduler().runTaskLater(
                    this.lessonService.getPlugin(), 
                    () -> {
                        if (finalPlayer.isOnline()) {
                            if (targetLocation != null) {
                                finalPlayer.teleport(targetLocation);
                            } else if (finalTeacher != null && finalTeacher.isOnline() && 
                                       this.lessonService.getSession(finalTeacherId).isPresent()) {
                                this.lessonService.teleportToTeacher(finalTeacher, finalPlayer.getUniqueId());
                            }
                        }
                    }, 
                    20L
                );
            }
            return;
        }

        if (player.hasPermission("lesson.teacher")) {
            Optional<LessonSession> sessionOpt = this.lessonService.getSession(player.getUniqueId());
            if (!sessionOpt.isPresent()) {
                return;
            }
            LessonSession session = sessionOpt.get();
            Location spawnerLocation = session.getRespawnLocation();
            if (spawnerLocation == null) {
                return;
            }
            final Player finalPlayer = player;
            final Location targetLocation = spawnerLocation.clone();
            if (this.immediateRespawnEnabled) {
                this.lessonService.getPlugin().getServer().getScheduler().runTaskLater(
                    this.lessonService.getPlugin(), 
                    () -> {
                        if (finalPlayer.isOnline()) {
                            finalPlayer.spigot().respawn();
                            finalPlayer.teleport(targetLocation);
                        }
                    }, 
                    1L
                );
            } else {
                this.lessonService.getPlugin().getServer().getScheduler().runTaskLater(
                    this.lessonService.getPlugin(), 
                    () -> {
                        if (finalPlayer.isOnline()) {
                            finalPlayer.teleport(targetLocation);
                        }
                    }, 
                    20L
                );
            }
        }
    }
}

