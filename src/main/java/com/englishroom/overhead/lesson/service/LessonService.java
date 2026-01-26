package com.englishroom.overhead.lesson.service;

import com.englishroom.overhead.lesson.model.InitialLessonCommands;
import com.englishroom.overhead.lesson.model.Lesson;
import com.englishroom.overhead.lesson.model.LessonGuiCommand;
import com.englishroom.overhead.lesson.model.LessonGuiConfig;
import com.englishroom.overhead.lesson.model.LessonGuiLesson;
import com.englishroom.overhead.lesson.model.LessonStep;
import com.englishroom.overhead.lesson.repository.InitialCommandsRepository;
import com.englishroom.overhead.lesson.service.book.BookService;
import com.englishroom.overhead.lesson.service.bossbar.BossBarService;
import com.englishroom.overhead.lesson.service.emergency.EmergencyService;
import com.englishroom.overhead.lesson.service.firework.FireworkService;
import com.englishroom.overhead.lesson.service.hotbar.HotbarService;
import com.englishroom.overhead.lesson.service.macro.MacroService;
import com.englishroom.overhead.lesson.service.note.NoteService;
import com.englishroom.overhead.lesson.service.options.OptionsArenaService;
import com.englishroom.overhead.lesson.service.options.OptionsArenaState;
import com.englishroom.overhead.lesson.service.question.QuestionArenaService;
import com.englishroom.overhead.lesson.service.question.QuestionArenaState;
import com.englishroom.overhead.lesson.service.step.StepService;
import com.englishroom.overhead.lesson.service.student.StudentService;
import com.englishroom.overhead.lesson.session.AttendanceStatus;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.session.Mode;
import com.englishroom.overhead.lesson.session.StepStatus;
import com.englishroom.overhead.lesson.session.StudentCycle;
import com.englishroom.overhead.lesson.util.TimeParser;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

public final class LessonService {
    private final Plugin plugin;
    private final LessonMetrics metrics;
    private final NamespacedKey safeFireworkKey;
    private final StudentService studentService;
    private final StepService stepService;
    private final FireworkService fireworkService;
    private final NoteService noteService;
    private final MacroService macroService;
    private final BossBarService bossBarService;
    private final EmergencyService emergencyService;
    private final BookService bookService;
    private final HotbarService hotbarService;
    private final InitialCommandsRepository initialCommandsRepository;
    private final QuestionArenaService questionArenaService;
    private final OptionsArenaService optionsArenaService;
    private final Map<UUID, TeacherData> teacherData = new ConcurrentHashMap<>();
    private final Map<UUID, LessonCommandSequence> lessonCommandSequences = new ConcurrentHashMap<>();
    private final Map<UUID, LessonCommandAbortSnapshot> lessonCommandAbortSnapshots = new ConcurrentHashMap<>();
    private final Map<UUID, List<BukkitTask>> lessonCommandScheduledTasks = new ConcurrentHashMap<>();
    private final Map<UUID, String> activeSoundboardSounds = new ConcurrentHashMap<>();
    private final ReadWriteLock lessonLock = new ReentrantReadWriteLock();

    public LessonService(Plugin plugin, InitialCommandsRepository initialCommandsRepository) {
        this.plugin = plugin;
        this.metrics = new LessonMetrics();
        this.safeFireworkKey = new NamespacedKey(plugin, "safe_firework");
        this.studentService = new StudentService(plugin, this.metrics);
        this.stepService = new StepService(this.metrics);
        this.fireworkService = new FireworkService(plugin, this.safeFireworkKey);
        this.noteService = new NoteService();
        this.macroService = new MacroService(plugin, this.studentService, this.fireworkService, this);
        this.bossBarService = new BossBarService();
        this.emergencyService = new EmergencyService(this.studentService);
        this.bookService = new BookService();
        this.hotbarService = new HotbarService(plugin);
        this.initialCommandsRepository = initialCommandsRepository;
        this.questionArenaService = new QuestionArenaService(plugin, this);
        this.optionsArenaService = new OptionsArenaService(plugin, this);
    }

    public Plugin getPlugin() {
        return this.plugin;
    }

    public QuestionArenaService getQuestionArenaService() {
        return this.questionArenaService;
    }

    // ==================== Question Arena Methods ====================

    public QuestionArenaState getQuestionArenaState(UUID teacherId) {
        if (teacherId == null) return null;
        TeacherData data = this.teacherData.get(teacherId);
        return data != null ? data.getQuestionArenaState() : null;
    }

    public void setQuestionArenaState(UUID teacherId, QuestionArenaState state) {
        if (teacherId == null) return;
        this.teacherData.computeIfAbsent(teacherId, k -> new TeacherData()).setQuestionArenaState(state);
    }

    public void clearQuestionArenaState(UUID teacherId) {
        if (teacherId == null) return;
        TeacherData data = this.teacherData.get(teacherId);
        if (data != null) {
            data.setQuestionArenaState(null);
        }
    }

    public boolean hasActiveQuestionArena(UUID teacherId) {
        if (teacherId == null) return false;
        TeacherData data = this.teacherData.get(teacherId);
        return data != null && data.hasActiveQuestionArena();
    }

    // ==================== Options Arena Methods ====================

    public OptionsArenaService getOptionsArenaService() {
        return this.optionsArenaService;
    }

    public OptionsArenaState getOptionsArenaState(UUID teacherId) {
        if (teacherId == null) return null;
        TeacherData data = this.teacherData.get(teacherId);
        return data != null ? data.getOptionsArenaState() : null;
    }

    public void setOptionsArenaState(UUID teacherId, OptionsArenaState state) {
        if (teacherId == null) return;
        this.teacherData.computeIfAbsent(teacherId, k -> new TeacherData()).setOptionsArenaState(state);
    }

    public void clearOptionsArenaState(UUID teacherId) {
        if (teacherId == null) return;
        TeacherData data = this.teacherData.get(teacherId);
        if (data != null) {
            data.setOptionsArenaState(null);
        }
    }

    public boolean hasActiveOptionsArena(UUID teacherId) {
        if (teacherId == null) return false;
        TeacherData data = this.teacherData.get(teacherId);
        return data != null && data.hasActiveOptionsArena();
    }
    
    /**
     * Check if a player (student or teacher) is currently in an active arena (question or options).
     * This is used to prevent giving items (like Book of Courage) during arena sessions.
     */
    public boolean isPlayerInActiveArena(UUID playerId) {
        if (playerId == null) return false;
        
        // Check if player is a teacher with an active arena
        TeacherData data = this.teacherData.get(playerId);
        if (data != null && (data.hasActiveQuestionArena() || data.hasActiveOptionsArena())) {
            return true;
        }
        
        // Check if player is a student in a lesson with an active arena
        Optional<UUID> teacherIdOpt = this.studentService.findTeacherForStudent(playerId);
        if (teacherIdOpt.isPresent()) {
            TeacherData teacherData = this.teacherData.get(teacherIdOpt.get());
            if (teacherData != null && (teacherData.hasActiveQuestionArena() || teacherData.hasActiveOptionsArena())) {
                return true;
            }
        }
        
        return false;
    }

    public String getActiveSoundboardSound(UUID teacherId) {
        return teacherId == null ? null : this.activeSoundboardSounds.get(teacherId);
    }

    public void setActiveSoundboardSound(UUID teacherId, String soundKey) {
        if (teacherId == null) return;
        if (soundKey == null || soundKey.trim().isEmpty()) {
            this.activeSoundboardSounds.remove(teacherId);
            return;
        }
        this.activeSoundboardSounds.put(teacherId, soundKey);
    }

    public void registerLessonCommandScheduledTask(UUID teacherId, BukkitTask task) {
        if (teacherId == null || task == null) return;
        this.lessonLock.writeLock().lock();
        try {
            this.lessonCommandScheduledTasks.computeIfAbsent(teacherId, k -> new ArrayList<>()).add(task);
        } finally {
            this.lessonLock.writeLock().unlock();
        }
    }

    public boolean hasAnyActiveFullLobbyLesson() {
        for (TeacherData data : this.teacherData.values()) {
            if (data != null && data.getSession() != null && data.isFullLobbyLesson()) {
                return true;
            }
        }
        return false;
    }

    public Optional<UUID> findActiveFullLobbyTeacherId() {
        this.lessonLock.readLock().lock();
        try {
            for (Map.Entry<UUID, TeacherData> entry : this.teacherData.entrySet()) {
                UUID teacherId = entry.getKey();
                TeacherData data = entry.getValue();
                if (teacherId != null && data != null && data.getSession() != null && data.isFullLobbyLesson()) {
                    return Optional.of(teacherId);
                }
            }
            return Optional.empty();
        } finally {
            this.lessonLock.readLock().unlock();
        }
    }

    public void setFullLobbyLesson(UUID teacherId, boolean enabled) {
        if (teacherId == null) return;
        this.teacherData.computeIfAbsent(teacherId, k -> new TeacherData()).setFullLobbyLesson(enabled);
    }

    public void setLessonGroupId(UUID teacherId, String groupId) {
        if (teacherId == null) return;
        this.teacherData.computeIfAbsent(teacherId, k -> new TeacherData()).setLessonGroupId(groupId);
    }

    public String getLessonGroupId(UUID teacherId) {
        if (teacherId == null) return null;
        TeacherData data = this.teacherData.get(teacherId);
        return data != null ? data.getLessonGroupId() : null;
    }

    /**
     * Find the teacher for a lesson that has a specific group ID.
     * Used for auto-joining players from a group when they connect.
     */
    public Optional<UUID> findTeacherForGroup(String groupId) {
        if (groupId == null || groupId.isEmpty()) return Optional.empty();
        
        for (Map.Entry<UUID, TeacherData> entry : this.teacherData.entrySet()) {
            TeacherData data = entry.getValue();
            if (data != null && data.getSession() != null && groupId.equals(data.getLessonGroupId())) {
                return Optional.of(entry.getKey());
            }
        }
        return Optional.empty();
    }

    public LessonMetrics getMetrics() {
        return this.metrics;
    }

    public StudentService getStudentService() {
        return this.studentService;
    }

    public Optional<LessonSession> getSession(UUID teacherId) {
        this.lessonLock.readLock().lock();
        try {
            TeacherData data = this.teacherData.get(teacherId);
            return data != null ? Optional.ofNullable(data.getSession()) : Optional.empty();
        } finally {
            this.lessonLock.readLock().unlock();
        }
    }

    public void requestNote(UUID teacherId, String action) {
        this.noteService.requestNote(teacherId, action, this.teacherData);
    }

    public Optional<String> getPendingNoteAction(UUID teacherId) {
        return this.noteService.getPendingNoteAction(teacherId, this.teacherData);
    }

    public Optional<UUID> getPendingStudentNote(UUID teacherId) {
        return this.noteService.getPendingStudentNote(teacherId, this.teacherData);
    }

