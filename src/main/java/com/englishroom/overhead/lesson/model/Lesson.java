package com.englishroom.overhead.lesson.model;

import com.google.gson.annotations.SerializedName;
import java.util.Collections;
import java.util.List;

public final class Lesson {
    @SerializedName(value="Id")
    private int id;
    @SerializedName(value="Name")
    private String name;
    @SerializedName(value="minecraft_lesson_completed_number")
    private String lessonNumber;
    @SerializedName(value="minecraft_lesson_completed_title")
    private String lessonTitle;
    @SerializedName(value="minecraft_lesson_completed_power_phrase")
    private String powerPhrase;
    @SerializedName(value="minecraft_lesson_completed_tool")
    private String tool;
    @SerializedName(value="minecraft_lesson_completed_if")
    private String ifCondition;
    @SerializedName(value="minecraft_lesson_completed_then")
    private String thenAction;
    @SerializedName(value="minecraft_lesson_completed_english_words")
    private String englishWords;
    @SerializedName(value="minecraft_lesson_completed_english_sentence")
    private String englishSentence;
    @SerializedName(value="Steps")
    private List<LessonStep> steps;

    public int getId() {
        return this.id;
    }

    public String getName() {
        return this.name != null ? this.name.replace("\\n", "\n") : null;
    }

    public String getLessonNumber() {
        return this.lessonNumber;
    }

    public String getLessonTitle() {
        return this.lessonTitle != null ? this.lessonTitle.replace("\\n", "\n") : null;
    }

    public String getPowerPhrase() {
        return this.powerPhrase != null ? this.powerPhrase.replace("\\n", "\n") : null;
    }

    public String getTool() {
        return this.tool != null ? this.tool.replace("\\n", "\n") : null;
    }

    public String getIfCondition() {
        return this.ifCondition != null ? this.ifCondition.replace("\\n", "\n") : null;
    }

    public String getThenAction() {
        return this.thenAction != null ? this.thenAction.replace("\\n", "\n") : null;
    }

    public String getEnglishWords() {
        return this.englishWords != null ? this.englishWords.replace("\\n", "\n") : null;
    }

    public String getEnglishSentence() {
        return this.englishSentence != null ? this.englishSentence.replace("\\n", "\n") : null;
    }

    public List<LessonStep> getSteps() {
        return this.steps == null ? Collections.emptyList() : Collections.unmodifiableList(this.steps);
    }
}

