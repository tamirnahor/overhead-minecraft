package com.englishroom.overhead.lesson.repository;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.englishroom.overhead.lesson.model.SoundboardConfig;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.bukkit.plugin.Plugin;

public final class SoundboardRepository {
    private static final String DEFAULT_PATH = "lessons/Soundboard.json";

    private final Plugin plugin;
    private final String path;
    private final Gson gson;
    private SoundboardConfig config;

    public SoundboardRepository(Plugin plugin) {
        this(plugin, DEFAULT_PATH);
    }

    public SoundboardRepository(Plugin plugin, String path) {
        this.plugin = plugin;
        this.path = path;
        this.gson = new GsonBuilder().create();
    }

    public void load() {
        try {
            InputStream is = this.plugin.getResource(this.path);
            if (is == null) {
                this.plugin.getLogger().warning("Soundboard config not found in resources: " + this.path);
                this.config = null;
                return;
            }

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                this.config = this.gson.fromJson(reader, SoundboardConfig.class);
            }
        }
        catch (Exception e) {
            this.plugin.getLogger().severe("Failed to load soundboard config: " + this.path + " (" + e.getMessage() + ")");
            e.printStackTrace();
            this.config = null;
        }
    }

    public SoundboardConfig getConfig() {
        return this.config;
    }
}

