package com.englishroom.overhead.shop.cosmetics;

import com.englishroom.overhead.OverheadCursorPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Map;
import java.util.logging.Level;

/**
 * Integration layer for UltraCosmetics plugin.
 * Handles pet spawning/despawning through UltraCosmetics instead of our custom implementation.
 * 
 * Uses ONLY command-based integration to avoid reflection issues with UltraCosmetics dependencies.
 * UltraCosmetics provides 70+ pets with proper entity management, world persistence,
 * and AI handling that's more robust than our custom PetService.
 * 
 * @see <a href="https://github.com/UltraCosmetics/UltraCosmetics">UltraCosmetics GitHub</a>
 */
public class UltraCosmeticsIntegration {
    
    private final OverheadCursorPlugin plugin;
    private Plugin ultraCosmeticsPlugin;
    private boolean available = false;
    
    // Mapping from our shop pet IDs to UltraCosmetics pet names
    // UltraCosmetics pet names are from PetType.java: "Dog", "Kitty", "Parrot", etc.
    private static final Map<String, String> PET_ID_TO_UC_NAME = Map.ofEntries(
            // Our existing pets
            Map.entry("pet_cat", "Kitty"),        // UltraCosmetics uses "Kitty" for cats
            Map.entry("pet_dog", "Dog"),          // Wolf
            Map.entry("pet_parrot", "Parrot"),    // Parrot
            
            // Extended pets we can now offer (UltraCosmetics supports these)
            Map.entry("pet_fox", "Fox"),
            Map.entry("pet_bee", "Bee"),
            Map.entry("pet_panda", "Panda"),
            Map.entry("pet_rabbit", "EasterBunny"),
            Map.entry("pet_axolotl", "Axolotl"),
            Map.entry("pet_frog", "Frog"),
            Map.entry("pet_goat", "Goat"),
            Map.entry("pet_pig", "Piggy"),
            Map.entry("pet_cow", "Cow"),
            Map.entry("pet_sheep", "Sheep"),
            Map.entry("pet_chicken", "Chick"),
            Map.entry("pet_horse", "Horse"),
            Map.entry("pet_llama", "Llama"),
            Map.entry("pet_donkey", "Donkey"),
            Map.entry("pet_wolf", "Dog"),         // Alias
            Map.entry("pet_ocelot", "Ocelot"),
            Map.entry("pet_iron_golem", "IronGolem"),
            Map.entry("pet_snowman", "Snowman"),
            Map.entry("pet_slime", "Slime"),
            Map.entry("pet_bat", "Bat"),
            Map.entry("pet_villager", "Villager"),
            Map.entry("pet_dolphin", "Dolphin"),
            Map.entry("pet_turtle", "Turtle"),
            Map.entry("pet_sniffer", "Sniffer"),
            Map.entry("pet_allay", "Allay"),
            Map.entry("pet_strider", "Strider"),
            
            // Monster pets (if enabled in UltraCosmetics config)
            Map.entry("pet_creeper", "Creeper"),
            Map.entry("pet_skeleton", "Skeleton"),
            Map.entry("pet_zombie", "Zombie"),
            Map.entry("pet_spider", "Spider"),
            Map.entry("pet_enderman", "Enderman"),
            Map.entry("pet_blaze", "Blaze"),
            Map.entry("pet_witch", "Witch")
    );
    
    public UltraCosmeticsIntegration(OverheadCursorPlugin plugin) {
        this.plugin = plugin;
    }
    
