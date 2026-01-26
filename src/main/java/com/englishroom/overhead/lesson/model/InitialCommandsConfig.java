package com.englishroom.overhead.lesson.model;

import com.google.gson.annotations.SerializedName;
import java.util.Collections;
import java.util.List;

public final class InitialCommandsConfig {
    @SerializedName("lessons")
    private List<InitialLessonCommands> lessons;

    public List<InitialLessonCommands> getLessons() {
        return this.lessons == null ? Collections.emptyList() : Collections.unmodifiableList(this.lessons);
    }
}

