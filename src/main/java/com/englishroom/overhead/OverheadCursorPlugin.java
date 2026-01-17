package com.englishroom.overhead;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class OverheadCursorPlugin extends JavaPlugin implements Listener {

    // Max raytrace distance for detecting players
    private static final double MAX_DISTANCE = 10.0;
    // Raytrace ray size
    private static final double RAY_SIZE = 0.2;
    // Y offset above player's head for the TextDisplay
    private static final double Y_OFFSET = 2.30;

    // Set of viewers (by UUID) who have view mode enabled
    private final Set<UUID> viewersEnabled = new HashSet<>();

    // Map of target player UUID -> their TextDisplay entity
    private final Map<UUID, TextDisplay> targetDisplays = new HashMap<>();

    // Map of viewer UUID -> the target UUID they are currently seeing (for hide/show logic)
    private final Map<UUID, UUID> viewerCurrentTarget = new HashMap<>();

    // Storage for overhead text: target UUID -> raw text with & color codes
    private final Map<UUID, String> storedTexts = new HashMap<>();

    // File for persistence
    private File dataFile;
    private FileConfiguration dataConfig;

    // Task reference for cleanup
    private BukkitTask tickTask;

    @Override
    public void onEnable() {
        // Load stored texts from file
        loadData();

        // Register events
        Bukkit.getPluginManager().registerEvents(this, this);

        // Start the tick task (every tick = 1L delay, 1L period)
        tickTask = Bukkit.getScheduler().runTaskTimer(this, this::onTick, 1L, 1L);

        getLogger().info("OverheadCursor enabled!");
    }

    @Override
    public void onDisable() {
        // Cancel tick task
        if (tickTask != null) {
            tickTask.cancel();
        }

        // Remove all spawned TextDisplays
        for (TextDisplay display : targetDisplays.values()) {
            if (display != null && display.isValid()) {
                display.remove();
            }
        }
        targetDisplays.clear();
        viewersEnabled.clear();
        viewerCurrentTarget.clear();

        getLogger().info("OverheadCursor disabled!");
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!command.getName().equalsIgnoreCase("overhead")) {
            return false;
        }

        // Must be OP
        if (!sender.isOp()) {
            sender.sendMessage(Component.text("§cYou must be an operator to use this command."));
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage(Component.text("§eUsage: /overhead <on|off|set|remove>"));
            return true;
        }

        String subCommand = args[0].toLowerCase();

        switch (subCommand) {
            case "on" -> handleOn(sender);
            case "off" -> handleOff(sender);
            case "set" -> handleSet(sender, args);
            case "remove" -> handleRemove(sender, args);
            default -> sender.sendMessage(Component.text("§eUsage: /overhead <on|off|set|remove>"));
        }

        return true;
    }

    /**
     * Enable overhead view mode for the sender (must be a Player).
     */
    private void handleOn(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("§cThis command can only be used by players."));
            return;
        }

        viewersEnabled.add(player.getUniqueId());
        sender.sendMessage(Component.text("§aOverhead view mode enabled."));
    }

    /**
     * Disable overhead view mode for the sender and hide any currently shown display.
     */
    private void handleOff(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("§cThis command can only be used by players."));
            return;
        }

        viewersEnabled.remove(player.getUniqueId());

        // Hide any display currently being shown to this viewer
        UUID currentTargetUUID = viewerCurrentTarget.remove(player.getUniqueId());
        if (currentTargetUUID != null) {
            TextDisplay display = targetDisplays.get(currentTargetUUID);
            if (display != null && display.isValid()) {
                player.hideEntity(this, display);
            }
        }

        sender.sendMessage(Component.text("§cOverhead view mode disabled."));
    }

    /**
     * Set custom text for a target player.
     * Usage: /overhead set <player> "text with spaces"
     */
    private void handleSet(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(Component.text("§eUsage: /overhead set <player> \"<text>\""));
            return;
        }

        String playerName = args[1];

        // Parse the text (everything after the player name, joined and quotes stripped)
        String rawText = parseQuotedText(args, 2);
        if (rawText == null || rawText.isEmpty()) {
            sender.sendMessage(Component.text("§eUsage: /overhead set <player> \"<text>\""));
            return;
        }

        // Get the target player (online or offline)
        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        UUID targetUUID = target.getUniqueId();

        // Store the text
        storedTexts.put(targetUUID, rawText);
        saveData();

        // Update the display entity if it exists (update the text component)
        TextDisplay display = targetDisplays.get(targetUUID);
        if (display != null && display.isValid()) {
            display.text(translateColorCodes(rawText));
        }

        sender.sendMessage(Component.text("§aOverhead text set for " + playerName + "."));
    }

    /**
     * Remove stored text for a target player and remove their display entity.
     */
    private void handleRemove(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Component.text("§eUsage: /overhead remove <player>"));
            return;
        }

        String playerName = args[1];
        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        UUID targetUUID = target.getUniqueId();

        // Remove stored text
        if (storedTexts.remove(targetUUID) != null) {
            saveData();
        }

        // Remove the display entity
        TextDisplay display = targetDisplays.remove(targetUUID);
        if (display != null && display.isValid()) {
            display.remove();
        }

        // Clear any viewer -> target mappings for this target
        viewerCurrentTarget.entrySet().removeIf(entry -> entry.getValue().equals(targetUUID));

        sender.sendMessage(Component.text("§aOverhead text removed for " + playerName + "."));
    }

    /**
     * Main tick logic: update displays for each viewer with view mode ON.
     */
    private void onTick() {
        // Process each viewer with view mode enabled
        for (UUID viewerUUID : new HashSet<>(viewersEnabled)) {
            Player viewer = Bukkit.getPlayer(viewerUUID);
            if (viewer == null || !viewer.isOnline()) {
                // Viewer is offline, skip (they'll be cleaned up on quit event)
                continue;
            }

            // Must be OP to see displays
            if (!viewer.isOp()) {
                continue;
            }

            // Raytrace to find the player they're looking at
            Player hitPlayer = raytraceForPlayer(viewer);
            UUID previousTargetUUID = viewerCurrentTarget.get(viewerUUID);

            if (hitPlayer != null) {
                UUID hitUUID = hitPlayer.getUniqueId();

                // Check if this player has stored text
                if (storedTexts.containsKey(hitUUID)) {
                    // If viewer was looking at a different target before, hide the old one
                    if (previousTargetUUID != null && !previousTargetUUID.equals(hitUUID)) {
                        hideDisplayFromViewer(viewer, previousTargetUUID);
                    }

                    // Get or create the TextDisplay for this target
                    TextDisplay display = getOrCreateDisplay(hitPlayer);

                    // Update display position
                    updateDisplayPosition(display, hitPlayer);

                    // Show to viewer if not already showing
                    if (!hitUUID.equals(previousTargetUUID)) {
                        viewer.showEntity(this, display);
                        viewerCurrentTarget.put(viewerUUID, hitUUID);
                    }
                } else {
                    // Hit player has no stored text, hide any currently shown
                    if (previousTargetUUID != null) {
                        hideDisplayFromViewer(viewer, previousTargetUUID);
                        viewerCurrentTarget.remove(viewerUUID);
                    }
                }
            } else {
                // No player hit, hide any currently shown
                if (previousTargetUUID != null) {
                    hideDisplayFromViewer(viewer, previousTargetUUID);
                    viewerCurrentTarget.remove(viewerUUID);
                }
            }
        }

        // Update positions of all displays for targets that are online
        for (Map.Entry<UUID, TextDisplay> entry : targetDisplays.entrySet()) {
            Player target = Bukkit.getPlayer(entry.getKey());
            TextDisplay display = entry.getValue();
            if (target != null && target.isOnline() && display != null && display.isValid()) {
                updateDisplayPosition(display, target);
            }
        }
    }

    /**
     * Raytrace from viewer's eye location in their look direction to find a Player.
     */
    private Player raytraceForPlayer(Player viewer) {
        Location eyeLocation = viewer.getEyeLocation();
        World world = viewer.getWorld();

        RayTraceResult result = world.rayTraceEntities(
                eyeLocation,
                eyeLocation.getDirection(),
                MAX_DISTANCE,
                RAY_SIZE,
                entity -> entity instanceof Player && !entity.equals(viewer)
        );

        if (result != null && result.getHitEntity() instanceof Player hitPlayer) {
            return hitPlayer;
        }
        return null;
    }

    /**
     * Hide the display for the given target from the viewer.
     */
    private void hideDisplayFromViewer(Player viewer, UUID targetUUID) {
        TextDisplay display = targetDisplays.get(targetUUID);
        if (display != null && display.isValid()) {
            viewer.hideEntity(this, display);
        }
    }

    /**
     * Get or create a TextDisplay entity for the target player.
     */
    private TextDisplay getOrCreateDisplay(Player target) {
        UUID targetUUID = target.getUniqueId();
        TextDisplay display = targetDisplays.get(targetUUID);

        // Check if display exists and is valid
        if (display != null && display.isValid()) {
            return display;
        }

        // Create a new TextDisplay
        Location spawnLoc = target.getLocation().add(0, Y_OFFSET, 0);
        display = (TextDisplay) target.getWorld().spawnEntity(spawnLoc, EntityType.TEXT_DISPLAY);

        // Configure the display
        display.setVisibleByDefault(false); // Hidden by default, shown per-viewer
        display.setBillboard(Display.Billboard.CENTER);
        display.setShadowed(true);
        display.setSeeThrough(true);
        display.setDefaultBackground(true);
        display.setLineWidth(200);
        display.setTeleportDuration(0); // Instant teleport updates

        // Set the text
        String rawText = storedTexts.get(targetUUID);
        if (rawText != null) {
            display.text(translateColorCodes(rawText));
        }

        targetDisplays.put(targetUUID, display);
        return display;
    }

    /**
     * Update the position of a TextDisplay above the target player.
     */
    private void updateDisplayPosition(TextDisplay display, Player target) {
        Location newLoc = target.getLocation().add(0, Y_OFFSET, 0);
        display.teleport(newLoc);
    }

    /**
     * Translate '&' color codes to Adventure Component.
     */
    private Component translateColorCodes(String text) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(text);
    }

    /**
     * Parse quoted text from command arguments starting at the given index.
     * Joins all arguments and extracts the text between quotes, or returns joined text if no quotes.
     */
    private String parseQuotedText(String[] args, int startIndex) {
        StringBuilder sb = new StringBuilder();
        for (int i = startIndex; i < args.length; i++) {
            if (i > startIndex) sb.append(" ");
            sb.append(args[i]);
        }
        String joined = sb.toString();

        // Try to extract text between quotes
        Pattern pattern = Pattern.compile("\"(.*)\"");
        Matcher matcher = pattern.matcher(joined);
        if (matcher.find()) {
            return matcher.group(1);
        }

        // If no quotes, return the joined text as-is (strip leading/trailing quotes if partial)
        return joined.replace("\"", "").trim();
    }

    /**
     * Handle player quit event.
     */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID playerUUID = player.getUniqueId();

        // If they were a viewer with view mode ON
        if (viewersEnabled.remove(playerUUID)) {
            // Hide any display they were seeing
            UUID targetUUID = viewerCurrentTarget.remove(playerUUID);
            // No need to call hideEntity since player is leaving
        }

        // If they were a target with a display entity:
        // We remove the display entity when the target quits and re-create it when needed.
        // This is the simpler/stabler option as noted in the requirements.
        TextDisplay display = targetDisplays.remove(playerUUID);
        if (display != null && display.isValid()) {
            // First, remove this target from all viewers' current target maps
            viewerCurrentTarget.entrySet().removeIf(entry -> entry.getValue().equals(playerUUID));
            display.remove();
        }
    }

    /**
     * Load stored texts from overhead.yml
     */
    private void loadData() {
        dataFile = new File(getDataFolder(), "overhead.yml");
        if (!dataFile.exists()) {
            dataFile.getParentFile().mkdirs();
            try {
                dataFile.createNewFile();
            } catch (IOException e) {
                getLogger().warning("Could not create overhead.yml: " + e.getMessage());
            }
        }

        dataConfig = YamlConfiguration.loadConfiguration(dataFile);

        // Load players section
        if (dataConfig.isConfigurationSection("players")) {
            for (String uuidStr : dataConfig.getConfigurationSection("players").getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(uuidStr);
                    String text = dataConfig.getString("players." + uuidStr);
                    if (text != null && !text.isEmpty()) {
                        storedTexts.put(uuid, text);
                    }
                } catch (IllegalArgumentException e) {
                    getLogger().warning("Invalid UUID in overhead.yml: " + uuidStr);
                }
            }
        }

        getLogger().info("Loaded " + storedTexts.size() + " overhead texts.");
    }

    /**
     * Save stored texts to overhead.yml
     */
    private void saveData() {
        // Clear existing players section
        dataConfig.set("players", null);

        // Write all stored texts
        for (Map.Entry<UUID, String> entry : storedTexts.entrySet()) {
            dataConfig.set("players." + entry.getKey().toString(), entry.getValue());
        }

        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            getLogger().warning("Could not save overhead.yml: " + e.getMessage());
        }
    }
}

