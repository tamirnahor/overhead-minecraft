package com.englishroom.overhead.quest;

import com.englishroom.overhead.OverheadCursorPlugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Manages quest definitions and quest instances.
 */
public class QuestManager {
    
    private final OverheadCursorPlugin plugin;
    
    // Quest definitions (loaded from quests/ folder)
    private final Map<String, QuestDefinition> questDefinitions = new HashMap<>();
    
    // Quest instances (loaded from quest_instances.yml)
    private final Map<String, QuestInstance> questInstances = new HashMap<>();
    
    // Files
    private File questsFolder;
    private File questInstancesFile;
    private FileConfiguration questInstancesConfig;
    
    public QuestManager(OverheadCursorPlugin plugin) {
        this.plugin = plugin;
    }
    
    /**
     * Initialize the quest manager.
     */
    public void initialize() {
        // Create quests folder if it doesn't exist
        questsFolder = new File(plugin.getDataFolder(), "quests");
        if (!questsFolder.exists()) {
            questsFolder.mkdirs();
            createStarterQuests();
        }
        
        // Load quest definitions
        loadQuestDefinitions();
        
        // Load quest instances
        loadQuestInstances();
        
        plugin.getLogger().info("Quest Manager initialized with " + questDefinitions.size() + " quest definitions.");
    }
    
    /**
     * Create the starter quest definition files.
     */
    private void createStarterQuests() {
        // Quest 1: Hero's Breath
        createQuestFile("heros_breath.yml", 
            "heros_breath",
            "נשימת הגיבור",
            "נשימת הגיבור - בצעו את מסלול האתגרים עכשיו!",
            "קבלה ממורה",
            20,
            "chicken_egg"
        );
        
        // Quest 2: Self Talk
        createQuestFile("self_talk.yml",
            "self_talk",
            "דיבור פנימי",
            "תרשמו בצ'אט דבר אחד טוב שאתם רוצים להגיד על עצמכם",
            "קבלה ממורה",
            5,
            "chicken_egg"
        );
        
        // Quest 3: Conversation Boundaries
        createQuestFile("conversation_boundaries.yml",
            "conversation_boundaries",
            "הצבת גבולות",
            "עליכם לענות בצורה טובה לשאלות קשות של הצ'אט",
            "קבלה ממורה",
            50,
            "chicken_egg"
        );
        
        plugin.getLogger().info("Created starter quest definition files.");
    }
    
    /**
     * Create a quest definition file.
     */
    private void createQuestFile(String fileName, String id, String name, String description, 
                                  String graduation, int coins, String item) {
        File questFile = new File(questsFolder, fileName);
        try {
            questFile.createNewFile();
            FileConfiguration config = YamlConfiguration.loadConfiguration(questFile);
            
            config.set("id", id);
            config.set("name", name);
            config.set("description", description);
            config.set("graduation", graduation);
            config.set("coins", coins);
            config.set("item", item);
            
            config.save(questFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not create quest file " + fileName + ": " + e.getMessage());
        }
    }
    
    /**
     * Load all quest definitions from the quests/ folder.
     */
    public void loadQuestDefinitions() {
        questDefinitions.clear();
        
        if (!questsFolder.exists()) {
            return;
        }
        
        File[] files = questsFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return;
        }
        
        for (File file : files) {
            try {
                FileConfiguration config = YamlConfiguration.loadConfiguration(file);
                
                String id = config.getString("id");
                String name = config.getString("name");
                String description = config.getString("description");
                String graduation = config.getString("graduation", "קבלה ממורה");
                int coins = config.getInt("coins", 0);
                String itemStr = config.getString("item", "chicken_egg");
                
                if (id == null || name == null) {
                    plugin.getLogger().warning("Invalid quest file (missing id or name): " + file.getName());
                    continue;
                }
                
                Material itemMaterial = parseMaterial(itemStr);
                
                QuestDefinition quest = new QuestDefinition(id, name, description, graduation, coins, itemMaterial);
                questDefinitions.put(id, quest);
                
            } catch (Exception e) {
                plugin.getLogger().warning("Error loading quest file " + file.getName() + ": " + e.getMessage());
            }
        }
        
        plugin.getLogger().info("Loaded " + questDefinitions.size() + " quest definitions.");
    }
    
    /**
     * Parse material from string.
     */
    private Material parseMaterial(String str) {
        if (str == null || str.isEmpty()) {
            return Material.CHICKEN_SPAWN_EGG;
        }
        
        // Try exact match first
        Material mat = Material.matchMaterial(str.toUpperCase());
        if (mat != null) {
            return mat;
        }
        
        // Handle common aliases
        switch (str.toLowerCase()) {
            case "chicken_egg":
                return Material.CHICKEN_SPAWN_EGG;
            case "egg":
                return Material.EGG;
            default:
                return Material.PAPER;
        }
    }
    
