package com.englishroom.overhead.webhook;

import com.englishroom.overhead.OverheadCursorPlugin;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * Manages external quest completions and pending rewards.
 * External quests are quests completed outside of Minecraft (via webhook).
 */
public class ExternalQuestManager {
    
    private final OverheadCursorPlugin plugin;
    
    // Pending rewards per player UUID
    // Each player can have multiple pending rewards waiting to be claimed
    private final Map<UUID, List<PendingReward>> pendingRewards = new HashMap<>();
    
    // Completed external quests per player
    // Map of player UUID -> Set of quest IDs they've completed
    private final Map<UUID, Set<String>> completedQuests = new HashMap<>();
    
    // Files
    private File pendingRewardsFile;
    private FileConfiguration pendingRewardsConfig;
    
    public ExternalQuestManager(OverheadCursorPlugin plugin) {
        this.plugin = plugin;
    }
    
    /**
     * Initialize the manager and load data.
     */
    public void initialize() {
        pendingRewardsFile = new File(plugin.getDataFolder(), "pending_rewards.yml");
        
        if (!pendingRewardsFile.exists()) {
            try {
                pendingRewardsFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().warning("[ExternalQuest] Could not create pending_rewards.yml: " + e.getMessage());
            }
        }
        
        loadPendingRewards();
        
        plugin.getLogger().info("[ExternalQuest] Loaded " + getTotalPendingRewards() + " pending rewards for " + pendingRewards.size() + " players");
    }
    
    /**
     * Add a pending reward for a player.
     * The reward will be available to claim via the Book of Courage GUI.
     */
    public void addPendingReward(UUID playerUuid, PendingReward reward) {
        pendingRewards.computeIfAbsent(playerUuid, k -> new ArrayList<>()).add(reward);
        
        // Also mark the quest as completed
        if (reward.getQuestId() != null) {
            completedQuests.computeIfAbsent(playerUuid, k -> new HashSet<>()).add(reward.getQuestId());
        }
        
        savePendingRewards();
        
        plugin.getLogger().info("[ExternalQuest] Added pending reward for " + playerUuid + 
                " (quest: " + reward.getQuestId() + ", items: " + reward.getItems().size() + ")");
    }
    
    /**
     * Get all pending rewards for a player.
     */
    public List<PendingReward> getPendingRewards(UUID playerUuid) {
        return pendingRewards.getOrDefault(playerUuid, new ArrayList<>());
    }
    
    /**
     * Check if a player has any pending rewards.
     */
    public boolean hasPendingRewards(UUID playerUuid) {
        List<PendingReward> rewards = pendingRewards.get(playerUuid);
        return rewards != null && !rewards.isEmpty();
    }
    
    /**
     * Get the count of pending rewards for a player.
     */
    public int getPendingRewardCount(UUID playerUuid) {
        List<PendingReward> rewards = pendingRewards.get(playerUuid);
        return rewards != null ? rewards.size() : 0;
    }
    
    /**
     * Remove a specific pending reward (when claimed).
     */
    public boolean removePendingReward(UUID playerUuid, String rewardId) {
        List<PendingReward> rewards = pendingRewards.get(playerUuid);
        if (rewards == null) {
            return false;
        }
        
        boolean removed = rewards.removeIf(r -> r.getRewardId().equals(rewardId));
        
        if (removed) {
            if (rewards.isEmpty()) {
                pendingRewards.remove(playerUuid);
            }
            savePendingRewards();
        }
        
        return removed;
    }
    
    /**
     * Check if a player has completed a specific external quest.
     */
    public boolean hasCompletedQuest(UUID playerUuid, String questId) {
        Set<String> completed = completedQuests.get(playerUuid);
        return completed != null && completed.contains(questId);
    }
    
    /**
     * Get all completed external quest IDs for a player.
     */
    public Set<String> getCompletedQuests(UUID playerUuid) {
        return completedQuests.getOrDefault(playerUuid, new HashSet<>());
    }
    
    /**
     * Get total count of pending rewards across all players.
     */
    public int getTotalPendingRewards() {
        return pendingRewards.values().stream().mapToInt(List::size).sum();
    }
    
