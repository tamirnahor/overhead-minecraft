package com.englishroom.overhead.lesson.service.question;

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
 * Holds the state of an active question arena for a lesson.
 */
public final class QuestionArenaState {
    
    private final String questionText;
    private final String correctAnswer;
    private final List<String> wrongAnswers;
    private final List<String> allOptions; // All options in display order (randomized)
    private final int correctOptionIndex; // Index of correct answer in allOptions
    private final Location arenaOrigin;
    private final Map<UUID, Location> preQuestionPositions = new HashMap<>();
    private final Map<Location, Material> originalBlocks = new HashMap<>();
    private final List<Entity> spawnedDisplays = new ArrayList<>();
    private final List<Material> optionMaterials;
    
    // Equipment storage for vanish (to hide armor and items)
    private final Map<UUID, ItemStack[]> storedArmor = new HashMap<>();
    private final Map<UUID, ItemStack> storedMainHand = new HashMap<>();
    private final Map<UUID, ItemStack> storedOffHand = new HashMap<>();
    
    // Full inventory storage (for complete inventory clear in arena)
    private final Map<UUID, ItemStack[]> storedInventory = new HashMap<>();
    
    // Track students who answered correctly (for delayed reward)
    private final List<UUID> correctAnswerers = new ArrayList<>();
    
    // Previous session state (for restoration)
    private boolean previousPvpState = true;
    
    // Reward commands to execute for students who answer correctly
    private List<String> rewardCommands = new ArrayList<>();
    
    // Arena dimensions
    private final int optionWidth;
    private final int arenaDepth;
    private final int wallHeight;
    
    // Wool colors for options (in order)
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
    
    public QuestionArenaState(String questionText, String correctAnswer, List<String> wrongAnswers, 
                              Location arenaOrigin, int correctOptionIndex, List<String> allOptions) {
        this.questionText = questionText;
        this.correctAnswer = correctAnswer;
        this.wrongAnswers = new ArrayList<>(wrongAnswers);
        this.arenaOrigin = arenaOrigin.clone();
        this.correctOptionIndex = correctOptionIndex;
        this.allOptions = new ArrayList<>(allOptions);
        
        // Calculate dimensions based on number of options
        int numOptions = allOptions.size();
        this.optionWidth = 5; // Each option section is 5 blocks wide
        this.arenaDepth = 8;  // Arena depth
        this.wallHeight = 4;  // Wall height
        
        // Assign materials to options
        this.optionMaterials = new ArrayList<>();
        for (int i = 0; i < numOptions && i < WOOL_COLORS.length; i++) {
            optionMaterials.add(WOOL_COLORS[i]);
        }
    }
    
    public String getQuestionText() {
        return questionText;
    }
    
    public String getCorrectAnswer() {
        return correctAnswer;
    }
    
    public List<String> getWrongAnswers() {
        return wrongAnswers;
    }
    
    public List<String> getAllOptions() {
        return allOptions;
    }
    
    public int getCorrectOptionIndex() {
        return correctOptionIndex;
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
        return allOptions.size() * optionWidth;
    }
    
    public Material getOptionMaterial(int optionIndex) {
        if (optionIndex >= 0 && optionIndex < optionMaterials.size()) {
            return optionMaterials.get(optionIndex);
        }
        return Material.GRAY_WOOL;
    }
    
    public Material getCorrectMaterial() {
        return getOptionMaterial(correctOptionIndex);
    }
    
    /**
     * Check if a material is the correct answer zone.
     */
    public boolean isCorrectMaterial(Material material) {
        return material == getCorrectMaterial();
    }
    
    /**
     * Get the option index for a given material.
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
    
    // Pre-question position management
    public void savePreQuestionPosition(UUID playerId, Location location) {
        preQuestionPositions.put(playerId, location.clone());
    }
    
    public Location getPreQuestionPosition(UUID playerId) {
        return preQuestionPositions.get(playerId);
    }
    
    public Map<UUID, Location> getPreQuestionPositions() {
        return preQuestionPositions;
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
     * Get question sign location (centered above the arena).
     */
    public Location getQuestionDisplayLocation() {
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
    
    // Correct answerers tracking
    public void addCorrectAnswerer(UUID playerId) {
        if (!correctAnswerers.contains(playerId)) {
            correctAnswerers.add(playerId);
        }
    }
    
    public List<UUID> getCorrectAnswerers() {
        return correctAnswerers;
    }
    
    public boolean isCorrectAnswerer(UUID playerId) {
        return correctAnswerers.contains(playerId);
    }
    
    // PVP state management
    public void setPreviousPvpState(boolean pvpState) {
        this.previousPvpState = pvpState;
    }
    
    public boolean getPreviousPvpState() {
        return previousPvpState;
    }
    
    // Reward commands management
    public void setRewardCommands(List<String> commands) {
        this.rewardCommands = commands != null ? new ArrayList<>(commands) : new ArrayList<>();
    }
    
    public List<String> getRewardCommands() {
        return rewardCommands;
    }
    
    public boolean hasRewardCommands() {
        return !rewardCommands.isEmpty();
    }
}

