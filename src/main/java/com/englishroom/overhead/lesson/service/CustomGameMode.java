package com.englishroom.overhead.lesson.service;

import org.bukkit.GameMode;

public enum CustomGameMode {
    SURVIVAL("שרידות"),
    CREATIVE("יצירתי"),
    ADVENTURE("הרפתקה");

    private final String displayName;

    CustomGameMode(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public GameMode toBukkitGameMode() {
        return switch (this) {
            case SURVIVAL -> GameMode.SURVIVAL;
            case CREATIVE -> GameMode.CREATIVE;
            case ADVENTURE -> GameMode.ADVENTURE;
        };
    }

    public static CustomGameMode fromBukkitGameMode(GameMode bukkitMode) {
        return switch (bukkitMode) {
            case SURVIVAL -> SURVIVAL;
            case CREATIVE -> CREATIVE;
            case ADVENTURE -> ADVENTURE;
            default -> ADVENTURE;
        };
    }
}

