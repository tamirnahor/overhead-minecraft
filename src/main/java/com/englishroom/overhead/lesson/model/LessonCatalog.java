package com.englishroom.overhead.lesson.model;

import com.google.gson.annotations.SerializedName;
import java.util.Collections;
import java.util.List;

public final class LessonCatalog {
    @SerializedName(value="Lessons")
    private List<Lesson> lessons;

    public List<Lesson> getLessons() {
        return this.lessons == null ? Collections.emptyList() : Collections.unmodifiableList(this.lessons);
    }
}

