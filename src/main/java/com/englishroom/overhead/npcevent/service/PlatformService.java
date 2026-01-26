package com.englishroom.overhead.npcevent.service;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.npcevent.model.NPCEventConfig;
import com.englishroom.overhead.npcevent.model.NPCEventSession;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service for generating and managing temporary platforms for NPC events.
 * Handles position allocation to prevent overlapping platforms in the same world.
 */
public class PlatformService {
    
    private final OverheadCursorPlugin plugin;
    
    // Track used platform positions per world to avoid overlap
    // Key: world name, Value: map of position index to session ID
    private final Map<String, Map<Integer, String>> worldPlatformAllocations = new ConcurrentHashMap<>();
    
    // Platform grid spacing (platforms are spaced this far apart)
    private static final int PLATFORM_SPACING = 100;
    
    // Base Y level for platforms in void worlds
    private static final int PLATFORM_Y = 64;
    
    // Grid size (how many platforms per row before wrapping)
    private static final int GRID_SIZE = 10;
    
    public PlatformService(OverheadCursorPlugin plugin) {
        this.plugin = plugin;
    }
    
    /**
     * Generate a platform for the session.
     * Automatically allocates a unique position in the world.
     * 
     * @param session The event session
     * @param world The world to generate in
     * @return The platform origin location (corner)
     */
    public Location generatePlatform(NPCEventSession session, World world) {
        NPCEventConfig config = session.getConfig();
        
        // Allocate a unique position
        Location origin = allocatePlatformPosition(session.getSessionId(), world, config);
        session.setPlatformOrigin(origin);
        
        int sizeX = config.getPlatformSizeX();
        int sizeZ = config.getPlatformSizeZ();
        int wallHeight = config.getWallHeight();
        
        Material floorMaterial = parseMaterial(config.getFloorMaterial(), Material.STONE);
        Material wallMaterial = parseMaterial(config.getWallMaterial(), Material.BARRIER);
        
        // Generate floor
        for (int x = 0; x < sizeX; x++) {
            for (int z = 0; z < sizeZ; z++) {
                Location blockLoc = origin.clone().add(x, 0, z);
                storeAndSetBlock(session, blockLoc, floorMaterial);
            }
        }
        
        // Generate walls (barrier blocks around the perimeter)
        for (int y = 1; y <= wallHeight; y++) {
            // North wall (z = -1)
            for (int x = -1; x <= sizeX; x++) {
                Location blockLoc = origin.clone().add(x, y, -1);
                storeAndSetBlock(session, blockLoc, wallMaterial);
            }
            // South wall (z = sizeZ)
            for (int x = -1; x <= sizeX; x++) {
                Location blockLoc = origin.clone().add(x, y, sizeZ);
                storeAndSetBlock(session, blockLoc, wallMaterial);
            }
            // West wall (x = -1)
            for (int z = 0; z < sizeZ; z++) {
                Location blockLoc = origin.clone().add(-1, y, z);
                storeAndSetBlock(session, blockLoc, wallMaterial);
            }
            // East wall (x = sizeX)
            for (int z = 0; z < sizeZ; z++) {
                Location blockLoc = origin.clone().add(sizeX, y, z);
                storeAndSetBlock(session, blockLoc, wallMaterial);
            }
        }
        
        // Generate ceiling (barrier blocks)
        for (int x = -1; x <= sizeX; x++) {
            for (int z = -1; z <= sizeZ; z++) {
                Location blockLoc = origin.clone().add(x, wallHeight + 1, z);
                storeAndSetBlock(session, blockLoc, wallMaterial);
            }
        }
        
        // Generate floor barrier (below the floor to prevent falling)
        for (int x = -1; x <= sizeX; x++) {
            for (int z = -1; z <= sizeZ; z++) {
                Location blockLoc = origin.clone().add(x, -1, z);
                storeAndSetBlock(session, blockLoc, Material.BARRIER);
            }
        }
        
        plugin.getLogger().info("Generated platform for session " + session.getSessionId() + 
                " at " + origin.getBlockX() + ", " + origin.getBlockY() + ", " + origin.getBlockZ());
        
        return origin;
    }
    
