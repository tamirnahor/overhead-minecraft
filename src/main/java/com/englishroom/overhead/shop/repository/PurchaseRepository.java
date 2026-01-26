package com.englishroom.overhead.shop.repository;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.shop.model.PlayerPurchase;
import com.englishroom.overhead.shop.model.ShopItem;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Repository for tracking player purchases and their status.
 */
public class PurchaseRepository {
    
    private final OverheadCursorPlugin plugin;
    
    // PlayerUUID -> ItemId -> Purchase
    private final Map<UUID, Map<String, PlayerPurchase>> purchases = new ConcurrentHashMap<>();
    
    // PlayerUUID -> Set of toggled OFF cosmetic/pet item IDs
    private final Map<UUID, Set<String>> toggledOff = new ConcurrentHashMap<>();
    
    private File dataFile;
    private FileConfiguration config;
    
    public PurchaseRepository(OverheadCursorPlugin plugin) {
        this.plugin = plugin;
    }
    
    /**
     * Initialize and load data.
     */
    public void initialize() {
        dataFile = new File(plugin.getDataFolder(), "player_purchases.yml");
        load();
    }
    
    /**
     * Load all purchase data from file.
     */
    public void load() {
        purchases.clear();
        toggledOff.clear();
        
        if (!dataFile.exists()) {
            return;
        }
        
        config = YamlConfiguration.loadConfiguration(dataFile);
        
        ConfigurationSection playersSection = config.getConfigurationSection("players");
        if (playersSection == null) return;
        
        for (String uuidStr : playersSection.getKeys(false)) {
            try {
                UUID playerUUID = UUID.fromString(uuidStr);
                Map<String, PlayerPurchase> playerPurchases = new HashMap<>();
                
                ConfigurationSection purchasesSection = playersSection.getConfigurationSection(uuidStr + ".purchases");
                if (purchasesSection != null) {
                    for (String itemId : purchasesSection.getKeys(false)) {
                        ConfigurationSection itemSection = purchasesSection.getConfigurationSection(itemId);
                        if (itemSection != null) {
                            PlayerPurchase purchase = loadPurchase(itemId, playerUUID, itemSection);
                            if (purchase != null) {
                                playerPurchases.put(itemId, purchase);
                            }
                        }
                    }
                }
                
                if (!playerPurchases.isEmpty()) {
                    purchases.put(playerUUID, new ConcurrentHashMap<>(playerPurchases));
                }
                
                // Load toggled off cosmetics
                List<String> toggledOffList = playersSection.getStringList(uuidStr + ".toggled_off");
                if (!toggledOffList.isEmpty()) {
                    toggledOff.put(playerUUID, ConcurrentHashMap.newKeySet());
                    toggledOff.get(playerUUID).addAll(toggledOffList);
                }
                
            } catch (Exception e) {
                plugin.getLogger().warning("Error loading purchases for " + uuidStr + ": " + e.getMessage());
            }
        }
        
        plugin.getLogger().info("Loaded purchases for " + purchases.size() + " players.");
    }
    
    /**
     * Load a single purchase from config section.
     */
    private PlayerPurchase loadPurchase(String itemId, UUID playerUUID, ConfigurationSection section) {
        long purchasedAt = section.getLong("purchased_at", 0);
        long expiresAt = section.getLong("expires_at", 0);
        int usesRemaining = section.getInt("uses_remaining", -1);
        boolean active = section.getBoolean("active", true);
        
        return new PlayerPurchase(itemId, playerUUID, purchasedAt, expiresAt, usesRemaining, active);
    }
    
    /**
     * Save all purchase data to file.
     */
    public void save() {
        config = new YamlConfiguration();
        
        // Collect all player UUIDs from both maps
        Set<UUID> allPlayers = new HashSet<>();
        allPlayers.addAll(purchases.keySet());
        allPlayers.addAll(toggledOff.keySet());
        
        for (UUID playerUUID : allPlayers) {
            String uuidStr = playerUUID.toString();
            
            // Save purchases
            Map<String, PlayerPurchase> playerPurchases = purchases.get(playerUUID);
            if (playerPurchases != null) {
                for (Map.Entry<String, PlayerPurchase> purchaseEntry : playerPurchases.entrySet()) {
                String itemId = purchaseEntry.getKey();
                PlayerPurchase purchase = purchaseEntry.getValue();
                
                String path = "players." + uuidStr + ".purchases." + itemId;
                config.set(path + ".purchased_at", purchase.getPurchasedAt());
                config.set(path + ".expires_at", purchase.getExpiresAt());
                config.set(path + ".uses_remaining", purchase.getUsesRemaining());
                config.set(path + ".active", purchase.isActive());
                }
            }
            
            // Save toggled off cosmetics
            Set<String> playerToggledOff = toggledOff.get(playerUUID);
            if (playerToggledOff != null && !playerToggledOff.isEmpty()) {
                config.set("players." + uuidStr + ".toggled_off", new ArrayList<>(playerToggledOff));
            }
        }
        
        try {
            config.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to save player_purchases.yml: " + e.getMessage());
        }
    }
    
    /**
     * Record a new purchase for a player.
     */
    public void recordPurchase(UUID playerUUID, ShopItem item) {
        PlayerPurchase purchase = PlayerPurchase.createFromItem(item, playerUUID);
        
        purchases.computeIfAbsent(playerUUID, k -> new ConcurrentHashMap<>())
                .put(item.getId(), purchase);
        
        save();
    }
    
