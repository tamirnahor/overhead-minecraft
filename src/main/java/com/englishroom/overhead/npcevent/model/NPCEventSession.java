package com.englishroom.overhead.npcevent.model;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Represents an active NPC Event session.
 * Tracks state for a group of players participating in an event.
 */
public class NPCEventSession {
    
    /**
     * Session states.
     */
    public enum SessionState {
        INITIALIZING,   // Setting up platform, teleporting players
        RUNNING,        // Event is active
        PAUSED,         // Event is paused (e.g., during question)
        ENDING,         // Cleanup in progress
        COMPLETED,      // Event finished successfully
        FAILED,         // Event failed (all players died, etc.)
        ABORTED         // Event was manually aborted
    }
    
    /**
     * Player state within the session.
     */
    public enum PlayerState {
        ACTIVE,         // Player is actively participating
        CAGED,          // Player died and is in cage
        DEAD,           // Player is dead (game over mode)
        SPECTATING,     // Player is spectating
        LEFT            // Player left the event
    }
    
    private final String sessionId;
    private final NPCEventConfig config;
    private final UUID initiatorId;             // OP who started the event
    private final Set<UUID> players;            // All participants
    private final Map<UUID, PlayerState> playerStates;
    private final Map<UUID, Location> playerOriginalLocations;
    private final Map<UUID, Integer> playerDeathCounts;
    
    private SessionState state;
    private int currentPhaseIndex;
    private NPCEventPhase currentPhase;
    private Instant startedAt;
    private Instant phaseStartedAt;
    
    // Platform data
    private Location platformOrigin;            // Corner of the platform
    private final Map<Location, org.bukkit.Material> originalBlocks;
    
    // Cage data
    private Location cageLocation;
    private final Map<Location, org.bukkit.Material> cageBlocks;
    
    // NPC data
    private Entity npcEntity;
    private final List<Entity> spawnedMobs;
    private final List<Entity> questionHolograms;  // Track question text displays separately
    
    // Question state
    private boolean questionAnswered;
    private int questionAttempts;
    
    // Completion tracking
    private final Set<UUID> survivors;          // Players who survived to the end
    private boolean rewardGiven;
    
    public NPCEventSession(String sessionId, NPCEventConfig config, UUID initiatorId, Collection<UUID> players) {
        this.sessionId = sessionId;
        this.config = config;
        this.initiatorId = initiatorId;
        this.players = new LinkedHashSet<>(players);
        this.playerStates = new ConcurrentHashMap<>();
        this.playerOriginalLocations = new ConcurrentHashMap<>();
        this.playerDeathCounts = new ConcurrentHashMap<>();
        this.originalBlocks = new ConcurrentHashMap<>();
        this.cageBlocks = new ConcurrentHashMap<>();
        this.spawnedMobs = Collections.synchronizedList(new ArrayList<>());
        this.questionHolograms = Collections.synchronizedList(new ArrayList<>());
        this.survivors = new LinkedHashSet<>(players);
        
        this.state = SessionState.INITIALIZING;
        this.currentPhaseIndex = 0;
        this.startedAt = Instant.now();
        
        // Initialize all players as active
        for (UUID playerId : players) {
            playerStates.put(playerId, PlayerState.ACTIVE);
            playerDeathCounts.put(playerId, 0);
        }
    }
    
    // Session identification
    public String getSessionId() { return sessionId; }
    public NPCEventConfig getConfig() { return config; }
    public UUID getInitiatorId() { return initiatorId; }
    
    // Player management
    public Set<UUID> getPlayers() { return Collections.unmodifiableSet(players); }
    public int getPlayerCount() { return players.size(); }
    
    public PlayerState getPlayerState(UUID playerId) {
        return playerStates.getOrDefault(playerId, PlayerState.LEFT);
    }
    
    public void setPlayerState(UUID playerId, PlayerState state) {
        if (players.contains(playerId)) {
            playerStates.put(playerId, state);
            if (state == PlayerState.DEAD || state == PlayerState.LEFT) {
                survivors.remove(playerId);
            }
        }
    }
    
    public void storePlayerOriginalLocation(UUID playerId, Location location) {
        playerOriginalLocations.put(playerId, location.clone());
    }
    
    public Location getPlayerOriginalLocation(UUID playerId) {
        return playerOriginalLocations.get(playerId);
    }
    
    public int getPlayerDeathCount(UUID playerId) {
        return playerDeathCounts.getOrDefault(playerId, 0);
    }
    
    public void incrementPlayerDeathCount(UUID playerId) {
        playerDeathCounts.merge(playerId, 1, Integer::sum);
    }
    
    public boolean isPlayerActive(UUID playerId) {
        return getPlayerState(playerId) == PlayerState.ACTIVE;
    }
    
    public boolean isPlayerCaged(UUID playerId) {
        return getPlayerState(playerId) == PlayerState.CAGED;
    }
    
    public List<UUID> getActivePlayers() {
        List<UUID> active = new ArrayList<>();
        for (UUID playerId : players) {
            if (isPlayerActive(playerId)) {
                active.add(playerId);
            }
        }
        return active;
    }
    
    public List<UUID> getCagedPlayers() {
        List<UUID> caged = new ArrayList<>();
        for (UUID playerId : players) {
            if (isPlayerCaged(playerId)) {
                caged.add(playerId);
            }
        }
        return caged;
    }
    