    /**
     * Set floor pattern for question phase (half green, half red wool).
     * 
     * @param session The event session
     * @param pattern The pattern type (HALF_GREEN_RED, FULL_GREEN, FULL_RED, etc.)
     */
    public void setFloorPattern(NPCEventSession session, String pattern) {
        Location origin = session.getPlatformOrigin();
        if (origin == null) return;
        
        NPCEventConfig config = session.getConfig();
        int sizeX = config.getPlatformSizeX();
        int sizeZ = config.getPlatformSizeZ();
        int halfX = sizeX / 2;
        
        if ("HALF_GREEN_RED".equalsIgnoreCase(pattern) || "QUESTION".equalsIgnoreCase(pattern)) {
            // Left half green, right half red
            for (int x = 0; x < sizeX; x++) {
                for (int z = 0; z < sizeZ; z++) {
                    Location blockLoc = origin.clone().add(x, 0, z);
                    Material material = (x < halfX) ? Material.GREEN_WOOL : Material.RED_WOOL;
                    storeAndSetBlock(session, blockLoc, material);
                }
            }
        } else if ("FULL_GREEN".equalsIgnoreCase(pattern)) {
            setFullFloor(session, Material.GREEN_WOOL);
        } else if ("FULL_RED".equalsIgnoreCase(pattern)) {
            setFullFloor(session, Material.RED_WOOL);
        } else if ("RESET".equalsIgnoreCase(pattern) || "ORIGINAL".equalsIgnoreCase(pattern)) {
            Material floorMaterial = parseMaterial(config.getFloorMaterial(), Material.STONE);
            setFullFloor(session, floorMaterial);
        }
    }
    
    /**
     * Set entire floor to a single material.
     */
    private void setFullFloor(NPCEventSession session, Material material) {
        Location origin = session.getPlatformOrigin();
        if (origin == null) return;
        
        NPCEventConfig config = session.getConfig();
        int sizeX = config.getPlatformSizeX();
        int sizeZ = config.getPlatformSizeZ();
        
        for (int x = 0; x < sizeX; x++) {
            for (int z = 0; z < sizeZ; z++) {
                Location blockLoc = origin.clone().add(x, 0, z);
                storeAndSetBlock(session, blockLoc, material);
            }
        }
    }
    
    /**
     * Clean up the platform (restore original blocks).
     */
    public void cleanupPlatform(NPCEventSession session) {
        // Restore platform blocks
        for (Map.Entry<Location, Material> entry : session.getOriginalBlocks().entrySet()) {
            entry.getKey().getBlock().setType(entry.getValue());
        }
        session.getOriginalBlocks().clear();
        
        // Release platform allocation
        releasePlatformPosition(session);
        
        plugin.getLogger().info("Cleaned up platform for session " + session.getSessionId());
    }
    
    /**
     * Get spawn location for players (center of platform, on the floor).
     */
    public Location getPlayerSpawnLocation(NPCEventSession session) {
        Location origin = session.getPlatformOrigin();
        if (origin == null) return null;
        
        NPCEventConfig config = session.getConfig();
        int centerX = config.getPlatformSizeX() / 2;
        int centerZ = config.getPlatformSizeZ() / 2;
        
        return origin.clone().add(centerX + 0.5, 1, centerZ + 0.5);
    }
    
    /**
     * Get spawn location for NPC (offset from center).
     */
    public Location getNPCSpawnLocation(NPCEventSession session) {
        Location origin = session.getPlatformOrigin();
        if (origin == null) return null;
        
        NPCEventConfig config = session.getConfig();
        int offsetX = config.getPlatformSizeX() / 4;
        int centerZ = config.getPlatformSizeZ() / 2;
        
        return origin.clone().add(offsetX + 0.5, 1, centerZ + 0.5);
    }
    
