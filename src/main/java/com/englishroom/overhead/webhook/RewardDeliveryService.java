package com.englishroom.overhead.webhook;

import com.englishroom.overhead.OverheadCursorPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Service for delivering rewards to players.
 * Handles converting payload items to ItemStacks and managing custom items.
 */
public class RewardDeliveryService {
    
    private final OverheadCursorPlugin plugin;
    private final WebhookConfig config;
    private final RewardChestService rewardChestService;
    
    // Custom items loaded from custom_items.yml
    private final Map<String, CustomItemDefinition> customItems = new HashMap<>();
    
    private File customItemsFile;
    
    public RewardDeliveryService(OverheadCursorPlugin plugin, WebhookConfig config, RewardChestService rewardChestService) {
        this.plugin = plugin;
        this.config = config;
        this.rewardChestService = rewardChestService;
    }
    
    /**
     * Initialize the service and load custom items.
     */
    public void initialize() {
        loadCustomItems();
        plugin.getLogger().info("[RewardDelivery] Loaded " + customItems.size() + " custom item definitions");
    }
    
    /**
     * Deliver a pending reward to a player based on reward style.
     */
    public void deliverReward(Player player, ExternalQuestManager.PendingReward reward) {
        String rewardStyle = reward.getRewardStyle();
        List<WebhookPayload.RewardItem> items = reward.getItems();
        String message = reward.getMessage();
        
        // Convert to ItemStacks
        List<ItemStack> itemStacks = new ArrayList<>();
        int totalCC = 0;
        
        for (WebhookPayload.RewardItem item : items) {
            if (item.isCC()) {
                totalCC += item.getAmount();
            } else {
                ItemStack stack = createItemStack(item);
                if (stack != null) {
                    itemStacks.add(stack);
                }
            }
        }
        
        // Deliver based on style
        switch (rewardStyle.toLowerCase()) {
            case "students_rtp_chest":
                rewardChestService.spawnRewardChest(player, itemStacks, totalCC, message);
                break;
                
            case "instant":
            default:
                deliverInstant(player, itemStacks, totalCC, message);
                break;
        }
    }
    
    /**
     * Deliver items instantly to player's inventory.
     */
    private void deliverInstant(Player player, List<ItemStack> items, int ccAmount, String message) {
        // Give items
        for (ItemStack item : items) {
            if (item != null) {
                HashMap<Integer, ItemStack> overflow = player.getInventory().addItem(item.clone());
                // Drop overflow at feet
                for (ItemStack dropped : overflow.values()) {
                    player.getWorld().dropItem(player.getLocation(), dropped);
                }
            }
        }
        
        // Give CC
        if (ccAmount > 0) {
            plugin.addCCToPlayer(player.getUniqueId(), player.getName(), ccAmount, true);
        }
        
        // Show message
        if (message != null && !message.isEmpty()) {
            player.sendMessage(Component.text(message).color(NamedTextColor.GREEN));
        }
        
        player.sendMessage(Component.text("✓ קיבלת את הפרס שלך!")
                .color(NamedTextColor.GREEN));
    }
    
    /**
     * Create an ItemStack from a RewardItem.
     */
    public ItemStack createItemStack(WebhookPayload.RewardItem item) {
        if (item == null || item.getItem() == null) {
            return null;
        }
        
        // Check if custom item
        if (item.isCustom()) {
            String customId = item.getCustomItemId();
            return createCustomItem(customId, item.getAmount());
        }
        
        // Parse material
        String materialName = item.getItem().toUpperCase().replace(" ", "_");
        Material material = Material.matchMaterial(materialName);
        
        if (material == null) {
            plugin.getLogger().warning("[RewardDelivery] Unknown material: " + item.getItem());
            return null;
        }
        
        return new ItemStack(material, item.getAmount());
    }
    
