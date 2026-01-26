package com.englishroom.overhead.lesson.repository;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.englishroom.overhead.lesson.model.LessonGuiConfig;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileAttribute;
import java.util.logging.Level;
import org.bukkit.plugin.Plugin;

public final class LessonCommandsRepository {
    private final Plugin plugin;
    private final Gson gson;
    private final String resourcePath;
    private LessonGuiConfig config;

    public LessonCommandsRepository(Plugin plugin) {
        this(plugin, "lessons/lessongui.json");
    }

    public LessonCommandsRepository(Plugin plugin, String resourcePath) {
        this.plugin = plugin;
        this.gson = new GsonBuilder().create();
        this.resourcePath = resourcePath;
    }

    public void load() {
        Path path = this.ensureFile();
        if (path == null) {
            this.config = new LessonGuiConfig();
            return;
        }

        this.loadFromFile(path);
    }

    private Path ensureFile() {
        try {
            Path dataPath = this.plugin.getDataFolder().toPath().resolve(this.resourcePath);

            this.plugin.getLogger().info("LessonCommands file path (" + this.resourcePath + "): " + dataPath);
            Files.createDirectories(dataPath.getParent(), new FileAttribute[0]);

            if (!Files.exists(dataPath, new LinkOption[0])) {
                this.plugin.getLogger().info(this.resourcePath + " does not exist, copying from resources...");
                this.plugin.saveResource(this.resourcePath, false);
                this.plugin.getLogger().info("Saved " + this.resourcePath + " to data folder");
            } else {
                this.plugin.getLogger().info(this.resourcePath + " already exists");
            }

            return dataPath;
        } catch (Exception ex) {
            this.plugin.getLogger().log(Level.SEVERE, "Failed preparing " + this.resourcePath + " in data folder", ex);
            return null;
        }
    }

    private void loadFromFile(Path path) {
        try (InputStreamReader reader = new InputStreamReader(Files.newInputStream(path, new OpenOption[0]), StandardCharsets.UTF_8)) {
            this.plugin.getLogger().info("Parsing " + this.resourcePath + " with Gson...");
            this.config = this.gson.fromJson((Reader)reader, LessonGuiConfig.class);

            if (this.config == null) {
                this.plugin.getLogger().severe("Gson returned null LessonGuiConfig for " + this.resourcePath);
                this.config = new LessonGuiConfig();
            } else {
                this.plugin.getLogger().info("Loaded " + this.config.getLessons().size() + " lesson GUI entries from " + this.resourcePath);
            }
        } catch (JsonParseException | IOException ex) {
            this.plugin.getLogger().log(Level.SEVERE, "Failed to load " + this.resourcePath, ex);
            this.config = new LessonGuiConfig();
        }
    }

    public LessonGuiConfig getConfig() {
        return this.config;
    }
}

