package com.englishroom.overhead.lesson.repository;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.englishroom.overhead.lesson.model.Lesson;
import com.englishroom.overhead.lesson.model.LessonCatalog;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileAttribute;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.stream.Collectors;
import org.bukkit.plugin.Plugin;

public final class LessonRepository {
    private static final String DEFAULT_RESOURCE = "lessons/lessons.json";
    private final Plugin plugin;
    private final Gson gson;
    private final Map<Integer, Lesson> lessonsById = new ConcurrentHashMap<Integer, Lesson>();

    public LessonRepository(Plugin plugin) {
        this.plugin = plugin;
        this.gson = new GsonBuilder().create();
    }

    public void load() {
        // Use synchronous loading during plugin enable to avoid deadlock
        // The async version with .join() can deadlock because the main thread
        // blocks while the Bukkit scheduler may not run tasks during onEnable()
        this.loadSync();
    }

    public int loadSync() {
        Path lessonsPath = this.ensureLessonsFile();
        if (lessonsPath == null) {
            this.plugin.getLogger().severe("Failed to ensure lessons file exists");
            return 0;
        }

        this.plugin.getLogger().info("Loading lessons from: " + lessonsPath.toAbsolutePath());

        return this.loadFromFile(lessonsPath);
    }

    public CompletableFuture<Integer> loadAsync() {
        Path lessonsPath = this.ensureLessonsFile();
        if (lessonsPath == null) {
            return CompletableFuture.completedFuture(0);
        }
        return CompletableFuture.supplyAsync(() -> this.loadFromFile(lessonsPath), runnable -> this.plugin.getServer().getScheduler().runTaskAsynchronously(this.plugin, runnable));
    }

    public Optional<Lesson> findById(int id) {
        return Optional.ofNullable(this.lessonsById.get(id));
    }

    public List<Lesson> findAll() {
        return Collections.unmodifiableList(this.lessonsById.values().stream().sorted((a, b) -> Integer.compare(a.getId(), b.getId())).collect(Collectors.toList()));
    }

    private Path ensureLessonsFile() {
        try {
            Path dataPath = this.plugin.getDataFolder().toPath().resolve(DEFAULT_RESOURCE);
            this.plugin.getLogger().info("Data folder: " + this.plugin.getDataFolder().toPath());
            this.plugin.getLogger().info("Lessons file path: " + dataPath);
            Files.createDirectories(dataPath.getParent(), new FileAttribute[0]);
            if (Files.exists(dataPath, new LinkOption[0])) {
                this.plugin.getLogger().info("Lessons file already exists");
                return dataPath;
            }
            this.plugin.getLogger().info("Lessons file does not exist, copying from resources...");
            try (InputStream resource = this.plugin.getResource(DEFAULT_RESOURCE);){
                if (resource == null) {
                    this.plugin.getLogger().warning("Default lessons.json resource missing. Please place lessons/lessons.json in the plugin data folder.");
                    return null;
                }
                this.plugin.getLogger().info("Resource found, saving to data folder...");
            }
            this.plugin.saveResource(DEFAULT_RESOURCE, false);
            this.plugin.getLogger().info("Saved lessons.json to data folder");
            return dataPath;
        }
        catch (Exception ex) {
            this.plugin.getLogger().log(Level.SEVERE, "Failed preparing lessons.json in data folder", ex);
            return null;
        }
    }

    private int loadFromFile(Path lessonsPath) {
        this.lessonsById.clear();
        try (InputStreamReader reader = new InputStreamReader(Files.newInputStream(lessonsPath, new OpenOption[0]), StandardCharsets.UTF_8);){
            this.plugin.getLogger().info("Parsing lessons.json with Gson...");
            LessonCatalog catalog = this.gson.fromJson((Reader)reader, LessonCatalog.class);
            if (catalog == null) {
                this.plugin.getLogger().severe("Gson returned null catalog");
                return 0;
            }
            List<Lesson> lessons = catalog.getLessons();
            this.plugin.getLogger().info("Parsed catalog with " + lessons.size() + " lessons");
            if (lessons.isEmpty()) {
                this.plugin.getLogger().warning("lessons.json loaded but contains no lessons");
                return 0;
            }
            for (Lesson lesson : lessons) {
                this.lessonsById.put(lesson.getId(), lesson);
                this.plugin.getLogger().info("Loaded lesson: " + lesson.getId() + " - " + lesson.getName());
            }
            this.plugin.getLogger().info("Loaded " + this.lessonsById.size() + " lessons from " + lessonsPath.toAbsolutePath());
            return this.lessonsById.size();
        }
        catch (JsonParseException ex) {
            this.plugin.getLogger().log(Level.SEVERE, "Failed parsing lessons.json", ex);
            return 0;
        }
        catch (Exception ex) {
            this.plugin.getLogger().log(Level.SEVERE, "Failed loading lessons.json", ex);
        }
        return 0;
    }
}