    /**
     * Load pending rewards from file.
     */
    private void loadPendingRewards() {
        pendingRewards.clear();
        completedQuests.clear();
        
        pendingRewardsConfig = YamlConfiguration.loadConfiguration(pendingRewardsFile);
        
        ConfigurationSection playersSection = pendingRewardsConfig.getConfigurationSection("players");
        if (playersSection == null) {
            return;
        }
        
        for (String uuidStr : playersSection.getKeys(false)) {
            try {
                UUID playerUuid = UUID.fromString(uuidStr);
                
                // Load completed quests
                List<String> completed = playersSection.getStringList(uuidStr + ".completed_quests");
                if (!completed.isEmpty()) {
                    completedQuests.put(playerUuid, new HashSet<>(completed));
                }
                
                // Load pending rewards
                ConfigurationSection rewardsSection = playersSection.getConfigurationSection(uuidStr + ".rewards");
                if (rewardsSection == null) {
                    continue;
                }
                
                List<PendingReward> playerRewards = new ArrayList<>();
                
                for (String rewardId : rewardsSection.getKeys(false)) {
                    ConfigurationSection rewardSection = rewardsSection.getConfigurationSection(rewardId);
                    if (rewardSection == null) {
                        continue;
                    }
                    
                    String questId = rewardSection.getString("quest_id");
                    String questLabel = rewardSection.getString("quest_label");
                    String questDescription = rewardSection.getString("quest_description");
                    String questItem = rewardSection.getString("quest_item");
                    String message = rewardSection.getString("message");
                    String rewardStyle = rewardSection.getString("reward_style", "instant");
                    long createdAt = rewardSection.getLong("created_at", System.currentTimeMillis());
                    
                    // Load reward locations
                    List<String> rewardLocations = rewardSection.getStringList("reward_locations");
                    if (rewardLocations.isEmpty()) {
                        rewardLocations = null;
                    }
                    
                    // Load items
                    List<WebhookPayload.RewardItem> items = new ArrayList<>();
                    List<Map<?, ?>> itemsList = rewardSection.getMapList("items");
                    for (Map<?, ?> itemMap : itemsList) {
                        String item = (String) itemMap.get("item");
                        int amount = itemMap.get("amount") != null ? ((Number) itemMap.get("amount")).intValue() : 1;
                        String label = (String) itemMap.get("label");
                        if (item != null) {
                            items.add(new WebhookPayload.RewardItem(item, amount, label));
                        }
                    }
                    
                    PendingReward reward = new PendingReward(rewardId, questId, questLabel, questDescription, 
                                                            questItem, items, message, rewardStyle, createdAt, rewardLocations);
                    playerRewards.add(reward);
                }
                
                if (!playerRewards.isEmpty()) {
                    pendingRewards.put(playerUuid, playerRewards);
                }
                
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("[ExternalQuest] Invalid UUID in pending_rewards.yml: " + uuidStr);
            }
        }
    }
    
    /**
     * Save pending rewards to file.
     */
    public void savePendingRewards() {
        pendingRewardsConfig = new YamlConfiguration();
        
        for (Map.Entry<UUID, List<PendingReward>> entry : pendingRewards.entrySet()) {
            UUID playerUuid = entry.getKey();
            List<PendingReward> rewards = entry.getValue();
            
            String playerPath = "players." + playerUuid.toString();
            
            // Save completed quests
            Set<String> completed = completedQuests.get(playerUuid);
            if (completed != null && !completed.isEmpty()) {
                pendingRewardsConfig.set(playerPath + ".completed_quests", new ArrayList<>(completed));
            }
            
            // Save pending rewards
            for (PendingReward reward : rewards) {
                String rewardPath = playerPath + ".rewards." + reward.getRewardId();
                
                pendingRewardsConfig.set(rewardPath + ".quest_id", reward.getQuestId());
                pendingRewardsConfig.set(rewardPath + ".quest_label", reward.getQuestLabel());
                pendingRewardsConfig.set(rewardPath + ".quest_description", reward.getQuestDescription());
                pendingRewardsConfig.set(rewardPath + ".quest_item", reward.getQuestItem());
                pendingRewardsConfig.set(rewardPath + ".message", reward.getMessage());
                pendingRewardsConfig.set(rewardPath + ".reward_style", reward.getRewardStyle());
                pendingRewardsConfig.set(rewardPath + ".created_at", reward.getCreatedAt());
                
                // Save reward locations
                if (reward.getRewardLocations() != null && !reward.getRewardLocations().isEmpty()) {
                    pendingRewardsConfig.set(rewardPath + ".reward_locations", reward.getRewardLocations());
                }
                
                // Save items as list of maps
                List<Map<String, Object>> itemsList = new ArrayList<>();
                for (WebhookPayload.RewardItem item : reward.getItems()) {
                    Map<String, Object> itemMap = new HashMap<>();
                    itemMap.put("item", item.getItem());
                    itemMap.put("amount", item.getAmount());
                    if (item.getLabel() != null) {
                        itemMap.put("label", item.getLabel());
                    }
                    itemsList.add(itemMap);
                }
                pendingRewardsConfig.set(rewardPath + ".items", itemsList);
            }
        }
        
        // Also save completed quests for players who have no pending rewards
        for (Map.Entry<UUID, Set<String>> entry : completedQuests.entrySet()) {
            UUID playerUuid = entry.getKey();
            if (!pendingRewards.containsKey(playerUuid)) {
                String playerPath = "players." + playerUuid.toString();
                pendingRewardsConfig.set(playerPath + ".completed_quests", new ArrayList<>(entry.getValue()));
            }
        }
        
        try {
            pendingRewardsConfig.save(pendingRewardsFile);
        } catch (IOException e) {
            plugin.getLogger().warning("[ExternalQuest] Could not save pending_rewards.yml: " + e.getMessage());
        }
    }
    
