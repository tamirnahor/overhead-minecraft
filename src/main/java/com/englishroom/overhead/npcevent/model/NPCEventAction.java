package com.englishroom.overhead.npcevent.model;

import java.util.List;
import java.util.Map;

/**
 * Represents a single action within a phase.
 * Actions are executed with optional delays.
 */
public class NPCEventAction {
    
    /**
     * Action types that can be performed during phases.
     */
    public enum ActionType {
        TITLE,              // Show title/subtitle to players
        SOUND,              // Play sound
        EFFECT,             // Visual effect (thunder, particles, etc.)
        SPAWN_NPC,          // Spawn the main NPC zombie
        NPC_TITLE,          // Show dialogue via titles from NPC perspective
        NPC_EQUIP,          // Change NPC equipment
        NPC_AGGRO,          // Make NPC aggressive to players
        NPC_REMOVE,         // Remove the NPC
        SPAWN_MOBS,         // Spawn hostile mobs
        REMOVE_MOBS,        // Remove spawned mobs
        GIVE_ITEM,          // Give item to players
        TELEPORT,           // Teleport players
        TELEPORT_FROM_CAGE, // Return caged players to main area
        SET_FLOOR,          // Change floor material/pattern
        REWARD,             // Give CC reward
        WAIT,               // Wait for specified ticks
        COMMAND             // Execute console command
    }
    
    private final ActionType type;
    private final int delayTicks;           // Delay before executing this action
    
    // Title action fields
    private final String title;
    private final String subtitle;
    private final int fadeIn;
    private final int stay;
    private final int fadeOut;
    
    // Sound action fields
    private final String soundKey;          // Key from sounds map OR direct sound name
    private final float volume;
    private final float pitch;
    
    // Effect action fields
    private final String effectType;        // THUNDER, EXPLOSION, PARTICLES, etc.
    private final int count;
    
    // NPC dialogue fields
    private final List<String> lines;
    private final int delayBetweenLines;    // Ticks between dialogue lines
    
    // Equipment fields
    private final String slot;              // MAINHAND, OFFHAND, HEAD, CHEST, LEGS, FEET
    private final String item;              // Material name or Material:amount
    private final Map<String, Integer> enchantments;
    
    // Mob spawn fields
    private final String mobType;
    private final int mobCount;
    private final boolean mobCountPerPlayer;
    
    // Item give fields
    private final String itemMaterial;
    private final int itemAmount;
    private final Map<String, Integer> itemEnchantments;
    
    // Teleport fields
    private final String targetWorld;
    private final Double targetX;
    private final Double targetY;
    private final Double targetZ;
    
    // Floor pattern fields
    private final String floorPattern;      // HALF_GREEN_RED, FULL_GREEN, FULL_RED, etc.
    
    // Reward fields
    private final int ccAmount;
    private final boolean onlySurvivors;
    
    // Command fields
    private final String command;
    
    private NPCEventAction(Builder builder) {
        this.type = builder.type;
        this.delayTicks = builder.delayTicks;
        this.title = builder.title;
        this.subtitle = builder.subtitle;
        this.fadeIn = builder.fadeIn;
        this.stay = builder.stay;
        this.fadeOut = builder.fadeOut;
        this.soundKey = builder.soundKey;
        this.volume = builder.volume;
        this.pitch = builder.pitch;
        this.effectType = builder.effectType;
        this.count = builder.count;
        this.lines = builder.lines;
        this.delayBetweenLines = builder.delayBetweenLines;
        this.slot = builder.slot;
        this.item = builder.item;
        this.enchantments = builder.enchantments;
        this.mobType = builder.mobType;
        this.mobCount = builder.mobCount;
        this.mobCountPerPlayer = builder.mobCountPerPlayer;
        this.itemMaterial = builder.itemMaterial;
        this.itemAmount = builder.itemAmount;
        this.itemEnchantments = builder.itemEnchantments;
        this.targetWorld = builder.targetWorld;
        this.targetX = builder.targetX;
        this.targetY = builder.targetY;
        this.targetZ = builder.targetZ;
        this.floorPattern = builder.floorPattern;
        this.ccAmount = builder.ccAmount;
        this.onlySurvivors = builder.onlySurvivors;
        this.command = builder.command;
    }
    
