package com.englishroom.overhead.signinput;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.ProtocolManager;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.events.PacketEvent;
import com.comphenix.protocol.wrappers.BlockPosition;
import com.comphenix.protocol.wrappers.WrappedBlockData;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.logging.Logger;

/**
 * Manages Sign GUI text input using ProtocolLib.
 * Opens a virtual sign editor for players to input text.
 * 
 * ⚠️ WARNING: THIS IMPLEMENTATION IS NOT FULLY WORKING!
 * Known issues:
 * - Text can overflow beyond sign boundaries (no visual border enforcement)
 * - The callback may not be triggered properly when player clicks "Done"
 * - Sign GUI has severe character limits (~15 chars per line, 4 lines max)
 * 
 * TODO: Consider using Writable Book GUI instead, which has:
 * - Better text boundaries and wrapping
 * - Native Paper API support (PlayerEditBookEvent)
 * - No ProtocolLib packet manipulation needed
 * - More space for text input
 * 
 * This class is kept for reference but should not be used in production
 * until the issues are resolved.
 */
public class SignInputManager {
    
    private final Plugin plugin;
    private final Logger logger;
    private ProtocolManager protocolManager;
    private boolean protocolLibAvailable = false;
    
    // Active sign input sessions: playerId -> session data
    private final Map<UUID, SignInputSession> activeSessions = new ConcurrentHashMap<>();
    
    public SignInputManager(Plugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        initialize();
    }
    
    /**
     * Initialize ProtocolLib integration.
     */
    private void initialize() {
        // Check if ProtocolLib is available
        if (Bukkit.getPluginManager().getPlugin("ProtocolLib") == null) {
            logger.warning("ProtocolLib not found! Sign GUI will not be available.");
            return;
        }
        
        try {
            protocolManager = ProtocolLibrary.getProtocolManager();
            registerPacketListener();
            protocolLibAvailable = true;
            logger.info("Sign GUI system initialized with ProtocolLib");
        } catch (Exception e) {
            logger.warning("Failed to initialize ProtocolLib for Sign GUI: " + e.getMessage());
        }
    }
    
