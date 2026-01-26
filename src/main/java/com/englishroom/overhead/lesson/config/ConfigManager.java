package com.englishroom.overhead.lesson.config;

import java.util.HashSet;
import java.util.Set;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.Plugin;

public class ConfigManager {
    private final Plugin plugin;
    private final FileConfiguration config;

    public ConfigManager(Plugin plugin) {
        this.plugin = plugin;
        this.config = plugin.getConfig();
    }

    public boolean isKeepInventory() {
        return this.config.getBoolean("studentDefaults.keepInventory", false);
    }

    public boolean isImmediateRespawn() {
        return this.config.getBoolean("studentDefaults.immediateRespawn", false);
    }

    public Set<String> getLessonWorlds() {
        return new HashSet<String>(this.config.getStringList("studentDefaults.worlds"));
    }
}

