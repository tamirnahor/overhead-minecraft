package com.englishroom.overhead.npcevent.model;

import java.util.List;
import java.util.Map;

/**
 * Represents a complete NPC Event configuration loaded from YML.
 * Each YML file in npc_events/ folder becomes one NPCEventConfig.
 */
public class NPCEventConfig {
    
    private final String id;
    private final String name;
    private final String description;
    
    // World settings
    private final String worldName;
    
    // Platform settings
    private final int platformSizeX;
    private final int platformSizeZ;
    private final String floorMaterial;
    private final String wallMaterial;
    private final int wallHeight;
    
    // Player settings
    private final boolean clearInventory;
    private final boolean giveBookOfCourage;
    private final String gamemode;
    private final boolean allowPvp;
    private final boolean allowBuild;
    private final boolean allowBreak;
    
    // NPC (Zombie) settings
    private final int npcHealth;
    private final double npcSpeed;
    private final double npcDamage;
    private final int npcTotems;
    private final String npcWeapon;
    private final String npcArmor; // NETHERITE, DIAMOND, IRON, etc.
    
    // Sounds
    private final Map<String, String> sounds;
    
    // Phases
    private final List<NPCEventPhase> phases;
    
    // Completion settings
    private final boolean trackCompletion;
    private final boolean oneTimeReward;
    private final boolean allowReplay;
    private final int ccReward;
    private final String returnWorld;
    
    public NPCEventConfig(
            String id, String name, String description,
            String worldName,
            int platformSizeX, int platformSizeZ, String floorMaterial, String wallMaterial, int wallHeight,
            boolean clearInventory, boolean giveBookOfCourage, String gamemode, boolean allowPvp, boolean allowBuild, boolean allowBreak,
            int npcHealth, double npcSpeed, double npcDamage, int npcTotems, String npcWeapon, String npcArmor,
            Map<String, String> sounds,
            List<NPCEventPhase> phases,
            boolean trackCompletion, boolean oneTimeReward, boolean allowReplay, int ccReward, String returnWorld
    ) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.worldName = worldName;
        this.platformSizeX = platformSizeX;
        this.platformSizeZ = platformSizeZ;
        this.floorMaterial = floorMaterial;
        this.wallMaterial = wallMaterial;
        this.wallHeight = wallHeight;
        this.clearInventory = clearInventory;
        this.giveBookOfCourage = giveBookOfCourage;
        this.gamemode = gamemode;
        this.allowPvp = allowPvp;
        this.allowBuild = allowBuild;
        this.allowBreak = allowBreak;
        this.npcHealth = npcHealth;
        this.npcSpeed = npcSpeed;
        this.npcDamage = npcDamage;
        this.npcTotems = npcTotems;
        this.npcWeapon = npcWeapon;
        this.npcArmor = npcArmor;
        this.sounds = sounds;
        this.phases = phases;
        this.trackCompletion = trackCompletion;
        this.oneTimeReward = oneTimeReward;
        this.allowReplay = allowReplay;
        this.ccReward = ccReward;
        this.returnWorld = returnWorld;
    }
    
    // Getters
    public String getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getWorldName() { return worldName; }
    public int getPlatformSizeX() { return platformSizeX; }
    public int getPlatformSizeZ() { return platformSizeZ; }
    public String getFloorMaterial() { return floorMaterial; }
    public String getWallMaterial() { return wallMaterial; }
    public int getWallHeight() { return wallHeight; }
    public boolean isClearInventory() { return clearInventory; }
    public boolean isGiveBookOfCourage() { return giveBookOfCourage; }
    public String getGamemode() { return gamemode; }
    public boolean isAllowPvp() { return allowPvp; }
    public boolean isAllowBuild() { return allowBuild; }
    public boolean isAllowBreak() { return allowBreak; }
    public int getNpcHealth() { return npcHealth; }
    public double getNpcSpeed() { return npcSpeed; }
    public double getNpcDamage() { return npcDamage; }
    public int getNpcTotems() { return npcTotems; }
    public String getNpcWeapon() { return npcWeapon; }
    public String getNpcArmor() { return npcArmor; }
    public Map<String, String> getSounds() { return sounds; }
    public List<NPCEventPhase> getPhases() { return phases; }
    public boolean isTrackCompletion() { return trackCompletion; }
    public boolean isOneTimeReward() { return oneTimeReward; }
    public boolean isAllowReplay() { return allowReplay; }
    public int getCcReward() { return ccReward; }
    public String getReturnWorld() { return returnWorld; }
    
    public String getSound(String key) {
        return sounds != null ? sounds.get(key) : null;
    }
}