    public void clearPendingNote(UUID teacherId) {
        this.noteService.clearPendingNote(teacherId, this.teacherData);
    }

    public void requestStepStatusChange(UUID teacherId, int stepId, StepStatus status) {
        this.stepService.requestStepStatusChange(teacherId, stepId, status, this.teacherData);
    }

    public Optional<Integer> getPendingStepStatusChange(UUID teacherId) {
        return this.stepService.getPendingStepStatusChange(teacherId, this.teacherData);
    }

    public void applyPendingStepStatusChange(UUID teacherId, String note) {
        this.stepService.applyPendingStepStatusChange(teacherId, note, this.teacherData);
    }

    public boolean isPendingCompleteLesson(UUID teacherId) {
        TeacherData data = this.teacherData.get(teacherId);
        return data != null && Boolean.TRUE.equals(data.getPendingCompleteLesson());
    }

    public Map<UUID, Boolean> getGrantedFlightStates() {
        return this.studentService.getGrantedFlightStates();
    }

    public Map<UUID, Map<Location, Material>> getOriginalBarrierBlocks() {
        return this.studentService.getOriginalBarrierBlocks();
    }

    public Map<UUID, Map<Location, Material>> getCircleEnvironmentBlocks() {
        return this.studentService.getCircleEnvironmentBlocks();
    }

    public Map<UUID, GameMode> getOriginalStudentGamemodes() {
        return this.studentService.getOriginalStudentGamemodes();
    }

    public CustomGameMode getPlayerCustomGamemode(UUID playerId) {
        return this.studentService.getPlayerCustomGamemode(playerId);
    }

    public void setPlayerCustomGamemode(UUID playerId, CustomGameMode gamemode) {
        this.studentService.setPlayerCustomGamemode(playerId, gamemode);
    }

    private void runInitialCommands(Player teacher, Lesson lesson) {
        if (this.initialCommandsRepository == null || this.initialCommandsRepository.getConfig() == null) {
            return;
        }

        int lessonId = lesson.getId();
        InitialLessonCommands lessonCommands = this.initialCommandsRepository.getConfig().getLessons().stream()
                .filter(entry -> String.valueOf(lessonId).equals(entry.getId()))
                .findFirst()
                .orElse(null);

        if (lessonCommands == null) return;

        long delayTicks = 0L;
        for (String rawCommand : lessonCommands.getInitialCommands()) {
            if (rawCommand == null) continue;
            String command = rawCommand.trim();
            if (command.isEmpty()) continue;

            String lower = command.toLowerCase();
            if (lower.startsWith("wait")) {
                String durationPart = command.substring(4).trim();
                if (!durationPart.isEmpty()) {
                    try {
                        int seconds = Integer.parseInt(durationPart);
                        if (seconds > 0) {
                            delayTicks += seconds * 20L;
                        }
                    } catch (NumberFormatException ex) {
                        this.plugin.getLogger().warning("Failed to parse wait duration from initial command '" + command + "' for lesson " + lessonId);
                    }
                }
                continue;
            }

            final String toExecute = command;
            final long finalDelay = delayTicks;
            new BukkitRunnable() {
                @Override
                public void run() {
                    executeInitialCommand(teacher, toExecute);
                }
            }.runTaskLater(this.plugin, finalDelay);
        }
    }

    private void executeInitialCommand(Player teacher, String command) {
        if (teacher == null || !teacher.isOnline()) return;
        String cmd = command.trim();
        if (cmd.isEmpty()) return;
        if (cmd.startsWith("/")) {
            cmd = cmd.substring(1);
        }
        if (cmd.isEmpty()) return;
        try {
            teacher.performCommand(cmd);
        } catch (Exception ex) {
            this.plugin.getLogger().warning("Failed to execute initial command '" + cmd + "' for teacher " + teacher.getName() + ": " + ex.getMessage());
        }
    }

    private void resetLessonState(UUID teacherId, LessonSession session) {
        if (session.isCircleActive()) {
            session.setCircleActive(false);

            Map<Location, Material> environmentBlocks = this.studentService.getCircleEnvironmentBlocks().remove(teacherId);
            if (environmentBlocks != null) {
                for (Map.Entry<Location, Material> entry : environmentBlocks.entrySet()) {
                    entry.getKey().getBlock().setType(entry.getValue());
                }
            }

            for (UUID sid : session.getStudents()) {
                Player student = Bukkit.getPlayer(sid);
                if (student != null && student.isOnline()) {
                    student.setGlowing(false);
                }

                Map<Location, Material> originalBlocks = this.studentService.getOriginalBarrierBlocks().remove(sid);
                if (originalBlocks != null) {
                    for (Map.Entry<Location, Material> entry : originalBlocks.entrySet()) {
                        entry.getKey().getBlock().setType(entry.getValue());
                    }
                }
            }

            if (session.getCircleTaskId() != -1) {
                this.plugin.getServer().getScheduler().cancelTask(session.getCircleTaskId());
                session.setCircleTaskId(-1);
            }
        }

        this.emergencyService.resetEmergencyLock(teacherId);
        session.setPvpEnabled(true);
        session.setRespawnLocation(null);
    }

    public LessonSession startLesson(Player teacher, Lesson lesson, List<Player> students, Mode mode) {
        this.lessonLock.writeLock().lock();
        try {
            UUID teacherId = teacher.getUniqueId();
            TeacherData existingData = this.teacherData.get(teacherId);
            if (existingData != null && existingData.getSession() != null) {
                throw new IllegalStateException("המורה כבר נמצא בשיעור.");
            }

            ArrayList<Player> acceptedStudents = new ArrayList<>();
            for (Player p : students) {
                if (this.findTeacherForStudent(p.getUniqueId()).isPresent()) {
                    teacher.sendMessage(ChatColor.RED + "התלמיד " + p.getName() + " כבר נמצא בשיעור - מדלג עליו.");
                    continue;
                }
                if (!p.getUniqueId().equals(teacherId)) {
                    acceptedStudents.add(p);
                }
            }

            LessonSession session = LessonSession.builder()
                    .teacherId(teacherId)
                    .lesson(lesson)
                    .students(Collections.emptyList())
                    .mode(mode)
                    .build();

            TeacherData data = this.teacherData.computeIfAbsent(teacherId, k -> new TeacherData());
            data.setSession(session);
            this.bossBarService.setupBossBar(teacher, session, this.teacherData);

            for (Player student : acceptedStudents) {
                this.studentService.addPlayer(teacherId, student.getUniqueId(), "", this.teacherData);
            }

            for (Player student : acceptedStudents) {
                student.sendMessage(ChatColor.GREEN + String.format("השיעור '%s' התחיל! המורה: %s", lesson.getName(), teacher.getName()));
            }

            teacher.sendMessage(ChatColor.GREEN + "השיעור '" + lesson.getName() + "' התחיל עם " + session.getStudents().size() + " תלמידים.");
            this.metrics.incrementLessonsStarted();

            this.runInitialCommands(teacher, lesson);

            return session;
        } finally {
            this.lessonLock.writeLock().unlock();
        }
    }

    public void endLesson(UUID teacherId, boolean completed, String note) {
        this.lessonLock.writeLock().lock();
        try {
            TeacherData data = this.teacherData.get(teacherId);
            if (data == null || data.getSession() == null) return;

            LessonSession session = data.getSession();
            data.setFullLobbyLesson(false);

            // Cleanup any active question arena
            Player teacher = Bukkit.getPlayer(teacherId);
            if (data.hasActiveQuestionArena() && teacher != null) {
                this.questionArenaService.forceCleanup(session, teacher, data.getQuestionArenaState());
                data.setQuestionArenaState(null);
            }

            // Cleanup any active options arena
            if (data.hasActiveOptionsArena() && teacher != null) {
                this.optionsArenaService.forceCleanup(session, teacher, data.getOptionsArenaState());
                data.setOptionsArenaState(null);
            }

            this.lessonCommandSequences.remove(teacherId);
            this.lessonCommandAbortSnapshots.remove(teacherId);
            this.activeSoundboardSounds.remove(teacherId);

            List<BukkitTask> tasks = this.lessonCommandScheduledTasks.remove(teacherId);
            if (tasks != null) {
                for (BukkitTask t : tasks) {
                    if (t != null) {
                        try { t.cancel(); } catch (Exception ignored) {}
                    }
                }
            }

            this.resetLessonState(teacherId, session);
            this.cleanupCollisionTeam(teacherId);
            data.clearPendingData();
            data.setSession(null);
            this.clearHighlight(teacherId);
            this.bossBarService.removeBossBar(teacherId, this.teacherData);

            for (UUID sid : session.getStudents()) {
                this.studentService.clearTeacherForStudent(sid);
                this.studentService.clearCustomGamemode(sid);

                Player student = Bukkit.getPlayer(sid);
                if (student != null && student.isOnline()) {
                    GameMode originalGamemode = this.studentService.getOriginalStudentGamemodes().remove(sid);
                    if (originalGamemode != null) {
                        student.setGameMode(originalGamemode);
                    } else if (!student.hasPermission("lesson.teacher")) {
                        this.setPlayerCustomGamemode(sid, CustomGameMode.ADVENTURE);
                    }
                    Boolean grantedFlight = this.studentService.getGrantedFlightStates().remove(sid);
                    if (grantedFlight != null) {
                        student.setAllowFlight(false);
                    }
                }
            }

            if (teacher != null && teacher.isOnline()) {
                this.hotbarService.removeTeacherHotbar(teacher);
            }

            for (Entity npc : session.getSpawnedNpcs()) {
                if (npc != null && !npc.isDead()) {
                    npc.remove();
                }
            }

            for (UUID sid : session.getStudents()) {
                Player student = Bukkit.getPlayer(sid);
                if (student != null && student.isOnline()) {
                    student.sendMessage(ChatColor.GREEN + "השיעור '" + session.getLesson().getName() + "' הסתיים.");
                }
            }

            // Award CC to students on lesson completion (Integration feature)
            if (completed && this.plugin instanceof com.englishroom.overhead.OverheadCursorPlugin overheadPlugin) {
                int ccReward = 10; // Default CC reward per lesson completion
                for (UUID sid : session.getStudents()) {
                    Player student = Bukkit.getPlayer(sid);
                    String name = student != null ? student.getName() : "Unknown";
                    overheadPlugin.addCCToPlayer(sid, name, ccReward, true);
                }
                if (teacher != null && teacher.isOnline()) {
                    teacher.sendMessage(ChatColor.GOLD + "הוענקו " + ccReward + " מטבעות אומץ לכל התלמידים!");
                }
            }

            if (completed) {
                this.metrics.incrementLessonsCompleted();
            }
            this.metrics.addLessonDuration(Duration.between(session.getStartedAt(), Instant.now()).toMillis());
        } finally {
            this.lessonLock.writeLock().unlock();
        }
    }

    public boolean nextStep(UUID teacherId, String note) {
        return this.nextStepWithStatus(teacherId, StepStatus.COMPLETED, note);
    }

