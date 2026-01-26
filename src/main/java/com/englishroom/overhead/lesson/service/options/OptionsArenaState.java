package com.englishroom.overhead.lesson.service.options;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Holds the state of an active options arena for a lesson.
 * Each option has a label and associated commands to execute.
 */
public final class OptionsArenaState {
    
    // Option data: label -> commands
    private final List<String> optionLabels;
    private final List<List<String>> optionCommands; // Commands for each option
    private final Location arenaOrigin;
    private final Map<UUID, Location> preOptionsPositions = new HashMap<>();
    private final Map<Location, Material> originalBlocks = new HashMap<>();
    private final List<Entity> spawnedDisplays = new ArrayList<>();
    private final List<Material> optionMaterials;
    
    // Equipment storage for vanish (to hide armor and items)
    private final Map<UUID, ItemStack[]> storedArmor = new HashMap<>();
    private final Map<UUID, ItemStack> storedMainHand = new HashMap<>();
    private final Map<UUID, ItemStack> storedOffHand = new HashMap<>();
    
    // Full inventory storage (for complete inventory clear in arena)
    private final Map<UUID, ItemStack[]> storedInventory = new HashMap<>();
    
    // Previous session state (for restoration)
    private boolean previousPvpState = true;
    
    // Arena dimensions
    private final int optionWidth;
    private final int arenaDepth;
    private final int wallHeight;
    
    // Wool colors for options (in order) - will cycle if more than 10 options
    private static final Material[] WOOL_COLORS = {
        Material.BLUE_WOOL,
        Material.YELLOW_WOOL,
        Material.ORANGE_WOOL,
        Material.LIME_WOOL,
        Material.PINK_WOOL,
        Material.CYAN_WOOL,
        Material.MAGENTA_WOOL,
        Material.LIGHT_BLUE_WOOL,
        Material.WHITE_WOOL,
        Material.LIGHT_GRAY_WOOL
    };
    
    public OptionsArenaState(List<String> optionLabels, List<List<String>> optionCommands, Location arenaOrigin) {
        this.optionLabels = new ArrayList<>(optionLabels);
        this.optionCommands = new ArrayList<>();
        for (List<String> cmds : optionCommands) {
            this.optionCommands.add(new ArrayList<>(cmds));
        }
        this.arenaOrigin = arenaOrigin.clone();
        
        // Calculate dimensions based on number of options
        int numOptions = optionLabels.size();
        this.optionWidth = 5; // Each option section is 5 blocks wide
        this.arenaDepth = 8;  // Arena depth
        this.wallHeight = 4;  // Wall height
        
        // Assign materials to options (cycle through colors)
        this.optionMaterials = new ArrayList<>();
        for (int i = 0; i < numOptions; i++) {
            optionMaterials.add(WOOL_COLORS[i % WOOL_COLORS.length]);
        }
    }
    
    public List<String> getOptionLabels() {
        return optionLabels;
    }
    
    public int getNumOptions() {
        return optionLabels.size();
    }
    
    public String getOptionLabel(int index) {
        if (index >= 0 && index < optionLabels.size()) {
            return optionLabels.get(index);
        }
        return "";
    }
    
    public List<String> getOptionCommands(int index) {
        if (index >= 0 && index < optionCommands.size()) {
            return optionCommands.get(index);
        }
        return new ArrayList<>();
    }
    
    public Location getArenaOrigin() {
        return arenaOrigin.clone();
    }
    
    public int getOptionWidth() {
        return optionWidth;
    }
    
    public int getArenaDepth() {
        return arenaDepth;
    }
    
    public int getWallHeight() {
        return wallHeight;
    }
    
    public int getTotalWidth() {
        return optionLabels.size() * optionWidth;
    }
    
    public Material getOptionMaterial(int optionIndex) {
        if (optionIndex >= 0 && optionIndex < optionMaterials.size()) {
            return optionMaterials.get(optionIndex);
        }
        return Material.GRAY_WOOL;
    }
    
