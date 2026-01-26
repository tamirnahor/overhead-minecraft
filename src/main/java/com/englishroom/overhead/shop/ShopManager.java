package com.englishroom.overhead.shop;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.shop.cosmetics.ParticleTrailService;
import com.englishroom.overhead.shop.cosmetics.PetService;
import com.englishroom.overhead.shop.listener.CraftingBlockerListener;
import com.englishroom.overhead.shop.listener.ElytraUsageListener;
import com.englishroom.overhead.shop.listener.ShopGUIListener;
import com.englishroom.overhead.shop.model.PlayerPurchase;
import com.englishroom.overhead.shop.model.ShopCategory;
import com.englishroom.overhead.shop.model.ShopItem;
import com.englishroom.overhead.shop.repository.PurchaseRepository;
import com.englishroom.overhead.shop.repository.ShopItemRepository;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Main manager for the shop system.
 * Coordinates between repositories, GUI, listeners, and cosmetic services.
 */
public class ShopManager implements Listener {
    
    private final OverheadCursorPlugin plugin;
    
    // Repositories
    private final ShopItemRepository itemRepository;
    private final PurchaseRepository purchaseRepository;
    
    // GUI Manager
    private ShopGUIManager guiManager;
    
    // Listeners
    private CraftingBlockerListener craftingBlockerListener;
    private ElytraUsageListener elytraUsageListener;
    private ShopGUIListener shopGUIListener;
    
    // Cosmetic Services
    private ParticleTrailService particleService;
    private PetService petService;
    
    // Expiration check task
    private BukkitTask expirationCheckTask;
    
    public ShopManager(OverheadCursorPlugin plugin) {
        this.plugin = plugin;
        this.itemRepository = new ShopItemRepository(plugin);
        this.purchaseRepository = new PurchaseRepository(plugin);
    }
    
    /**
     * Initialize the shop system.
     */
    public void initialize() {
        // Load configurations
        itemRepository.initialize();
        purchaseRepository.initialize();
        
        // Create GUI manager
        guiManager = new ShopGUIManager(plugin, this);
        
        // Register listeners
        craftingBlockerListener = new CraftingBlockerListener(plugin);
        Bukkit.getPluginManager().registerEvents(craftingBlockerListener, plugin);
        
        elytraUsageListener = new ElytraUsageListener(plugin, this);
        Bukkit.getPluginManager().registerEvents(elytraUsageListener, plugin);
        
        shopGUIListener = new ShopGUIListener(plugin, this, guiManager);
        Bukkit.getPluginManager().registerEvents(shopGUIListener, plugin);
        
        // Register this manager for player quit events (for cleanup)
        Bukkit.getPluginManager().registerEvents(this, plugin);
        
        // Initialize cosmetic services
        particleService = new ParticleTrailService(plugin, purchaseRepository);
        particleService.start();
        
        petService = new PetService(plugin, purchaseRepository, itemRepository);
        petService.start();
        
        // Start expiration check task (every 30 seconds)
        startExpirationCheckTask();
        
        plugin.getLogger().info("Shop system initialized with " + itemRepository.getAllItems().size() + " items.");
    }
    
    /**
     * Shutdown the shop system.
     */
    public void shutdown() {
        if (expirationCheckTask != null) {
            expirationCheckTask.cancel();
            expirationCheckTask = null;
        }
        
        // Stop cosmetic services
        if (particleService != null) {
            particleService.stop();
        }
        if (petService != null) {
            petService.stop();
        }
        
        purchaseRepository.save();
    }
    
    /**
     * Reload shop configuration.
     */
    public void reload() {
        itemRepository.load();
        purchaseRepository.load();
        craftingBlockerListener.reload();
        plugin.getLogger().info("Shop system reloaded: " + itemRepository.getAllItems().size() + " items loaded.");
    }
    
    // ==================== Purchase Operations ====================
    
    /**
     * Attempt to purchase an item for a player.
     * @return true if purchase was successful, false otherwise
     */
    public boolean purchaseItem(Player player, String itemId) {
        ShopItem item = itemRepository.getItem(itemId);
        if (item == null) {
            player.sendMessage(Component.text("§cפריט לא נמצא!"));
            return false;
        }
        
        UUID playerUUID = player.getUniqueId();
        long playerCC = plugin.getStoredCC(playerUUID);
        
        // Check if player has enough CC
        if (playerCC < item.getPrice()) {
            long needed = item.getPrice() - playerCC;
            player.sendMessage(Component.text("§cאין לך מספיק מטבעות! חסרים לך " + plugin.formatCC(needed) + " ¢¢"));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
            return false;
        }
        
        // Check if player already has an active purchase of this item (for tracked items)
        if (item.hasTimeLimit() || item.getMaterial() == Material.ELYTRA) {
            if (purchaseRepository.hasActivePurchase(playerUUID, itemId)) {
                player.sendMessage(Component.text("§cכבר יש לך פריט זה! המתן שיפוג תוקפו."));
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                return false;
            }
        }
        
        // Deduct CC
        plugin.addCCToPlayer(playerUUID, player.getName(), -item.getPrice(), false);
        
        // Process the purchase based on item type
        if (item.isConsumable()) {
            // Give consumable items directly
            giveConsumableItem(player, item);
        } else {
            // Track the purchase for time/use-based items
            purchaseRepository.recordPurchase(playerUUID, item);
            
            // Give the actual item (e.g., Elytra)
            giveTrackedItem(player, item);
            
            // Activate cosmetics if applicable
            activateCosmeticOnPurchase(player, item);
        }
        
        // Show success message and effects
        showPurchaseSuccess(player, item);
        
        return true;
    }
    
