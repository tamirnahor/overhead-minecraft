package com.englishroom.overhead.npcevent.model;

import java.util.Map;

/**
 * Represents a question with answer zones for the question phase.
 */
public class NPCEventQuestion {
    
    /**
     * Represents an answer option (correct or wrong).
     */
    public static class Answer {
        private final String zoneMaterial;      // GREEN_WOOL, RED_WOOL, etc.
        private final String text;              // Display text for this answer
        private final String rewardItem;        // Item to give if this is correct answer
        private final Map<String, Integer> rewardEnchantments;
        private final String[] extraItems;      // Additional items (e.g., "ARROW:64")
        private final int penaltyDamage;        // Hearts of damage if wrong (multiplied by 2 for health)
        private final String penaltyMessage;    // Message to show if wrong
        
        public Answer(
                String zoneMaterial, String text,
                String rewardItem, Map<String, Integer> rewardEnchantments, String[] extraItems,
                int penaltyDamage, String penaltyMessage
        ) {
            this.zoneMaterial = zoneMaterial;
            this.text = text;
            this.rewardItem = rewardItem;
            this.rewardEnchantments = rewardEnchantments;
            this.extraItems = extraItems;
            this.penaltyDamage = penaltyDamage;
            this.penaltyMessage = penaltyMessage;
        }
        
        public String getZoneMaterial() { return zoneMaterial; }
        public String getText() { return text; }
        public String getRewardItem() { return rewardItem; }
        public Map<String, Integer> getRewardEnchantments() { return rewardEnchantments; }
        public String[] getExtraItems() { return extraItems; }
        public int getPenaltyDamage() { return penaltyDamage; }
        public String getPenaltyMessage() { return penaltyMessage; }
        
        public boolean hasReward() {
            return rewardItem != null && !rewardItem.isEmpty();
        }
        
        public boolean hasPenalty() {
            return penaltyDamage > 0;
        }
    }
    
    private final Answer correctAnswer;
    private final Answer wrongAnswer;
    
    public NPCEventQuestion(Answer correctAnswer, Answer wrongAnswer) {
        this.correctAnswer = correctAnswer;
        this.wrongAnswer = wrongAnswer;
    }
    
    public Answer getCorrectAnswer() { return correctAnswer; }
    public Answer getWrongAnswer() { return wrongAnswer; }
    
    /**
     * Check if the given material matches the correct answer zone.
     */
    public boolean isCorrectZone(String materialName) {
        return correctAnswer != null && 
               correctAnswer.getZoneMaterial() != null &&
               correctAnswer.getZoneMaterial().equalsIgnoreCase(materialName);
    }
    
    /**
     * Check if the given material matches the wrong answer zone.
     */
    public boolean isWrongZone(String materialName) {
        return wrongAnswer != null && 
               wrongAnswer.getZoneMaterial() != null &&
               wrongAnswer.getZoneMaterial().equalsIgnoreCase(materialName);
    }
    
    /**
     * Builder for creating questions.
     */
    public static class Builder {
        private Answer correctAnswer;
        private Answer wrongAnswer;
        
        public Builder correctAnswer(Answer answer) { this.correctAnswer = answer; return this; }
        public Builder wrongAnswer(Answer answer) { this.wrongAnswer = answer; return this; }
        
        public NPCEventQuestion build() {
            return new NPCEventQuestion(correctAnswer, wrongAnswer);
        }
    }
    
    /**
     * Builder for creating answers.
     */
    public static class AnswerBuilder {
        private String zoneMaterial;
        private String text;
        private String rewardItem;
        private Map<String, Integer> rewardEnchantments;
        private String[] extraItems;
        private int penaltyDamage = 0;
        private String penaltyMessage;
        
        public AnswerBuilder zoneMaterial(String material) { this.zoneMaterial = material; return this; }
        public AnswerBuilder text(String text) { this.text = text; return this; }
        public AnswerBuilder rewardItem(String item) { this.rewardItem = item; return this; }
        public AnswerBuilder rewardEnchantments(Map<String, Integer> enchants) { this.rewardEnchantments = enchants; return this; }
        public AnswerBuilder extraItems(String[] items) { this.extraItems = items; return this; }
        public AnswerBuilder penaltyDamage(int damage) { this.penaltyDamage = damage; return this; }
        public AnswerBuilder penaltyMessage(String message) { this.penaltyMessage = message; return this; }
        
        public Answer build() {
            return new Answer(zoneMaterial, text, rewardItem, rewardEnchantments, extraItems, penaltyDamage, penaltyMessage);
        }
    }
}