    public boolean nextStepWithStatus(UUID teacherId, StepStatus status, String note) {
        this.lessonLock.writeLock().lock();
        try {
            boolean advanced = this.stepService.nextStepWithStatus(teacherId, status, note, this.teacherData);
            this.bossBarService.updateBossBar(teacherId, this.getSession(teacherId).orElse(null), this.teacherData);

            if (advanced) {
                Player teacher = this.plugin.getServer().getPlayer(teacherId);
                if (teacher != null) {
                    this.stepService.openCurrentStepBook(teacher, this.teacherData);
                }
            }

            Optional<LessonSession> sessionOpt = this.getSession(teacherId);
            if (!advanced && sessionOpt.isPresent() && sessionOpt.get().isCompleted()) {
                Player teacher = this.plugin.getServer().getPlayer(teacherId);
                if (teacher != null) {
                    teacher.sendTitle(ChatColor.GOLD + "סיימתם את כל שלבי השיעור", ChatColor.GREEN + "כל הכבוד!", 10, 100, 10);
                }
            }

            return advanced;
        } finally {
            this.lessonLock.writeLock().unlock();
        }
    }

    public boolean previousStep(UUID teacherId) {
        this.lessonLock.writeLock().lock();
        try {
            boolean ok = this.stepService.previousStep(teacherId, this.teacherData);
            if (ok) {
                this.bossBarService.updateBossBar(teacherId, this.getSession(teacherId).orElse(null), this.teacherData);
            }
            return ok;
        } finally {
            this.lessonLock.writeLock().unlock();
        }
    }

    public void resetCurrentStepTimer(UUID teacherId) {
        this.lessonLock.writeLock().lock();
        try {
            this.stepService.resetCurrentStepTimer(teacherId, this.teacherData);
            this.bossBarService.updateBossBar(teacherId, this.getSession(teacherId).orElse(null), this.teacherData);
        } finally {
            this.lessonLock.writeLock().unlock();
        }
    }

    public Optional<UUID> nextStudent(UUID teacherId) {
        this.lessonLock.writeLock().lock();
        try {
            TeacherData data = this.teacherData.get(teacherId);
            LessonSession session = data != null ? data.getSession() : null;
            if (session == null) return Optional.empty();

            Player teacher = Bukkit.getPlayer(teacherId);
            StudentCycle cycle = session.getStudentCycle();

            Optional<UUID> next = cycle.nextRandom();
            if (next.isPresent()) {
                this.highlightStudent(teacherId, next.get());
                data.setReminderTickCounter(0);
            } else if (cycle.isRoundCompleted()) {
                // All students have been visited - end the round immediately
                session.setNextStudentRoundActive(false);
                cycle.resetRoundCompleted();
                this.clearHighlight(teacherId);
                
                if (teacher != null) {
                    teacher.sendMessage(ChatColor.GREEN + "✔ סבב התלמיד הבא הושלם! " + cycle.getVisited().size() + "/" + cycle.getRoster().size());
                    teacher.sendTitle(ChatColor.GREEN + "הסבב הושלם!", ChatColor.GRAY + "ניתן להמשיך לשלב הבא", 10, 60, 20);
                    teacher.playSound(teacher.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);
                }
            }

            return next;
        } finally {
            this.lessonLock.writeLock().unlock();
        }
    }

    public Optional<UUID> findTeacherForStudent(UUID studentId) {
        return this.studentService.findTeacherForStudent(studentId);
    }

    private void highlightStudent(UUID teacherId, UUID studentId) {
        this.clearHighlight(teacherId);
        Player student = Bukkit.getPlayer(studentId);
        Player teacher = Bukkit.getPlayer(teacherId);

        if (student != null && student.isOnline() && !studentId.equals(teacherId)) {
            student.setGlowing(true);
            student.sendTitle("", ChatColor.GOLD + "תורך עכשיו", 5, 40, 10);
            student.sendMessage(ChatColor.GOLD + "המורה קרא לך! תורך עכשיו.");
            if (teacher != null) {
                teacher.sendMessage(ChatColor.GREEN + "התלמיד הבא מסומן: " + student.getName());
            }
        }

        if (teacher != null && teacher.isOnline()) {
            teacher.playSound(teacher.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.2f);
        }

        TeacherData data = this.teacherData.get(teacherId);
        if (data != null) {
            data.setHighlightedStudent(studentId);
        }
    }