    /**
     * Check if a location is on the green answer zone.
     */
    public boolean isOnGreenZone(NPCEventSession session, Location location) {
        Location origin = session.getPlatformOrigin();
        if (origin == null) return false;
        
        int relativeX = location.getBlockX() - origin.getBlockX();
        int halfX = session.getConfig().getPlatformSizeX() / 2;
        
        return relativeX < halfX;
    }
    
    /**
     * Check if a location is on the red answer zone.
     */
    public boolean isOnRedZone(NPCEventSession session, Location location) {
        Location origin = session.getPlatformOrigin();
        if (origin == null) return false;
        
        int relativeX = location.getBlockX() - origin.getBlockX();
        int halfX = session.getConfig().getPlatformSizeX() / 2;
        
        return relativeX >= halfX;
    }
    
    /**
     * Get the material the player is standing on.
     */
    public String getStandingMaterial(Location location) {
        Block block = location.clone().add(0, -1, 0).getBlock();
        return block.getType().name();
    }
    
    // ==================== Private Helpers ====================
    
    /**
     * Allocate a unique platform position in the world.
     * Ensures multiple concurrent sessions of the same event get different positions.
     */
    private Location allocatePlatformPosition(String sessionId, World world, NPCEventConfig config) {
        String worldName = world.getName();
        Map<Integer, String> worldAllocations = worldPlatformAllocations.computeIfAbsent(
                worldName, k -> new ConcurrentHashMap<>()
        );
        
        // Find first available slot
        int slot = 0;
        while (worldAllocations.containsKey(slot)) {
            slot++;
        }
        worldAllocations.put(slot, sessionId);
        
        // Calculate position based on slot (grid layout)
        int gridX = slot % GRID_SIZE;
        int gridZ = slot / GRID_SIZE;
        
        int x = gridX * PLATFORM_SPACING;
        int z = gridZ * PLATFORM_SPACING;
        
        // Log when multiple concurrent sessions exist
        int totalPlatforms = worldAllocations.size();
        if (totalPlatforms > 1) {
            plugin.getLogger().info("Multiple concurrent NPC events in " + worldName + 
                    ": " + totalPlatforms + " platforms active. Session " + sessionId + 
                    " allocated to slot " + slot + " at (" + x + ", " + PLATFORM_Y + ", " + z + ")");
        }
        
        return new Location(world, x, PLATFORM_Y, z);
    }
    
    /**
     * Get count of active platforms in a world.
     */
    public int getActivePlatformCount(String worldName) {
        Map<Integer, String> worldAllocations = worldPlatformAllocations.get(worldName);
        return worldAllocations != null ? worldAllocations.size() : 0;
    }
    
    /**
     * Get all active session IDs in a world.
     */
    public Collection<String> getActiveSessionsInWorld(String worldName) {
        Map<Integer, String> worldAllocations = worldPlatformAllocations.get(worldName);
        return worldAllocations != null ? worldAllocations.values() : Collections.emptyList();
    }
    
    /**
     * Release a platform position.
     */
    private void releasePlatformPosition(NPCEventSession session) {
        if (session.getPlatformOrigin() == null) return;
        
        String worldName = session.getPlatformOrigin().getWorld().getName();
        Map<Integer, String> worldAllocations = worldPlatformAllocations.get(worldName);
        if (worldAllocations == null) return;
        
        // Find and remove the allocation for this session
        worldAllocations.entrySet().removeIf(entry -> entry.getValue().equals(session.getSessionId()));
    }
    
    /**
     * Store original block and set new material.
     */
    private void storeAndSetBlock(NPCEventSession session, Location location, Material material) {
        Block block = location.getBlock();
        // Only store if we haven't already stored this location
        if (!session.getOriginalBlocks().containsKey(location)) {
            session.storeOriginalBlock(location, block.getType());
        }
        block.setType(material);
    }
    
    /**
     * Parse material from string with fallback.
     */
    private Material parseMaterial(String materialStr, Material fallback) {
        if (materialStr == null || materialStr.isEmpty()) {
            return fallback;
        }
        try {
            return Material.valueOf(materialStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Invalid material: " + materialStr + ", using " + fallback.name());
            return fallback;
        }
    }
}