    // Getters
    public ActionType getType() { return type; }
    public int getDelayTicks() { return delayTicks; }
    public String getTitle() { return title; }
    public String getSubtitle() { return subtitle; }
    public int getFadeIn() { return fadeIn; }
    public int getStay() { return stay; }
    public int getFadeOut() { return fadeOut; }
    public String getSoundKey() { return soundKey; }
    public float getVolume() { return volume; }
    public float getPitch() { return pitch; }
    public String getEffectType() { return effectType; }
    public int getCount() { return count; }
    public List<String> getLines() { return lines; }
    public int getDelayBetweenLines() { return delayBetweenLines; }
    public String getSlot() { return slot; }
    public String getItem() { return item; }
    public Map<String, Integer> getEnchantments() { return enchantments; }
    public String getMobType() { return mobType; }
    public int getMobCount() { return mobCount; }
    public boolean isMobCountPerPlayer() { return mobCountPerPlayer; }
    public String getItemMaterial() { return itemMaterial; }
    public int getItemAmount() { return itemAmount; }
    public Map<String, Integer> getItemEnchantments() { return itemEnchantments; }
    public String getTargetWorld() { return targetWorld; }
    public Double getTargetX() { return targetX; }
    public Double getTargetY() { return targetY; }
    public Double getTargetZ() { return targetZ; }
    public String getFloorPattern() { return floorPattern; }
    public int getCcAmount() { return ccAmount; }
    public boolean isOnlySurvivors() { return onlySurvivors; }
    public String getCommand() { return command; }
    
    /**
     * Builder for creating actions.
     */
    public static class Builder {
        private ActionType type;
        private int delayTicks = 0;
        private String title;
        private String subtitle;
        private int fadeIn = 10;
        private int stay = 70;
        private int fadeOut = 20;
        private String soundKey;
        private float volume = 1.0f;
        private float pitch = 1.0f;
        private String effectType;
        private int count = 1;
        private List<String> lines;
        private int delayBetweenLines = 40;
        private String slot;
        private String item;
        private Map<String, Integer> enchantments;
        private String mobType;
        private int mobCount = 1;
        private boolean mobCountPerPlayer = false;
        private String itemMaterial;
        private int itemAmount = 1;
        private Map<String, Integer> itemEnchantments;
        private String targetWorld;
        private Double targetX;
        private Double targetY;
        private Double targetZ;
        private String floorPattern;
        private int ccAmount = 0;
        private boolean onlySurvivors = true;
        private String command;
        
        public Builder type(ActionType type) { this.type = type; return this; }
        public Builder delayTicks(int ticks) { this.delayTicks = ticks; return this; }
        public Builder title(String title) { this.title = title; return this; }
        public Builder subtitle(String subtitle) { this.subtitle = subtitle; return this; }
        public Builder fadeIn(int fadeIn) { this.fadeIn = fadeIn; return this; }
        public Builder stay(int stay) { this.stay = stay; return this; }
        public Builder fadeOut(int fadeOut) { this.fadeOut = fadeOut; return this; }
        public Builder soundKey(String key) { this.soundKey = key; return this; }
        public Builder volume(float volume) { this.volume = volume; return this; }
        public Builder pitch(float pitch) { this.pitch = pitch; return this; }
        public Builder effectType(String type) { this.effectType = type; return this; }
        public Builder count(int count) { this.count = count; return this; }
        public Builder lines(List<String> lines) { this.lines = lines; return this; }
        public Builder delayBetweenLines(int ticks) { this.delayBetweenLines = ticks; return this; }
        public Builder slot(String slot) { this.slot = slot; return this; }
        public Builder item(String item) { this.item = item; return this; }
        public Builder enchantments(Map<String, Integer> enchants) { this.enchantments = enchants; return this; }
        public Builder mobType(String type) { this.mobType = type; return this; }
        public Builder mobCount(int count) { this.mobCount = count; return this; }
        public Builder mobCountPerPlayer(boolean perPlayer) { this.mobCountPerPlayer = perPlayer; return this; }
        public Builder itemMaterial(String material) { this.itemMaterial = material; return this; }
        public Builder itemAmount(int amount) { this.itemAmount = amount; return this; }
        public Builder itemEnchantments(Map<String, Integer> enchants) { this.itemEnchantments = enchants; return this; }
        public Builder targetWorld(String world) { this.targetWorld = world; return this; }
        public Builder targetX(Double x) { this.targetX = x; return this; }
        public Builder targetY(Double y) { this.targetY = y; return this; }
        public Builder targetZ(Double z) { this.targetZ = z; return this; }
        public Builder floorPattern(String pattern) { this.floorPattern = pattern; return this; }
        public Builder ccAmount(int amount) { this.ccAmount = amount; return this; }
        public Builder onlySurvivors(boolean only) { this.onlySurvivors = only; return this; }
        public Builder command(String cmd) { this.command = cmd; return this; }
        
        public NPCEventAction build() {
            return new NPCEventAction(this);
        }
    }
}

