package com.englishroom.overhead.shop.model;

import org.bukkit.Material;
import org.bukkit.potion.PotionType;

import java.util.List;

/**
 * Represents an item available in the shop.
 */
public class ShopItem {
    
    private final String id;
    private final String displayName;
    private final Material material;
    private final int amount;
    private final long price;
    private final int durationDays;      // 0 = unlimited time
    private final int maxUses;           // 0 = unlimited uses
    private final List<String> description;
    private final String purchaseMessage;
    private final String expireMessage;
    private final ShopCategory category;
    private final List<String> allowedWorlds;  // Empty = all worlds, otherwise only these worlds
    private final boolean global;              // If true, can be used anywhere regardless of allowedWorlds
    
    // Potion-specific fields
    private final PotionType potionType;
    private final int potionDurationSeconds;
    
    public ShopItem(String id, String displayName, Material material, int amount, long price,
                    int durationDays, int maxUses, List<String> description,
                    String purchaseMessage, String expireMessage, ShopCategory category,
                    List<String> allowedWorlds, boolean global,
                    PotionType potionType, int potionDurationSeconds) {
        this.id = id;
        this.displayName = displayName;
        this.material = material;
        this.amount = amount;
        this.price = price;
        this.durationDays = durationDays;
        this.maxUses = maxUses;
        this.description = description;
        this.purchaseMessage = purchaseMessage;
        this.expireMessage = expireMessage;
        this.category = category;
        this.allowedWorlds = allowedWorlds;
        this.global = global;
        this.potionType = potionType;
        this.potionDurationSeconds = potionDurationSeconds;
    }
    
    // Getters
    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public Material getMaterial() { return material; }
    public int getAmount() { return amount; }
    public long getPrice() { return price; }
    public int getDurationDays() { return durationDays; }
    public int getMaxUses() { return maxUses; }
    public List<String> getDescription() { return description; }
    public String getPurchaseMessage() { return purchaseMessage; }
    public String getExpireMessage() { return expireMessage; }
    public ShopCategory getCategory() { return category; }
    public List<String> getAllowedWorlds() { return allowedWorlds; }
    public boolean isGlobal() { return global; }
    public PotionType getPotionType() { return potionType; }
    public int getPotionDurationSeconds() { return potionDurationSeconds; }
    
    /**
     * Check if this item has a time limit.
     */
    public boolean hasTimeLimit() {
        return durationDays > 0;
    }
    
    /**
     * Check if this item has a use limit.
     */
    public boolean hasUseLimit() {
        return maxUses > 0;
    }
    
    /**
     * Check if this item is a consumable (given directly, no tracking needed).
     */
    public boolean isConsumable() {
        return !hasTimeLimit() && material != Material.ELYTRA && material != Material.ENCHANTING_TABLE;
    }
    
    /**
     * Check if this item can be used in the specified world.
     */
    public boolean canUseInWorld(String worldName) {
        if (global) return true;
        if (allowedWorlds == null || allowedWorlds.isEmpty()) return true;
        return allowedWorlds.contains(worldName);
    }
    
    /**
     * Builder for ShopItem.
     */
    public static class Builder {
        private String id;
        private String displayName;
        private Material material = Material.STONE;
        private int amount = 1;
        private long price = 0;
        private int durationDays = 0;
        private int maxUses = 0;
        private List<String> description = List.of();
        private String purchaseMessage = "";
        private String expireMessage = "";
        private ShopCategory category = ShopCategory.ITEMS;
        private List<String> allowedWorlds = List.of();
        private boolean global = false;
        private PotionType potionType = null;
        private int potionDurationSeconds = 0;
        
        public Builder id(String id) { this.id = id; return this; }
        public Builder displayName(String displayName) { this.displayName = displayName; return this; }
        public Builder material(Material material) { this.material = material; return this; }
        public Builder amount(int amount) { this.amount = amount; return this; }
        public Builder price(long price) { this.price = price; return this; }
        public Builder durationDays(int durationDays) { this.durationDays = durationDays; return this; }
        public Builder maxUses(int maxUses) { this.maxUses = maxUses; return this; }
        public Builder description(List<String> description) { this.description = description; return this; }
        public Builder purchaseMessage(String purchaseMessage) { this.purchaseMessage = purchaseMessage; return this; }
        public Builder expireMessage(String expireMessage) { this.expireMessage = expireMessage; return this; }
        public Builder category(ShopCategory category) { this.category = category; return this; }
        public Builder allowedWorlds(List<String> allowedWorlds) { this.allowedWorlds = allowedWorlds; return this; }
        public Builder global(boolean global) { this.global = global; return this; }
        public Builder potionType(PotionType potionType) { this.potionType = potionType; return this; }
        public Builder potionDurationSeconds(int seconds) { this.potionDurationSeconds = seconds; return this; }
        
        public ShopItem build() {
            return new ShopItem(id, displayName, material, amount, price,
                    durationDays, maxUses, description, purchaseMessage, expireMessage,
                    category, allowedWorlds, global, potionType, potionDurationSeconds);
        }
    }
}

