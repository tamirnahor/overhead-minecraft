package com.englishroom.overhead.lesson.service;

import java.util.Optional;

public enum MacroType {
    ZOMBIE_APOCALYPSE("zombie apocalypse"),
    COW_APOCALYPSE("cow apocalypse"),
    CHICKEN_APOCALYPSE("chicken apocalypse"),
    SKELETON_APOCALYPSE("skeleton apocalypse"),
    CREEPER_APOCALYPSE("creeper apocalypse"),
    PIG_APOCALYPSE("pig apocalypse"),
    PILLAGER_APOCALYPSE("pillager apocalypse"),
    SILVERFISH_APOCALYPSE("silverfish apocalypse"),
    VILLAGER_APOCALYPSE("villager apocalypse"),
    GHAST_APOCALYPSE("ghast apocalypse"),
    BLAZE_APOCALYPSE("blaze apocalypse"),
    ENDERMAN_APOCALYPSE("enderman apocalypse"),
    NIGHT("night"),
    DAY("day"),
    RAIN("rain"),
    NEXT_STUDENT("next student"),
    CIRCLE_OF_KNIGHTS("circle of knights"),
    CONFETTI("confetti"),
    TELEPORT_TO_PARKOUR("teleport to parkour"),
    TRAINING_MAP("training map"),
    CLEAR("clear"),
    TELEPORT_TO_TEACHER("teleport to teacher"),
    TOGGLE_TEACHER_GAMEMODE("toggle teacher gamemode"),
    TOGGLE_STUDENTS_GAMEMODE("toggle students gamemode");

    private final String commandString;

    MacroType(String commandString) {
        this.commandString = commandString;
    }

    public String getCommandString() {
        return this.commandString;
    }

    public static Optional<MacroType> fromString(String input) {
        if (input == null || input.trim().isEmpty()) {
            return Optional.empty();
        }
        String normalized = input.toLowerCase().trim();
        for (MacroType type : MacroType.values()) {
            if (type.commandString.equals(normalized)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }

    public static String[] getAllCommands() {
        MacroType[] values = MacroType.values();
        String[] commands = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            commands[i] = values[i].commandString;
        }
        return commands;
    }
}

