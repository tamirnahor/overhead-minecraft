package com.englishroom.overhead.lesson.model;

import com.google.gson.annotations.SerializedName;

public final class MapLocation {
    @SerializedName("name")
    private String name;

    @SerializedName("location")
    private String location; // format: x, y, z, pitch, yaw

    @SerializedName("Icon")
    private String icon;

    public String getName() {
        return this.name;
    }

    public String getLocation() {
        return this.location;
    }

    public String getIcon() {
        return this.icon;
    }
}

