package com.englishroom.overhead.lesson.session;

import com.englishroom.overhead.lesson.model.Lesson;
import com.englishroom.overhead.lesson.model.LessonStep;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.entity.Entity;

public final class LessonSession {
    private final UUID teacherId;
    private final Lesson lesson;
    private final Set<UUID> students;
    private final Set<UUID> coTeachers = new LinkedHashSet<>(); // Co-teachers (OPs in fulllobby)
    private final Mode mode;
    private final Instant startedAt;
    private final StudentCycle studentCycle;
    private final Map<UUID, AttendanceStatus> attendance = new HashMap<>();
    private final Map<Integer, StepStatus> stepStatuses = new HashMap<>();
    private final Map<Integer, Integer> stepPageCounts = new HashMap<>();
    private final Set<Integer> completedSteps = new HashSet<>();
    private final List<Entity> spawnedNpcs = new ArrayList<>();
    private final Map<UUID, Location> preCirclePositions = new HashMap<>();
    private Location respawnLocation;
    private int currentStepIndex;
    private Instant currentStepStartedAt;
    private boolean completed;
    private boolean cycleCompleted;
    private boolean circleActive;
    private boolean pvpEnabled;
    private boolean collisionDisabled;
    private boolean silenceActive;
    private boolean nextStudentRoundActive;
    private int circleTaskId = -1;

    public LessonSession(UUID teacherId, Lesson lesson, List<UUID> students, Mode mode) {
        this.teacherId = teacherId;
        this.lesson = lesson;
        this.students = new LinkedHashSet<>(students);
        this.mode = mode;
        this.startedAt = Instant.now();
        this.currentStepIndex = 0;
        this.currentStepStartedAt = Instant.now();
        this.studentCycle = new StudentCycle(new ArrayList<>(students));
        this.pvpEnabled = false;
        for (UUID id : students) {
            this.attendance.put(id, AttendanceStatus.PRESENT);
        }
        for (LessonStep step : lesson.getSteps()) {
            this.stepStatuses.put(step.getStepId(), StepStatus.NOT_STARTED);
        }
    }

    public UUID getTeacherId() {
        return this.teacherId;
    }

    public Lesson getLesson() {
        return this.lesson;
    }

    public List<UUID> getStudents() {
        return Collections.unmodifiableList(new ArrayList<>(this.students));
    }

    public AttendanceStatus getAttendance(UUID studentId) {
        AttendanceStatus status = this.attendance.get(studentId);
        return status == null ? AttendanceStatus.UNKNOWN : status;
    }

    public void setAttendance(UUID studentId, AttendanceStatus status) {
        if (this.students.contains(studentId)) {
            this.attendance.put(studentId, status);
        }
    }

    public void addStudent(UUID studentId) {
        this.students.add(studentId);
        this.studentCycle.addToRoster(studentId);
        this.attendance.put(studentId, AttendanceStatus.PRESENT);
    }

    public void removeStudent(UUID studentId) {
        this.students.remove(studentId);
        this.studentCycle.removeFromRoster(studentId);
        this.attendance.remove(studentId);
    }

    public StepStatus getStepStatus(int stepId) {
        StepStatus status = this.stepStatuses.get(stepId);
        return status == null ? StepStatus.NOT_STARTED : status;
    }

    public boolean setStepStatus(int stepId, StepStatus status) {
        this.stepStatuses.put(stepId, status);
        if (status == StepStatus.COMPLETED && !this.completedSteps.contains(stepId)) {
            this.completedSteps.add(stepId);
            return true;
        }
        return false;
    }

    public int getStepPageCount(int stepId) {
        Integer count = this.stepPageCounts.get(stepId);
        return count == null ? 0 : count;
    }

    public void setStepPageCount(int stepId, int pageCount) {
        this.stepPageCounts.put(stepId, pageCount);
    }

    public Map<Integer, Integer> getStepPageCounts() {
        return Collections.unmodifiableMap(this.stepPageCounts);
    }

    public Map<Integer, Integer> getStepPageCountsSnapshot() {
        return Collections.unmodifiableMap(new HashMap<>(this.stepPageCounts));
    }

    public Instant getStepStartedAt() {
        return this.currentStepStartedAt;
    }

    public Map<Integer, StepStatus> getStepStatusesSnapshot() {
        return Collections.unmodifiableMap(new HashMap<>(this.stepStatuses));
    }

    public Set<Integer> getCompletedStepsSnapshot() {
        return Collections.unmodifiableSet(new HashSet<>(this.completedSteps));
    }

    public void restoreProgress(int currentStepIndex, Instant currentStepStartedAt, 
                                Map<Integer, StepStatus> stepStatuses, 
                                Map<Integer, Integer> stepPageCounts, 
                                Set<Integer> completedSteps, boolean completed) {
        int maxIndex = this.lesson.getSteps().size() - 1;
        if (maxIndex < 0) {
            maxIndex = 0;
        }

        if (currentStepIndex < 0) {
            currentStepIndex = 0;
        } else if (currentStepIndex > maxIndex) {
            currentStepIndex = maxIndex;
        }

        this.currentStepIndex = currentStepIndex;
        this.currentStepStartedAt = currentStepStartedAt != null ? currentStepStartedAt : Instant.now();
        this.completed = completed;

        this.stepStatuses.clear();
        if (stepStatuses != null) {
            this.stepStatuses.putAll(stepStatuses);
        }

        this.stepPageCounts.clear();
        if (stepPageCounts != null) {
            this.stepPageCounts.putAll(stepPageCounts);
        }

        this.completedSteps.clear();
        if (completedSteps != null) {
            this.completedSteps.addAll(completedSteps);
        }

        this.studentCycle.reset();
    }

