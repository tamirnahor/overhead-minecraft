package com.englishroom.overhead.shop.cosmetics;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.shop.model.PlayerPurchase;
import com.englishroom.overhead.shop.model.ShopItem;
import com.englishroom.overhead.shop.repository.PurchaseRepository;
import com.englishroom.overhead.shop.repository.ShopItemRepository;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service for managing pet companions for players with active pet purchases.
 * 
 * This service now delegates to UltraCosmetics for actual pet rendering and management.
 * UltraCosmetics handles:
 * - Pet entity spawning/despawning
 * - Pet AI and following behavior
 * - Multi-world persistence
 * - Pet customization
 * 
 * Our service handles:
 * - CC (Courage Coins) economy integration
 * - Time-limited purchases (3-day duration)
 * - Toggle state (enable/disable owned pets)
 * - Bridging shop purchases to UltraCosmetics permissions
 * 
 * @see UltraCosmeticsIntegration
 */
public class PetService implements Listener {
    
    private final OverheadCursorPlugin plugin;
    private final PurchaseRepository purchaseRepository;
    private final ShopItemRepository itemRepository;
    private final UltraCosmeticsIntegration ucIntegration;
    
    private BukkitTask expirationCheckTask;
    
    // Track which pets are currently active for each player (from our purchase system)
    // This is separate from UltraCosmetics' internal tracking
    private final Map<UUID, Set<String>> activePetsByPlayer = new ConcurrentHashMap<>();
    
    // Available pet IDs that work with UltraCosmetics
    // These should match keys in UltraCosmeticsIntegration.PET_ID_TO_UC_NAME
    private static final Set<String> AVAILABLE_PET_IDS = Set.of(
            // Basic pets (most reliable)
            "pet_cat", "pet_dog", "pet_parrot",
            // Expanded pets
            "pet_fox", "pet_bee", "pet_panda", "pet_rabbit",
            "pet_pig", "pet_cow", "pet_sheep", "pet_chicken",
            "pet_horse", "pet_llama", "pet_donkey", "pet_ocelot",
            "pet_iron_golem", "pet_snowman", "pet_slime", "pet_bat",
            "pet_villager", "pet_dolphin", "pet_sniffer", "pet_allay",
            "pet_frog", "pet_goat", "pet_strider",
            // Monster pets
            "pet_creeper", "pet_skeleton", "pet_zombie", "pet_spider",
            "pet_enderman", "pet_blaze", "pet_witch"
    );
    
    public PetService(OverheadCursorPlugin plugin, PurchaseRepository purchaseRepository, ShopItemRepository itemRepository) {
        this.plugin = plugin;
        this.purchaseRepository = purchaseRepository;
        this.itemRepository = itemRepository;
        this.ucIntegration = new UltraCosmeticsIntegration(plugin);
    }
    
    /**
     * Start the pet service.
     */
    public void start() {
        try {
            // Initialize UltraCosmetics integration
            boolean ucAvailable = ucIntegration.initialize();
            
            if (!ucAvailable) {
                plugin.getLogger().warning("UltraCosmetics not available! Pets will not function.");
                plugin.getLogger().warning("Please install UltraCosmetics plugin for pet support.");
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to initialize UltraCosmetics integration: " + e.getMessage());
            plugin.getLogger().warning("Pets will not function. Install UltraCosmetics plugin for pet support.");
        }
        
        try {
            // Register event listeners
            Bukkit.getPluginManager().registerEvents(this, plugin);
            
            // Start expiration check task (checks every 5 minutes)
            expirationCheckTask = Bukkit.getScheduler().runTaskTimer(plugin, this::checkExpiredPets, 20L * 60, 20L * 60 * 5);
            
            // Spawn pets for all online players with active purchases (delayed to ensure UC is ready)
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    try {
                        spawnPetsForPlayer(player);
                    } catch (Exception e) {
                        plugin.getLogger().warning("Failed to spawn pets for " + player.getName() + ": " + e.getMessage());
                    }
                }
            }, 60L); // 3 second delay
            