    /**
     * Initialize the integration by checking if UltraCosmetics is available.
     * Uses command-based integration only to avoid reflection/dependency issues.
     * @return true if UltraCosmetics is installed and working
     */
    public boolean initialize() {
        try {
            ultraCosmeticsPlugin = Bukkit.getPluginManager().getPlugin("UltraCosmetics");
            
            if (ultraCosmeticsPlugin == null || !ultraCosmeticsPlugin.isEnabled()) {
                plugin.getLogger().warning("UltraCosmetics plugin not found or not enabled.");
                plugin.getLogger().warning("Pet cosmetics will not function. Install UltraCosmetics for pet support.");
                available = false;
                return false;
            }
            
            // UltraCosmetics is available - use command-based integration
            available = true;
            plugin.getLogger().info("UltraCosmetics integration initialized (command-based).");
            plugin.getLogger().info("Available pet mappings: " + PET_ID_TO_UC_NAME.size());
            return true;
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "Failed to initialize UltraCosmetics integration", e);
            available = false;
            return false;
        }
    }
    
    /**
     * Check if UltraCosmetics integration is available.
     */
    public boolean isAvailable() {
        return available;
    }
    
    /**
     * Spawn a pet for a player using UltraCosmetics.
     * 
     * @param player The player to spawn the pet for
     * @param shopPetId Our shop's pet item ID (e.g., "pet_cat")
     * @return true if pet was spawned successfully
     */
    public boolean spawnPet(Player player, String shopPetId) {
        if (!available) {
            plugin.getLogger().warning("UltraCosmetics not available, cannot spawn pet: " + shopPetId);
            return false;
        }
        
        String ucPetName = PET_ID_TO_UC_NAME.get(shopPetId);
        if (ucPetName == null) {
            plugin.getLogger().warning("Unknown pet ID mapping: " + shopPetId);
            return false;
        }
        
        // Use console command to equip pet
        // Format: /uc pet <pet_name> [player]
        // This respects UltraCosmetics permissions and configuration
        String command = "uc pet " + ucPetName + " " + player.getName();
        
        try {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
            plugin.getLogger().info("Spawned UltraCosmetics pet '" + ucPetName + "' for " + player.getName());
            return true;
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "Failed to spawn UltraCosmetics pet", e);
            return false;
        }
    }
    
    /**
     * Remove a player's current pet.
     * 
     * @param player The player whose pet should be removed
     * @return true if pet was removed successfully
     */
    public boolean removePet(Player player) {
        if (!available) {
            return false;
        }
        
        // Use command to remove pet: /uc clear pet [player]
        String command = "uc clear pet " + player.getName();
        
        try {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
            plugin.getLogger().info("Removed UltraCosmetics pet for " + player.getName());
            return true;
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "Failed to remove UltraCosmetics pet", e);
            return false;
        }
    }
    
    /**
     * Toggle a pet on or off based on current state.
     * If player has a pet, remove it. If not, spawn the specified pet.
     * 
     * @param player The player
     * @param shopPetId Our shop's pet item ID
     * @param shouldBeActive Whether the pet should be active
     * @return true if operation succeeded
     */
    public boolean setPetActive(Player player, String shopPetId, boolean shouldBeActive) {
        if (!available) {
            return false;
        }
        
        if (shouldBeActive) {
            return spawnPet(player, shopPetId);
        } else {
            return removePet(player);
        }
    }
    
    /**
     * Check if a shop pet ID has a valid UltraCosmetics mapping.
     */
    public boolean hasPetMapping(String shopPetId) {
        return PET_ID_TO_UC_NAME.containsKey(shopPetId);
    }
    
    /**
     * Get the UltraCosmetics pet name for a shop pet ID.
     */
    public String getUCPetName(String shopPetId) {
        return PET_ID_TO_UC_NAME.get(shopPetId);
    }
    
    /**
     * Get all available pet mappings.
     */
    public static Map<String, String> getPetMappings() {
        return PET_ID_TO_UC_NAME;
    }
    
    /**
     * Open UltraCosmetics menu for a player.
     * Useful if players want to browse all available cosmetics.
     */
    public void openMenu(Player player) {
        if (!available) {
            return;
        }
        
        String command = "uc menu " + player.getName();
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
    }
    
    /**
     * Open UltraCosmetics pet menu for a player.
     */
    public void openPetMenu(Player player) {
        if (!available) {
            return;
        }
        
        String command = "uc menu pet " + player.getName();
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
    }
    
    /**
     * Grant a pet permission to a player (requires LuckPerms or similar).
     * UltraCosmetics uses permissions like: ultracosmetics.pets.dog
     */
    public void grantPetPermission(Player player, String shopPetId) {
        String ucPetName = PET_ID_TO_UC_NAME.get(shopPetId);
        if (ucPetName == null) return;
        
        // Permission format: ultracosmetics.pets.<petname>
        String permission = "ultracosmetics.pets." + ucPetName.toLowerCase();
        
        // Try to grant via LuckPerms command (if available)
        String command = "lp user " + player.getName() + " permission set " + permission + " true";
        
        try {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
            plugin.getLogger().info("Granted pet permission " + permission + " to " + player.getName());
        } catch (Exception e) {
            plugin.getLogger().log(Level.FINE, "Could not grant permission via LuckPerms", e);
        }
    }
    
    /**
     * Revoke a pet permission from a player.
     */
    public void revokePetPermission(Player player, String shopPetId) {
        String ucPetName = PET_ID_TO_UC_NAME.get(shopPetId);
        if (ucPetName == null) return;
        
        String permission = "ultracosmetics.pets." + ucPetName.toLowerCase();
        String command = "lp user " + player.getName() + " permission unset " + permission;
        
        try {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
            plugin.getLogger().info("Revoked pet permission " + permission + " from " + player.getName());
        } catch (Exception e) {
            plugin.getLogger().log(Level.FINE, "Could not revoke permission via LuckPerms", e);
        }
    }
}