    /**
     * Activate cosmetic effects when a cosmetic or pet is purchased.
     */
    private void activateCosmeticOnPurchase(Player player, ShopItem item) {
        if (item.getCategory() == ShopCategory.COSMETICS) {
            // Particle effects are automatically handled by the service
            if (particleService != null) {
                particleService.activate(player, item.getId());
            }
        } else if (item.getCategory() == ShopCategory.PETS) {
            // Spawn the pet immediately
            if (petService != null) {
                petService.spawnPet(player, item.getId());
            }
        }
    }
    
    /**
     * Give a consumable item to the player.
     */
    private void giveConsumableItem(Player player, ShopItem item) {
        ItemStack itemStack;
        
        // Special handling for potions - use vanilla potion types for proper functionality
        if (item.getMaterial() == Material.POTION && item.getPotionType() != null) {
            itemStack = new ItemStack(Material.POTION, item.getAmount());
            PotionMeta meta = (PotionMeta) itemStack.getItemMeta();
            if (meta != null) {
                // Use setBasePotionType for vanilla potion behavior
                meta.setBasePotionType(item.getPotionType());
                itemStack.setItemMeta(meta);
            }
        } else {
            // Regular item
            itemStack = new ItemStack(item.getMaterial(), item.getAmount());
            ItemMeta meta = itemStack.getItemMeta();
            if (meta != null) {
                meta.displayName(Component.text(item.getDisplayName())
                        .color(NamedTextColor.GOLD));
                itemStack.setItemMeta(meta);
            }
        }
        
        // Give to player
        if (player.getInventory().firstEmpty() != -1) {
            player.getInventory().addItem(itemStack);
        } else {
            // Drop at player's location if inventory full
            player.getWorld().dropItemNaturally(player.getLocation(), itemStack);
            player.sendMessage(Component.text("§eהמלאי שלך מלא! הפריט נזרק לידך."));
        }
    }
    
    /**
     * Give a tracked item (like Elytra) to the player.
     */
    private void giveTrackedItem(Player player, ShopItem item) {
        if (item.getMaterial() == Material.ELYTRA) {
            // Give elytra to chestplate slot if possible, otherwise to inventory
            ItemStack elytra = new ItemStack(Material.ELYTRA);
            ItemMeta meta = elytra.getItemMeta();
            if (meta != null) {
                meta.displayName(Component.text(item.getDisplayName())
                        .color(NamedTextColor.GOLD));
                
                // Add lore with remaining time/uses
                Optional<PlayerPurchase> purchase = purchaseRepository.getPurchase(player.getUniqueId(), item.getId());
                if (purchase.isPresent()) {
                    meta.lore(List.of(
                            Component.text("§7פריט מהחנות"),
                            Component.empty(),
                            Component.text("§e⏱ " + purchase.get().getTimeRemainingFormatted()),
                            Component.text("§e🔢 שימושים: " + purchase.get().getUsesRemaining())
                    ));
                }
                
                elytra.setItemMeta(meta);
            }
            
            // Try to equip, otherwise add to inventory
            if (player.getInventory().getChestplate() == null) {
                player.getInventory().setChestplate(elytra);
            } else if (player.getInventory().firstEmpty() != -1) {
                player.getInventory().addItem(elytra);
            } else {
                player.getWorld().dropItemNaturally(player.getLocation(), elytra);
                player.sendMessage(Component.text("§eהמלאי שלך מלא! האליטרה נזרקה לידך."));
            }
        }
        // Other tracked items can be added here
    }
    
    /**
     * Show purchase success message and effects.
     */
    private void showPurchaseSuccess(Player player, ShopItem item) {
        // Title
        Title title = Title.title(
                Component.text("קניה מוצלחת!").color(NamedTextColor.GREEN),
                Component.text(item.getDisplayName()).color(NamedTextColor.GOLD),
                Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(500))
        );
        player.showTitle(title);
        