    /**
     * Get the option index for a given material.
     * Since colors can repeat, this returns the first matching index.
     * For correct detection, use position-based detection instead.
     * @return option index or -1 if not found
     */
    public int getOptionIndexForMaterial(Material material) {
        for (int i = 0; i < optionMaterials.size(); i++) {
            if (optionMaterials.get(i) == material) {
                return i;
            }
        }
        return -1;
    }
    
    /**
     * Get option index based on X position within the arena.
     * More reliable than material-based detection when colors repeat.
     */
    public int getOptionIndexForPosition(Location location) {
        double relativeX = location.getX() - arenaOrigin.getX();
        int optionIndex = (int) Math.floor(relativeX / optionWidth);
        if (optionIndex >= 0 && optionIndex < optionLabels.size()) {
            return optionIndex;
        }
        return -1;
    }
    
    // Pre-options position management
    public void savePreOptionsPosition(UUID playerId, Location location) {
        preOptionsPositions.put(playerId, location.clone());
    }
    
    public Location getPreOptionsPosition(UUID playerId) {
        return preOptionsPositions.get(playerId);
    }
    
    public Map<UUID, Location> getPreOptionsPositions() {
        return preOptionsPositions;
    }
    
    // Original blocks management (for cleanup)
    public void storeOriginalBlock(Location location, Material material) {
        if (!originalBlocks.containsKey(location)) {
            originalBlocks.put(location.clone(), material);
        }
    }
    
    public Map<Location, Material> getOriginalBlocks() {
        return originalBlocks;
    }
    
    // Spawned display entities management
    public void addSpawnedDisplay(Entity entity) {
        spawnedDisplays.add(entity);
    }
    
    public List<Entity> getSpawnedDisplays() {
        return spawnedDisplays;
    }
    
    public void clearSpawnedDisplays() {
        for (Entity entity : spawnedDisplays) {
            if (entity != null && !entity.isDead()) {
                entity.remove();
            }
        }
        spawnedDisplays.clear();
    }
    
    /**
     * Get spawn location for players (center of arena).
     */
    public Location getPlayerSpawnLocation() {
        int centerX = getTotalWidth() / 2;
        int centerZ = arenaDepth / 2;
        return arenaOrigin.clone().add(centerX + 0.5, 1, centerZ + 0.5);
    }
    
    /**
     * Get hologram location for a specific option.
     */
    public Location getOptionHologramLocation(int optionIndex) {
        int optionCenterX = (optionIndex * optionWidth) + (optionWidth / 2);
        return arenaOrigin.clone().add(optionCenterX + 0.5, 2.5, arenaDepth / 2.0);
    }
    
    /**
     * Get header display location (centered above the arena).
     */
    public Location getHeaderDisplayLocation() {
        int centerX = getTotalWidth() / 2;
        return arenaOrigin.clone().add(centerX + 0.5, wallHeight + 1, -1.5);
    }
    
    // Equipment storage for full vanish
    public void storeEquipment(UUID playerId, ItemStack[] armor, ItemStack mainHand, ItemStack offHand) {
        storedArmor.put(playerId, armor);
        storedMainHand.put(playerId, mainHand);
        storedOffHand.put(playerId, offHand);
    }
    
    public ItemStack[] getStoredArmor(UUID playerId) {
        return storedArmor.get(playerId);
    }
    
    public ItemStack getStoredMainHand(UUID playerId) {
        return storedMainHand.get(playerId);
    }
    
    public ItemStack getStoredOffHand(UUID playerId) {
        return storedOffHand.get(playerId);
    }
    
    public boolean hasStoredEquipment(UUID playerId) {
        return storedArmor.containsKey(playerId);
    }
    
    // Full inventory storage
    public void storeFullInventory(UUID playerId, ItemStack[] inventory) {
        storedInventory.put(playerId, inventory);
    }
    
    public ItemStack[] getStoredInventory(UUID playerId) {
        return storedInventory.get(playerId);
    }
    
    public boolean hasStoredInventory(UUID playerId) {
        return storedInventory.containsKey(playerId);
    }
    
    // PVP state management
    public void setPreviousPvpState(boolean pvpState) {
        this.previousPvpState = pvpState;
    }
    
    public boolean getPreviousPvpState() {
        return previousPvpState;
    }
}

