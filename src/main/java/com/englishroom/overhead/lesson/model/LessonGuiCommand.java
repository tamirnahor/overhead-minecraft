package com.englishroom.overhead.lesson.model;

import com.google.gson.annotations.SerializedName;
import java.util.Collections;
import java.util.List;

public final class LessonGuiCommand {
    @SerializedName("name")
    private String name;

    @SerializedName("commands")
    private List<String> commands;

    @SerializedName("icon")
    private String icon;

    public String getName() {
        return this.name;
    }

    public List<String> getCommands() {
        return this.commands == null ? Collections.emptyList() : Collections.unmodifiableList(this.commands);
    }

    public String getIcon() {
        return this.icon;
    }
}