    /**
     * Get a player's purchase of a specific item.
     */
    public Optional<PlayerPurchase> getPurchase(UUID playerUUID, String itemId) {
        Map<String, PlayerPurchase> playerPurchases = purchases.get(playerUUID);
        if (playerPurchases == null) return Optional.empty();
        return Optional.ofNullable(playerPurchases.get(itemId));
    }
    
    /**
     * Get all active purchases for a player.
     */
    public List<PlayerPurchase> getActivePurchases(UUID playerUUID) {
        Map<String, PlayerPurchase> playerPurchases = purchases.get(playerUUID);
        if (playerPurchases == null) return List.of();
        
        return playerPurchases.values().stream()
                .filter(p -> p.isActive() && !p.hasExpired())
                .toList();
    }
    
    /**
     * Get all purchases for a player (including expired).
     */
    public List<PlayerPurchase> getAllPurchases(UUID playerUUID) {
        Map<String, PlayerPurchase> playerPurchases = purchases.get(playerUUID);
        if (playerPurchases == null) return List.of();
        return new ArrayList<>(playerPurchases.values());
    }
    
    /**
     * Check if a player has an active purchase of an item.
     */
    public boolean hasActivePurchase(UUID playerUUID, String itemId) {
        return getPurchase(playerUUID, itemId)
                .map(p -> p.isActive() && !p.hasExpired())
                .orElse(false);
    }
    
    /**
     * Decrement uses for a purchase. Returns true if still valid.
     */
    public boolean decrementUse(UUID playerUUID, String itemId) {
        Optional<PlayerPurchase> purchaseOpt = getPurchase(playerUUID, itemId);
        if (purchaseOpt.isEmpty()) return false;
        
        PlayerPurchase purchase = purchaseOpt.get();
        boolean stillValid = purchase.decrementUse();
        
        save();
        return stillValid;
    }
    
    /**
     * Expire a purchase.
     */
    public void expirePurchase(UUID playerUUID, String itemId) {
        getPurchase(playerUUID, itemId).ifPresent(purchase -> {
            purchase.expire();
            save();
        });
    }
    
    /**
     * Check all purchases for a player and expire any that have timed out.
     * Returns list of item IDs that were expired.
     */
    public List<String> checkAndExpireTimedOut(UUID playerUUID) {
        List<String> expired = new ArrayList<>();
        
        Map<String, PlayerPurchase> playerPurchases = purchases.get(playerUUID);
        if (playerPurchases == null) return expired;
        
        for (Map.Entry<String, PlayerPurchase> entry : playerPurchases.entrySet()) {
            PlayerPurchase purchase = entry.getValue();
            if (purchase.isActive() && purchase.hasExpired()) {
                purchase.expire();
                expired.add(entry.getKey());
            }
        }
        
        if (!expired.isEmpty()) {
            save();
        }
        
        return expired;
    }
    
    /**
     * Remove all purchases for a player.
     */
    public void clearPurchases(UUID playerUUID) {
        purchases.remove(playerUUID);
        save();
    }
    
    // ==================== Cosmetic Toggle Methods ====================
    
    /**
     * Check if a cosmetic/pet is toggled ON for a player.
     * Returns true if the item is ON (not in the toggled off set).
     */
    public boolean isCosmeticEnabled(UUID playerUUID, String itemId) {
        Set<String> playerToggled = toggledOff.get(playerUUID);
        if (playerToggled == null) {
            return true; // Default is ON
        }
        return !playerToggled.contains(itemId);
    }
    
    /**
     * Toggle a cosmetic/pet on or off for a player.
     * @return true if the cosmetic is now ON, false if OFF
     */
    public boolean toggleCosmetic(UUID playerUUID, String itemId) {
        Set<String> playerToggled = toggledOff.computeIfAbsent(playerUUID, k -> ConcurrentHashMap.newKeySet());
        
        boolean wasOff = playerToggled.contains(itemId);
        if (wasOff) {
            playerToggled.remove(itemId);
        } else {
            playerToggled.add(itemId);
        }
        
        // Clean up empty sets
        if (playerToggled.isEmpty()) {
            toggledOff.remove(playerUUID);
        }
        
        save();
        return wasOff; // Returns true if now ON (was off, now removed from toggled off)
    }
    
    /**
     * Set a cosmetic/pet to a specific toggle state.
     * @param enabled true to enable, false to disable
     */
    public void setCosmeticEnabled(UUID playerUUID, String itemId, boolean enabled) {
        Set<String> playerToggled = toggledOff.computeIfAbsent(playerUUID, k -> ConcurrentHashMap.newKeySet());
        
        if (enabled) {
            playerToggled.remove(itemId);
        } else {
            playerToggled.add(itemId);
        }
        
        // Clean up empty sets
        if (playerToggled.isEmpty()) {
            toggledOff.remove(playerUUID);
        }
        
        save();
    }
    
    /**
     * Get all active purchases that are also enabled (not toggled off).
     * Useful for checking which cosmetics/pets should be displayed.
     */
    public List<PlayerPurchase> getActivePurchasesEnabled(UUID playerUUID) {
        return getActivePurchases(playerUUID).stream()
                .filter(p -> isCosmeticEnabled(playerUUID, p.getItemId()))
                .collect(Collectors.toList());
    }
    
    /**
     * Check if a player has an active AND enabled purchase of an item.
     */
    public boolean hasActiveEnabledPurchase(UUID playerUUID, String itemId) {
        return hasActivePurchase(playerUUID, itemId) && isCosmeticEnabled(playerUUID, itemId);
    }
}

