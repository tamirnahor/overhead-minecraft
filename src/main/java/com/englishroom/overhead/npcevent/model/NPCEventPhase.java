package com.englishroom.overhead.npcevent.model;

import java.util.List;
import java.util.Map;

/**
 * Represents a single phase within an NPC Event.
 * Phases are executed sequentially.
 */
public class NPCEventPhase {
    
    /**
     * Phase types determine how the phase is executed.
     */
    public enum PhaseType {
        DIALOGUE,       // Display titles/messages, wait for completion
        COMBAT,         // NPC attacks, timer-based or until condition met
        QUESTION,       // Answer zone question with countdown
        SPAWN_MOBS,     // Spawn hostile mobs for players to fight
        VICTORY,        // End phase with rewards and teleport
        CUSTOM          // Custom actions defined in actions list
    }
    
    /**
     * Conditions for ending combat phases.
     */
    public enum EndCondition {
        TIME_ONLY,          // Phase ends when timer expires
        ALL_CAGED_OR_TIME,  // Phase ends when all players caged OR timer expires
        ALL_DEAD,           // Phase ends when all players dead (game over)
        SURVIVE_OR_WIN,     // Survive timer OR kill all mobs
        MOBS_KILLED         // All spawned mobs must be killed
    }
    
    private final String id;
    private final PhaseType type;
    private final int durationTicks;        // 0 = wait for actions to complete
    private final EndCondition endCondition;
    private final List<NPCEventAction> actions;
    
    // Question-specific fields
    private final String questionTitle;
    private final String questionText;
    private final NPCEventQuestion question;
    private final int countdownSeconds;
    private final boolean retryOnWrong;
    private final List<String> successDialogue;
    
    // Combat-specific fields
    private final String mobType;
    private final int mobCountPerPlayer;
    
    public NPCEventPhase(
            String id, PhaseType type, int durationTicks, EndCondition endCondition,
            List<NPCEventAction> actions,
            String questionTitle, String questionText, NPCEventQuestion question,
            int countdownSeconds, boolean retryOnWrong, List<String> successDialogue,
            String mobType, int mobCountPerPlayer
    ) {
        this.id = id;
        this.type = type;
        this.durationTicks = durationTicks;
        this.endCondition = endCondition;
        this.actions = actions;
        this.questionTitle = questionTitle;
        this.questionText = questionText;
        this.question = question;
        this.countdownSeconds = countdownSeconds;
        this.retryOnWrong = retryOnWrong;
        this.successDialogue = successDialogue;
        this.mobType = mobType;
        this.mobCountPerPlayer = mobCountPerPlayer;
    }
    
    // Getters
    public String getId() { return id; }
    public PhaseType getType() { return type; }
    public int getDurationTicks() { return durationTicks; }
    public EndCondition getEndCondition() { return endCondition; }
    public List<NPCEventAction> getActions() { return actions; }
    public String getQuestionTitle() { return questionTitle; }
    public String getQuestionText() { return questionText; }
    public NPCEventQuestion getQuestion() { return question; }
    public int getCountdownSeconds() { return countdownSeconds; }
    public boolean isRetryOnWrong() { return retryOnWrong; }
    public List<String> getSuccessDialogue() { return successDialogue; }
    public String getMobType() { return mobType; }
    public int getMobCountPerPlayer() { return mobCountPerPlayer; }
    
    /**
     * Builder for creating phases from YML configuration.
     */
    public static class Builder {
        private String id;
        private PhaseType type = PhaseType.CUSTOM;
        private int durationTicks = 0;
        private EndCondition endCondition = EndCondition.TIME_ONLY;
        private List<NPCEventAction> actions = List.of();
        private String questionTitle;
        private String questionText;
        private NPCEventQuestion question;
        private int countdownSeconds = 5;
        private boolean retryOnWrong = true;
        private List<String> successDialogue = List.of();
        private String mobType;
        private int mobCountPerPlayer = 1;
        
        public Builder id(String id) { this.id = id; return this; }
        public Builder type(PhaseType type) { this.type = type; return this; }
        public Builder durationTicks(int ticks) { this.durationTicks = ticks; return this; }
        public Builder endCondition(EndCondition condition) { this.endCondition = condition; return this; }
        public Builder actions(List<NPCEventAction> actions) { this.actions = actions; return this; }
        public Builder questionTitle(String title) { this.questionTitle = title; return this; }
        public Builder questionText(String text) { this.questionText = text; return this; }
        public Builder question(NPCEventQuestion question) { this.question = question; return this; }
        public Builder countdownSeconds(int seconds) { this.countdownSeconds = seconds; return this; }
        public Builder retryOnWrong(boolean retry) { this.retryOnWrong = retry; return this; }
        public Builder successDialogue(List<String> dialogue) { this.successDialogue = dialogue; return this; }
        public Builder mobType(String type) { this.mobType = type; return this; }
        public Builder mobCountPerPlayer(int count) { this.mobCountPerPlayer = count; return this; }
        
        public NPCEventPhase build() {
            return new NPCEventPhase(
                id, type, durationTicks, endCondition, actions,
                questionTitle, questionText, question, countdownSeconds, retryOnWrong, successDialogue,
                mobType, mobCountPerPlayer
            );
        }
    }
}

