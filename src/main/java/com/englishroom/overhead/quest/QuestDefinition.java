package com.englishroom.overhead.quest;

import org.bukkit.Material;

/**
 * Represents a quest definition loaded from a quest YAML file.
 */
public class QuestDefinition {
    
    private final String id;
    private final String name;
    private final String description;
    private final String graduation;
    private final int coins;
    private final Material itemMaterial;
    
    public QuestDefinition(String id, String name, String description, String graduation, int coins, Material itemMaterial) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.graduation = graduation;
        this.coins = coins;
        this.itemMaterial = itemMaterial;
    }
    
    public String getId() {
        return id;
    }
    
    public String getName() {
        return name;
    }
    
    public String getDescription() {
        return description;
    }
    
    public String getGraduation() {
        return graduation;
    }
    
    public int getCoins() {
        return coins;
    }
    
    public Material getItemMaterial() {
        return itemMaterial;
    }
    
    @Override
    public String toString() {
        return "QuestDefinition{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", coins=" + coins +
                '}';
    }
}