    /**
     * Create a custom item from definition.
     */
    private ItemStack createCustomItem(String customId, int amount) {
        CustomItemDefinition def = customItems.get(customId.toLowerCase());
        
        if (def == null) {
            plugin.getLogger().warning("[RewardDelivery] Unknown custom item: " + customId);
            return null;
        }
        
        Material material = Material.matchMaterial(def.material.toUpperCase());
        if (material == null) {
            plugin.getLogger().warning("[RewardDelivery] Invalid material for custom item " + customId + ": " + def.material);
            return null;
        }
        
        ItemStack item = new ItemStack(material, amount);
        ItemMeta meta = item.getItemMeta();
        
        if (meta == null) {
            return item;
        }
        
        // Set display name
        if (def.name != null) {
            Component nameComponent = LegacyComponentSerializer.legacyAmpersand().deserialize(def.name);
            meta.displayName(nameComponent.decoration(TextDecoration.ITALIC, false));
        }
        
        // Set lore
        if (def.lore != null && !def.lore.isEmpty()) {
            List<Component> loreComponents = new ArrayList<>();
            for (String line : def.lore) {
                Component loreComponent = LegacyComponentSerializer.legacyAmpersand().deserialize(line);
                loreComponents.add(loreComponent.decoration(TextDecoration.ITALIC, false));
            }
            meta.lore(loreComponents);
        }
        
        // Set enchantments
        if (def.enchantments != null) {
            for (String enchStr : def.enchantments) {
                String[] parts = enchStr.split(":");
                if (parts.length == 2) {
                    Enchantment ench = Enchantment.getByName(parts[0].toUpperCase());
                    if (ench != null) {
                        try {
                            int level = Integer.parseInt(parts[1]);
                            meta.addEnchant(ench, level, true);
                        } catch (NumberFormatException ignored) {}
                    }
                }
            }
        }
        
        // Set custom model data
        if (def.customModelData > 0) {
            meta.setCustomModelData(def.customModelData);
        }
        
        // Add glow effect (via enchant + hide flag)
        if (def.glow && meta.getEnchants().isEmpty()) {
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ENCHANTS);
        }
        
        item.setItemMeta(meta);
        return item;
    }
    
    /**
     * Load custom item definitions from file.
     */
    private void loadCustomItems() {
        customItems.clear();
        
        customItemsFile = new File(plugin.getDataFolder(), "custom_items.yml");
        
        if (!customItemsFile.exists()) {
            createDefaultCustomItems();
        }
        
        FileConfiguration config = YamlConfiguration.loadConfiguration(customItemsFile);
        ConfigurationSection itemsSection = config.getConfigurationSection("items");
        
        if (itemsSection == null) {
            return;
        }
        
        for (String itemId : itemsSection.getKeys(false)) {
            ConfigurationSection itemSection = itemsSection.getConfigurationSection(itemId);
            if (itemSection == null) continue;
            
            CustomItemDefinition def = new CustomItemDefinition();
            def.material = itemSection.getString("material", "PAPER");
            def.name = itemSection.getString("name");
            def.lore = itemSection.getStringList("lore");
            def.enchantments = itemSection.getStringList("enchantments");
            def.customModelData = itemSection.getInt("custom_model_data", 0);
            def.glow = itemSection.getBoolean("glow", false);
            
            customItems.put(itemId.toLowerCase(), def);
        }
    }
    
    /**
     * Create default custom items file.
     */
    private void createDefaultCustomItems() {
        try {
            customItemsFile.createNewFile();
            
            FileConfiguration config = YamlConfiguration.loadConfiguration(customItemsFile);
            
            // Hero's Breath Wind Charge
            config.set("items.heros_breath_wind_charge.material", "WIND_CHARGE");
            config.set("items.heros_breath_wind_charge.name", "&6&lשוריקאן נשימת הגיבור");
            config.set("items.heros_breath_wind_charge.lore", List.of(
                    "&7חפץ מיוחד שמעיף הרחק",
                    "&7את כל מה שמסביבך!",
                    "",
                    "&eהשתמש בזהירות!"
            ));
            config.set("items.heros_breath_wind_charge.glow", true);
            
            // Courage Token
            config.set("items.courage_token.material", "GOLD_NUGGET");
            config.set("items.courage_token.name", "&e&lאסימון אומץ");
            config.set("items.courage_token.lore", List.of(
                    "&7אסימון מיוחד של אומץ",
                    "&7ניתן להמיר ב-CC"
            ));
            config.set("items.courage_token.glow", true);
            
            // Mystery Key
            config.set("items.mystery_key.material", "TRIPWIRE_HOOK");
            config.set("items.mystery_key.name", "&d&lמפתח מסתורי");
            config.set("items.mystery_key.lore", List.of(
                    "&7פותח תיבות מסתוריות"
            ));
            config.set("items.mystery_key.custom_model_data", 1002);
            
            config.save(customItemsFile);
            
            plugin.getLogger().info("[RewardDelivery] Created default custom_items.yml");
            
        } catch (IOException e) {
            plugin.getLogger().warning("[RewardDelivery] Could not create custom_items.yml: " + e.getMessage());
        }
    }
    
    /**
     * Reload custom items.
     */
    public void reload() {
        loadCustomItems();
        plugin.getLogger().info("[RewardDelivery] Reloaded " + customItems.size() + " custom items");
    }
    
    /**
     * Custom item definition.
     */
    private static class CustomItemDefinition {
        String material;
        String name;
        List<String> lore;
        List<String> enchantments;
        int customModelData;
        boolean glow;
    }
}