    /**
     * Register the packet listener to intercept sign update packets.
     */
    private void registerPacketListener() {
        protocolManager.addPacketListener(new PacketAdapter(plugin, ListenerPriority.NORMAL, 
                PacketType.Play.Client.UPDATE_SIGN) {
            @Override
            public void onPacketReceiving(PacketEvent event) {
                Player player = event.getPlayer();
                UUID playerId = player.getUniqueId();
                
                SignInputSession session = activeSessions.get(playerId);
                if (session == null) {
                    return;
                }
                
                // Cancel the packet (we don't want it to actually update a sign)
                event.setCancelled(true);
                
                // Get the sign lines from the packet
                PacketContainer packet = event.getPacket();
                
                // Extract the lines from the packet
                // In 1.21+, sign text is sent as String[]
                String[] lines;
                try {
                    lines = packet.getStringArrays().read(0);
                } catch (Exception e) {
                    // Fallback for different packet structures
                    try {
                        lines = new String[4];
                        for (int i = 0; i < 4; i++) {
                            lines[i] = packet.getStrings().read(i);
                        }
                    } catch (Exception e2) {
                        logger.warning("Failed to read sign lines from packet: " + e2.getMessage());
                        lines = new String[]{"", "", "", ""};
                    }
                }
                
                // Clean up and process on main thread
                final String[] finalLines = lines;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    handleSignComplete(player, session, finalLines);
                });
            }
        });
    }
    
    /**
     * Handle sign input completion.
     */
    private void handleSignComplete(Player player, SignInputSession session, String[] lines) {
        UUID playerId = player.getUniqueId();
        
        // Remove the session
        activeSessions.remove(playerId);
        
        // Send block change to remove the fake sign
        sendFakeBlockRemove(player, session.getSignLocation());
        
        // Trigger the callback
        if (session.getCallback() != null) {
            session.getCallback().accept(player, lines);
        }
    }
    
    /**
     * Check if ProtocolLib is available.
     */
    public boolean isAvailable() {
        return protocolLibAvailable;
    }
    
    /**
     * Open a sign GUI for the player.
     * 
     * @param player The player to open the sign for
     * @param defaultLines Default text to show on the sign (4 lines max)
     * @param callback Callback when player submits the sign (receives player and 4 lines)
     * @return true if sign was opened, false if not available
     */
    public boolean openSignInput(Player player, String[] defaultLines, BiConsumer<Player, String[]> callback) {
        if (!protocolLibAvailable) {
            return false;
        }
        
        UUID playerId = player.getUniqueId();
        
        // Cancel any existing session
        activeSessions.remove(playerId);
        
        // Calculate sign position (below the player, out of view)
        Location signLoc = player.getLocation().clone();
        signLoc.setY(Math.max(signLoc.getY() - 5, player.getWorld().getMinHeight()));
        
        // Ensure default lines array is properly sized
        String[] lines = new String[4];
        for (int i = 0; i < 4; i++) {
            if (defaultLines != null && i < defaultLines.length && defaultLines[i] != null) {
                lines[i] = defaultLines[i];
            } else {
                lines[i] = "";
            }
        }
        
        // Create session
        SignInputSession session = new SignInputSession(playerId, signLoc, lines, callback);
        activeSessions.put(playerId, session);
        
        // Send fake sign block to client
        sendFakeSign(player, signLoc, lines);
        
        // Open the sign editor
        openSignEditor(player, signLoc);
        
        return true;
    }
    
    /**
     * Send a fake sign block to the player.
     */
    private void sendFakeSign(Player player, Location location, String[] lines) {
        try {
            BlockPosition blockPos = new BlockPosition(
                    location.getBlockX(), 
                    location.getBlockY(), 
                    location.getBlockZ()
            );
            
            // Send block change packet
            PacketContainer blockChange = protocolManager.createPacket(PacketType.Play.Server.BLOCK_CHANGE);
            blockChange.getBlockPositionModifier().write(0, blockPos);
            blockChange.getBlockData().write(0, WrappedBlockData.createData(Material.OAK_SIGN));
            protocolManager.sendServerPacket(player, blockChange);
            
            // Send sign update packet with default text
            // Note: In 1.20+, we need to use TileEntityData packet
            sendSignUpdate(player, location, lines);
            
        } catch (Exception e) {
            logger.warning("Failed to send fake sign: " + e.getMessage());
        }
    }
    
    /**
     * Send sign text update to the player.
     */
    private void sendSignUpdate(Player player, Location location, String[] lines) {
        try {
            // In modern MC versions, we set the sign data via block entity data
            // For 1.21, we use NBT data in TILE_ENTITY_DATA packet
            
            BlockPosition blockPos = new BlockPosition(
                    location.getBlockX(), 
                    location.getBlockY(), 
                    location.getBlockZ()
            );
            
            // Create the tile entity data packet
            // This is complex and version-specific, so we'll rely on opening the editor
            // The default lines will be visible once player opens the sign editor
            
        } catch (Exception e) {
            logger.warning("Failed to send sign update: " + e.getMessage());
        }
    }
    
    /**
     * Open the sign editor for the player.
     */
    private void openSignEditor(Player player, Location location) {
        try {
            BlockPosition blockPos = new BlockPosition(
                    location.getBlockX(), 
                    location.getBlockY(), 
                    location.getBlockZ()
            );
            
            // Send open sign editor packet
            PacketContainer openSign = protocolManager.createPacket(PacketType.Play.Server.OPEN_SIGN_EDITOR);
            openSign.getBlockPositionModifier().write(0, blockPos);
            
            // In 1.20+, there's a boolean for front/back side of sign
            try {
                openSign.getBooleans().write(0, true); // true = front side
            } catch (Exception ignored) {
                // Older version without front/back
            }
            
            protocolManager.sendServerPacket(player, openSign);
            
        } catch (Exception e) {
            logger.warning("Failed to open sign editor: " + e.getMessage());
        }
    }
    
    /**
     * Remove the fake sign block.
     */
    private void sendFakeBlockRemove(Player player, Location location) {
        try {
            BlockPosition blockPos = new BlockPosition(
                    location.getBlockX(), 
                    location.getBlockY(), 
                    location.getBlockZ()
            );
            
            // Send block change to air (or restore original block)
            PacketContainer blockChange = protocolManager.createPacket(PacketType.Play.Server.BLOCK_CHANGE);
            blockChange.getBlockPositionModifier().write(0, blockPos);
            blockChange.getBlockData().write(0, WrappedBlockData.createData(Material.AIR));
            protocolManager.sendServerPacket(player, blockChange);
            
        } catch (Exception e) {
            logger.warning("Failed to remove fake sign: " + e.getMessage());
        }
    }
    
    /**
     * Cancel any pending sign input for a player.
     */
    public void cancelInput(UUID playerId) {
        SignInputSession session = activeSessions.remove(playerId);
        if (session != null) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                sendFakeBlockRemove(player, session.getSignLocation());
            }
        }
    }
    
    /**
     * Check if a player has a pending sign input.
     */
    public boolean hasPendingInput(UUID playerId) {
        return activeSessions.containsKey(playerId);
    }
    
    /**
     * Clean up when player disconnects.
     */
    public void handlePlayerQuit(UUID playerId) {
        activeSessions.remove(playerId);
    }
    
    /**
     * Shutdown the manager.
     */
    public void shutdown() {
        activeSessions.clear();
    }
    
    /**
     * Inner class to hold sign input session data.
     */
    private static class SignInputSession {
        private final UUID playerId;
        private final Location signLocation;
        private final String[] defaultLines;
        private final BiConsumer<Player, String[]> callback;
        private final long createdAt;
        
        public SignInputSession(UUID playerId, Location signLocation, String[] defaultLines, 
                               BiConsumer<Player, String[]> callback) {
            this.playerId = playerId;
            this.signLocation = signLocation;
            this.defaultLines = defaultLines;
            this.callback = callback;
            this.createdAt = System.currentTimeMillis();
        }
        
        public UUID getPlayerId() {
            return playerId;
        }
        
        public Location getSignLocation() {
            return signLocation;
        }
        
        public String[] getDefaultLines() {
            return defaultLines;
        }
        
        public BiConsumer<Player, String[]> getCallback() {
            return callback;
        }
        
        public long getCreatedAt() {
            return createdAt;
        }
    }
}

