package com.englishroom.overhead.lesson.repository;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.englishroom.overhead.lesson.model.MapLocation;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileAttribute;
import java.util.Collections;
import java.util.List;
import java.util.logging.Level;
import org.bukkit.plugin.Plugin;

public final class MapLocationsRepository {
    private static final String DEFAULT_RESOURCE = "lessons/Locations.json";
    private final Plugin plugin;
    private final Gson gson;
    private List<MapLocation> locations = Collections.emptyList();

    public MapLocationsRepository(Plugin plugin) {
        this.plugin = plugin;
        this.gson = new GsonBuilder().create();
    }

    public void load() {
        Path path = this.ensureFile();
        if (path == null) {
            this.locations = Collections.emptyList();
            return;
        }
        this.loadFromFile(path);
    }

    private Path ensureFile() {
        try {
            Path dataPath = this.plugin.getDataFolder().toPath().resolve(DEFAULT_RESOURCE);
            Files.createDirectories(dataPath.getParent(), new FileAttribute[0]);
            if (!Files.exists(dataPath, new LinkOption[0])) {
                this.plugin.getLogger().info("Locations.json does not exist, copying from resources...");
                this.plugin.saveResource(DEFAULT_RESOURCE, false);
                this.plugin.getLogger().info("Saved Locations.json to data folder");
            }
            return dataPath;
        } catch (Exception ex) {
            this.plugin.getLogger().log(Level.SEVERE, "Failed preparing Locations.json in data folder", ex);
            return null;
        }
    }

    private void loadFromFile(Path path) {
        try (InputStreamReader reader = new InputStreamReader(Files.newInputStream(path, new OpenOption[0]), StandardCharsets.UTF_8)) {
            Type type = new TypeToken<List<MapLocation>>(){}.getType();
            List<MapLocation> parsed = this.gson.fromJson((Reader)reader, type);
            if (parsed == null) {
                this.plugin.getLogger().severe("Gson returned null locations for Locations.json");
                this.locations = Collections.emptyList();
            } else {
                this.locations = Collections.unmodifiableList(parsed);
                this.plugin.getLogger().info("Loaded " + this.locations.size() + " locations from Locations.json");
            }
        } catch (JsonParseException | IOException ex) {
            this.plugin.getLogger().log(Level.SEVERE, "Failed to load Locations.json", ex);
            this.locations = Collections.emptyList();
        }
    }

    public List<MapLocation> getLocations() {
        return this.locations;
    }

    public MapLocation findByName(String name) {
        if (name == null) {
            return null;
        }
        for (MapLocation loc : this.locations) {
            if (name.equalsIgnoreCase(loc.getName())) {
                return loc;
            }
        }
        return null;
    }
}

