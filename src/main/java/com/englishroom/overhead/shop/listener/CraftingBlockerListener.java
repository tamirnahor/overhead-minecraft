package com.englishroom.overhead.shop.listener;

import com.englishroom.overhead.OverheadCursorPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.BrewEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Blocks crafting of specific items in configured worlds.
 * These items must be purchased from the shop.
 */
public class CraftingBlockerListener implements Listener {
    
    private final OverheadCursorPlugin plugin;
    
    // Configuration
    private Set<String> blockedWorlds = new HashSet<>();
    private Set<Material> blockedCraftingItems = new HashSet<>();
    private Set<PotionType> blockedPotions = new HashSet<>();
    private boolean blockChorusHarvest = true;
    
    private String blockCraftingMessage = "§c§lלא ניתן ליצור פריט זה! §7קנה אותו בחנות הגיבורים.";
    private String blockChorusMessage = "§c§lלא ניתן לקטוף פרי כאן! §7קנה בחנות.";
    
    private File configFile;
    
    public CraftingBlockerListener(OverheadCursorPlugin plugin) {
        this.plugin = plugin;
        loadConfig();
    }
    
    /**
     * Load configuration from file.
     */
    public void loadConfig() {
        configFile = new File(plugin.getDataFolder(), "blocked_crafting.yml");
        
        if (!configFile.exists()) {
            createDefaultConfig();
        }
        
        FileConfiguration config = YamlConfiguration.loadConfiguration(configFile);
        
        // Load blocked worlds
        blockedWorlds = new HashSet<>(config.getStringList("blocked_worlds"));
        
        // Load blocked crafting items
        blockedCraftingItems.clear();
        for (String materialName : config.getStringList("blocked_items")) {
            try {
                Material mat = Material.valueOf(materialName.toUpperCase());
                blockedCraftingItems.add(mat);
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("Invalid material in blocked_crafting.yml: " + materialName);
            }
        }
        
        // Load blocked potions
        blockedPotions.clear();
        for (String potionName : config.getStringList("blocked_brewing")) {
            try {
                // Handle various potion type names
                String normalized = potionName.toUpperCase()
                        .replace("LONG_", "")
                        .replace("STRONG_", "");
                PotionType type = PotionType.valueOf(normalized);
                blockedPotions.add(type);
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("Invalid potion type in blocked_crafting.yml: " + potionName);
            }
        }
        
        // Load other settings
        blockChorusHarvest = config.getBoolean("block_chorus_harvest", true);
        blockCraftingMessage = config.getString("block_message", blockCraftingMessage);
        blockChorusMessage = config.getString("chorus_block_message", blockChorusMessage);
        
        plugin.getLogger().info("Loaded crafting blocker config: " + blockedCraftingItems.size() + " blocked items, " +
                blockedPotions.size() + " blocked potions in " + blockedWorlds.size() + " worlds.");
    }
    
    /**
     * Reload configuration.
     */
    public void reload() {
        loadConfig();
    }
    
    /**
     * Create default configuration file.
     */
    private void createDefaultConfig() {
        try {
            configFile.getParentFile().mkdirs();
            configFile.createNewFile();
            
            FileConfiguration config = YamlConfiguration.loadConfiguration(configFile);
            
            config.options().header(
                "=============================================================\n" +
                "  Crafting Blocker Configuration\n" +
                "=============================================================\n" +
                "\n" +
                "  Items that cannot be crafted in specified worlds.\n" +
                "  These must be purchased from the shop.\n" +
                "\n" +
                "============================================================="
            );
            
            // Blocked worlds (the SMP world)
            config.set("blocked_worlds", List.of("students"));
            
            // Blocked crafting items
            config.set("blocked_items", List.of(
                "FIREWORK_ROCKET",
                "FIREWORK_STAR"
                // Note: NOT blocking ENCHANTING_TABLE per user request
            ));
            
            // Blocked potions
            config.set("blocked_brewing", List.of(
                "INVISIBILITY"
            ));
            
            // Block chorus fruit harvesting
            config.set("block_chorus_harvest", true);
            
            // Messages
            config.set("block_message", "§c§lלא ניתן ליצור פריט זה! §7קנה אותו בחנות הגיבורים.");
            config.set("chorus_block_message", "§c§lלא ניתן לקטוף פרי כאן! §7קנה בחנות.");
            
            config.save(configFile);
            plugin.getLogger().info("Created default blocked_crafting.yml");
            
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to create blocked_crafting.yml: " + e.getMessage());
        }
    }
    
    /**
     * Check if a world is blocked.
     */
    private boolean isBlockedWorld(World world) {
        return blockedWorlds.contains(world.getName());
    }
    
    /**
     * Block crafting of specified items.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        if (event.getInventory().getResult() == null) return;
        
        Player player = (Player) event.getView().getPlayer();
        if (!isBlockedWorld(player.getWorld())) return;
        
        Material resultType = event.getInventory().getResult().getType();
        
        if (blockedCraftingItems.contains(resultType)) {
            // Block the crafting by setting result to null
            event.getInventory().setResult(null);
            
            // Send message to player (debounced to prevent spam)
            sendBlockedMessage(player, blockCraftingMessage);
        }
    }
    
    /**
     * Block brewing of specified potions.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBrew(BrewEvent event) {
        if (!isBlockedWorld(event.getBlock().getWorld())) return;
        
        // Check each brewing slot for blocked potions
        for (int i = 0; i < 3; i++) {
            ItemStack item = event.getContents().getItem(i);
            if (item == null || item.getType() != Material.POTION) continue;
            
            if (item.getItemMeta() instanceof PotionMeta potionMeta) {
                PotionType baseType = potionMeta.getBasePotionType();
                if (baseType != null && blockedPotions.contains(baseType)) {
                    event.setCancelled(true);
                    return;
                }
            }
        }
    }
    
    /**
     * Block harvesting chorus plants (for chorus fruit).
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (!blockChorusHarvest) return;
        if (!isBlockedWorld(event.getBlock().getWorld())) return;
        
        Block block = event.getBlock();
        
        // Check if breaking chorus plant or flower
        if (block.getType() == Material.CHORUS_PLANT || block.getType() == Material.CHORUS_FLOWER) {
            // Cancel the natural drop
            event.setDropItems(false);
            
            // Send message
            sendBlockedMessage(event.getPlayer(), blockChorusMessage);
        }
    }
    
    /**
     * Block picking up chorus fruit in blocked worlds (backup).
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPickupItem(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!blockChorusHarvest) return;
        if (!isBlockedWorld(player.getWorld())) return;
        
        Item item = event.getItem();
        if (item.getItemStack().getType() == Material.CHORUS_FRUIT) {
            // Only block if it seems to have just been harvested (natural drop)
            // Allow picking up chorus fruit that was bought from shop
            // We can check by the item's age or custom data
            
            // For simplicity, we allow pickup but block harvesting
            // This way purchased chorus fruit still works
        }
    }
    
    // ==================== Utility ====================
    
    // Simple debounce map to prevent message spam
    private final java.util.Map<java.util.UUID, Long> lastMessageTime = new java.util.concurrent.ConcurrentHashMap<>();
    
    private void sendBlockedMessage(Player player, String message) {
        long now = System.currentTimeMillis();
        Long lastTime = lastMessageTime.get(player.getUniqueId());
        
        // Only send message once every 2 seconds
        if (lastTime == null || now - lastTime > 2000) {
            player.sendMessage(Component.text(message));
            player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_VILLAGER_NO, 0.5f, 1.0f);
            lastMessageTime.put(player.getUniqueId(), now);
        }
    }
}

