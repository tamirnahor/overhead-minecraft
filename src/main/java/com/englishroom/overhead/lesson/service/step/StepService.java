package com.englishroom.overhead.lesson.service.step;

import com.englishroom.overhead.lesson.model.LessonStep;
import com.englishroom.overhead.lesson.service.LessonMetrics;
import com.englishroom.overhead.lesson.service.TeacherData;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.session.StepStatus;
import com.englishroom.overhead.lesson.util.TextUtils;
import com.englishroom.overhead.lesson.util.TimeParser;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;

public final class StepService {
    private final LessonMetrics metrics;

    public StepService(LessonMetrics metrics) {
        this.metrics = metrics;
    }

    public boolean nextStep(UUID teacherId, String note, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacherId);
        LessonSession session = data != null ? data.getSession() : null;
        if (session == null) {
            return false;
        }

        boolean advanced = session.advanceStep();
        if (advanced) {
            LessonStep nextStep = session.getCurrentStep();
            Player teacher = Bukkit.getPlayer(teacherId);
            if (teacher != null && teacher.isOnline()) {
                teacher.sendMessage(ChatColor.GREEN + "עובר לשלב: " + nextStep.getStepName());
                teacher.playSound(teacher.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.0f);
            }
            return true;
        }

        Player teacher = Bukkit.getPlayer(teacherId);
        if (teacher != null && teacher.isOnline()) {
            teacher.sendMessage(ChatColor.YELLOW + "אין עוד שלבים בשיעור");
        }
        return false;
    }

    public boolean nextStepWithStatus(UUID teacherId, StepStatus status, String note, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacherId);
        LessonSession session = data != null ? data.getSession() : null;
        if (session == null) {
            return false;
        }

        if (session.getCurrentStep() != null) {
            session.setStepStatus(session.getCurrentStep().getStepId(), status);
        }

        return this.nextStep(teacherId, note, teacherData);
    }

    public boolean previousStep(UUID teacherId, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacherId);
        LessonSession session = data != null ? data.getSession() : null;
        if (session == null) {
            return false;
        }

        boolean ok = session.previousStep();
        if (ok) {
            LessonStep prevStep = session.getCurrentStep();
            Player teacher = Bukkit.getPlayer(teacherId);
            if (teacher != null && teacher.isOnline()) {
                teacher.sendMessage(ChatColor.GREEN + "חזר לשלב: " + prevStep.getStepName());
                teacher.playSound(teacher.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 0.8f);
            }
            return true;
        }

        Player teacher = Bukkit.getPlayer(teacherId);
        if (teacher != null && teacher.isOnline()) {
            teacher.sendMessage(ChatColor.YELLOW + "זהו השלב הראשון");
        }
        return false;
    }

    public void resetCurrentStepTimer(UUID teacherId, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacherId);
        LessonSession session = data != null ? data.getSession() : null;
        if (session == null || session.getCurrentStep() == null) {
            return;
        }

        session.resetCurrentStepTimer();
        Player teacher = Bukkit.getPlayer(teacherId);
        if (teacher != null && teacher.isOnline()) {
            teacher.sendMessage(ChatColor.GREEN + "טיימר השלב אופס");
        }
    }

    public void setStepStatus(UUID teacherId, int stepId, StepStatus status, String note, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacherId);
        LessonSession session = data != null ? data.getSession() : null;
        if (session == null) {
            return;
        }

        session.setStepStatus(stepId, status);
    }

    public Duration getCurrentStepDuration(UUID teacherId, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacherId);
        LessonSession session = data != null ? data.getSession() : null;

        if (session == null || session.getCurrentStep() == null) {
            return Duration.ZERO;
        }

        return TimeParser.parse(session.getCurrentStep().getStepTimer());
    }

    public void openCurrentStepBook(Player teacher, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacher.getUniqueId());
        LessonSession session = data != null ? data.getSession() : null;
        if (session == null || session.getCurrentStep() == null) {
            teacher.sendMessage(ChatColor.RED + "אין שלב פעיל.");
            return;
        }

        LessonStep currentStep = session.getCurrentStep();

        ItemStack bookItem = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta book = (BookMeta) bookItem.getItemMeta();

        book.setTitle(ChatColor.GOLD + "שלב: " + currentStep.getStepName());
        book.setAuthor(ChatColor.BLACK + "מערכת שיעורים");

        StringBuilder content = new StringBuilder();
        content.append(ChatColor.GOLD).append("שלב ").append(currentStep.getStepId()).append(": ")
               .append(currentStep.getStepName()).append("\n\n");
        content.append(ChatColor.AQUA).append("סוג: ").append(ChatColor.BLACK)
               .append(currentStep.getStepType()).append("\n");
        content.append(ChatColor.AQUA).append("זמן: ").append(ChatColor.BLACK)
               .append(this.formatDuration(TimeParser.parse(currentStep.getStepTimer()))).append("\n\n");

        ArrayList<String> pages = new ArrayList<>();
        pages.add(content.toString());

        if (currentStep.getDisplayText() != null && !currentStep.getDisplayText().isEmpty()) {
            List<String> contentPages = TextUtils.splitTextIntoPages(ChatColor.BLACK + currentStep.getDisplayText(), 256);
            pages.addAll(contentPages);
        }

        book.setPages(pages);
        bookItem.setItemMeta(book);
        teacher.openBook(bookItem);
    }

    public void runStepAction(Player teacher, LessonStep step, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacher.getUniqueId());
        LessonSession session = data != null ? data.getSession() : null;
        if (session == null) {
            return;
        }

        if ("automatic".equalsIgnoreCase(step.getStepType())) {
            this.setStepStatus(teacher.getUniqueId(), step.getStepId(), StepStatus.COMPLETED, "הושלם אוטומטית", teacherData);
        }
    }

    public void requestStepStatusChange(UUID teacherId, int stepId, StepStatus status, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.computeIfAbsent(teacherId, k -> new TeacherData());
        data.setPendingStepStatusChange(stepId);
        data.setPendingStepStatus(status);
    }

    public Optional<Integer> getPendingStepStatusChange(UUID teacherId, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacherId);
        return data != null ? Optional.ofNullable(data.getPendingStepStatusChange()) : Optional.empty();
    }

    public void applyPendingStepStatusChange(UUID teacherId, String note, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacherId);
        if (data == null) {
            return;
        }

        Integer stepId = data.getPendingStepStatusChange();
        StepStatus status = data.getPendingStepStatus();
        if (stepId != null && status != null) {
            this.setStepStatus(teacherId, stepId, status, note, teacherData);
            data.setPendingStepStatusChange(null);
            data.setPendingStepStatus(null);
        }
    }

    private String formatDuration(Duration duration) {
        long minutes = duration.toMinutes();
        long seconds = duration.minusMinutes(minutes).getSeconds();
        return String.format("%d:%02d", minutes, seconds);
    }
}

