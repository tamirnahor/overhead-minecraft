package com.englishroom.overhead.hud;

import com.englishroom.overhead.OverheadCursorPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Manages the per-player HUD sidebar scoreboard.
 * Shows: Title "מסע האומץ", שם (name), דרגה (rank), CC (coins)
 */
public class HUDManager implements Listener {
    
    private final OverheadCursorPlugin plugin;
    private final Map<UUID, Scoreboard> playerScoreboards = new HashMap<>();
    private final Map<UUID, String[]> lastDisplayedValues = new HashMap<>();
    private BukkitTask updateTask;
    
    // Configuration
    private boolean enabled = true;
    private int updateIntervalTicks = 20;
    private String title = "מסע האומץ";
    
    private static final String OBJECTIVE_NAME = "courage_hud";
    
    public HUDManager(OverheadCursorPlugin plugin) {
        this.plugin = plugin;
    }
    
    /**
     * Initialize the HUD manager and start the update task.
     */
    public void initialize() {
        if (!enabled) {
            return;
        }
        
        // Register events
        Bukkit.getPluginManager().registerEvents(this, plugin);
        
        // Start periodic update task
        startUpdateTask();
        
        // Initialize HUD for all online players
        for (Player player : Bukkit.getOnlinePlayers()) {
            createHUD(player);
        }
        
        plugin.getLogger().info("HUD Manager initialized with " + updateIntervalTicks + " tick update interval.");
    }
    
    /**
     * Shutdown the HUD manager.
     */
    public void shutdown() {
        if (updateTask != null) {
            updateTask.cancel();
            updateTask = null;
        }
        
        // Clear all player scoreboards
        for (Player player : Bukkit.getOnlinePlayers()) {
            removeHUD(player);
        }
        
        playerScoreboards.clear();
        lastDisplayedValues.clear();
    }
    
    /**
     * Set configuration values.
     */
    public void configure(boolean enabled, int updateIntervalTicks, String title) {
        this.enabled = enabled;
        this.updateIntervalTicks = updateIntervalTicks;
        this.title = title;
    }
    
    /**
     * Start the periodic update task.
     */
    private void startUpdateTask() {
        if (updateTask != null) {
            updateTask.cancel();
        }
        
        updateTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!enabled) return;
            
