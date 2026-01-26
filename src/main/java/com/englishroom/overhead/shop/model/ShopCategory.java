package com.englishroom.overhead.shop.model;

import org.bukkit.Material;

import java.util.List;

/**
 * Categories for shop items.
 */
public enum ShopCategory {
    
    FLIGHT("טיסה וחופש", Material.ELYTRA, "🦅", false, List.of()),
    ITEMS("פריטים מיוחדים", Material.ENDER_PEARL, "📦", false, List.of()),
    COSMETICS("קוסמטיקה", Material.NETHER_STAR, "✨", false, List.of()),
    PETS("חיות מחמד", Material.CAT_SPAWN_EGG, "🐱", false, List.of()),
    DECORATIONS("קישוטים", Material.PAINTING, "🎨", true, List.of("build", "students", "solo-build")),
    WEAPONS("נשק", Material.NETHERITE_SWORD, "⚔️", false, List.of()),
    FOOD("אוכל", Material.GOLDEN_APPLE, "🍎", false, List.of()),
    POTIONS("שיקויים", Material.POTION, "🧪", false, List.of()),
    SPAWN_EGGS("ביצי ספאון", Material.CREEPER_SPAWN_EGG, "🥚", false, List.of());
    
    private final String displayName;
    private final Material icon;
    private final String emoji;
    private final boolean worldRestricted;  // If true, only available in specific worlds
    private final List<String> allowedWorlds;  // Worlds where this category is available
    
    ShopCategory(String displayName, Material icon, String emoji, boolean worldRestricted, List<String> allowedWorlds) {
        this.displayName = displayName;
        this.icon = icon;
        this.emoji = emoji;
        this.worldRestricted = worldRestricted;
        this.allowedWorlds = allowedWorlds;
    }
    
    public String getDisplayName() { return displayName; }
    public Material getIcon() { return icon; }
    public String getEmoji() { return emoji; }
    public boolean isWorldRestricted() { return worldRestricted; }
    public List<String> getAllowedWorlds() { return allowedWorlds; }
    
    /**
     * Check if this category is available in the given world.
     */
    public boolean isAvailableInWorld(String worldName) {
        if (!worldRestricted) return true;
        if (allowedWorlds == null || allowedWorlds.isEmpty()) return true;
        return allowedWorlds.contains(worldName.toLowerCase());
    }
    
    /**
     * Get the message to show when category is not available in current world.
     */
    public String getWorldRestrictionMessage() {
        return "§c§lעליך להיות בעולם הבנייה כדי להשתמש";
    }
}

