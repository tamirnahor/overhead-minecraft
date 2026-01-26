package com.englishroom.overhead.quest;

import java.util.UUID;

/**
 * Represents a completed quest instance.
 */
public class QuestInstance {
    
    private final String instanceId;
    private final String questId;
    private final UUID playerUUID;
    private final String answer;
    private final long completedAt;
    
    public QuestInstance(String instanceId, String questId, UUID playerUUID, String answer, long completedAt) {
        this.instanceId = instanceId;
        this.questId = questId;
        this.playerUUID = playerUUID;
        this.answer = answer;
        this.completedAt = completedAt;
    }
    
    public String getInstanceId() {
        return instanceId;
    }
    
    public String getQuestId() {
        return questId;
    }
    
    public UUID getPlayerUUID() {
        return playerUUID;
    }
    
    public String getAnswer() {
        return answer;
    }
    
    public long getCompletedAt() {
        return completedAt;
    }
    
    @Override
    public String toString() {
        return "QuestInstance{" +
                "instanceId='" + instanceId + '\'' +
                ", questId='" + questId + '\'' +
                ", playerUUID=" + playerUUID +
                ", completedAt=" + completedAt +
                '}';
    }
}

