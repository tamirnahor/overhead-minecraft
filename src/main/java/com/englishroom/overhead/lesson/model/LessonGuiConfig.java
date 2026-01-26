package com.englishroom.overhead.lesson.model;

import com.google.gson.annotations.SerializedName;
import java.util.Collections;
import java.util.List;

public final class LessonGuiConfig {
    @SerializedName("lessons")
    private List<LessonGuiLesson> lessons;

    public List<LessonGuiLesson> getLessons() {
        return this.lessons == null ? Collections.emptyList() : Collections.unmodifiableList(this.lessons);
    }
}