    /**
     * Reload data from file.
     */
    public void reload() {
        loadPendingRewards();
        plugin.getLogger().info("[ExternalQuest] Reloaded " + getTotalPendingRewards() + " pending rewards");
    }
    
    /**
     * Represents a pending reward waiting to be claimed.
     */
    public static class PendingReward {
        private final String rewardId;
        private final String questId;
        private final String questLabel; // Display label (replaces questId in GUI)
        private final String questDescription; // Description shown in reward item lore
        private final String questItem; // Custom item material for the reward icon
        private final List<WebhookPayload.RewardItem> items;
        private final String message;
        private final String rewardStyle;
        private final long createdAt;
        private final List<String> rewardLocations; // Worlds where reward can be claimed (null = any world)
        
        public PendingReward(String rewardId, String questId, String questLabel, String questDescription, 
                           String questItem, List<WebhookPayload.RewardItem> items, 
                           String message, String rewardStyle, long createdAt, List<String> rewardLocations) {
            this.rewardId = rewardId;
            this.questId = questId;
            this.questLabel = questLabel;
            this.questDescription = questDescription;
            this.questItem = questItem;
            this.items = items != null ? items : new ArrayList<>();
            this.message = message;
            this.rewardStyle = rewardStyle != null ? rewardStyle : "instant";
            this.createdAt = createdAt;
            this.rewardLocations = rewardLocations;
        }
        
        /**
         * Create a new pending reward with auto-generated ID.
         */
        public static PendingReward create(String questId, String questLabel, String questDescription, 
                                          String questItem, List<WebhookPayload.RewardItem> items, 
                                          String message, String rewardStyle, List<String> rewardLocations) {
            String rewardId = "reward-" + System.currentTimeMillis() + "-" + (int)(Math.random() * 1000);
            return new PendingReward(rewardId, questId, questLabel, questDescription, questItem, 
                                     items, message, rewardStyle, System.currentTimeMillis(), rewardLocations);
        }
        
        public String getRewardId() {
            return rewardId;
        }
        
        public String getQuestId() {
            return questId;
        }
        
        public String getQuestLabel() {
            return questLabel;
        }
        
        public String getQuestDescription() {
            return questDescription;
        }
        
        public String getQuestItem() {
            return questItem;
        }
        
        /**
         * Get display label - uses questLabel if available, otherwise questId.
         */
        public String getDisplayLabel() {
            if (questLabel != null && !questLabel.isEmpty()) {
                return questLabel;
            }
            return questId != null ? questId : "פרס מיוחד";
        }
        
        public List<WebhookPayload.RewardItem> getItems() {
            return items;
        }
        
        public String getMessage() {
            return message;
        }
        
        public String getRewardStyle() {
            return rewardStyle;
        }
        
        public long getCreatedAt() {
            return createdAt;
        }
        
        public List<String> getRewardLocations() {
            return rewardLocations;
        }
        
        /**
         * Check if reward can be claimed in the given world.
         * @param worldName The world name to check
         * @return true if claimable (no restrictions or world is in the list)
         */
        public boolean canClaimInWorld(String worldName) {
            if (rewardLocations == null || rewardLocations.isEmpty()) {
                return true; // No restrictions
            }
            return rewardLocations.contains(worldName.toLowerCase());
        }
        
        /**
         * Get a display-friendly list of allowed worlds.
         */
        public String getAllowedWorldsDisplay() {
            if (rewardLocations == null || rewardLocations.isEmpty()) {
                return "כל עולם";
            }
            return String.join(", ", rewardLocations);
        }
        
        /**
         * Calculate total CC in this reward.
         */
        public int getTotalCC() {
            return items.stream()
                    .filter(WebhookPayload.RewardItem::isCC)
                    .mapToInt(WebhookPayload.RewardItem::getAmount)
                    .sum();
        }
        
        /**
         * Get non-CC items.
         */
        public List<WebhookPayload.RewardItem> getNonCCItems() {
            return items.stream()
                    .filter(item -> !item.isCC())
                    .toList();
        }
    }
}

