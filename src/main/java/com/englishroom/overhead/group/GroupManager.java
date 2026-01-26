package com.englishroom.overhead.group;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Manages player groups with many-to-many relationships.
 * Groups are stored in groups.yml.
 */
public class GroupManager {

    private final Plugin plugin;
    private File groupsFile;
    private FileConfiguration groupsConfig;

    // Cache: groupId -> GroupData
    private final Map<String, GroupData> groups = new LinkedHashMap<>();

    public GroupManager(Plugin plugin) {
        this.plugin = plugin;
        loadGroups();
    }

    /**
     * Load groups from groups.yml
     */
    public void loadGroups() {
        groupsFile = new File(plugin.getDataFolder(), "groups.yml");

        if (!groupsFile.exists()) {
            plugin.getDataFolder().mkdirs();
            try {
                groupsFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().warning("Could not create groups.yml: " + e.getMessage());
            }
        }

        groupsConfig = YamlConfiguration.loadConfiguration(groupsFile);
        groups.clear();

        ConfigurationSection groupsSection = groupsConfig.getConfigurationSection("groups");
        if (groupsSection != null) {
            for (String groupId : groupsSection.getKeys(false)) {
                String description = groupsSection.getString(groupId + ".description", "");
                List<String> playerUuids = groupsSection.getStringList(groupId + ".players");

                Set<UUID> playerSet = new LinkedHashSet<>();
                for (String uuidStr : playerUuids) {
                    try {
                        playerSet.add(UUID.fromString(uuidStr));
                    } catch (IllegalArgumentException e) {
                        plugin.getLogger().warning("Invalid UUID in group " + groupId + ": " + uuidStr);
                    }
                }

                groups.put(groupId, new GroupData(groupId, description, playerSet));
            }
        }

        plugin.getLogger().info("Loaded " + groups.size() + " player groups.");
    }

    /**
     * Save groups to groups.yml
     */
    public void saveGroups() {
        groupsConfig.set("groups", null);

        for (Map.Entry<String, GroupData> entry : groups.entrySet()) {
            String groupId = entry.getKey();
            GroupData data = entry.getValue();

            groupsConfig.set("groups." + groupId + ".description", data.getDescription());
            groupsConfig.set("groups." + groupId + ".players",
                    data.getPlayers().stream().map(UUID::toString).collect(Collectors.toList()));
        }

        try {
            groupsConfig.save(groupsFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save groups.yml: " + e.getMessage());
        }
    }

    /**
     * Create a new group.
     * @return true if created, false if group already exists
     */
    public boolean createGroup(String groupId, String description) {
        if (groups.containsKey(groupId)) {
            return false;
        }

        groups.put(groupId, new GroupData(groupId, description, new LinkedHashSet<>()));
        saveGroups();
        return true;
    }

    /**
     * Delete a group.
     * @return true if deleted, false if group didn't exist
     */
    public boolean deleteGroup(String groupId) {
        if (!groups.containsKey(groupId)) {
            return false;
        }

        groups.remove(groupId);
        saveGroups();
        return true;
    }

    /**
     * Get a group by ID.
     */
    public Optional<GroupData> getGroup(String groupId) {
        return Optional.ofNullable(groups.get(groupId));
    }

    /**
     * Get all groups, sorted alphabetically by group ID.
     */
    public List<GroupData> getAllGroups() {
        return groups.values().stream()
                .sorted(Comparator.comparing(GroupData::getGroupId))
                .collect(Collectors.toList());
    }

    /**
     * Get all group IDs, sorted alphabetically.
     */
    public List<String> getAllGroupIds() {
        return groups.keySet().stream()
                .sorted()
                .collect(Collectors.toList());
    }

    /**
     * Add a player to a group.
     * @return true if added, false if already in group or group doesn't exist
     */
    public boolean addPlayerToGroup(String groupId, UUID playerId) {
        GroupData group = groups.get(groupId);
        if (group == null) {
            return false;
        }

        if (group.getPlayers().contains(playerId)) {
            return false;
        }

        group.addPlayer(playerId);
        saveGroups();
        return true;
    }

    /**
     * Remove a player from a group.
     * @return true if removed, false if not in group or group doesn't exist
     */
    public boolean removePlayerFromGroup(String groupId, UUID playerId) {
        GroupData group = groups.get(groupId);
        if (group == null) {
            return false;
        }

        if (!group.getPlayers().contains(playerId)) {
            return false;
        }

        group.removePlayer(playerId);
        saveGroups();
        return true;
    }

    /**
     * Get all groups a player belongs to.
     */
    public List<GroupData> getPlayerGroups(UUID playerId) {
        return groups.values().stream()
                .filter(g -> g.getPlayers().contains(playerId))
                .sorted(Comparator.comparing(GroupData::getGroupId))
                .collect(Collectors.toList());
    }

    /**
     * Get all players in a group.
     */
    public Set<UUID> getPlayersInGroup(String groupId) {
        GroupData group = groups.get(groupId);
        if (group == null) {
            return Collections.emptySet();
        }
        return Collections.unmodifiableSet(group.getPlayers());
    }

    /**
     * Check if a group exists.
     */
    public boolean groupExists(String groupId) {
        return groups.containsKey(groupId);
    }

    /**
     * Check if a player is in a group.
     */
    public boolean isPlayerInGroup(String groupId, UUID playerId) {
        GroupData group = groups.get(groupId);
        return group != null && group.getPlayers().contains(playerId);
    }

    /**
     * Get online players in a group.
     */
    public List<Player> getOnlinePlayersInGroup(String groupId) {
        Set<UUID> players = getPlayersInGroup(groupId);
        List<Player> onlinePlayers = new ArrayList<>();

        for (UUID playerId : players) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                onlinePlayers.add(player);
            }
        }

        return onlinePlayers;
    }

    /**
     * Get offline player names in a group.
     */
    public List<String> getPlayerNamesInGroup(String groupId) {
        Set<UUID> players = getPlayersInGroup(groupId);
        List<String> names = new ArrayList<>();

        for (UUID playerId : players) {
            OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(playerId);
            String name = offlinePlayer.getName();
            if (name != null) {
                names.add(name);
            } else {
                names.add(playerId.toString().substring(0, 8) + "...");
            }
        }

        return names;
    }

    /**
     * Represents a group with its data.
     */
    public static class GroupData {
        private final String groupId;
        private String description;
        private final Set<UUID> players;

        public GroupData(String groupId, String description, Set<UUID> players) {
            this.groupId = groupId;
            this.description = description;
            this.players = players;
        }

        public String getGroupId() {
            return groupId;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public Set<UUID> getPlayers() {
            return players;
        }

        public void addPlayer(UUID playerId) {
            players.add(playerId);
        }

        public void removePlayer(UUID playerId) {
            players.remove(playerId);
        }

        public int getPlayerCount() {
            return players.size();
        }
    }
}

