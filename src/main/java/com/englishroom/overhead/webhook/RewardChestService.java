package com.englishroom.overhead.webhook;

import com.englishroom.overhead.OverheadCursorPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Service for spawning reward chests with holograms and timeouts.
 * Handles the students_rtp_chest reward style.
 */
public class RewardChestService implements Listener {
    
    private final OverheadCursorPlugin plugin;
    private final WebhookConfig config;
    
    // Active reward chests: Location -> RewardChestData
    private final Map<Location, RewardChestData> activeChests = new ConcurrentHashMap<>();
    
    // NamespacedKey for identifying reward chests
    private final NamespacedKey rewardChestKey;
    
    public RewardChestService(OverheadCursorPlugin plugin, WebhookConfig config) {
        this.plugin = plugin;
        this.config = config;
        this.rewardChestKey = new NamespacedKey(plugin, "reward_chest");
    }
    
    /**
     * Initialize the service.
     */
    public void initialize() {
        // Register event listeners
        Bukkit.getPluginManager().registerEvents(this, plugin);
        plugin.getLogger().info("[RewardChest] Service initialized");
    }
    
    /**
     * Spawn a reward chest for a player with RTP in students world.
     * @param player The player to receive the reward
     * @param items The items to place in the chest
     * @param ccAmount Amount of CC to give (given immediately, not in chest)
     * @param message Custom message to show
     */
    public void spawnRewardChest(Player player, List<ItemStack> items, int ccAmount, String message) {
        // Get the students world
        World world = Bukkit.getWorld(config.getRtpWorld());
        if (world == null) {
            plugin.getLogger().warning("[RewardChest] World '" + config.getRtpWorld() + "' not found!");
            // Fall back to player's current world
            world = player.getWorld();
        }
        
        // Find a safe random location
        Location rtpLocation = findSafeLocation(world);
        if (rtpLocation == null) {
            plugin.getLogger().warning("[RewardChest] Could not find safe location for " + player.getName());
            // Give items directly to inventory as fallback
            giveItemsDirectly(player, items, ccAmount, message);
            return;
        }
        
        // Teleport player
        final Location finalLocation = rtpLocation;
        final World finalWorld = world;
        
        Bukkit.getScheduler().runTask(plugin, () -> {
            player.teleport(finalLocation);
            
            // Small delay to ensure player has loaded
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                // Place chest in front of player
                Location chestLoc = findChestLocation(player);
                if (chestLoc == null) {
                    giveItemsDirectly(player, items, ccAmount, message);
                    return;
                }
                
                // Place the chest block
                Block chestBlock = chestLoc.getBlock();
                chestBlock.setType(Material.CHEST);
                
                // Get chest inventory and fill it
                if (chestBlock.getState() instanceof Chest chest) {
                    Inventory chestInv = chest.getBlockInventory();
                    for (ItemStack item : items) {
                        if (item != null) {
                            chestInv.addItem(item.clone());
                        }
                    }
                }
                
                // Give CC immediately (not in chest)
                if (ccAmount > 0) {
                    plugin.addCCToPlayer(player.getUniqueId(), player.getName(), ccAmount, true);
                }
                
                // Spawn hologram above chest
                String overheadName = plugin.getStoredText(player.getUniqueId());
                if (overheadName == null || overheadName.equals("NEW")) {
                    overheadName = player.getName();
                }
                
                ArmorStand hologram = spawnHologram(chestLoc, overheadName, config.getChestTimeoutSeconds());
                
                // Create chest data
                RewardChestData chestData = new RewardChestData(
                        player.getUniqueId(),
                        chestLoc,
                        hologram,
                        System.currentTimeMillis(),
                        config.getChestTimeoutSeconds()
                );
                activeChests.put(chestLoc, chestData);
                
                // Start countdown task
                startCountdownTask(chestData);
                
                // Play effects
                playSpawnEffects(player, chestLoc);
                
                // Show message
                if (message != null && !message.isEmpty()) {
                    player.sendMessage(Component.text(message).color(NamedTextColor.GREEN));
                }
                
                plugin.getLogger().info("[RewardChest] Spawned reward chest for " + player.getName() + 
                        " at " + chestLoc.getBlockX() + ", " + chestLoc.getBlockY() + ", " + chestLoc.getBlockZ());
                
            }, 10L); // 0.5 second delay
        });
    }
    
    /**
     * Find a safe location in the configured RTP area.
     */
    private Location findSafeLocation(World world) {
        int centerX = config.getRtpCenterX();
        int centerZ = config.getRtpCenterZ();
        int radius = config.getRtpRadius();
        
        // Try up to 50 times to find a safe spot
        for (int attempts = 0; attempts < 50; attempts++) {
            int x = centerX + ThreadLocalRandom.current().nextInt(-radius, radius + 1);
            int z = centerZ + ThreadLocalRandom.current().nextInt(-radius, radius + 1);
            
            // Get highest block at this location
            int y = world.getHighestBlockYAt(x, z);
            
            // Check if within Y bounds
            if (y < config.getRtpMinY() || y > config.getRtpMaxY()) {
                continue;
            }
            
            Location loc = new Location(world, x + 0.5, y + 1, z + 0.5);
            Block groundBlock = loc.clone().subtract(0, 1, 0).getBlock();
            Block feetBlock = loc.getBlock();
            Block headBlock = loc.clone().add(0, 1, 0).getBlock();
            
            // Check if safe (solid ground, air for player)
            if (groundBlock.getType().isSolid() && 
                !groundBlock.isLiquid() &&
                feetBlock.getType().isAir() && 
                headBlock.getType().isAir()) {
                return loc;
            }
        }
        
        return null;
    }
    
    /**
     * Find a location for the chest in front of the player.
     */
    private Location findChestLocation(Player player) {
        Location playerLoc = player.getLocation();
        
        // Try in front of player first
        BlockFace facing = getCardinalDirection(playerLoc.getYaw());
        Location chestLoc = playerLoc.getBlock().getRelative(facing).getLocation();
        
        if (isValidChestLocation(chestLoc)) {
            return chestLoc;
        }
        
        // Try other directions
        BlockFace[] directions = {BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};
        for (BlockFace dir : directions) {
            chestLoc = playerLoc.getBlock().getRelative(dir).getLocation();
            if (isValidChestLocation(chestLoc)) {
                return chestLoc;
            }
        }
        
        // Try at player's feet
        chestLoc = playerLoc.getBlock().getLocation();
        if (isValidChestLocation(chestLoc)) {
            return chestLoc;
        }
        
        return null;
    }
    
    private boolean isValidChestLocation(Location loc) {
        Block block = loc.getBlock();
        Block below = block.getRelative(BlockFace.DOWN);
        return block.getType().isAir() && below.getType().isSolid();
    }
    
    private BlockFace getCardinalDirection(float yaw) {
        float rotation = (yaw - 90) % 360;
        if (rotation < 0) rotation += 360;
        
        if (rotation >= 315 || rotation < 45) return BlockFace.WEST;
        if (rotation >= 45 && rotation < 135) return BlockFace.NORTH;
        if (rotation >= 135 && rotation < 225) return BlockFace.EAST;
        return BlockFace.SOUTH;
    }
    
    /**
     * Spawn a hologram (invisible armor stand with custom name).
     */
    private ArmorStand spawnHologram(Location chestLoc, String playerName, int timeoutSeconds) {
        Location hologramLoc = chestLoc.clone().add(0.5, 1.5, 0.5);
        
        ArmorStand hologram = (ArmorStand) chestLoc.getWorld().spawnEntity(hologramLoc, EntityType.ARMOR_STAND);
        hologram.setVisible(false);
        hologram.setGravity(false);
        hologram.setMarker(true);
        hologram.setSmall(true);
        hologram.setCustomNameVisible(true);
        
        // Set initial name with countdown
        updateHologramName(hologram, playerName, timeoutSeconds);
        
        // Store owner in PDC
        hologram.getPersistentDataContainer().set(rewardChestKey, PersistentDataType.STRING, "hologram");
        
        return hologram;
    }
    
    /**
     * Update hologram name with current countdown.
     */
    private void updateHologramName(ArmorStand hologram, String playerName, int secondsRemaining) {
        Component name = Component.text("🎁 ")
                .color(NamedTextColor.GOLD)
                .append(Component.text(playerName)
                        .color(NamedTextColor.YELLOW)
                        .decoration(TextDecoration.BOLD, true))
                .append(Component.text(" 🎁")
                        .color(NamedTextColor.GOLD));
        
        hologram.customName(name);
        
        // Add countdown line (spawn second armor stand below)
        // For simplicity, we'll update the single hologram with countdown info
    }
    
    /**
     * Start the countdown task for a reward chest.
     */
    private void startCountdownTask(RewardChestData chestData) {
        BukkitTask task = new BukkitRunnable() {
            int secondsRemaining = chestData.timeoutSeconds;
            
            @Override
            public void run() {
                // Check if chest still exists
                if (!activeChests.containsKey(chestData.location)) {
                    cancel();
                    return;
                }
                
                secondsRemaining--;
                
                // Update hologram with countdown
                if (chestData.hologram != null && !chestData.hologram.isDead()) {
                    String playerName = plugin.getStoredText(chestData.ownerUuid);
                    if (playerName == null) playerName = "Unknown";
                    
                    NamedTextColor countdownColor = secondsRemaining <= 10 ? NamedTextColor.RED : 
                            secondsRemaining <= 30 ? NamedTextColor.YELLOW : NamedTextColor.GREEN;
                    
                    Component name = Component.text("🎁 ")
                            .color(NamedTextColor.GOLD)
                            .append(Component.text(playerName)
                                    .color(NamedTextColor.YELLOW)
                                    .decoration(TextDecoration.BOLD, true))
                            .append(Component.text(" | ")
                                    .color(NamedTextColor.GRAY))
                            .append(Component.text(secondsRemaining + "s")
                                    .color(countdownColor));
                    
                    chestData.hologram.customName(name);
                }
                
                // Time's up - remove chest and contents
                if (secondsRemaining <= 0) {
                    removeRewardChest(chestData.location, true);
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 20L, 20L); // Run every second
        
        chestData.countdownTask = task;
    }
    
    /**
     * Remove a reward chest.
     * @param location The chest location
     * @param timeout Whether this is due to timeout (will delete contents)
     */
    public void removeRewardChest(Location location, boolean timeout) {
        RewardChestData chestData = activeChests.remove(location);
        if (chestData == null) {
            return;
        }
        
        // Cancel countdown task
        if (chestData.countdownTask != null) {
            chestData.countdownTask.cancel();
        }
        
        // Remove hologram
        if (chestData.hologram != null && !chestData.hologram.isDead()) {
            chestData.hologram.remove();
        }
        
        // Remove chest block
        Block block = location.getBlock();
        if (block.getType() == Material.CHEST) {
            // If timeout, contents are lost
            if (timeout) {
                // Clear inventory first
                if (block.getState() instanceof Chest chest) {
                    chest.getBlockInventory().clear();
                }
                
                // Notify player if online
                Player owner = Bukkit.getPlayer(chestData.ownerUuid);
                if (owner != null && owner.isOnline()) {
                    owner.sendMessage(Component.text("⏰ הזמן נגמר! תיבת הפרס נעלמה.")
                            .color(NamedTextColor.RED));
                    owner.playSound(owner.getLocation(), Sound.BLOCK_CHEST_CLOSE, 1.0f, 0.5f);
                }
            }
            
            block.setType(Material.AIR);
        }
        
        plugin.getLogger().info("[RewardChest] Removed chest at " + 
                location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ() +
                (timeout ? " (timeout)" : " (emptied)"));
    }
    
    /**
     * Give items directly to player's inventory (fallback).
     */
    private void giveItemsDirectly(Player player, List<ItemStack> items, int ccAmount, String message) {
        for (ItemStack item : items) {
            if (item != null) {
                HashMap<Integer, ItemStack> overflow = player.getInventory().addItem(item.clone());
                // Drop overflow items at player's feet
                for (ItemStack dropped : overflow.values()) {
                    player.getWorld().dropItem(player.getLocation(), dropped);
                }
            }
        }
        
        if (ccAmount > 0) {
            plugin.addCCToPlayer(player.getUniqueId(), player.getName(), ccAmount, true);
        }
        
        if (message != null && !message.isEmpty()) {
            player.sendMessage(Component.text(message).color(NamedTextColor.GREEN));
        }
        
        player.sendMessage(Component.text("הפרס נוסף ישירות לתיק שלך!")
                .color(NamedTextColor.YELLOW));
    }
    
    /**
     * Play effects when chest spawns.
     */
    private void playSpawnEffects(Player player, Location chestLoc) {
        World world = chestLoc.getWorld();
        if (world == null) return;
        
        // Particles
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, chestLoc.clone().add(0.5, 1, 0.5), 30, 0.5, 0.5, 0.5, 0.1);
        world.spawnParticle(Particle.END_ROD, chestLoc.clone().add(0.5, 1, 0.5), 20, 0.3, 0.5, 0.3, 0.05);
        
        // Sounds
        player.playSound(chestLoc, Sound.BLOCK_CHEST_OPEN, 1.0f, 1.0f);
        player.playSound(chestLoc, Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.2f);
        player.playSound(chestLoc, Sound.BLOCK_NOTE_BLOCK_CHIME, 1.0f, 1.0f);
    }
    
    // ==================== Event Handlers ====================
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onChestOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;
        if (!(event.getInventory().getHolder() instanceof Chest chest)) return;
        
        Location chestLoc = chest.getLocation();
        RewardChestData chestData = activeChests.get(chestLoc);
        
        if (chestData == null) return;
        
        // Check if player is the owner
        if (!chestData.ownerUuid.equals(player.getUniqueId())) {
            event.setCancelled(true);
            player.sendMessage(Component.text("זו לא התיבה שלך!")
                    .color(NamedTextColor.RED));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
        }
    }
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onChestClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;
        if (!(event.getInventory().getHolder() instanceof Chest chest)) return;
        
        Location chestLoc = chest.getLocation();
        RewardChestData chestData = activeChests.get(chestLoc);
        
        if (chestData == null) return;
        
        // Check if chest is empty
        Inventory inv = chest.getBlockInventory();
        boolean isEmpty = true;
        for (ItemStack item : inv.getContents()) {
            if (item != null && item.getType() != Material.AIR) {
                isEmpty = false;
                break;
            }
        }
        
        if (isEmpty) {
            // Chest emptied - remove it
            removeRewardChest(chestLoc, false);
            player.sendMessage(Component.text("✓ קיבלת את כל הפרסים!")
                    .color(NamedTextColor.GREEN));
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.5f, 1.5f);
        }
    }
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onChestBreak(BlockBreakEvent event) {
        Location loc = event.getBlock().getLocation();
        
        if (activeChests.containsKey(loc)) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(Component.text("אתה לא יכול לשבור תיבת פרס!")
                    .color(NamedTextColor.RED));
        }
    }
    
    /**
     * Shutdown - remove all active chests.
     */
    public void shutdown() {
        for (Location loc : new ArrayList<>(activeChests.keySet())) {
            removeRewardChest(loc, false);
        }
        activeChests.clear();
    }
    
    /**
     * Data class for tracking active reward chests.
     */
    private static class RewardChestData {
        final UUID ownerUuid;
        final Location location;
        final ArmorStand hologram;
        final long createdAt;
        final int timeoutSeconds;
        BukkitTask countdownTask;
        
        RewardChestData(UUID ownerUuid, Location location, ArmorStand hologram, long createdAt, int timeoutSeconds) {
            this.ownerUuid = ownerUuid;
            this.location = location;
            this.hologram = hologram;
            this.createdAt = createdAt;
            this.timeoutSeconds = timeoutSeconds;
        }
    }
}