    public boolean areAllPlayersCaged() {
        for (UUID playerId : players) {
            PlayerState state = playerStates.get(playerId);
            if (state == PlayerState.ACTIVE) {
                return false;
            }
        }
        return true;
    }
    
    public boolean areAllPlayersDead() {
        for (UUID playerId : players) {
            PlayerState state = playerStates.get(playerId);
            if (state != PlayerState.DEAD && state != PlayerState.LEFT) {
                return false;
            }
        }
        return true;
    }
    
    // Session state
    public SessionState getState() { return state; }
    public void setState(SessionState state) { this.state = state; }
    public boolean isRunning() { return state == SessionState.RUNNING || state == SessionState.PAUSED; }
    public boolean isEnded() { return state == SessionState.COMPLETED || state == SessionState.FAILED || state == SessionState.ABORTED; }
    
    // Phase management
    public int getCurrentPhaseIndex() { return currentPhaseIndex; }
    public NPCEventPhase getCurrentPhase() { return currentPhase; }
    
    public void setCurrentPhase(int index, NPCEventPhase phase) {
        this.currentPhaseIndex = index;
        this.currentPhase = phase;
        this.phaseStartedAt = Instant.now();
        this.questionAnswered = false;
        this.questionAttempts = 0;
    }
    
    public boolean hasNextPhase() {
        return currentPhaseIndex < config.getPhases().size() - 1;
    }
    
    public NPCEventPhase getNextPhase() {
        if (hasNextPhase()) {
            return config.getPhases().get(currentPhaseIndex + 1);
        }
        return null;
    }
    
    // Timing
    public Instant getStartedAt() { return startedAt; }
    public Instant getPhaseStartedAt() { return phaseStartedAt; }
    
    public long getPhaseElapsedTicks() {
        if (phaseStartedAt == null) return 0;
        long millis = Instant.now().toEpochMilli() - phaseStartedAt.toEpochMilli();
        return millis / 50; // Convert to ticks (50ms per tick)
    }
    
    // Platform
    public Location getPlatformOrigin() { return platformOrigin; }
    public void setPlatformOrigin(Location origin) { this.platformOrigin = origin.clone(); }
    
    public Map<Location, org.bukkit.Material> getOriginalBlocks() { return originalBlocks; }
    
    public void storeOriginalBlock(Location location, org.bukkit.Material material) {
        originalBlocks.put(location.clone(), material);
    }
    
    // Cage
    public Location getCageLocation() { return cageLocation; }
    public void setCageLocation(Location location) { this.cageLocation = location.clone(); }
    
    public Map<Location, org.bukkit.Material> getCageBlocks() { return cageBlocks; }
    
    public void storeCageBlock(Location location, org.bukkit.Material material) {
        cageBlocks.put(location.clone(), material);
    }
    
    // NPC
    public Entity getNpcEntity() { return npcEntity; }
    public void setNpcEntity(Entity entity) { this.npcEntity = entity; }
    
    public List<Entity> getSpawnedMobs() { return spawnedMobs; }
    
    public void addSpawnedMob(Entity mob) {
        spawnedMobs.add(mob);
    }
    
    public void removeSpawnedMob(Entity mob) {
        spawnedMobs.remove(mob);
    }
    
    public void clearSpawnedMobs() {
        for (Entity mob : new ArrayList<>(spawnedMobs)) {
            if (mob != null && !mob.isDead()) {
                mob.remove();
            }
        }
        spawnedMobs.clear();
    }
    
    // Question holograms management
    public List<Entity> getQuestionHolograms() { return questionHolograms; }
    
    public void addQuestionHologram(Entity hologram) {
        questionHolograms.add(hologram);
    }
    
    public void clearQuestionHolograms() {
        for (Entity hologram : new ArrayList<>(questionHolograms)) {
            if (hologram != null && !hologram.isDead()) {
                hologram.remove();
            }
        }
        questionHolograms.clear();
    }
    
    // Question state
    public boolean isQuestionAnswered() { return questionAnswered; }
    public void setQuestionAnswered(boolean answered) { this.questionAnswered = answered; }
    
    public int getQuestionAttempts() { return questionAttempts; }
    public void incrementQuestionAttempts() { this.questionAttempts++; }
    
    // Completion
    public Set<UUID> getSurvivors() { return Collections.unmodifiableSet(survivors); }
    public boolean isRewardGiven() { return rewardGiven; }
    public void setRewardGiven(boolean given) { this.rewardGiven = given; }
    
    /**
     * Get the spawn location for players on the platform.
     */
    public Location getPlayerSpawnLocation() {
        if (platformOrigin == null) return null;
        // Spawn in center of platform
        int centerX = config.getPlatformSizeX() / 2;
        int centerZ = config.getPlatformSizeZ() / 2;
        return platformOrigin.clone().add(centerX, 1, centerZ);
    }
    
    /**
     * Get the spawn location for the NPC.
     */
    public Location getNpcSpawnLocation() {
        if (platformOrigin == null) return null;
        // Spawn NPC slightly away from center
        int offsetX = config.getPlatformSizeX() / 4;
        int centerZ = config.getPlatformSizeZ() / 2;
        return platformOrigin.clone().add(offsetX, 1, centerZ);
    }
}

