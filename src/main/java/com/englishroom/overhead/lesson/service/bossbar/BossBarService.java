package com.englishroom.overhead.lesson.service.bossbar;

import com.englishroom.overhead.lesson.model.LessonStep;
import com.englishroom.overhead.lesson.service.TeacherData;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.util.TimeParser;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;

public final class BossBarService {
    
    public void setupBossBar(Player teacher, LessonSession session, Map<UUID, TeacherData> teacherData) {
        BossBar bar = Bukkit.createBossBar("Lesson Timer", BarColor.BLUE, BarStyle.SOLID);
        bar.addPlayer(teacher);

        TeacherData data = teacherData.get(session.getTeacherId());
        if (data != null) {
            data.setBossBar(bar);
        }

        this.updateBossBar(session.getTeacherId(), session, teacherData);
    }

    public void updateBossBar(UUID teacherId, LessonSession session, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacherId);
        BossBar bar = data != null ? data.getBossBar() : null;
        if (bar == null) {
            return;
        }

        LessonStep step = session.getCurrentStep();
        if (step == null) {
            bar.setVisible(false);
            return;
        }

        Duration target = TimeParser.parse(step.getStepTimer());
        Duration elapsed = Duration.between(session.getCurrentStepStartedAt(), Instant.now());
        long remaining = target.minus(elapsed).getSeconds();
        double progress = target.getSeconds() > 0L 
            ? Math.max(0.0, Math.min(1.0, (double) remaining / (double) target.getSeconds())) 
            : 0.0;

        bar.setProgress(progress);
        bar.setVisible(true);
        bar.setColor(target.getSeconds() == 0L ? BarColor.BLUE : (remaining >= 0L ? BarColor.GREEN : BarColor.RED));

        String timerPart = target.getSeconds() > 0L 
            ? " | " + (remaining >= 0L ? remaining : "-" + Math.abs(remaining)) + "s" 
            : "";
        String title = step.getStepName() + timerPart + " | " 
            + session.getStudentCycle().getVisited().size() + "/" 
            + session.getStudentCycle().getRoster().size();

        bar.setTitle(title);
    }

    public void removeBossBar(UUID teacherId, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacherId);
        if (data != null) {
            BossBar bar = data.getBossBar();
            data.setBossBar(null);
            if (bar != null) {
                bar.removeAll();
            }
        }
    }
}

