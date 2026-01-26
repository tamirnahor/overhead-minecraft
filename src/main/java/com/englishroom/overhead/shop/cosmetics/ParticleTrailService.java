package com.englishroom.overhead.shop.cosmetics;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.shop.model.PlayerPurchase;
import com.englishroom.overhead.shop.repository.PurchaseRepository;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Service for managing particle trail effects for players with active cosmetic purchases.
 * Particles spawn at player's feet while moving, visible to nearby players within 20 blocks.
 */
public class ParticleTrailService {
    
    private static final double VISIBILITY_RADIUS = 20.0;
    private static final int TICK_INTERVAL = 4; // Every 4 ticks (0.2 seconds)
    private static final double MOVEMENT_THRESHOLD = 0.05; // Minimum movement to trigger particles
    
    private final OverheadCursorPlugin plugin;
    private final PurchaseRepository purchaseRepository;
    
    private BukkitTask particleTask;
    
    // Track last positions to detect movement
    private final Map<UUID, Location> lastPositions = new HashMap<>();
    
    // Particle mappings for each cosmetic item
    // Based on Bukkit/Paper 1.21 Particle enum values
    private static final Map<String, ParticleConfig> PARTICLE_CONFIGS = Map.ofEntries(
            // Basic particles
            Map.entry("particle_stars", new ParticleConfig(Particle.END_ROD, 5, 0.3, 0.1, 0.3, 0.02)),
            Map.entry("particle_hearts", new ParticleConfig(Particle.HEART, 3, 0.3, 0.3, 0.3, 0.0)),
            Map.entry("particle_flames", new ParticleConfig(Particle.FLAME, 8, 0.2, 0.1, 0.2, 0.01)),
            Map.entry("particle_notes", new ParticleConfig(Particle.NOTE, 4, 0.4, 0.2, 0.4, 0.0)),
            Map.entry("particle_sparkle", new ParticleConfig(Particle.ENCHANT, 10, 0.3, 0.5, 0.3, 0.5)),
            // Additional particles from Bukkit API
            Map.entry("particle_smoke", new ParticleConfig(Particle.SMOKE, 6, 0.2, 0.1, 0.2, 0.01)),
            Map.entry("particle_soul", new ParticleConfig(Particle.SOUL, 4, 0.3, 0.2, 0.3, 0.01)),
            Map.entry("particle_soul_fire", new ParticleConfig(Particle.SOUL_FIRE_FLAME, 6, 0.2, 0.1, 0.2, 0.01)),
            Map.entry("particle_portal", new ParticleConfig(Particle.PORTAL, 10, 0.3, 0.5, 0.3, 0.5)),
            Map.entry("particle_witch", new ParticleConfig(Particle.WITCH, 6, 0.3, 0.3, 0.3, 0.0)),
            Map.entry("particle_totem", new ParticleConfig(Particle.TOTEM_OF_UNDYING, 8, 0.3, 0.5, 0.3, 0.3)),
            Map.entry("particle_drip_honey", new ParticleConfig(Particle.DRIPPING_HONEY, 3, 0.3, 0.2, 0.3, 0.0)),
            Map.entry("particle_snowflake", new ParticleConfig(Particle.SNOWFLAKE, 5, 0.3, 0.3, 0.3, 0.02)),
            Map.entry("particle_glow", new ParticleConfig(Particle.GLOW, 6, 0.3, 0.2, 0.3, 0.0)),
            Map.entry("particle_wax_on", new ParticleConfig(Particle.WAX_ON, 5, 0.2, 0.2, 0.2, 0.0)),
            Map.entry("particle_electric", new ParticleConfig(Particle.ELECTRIC_SPARK, 8, 0.3, 0.3, 0.3, 0.05)),
            Map.entry("particle_cherry", new ParticleConfig(Particle.CHERRY_LEAVES, 6, 0.4, 0.3, 0.4, 0.02)),
            Map.entry("particle_crit", new ParticleConfig(Particle.CRIT, 8, 0.3, 0.2, 0.3, 0.1)),
            Map.entry("particle_magic_crit", new ParticleConfig(Particle.ENCHANTED_HIT, 8, 0.3, 0.2, 0.3, 0.1)),
            Map.entry("particle_cloud", new ParticleConfig(Particle.CLOUD, 4, 0.3, 0.1, 0.3, 0.01)),
            Map.entry("particle_lava", new ParticleConfig(Particle.LAVA, 2, 0.2, 0.1, 0.2, 0.0)),
            Map.entry("particle_water", new ParticleConfig(Particle.SPLASH, 8, 0.3, 0.1, 0.3, 0.1)),
            Map.entry("particle_angry", new ParticleConfig(Particle.ANGRY_VILLAGER, 2, 0.3, 0.3, 0.3, 0.0)),
            Map.entry("particle_happy", new ParticleConfig(Particle.HAPPY_VILLAGER, 4, 0.3, 0.3, 0.3, 0.0))
    );
    
