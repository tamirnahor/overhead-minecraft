package com.englishroom.overhead.lesson.repository;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * Repository for loading excellence values from ExcellenceValues.yml.
 */
public class ExcellenceRepository {

    private final Plugin plugin;
    private final Logger logger;
    private final List<ExcellenceValue> values = new ArrayList<>();

    public ExcellenceRepository(Plugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        loadValues();
    }

    /**
     * Load excellence values from ExcellenceValues.yml.
     */
    public void loadValues() {
        values.clear();

        // Try to load from plugin data folder first
        File configFile = new File(plugin.getDataFolder(), "ExcellenceValues.yml");
        FileConfiguration config;

        if (configFile.exists()) {
            config = YamlConfiguration.loadConfiguration(configFile);
        } else {
            // Load from resources and save to data folder
            try (InputStream is = plugin.getResource("ExcellenceValues.yml")) {
                if (is != null) {
                    config = YamlConfiguration.loadConfiguration(new InputStreamReader(is, StandardCharsets.UTF_8));
                    
                    // Save to data folder
                    plugin.getDataFolder().mkdirs();
                    config.save(configFile);
                } else {
                    logger.warning("ExcellenceValues.yml not found in resources!");
                    createDefaultValues();
                    return;
                }
            } catch (IOException e) {
                logger.warning("Failed to load ExcellenceValues.yml: " + e.getMessage());
                createDefaultValues();
                return;
            }
        }

        ConfigurationSection valuesSection = config.getConfigurationSection("values");
        if (valuesSection == null) {
            logger.warning("No 'values' section found in ExcellenceValues.yml!");
            createDefaultValues();
            return;
        }

        for (String key : valuesSection.getKeys(false)) {
            String label = valuesSection.getString(key + ".label", key);
            String hebrew = valuesSection.getString(key + ".hebrew", "");
            String materialName = valuesSection.getString(key + ".material", "PAPER");

            Material material;
            try {
                material = Material.valueOf(materialName.toUpperCase());
            } catch (IllegalArgumentException e) {
                logger.warning("Invalid material '" + materialName + "' for excellence value '" + key + "'. Using PAPER.");
                material = Material.PAPER;
            }

            values.add(new ExcellenceValue(key, label, hebrew, material));
        }

        logger.info("Loaded " + values.size() + " excellence values.");
    }

    /**
     * Create default values if config fails to load.
     */
    private void createDefaultValues() {
        values.add(new ExcellenceValue("assertiveness", "Assertiveness", "אסרטיביות", Material.IRON_SWORD));
        values.add(new ExcellenceValue("leadership", "Leadership", "מנהיגות", Material.GOLDEN_HELMET));
        values.add(new ExcellenceValue("resilience", "Resilience", "חוסן", Material.SHIELD));
        values.add(new ExcellenceValue("friendship", "Friendship", "חברות", Material.PINK_TULIP));
        values.add(new ExcellenceValue("patience", "Patience", "סבלנות", Material.CLOCK));
        values.add(new ExcellenceValue("focus", "Focus", "ריכוז", Material.SPYGLASS));
        values.add(new ExcellenceValue("empathy", "Empathy", "אמפתיה", Material.RED_DYE));
        values.add(new ExcellenceValue("teamwork", "Teamwork", "עבודת צוות", Material.CAMPFIRE));
        values.add(new ExcellenceValue("courage", "Courage", "אומץ", Material.DIAMOND_SWORD));
        values.add(new ExcellenceValue("kindness", "Kindness", "חסד", Material.COOKIE));
        values.add(new ExcellenceValue("responsibility", "Responsibility", "אחריות", Material.BOOK));
        values.add(new ExcellenceValue("perseverance", "Perseverance", "התמדה", Material.DIAMOND_PICKAXE));
        values.add(new ExcellenceValue("self_control", "Self-Control", "שליטה עצמית", Material.CHAIN));
        values.add(new ExcellenceValue("creativity", "Creativity", "יצירתיות", Material.PAINTING));
        values.add(new ExcellenceValue("problem_solving", "Problem-Solving", "פתרון בעיות", Material.REDSTONE_TORCH));
        values.add(new ExcellenceValue("respect", "Respect", "כבוד", Material.GOLDEN_APPLE));
        values.add(new ExcellenceValue("honesty", "Honesty", "יושר", Material.EMERALD));
        values.add(new ExcellenceValue("confidence", "Confidence", "ביטחון עצמי", Material.TOTEM_OF_UNDYING));
        values.add(new ExcellenceValue("cooperation", "Cooperation", "שיתוף פעולה", Material.CHEST));
        values.add(new ExcellenceValue("initiative", "Initiative", "יוזמה", Material.FIREWORK_ROCKET));
        
        logger.info("Loaded " + values.size() + " default excellence values.");
    }

    /**
     * Get all excellence values.
     */
    public List<ExcellenceValue> getAllValues() {
        return new ArrayList<>(values);
    }

    /**
     * Reload values from config.
     */
    public void reload() {
        loadValues();
    }

    /**
     * Represents a single excellence value.
     */
    public static class ExcellenceValue {
        private final String key;
        private final String label;
        private final String hebrew;
        private final Material material;

        public ExcellenceValue(String key, String label, String hebrew, Material material) {
            this.key = key;
            this.label = label;
            this.hebrew = hebrew;
            this.material = material;
        }

        public String getKey() {
            return key;
        }

        public String getLabel() {
            return label;
        }

        public String getHebrew() {
            return hebrew;
        }

        public Material getMaterial() {
            return material;
        }
    }
}

