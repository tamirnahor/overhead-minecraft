package com.englishroom.overhead.shop.model;

import java.util.UUID;

/**
 * Represents a player's purchase of an item with time and usage tracking.
 */
public class PlayerPurchase {
    
    private final String itemId;
    private final UUID playerUUID;
    private final long purchasedAt;        // Epoch millis
    private final long expiresAt;          // Epoch millis, 0 = no expiration
    private int usesRemaining;              // -1 = unlimited
    private boolean active;
    
    public PlayerPurchase(String itemId, UUID playerUUID, long purchasedAt, 
                          long expiresAt, int usesRemaining, boolean active) {
        this.itemId = itemId;
        this.playerUUID = playerUUID;
        this.purchasedAt = purchasedAt;
        this.expiresAt = expiresAt;
        this.usesRemaining = usesRemaining;
        this.active = active;
    }
    
    /**
     * Create a new purchase from a shop item.
     */
    public static PlayerPurchase createFromItem(ShopItem item, UUID playerUUID) {
        long now = System.currentTimeMillis();
        long expiresAt = 0;
        if (item.getDurationDays() > 0) {
            expiresAt = now + (item.getDurationDays() * 24L * 60L * 60L * 1000L);
        }
        
        int uses = item.getMaxUses() > 0 ? item.getMaxUses() : -1;
        
        return new PlayerPurchase(item.getId(), playerUUID, now, expiresAt, uses, true);
    }
    
    // Getters
    public String getItemId() { return itemId; }
    public UUID getPlayerUUID() { return playerUUID; }
    public long getPurchasedAt() { return purchasedAt; }
    public long getExpiresAt() { return expiresAt; }
    public int getUsesRemaining() { return usesRemaining; }
    public boolean isActive() { return active; }
    
    /**
     * Check if this purchase has expired (by time or uses).
     */
    public boolean hasExpired() {
        // Check time expiration
        if (expiresAt > 0 && System.currentTimeMillis() > expiresAt) {
            return true;
        }
        
        // Check use expiration
        if (usesRemaining == 0) {
            return true;
        }
        
        return false;
    }
    
    /**
     * Check if this purchase has unlimited uses.
     */
    public boolean hasUnlimitedUses() {
        return usesRemaining == -1;
    }
    
    /**
     * Check if this purchase has a time limit.
     */
    public boolean hasTimeLimit() {
        return expiresAt > 0;
    }
    
    /**
     * Decrement uses remaining. Returns true if still valid, false if expired.
     */
    public boolean decrementUse() {
        if (usesRemaining == -1) {
            return true; // Unlimited
        }
        
        if (usesRemaining > 0) {
            usesRemaining--;
        }
        
        if (usesRemaining == 0) {
            active = false;
            return false;
        }
        
        return true;
    }
    
    /**
     * Mark this purchase as expired/inactive.
     */
    public void expire() {
        this.active = false;
    }
    
    /**
     * Get time remaining in milliseconds.
     */
    public long getTimeRemainingMillis() {
        if (expiresAt == 0) return Long.MAX_VALUE;
        return Math.max(0, expiresAt - System.currentTimeMillis());
    }
    
    /**
     * Get a human-readable time remaining string.
     */
    public String getTimeRemainingFormatted() {
        if (expiresAt == 0) return "ללא הגבלה";
        
        long remaining = getTimeRemainingMillis();
        if (remaining <= 0) return "פג תוקף";
        
        long days = remaining / (24 * 60 * 60 * 1000);
        long hours = (remaining % (24 * 60 * 60 * 1000)) / (60 * 60 * 1000);
        
        if (days > 0) {
            return days + " ימים, " + hours + " שעות";
        } else if (hours > 0) {
            long minutes = (remaining % (60 * 60 * 1000)) / (60 * 1000);
            return hours + " שעות, " + minutes + " דקות";
        } else {
            long minutes = remaining / (60 * 1000);
            return minutes + " דקות";
        }
    }
}

