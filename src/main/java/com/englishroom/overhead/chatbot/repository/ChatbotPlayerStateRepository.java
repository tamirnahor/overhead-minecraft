package com.englishroom.overhead.chatbot.repository;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Repository for storing player chatbot states (completed, frozen).
 * Each player has a separate YAML file in plugins/OverheadCursor/chatbot_states/
 */
public class ChatbotPlayerStateRepository {
    private static final String STATES_FOLDER = "chatbot_states";
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final ZoneId IST_ZONE = ZoneId.of("Asia/Jerusalem");
    private static final int RESET_HOUR = 6; // 6am IST

    private final Plugin plugin;
    private final Logger logger;
    private final File statesFolder;

    // Cache: playerId -> chatId -> completion date (as string)
    private final Map<UUID, Map<String, String>> completedCache = new ConcurrentHashMap<>();
    // Cache: playerId -> chatId -> freeze date (as string)
    private final Map<UUID, Map<String, String>> frozenCache = new ConcurrentHashMap<>();

    public ChatbotPlayerStateRepository(Plugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.statesFolder = new File(plugin.getDataFolder(), STATES_FOLDER);
    }

    /**
     * Initialize the repository.
     */
    public void load() {
        if (!statesFolder.exists()) {
            statesFolder.mkdirs();
        }
    }

    /**
     * Get the current date in IST timezone, considering 6am reset.
     * Before 6am, returns the previous day's date.
     */
    private LocalDate getCurrentResetDate() {
        ZonedDateTime now = ZonedDateTime.now(IST_ZONE);
        if (now.getHour() < RESET_HOUR) {
            return now.toLocalDate().minusDays(1);
        }
        return now.toLocalDate();
    }

