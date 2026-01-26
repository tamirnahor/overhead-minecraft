package com.englishroom.overhead.lesson.model;

import com.google.gson.annotations.SerializedName;
import java.util.Collections;
import java.util.List;

public final class LessonGuiLesson {
    @SerializedName("id")
    private String id;

    @SerializedName("command_gui")
    private List<LessonGuiCommand> commandGui;

    public String getId() {
        return this.id;
    }

    public List<LessonGuiCommand> getCommandGui() {
        return this.commandGui == null ? Collections.emptyList() : Collections.unmodifiableList(this.commandGui);
    }
}

