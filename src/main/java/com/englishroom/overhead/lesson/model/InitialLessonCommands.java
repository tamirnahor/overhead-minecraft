package com.englishroom.overhead.lesson.model;

import com.google.gson.annotations.SerializedName;
import java.util.Collections;
import java.util.List;

public final class InitialLessonCommands {
    @SerializedName("id")
    private String id;

    @SerializedName("initial_commands")
    private List<String> initialCommands;

    public String getId() {
        return this.id;
    }

    public List<String> getInitialCommands() {
        return this.initialCommands == null ? Collections.emptyList() : Collections.unmodifiableList(this.initialCommands);
    }
}