            plugin.getLogger().info("PetService started with UltraCosmetics integration.");
        } catch (Exception e) {
            plugin.getLogger().severe("Failed to start PetService: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * Stop the pet service.
     */
    public void stop() {
        if (expirationCheckTask != null) {
            expirationCheckTask.cancel();
            expirationCheckTask = null;
        }
        
        // Remove all active pets
        for (UUID playerUUID : new HashSet<>(activePetsByPlayer.keySet())) {
            Player player = Bukkit.getPlayer(playerUUID);
            if (player != null) {
                ucIntegration.removePet(player);
            }
        }
        activePetsByPlayer.clear();
        
        plugin.getLogger().info("PetService stopped.");
    }
    
    /**
     * Spawn all active AND enabled pets for a player (respects toggle state).
     * Only spawns ONE pet at a time (UltraCosmetics limitation - one pet per player).
     */
    public void spawnPetsForPlayer(Player player) {
        if (!ucIntegration.isAvailable()) {
            return;
        }
        
        UUID playerUUID = player.getUniqueId();
        
        // Get enabled pet purchases
        List<PlayerPurchase> enabledPets = new ArrayList<>();
        for (PlayerPurchase purchase : purchaseRepository.getActivePurchasesEnabled(playerUUID)) {
            String itemId = purchase.getItemId();
            if (isPetItem(itemId)) {
                enabledPets.add(purchase);
            }
        }
        
        if (enabledPets.isEmpty()) {
            // No enabled pets, remove any existing pet
            ucIntegration.removePet(player);
            activePetsByPlayer.remove(playerUUID);
            return;
        }
        
        // Spawn the first enabled pet (UltraCosmetics only allows one pet at a time)
        PlayerPurchase petPurchase = enabledPets.get(0);
        String petId = petPurchase.getItemId();
        
        if (ucIntegration.spawnPet(player, petId)) {
            activePetsByPlayer.computeIfAbsent(playerUUID, k -> ConcurrentHashMap.newKeySet()).add(petId);
            plugin.getLogger().info("Spawned pet " + petId + " for " + player.getName() + " via UltraCosmetics");
        }
    }
    
    /**
     * Spawn a specific pet for a player.
     * Called when a pet is purchased from the shop.
     */
    public void spawnPet(Player player, String itemId) {
        if (!ucIntegration.isAvailable() || !isPetItem(itemId)) {
            return;
        }
        
        UUID playerUUID = player.getUniqueId();
        
        // Check if player has an active, enabled purchase for this pet
        if (!purchaseRepository.hasActiveEnabledPurchase(playerUUID, itemId)) {
            plugin.getLogger().warning("Player " + player.getName() + " doesn't have active enabled purchase for " + itemId);
            return;
        }
        
        // Spawn the pet via UltraCosmetics
        if (ucIntegration.spawnPet(player, itemId)) {
            activePetsByPlayer.computeIfAbsent(playerUUID, k -> ConcurrentHashMap.newKeySet()).add(itemId);
            plugin.getLogger().info("Spawned pet " + itemId + " for " + player.getName());
        }
    }
    
    /**
     * Remove all pets for a player.
     */
    public void removeAllPets(UUID playerUUID) {
        Player player = Bukkit.getPlayer(playerUUID);
        if (player != null && ucIntegration.isAvailable()) {
            ucIntegration.removePet(player);
        }
        activePetsByPlayer.remove(playerUUID);
    }
    
    /**
     * Remove a specific pet for a player.
     * Called when a pet is toggled off or expires.
     */
    public void removePet(UUID playerUUID, String itemId) {
        Set<String> playerPets = activePetsByPlayer.get(playerUUID);
        if (playerPets != null) {
            playerPets.remove(itemId);
            if (playerPets.isEmpty()) {
                activePetsByPlayer.remove(playerUUID);
            }
        }
        
        // If this was the active pet, remove it from UltraCosmetics
        Player player = Bukkit.getPlayer(playerUUID);
        if (player != null && ucIntegration.isAvailable()) {
            ucIntegration.removePet(player);
            
            // Try to spawn another enabled pet if available
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    spawnPetsForPlayer(player);
                }
            }, 5L);
        }
    }
    
    /**
     * Toggle pet state - spawn if enabled, remove if disabled.
     * Called from the cosmetics toggle GUI.
     */
    public void onPetToggled(Player player, String itemId, boolean nowEnabled) {
        if (!ucIntegration.isAvailable() || !isPetItem(itemId)) {
            return;
        }
        
        if (nowEnabled) {
            // Spawn this pet (will replace any existing pet)
            spawnPet(player, itemId);
        } else {
            // Remove pet and potentially spawn another
            removePet(player.getUniqueId(), itemId);
        }
    }
    
    /**
     * Check for expired pet purchases and remove pets.
     */
    private void checkExpiredPets() {
        for (UUID playerUUID : new HashSet<>(activePetsByPlayer.keySet())) {
            Set<String> playerPets = activePetsByPlayer.get(playerUUID);
            if (playerPets == null) continue;
            
            boolean changed = false;
            for (String itemId : new HashSet<>(playerPets)) {
                // Check if purchase is still active and enabled
                if (!purchaseRepository.hasActiveEnabledPurchase(playerUUID, itemId)) {
                    playerPets.remove(itemId);
                    changed = true;
                    
                    Player player = Bukkit.getPlayer(playerUUID);
                    if (player != null) {
                        // Notify player
                        ShopItem item = itemRepository.getItem(itemId);
                        String petName = item != null ? item.getDisplayName() : itemId;
                        player.sendMessage(Component.text("החיה המלווה שלך (" + petName + ") פג תוקפה או כבויה.")
                                .color(NamedTextColor.YELLOW));
                    }
                    
                    plugin.getLogger().info("Pet " + itemId + " expired or disabled for " + playerUUID);
                }
            }
            
            if (changed) {
                // Refresh pets for player
                Player player = Bukkit.getPlayer(playerUUID);
                if (player != null && player.isOnline()) {
                    ucIntegration.removePet(player);
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        if (player.isOnline()) {
                            spawnPetsForPlayer(player);
                        }
                    }, 10L);
                }
            }
            
            // Clean up empty entries
            if (playerPets.isEmpty()) {
                activePetsByPlayer.remove(playerUUID);
            }
        }
    }
    
    // ==================== Event Handlers ====================
    
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        // Delay spawn slightly to ensure player is fully loaded and UltraCosmetics is ready
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (event.getPlayer().isOnline()) {
                spawnPetsForPlayer(event.getPlayer());
            }
        }, 40L); // 2 second delay
    }
    
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        // Just clean up our tracking, UltraCosmetics handles entity cleanup
        activePetsByPlayer.remove(event.getPlayer().getUniqueId());
    }
    
    // ==================== Utility Methods ====================
    
    /**
     * Check if an item ID is a pet item.
     */
    public boolean isPetItem(String itemId) {
        return itemId != null && itemId.startsWith("pet_") && AVAILABLE_PET_IDS.contains(itemId);
    }
    
    /**
     * Get all available pet item IDs.
     */
    public static Set<String> getAvailablePetIds() {
        return AVAILABLE_PET_IDS;
    }
    
    /**
     * Check if a player has an active pet.
     */
    public boolean hasActivePet(UUID playerUUID, String petId) {
        Set<String> playerPets = activePetsByPlayer.get(playerUUID);
        return playerPets != null && playerPets.contains(petId);
    }
    
    /**
     * Check if UltraCosmetics integration is available.
     */
    public boolean isUltraCosmeticsAvailable() {
        return ucIntegration.isAvailable();
    }
    
    /**
     * Get the UltraCosmetics integration instance.
     */
    public UltraCosmeticsIntegration getUltraCosmeticsIntegration() {
        return ucIntegration;
    }
    
    /**
     * Open UltraCosmetics pet menu for a player.
     * Allows browsing all UltraCosmetics pets (not just purchased ones).
     */
    public void openPetBrowser(Player player) {
        if (ucIntegration.isAvailable()) {
            ucIntegration.openPetMenu(player);
        }
    }
}
