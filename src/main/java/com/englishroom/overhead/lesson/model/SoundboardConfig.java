package com.englishroom.overhead.lesson.model;

import java.util.List;

public final class SoundboardConfig {
    private String title;
    private Integer rows;
    private List<SoundboardSound> sounds;

    public String getTitle() {
        return this.title;
    }

    public int getRowsOrDefault(int defaultRows) {
        if (this.rows == null) {
            return defaultRows;
        }
        int r = this.rows.intValue();
        if (r < 1) {
            return 1;
        }
        if (r > 6) {
            return 6;
        }
        return r;
    }

    public List<SoundboardSound> getSounds() {
        return this.sounds;
    }
}

