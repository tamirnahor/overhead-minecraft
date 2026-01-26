package com.englishroom.overhead.chatbot.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents a chatbot configuration loaded from a YAML file.
 * Each chatbot has a unique chat_id and contains questions with multiple choice answers.
 */
public class ChatbotConfig {
    private String chatId;
    private String chatLabel;
    private String chatDescription;
    private String chatPrompt;
    private String followUpQuestion;
    private int retryCount;
    private int cc;
    private List<ChatbotAnswer> answers;

    public ChatbotConfig() {
        this.answers = new ArrayList<>();
        this.retryCount = 2;
        this.cc = 10;
    }

    public String getChatId() {
        return chatId;
    }

    public void setChatId(String chatId) {
        this.chatId = chatId;
    }

    public String getChatLabel() {
        return chatLabel;
    }

    public void setChatLabel(String chatLabel) {
        this.chatLabel = chatLabel;
    }

    public String getChatDescription() {
        return chatDescription;
    }

    public void setChatDescription(String chatDescription) {
        this.chatDescription = chatDescription;
    }

    public String getChatPrompt() {
        return chatPrompt;
    }

    public void setChatPrompt(String chatPrompt) {
        this.chatPrompt = chatPrompt;
    }

    public String getFollowUpQuestion() {
        return followUpQuestion;
    }

    public void setFollowUpQuestion(String followUpQuestion) {
        this.followUpQuestion = followUpQuestion;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public void setRetryCount(int retryCount) {
        this.retryCount = retryCount;
    }

    public int getCc() {
        return cc;
    }

    public void setCc(int cc) {
        this.cc = cc;
    }

    public List<ChatbotAnswer> getAnswers() {
        return answers;
    }

    public void setAnswers(List<ChatbotAnswer> answers) {
        this.answers = answers;
    }

    /**
     * Find an answer by its ID.
     */
    public ChatbotAnswer findAnswerById(String answerId) {
        if (answers == null || answerId == null) {
            return null;
        }
        return answers.stream()
                .filter(a -> answerId.equals(a.getAnswerId()))
                .findFirst()
                .orElse(null);
    }

    /**
     * Find an answer by its label.
     */
    public ChatbotAnswer findAnswerByLabel(String label) {
        if (answers == null || label == null) {
            return null;
        }
        return answers.stream()
                .filter(a -> label.equals(a.getLabel()))
                .findFirst()
                .orElse(null);
    }
}

