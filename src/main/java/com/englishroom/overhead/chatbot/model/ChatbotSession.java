package com.englishroom.overhead.chatbot.model;

import java.util.UUID;

/**
 * Represents an active chatbot session for a player.
 * Tracks the conversation state, retries, and selected answer.
 */
public class ChatbotSession {
    private final UUID playerId;
    private final String chatId;
    private String conversationId;
    private String pickedAnswerId;
    private String pickedAnswerLabel;
    private int retriesRemaining;
    private boolean awaitingChatResponse;
    private long createdAt;

    public ChatbotSession(UUID playerId, String chatId, int maxRetries) {
        this.playerId = playerId;
        this.chatId = chatId;
        this.retriesRemaining = maxRetries;
        this.awaitingChatResponse = false;
        this.createdAt = System.currentTimeMillis();
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public String getChatId() {
        return chatId;
    }

    public String getConversationId() {
        return conversationId;
    }

    public void setConversationId(String conversationId) {
        this.conversationId = conversationId;
    }

    public String getPickedAnswerId() {
        return pickedAnswerId;
    }

    public void setPickedAnswerId(String pickedAnswerId) {
        this.pickedAnswerId = pickedAnswerId;
    }

    public String getPickedAnswerLabel() {
        return pickedAnswerLabel;
    }

    public void setPickedAnswerLabel(String pickedAnswerLabel) {
        this.pickedAnswerLabel = pickedAnswerLabel;
    }

    public int getRetriesRemaining() {
        return retriesRemaining;
    }

    public void decrementRetries() {
        if (retriesRemaining > 0) {
            retriesRemaining--;
        }
    }

    public boolean hasRetriesRemaining() {
        return retriesRemaining > 0;
    }

    public boolean isAwaitingChatResponse() {
        return awaitingChatResponse;
    }

    public void setAwaitingChatResponse(boolean awaitingChatResponse) {
        this.awaitingChatResponse = awaitingChatResponse;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    /**
     * Check if this is the first message (no conversation ID yet).
     */
    public boolean isFirstMessage() {
        return conversationId == null || conversationId.isEmpty();
    }
}

