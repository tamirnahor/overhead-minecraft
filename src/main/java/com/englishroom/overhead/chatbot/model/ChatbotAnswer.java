package com.englishroom.overhead.chatbot.model;

import org.bukkit.Material;

/**
 * Represents a single answer option in a chatbot question.
 */
public class ChatbotAnswer {
    private String answerId;
    private String label;
    private String description;
    private Material item;

    public ChatbotAnswer() {
    }

    public ChatbotAnswer(String answerId, String label, String description, Material item) {
        this.answerId = answerId;
        this.label = label;
        this.description = description;
        this.item = item;
    }

    public String getAnswerId() {
        return answerId;
    }

    public void setAnswerId(String answerId) {
        this.answerId = answerId;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Material getItem() {
        return item;
    }

    public void setItem(Material item) {
        this.item = item;
    }
}

