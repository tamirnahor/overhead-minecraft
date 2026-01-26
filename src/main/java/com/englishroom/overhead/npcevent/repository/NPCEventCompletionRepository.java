package com.englishroom.overhead.npcevent.repository;

import com.englishroom.overhead.OverheadCursorPlugin;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Repository for tracking NPC Event completions.
 * Stores which players have completed which events.
 */
public class NPCEventCompletionRepository {
    
    private final OverheadCursorPlugin plugin;
    private File completionsFile;
    private FileConfiguration completionsConfig;
    
    // In-memory cache: playerUUID -> set of completed eventIds
    private final Map<UUID, Set<String>> completions = new ConcurrentHashMap<>();
    
    public NPCEventCompletionRepository(OverheadCursorPlugin plugin) {
        this.plugin = plugin;
    }
    
    /**
     * Load completions from file.
     */
    public void load() {
        completionsFile = new File(plugin.getDataFolder(), "npc_completions.yml");
        
        if (!completionsFile.exists()) {
            try {
                completionsFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().warning("Could not create npc_completions.yml: " + e.getMessage());
            }
        }
        
        completionsConfig = YamlConfiguration.loadConfiguration(completionsFile);
        completions.clear();
        
        ConfigurationSection playersSection = completionsConfig.getConfigurationSection("completions");
        if (playersSection == null) return;
        
        for (String uuidStr : playersSection.getKeys(false)) {
            try {
                UUID playerId = UUID.fromString(uuidStr);
                List<String> eventIds = playersSection.getStringList(uuidStr);
                completions.put(playerId, new HashSet<>(eventIds));
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("Invalid UUID in completions: " + uuidStr);
            }
        }
        
        plugin.getLogger().info("Loaded NPC event completions for " + completions.size() + " players.");
    }
    
    /**
     * Save completions to file.
     */
    public void save() {
        if (completionsConfig == null) return;
        
        completionsConfig.set("completions", null);
        
        for (Map.Entry<UUID, Set<String>> entry : completions.entrySet()) {
            String uuidStr = entry.getKey().toString();
            List<String> eventIds = new ArrayList<>(entry.getValue());
            completionsConfig.set("completions." + uuidStr, eventIds);
        }
        
        try {
            completionsConfig.save(completionsFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save npc_completions.yml: " + e.getMessage());
        }
    }
    
    /**
     * Record that a player completed an event.
     */
    public void recordCompletion(UUID playerId, String eventId) {
        completions.computeIfAbsent(playerId, k -> new HashSet<>()).add(eventId);
        save(); // Auto-save on completion
    }
    
    /**
     * Check if a player has completed an event.
     */
    public boolean hasCompleted(UUID playerId, String eventId) {
        Set<String> playerCompletions = completions.get(playerId);
        return playerCompletions != null && playerCompletions.contains(eventId);
    }
    
    /**
     * Get all events a player has completed.
     */
    public Set<String> getCompletedEvents(UUID playerId) {
        Set<String> playerCompletions = completions.get(playerId);
        return playerCompletions != null ? Collections.unmodifiableSet(playerCompletions) : Collections.emptySet();
    }
    
    /**
     * Get completion count for an event.
     */
    public int getEventCompletionCount(String eventId) {
        int count = 0;
        for (Set<String> playerCompletions : completions.values()) {
            if (playerCompletions.contains(eventId)) {
                count++;
            }
        }
        return count;
    }
    
    /**
     * Reset completions for a player.
     */
    public void resetPlayerCompletions(UUID playerId) {
        completions.remove(playerId);
        save();
    }
    
    /**
     * Reset completions for an event (all players).
     */
    public void resetEventCompletions(String eventId) {
        for (Set<String> playerCompletions : completions.values()) {
            playerCompletions.remove(eventId);
        }
        save();
    }
}