    private void clearHighlight(UUID teacherId) {
        TeacherData data = this.teacherData.get(teacherId);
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

    public Duration getCurrentStepDuration(UUID teacherId) {
        return this.stepService.getCurrentStepDuration(teacherId, this.teacherData);
    }

    public void removePlayer(UUID teacherId, UUID playerId, String note) {
        this.lessonLock.writeLock().lock();
        try {
            this.studentService.removePlayer(teacherId, playerId, note, this.teacherData);
        } finally {
            this.lessonLock.writeLock().unlock();
        }
    }

    public void addPlayer(UUID teacherId, UUID playerId, String note) {
        this.lessonLock.writeLock().lock();
        try {
            this.studentService.addPlayer(teacherId, playerId, note, this.teacherData);
            
            // If collision is disabled for this lesson, add the new student to the collision team
            Optional<LessonSession> sessionOpt = this.getSession(teacherId);
            if (sessionOpt.isPresent() && sessionOpt.get().isCollisionDisabled()) {
                Player student = Bukkit.getPlayer(playerId);
                if (student != null && student.isOnline()) {
                    this.addPlayerToCollisionTeam(teacherId, student);
                }
            }
        } finally {
            this.lessonLock.writeLock().unlock();
        }
    }
    
    /**
     * Add a player to the collision team for a lesson.
     * Used when a student joins a lesson that already has collision disabled.
     */
    private void addPlayerToCollisionTeam(UUID teacherId, Player player) {
        org.bukkit.scoreboard.ScoreboardManager scoreboardManager = Bukkit.getScoreboardManager();
        if (scoreboardManager == null) {
            return;
        }
        
        org.bukkit.scoreboard.Scoreboard scoreboard = scoreboardManager.getMainScoreboard();
        String teamName = "lesson_" + teacherId.toString().substring(0, 8);
        org.bukkit.scoreboard.Team team = scoreboard.getTeam(teamName);
        
        if (team != null) {
            team.addEntry(player.getName());
        }
    }

    // ==================== Co-Teacher Management ====================
    
    /**
     * Add a co-teacher to a lesson (typically OPs in fulllobby).
     */
    public void addCoTeacher(UUID teacherId, UUID coTeacherId) {
        this.lessonLock.writeLock().lock();
        try {
            Optional<LessonSession> sessionOpt = this.getSession(teacherId);
            if (sessionOpt.isEmpty()) {
                return;
            }
            
            LessonSession session = sessionOpt.get();
            session.addCoTeacher(coTeacherId);
            
            Player teacher = Bukkit.getPlayer(teacherId);
            Player coTeacher = Bukkit.getPlayer(coTeacherId);
            
            if (teacher != null && teacher.isOnline() && coTeacher != null) {
                teacher.sendMessage(ChatColor.GOLD + coTeacher.getName() + " הצטרף כמורה-עזר לשיעור.");
            }
        } finally {
            this.lessonLock.writeLock().unlock();
        }
    }
    
    /**
     * Remove a co-teacher from a lesson.
     */
    public void removeCoTeacher(UUID teacherId, UUID coTeacherId) {
        this.lessonLock.writeLock().lock();
        try {
            Optional<LessonSession> sessionOpt = this.getSession(teacherId);
            if (sessionOpt.isEmpty()) {
                return;
            }
            
            LessonSession session = sessionOpt.get();
            session.removeCoTeacher(coTeacherId);
        } finally {
            this.lessonLock.writeLock().unlock();
        }
    }
    
    /**
     * Check if a player is a co-teacher in a lesson.
     */
    public boolean isCoTeacher(UUID teacherId, UUID playerId) {
        Optional<LessonSession> sessionOpt = this.getSession(teacherId);
        if (sessionOpt.isEmpty()) {
            return false;
        }
        return sessionOpt.get().isCoTeacher(playerId);
    }
    
    /**
     * Find the teacher ID for a co-teacher.
     */
    public Optional<UUID> findTeacherForCoTeacher(UUID coTeacherId) {
        this.lessonLock.readLock().lock();
        try {
            for (Map.Entry<UUID, TeacherData> entry : this.teacherData.entrySet()) {
                TeacherData data = entry.getValue();
                if (data != null && data.getSession() != null && data.getSession().isCoTeacher(coTeacherId)) {
                    return Optional.of(entry.getKey());
                }
            }
            return Optional.empty();
        } finally {
            this.lessonLock.readLock().unlock();
        }
    }
    
    /**
     * Give co-teacher hotbar items (limited subset of teacher abilities).
     */
    public void giveCoTeacherHotbar(Player coTeacher) {
        this.hotbarService.giveCoTeacherHotbar(coTeacher);
    }
    
    /**
     * Remove co-teacher hotbar items.
     */
    public void removeCoTeacherHotbar(Player coTeacher) {
        this.hotbarService.removeTeacherHotbar(coTeacher);
    }
    
    // Co-teacher cycle tracking (each co-teacher has their own independent student cycle)
    private final Map<UUID, Integer> coTeacherCycleIndex = new ConcurrentHashMap<>();
    
    /**
     * Get next student for a co-teacher (independent of main teacher's cycle).
     */
    public Optional<UUID> nextStudentForCoTeacher(UUID teacherId, UUID coTeacherId) {
        Optional<LessonSession> sessionOpt = this.getSession(teacherId);
        if (sessionOpt.isEmpty()) {
            return Optional.empty();
        }
        
        LessonSession session = sessionOpt.get();
        List<UUID> students = session.getStudents();
        if (students.isEmpty()) {
            return Optional.empty();
        }
        
        int currentIndex = coTeacherCycleIndex.getOrDefault(coTeacherId, -1);
        int nextIndex = (currentIndex + 1) % students.size();
        coTeacherCycleIndex.put(coTeacherId, nextIndex);
        
        return Optional.of(students.get(nextIndex));
    }
    
    /**
     * Teleport all students to a co-teacher's location.
     * Excludes other co-teachers from teleportation.
     */
    public void teleportStudentsToCoTeacher(UUID teacherId, Player coTeacher) {
        Optional<LessonSession> sessionOpt = this.getSession(teacherId);
        if (sessionOpt.isEmpty()) {
            coTeacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            return;
        }
        
        LessonSession session = sessionOpt.get();
        Location destination = coTeacher.getLocation();
        int teleported = 0;
        
        for (UUID studentId : session.getStudents()) {
            // Skip co-teachers
            if (session.isCoTeacher(studentId)) {
                continue;
            }
            
            Player student = Bukkit.getPlayer(studentId);
            if (student != null && student.isOnline()) {
                student.teleport(destination);
                teleported++;
            }
        }
        
        coTeacher.sendMessage(ChatColor.GREEN + "טלפורט " + teleported + " תלמידים אליך.");
    }

    public void setAttendance(UUID teacherId, UUID studentId, AttendanceStatus status) {
        this.studentService.setAttendance(teacherId, studentId, status, this.teacherData);
    }

    public void logNote(UUID teacherId, UUID studentId, String note) {
        this.studentService.logNote(teacherId, studentId, note, this.teacherData);
    }

    public void logWeeklyTask(UUID teacherId, UUID studentId, String title, String task) {
        this.studentService.logWeeklyTask(teacherId, studentId, title, task, this.teacherData);
    }

    public void logReward(UUID teacherId, UUID studentId, String reward) {
        this.studentService.logReward(teacherId, studentId, reward, this.teacherData);
    }

    public void teleportToTeacher(Player teacher, UUID studentId) {
        this.studentService.teleportToTeacher(teacher, studentId, this.teacherData);
    }
    
    // Isolation box methods
    private final Map<UUID, Map<Location, Material>> isolationBarriers = new ConcurrentHashMap<>();
    
    public boolean isStudentInIsolation(UUID studentId) {
        return this.isolationBarriers.containsKey(studentId);
    }
    
    public void toggleIsolation(Player teacher, UUID studentId) {
        if (this.isStudentInIsolation(studentId)) {
            this.removeIsolation(teacher, studentId);
        } else {
            this.createIsolation(teacher, studentId);
        }
    }
    
    public void createIsolation(Player teacher, UUID studentId) {
        Player student = Bukkit.getPlayer(studentId);
        if (student == null || !student.isOnline()) {
            teacher.sendMessage(ChatColor.RED + "התלמיד לא מחובר.");
            return;
        }
        
        // Teleport 5 blocks above teacher
        Location teacherLoc = teacher.getLocation();
        Location isolationLoc = teacherLoc.clone().add(0, 5, 0);
        
        // Ensure world reference is valid
        World world = Bukkit.getWorld(isolationLoc.getWorld().getName());
        if (world != null) {
            isolationLoc.setWorld(world);
        }
        
        // Create barrier box around the isolation location
        Map<Location, Material> barriers = new HashMap<>();
        int baseX = isolationLoc.getBlockX();
        int baseY = isolationLoc.getBlockY();
        int baseZ = isolationLoc.getBlockZ();
        
        // Create a complete 3x3x3 box with player space at center (2 blocks high)
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 2; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    // Skip the 2 blocks where player stands (center, y=0 and y=1)
                    if (dx == 0 && dz == 0 && (dy == 0 || dy == 1)) {
                        continue;
                    }
                    Location barrierLoc = new Location(world, baseX + dx, baseY + dy, baseZ + dz);
                    Material originalMaterial = barrierLoc.getBlock().getType();
                    barriers.put(barrierLoc, originalMaterial);
                    barrierLoc.getBlock().setType(Material.BARRIER);
                }
            }
        }
        
        this.isolationBarriers.put(studentId, barriers);
        student.teleport(isolationLoc);
        student.sendTitle(ChatColor.RED + "בידוד", ChatColor.GRAY + "הוצבת בבידוד זמני", 10, 40, 10);
        
        // Get overhead name for the message
        String displayName = student.getName();
        if (this.plugin instanceof com.englishroom.overhead.OverheadCursorPlugin overheadPlugin) {
            String overheadName = overheadPlugin.getStoredText(studentId);
            if (overheadName != null && !overheadName.isEmpty() && !overheadName.equals("NEW")) {
                displayName = overheadName;
            }
        }
        
        // Send clickable release message to teacher
        this.sendIsolationReleaseMessage(teacher, studentId, displayName);
    }
    
    private void sendIsolationReleaseMessage(Player teacher, UUID studentId, String displayName) {
        // Create clickable message: "שמת את (name) בבידוד: לשחרר"
        net.md_5.bungee.api.chat.TextComponent message = new net.md_5.bungee.api.chat.TextComponent(
            ChatColor.YELLOW + "שמת את " + ChatColor.GOLD + displayName + ChatColor.YELLOW + " בבידוד: "
        );
        
        net.md_5.bungee.api.chat.TextComponent releaseButton = new net.md_5.bungee.api.chat.TextComponent(
            ChatColor.GREEN + "" + ChatColor.BOLD + "לשחרר"
        );
        releaseButton.setClickEvent(new net.md_5.bungee.api.chat.ClickEvent(
            net.md_5.bungee.api.chat.ClickEvent.Action.RUN_COMMAND,
            "/lesson releaseisolation " + studentId.toString()
        ));
        releaseButton.setHoverEvent(new net.md_5.bungee.api.chat.HoverEvent(
            net.md_5.bungee.api.chat.HoverEvent.Action.SHOW_TEXT,
            new net.md_5.bungee.api.chat.ComponentBuilder(ChatColor.GREEN + "לחץ לשחרור התלמיד מהבידוד").create()
        ));
        
        message.addExtra(releaseButton);
        teacher.spigot().sendMessage(message);
    }
    
    public void releaseIsolation(Player teacher, UUID studentId) {
        if (!this.isStudentInIsolation(studentId)) {
            teacher.sendMessage(ChatColor.RED + "התלמיד לא נמצא בבידוד.");
            return;
        }
        this.removeIsolation(teacher, studentId);
    }
    
    public void removeIsolation(Player teacher, UUID studentId) {
        Map<Location, Material> barriers = this.isolationBarriers.remove(studentId);
        if (barriers != null) {
            // Restore original blocks
            for (Map.Entry<Location, Material> entry : barriers.entrySet()) {
                entry.getKey().getBlock().setType(entry.getValue());
            }
        }
        
        Player student = Bukkit.getPlayer(studentId);
        if (student != null && student.isOnline()) {
            student.teleport(teacher.getLocation());
            student.sendTitle(ChatColor.GREEN + "שוחררת", ChatColor.GRAY + "הוחזרת מהבידוד", 10, 40, 10);
        }
        teacher.sendMessage(ChatColor.GREEN + "התלמיד שוחרר מהבידוד.");
    }
    
    public void clearAllIsolations() {
        for (Map.Entry<UUID, Map<Location, Material>> entry : this.isolationBarriers.entrySet()) {
            for (Map.Entry<Location, Material> barrier : entry.getValue().entrySet()) {
                barrier.getKey().getBlock().setType(barrier.getValue());
            }
        }
        this.isolationBarriers.clear();
    }

    public boolean teleportTeacherToStudent(Player teacher, UUID studentId) {
        if (teacher == null || studentId == null) return false;

        UUID teacherId = teacher.getUniqueId();
        Optional<LessonSession> sessionOpt = this.getSession(teacherId);
        if (sessionOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין לך שיעור פעיל");
            return false;
        }

        Player student = Bukkit.getPlayer(studentId);
        if (student == null || !student.isOnline()) {
            teacher.sendMessage(ChatColor.RED + "התלמיד המסומן לא מחובר");
            return false;
        }

        LessonSession session = sessionOpt.get();
        boolean circleActive = session.isCircleActive();

        Location studentFeet = student.getLocation().getBlock().getLocation().add(0.5, 0, 0.5);
        Location preferred = studentFeet.clone();

        if (circleActive) {
            // When circle is active, teleport 3 blocks in front at the same Y level
            // regardless of whether there's solid ground (student may be in a barrier cage in the air)
            Vector direction = student.getLocation().getDirection();
            direction.setY(0);
            if (direction.lengthSquared() < 1.0E-6) {
                direction = new Vector(0, 0, 1);
            }
            direction.normalize().multiply(3.0);
            preferred = studentFeet.clone().add(direction);
            
            // For circle mode, use the preferred location directly at student's Y level
            // without checking for solid ground (the student is in a barrier cage)
            Location teleportLoc = preferred.clone();
            teleportLoc.setY(studentFeet.getY());
            
            // Set look direction towards the student (from teacher's eye level, not feet)
            Location teacherEyeLevel = teleportLoc.clone().add(0, 1.62, 0);
            Vector look = student.getEyeLocation().toVector().subtract(teacherEyeLevel.toVector());
            if (look.lengthSquared() > 1.0E-6) {
                teleportLoc.setDirection(look);
            }
            
            // Enable flight temporarily if needed for the teleport
            boolean wasFlying = teacher.getAllowFlight();
            if (!wasFlying) {
                teacher.setAllowFlight(true);
            }
            
            teacher.teleport(teleportLoc);
            
            // Restore flight state after a delay
            if (!wasFlying) {
                Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                    if (teacher.isOnline() && !session.isCircleActive()) {
                        teacher.setAllowFlight(false);
                    }
                }, 20L);
            }
            return true;
        }

        Location teleportLoc = this.findBestTeleportLocation(preferred, studentFeet);
        // Set look direction towards the student (from teacher's eye level, not feet)
        Location teacherEyeLevel = teleportLoc.clone().add(0, 1.62, 0);
        Vector look = student.getEyeLocation().toVector().subtract(teacherEyeLevel.toVector());
        if (look.lengthSquared() > 1.0E-6) {
            teleportLoc.setDirection(look);
        }

        teacher.teleport(teleportLoc);
        return true;
    }

    private Location findBestTeleportLocation(Location preferred, Location fallback) {
        if (preferred == null) return fallback;
        if (fallback == null) return preferred;

        Location preferredFeet = preferred.getBlock().getLocation().add(0.5, 0, 0.5);
        Location fallbackFeet = fallback.getBlock().getLocation().add(0.5, 0, 0.5);

        List<Location> candidates = new ArrayList<>();
        candidates.add(preferredFeet);
        candidates.add(preferredFeet.clone().add(0, 1, 0));
        candidates.add(preferredFeet.clone().add(1, 0, 0));
        candidates.add(preferredFeet.clone().add(-1, 0, 0));
        candidates.add(preferredFeet.clone().add(0, 0, 1));
        candidates.add(preferredFeet.clone().add(0, 0, -1));
        candidates.add(fallbackFeet);
        candidates.add(fallbackFeet.clone().add(0, 1, 0));

        for (Location candidate : candidates) {
            if (candidate != null && candidate.getWorld() != null && this.isLocationSafe(candidate)) {
                return candidate;
            }
        }

        return fallbackFeet;
    }

    public void toggleGamemode(UUID studentId) {
        this.studentService.toggleGamemode(studentId, this.teacherData);
    }

    public void toggleTeacherGamemode(UUID teacherId) {
        Player teacher = Bukkit.getPlayer(teacherId);
        if (teacher == null) return;
        GameMode next = teacher.getGameMode() == GameMode.CREATIVE ? GameMode.SURVIVAL : GameMode.CREATIVE;
        teacher.setGameMode(next);
        teacher.sendMessage(ChatColor.YELLOW + "מצב משחק מורה: " + next.name());
    }

    public void logPlayerControl(UUID teacherId, UUID studentId, String function, String value, String note) {
        this.studentService.logPlayerControl(teacherId, studentId, function, value, note, this.teacherData);
    }

    public void requestStudentNote(UUID teacherId, UUID studentId) {
        this.studentService.requestStudentNote(teacherId, studentId, this.teacherData);
    }

    public void openLessonBook(Player teacher) {
        this.bookService.openLessonBook(teacher, this.getSession(teacher.getUniqueId()));
    }

    public void openCurrentStepBook(Player teacher) {
        this.stepService.openCurrentStepBook(teacher, this.teacherData);
    }

    public void runStepAction(Player teacher, LessonStep step) {
        this.stepService.runStepAction(teacher, step, this.teacherData);
    }

    public void runMacro(Player teacher, String actionRaw) {
        Optional<MacroType> macroType = MacroType.fromString(actionRaw);
        if (macroType.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "פקודה לא ידועה: " + actionRaw);
            return;
        }
        if (macroType.get() == MacroType.NEXT_STUDENT) {
            this.nextStudent(teacher.getUniqueId());
            return;
        }
        this.macroService.runMacro(teacher, actionRaw, this.teacherData);
    }

    public void runMonsterMacro(Player teacher, String actionRaw, int count, MacroService.MonsterSize size) {
        Optional<MacroType> macroType = MacroType.fromString(actionRaw);
        if (macroType.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "פקודה לא ידועה: " + actionRaw);
            return;
        }
        if (macroType.get() == MacroType.NEXT_STUDENT) {
            this.nextStudent(teacher.getUniqueId());
            return;
        }
        this.macroService.runMacro(teacher, actionRaw, this.teacherData, count, size);
    }

    public void spawnRainbowFirework(Player teacher) {
        this.fireworkService.spawnRainbowFirework(teacher);
    }

    public void spawnStarFirework(Player teacher) {
        this.fireworkService.spawnStarFirework(teacher);
    }

    public void spawnCreeperFirework(Player teacher) {
        this.fireworkService.spawnCreeperFirework(teacher);
    }

    public void spawnBurstFirework(Player teacher) {
        this.fireworkService.spawnBurstFirework(teacher);
    }

    public void spawnLargeFirework(Player teacher) {
        this.fireworkService.spawnLargeFirework(teacher);
    }

    public void spawnDoubleFirework(Player teacher) {
        this.fireworkService.spawnDoubleFirework(teacher);
    }

    public void spawnComplexFirework(Player teacher) {
        this.fireworkService.spawnComplexFirework(teacher);
    }

    public void spawnUltraFirework(Player teacher) {
        this.fireworkService.spawnUltraFirework(teacher);
    }

    public void spawnFireworkShow(Player teacher) {
        this.fireworkService.spawnFireworkShow(teacher);
    }

    public void spawnFireworkShowLong(Player teacher) {
        this.fireworkService.spawnFireworkShowLong(teacher);
    }

    public void spawnWinnerFireworkShow(Player winner) {
        this.fireworkService.spawnWinnerFireworkShow(winner);
    }

    public void cleanupOnQuit(UUID teacherId) {
        this.endLesson(teacherId, false, null);
    }

    public void shutdown() {
        ArrayList<UUID> teachers = new ArrayList<>(this.teacherData.keySet());
        for (UUID teacherId : teachers) {
            this.endLesson(teacherId, false, null);
        }
        for (TeacherData data : this.teacherData.values()) {
            UUID highlighted = data.getHighlightedStudent();
            if (highlighted != null) {
                Player p = Bukkit.getPlayer(highlighted);
                if (p != null && p.isOnline()) {
                    p.setGlowing(false);
                }
            }
            BossBar bar = data.getBossBar();
            if (bar != null) {
                bar.removeAll();
            }
        }
        this.teacherData.clear();
        this.studentService.clearAllStudents();
    }

    public void tickTimers() {
        for (TeacherData data : this.teacherData.values()) {
            LessonSession session = data.getSession();
            if (session == null) continue;
            LessonStep step = session.getCurrentStep();
            if (step == null) continue;
            
            // Check if timer display is disabled for this teacher
            if (!data.isTimerDisplayEnabled()) {
                // Skip all timer-related displays for this teacher
                continue;
            }

            Duration target = TimeParser.parse(step.getStepTimer());
            if (target.isZero()) {
                this.bossBarService.updateBossBar(session.getTeacherId(), session, this.teacherData);
                continue;
            }

            Duration elapsed = Duration.between(session.getCurrentStepStartedAt(), Instant.now());
            long remaining = target.minus(elapsed).getSeconds();
            Player teacher = Bukkit.getPlayer(session.getTeacherId());

            if (teacher != null && teacher.isOnline()) {
                String msg = "טיימר: " + (remaining >= 0L ? remaining : "-" + Math.abs(remaining)) 
                    + " שניות | " + session.getStudentCycle().getVisited().size() + "/" 
                    + session.getStudentCycle().getRoster().size();
                teacher.sendActionBar(Component.text(msg));
            }

            this.bossBarService.updateBossBar(session.getTeacherId(), session, this.teacherData);

            if (session.getStudentCycle().getCurrent().isPresent()) {
                data.incrementReminderTickCounter();
                if (data.getReminderTickCounter() >= 30) {
                    data.setReminderTickCounter(0);
                    if (teacher != null && teacher.isOnline()) {
                        teacher.playSound(teacher.getLocation(), Sound.BLOCK_ANVIL_HIT, 1.0f, 1.0f);
                    }
                }
            } else {
                data.setReminderTickCounter(0);
            }
        }
    }
    
    public void toggleTimerDisplay(Player teacher) {
        UUID teacherId = teacher.getUniqueId();
        TeacherData data = this.teacherData.get(teacherId);
        if (data == null) {
            teacher.sendMessage(ChatColor.RED + "אין לך שיעור פעיל.");
            return;
        }
        
        boolean newState = !data.isTimerDisplayEnabled();
        data.setTimerDisplayEnabled(newState);
        
        if (!newState) {
            // Hide the boss bar when timer display is disabled
            BossBar bossBar = data.getBossBar();
            if (bossBar != null) {
                bossBar.removeAll();
            }
            teacher.sendMessage(ChatColor.GREEN + "הטיימר והבאר הוסתרו.");
        } else {
            teacher.sendMessage(ChatColor.GREEN + "הטיימר והבאר מוצגים כעת.");
        }
    }
    
    public void setTimerDisplay(Player teacher, boolean enabled) {
        UUID teacherId = teacher.getUniqueId();
        TeacherData data = this.teacherData.get(teacherId);
        if (data == null) {
            teacher.sendMessage(ChatColor.RED + "אין לך שיעור פעיל.");
            return;
        }
        
        if (data.isTimerDisplayEnabled() == enabled) {
            teacher.sendMessage(enabled 
                ? ChatColor.GREEN + "הטיימר כבר מוצג." 
                : ChatColor.GREEN + "הטיימר כבר מוסתר.");
            return;
        }
        
        data.setTimerDisplayEnabled(enabled);
        
        if (!enabled) {
            BossBar bossBar = data.getBossBar();
            if (bossBar != null) {
                bossBar.removeAll();
            }
            teacher.sendMessage(ChatColor.GREEN + "הטיימר והבאר הוסתרו.");
        } else {
            teacher.sendMessage(ChatColor.GREEN + "הטיימר והבאר מוצגים כעת.");
        }
    }

    public void setLessonSpawner(Player teacher) {
        Optional<LessonSession> sessionOpt = this.getSession(teacher.getUniqueId());
        if (sessionOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            return;
        }
        LessonSession session = sessionOpt.get();
        // Clone the location and ensure we have the exact world reference
        Location spawnLoc = teacher.getLocation().clone();
        // Get a fresh reference to the world by name to ensure Multiverse compatibility
        World world = Bukkit.getWorld(spawnLoc.getWorld().getName());
        if (world != null) {
            spawnLoc.setWorld(world);
        }
        session.setRespawnLocation(spawnLoc);
        teacher.sendMessage(ChatColor.GREEN + "מיקום הספאוונר עודכן לשיעור הנוכחי.");
        teacher.sendMessage(ChatColor.GRAY + "עולם: " + spawnLoc.getWorld().getName() + 
            " | X: " + String.format("%.1f", spawnLoc.getX()) + 
            " | Y: " + String.format("%.1f", spawnLoc.getY()) + 
            " | Z: " + String.format("%.1f", spawnLoc.getZ()));
    }

    public void removeTeacherHotbar(Player teacher) {
        this.hotbarService.removeTeacherHotbar(teacher);
    }

    public void giveTeacherHotbar(Player teacher) {
        this.hotbarService.giveTeacherHotbar(teacher);
    }

    private boolean isLocationSafe(Location location) {
        Block block = location.getBlock();
        Block above = location.clone().add(0, 1, 0).getBlock();
        Block below = location.clone().add(0, -1, 0).getBlock();
        return block.getType().isAir() && above.getType().isAir() && below.getType().isSolid();
    }

    public void toggleEmergencyLock(Player teacher) {
        UUID teacherId = teacher.getUniqueId();
        boolean currentlyActive = this.emergencyService.isEmergencyLockActive(teacherId);

        if (!currentlyActive) {
            Optional<LessonSession> circleSessionOpt = this.getSession(teacherId);
            if (circleSessionOpt.isPresent() && circleSessionOpt.get().isCircleActive()) {
                this.setCircleOfKnights(teacher, false);
            }
        }

        Location safeLocation = this.emergencyService.toggleEmergencyLock(teacher);
        if (safeLocation != null) {
            Optional<LessonSession> sessionOpt = this.getSession(teacherId);
            if (sessionOpt.isPresent()) {
                LessonSession session = sessionOpt.get();
                for (UUID studentId : session.getStudents()) {
                    Player student = Bukkit.getPlayer(studentId);
                    if (student != null && student.isOnline()) {
                        student.teleport(safeLocation);
                        student.sendMessage(ChatColor.RED + "כליאת חירום הופעלה!");
                    }
                }
            }
        }
    }

    public boolean isEmergencyLockActive(UUID teacherId) {
        return this.emergencyService.isEmergencyLockActive(teacherId);
    }

    public void setEmergencyLock(Player teacher, boolean enabled) {
        UUID teacherId = teacher.getUniqueId();
        boolean currentlyActive = this.emergencyService.isEmergencyLockActive(teacherId);

        if (currentlyActive == enabled) {
            teacher.sendMessage(ChatColor.YELLOW + "כליאת חירום כבר במצב: " + (enabled ? "פעיל" : "כבוי"));
            return;
        }

        if (enabled) {
            Optional<LessonSession> circleSessionOpt = this.getSession(teacherId);
            if (circleSessionOpt.isPresent() && circleSessionOpt.get().isCircleActive()) {
                this.setCircleOfKnights(teacher, false);
            }
        }

        this.toggleEmergencyLock(teacher);

        if (!enabled) {
            Optional<LessonSession> sessionOpt = this.getSession(teacherId);
            if (sessionOpt.isPresent()) {
                for (UUID studentId : sessionOpt.get().getStudents()) {
                    Player student = Bukkit.getPlayer(studentId);
                    if (student != null && student.isOnline()) {
                        student.sendMessage(ChatColor.GREEN + "כליאת חירום בוטלה");
                    }
                }
            }
        }
    }

    public void setCircleOfKnights(Player teacher, boolean enabled) {
        // Default behavior: teleport to teacher when disabling (legacy behavior)
        this.setCircleOfKnightsEx(teacher, enabled, false);
    }
    
    /**
     * Extended Circle of Knights control with position saving/restoring.
     * @param teacher The teacher
     * @param enabled Whether to enable or disable the circle
     * @param saveOrRestorePositions If enabled=true: save student positions before teleporting.
     *                               If enabled=false: restore to saved positions (true) or teleport to teacher (false).
     */
    public void setCircleOfKnightsEx(Player teacher, boolean enabled, boolean saveOrRestorePositions) {
        UUID teacherId = teacher.getUniqueId();
        Optional<LessonSession> sessionOpt = this.getSession(teacherId);

        if (sessionOpt.isEmpty()) {
            if (enabled) {
                teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            }
            return;
        }

        LessonSession session = sessionOpt.get();
        boolean currentlyActive = session.isCircleActive();
        if (currentlyActive == enabled) {
            teacher.sendMessage(ChatColor.YELLOW + "מעגל אבירים כבר במצב: " + (enabled ? "פעיל" : "כבוי"));
            return;
        }

        if (enabled && this.isEmergencyLockActive(teacherId)) {
            this.setEmergencyLock(teacher, false);
        }

        // Store the save/restore flag in teacher data for the macro to use
        TeacherData data = this.teacherData.computeIfAbsent(teacherId, k -> new TeacherData());
        data.setCircleSavePositions(saveOrRestorePositions);

        this.runMacro(teacher, MacroType.CIRCLE_OF_KNIGHTS.getCommandString());
    }

    /**
     * Reapply knightslock (barrier cage) for a student who rejoined during an active circle.
     * This recreates the barrier cage, grants flight, and sets glowing.
     * Called from StudentConnectionListener when a student reconnects while knightslock is active.
     */
    public void reapplyKnightsLockForStudent(UUID teacherId, UUID studentId) {
        Optional<LessonSession> sessionOpt = this.getSession(teacherId);
        if (sessionOpt.isEmpty()) {
            return;
        }

        LessonSession session = sessionOpt.get();
        if (!session.isCircleActive()) {
            return;
        }

        // Skip co-teachers
        if (session.isCoTeacher(studentId)) {
            return;
        }

        Player student = Bukkit.getPlayer(studentId);
        Player teacher = Bukkit.getPlayer(teacherId);
        if (student == null || !student.isOnline() || teacher == null || !teacher.isOnline()) {
            return;
        }

        Location studentLoc = student.getLocation();
        Location center = teacher.getLocation();

        // Grant flight if not already granted
        if (!student.getAllowFlight()) {
            this.studentService.getGrantedFlightStates().put(studentId, true);
            student.setAllowFlight(true);
        }

        // Set glowing
        student.setGlowing(true);

        // Calculate direction to teacher for creating the barrier opening
        double dxToCenter = center.getX() - studentLoc.getX();
        double dzToCenter = center.getZ() - studentLoc.getZ();
        int towardCenterX = 0;
        int towardCenterZ = 0;
        if (Math.abs(dxToCenter) > Math.abs(dzToCenter)) {
            towardCenterX = dxToCenter >= 0.0 ? 1 : -1;
        } else {
            towardCenterZ = dzToCenter >= 0.0 ? 1 : -1;
        }

        int baseX = studentLoc.getBlockX();
        int baseY = studentLoc.getBlockY();
        int baseZ = studentLoc.getBlockZ();

        // Create barrier cage around student
        java.util.HashMap<Location, Material> originalBlocks = new java.util.HashMap<>();
        this.createBarriersAroundStudent(studentLoc, baseX, baseY, baseZ, towardCenterX, towardCenterZ, originalBlocks);
        this.studentService.getOriginalBarrierBlocks().put(studentId, originalBlocks);

        // Notify the student
        student.sendMessage(ChatColor.GOLD + "חזרת למעגל אבירים");
        student.playSound(student.getLocation(), org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 0.8f);
    }

    /**
     * Create barrier blocks around a student for knightslock.
     * Extracted from MacroService for reuse when students reconnect.
     */
    private void createBarriersAroundStudent(Location studentLoc, int baseX, int baseY, int baseZ, 
                                              int towardCenterX, int towardCenterZ, Map<Location, Material> originalBlocks) {
        Location[] barrierLocations = new Location[]{
            studentLoc.clone().add(0, -1, 0), studentLoc.clone().add(1, -1, 0), studentLoc.clone().add(-1, -1, 0),
            studentLoc.clone().add(0, -1, 1), studentLoc.clone().add(0, -1, -1),
            studentLoc.clone().add(1, -1, 1), studentLoc.clone().add(1, -1, -1),
            studentLoc.clone().add(-1, -1, 1), studentLoc.clone().add(-1, -1, -1),
            studentLoc.clone().add(1, 0, 0), studentLoc.clone().add(-1, 0, 0),
            studentLoc.clone().add(0, 0, 1), studentLoc.clone().add(0, 0, -1),
            studentLoc.clone().add(1, 0, 1), studentLoc.clone().add(1, 0, -1),
            studentLoc.clone().add(-1, 0, 1), studentLoc.clone().add(-1, 0, -1),
            studentLoc.clone().add(1, 1, 0), studentLoc.clone().add(-1, 1, 0),
            studentLoc.clone().add(0, 1, 1), studentLoc.clone().add(0, 1, -1),
            studentLoc.clone().add(1, 1, 1), studentLoc.clone().add(1, 1, -1),
            studentLoc.clone().add(-1, 1, 1), studentLoc.clone().add(-1, 1, -1),
            studentLoc.clone().add(0, 2, 0), studentLoc.clone().add(1, 2, 0),
            studentLoc.clone().add(-1, 2, 0), studentLoc.clone().add(0, 2, 1),
            studentLoc.clone().add(0, 2, -1), studentLoc.clone().add(1, 2, 1),
            studentLoc.clone().add(1, 2, -1), studentLoc.clone().add(-1, 2, 1),
            studentLoc.clone().add(-1, 2, -1)
        };

        for (Location barrierLoc : barrierLocations) {
            int relX = barrierLoc.getBlockX() - baseX;
            int relY = barrierLoc.getBlockY() - baseY;
            int relZ = barrierLoc.getBlockZ() - baseZ;

            // Leave opening toward center at eye level (y=1)
            if (relY == 1 && ((towardCenterX != 0 && relX == towardCenterX && Math.abs(relZ) <= 1) 
                || (towardCenterZ != 0 && relZ == towardCenterZ && Math.abs(relX) <= 1))) {
                continue;
            }
            Material originalMaterial = barrierLoc.getBlock().getType();
            originalBlocks.put(barrierLoc, originalMaterial);
            barrierLoc.getBlock().setType(Material.BARRIER);
        }
    }

    public void togglePvp(Player teacher) {
        Optional<LessonSession> sessionOpt = this.getSession(teacher.getUniqueId());
        if (sessionOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            return;
        }
        LessonSession session = sessionOpt.get();
        boolean newPvpState = !session.isPvpEnabled();
        session.setPvpEnabled(newPvpState);
        String statusMessage = newPvpState ? ChatColor.GREEN + "PVP הופעל בין התלמידים" : ChatColor.RED + "PVP בוטל בין התלמידים";
        String titleText = newPvpState ? "PVP פעיל" : "PVP כבוי";
        ChatColor titleColor = newPvpState ? ChatColor.GREEN : ChatColor.RED;
        teacher.sendMessage(statusMessage);
        for (UUID studentId : session.getStudents()) {
            Player student = Bukkit.getPlayer(studentId);
            if (student != null && student.isOnline()) {
                student.sendMessage(statusMessage);
                student.sendTitle(titleColor + titleText, ChatColor.GRAY + "קרב בין תלמידים", 10, 40, 10);
            }
        }
    }

    /**
     * Heal all participants (teacher and students) to full health and food.
     */
    public void healAllParticipants(Player teacher) {
        Optional<LessonSession> sessionOpt = this.getSession(teacher.getUniqueId());
        if (sessionOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            return;
        }

        LessonSession session = sessionOpt.get();
        int healedCount = 0;

        // Heal the teacher
        teacher.setHealth(teacher.getMaxHealth());
        teacher.setFoodLevel(20);
        teacher.setSaturation(20.0f);
        healedCount++;

        // Heal all students
        for (UUID studentId : session.getStudents()) {
            Player student = Bukkit.getPlayer(studentId);
            if (student != null && student.isOnline()) {
                student.setHealth(student.getMaxHealth());
                student.setFoodLevel(20);
                student.setSaturation(20.0f);
                healedCount++;
            }
        }

        teacher.sendMessage(ChatColor.GREEN + "ריפוי הושלם! " + healedCount + " שחקנים קיבלו בריאות ואוכל מלא.");
    }

    public void setPvpEnabled(Player teacher, boolean enabled) {
        Optional<LessonSession> sessionOpt = this.getSession(teacher.getUniqueId());
        if (sessionOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            return;
        }

        LessonSession session = sessionOpt.get();
        session.setPvpEnabled(enabled);
        String statusMessage = enabled ? ChatColor.GREEN + "PVP הופעל בין התלמידים" : ChatColor.RED + "PVP בוטל בין התלמידים";
        String titleText = enabled ? "PVP פעיל" : "PVP כבוי";
        ChatColor titleColor = enabled ? ChatColor.GREEN : ChatColor.RED;
        teacher.sendMessage(statusMessage);
        for (UUID studentId : session.getStudents()) {
            Player student = Bukkit.getPlayer(studentId);
            if (student != null && student.isOnline()) {
                student.sendMessage(statusMessage);
                student.sendTitle(titleColor + titleText, ChatColor.GRAY + "קרב בין תלמידים", 10, 40, 10);
            }
        }
    }

    public void toggleNametags(Player teacher) {
        UUID teacherId = teacher.getUniqueId();
        TeacherData data = this.teacherData.computeIfAbsent(teacherId, k -> new TeacherData());
        boolean currentlyHidden = data.isNametagsHidden();

        org.bukkit.scoreboard.ScoreboardManager manager = Bukkit.getScoreboardManager();
        if (manager == null) {
            teacher.sendMessage(ChatColor.RED + "לא ניתן לשנות תצוגת שמות כרגע.");
            return;
        }

        String teamName = "lesson_hide_names";
        org.bukkit.scoreboard.Scoreboard currentBoard = teacher.getScoreboard();
        
        if (!currentlyHidden) {
            // Hide names - add team to current scoreboard
            org.bukkit.scoreboard.Team team = currentBoard.getTeam(teamName);
            if (team == null) {
                team = currentBoard.registerNewTeam(teamName);
            }
            team.setOption(org.bukkit.scoreboard.Team.Option.NAME_TAG_VISIBILITY, org.bukkit.scoreboard.Team.OptionStatus.NEVER);

            if (teacher.isOnline()) {
                team.addEntry(teacher.getName());
            }

            Optional<LessonSession> sessionOpt = this.getSession(teacherId);
            if (sessionOpt.isPresent()) {
                for (UUID sid : sessionOpt.get().getStudents()) {
                    Player p = Bukkit.getPlayer(sid);
                    if (p != null && p.isOnline()) {
                        team.addEntry(p.getName());
                    }
                }
            } else {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (p.isOnline() && !p.getUniqueId().equals(teacherId)) {
                        team.addEntry(p.getName());
                    }
                }
            }
            
            data.setNametagsHidden(true);
            teacher.sendMessage(ChatColor.GREEN + "שמות השחקנים הוסתרו בשבילך בלבד.");
        } else {
            // Show names - remove the team
            org.bukkit.scoreboard.Team team = currentBoard.getTeam(teamName);
            if (team != null) {
                team.unregister();
            }
            
            data.setNametagsHidden(false);
            teacher.sendMessage(ChatColor.GREEN + "שמות השחקנים שוב מוצגים עבורך.");
        }
    }

    public void setNametagsHidden(Player teacher, boolean hidden) {
        UUID teacherId = teacher.getUniqueId();
        TeacherData data = this.teacherData.computeIfAbsent(teacherId, k -> new TeacherData());
        boolean currentlyHidden = data.isNametagsHidden();

        if (currentlyHidden == hidden) {
            teacher.sendMessage(hidden
                    ? ChatColor.GREEN + "שמות השחקנים כבר מוסתרים בשבילך בלבד."
                    : ChatColor.GREEN + "שמות השחקנים כבר מוצגים עבורך.");
            return;
        }

        this.toggleNametags(teacher);
    }
    
    public boolean isNametagsHidden(UUID teacherId) {
        TeacherData data = this.teacherData.get(teacherId);
        return data != null && data.isNametagsHidden();
    }
    
    // ==================== Collision Control ====================
    
    /**
     * Toggle collision between students in the lesson.
     * Uses scoreboard teams to disable player collision.
     */
    public void toggleCollision(Player teacher) {
        UUID teacherId = teacher.getUniqueId();
        Optional<LessonSession> sessionOpt = this.getSession(teacherId);
        if (sessionOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            return;
        }
        
        LessonSession session = sessionOpt.get();
        boolean currentlyDisabled = session.isCollisionDisabled();
        this.setCollisionDisabled(teacher, !currentlyDisabled);
    }
    
    /**
     * Set collision state for students in the lesson.
     */
    public void setCollisionDisabled(Player teacher, boolean disabled) {
        UUID teacherId = teacher.getUniqueId();
        Optional<LessonSession> sessionOpt = this.getSession(teacherId);
        if (sessionOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            return;
        }
        
        LessonSession session = sessionOpt.get();
        session.setCollisionDisabled(disabled);
        
        // Get or create the team for this lesson
        org.bukkit.scoreboard.ScoreboardManager scoreboardManager = Bukkit.getScoreboardManager();
        if (scoreboardManager == null) {
            teacher.sendMessage(ChatColor.RED + "לא ניתן לשנות התנגשות - בעיית מערכת.");
            return;
        }
        
        org.bukkit.scoreboard.Scoreboard scoreboard = scoreboardManager.getMainScoreboard();
        String teamName = "lesson_" + teacherId.toString().substring(0, 8);
        org.bukkit.scoreboard.Team team = scoreboard.getTeam(teamName);
        
        if (team == null) {
            team = scoreboard.registerNewTeam(teamName);
        }
        
        // Set collision rule
        if (disabled) {
            team.setOption(org.bukkit.scoreboard.Team.Option.COLLISION_RULE, org.bukkit.scoreboard.Team.OptionStatus.NEVER);
        } else {
            team.setOption(org.bukkit.scoreboard.Team.Option.COLLISION_RULE, org.bukkit.scoreboard.Team.OptionStatus.ALWAYS);
        }
        
        // Add all students to the team
        for (UUID studentId : session.getStudents()) {
            Player student = Bukkit.getPlayer(studentId);
            if (student != null && student.isOnline()) {
                team.addEntry(student.getName());
            }
        }
        // Also add the teacher
        team.addEntry(teacher.getName());
        
        if (disabled) {
            teacher.sendMessage(ChatColor.GREEN + "התנגשות בין שחקנים כבויה - שחקנים לא ידחפו אחד את השני.");
        } else {
            teacher.sendMessage(ChatColor.YELLOW + "התנגשות בין שחקנים פעילה.");
        }
    }
    
    /**
     * Check if collision is disabled for a lesson.
     */
    public boolean isCollisionDisabled(UUID teacherId) {
        if (teacherId == null) {
            return false;
        }
        
        Optional<LessonSession> sessionOpt = this.getSession(teacherId);
        if (sessionOpt.isEmpty()) {
            return false;
        }
        
        return sessionOpt.get().isCollisionDisabled();
    }
    
    /**
     * Clean up the collision team when lesson ends.
     */
    public void cleanupCollisionTeam(UUID teacherId) {
        org.bukkit.scoreboard.ScoreboardManager scoreboardManager = Bukkit.getScoreboardManager();
        if (scoreboardManager == null) {
            return;
        }
        
        org.bukkit.scoreboard.Scoreboard scoreboard = scoreboardManager.getMainScoreboard();
        String teamName = "lesson_" + teacherId.toString().substring(0, 8);
        org.bukkit.scoreboard.Team team = scoreboard.getTeam(teamName);
        
        if (team != null) {
            team.unregister();
        }
    }

    // ==================== Silence Mode ====================

    /**
     * Toggle silence mode for the lesson.
     * Shows HUD indicator and plays title/sound effects.
     */
    public void toggleSilence(Player teacher) {
        UUID teacherId = teacher.getUniqueId();
        Optional<LessonSession> sessionOpt = this.getSession(teacherId);
        if (sessionOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            return;
        }
        
        LessonSession session = sessionOpt.get();
        boolean newState = !session.isSilenceActive();
        this.setSilence(teacher, newState);
    }

    /**
     * Set silence mode for the lesson.
     */
    public void setSilence(Player teacher, boolean enabled) {
        UUID teacherId = teacher.getUniqueId();
        Optional<LessonSession> sessionOpt = this.getSession(teacherId);
        if (sessionOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            return;
        }
        
        LessonSession session = sessionOpt.get();
        if (session.isSilenceActive() == enabled) {
            teacher.sendMessage(enabled 
                ? ChatColor.YELLOW + "מצב שקט כבר פעיל." 
                : ChatColor.YELLOW + "מצב שקט כבר כבוי.");
            return;
        }
        
        session.setSilenceActive(enabled);
        
        // Sound and title for all participants
        String title = enabled ? ChatColor.RED + "זמן שקט!" : ChatColor.GREEN + "זמן דיבור!";
        String sound = enabled ? "minecraft:entity.lightning_bolt.impact" : "minecraft:entity.experience_orb.pickup";
        
        // Show to teacher
        teacher.sendTitle(title, "", 10, 60, 20);
        teacher.playSound(teacher.getLocation(), sound, 1.0f, 1.0f);
        
        // Show to all students
        for (UUID studentId : session.getStudents()) {
            Player student = Bukkit.getPlayer(studentId);
            if (student != null && student.isOnline()) {
                student.sendTitle(title, "", 10, 60, 20);
                student.playSound(student.getLocation(), sound, 1.0f, 1.0f);
            }
        }
        
        // Send actionbar HUD to all (will be refreshed by tickTimers if needed)
        String actionBarMsg = enabled 
            ? ChatColor.RED + "🔇 " + ChatColor.BOLD + "זמן שקט" + ChatColor.RED + " 🔇" 
            : ChatColor.GREEN + "🔊 " + ChatColor.BOLD + "זמן דיבור" + ChatColor.GREEN + " 🔊";
        
        teacher.sendActionBar(Component.text(actionBarMsg));
        for (UUID studentId : session.getStudents()) {
            Player student = Bukkit.getPlayer(studentId);
            if (student != null && student.isOnline()) {
                student.sendActionBar(Component.text(actionBarMsg));
            }
        }
        
        teacher.sendMessage(enabled 
            ? ChatColor.RED + "מצב שקט הופעל - כל התלמידים קיבלו הודעה." 
            : ChatColor.GREEN + "מצב שקט בוטל - חזרנו לזמן דיבור.");
    }

    /**
     * Check if silence mode is active for a lesson.
     */
    public boolean isSilenceActive(UUID teacherId) {
        if (teacherId == null) {
            return false;
        }
        Optional<LessonSession> sessionOpt = this.getSession(teacherId);
        if (sessionOpt.isEmpty()) {
            return false;
        }
        return sessionOpt.get().isSilenceActive();
    }

    // ==================== Next Student Round ====================

    /**
     * Start a new "next student" round.
     * Called when teacher confirms starting the round from the GUI.
     */
    public void startNextStudentRound(UUID teacherId) {
        Optional<LessonSession> sessionOpt = this.getSession(teacherId);
        if (sessionOpt.isEmpty()) {
            return;
        }
        
        LessonSession session = sessionOpt.get();
        session.setNextStudentRoundActive(true);
        session.getStudentCycle().shuffleRoster();
        session.getStudentCycle().reset();
        
        Player teacher = Bukkit.getPlayer(teacherId);
        if (teacher != null) {
            teacher.sendMessage(ChatColor.GREEN + "סבב התלמיד הבא התחיל!");
        }
    }

    /**
     * Check if a next student round is currently active.
     */
    public boolean isNextStudentRoundActive(UUID teacherId) {
        if (teacherId == null) {
            return false;
        }
        Optional<LessonSession> sessionOpt = this.getSession(teacherId);
        if (sessionOpt.isEmpty()) {
            return false;
        }
        return sessionOpt.get().isNextStudentRoundActive();
    }

    // ==================== Lesson Command Prompt System ====================

    public boolean hasPendingLessonCommandPrompt(UUID teacherId) {
        LessonCommandSequence seq = this.lessonCommandSequences.get(teacherId);
        return seq != null && seq.pending;
    }

    public Optional<LessonGuiCommand> peekPendingLessonCommand(UUID teacherId, LessonGuiConfig config) {
        this.lessonLock.readLock().lock();
        try {
            Optional<LessonSession> sessionOpt = this.getSession(teacherId);
            if (sessionOpt.isEmpty()) {
                return Optional.empty();
            }

            if (config == null) {
                return Optional.empty();
            }

            int lessonId = sessionOpt.get().getLesson().getId();
            LessonCommandSequence seq = this.lessonCommandSequences.get(teacherId);
            if (seq == null || seq.lessonId != lessonId) {
                return Optional.empty();
            }

            if (!seq.pending) {
                return Optional.empty();
            }

            if (seq.index < 0 || seq.index >= seq.commands.size()) {
                return Optional.empty();
            }

            return Optional.ofNullable(seq.commands.get(seq.index));
        } finally {
            this.lessonLock.readLock().unlock();
        }
    }

    public Optional<LessonGuiCommand> beginNextLessonCommandPrompt(UUID teacherId, LessonGuiConfig config) {
        this.lessonLock.writeLock().lock();
        try {
            Optional<LessonSession> sessionOpt = this.getSession(teacherId);
            if (sessionOpt.isEmpty()) {
                return Optional.empty();
            }

            if (config == null) {
                return Optional.empty();
            }

            int lessonId = sessionOpt.get().getLesson().getId();
            List<LessonGuiCommand> commands = this.loadLessonCommandsForLesson(config, lessonId);

            LessonCommandSequence seq = this.lessonCommandSequences.get(teacherId);
            if (seq == null || seq.lessonId != lessonId) {
                seq = new LessonCommandSequence(lessonId, commands);
                this.lessonCommandSequences.put(teacherId, seq);
            }

            if (!this.lessonCommandAbortSnapshots.containsKey(teacherId)) {
                this.lessonCommandAbortSnapshots.put(teacherId, this.captureLessonCommandAbortSnapshot(teacherId, sessionOpt.get()));
            }

            if (seq.pending) {
                return Optional.empty();
            }

            if (seq.index < 0 || seq.index >= seq.commands.size()) {
                return Optional.empty();
            }

            seq.pending = true;
            return Optional.ofNullable(seq.commands.get(seq.index));
        } finally {
            this.lessonLock.writeLock().unlock();
        }
    }

    public Optional<LessonGuiCommand> consumePendingLessonCommand(UUID teacherId, LessonGuiConfig config) {
        this.lessonLock.writeLock().lock();
        try {
            Optional<LessonSession> sessionOpt = this.getSession(teacherId);
            if (sessionOpt.isEmpty()) {
                this.lessonCommandSequences.remove(teacherId);
                return Optional.empty();
            }

            int lessonId = sessionOpt.get().getLesson().getId();
            LessonCommandSequence seq = this.lessonCommandSequences.get(teacherId);
            if (seq == null || seq.lessonId != lessonId) {
                this.lessonCommandSequences.remove(teacherId);
                return Optional.empty();
            }

            if (!seq.pending) {
                return Optional.empty();
            }

            if (seq.index < 0 || seq.index >= seq.commands.size()) {
                seq.pending = false;
                return Optional.empty();
            }

            LessonGuiCommand entry = seq.commands.get(seq.index);
            seq.index++;
            seq.pending = false;

            if (seq.index >= seq.commands.size()) {
                this.lessonCommandAbortSnapshots.remove(teacherId);
            }
            return Optional.ofNullable(entry);
        } finally {
            this.lessonLock.writeLock().unlock();
        }
    }

    public Optional<LessonGuiCommand> cancelPendingLessonCommand(UUID teacherId, LessonGuiConfig config) {
        this.lessonLock.writeLock().lock();
        try {
            Optional<LessonSession> sessionOpt = this.getSession(teacherId);
            if (sessionOpt.isEmpty()) {
                this.lessonCommandSequences.remove(teacherId);
                return Optional.empty();
            }

            int lessonId = sessionOpt.get().getLesson().getId();
            LessonCommandSequence seq = this.lessonCommandSequences.get(teacherId);
            if (seq == null || seq.lessonId != lessonId) {
                this.lessonCommandSequences.remove(teacherId);
                return Optional.empty();
            }

            if (!seq.pending) {
                return Optional.empty();
            }

            if (seq.index < 0 || seq.index >= seq.commands.size()) {
                seq.pending = false;
                return Optional.empty();
            }

            LessonGuiCommand entry = seq.commands.get(seq.index);
            seq.pending = false;
            return Optional.ofNullable(entry);
        } finally {
            this.lessonLock.writeLock().unlock();
        }
    }

    public boolean abortLessonCommandSequence(Player teacher) {
        if (teacher == null) {
            return false;
        }

        UUID teacherId = teacher.getUniqueId();
        LessonCommandAbortSnapshot snapshot = null;
        boolean desiredCircle = false;
        boolean desiredEmergency = false;

        boolean hadAnySequenceState;
        boolean restored = false;
        boolean canRestore = false;

        List<BukkitTask> tasksToCancel = null;

        this.lessonLock.writeLock().lock();
        try {
            hadAnySequenceState = this.lessonCommandSequences.containsKey(teacherId) || this.lessonCommandAbortSnapshots.containsKey(teacherId);

            this.lessonCommandSequences.remove(teacherId);
            snapshot = this.lessonCommandAbortSnapshots.remove(teacherId);
            tasksToCancel = this.lessonCommandScheduledTasks.remove(teacherId);

            TeacherData data = this.teacherData.get(teacherId);
            LessonSession session = (data != null) ? data.getSession() : null;

            if (session == null || snapshot == null || snapshot.lessonId != session.getLesson().getId()) {
                canRestore = false;
            } else {
                canRestore = true;

                session.restoreProgress(snapshot.stepIndex, snapshot.stepStartedAt, snapshot.stepStatuses, snapshot.stepPageCounts, snapshot.completedSteps, snapshot.completed);
                session.setPvpEnabled(snapshot.pvpEnabled);
                session.setRespawnLocation(snapshot.respawnLocation);

                desiredCircle = snapshot.circleActive;
                desiredEmergency = snapshot.emergencyLockActive;

                for (UUID sid : session.getStudents()) {
                    CustomGameMode gm = snapshot.studentCustomGamemodes.get(sid);
                    if (gm != null) {
                        this.studentService.setPlayerCustomGamemode(sid, gm);
                    }
                }

                restored = true;
            }
        } finally {
            this.lessonLock.writeLock().unlock();
        }

        if (tasksToCancel != null) {
            for (BukkitTask t : tasksToCancel) {
                if (t == null) {
                    continue;
                }
                try {
                    t.cancel();
                } catch (Exception ignored) {
                }
            }
        }

        if (!hadAnySequenceState) {
            return false;
        }

        if (!restored) {
            return true;
        }

        this.setCircleOfKnights(teacher, desiredCircle);
        this.setEmergencyLock(teacher, desiredEmergency);

        if (snapshot.teacherGamemode != null) {
            teacher.setGameMode(snapshot.teacherGamemode);
        }

        this.bossBarService.updateBossBar(teacherId, this.getSession(teacherId).orElse(null), this.teacherData);
        this.stepService.openCurrentStepBook(teacher, this.teacherData);
        return true;
    }

    private LessonCommandAbortSnapshot captureLessonCommandAbortSnapshot(UUID teacherId, LessonSession session) {
        int lessonId = session.getLesson().getId();

        Map<Integer, StepStatus> stepStatuses = new HashMap<>(session.getStepStatusesSnapshot());
        Map<Integer, Integer> stepPageCounts = new HashMap<>(session.getStepPageCountsSnapshot());
        Set<Integer> completedSteps = new HashSet<>(session.getCompletedStepsSnapshot());

        Map<UUID, CustomGameMode> studentCustomGamemodes = new HashMap<>();
        for (UUID sid : session.getStudents()) {
            CustomGameMode gm = this.studentService.getPlayerCustomGamemode(sid);
            studentCustomGamemodes.put(sid, gm);
        }

        Player teacher = Bukkit.getPlayer(teacherId);
        GameMode teacherGamemode = (teacher != null) ? teacher.getGameMode() : null;

        return new LessonCommandAbortSnapshot(
                lessonId,
                session.getCurrentStepIndex(),
                session.getStepStartedAt(),
                session.isCompleted(),
                stepStatuses,
                stepPageCounts,
                completedSteps,
                session.isPvpEnabled(),
                session.getRespawnLocation(),
                session.isCircleActive(),
                this.emergencyService.isEmergencyLockActive(teacherId),
                studentCustomGamemodes,
                teacherGamemode
        );
    }

    private List<LessonGuiCommand> loadLessonCommandsForLesson(LessonGuiConfig config, int lessonId) {
        if (config == null || config.getLessons() == null) {
            return Collections.emptyList();
        }

        String lessonIdStr = String.valueOf(lessonId);
        LessonGuiLesson target = null;
        for (LessonGuiLesson lesson : config.getLessons()) {
            if (lesson != null && lessonIdStr.equals(lesson.getId())) {
                target = lesson;
                break;
            }
        }

        if (target == null || target.getCommandGui() == null) {
            return Collections.emptyList();
        }

        return List.copyOf(target.getCommandGui());
    }

    // Inner classes for command sequences
    private static final class LessonCommandSequence {
        private final int lessonId;
        private final List<LessonGuiCommand> commands;
        private int index;
        private boolean pending;

        private LessonCommandSequence(int lessonId, List<LessonGuiCommand> commands) {
            this.lessonId = lessonId;
            this.commands = commands;
            this.index = 0;
            this.pending = false;
        }
    }

    private static final class LessonCommandAbortSnapshot {
        private final int lessonId;
        private final int stepIndex;
        private final Instant stepStartedAt;
        private final boolean completed;
        private final Map<Integer, StepStatus> stepStatuses;
        private final Map<Integer, Integer> stepPageCounts;
        private final Set<Integer> completedSteps;
        private final boolean pvpEnabled;
        private final Location respawnLocation;
        private final boolean circleActive;
        private final boolean emergencyLockActive;
        private final Map<UUID, CustomGameMode> studentCustomGamemodes;
        private final GameMode teacherGamemode;

        private LessonCommandAbortSnapshot(int lessonId, int stepIndex, Instant stepStartedAt, boolean completed,
                                          Map<Integer, StepStatus> stepStatuses, Map<Integer, Integer> stepPageCounts,
                                          Set<Integer> completedSteps, boolean pvpEnabled, Location respawnLocation,
                                          boolean circleActive, boolean emergencyLockActive,
                                          Map<UUID, CustomGameMode> studentCustomGamemodes, GameMode teacherGamemode) {
            this.lessonId = lessonId;
            this.stepIndex = stepIndex;
            this.stepStartedAt = stepStartedAt;
            this.completed = completed;
            this.stepStatuses = stepStatuses;
            this.stepPageCounts = stepPageCounts;
            this.completedSteps = completedSteps;
            this.pvpEnabled = pvpEnabled;
            this.respawnLocation = respawnLocation;
            this.circleActive = circleActive;
            this.emergencyLockActive = emergencyLockActive;
            this.studentCustomGamemodes = studentCustomGamemodes;
            this.teacherGamemode = teacherGamemode;
        }
    }
}