        // Sound
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.5f);
        
        // Message
        if (item.getPurchaseMessage() != null && !item.getPurchaseMessage().isEmpty()) {
            player.sendMessage(Component.text("§a" + item.getPurchaseMessage()));
        }
    }
    
    /**
     * Get potion effect type from string.
     */
    private PotionEffectType getPotionEffectType(String name) {
        return switch (name.toUpperCase()) {
            case "INVISIBILITY" -> PotionEffectType.INVISIBILITY;
            case "SPEED", "SWIFTNESS" -> PotionEffectType.SPEED;
            case "STRENGTH" -> PotionEffectType.STRENGTH;
            case "JUMP_BOOST", "JUMP", "LEAPING" -> PotionEffectType.JUMP_BOOST;
            case "REGENERATION" -> PotionEffectType.REGENERATION;
            case "FIRE_RESISTANCE" -> PotionEffectType.FIRE_RESISTANCE;
            case "WATER_BREATHING" -> PotionEffectType.WATER_BREATHING;
            case "NIGHT_VISION" -> PotionEffectType.NIGHT_VISION;
            default -> null;
        };
    }
    
    // ==================== Expiration Handling ====================
    
    /**
     * Start the task that checks for expired purchases.
     */
    private void startExpirationCheckTask() {
        expirationCheckTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                checkExpirations(player);
            }
        }, 600L, 600L); // Every 30 seconds
    }
    
    /**
     * Check and handle expirations for a player.
     */
    public void checkExpirations(Player player) {
        UUID playerUUID = player.getUniqueId();
        List<String> expiredItems = purchaseRepository.checkAndExpireTimedOut(playerUUID);
        
        for (String itemId : expiredItems) {
            ShopItem item = itemRepository.getItem(itemId);
            if (item == null) continue;
            
            // Handle item removal
            handleItemExpiration(player, item);
        }
    }
    
    /**
     * Handle when an item expires.
     */
    public void handleItemExpiration(Player player, ShopItem item) {
        // Remove the physical item if applicable
        if (item.getMaterial() == Material.ELYTRA) {
            removeElytraFromPlayer(player);
        }
        
        // Handle pet expiration
        if (item.getCategory() == ShopCategory.PETS && petService != null) {
            petService.removePet(player.getUniqueId(), item.getId());
        }
        
        // Note: Particles automatically stop when hasActivePurchase returns false
        
        // Show expiration message
        if (item.getExpireMessage() != null && !item.getExpireMessage().isEmpty()) {
            player.sendMessage(Component.text("§c" + item.getExpireMessage()));
        }
        
        // Play sad sound
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 0.8f);
        
        // Show title
        Title title = Title.title(
                Component.text("פג תוקף!").color(NamedTextColor.RED),
                Component.text(item.getDisplayName()).color(NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(500))
        );
        player.showTitle(title);
    }
    
    /**
     * Remove elytra from player's inventory/armor slot.
     */
    private void removeElytraFromPlayer(Player player) {
        // Check chestplate slot
        ItemStack chestplate = player.getInventory().getChestplate();
        if (chestplate != null && chestplate.getType() == Material.ELYTRA) {
            player.getInventory().setChestplate(null);
            return;
        }
        
        // Check inventory
        for (int i = 0; i < player.getInventory().getSize(); i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (item != null && item.getType() == Material.ELYTRA) {
                player.getInventory().setItem(i, null);
                return; // Remove only one
            }
        }
    }
    
    // ==================== Usage Tracking ====================
    
    /**
     * Record an elytra use for a player.
     * @return true if still valid, false if expired
     */
    public boolean recordElytraUse(UUID playerUUID) {
        return purchaseRepository.decrementUse(playerUUID, "elytra");
    }
    
    /**
     * Check if player has active elytra purchase.
     */
    public boolean hasActiveElytra(UUID playerUUID) {
        return purchaseRepository.hasActivePurchase(playerUUID, "elytra");
    }
    
    /**
     * Get remaining elytra uses for a player.
     */
    public int getRemainingElytraUses(UUID playerUUID) {
        return purchaseRepository.getPurchase(playerUUID, "elytra")
                .map(PlayerPurchase::getUsesRemaining)
                .orElse(0);
    }
    
    // ==================== Getters ====================
    
    public ShopItemRepository getItemRepository() {
        return itemRepository;
    }
    
    public PurchaseRepository getPurchaseRepository() {
        return purchaseRepository;
    }
    
    public ShopGUIManager getGuiManager() {
        return guiManager;
    }
    
    public ShopItem getItem(String id) {
        return itemRepository.getItem(id);
    }
    
    public List<ShopItem> getItemsByCategory(ShopCategory category) {
        return itemRepository.getItemsByCategory(category);
    }
    
    public ParticleTrailService getParticleService() {
        return particleService;
    }
    
    public PetService getPetService() {
        return petService;
    }
    
    // ==================== Event Handlers ====================
    
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        // Clean up particle tracking
        if (particleService != null) {
            particleService.onPlayerQuit(event.getPlayer().getUniqueId());
        }
        // Note: PetService handles its own quit event via its listener
    }
}