    public ParticleTrailService(OverheadCursorPlugin plugin, PurchaseRepository purchaseRepository) {
        this.plugin = plugin;
        this.purchaseRepository = purchaseRepository;
    }
    
    /**
     * Start the particle effect service.
     */
    public void start() {
        if (particleTask != null) {
            particleTask.cancel();
        }
        
        particleTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickParticles, 20L, TICK_INTERVAL);
        plugin.getLogger().info("ParticleTrailService started.");
    }
    
    /**
     * Stop the particle effect service.
     */
    public void stop() {
        if (particleTask != null) {
            particleTask.cancel();
            particleTask = null;
        }
        lastPositions.clear();
        plugin.getLogger().info("ParticleTrailService stopped.");
    }
    
    /**
     * Main tick loop - spawns particles for all eligible players.
     */
    private void tickParticles() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID playerUUID = player.getUniqueId();
            Location currentLocation = player.getLocation();
            
            // Check if player is moving
            Location lastLocation = lastPositions.get(playerUUID);
            boolean isMoving = lastLocation != null && 
                    lastLocation.getWorld() == currentLocation.getWorld() &&
                    lastLocation.distanceSquared(currentLocation) > MOVEMENT_THRESHOLD * MOVEMENT_THRESHOLD;
            
            // Update last position
            lastPositions.put(playerUUID, currentLocation.clone());
            
            // Only spawn particles if moving
            if (!isMoving) {
                continue;
            }
            
            // Check for active AND enabled particle purchases (respects toggle state)
            for (PlayerPurchase purchase : purchaseRepository.getActivePurchasesEnabled(playerUUID)) {
                String itemId = purchase.getItemId();
                ParticleConfig config = PARTICLE_CONFIGS.get(itemId);
                
                if (config != null) {
                    spawnParticlesForPlayer(player, config);
                }
            }
        }
    }
    
    /**
     * Spawn particles at player's location, visible only to nearby players.
     */
    private void spawnParticlesForPlayer(Player player, ParticleConfig config) {
        Location particleLocation = player.getLocation().add(0, 0.1, 0); // Slightly above feet
        
        // Find nearby players to show particles to
        for (Player viewer : player.getWorld().getPlayers()) {
            if (viewer.getLocation().distanceSquared(particleLocation) <= VISIBILITY_RADIUS * VISIBILITY_RADIUS) {
                viewer.spawnParticle(
                        config.particle,
                        particleLocation,
                        config.count,
                        config.offsetX,
                        config.offsetY,
                        config.offsetZ,
                        config.speed
                );
            }
        }
    }
    
    /**
     * Manually activate particles for a player (called on purchase or login).
     * Note: This service automatically checks the repository, so no activation is needed.
     * This method exists for consistency with the service pattern.
     */
    public void activate(Player player, String itemId) {
        // Particles are automatically shown based on repository state
        plugin.getLogger().info("Particle effect " + itemId + " activated for " + player.getName());
    }
    
    /**
     * Clean up when a player quits.
     */
    public void onPlayerQuit(UUID playerUUID) {
        lastPositions.remove(playerUUID);
    }
    
    /**
     * Check if a specific particle cosmetic is active for a player.
     */
    public boolean hasActiveParticle(UUID playerUUID, String particleId) {
        return purchaseRepository.hasActivePurchase(playerUUID, particleId);
    }
    
    /**
     * Get all available particle cosmetic IDs.
     */
    public static java.util.Set<String> getAvailableParticleIds() {
        return PARTICLE_CONFIGS.keySet();
    }
    
    /**
     * Configuration for a particle type.
     */
    private record ParticleConfig(
            Particle particle,
            int count,
            double offsetX,
            double offsetY,
            double offsetZ,
            double speed
    ) {}
}

