package com.englishroom.overhead.lesson.service;

import com.englishroom.overhead.lesson.service.options.OptionsArenaState;
import com.englishroom.overhead.lesson.service.question.QuestionArenaState;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.session.StepStatus;
import java.util.UUID;
import org.bukkit.GameMode;
import org.bukkit.boss.BossBar;

public final class TeacherData {
    private LessonSession session;
    private UUID highlightedStudent;
    private BossBar bossBar;
    private boolean fullLobbyLesson;
    private String pendingNoteAction;
    private Boolean pendingCompleteLesson;
    private Integer pendingStepStatusChange;
    private StepStatus pendingStepStatus;
    private UUID pendingStudentNote;
    private GameMode originalStudentGamemode;
    private int reminderTickCounter = 0;
    private boolean circleSavePositions = false;
    private boolean timerDisplayEnabled = true;
    private String lessonGroupId = null;
    private boolean nametagsHidden = false;
    private QuestionArenaState questionArenaState = null;
    private OptionsArenaState optionsArenaState = null;

    public LessonSession getSession() {
        return this.session;
    }

    public void setSession(LessonSession session) {
        this.session = session;
    }

    public UUID getHighlightedStudent() {
        return this.highlightedStudent;
    }

    public void setHighlightedStudent(UUID highlightedStudent) {
        this.highlightedStudent = highlightedStudent;
    }

    public BossBar getBossBar() {
        return this.bossBar;
    }

    public void setBossBar(BossBar bossBar) {
        this.bossBar = bossBar;
    }

    public boolean isFullLobbyLesson() {
        return this.fullLobbyLesson;
    }

    public void setFullLobbyLesson(boolean fullLobbyLesson) {
        this.fullLobbyLesson = fullLobbyLesson;
    }

    public String getPendingNoteAction() {
        return this.pendingNoteAction;
    }

    public void setPendingNoteAction(String pendingNoteAction) {
        this.pendingNoteAction = pendingNoteAction;
    }

    public Boolean getPendingCompleteLesson() {
        return this.pendingCompleteLesson;
    }

    public void setPendingCompleteLesson(Boolean pendingCompleteLesson) {
        this.pendingCompleteLesson = pendingCompleteLesson;
    }

    public Integer getPendingStepStatusChange() {
        return this.pendingStepStatusChange;
    }

    public void setPendingStepStatusChange(Integer pendingStepStatusChange) {
        this.pendingStepStatusChange = pendingStepStatusChange;
    }

    public StepStatus getPendingStepStatus() {
        return this.pendingStepStatus;
    }

    public void setPendingStepStatus(StepStatus pendingStepStatus) {
        this.pendingStepStatus = pendingStepStatus;
    }

    public UUID getPendingStudentNote() {
        return this.pendingStudentNote;
    }

    public void setPendingStudentNote(UUID pendingStudentNote) {
        this.pendingStudentNote = pendingStudentNote;
    }

    public GameMode getOriginalStudentGamemode() {
        return this.originalStudentGamemode;
    }

    public void setOriginalStudentGamemode(GameMode originalStudentGamemode) {
        this.originalStudentGamemode = originalStudentGamemode;
    }

    public int getReminderTickCounter() {
        return this.reminderTickCounter;
    }

    public void setReminderTickCounter(int reminderTickCounter) {
        this.reminderTickCounter = reminderTickCounter;
    }

    public void incrementReminderTickCounter() {
        ++this.reminderTickCounter;
    }

    public void clearPendingData() {
        this.pendingNoteAction = null;
        this.pendingCompleteLesson = null;
        this.pendingStepStatusChange = null;
        this.pendingStepStatus = null;
        this.pendingStudentNote = null;
    }

    public boolean hasPendingData() {
        return this.pendingNoteAction != null 
            || (this.pendingCompleteLesson != null && this.pendingCompleteLesson) 
            || this.pendingStepStatusChange != null 
            || this.pendingStudentNote != null;
    }

    public boolean isCircleSavePositions() {
        return this.circleSavePositions;
    }

    public void setCircleSavePositions(boolean circleSavePositions) {
        this.circleSavePositions = circleSavePositions;
    }

    public boolean isTimerDisplayEnabled() {
        return this.timerDisplayEnabled;
    }

    public void setTimerDisplayEnabled(boolean timerDisplayEnabled) {
        this.timerDisplayEnabled = timerDisplayEnabled;
    }

    public String getLessonGroupId() {
        return this.lessonGroupId;
    }

    public void setLessonGroupId(String lessonGroupId) {
        this.lessonGroupId = lessonGroupId;
    }

    public boolean isNametagsHidden() {
        return this.nametagsHidden;
    }

    public void setNametagsHidden(boolean nametagsHidden) {
        this.nametagsHidden = nametagsHidden;
    }

    public QuestionArenaState getQuestionArenaState() {
        return this.questionArenaState;
    }

    public void setQuestionArenaState(QuestionArenaState questionArenaState) {
        this.questionArenaState = questionArenaState;
    }

    public boolean hasActiveQuestionArena() {
        return this.questionArenaState != null;
    }

    public OptionsArenaState getOptionsArenaState() {
        return this.optionsArenaState;
    }

    public void setOptionsArenaState(OptionsArenaState optionsArenaState) {
        this.optionsArenaState = optionsArenaState;
    }

    public boolean hasActiveOptionsArena() {
        return this.optionsArenaState != null;
    }
}

