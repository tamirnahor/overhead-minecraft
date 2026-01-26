package com.englishroom.overhead.lesson.listener;

import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.AreaEffectCloudApplyEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.projectiles.ProjectileSource;

public class PvpControlListener implements Listener {
    private final LessonService lessonService;

    public PvpControlListener(LessonService lessonService) {
        this.lessonService = lessonService;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }

        Player victim = (Player) event.getEntity();
        Player attacker = this.resolveAttacker(event.getDamager());
        if (attacker == null) {
            return;
        }

        // Check if attacker is a student in an active lesson
        Optional<UUID> attackerTeacherOpt = this.lessonService.findTeacherForStudent(attacker.getUniqueId());
        if (attackerTeacherOpt.isEmpty()) {
            return; // Attacker not in a lesson, allow normal damage
        }

        UUID attackerTeacherId = attackerTeacherOpt.get();
        Optional<LessonSession> sessionOpt = this.lessonService.getSession(attackerTeacherId);
        if (sessionOpt.isEmpty()) {
            return;
        }

        // If PVP is enabled, allow all damage
        if (sessionOpt.get().isPvpEnabled()) {
            return;
        }

        // PVP is disabled - check if victim is the teacher
        if (victim.getUniqueId().equals(attackerTeacherId)) {
            // Student attacking their teacher - cancel damage
            event.setCancelled(true);
            return;
        }

        // Check if victim is also a student in the same lesson
        Optional<UUID> victimTeacherOpt = this.lessonService.findTeacherForStudent(victim.getUniqueId());
        if (victimTeacherOpt.isEmpty()) {
            return; // Victim not in a lesson (and not teacher), allow normal damage
        }

        // Check if they're in the same lesson
        UUID victimTeacherId = victimTeacherOpt.get();
        if (!attackerTeacherId.equals(victimTeacherId)) {
            return; // Different lessons, allow normal damage
        }

        // Both students are in the same lesson and PVP is disabled - cancel damage
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPotionSplash(PotionSplashEvent event) {
        ProjectileSource shooter = event.getPotion().getShooter();
        if (!(shooter instanceof Player)) {
            return;
        }

        Player attacker = (Player) shooter;
        Optional<UUID> attackerTeacherOpt = this.lessonService.findTeacherForStudent(attacker.getUniqueId());
        if (attackerTeacherOpt.isEmpty()) {
            return; // Attacker not in a lesson
        }

        UUID attackerTeacherId = attackerTeacherOpt.get();
        Optional<LessonSession> sessionOpt = this.lessonService.getSession(attackerTeacherId);
        if (sessionOpt.isEmpty()) {
            return;
        }

        // If PVP is enabled, allow all effects
        if (sessionOpt.get().isPvpEnabled()) {
            return;
        }

        // PVP disabled - remove students in the same lesson AND the teacher from affected entities
        event.getAffectedEntities().removeIf(entity -> {
            if (!(entity instanceof Player victim)) return false;
            // Protect the teacher
            if (victim.getUniqueId().equals(attackerTeacherId)) return true;
            // Protect students in the same lesson
            Optional<UUID> victimTeacherOpt = this.lessonService.findTeacherForStudent(victim.getUniqueId());
            return victimTeacherOpt.isPresent() && victimTeacherOpt.get().equals(attackerTeacherId);
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAreaEffectCloudApply(AreaEffectCloudApplyEvent event) {
        AreaEffectCloud cloud = event.getEntity();
        ProjectileSource source = cloud.getSource();
        if (!(source instanceof Player)) {
            return;
        }

        Player attacker = (Player) source;
        Optional<UUID> attackerTeacherOpt = this.lessonService.findTeacherForStudent(attacker.getUniqueId());
        if (attackerTeacherOpt.isEmpty()) {
            return; // Attacker not in a lesson
        }

        UUID attackerTeacherId = attackerTeacherOpt.get();
        Optional<LessonSession> sessionOpt = this.lessonService.getSession(attackerTeacherId);
        if (sessionOpt.isEmpty()) {
            return;
        }

        // If PVP is enabled, allow all effects
        if (sessionOpt.get().isPvpEnabled()) {
            return;
        }

        // PVP disabled - remove students in the same lesson AND the teacher from affected entities
        event.getAffectedEntities().removeIf(entity -> {
            if (!(entity instanceof Player victim)) return false;
            // Protect the teacher
            if (victim.getUniqueId().equals(attackerTeacherId)) return true;
            // Protect students in the same lesson
            Optional<UUID> victimTeacherOpt = this.lessonService.findTeacherForStudent(victim.getUniqueId());
            return victimTeacherOpt.isPresent() && victimTeacherOpt.get().equals(attackerTeacherId);
        });
    }

    private Player resolveAttacker(Entity damager) {
        if (damager instanceof Player) {
            return (Player) damager;
        }
        if (damager instanceof Projectile) {
            ProjectileSource shooter = ((Projectile) damager).getShooter();
            if (shooter instanceof Player) {
                return (Player) shooter;
            }
        }
        return null;
    }

    private boolean isStudentInActiveLesson(UUID studentId) {
        Optional<UUID> teacherIdOpt = this.lessonService.findTeacherForStudent(studentId);
        return teacherIdOpt.isPresent() && this.lessonService.getSession(teacherIdOpt.get()).isPresent();
    }
}

