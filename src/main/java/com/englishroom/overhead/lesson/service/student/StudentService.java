package com.englishroom.overhead.lesson.service.student;

import com.englishroom.overhead.lesson.service.CustomGameMode;
import com.englishroom.overhead.lesson.service.LessonMetrics;
import com.englishroom.overhead.lesson.service.TeacherData;
import com.englishroom.overhead.lesson.session.AttendanceStatus;
import com.englishroom.overhead.lesson.session.LessonSession;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public final class StudentService {
    private final Plugin plugin;
    private final LessonMetrics metrics;
    private final Map<UUID, UUID> studentToTeacher = new ConcurrentHashMap<>();
    private final Map<UUID, GameMode> originalStudentGamemodes = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> grantedFlightStates = new ConcurrentHashMap<>();
    private final Map<UUID, Map<Location, Material>> originalBarrierBlocks = new ConcurrentHashMap<>();
    private final Map<UUID, Map<Location, Material>> circleEnvironmentBlocks = new ConcurrentHashMap<>();
    private final Map<UUID, CustomGameMode> studentCustomGamemodes = new ConcurrentHashMap<>();

    public StudentService(Plugin plugin, LessonMetrics metrics) {
        this.plugin = plugin;
        this.metrics = metrics;
    }

    public Map<UUID, Boolean> getGrantedFlightStates() {
        return this.grantedFlightStates;
    }

    public Map<UUID, Map<Location, Material>> getOriginalBarrierBlocks() {
        return this.originalBarrierBlocks;
    }

    public Map<UUID, Map<Location, Material>> getCircleEnvironmentBlocks() {
        return this.circleEnvironmentBlocks;
    }

    public Map<UUID, GameMode> getOriginalStudentGamemodes() {
        return this.originalStudentGamemodes;
    }

    public CustomGameMode getPlayerCustomGamemode(UUID playerId) {
        return this.studentCustomGamemodes.getOrDefault(playerId, CustomGameMode.ADVENTURE);
    }

    public void setPlayerCustomGamemode(UUID playerId, CustomGameMode gamemode) {
        this.studentCustomGamemodes.put(playerId, gamemode);
        Player player = Bukkit.getPlayer(playerId);
        if (player != null) {
            player.setGameMode(gamemode.toBukkitGameMode());
            // Show title message for gamemode change
            String titleText = getGamemodeTitle(gamemode);
            player.sendTitle(ChatColor.GOLD + titleText, ChatColor.GRAY + "מצב משחק השתנה", 10, 40, 10);
        }
    }
    
    private String getGamemodeTitle(CustomGameMode gamemode) {
        return switch (gamemode) {
            case SURVIVAL -> "הישרדות";
            case CREATIVE -> "יצירתי";
            case ADVENTURE -> "הרפתקה";
        };
    }

    public void addPlayer(UUID teacherId, UUID playerId, String note, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacherId);
        LessonSession session = data != null ? data.getSession() : null;
        if (session == null) {
            return;
        }
        if (session.getStudents().contains(playerId)) {
            return;
        }
        if (playerId.equals(teacherId)) {
            return;
        }
        session.addStudent(playerId);
        this.studentToTeacher.put(playerId, teacherId);
        Player student = Bukkit.getPlayer(playerId);
        if (student != null && student.isOnline()) {
            this.originalStudentGamemodes.put(playerId, student.getGameMode());
            this.setPlayerCustomGamemode(playerId, CustomGameMode.ADVENTURE);
            student.sendMessage(ChatColor.GREEN + "הצטרפת לשיעור!");
        }
    }

    public void removePlayer(UUID teacherId, UUID playerId, String note, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacherId);
        LessonSession session = data != null ? data.getSession() : null;
        if (session == null) {
            return;
        }
        if (!session.getStudents().contains(playerId)) {
            return;
        }
        if (playerId.equals(teacherId)) {
            return;
        }
        session.removeStudent(playerId);
        session.getStudentCycle().reset();
        session.setCycleCompleted(false);
        if (data != null && playerId.equals(data.getHighlightedStudent())) {
            this.clearHighlight(teacherId, teacherData);
        }
        this.studentToTeacher.remove(playerId);
    }

    public void setAttendance(UUID teacherId, UUID studentId, AttendanceStatus status, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacherId);
        LessonSession session = data != null ? data.getSession() : null;
        if (session == null) {
            return;
        }
        session.setAttendance(studentId, status);
    }

    public void logNote(UUID teacherId, UUID studentId, String note, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacherId);
        LessonSession session = data != null ? data.getSession() : null;
        if (session == null) {
            return;
        }
        // In-game only; external logging removed
    }

    public void logWeeklyTask(UUID teacherId, UUID studentId, String title, String task, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacherId);
        LessonSession session = data != null ? data.getSession() : null;
        if (session == null) {
            return;
        }
        // External webhook for weekly task removed
    }

    public void logReward(UUID teacherId, UUID studentId, String reward, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacherId);
        LessonSession session = data != null ? data.getSession() : null;
        if (session == null) {
            return;
        }
        // External webhook for rewards removed
    }

    public void teleportToTeacher(Player teacher, UUID studentId, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacher.getUniqueId());
        LessonSession session = data != null ? data.getSession() : null;
        if (session == null) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            return;
        }
        Player student = Bukkit.getPlayer(studentId);
        if (student == null) {
            teacher.sendMessage(ChatColor.RED + "התלמיד לא מחובר.");
            return;
        }
        student.teleport(teacher.getLocation());
        teacher.sendMessage(ChatColor.GREEN + "העברתם את " + student.getName() + " אליכם.");
        student.sendMessage(ChatColor.GOLD + "הועברת למדריך.");
    }

    public void toggleGamemode(UUID studentId, Map<UUID, TeacherData> teacherData) {
        Player student = Bukkit.getPlayer(studentId);
        if (student == null) {
            return;
        }
        CustomGameMode current = this.getPlayerCustomGamemode(studentId);
        // Toggle between ADVENTURE and SURVIVAL
        CustomGameMode next = switch (current) {
            case SURVIVAL -> CustomGameMode.ADVENTURE;
            case ADVENTURE -> CustomGameMode.SURVIVAL;
            case CREATIVE -> CustomGameMode.ADVENTURE;
        };
        this.setPlayerCustomGamemode(studentId, next);
        // Title is shown by setPlayerCustomGamemode, just send chat message
        student.sendMessage(ChatColor.YELLOW + "מצב משחק: " + next.getDisplayName());
    }

    public void logPlayerControl(UUID teacherId, UUID studentId, String function, String value, String note, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacherId);
        LessonSession session = data != null ? data.getSession() : null;
        if (session == null) {
            return;
        }
        // External webhook logging for player control removed
    }

    public void requestStudentNote(UUID teacherId, UUID studentId, Map<UUID, TeacherData> teacherData) {
        Player teacher = Bukkit.getPlayer(teacherId);
        Player student = Bukkit.getPlayer(studentId);
        if (this.isValidPlayer(teacher) && student != null) {
            teacher.sendMessage(ChatColor.YELLOW + "הקלד הערה עבור " + student.getName() + ": ");
            TeacherData data = teacherData.computeIfAbsent(teacherId, k -> new TeacherData());
            data.setPendingStudentNote(studentId);
        }
    }

    public Optional<UUID> findTeacherForStudent(UUID studentId) {
        return Optional.ofNullable(this.studentToTeacher.get(studentId));
    }

    public void clearTeacherForStudent(UUID studentId) {
        this.studentToTeacher.remove(studentId);
    }

    public void clearCustomGamemode(UUID playerId) {
        this.studentCustomGamemodes.remove(playerId);
    }

    private void clearHighlight(UUID teacherId, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacherId);
        if (data != null) {
            UUID highlighted = data.getHighlightedStudent();
            data.setHighlightedStudent(null);
            if (highlighted != null) {
                Player p = Bukkit.getPlayer(highlighted);
                if (p != null && p.isOnline()) {
                    p.setGlowing(false);
                }
            }
        }
    }

    private boolean isValidPlayer(Player player) {
        return player != null && player.isOnline();
    }

    public void clearAllStudents() {
        this.studentToTeacher.clear();
        this.originalStudentGamemodes.clear();
        this.grantedFlightStates.clear();
        this.originalBarrierBlocks.clear();
        this.studentCustomGamemodes.clear();
    }
}

