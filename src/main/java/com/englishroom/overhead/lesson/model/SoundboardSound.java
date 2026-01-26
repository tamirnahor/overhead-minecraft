package com.englishroom.overhead.lesson.model;

import java.util.List;

public final class SoundboardSound {
    private String id;
    private String name;
    private String sound;
    private String icon;
    private Integer slot;
    private Float volume;
    private Float pitch;
    private List<String> lore;

    public String getId() {
        return this.id;
    }

    public String getName() {
        return this.name;
    }

    public String getSound() {
        return this.sound;
    }

    public String getIcon() {
        return this.icon;
    }

    public Integer getSlot() {
        return this.slot;
    }

    public float getVolumeOrDefault(float defaultVolume) {
        if (this.volume == null) {
            return defaultVolume;
        }
        float v = this.volume.floatValue();
        if (v < 0.0f) {
            return defaultVolume;
        }
        return v;
    }

    public float getPitchOrDefault(float defaultPitch) {
        if (this.pitch == null) {
            return defaultPitch;
        }
        float p = this.pitch.floatValue();
        if (p <= 0.0f) {
            return defaultPitch;
        }
        return p;
    }

    public List<String> getLore() {
        return this.lore;
    }
}

