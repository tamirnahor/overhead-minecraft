package com.englishroom.overhead.lesson.service.note;

import com.englishroom.overhead.lesson.service.TeacherData;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;

public final class NoteService {
    
    public void requestNote(UUID teacherId, String action, Map<UUID, TeacherData> teacherData) {
        Player teacher = Bukkit.getPlayer(teacherId);
        if (teacher != null && teacher.isOnline()) {
            teacher.sendMessage(ChatColor.YELLOW + "הקלד הערה עבור " + action + ": ");
            TeacherData data = teacherData.computeIfAbsent(teacherId, k -> new TeacherData());
            data.setPendingNoteAction(action);
        }
    }

    public Optional<String> getPendingNoteAction(UUID teacherId, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacherId);
        return data != null ? Optional.ofNullable(data.getPendingNoteAction()) : Optional.empty();
    }

    public Optional<UUID> getPendingStudentNote(UUID teacherId, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacherId);
        return data != null ? Optional.ofNullable(data.getPendingStudentNote()) : Optional.empty();
    }

    public void clearPendingNote(UUID teacherId, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacherId);
        if (data != null) {
            data.clearPendingData();
        }
    }
}