    /**
     * Check if a date string represents today (considering 6am reset).
     */
    private boolean isToday(String dateStr) {
        if (dateStr == null || dateStr.isEmpty()) {
            return false;
        }
        try {
            LocalDate storedDate = LocalDate.parse(dateStr, DATE_FORMAT);
            LocalDate resetDate = getCurrentResetDate();
            return storedDate.equals(resetDate);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Load player state from file into cache.
     */
    private void ensurePlayerLoaded(UUID playerId) {
        if (completedCache.containsKey(playerId)) {
            return; // Already loaded
        }

        File playerFile = getPlayerFile(playerId);
        if (!playerFile.exists()) {
            completedCache.put(playerId, new ConcurrentHashMap<>());
            frozenCache.put(playerId, new ConcurrentHashMap<>());
            return;
        }

        try {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(playerFile);

            // Load completed
            Map<String, String> completed = new ConcurrentHashMap<>();
            ConfigurationSection completedSection = yaml.getConfigurationSection("completed");
            if (completedSection != null) {
                for (String chatId : completedSection.getKeys(false)) {
                    String date = completedSection.getString(chatId);
                    if (isToday(date)) {
                        completed.put(chatId, date);
                    }
                }
            }
            completedCache.put(playerId, completed);

            // Load frozen
            Map<String, String> frozen = new ConcurrentHashMap<>();
            ConfigurationSection frozenSection = yaml.getConfigurationSection("frozen");
            if (frozenSection != null) {
                for (String chatId : frozenSection.getKeys(false)) {
                    String date = frozenSection.getString(chatId);
                    if (isToday(date)) {
                        frozen.put(chatId, date);
                    }
                }
            }
            frozenCache.put(playerId, frozen);

        } catch (Exception e) {
            logger.warning("Failed to load player state for " + playerId + ": " + e.getMessage());
            completedCache.put(playerId, new ConcurrentHashMap<>());
            frozenCache.put(playerId, new ConcurrentHashMap<>());
        }
    }

    /**
     * Save player state to file.
     */
    private void savePlayerState(UUID playerId) {
        File playerFile = getPlayerFile(playerId);

        try {
            YamlConfiguration yaml = new YamlConfiguration();

            // Save completed
            Map<String, String> completed = completedCache.get(playerId);
            if (completed != null) {
                for (Map.Entry<String, String> entry : completed.entrySet()) {
                    yaml.set("completed." + entry.getKey(), entry.getValue());
                }
            }

            // Save frozen
            Map<String, String> frozen = frozenCache.get(playerId);
            if (frozen != null) {
                for (Map.Entry<String, String> entry : frozen.entrySet()) {
                    yaml.set("frozen." + entry.getKey(), entry.getValue());
                }
            }

            yaml.save(playerFile);
        } catch (IOException e) {
            logger.warning("Failed to save player state for " + playerId + ": " + e.getMessage());
        }
    }

    private File getPlayerFile(UUID playerId) {
        return new File(statesFolder, playerId.toString() + ".yml");
    }

    /**
     * Check if a player has completed a chatbot today.
     */
    public boolean hasCompletedToday(UUID playerId, String chatId) {
        ensurePlayerLoaded(playerId);
        Map<String, String> completed = completedCache.get(playerId);
        if (completed == null) {
            return false;
        }
        String date = completed.get(chatId);
        return isToday(date);
    }

    /**
     * Check if a player is frozen for a chatbot today.
     */
    public boolean isFrozenToday(UUID playerId, String chatId) {
        ensurePlayerLoaded(playerId);
        Map<String, String> frozen = frozenCache.get(playerId);
        if (frozen == null) {
            return false;
        }
        String date = frozen.get(chatId);
        return isToday(date);
    }

    /**
     * Check if a player can attempt a chatbot (not completed and not frozen today).
     */
    public boolean canAttempt(UUID playerId, String chatId) {
        return !hasCompletedToday(playerId, chatId) && !isFrozenToday(playerId, chatId);
    }

    /**
     * Mark a chatbot as completed for a player today.
     */
    public void markCompleted(UUID playerId, String chatId) {
        ensurePlayerLoaded(playerId);
        String today = getCurrentResetDate().format(DATE_FORMAT);
        completedCache.get(playerId).put(chatId, today);
        // Remove from frozen if it was there
        frozenCache.get(playerId).remove(chatId);
        savePlayerState(playerId);
    }

    /**
     * Mark a chatbot as frozen for a player today.
     */
    public void markFrozen(UUID playerId, String chatId) {
        ensurePlayerLoaded(playerId);
        String today = getCurrentResetDate().format(DATE_FORMAT);
        frozenCache.get(playerId).put(chatId, today);
        savePlayerState(playerId);
    }

    /**
     * Release a chatbot restriction for a player (remove both completed and frozen).
     */
    public void releaseRestriction(UUID playerId, String chatId) {
        ensurePlayerLoaded(playerId);
        completedCache.get(playerId).remove(chatId);
        frozenCache.get(playerId).remove(chatId);
        savePlayerState(playerId);
    }

    /**
     * Clear all restrictions for a player (used for testing or admin override).
     */
    public void clearAllRestrictions(UUID playerId) {
        completedCache.put(playerId, new ConcurrentHashMap<>());
        frozenCache.put(playerId, new ConcurrentHashMap<>());
        File playerFile = getPlayerFile(playerId);
        if (playerFile.exists()) {
            playerFile.delete();
        }
    }

    /**
     * Get list of completed chatbots for a player today.
     */
    public List<String> getCompletedToday(UUID playerId) {
        ensurePlayerLoaded(playerId);
        List<String> result = new ArrayList<>();
        Map<String, String> completed = completedCache.get(playerId);
        if (completed != null) {
            for (Map.Entry<String, String> entry : completed.entrySet()) {
                if (isToday(entry.getValue())) {
                    result.add(entry.getKey());
                }
            }
        }
        return result;
    }

    /**
     * Get list of frozen chatbots for a player today.
     */
    public List<String> getFrozenToday(UUID playerId) {
        ensurePlayerLoaded(playerId);
        List<String> result = new ArrayList<>();
        Map<String, String> frozen = frozenCache.get(playerId);
        if (frozen != null) {
            for (Map.Entry<String, String> entry : frozen.entrySet()) {
                if (isToday(entry.getValue())) {
                    result.add(entry.getKey());
                }
            }
        }
        return result;
    }

    /**
     * Clear cache for a player (e.g., on logout).
     */
    public void unloadPlayer(UUID playerId) {
        completedCache.remove(playerId);
        frozenCache.remove(playerId);
    }

    /**
     * Perform daily cleanup - clear old entries from cache.
     * This is called by a scheduled task.
     */
    public void performDailyCleanup() {
        // Clear cache - states will be re-evaluated on next load
        completedCache.clear();
        frozenCache.clear();
        logger.info("Performed chatbot state daily cleanup");
    }
}