    /**
     * Load quest instances from quest_instances.yml.
     */
    public void loadQuestInstances() {
        questInstances.clear();
        
        questInstancesFile = new File(plugin.getDataFolder(), "quest_instances.yml");
        if (!questInstancesFile.exists()) {
            try {
                questInstancesFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().warning("Could not create quest_instances.yml: " + e.getMessage());
            }
        }
        
        questInstancesConfig = YamlConfiguration.loadConfiguration(questInstancesFile);
        
        ConfigurationSection instancesSection = questInstancesConfig.getConfigurationSection("instances");
        if (instancesSection == null) {
            return;
        }
        
        for (String instanceId : instancesSection.getKeys(false)) {
            try {
                String questId = instancesSection.getString(instanceId + ".quest_id");
                String playerStr = instancesSection.getString(instanceId + ".player");
                String answer = instancesSection.getString(instanceId + ".answer");
                long completedAt = instancesSection.getLong(instanceId + ".completed_at", 0);
                
                if (questId == null || playerStr == null) {
                    continue;
                }
                
                UUID playerUUID = UUID.fromString(playerStr);
                
                QuestInstance instance = new QuestInstance(instanceId, questId, playerUUID, answer, completedAt);
                questInstances.put(instanceId, instance);
                
            } catch (Exception e) {
                plugin.getLogger().warning("Error loading quest instance " + instanceId + ": " + e.getMessage());
            }
        }
        
        plugin.getLogger().info("Loaded " + questInstances.size() + " quest instances.");
    }
    
    /**
     * Save quest instances to quest_instances.yml.
     */
    public void saveQuestInstances() {
        questInstancesConfig.set("instances", null);
        
        for (QuestInstance instance : questInstances.values()) {
            String path = "instances." + instance.getInstanceId();
            questInstancesConfig.set(path + ".quest_id", instance.getQuestId());
            questInstancesConfig.set(path + ".player", instance.getPlayerUUID().toString());
            if (instance.getAnswer() != null && !instance.getAnswer().isEmpty()) {
                questInstancesConfig.set(path + ".answer", instance.getAnswer());
            }
            questInstancesConfig.set(path + ".completed_at", instance.getCompletedAt());
        }
        
        try {
            questInstancesConfig.save(questInstancesFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save quest_instances.yml: " + e.getMessage());
        }
    }
    
    /**
     * Complete a quest for a player.
     * @param player The player
     * @param questId The quest ID
     * @param answer Optional answer string
     * @return true if successful, false if quest not found
     */
    public boolean completeQuest(Player player, String questId, String answer) {
        QuestDefinition quest = questDefinitions.get(questId);
        if (quest == null) {
            return false;
        }
        
        // Generate instance ID: <epochMillis>-<x>-<y>-<z>-<rand2digits>
        Location loc = player.getLocation();
        long now = System.currentTimeMillis();
        int x = loc.getBlockX();
        int y = loc.getBlockY();
        int z = loc.getBlockZ();
        int rand = ThreadLocalRandom.current().nextInt(10, 100);
        String instanceId = now + "-" + x + "-" + y + "-" + z + "-" + rand;
        
        // Create instance
        QuestInstance instance = new QuestInstance(instanceId, questId, player.getUniqueId(), answer, now);
        questInstances.put(instanceId, instance);
        
        // Save quest instances
        saveQuestInstances();
        
        // Add to player's completed quests and add coins
        plugin.addCompletedQuest(player.getUniqueId(), instanceId);
        plugin.addCCToPlayer(player.getUniqueId(), player.getName(), quest.getCoins(), true);
        
        return true;
    }
    
    /**
     * Check if a player has completed any instance of a specific quest.
     * @param playerUUID The player's UUID
     * @param questId The quest ID to check
     * @param completedInstanceIds List of instance IDs the player has completed
     * @return true if player has completed this quest at least once
     */
    public boolean hasCompletedQuest(UUID playerUUID, String questId, List<String> completedInstanceIds) {
        if (completedInstanceIds == null || completedInstanceIds.isEmpty()) {
            return false;
        }
        
        for (String instanceId : completedInstanceIds) {
            QuestInstance instance = questInstances.get(instanceId);
            if (instance != null && instance.getQuestId().equals(questId)) {
                return true;
            }
        }
        
        return false;
    }
    
    /**
     * Get all quest definitions.
     */
    public Collection<QuestDefinition> getAllQuests() {
        return questDefinitions.values();
    }
    
    /**
     * Get a quest definition by ID.
     */
    public QuestDefinition getQuest(String questId) {
        return questDefinitions.get(questId);
    }
    
    /**
     * Get a quest instance by ID.
     */
    public QuestInstance getInstance(String instanceId) {
        return questInstances.get(instanceId);
    }
    
    /**
     * Reload all quest data.
     */
    public void reload() {
        loadQuestDefinitions();
        loadQuestInstances();
    }
}