            for (Player player : Bukkit.getOnlinePlayers()) {
                updateHUD(player);
            }
        }, updateIntervalTicks, updateIntervalTicks);
    }
    
    /**
     * Create HUD for a player.
     */
    public void createHUD(Player player) {
        if (!enabled) return;
        
        UUID uuid = player.getUniqueId();
        
        // Create a new scoreboard for this player
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getNewScoreboard();
        
        // Create the objective
        Objective objective = scoreboard.registerNewObjective(
            OBJECTIVE_NAME,
            Criteria.DUMMY,
            Component.text(title)
                .color(NamedTextColor.GOLD)
                .decoration(TextDecoration.BOLD, true)
        );
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        
        playerScoreboards.put(uuid, scoreboard);
        
        // Set the scoreboard to the player
        player.setScoreboard(scoreboard);
        
        // Initial update
        forceUpdateHUD(player);
    }
    
    /**
     * Remove HUD from a player.
     */
    public void removeHUD(Player player) {
        UUID uuid = player.getUniqueId();
        
        playerScoreboards.remove(uuid);
        lastDisplayedValues.remove(uuid);
        
        // Reset to main scoreboard
        player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
    }
    
    /**
     * Update HUD for a player (only if values changed).
     */
    public void updateHUD(Player player) {
        if (!enabled) return;
        
        UUID uuid = player.getUniqueId();
        Scoreboard scoreboard = playerScoreboards.get(uuid);
        
        // If player doesn't have our scoreboard, recreate it
        if (scoreboard == null || player.getScoreboard() != scoreboard) {
            createHUD(player);
            return;
        }
        
        // Get current values
        String overheadName = plugin.getStoredText(uuid);
        if (overheadName == null) overheadName = "NEW";
        
        int rank = plugin.getStoredRank(uuid);
        OverheadCursorPlugin.RankDefinition rankDef = plugin.getRankDefinition(rank);
        long cc = plugin.getStoredCC(uuid);
        
        // Create display strings with rank color applied
        String nameLine = "שם: " + overheadName;
        // Convert &-codes to § for Minecraft and apply to rank name
        String coloredRankName = rankDef.colorCode.replace('&', '§') + rankDef.name;
        String rankLine = "דרגה: " + coloredRankName;
        String ccLine = "¢¢: " + plugin.formatCC(cc);
        
        String[] currentValues = new String[] { nameLine, rankLine, ccLine };
        String[] lastValues = lastDisplayedValues.get(uuid);
        
        // Only update if values changed
        if (lastValues != null && 
            lastValues[0].equals(currentValues[0]) &&
            lastValues[1].equals(currentValues[1]) &&
            lastValues[2].equals(currentValues[2])) {
            return; // No changes
        }
        
        // Update the scoreboard
        updateScoreboardLines(scoreboard, nameLine, rankLine, ccLine);
        lastDisplayedValues.put(uuid, currentValues);
    }
    
    /**
     * Force update HUD for a player (ignores change detection).
     */
    public void forceUpdateHUD(Player player) {
        if (!enabled) return;
        
        UUID uuid = player.getUniqueId();
        Scoreboard scoreboard = playerScoreboards.get(uuid);
        
        if (scoreboard == null) {
            createHUD(player);
            return;
        }
        
        // Get current values
        String overheadName = plugin.getStoredText(uuid);
        if (overheadName == null) overheadName = "NEW";
        
        int rank = plugin.getStoredRank(uuid);
        OverheadCursorPlugin.RankDefinition rankDef = plugin.getRankDefinition(rank);
        long cc = plugin.getStoredCC(uuid);
        
        // Create display strings with rank color applied
        String nameLine = "שם: " + overheadName;
        // Convert &-codes to § for Minecraft and apply to rank name
        String coloredRankName = rankDef.colorCode.replace('&', '§') + rankDef.name;
        String rankLine = "דרגה: " + coloredRankName;
        String ccLine = "¢¢: " + plugin.formatCC(cc);
        
        // Update the scoreboard
        updateScoreboardLines(scoreboard, nameLine, rankLine, ccLine);
        lastDisplayedValues.put(uuid, new String[] { nameLine, rankLine, ccLine });
    }
    
    /**
     * Update scoreboard lines without flicker.
     * Uses a technique to minimize visible changes.
     */
    private void updateScoreboardLines(Scoreboard scoreboard, String nameLine, String rankLine, String ccLine) {
        Objective objective = scoreboard.getObjective(OBJECTIVE_NAME);
        if (objective == null) return;
        
        // Clear old entries by resetting the objective
        // This is the cleanest way to avoid ghost entries
        objective.unregister();
        
        // Recreate objective
        objective = scoreboard.registerNewObjective(
            OBJECTIVE_NAME,
            Criteria.DUMMY,
            Component.text(title)
                .color(NamedTextColor.GOLD)
                .decoration(TextDecoration.BOLD, true)
        );
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        
        // Add blank line at top for spacing (score 4)
        String blankLine = "§r";
        objective.getScore(blankLine).setScore(4);
        
        // Add the three lines (scores 3, 2, 1)
        // Name line in yellow, rank line uses embedded color from rankDef, CC in green
        objective.getScore("§e" + nameLine).setScore(3);
        objective.getScore("§f" + rankLine).setScore(2); // White prefix for "דרגה:", rank name has its own color
        objective.getScore("§a" + ccLine).setScore(1);
    }
    
    /**
     * Refresh HUD for a specific player (called when their data changes).
     */
    public void refreshPlayerHUD(UUID uuid) {
        Player player = Bukkit.getPlayer(uuid);
        if (player != null && player.isOnline()) {
            forceUpdateHUD(player);
        }
    }
    
    // ==================== Event Handlers ====================
    
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        // Delay slightly to ensure player is fully loaded
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (event.getPlayer().isOnline()) {
                createHUD(event.getPlayer());
            }
        }, 5L);
    }
    
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        // Reapply HUD after respawn
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (event.getPlayer().isOnline()) {
                forceUpdateHUD(event.getPlayer());
            }
        }, 5L);
    }
    
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerChangedWorld(PlayerChangedWorldEvent event) {
        // Reapply HUD after world change
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (event.getPlayer().isOnline()) {
                // Re-create HUD to ensure it persists across worlds
                createHUD(event.getPlayer());
            }
        }, 5L);
    }
    
    /**
     * Handle player quit - cleanup.
     */
    public void handlePlayerQuit(UUID uuid) {
        playerScoreboards.remove(uuid);
        lastDisplayedValues.remove(uuid);
    }
    
    /**
     * Check if HUD is enabled.
     */
    public boolean isEnabled() {
        return enabled;
    }
}

