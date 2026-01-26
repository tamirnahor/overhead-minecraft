package com.englishroom.overhead.lesson.util;

import java.time.Duration;

public final class TimeParser {
    private TimeParser() {
    }

    public static Duration parse(String text) {
        if (text == null || text.trim().isEmpty()) {
            return Duration.ZERO;
        }
        String[] parts = text.split(":");
        if (parts.length != 3) {
            return Duration.ZERO;
        }
        try {
            int hours = Integer.parseInt(parts[0]);
            int minutes = Integer.parseInt(parts[1]);
            int seconds = Integer.parseInt(parts[2]);
            return Duration.ofHours(hours).plusMinutes(minutes).plusSeconds(seconds);
        }
        catch (NumberFormatException ex) {
            return Duration.ZERO;
        }
    }
}

