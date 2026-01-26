package com.englishroom.overhead.lesson.repository;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.englishroom.overhead.lesson.model.ExternalComms;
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

public final class ExternalCommsRepository {
    private final Plugin plugin;
    private final Gson gson;
    private final String resourcePath;
    private ExternalComms externalComms;

    public ExternalCommsRepository(Plugin plugin) {
        this(plugin, "lessons/ExternalComms.json");
    }

    public ExternalCommsRepository(Plugin plugin, String resourcePath) {
        this.plugin = plugin;
        this.gson = new GsonBuilder().create();
        this.resourcePath = resourcePath;
    }

    public void load() {
        Path externalCommsPath = this.ensureExternalCommsFile();
        if (externalCommsPath == null) {
            this.externalComms = new ExternalComms();
            return;
        }

        this.loadFromFile(externalCommsPath);
    }

    private Path ensureExternalCommsFile() {
        try {
            Path dataPath = this.plugin.getDataFolder().toPath().resolve(this.resourcePath);

            this.plugin.getLogger().info("ExternalComms file path (" + this.resourcePath + "): " + dataPath);
            Files.createDirectories(dataPath.getParent(), new FileAttribute[0]);

            if (!Files.exists(dataPath, new LinkOption[0])) {
                this.plugin.getLogger().info(this.resourcePath + " does not exist, copying from resources...");
                this.plugin.saveResource(this.resourcePath, false);
                this.plugin.getLogger().info("Saved " + this.resourcePath + " to data folder");
            } else {
                this.plugin.getLogger().info(this.resourcePath + " already exists");
            }

            return dataPath;
        }

        catch (Exception ex) {
            this.plugin.getLogger().log(Level.SEVERE, "Failed preparing " + this.resourcePath + " in data folder", ex);
            return null;
        }
    }

    private void loadFromFile(Path externalCommsPath) {
        try (InputStreamReader reader = new InputStreamReader(Files.newInputStream(externalCommsPath, new OpenOption[0]), StandardCharsets.UTF_8);){
            this.plugin.getLogger().info("Parsing " + this.resourcePath + " with Gson...");
            this.externalComms = this.gson.fromJson((Reader)reader, ExternalComms.class);

            if (this.externalComms == null) {
                this.plugin.getLogger().severe("Gson returned null externalComms for " + this.resourcePath);
                this.externalComms = new ExternalComms();
            } else {
                this.plugin.getLogger().info("Loaded " + this.externalComms.getBatches().size() + " batches from " + this.resourcePath);
            }
        }

        catch (JsonParseException | IOException ex) {
            this.plugin.getLogger().log(Level.SEVERE, "Failed to load " + this.resourcePath, ex);
            this.externalComms = new ExternalComms();
        }
    }

    public ExternalComms getExternalComms() {
        return this.externalComms;
    }
}