    public Mode getMode() {
        return this.mode;
    }

    public int getCurrentStepIndex() {
        return this.currentStepIndex;
    }

    public LessonStep getCurrentStep() {
        List<LessonStep> steps = this.lesson.getSteps();
        if (this.currentStepIndex < 0 || this.currentStepIndex >= steps.size()) {
            return null;
        }
        return steps.get(this.currentStepIndex);
    }

    public Instant getStartedAt() {
        return this.startedAt;
    }

    public Instant getCurrentStepStartedAt() {
        return this.currentStepStartedAt;
    }

    public StudentCycle getStudentCycle() {
        return this.studentCycle;
    }

    public List<Entity> getSpawnedNpcs() {
        return this.spawnedNpcs;
    }

    public boolean isCompleted() {
        return this.completed;
    }

    public boolean advanceStep() {
        if (this.currentStepIndex + 1 >= this.lesson.getSteps().size()) {
            this.completed = true;
            return false;
        }
        ++this.currentStepIndex;
        this.currentStepStartedAt = Instant.now();
        this.studentCycle.reset();
        return true;
    }

    public boolean previousStep() {
        if (this.currentStepIndex == 0) {
            return false;
        }
        --this.currentStepIndex;
        this.currentStepStartedAt = Instant.now();
        this.studentCycle.reset();
        return true;
    }

    public void resetCurrentStepTimer() {
        this.currentStepStartedAt = Instant.now();
    }

    public boolean isCycleCompleted() {
        return this.cycleCompleted;
    }

    public void setCycleCompleted(boolean cycleCompleted) {
        this.cycleCompleted = cycleCompleted;
    }

    public boolean isCircleActive() {
        return this.circleActive;
    }

    public void setCircleActive(boolean circleActive) {
        this.circleActive = circleActive;
    }

    public int getCircleTaskId() {
        return this.circleTaskId;
    }

    public void setCircleTaskId(int circleTaskId) {
        this.circleTaskId = circleTaskId;
    }

    public boolean isPvpEnabled() {
        return this.pvpEnabled;
    }

    public void setPvpEnabled(boolean pvpEnabled) {
        this.pvpEnabled = pvpEnabled;
    }
    
    public boolean isCollisionDisabled() {
        return this.collisionDisabled;
    }
    
    public void setCollisionDisabled(boolean collisionDisabled) {
        this.collisionDisabled = collisionDisabled;
    }

    public boolean isSilenceActive() {
        return this.silenceActive;
    }

    public void setSilenceActive(boolean silenceActive) {
        this.silenceActive = silenceActive;
    }

    public boolean isNextStudentRoundActive() {
        return this.nextStudentRoundActive;
    }

    public void setNextStudentRoundActive(boolean nextStudentRoundActive) {
        this.nextStudentRoundActive = nextStudentRoundActive;
    }

    public Location getRespawnLocation() {
        return this.respawnLocation;
    }

    public void setRespawnLocation(Location respawnLocation) {
        this.respawnLocation = respawnLocation;
    }

    public boolean hasRespawnLocation() {
        return this.respawnLocation != null;
    }

    public Map<UUID, Location> getPreCirclePositions() {
        return this.preCirclePositions;
    }

    public void savePreCirclePosition(UUID studentId, Location location) {
        this.preCirclePositions.put(studentId, location.clone());
    }

    public Location getPreCirclePosition(UUID studentId) {
        return this.preCirclePositions.get(studentId);
    }

    public void clearPreCirclePositions() {
        this.preCirclePositions.clear();
    }

    public boolean hasPreCirclePositions() {
        return !this.preCirclePositions.isEmpty();
    }

    // ==================== Co-Teacher Management ====================
    
    /**
     * Add a co-teacher to the session.
     */
    public void addCoTeacher(UUID coTeacherId) {
        this.coTeachers.add(coTeacherId);
    }
    
    /**
     * Remove a co-teacher from the session.
     */
    public void removeCoTeacher(UUID coTeacherId) {
        this.coTeachers.remove(coTeacherId);
    }
    
    /**
     * Check if a player is a co-teacher in this session.
     */
    public boolean isCoTeacher(UUID playerId) {
        return this.coTeachers.contains(playerId);
    }
    
    /**
     * Get all co-teachers in this session.
     */
    public List<UUID> getCoTeachers() {
        return Collections.unmodifiableList(new ArrayList<>(this.coTeachers));
    }
    
    /**
     * Check if this player is either the teacher or a co-teacher.
     */
    public boolean isTeacherOrCoTeacher(UUID playerId) {
        return playerId.equals(this.teacherId) || this.coTeachers.contains(playerId);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private UUID teacherId;
        private Lesson lesson;
        private List<UUID> students = new ArrayList<>();
        private Mode mode = Mode.REAL;

        public Builder teacherId(UUID teacherId) {
            this.teacherId = teacherId;
            return this;
        }

        public Builder lesson(Lesson lesson) {
            this.lesson = lesson;
            return this;
        }

        public Builder students(List<UUID> students) {
            this.students = new ArrayList<>(students);
            return this;
        }

        public Builder addStudent(UUID studentId) {
            this.students.add(studentId);
            return this;
        }

        public Builder mode(Mode mode) {
            this.mode = mode;
            return this;
        }

        public LessonSession build() {
            if (this.teacherId == null) {
                throw new IllegalArgumentException("Teacher ID is required");
            }
            if (this.lesson == null) {
                throw new IllegalArgumentException("Lesson is required");
            }
            return new LessonSession(this.teacherId, this.lesson, this.students, this.mode);
        }
    }
}

