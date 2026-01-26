package com.englishroom.overhead.shop.repository;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.shop.model.ShopCategory;
import com.englishroom.overhead.shop.model.ShopItem;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.potion.PotionType;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * Repository for loading shop items from YAML configuration.
 */
public class ShopItemRepository {
    
    private final OverheadCursorPlugin plugin;
    private final Map<String, ShopItem> items = new HashMap<>();
    private final Map<ShopCategory, List<ShopItem>> itemsByCategory = new HashMap<>();
    
    private File configFile;
    private FileConfiguration config;
    
    public ShopItemRepository(OverheadCursorPlugin plugin) {
        this.plugin = plugin;
    }
    
    /**
     * Initialize and load items.
     */
    public void initialize() {
        configFile = new File(plugin.getDataFolder(), "shop_items.yml");
        
        if (!configFile.exists()) {
            createDefaultConfig();
        }
        
        load();
    }
    
    /**
     * Load all shop items from configuration.
     */
    public void load() {
        items.clear();
        itemsByCategory.clear();
        
        // Initialize category lists
        for (ShopCategory category : ShopCategory.values()) {
            itemsByCategory.put(category, new ArrayList<>());
        }
        
        config = YamlConfiguration.loadConfiguration(configFile);
        
        ConfigurationSection itemsSection = config.getConfigurationSection("items");
        if (itemsSection != null) {
            for (String itemId : itemsSection.getKeys(false)) {
                ShopItem item = loadItem(itemId, itemsSection.getConfigurationSection(itemId));
                if (item != null) {
                    items.put(itemId, item);
                    itemsByCategory.get(item.getCategory()).add(item);
                }
            }
        }
        
        plugin.getLogger().info("Loaded " + items.size() + " shop items.");
    }
    
    /**
     * Load a single shop item from config section.
     */
    private ShopItem loadItem(String id, ConfigurationSection section) {
        if (section == null) return null;
        
        try {
            String displayName = section.getString("display_name", id);
            String materialStr = section.getString("material", "STONE");
            Material material = Material.matchMaterial(materialStr);
            if (material == null) {
                plugin.getLogger().warning("Invalid material for shop item " + id + ": " + materialStr);
                material = Material.STONE;
            }
            
            int amount = section.getInt("amount", 1);
            long price = section.getLong("price", 0);
            int durationDays = section.getInt("duration_days", 0);
            int maxUses = section.getInt("max_uses", 0);
            List<String> description = section.getStringList("description");
            String purchaseMessage = section.getString("purchase_message", "");
            String expireMessage = section.getString("expire_message", "");
            
            String categoryStr = section.getString("category", "ITEMS");
            ShopCategory category;
            try {
                category = ShopCategory.valueOf(categoryStr.toUpperCase());
            } catch (IllegalArgumentException e) {
                category = ShopCategory.ITEMS;
            }
            
            List<String> allowedWorlds = section.getStringList("allowed_worlds");
            boolean global = section.getBoolean("global", false);
            
            // Potion-specific
            PotionType potionType = null;
            String potionTypeStr = section.getString("potion_type", null);
            if (potionTypeStr != null) {
                try {
                    potionType = PotionType.valueOf(potionTypeStr.toUpperCase());
                } catch (IllegalArgumentException e) {
                    plugin.getLogger().warning("Invalid potion type for " + id + ": " + potionTypeStr);
                }
            }
            int potionDuration = section.getInt("potion_duration", 0);
            
            return new ShopItem.Builder()
                    .id(id)
                    .displayName(displayName)
                    .material(material)
                    .amount(amount)
                    .price(price)
                    .durationDays(durationDays)
                    .maxUses(maxUses)
                    .description(description)
                    .purchaseMessage(purchaseMessage)
                    .expireMessage(expireMessage)
                    .category(category)
                    .allowedWorlds(allowedWorlds)
                    .global(global)
                    .potionType(potionType)
                    .potionDurationSeconds(potionDuration)
                    .build();
                    
        } catch (Exception e) {
            plugin.getLogger().warning("Error loading shop item " + id + ": " + e.getMessage());
            return null;
        }
    }
    
    /**
     * Create default configuration file.
     */
    private void createDefaultConfig() {
        try {
            configFile.getParentFile().mkdirs();
            configFile.createNewFile();
            
            FileConfiguration defaultConfig = YamlConfiguration.loadConfiguration(configFile);
            
            // Header comment
            defaultConfig.options().header(
                "=============================================================\n" +
                "  Shop Items Configuration - חנות הגיבורים\n" +
                "=============================================================\n" +
                "\n" +
                "  Duration: in days (0 = unlimited time)\n" +
                "  Max Uses: number of uses (0 = unlimited uses)\n" +
                "  Price: in CC (Courage Coins)\n" +
                "  Category: FLIGHT, ITEMS, COSMETICS, PETS, DECORATIONS,\n" +
                "            WEAPONS, FOOD, POTIONS, SPAWN_EGGS\n" +
                "  Global: true = can be used anywhere, false = check allowed_worlds\n" +
                "  Allowed Worlds: list of worlds where item can be used (empty = all)\n" +
                "\n" +
                "  NOTE: DECORATIONS category is world-restricted to build/students\n" +
                "\n" +
                "============================================================="
            );
            
            // === FLIGHT CATEGORY ===
            
            // Elytra
            defaultConfig.set("items.elytra.display_name", "כנפי האומץ");
            defaultConfig.set("items.elytra.material", "ELYTRA");
            defaultConfig.set("items.elytra.price", 500);
            defaultConfig.set("items.elytra.duration_days", 3);
            defaultConfig.set("items.elytra.max_uses", 100);
            defaultConfig.set("items.elytra.category", "FLIGHT");
            defaultConfig.set("items.elytra.global", false);
            defaultConfig.set("items.elytra.allowed_worlds", List.of("students"));
            defaultConfig.set("items.elytra.description", List.of(
                "§7כנפיים לעוף בשמיים!",
                "§e⏱ תוקף: 3 ימים",
                "§e🔢 שימושים: 100"
            ));
            defaultConfig.set("items.elytra.purchase_message", "עכשיו יש לך כנפיים! תעוף לגבהים חדשים!");
            defaultConfig.set("items.elytra.expire_message", "כנפי האומץ שלך נגמרו! קנה חדשות בחנות.");
            
            // Firework Bundle
            defaultConfig.set("items.firework_bundle.display_name", "חבילת זיקוקים");
            defaultConfig.set("items.firework_bundle.material", "FIREWORK_ROCKET");
            defaultConfig.set("items.firework_bundle.amount", 32);
            defaultConfig.set("items.firework_bundle.price", 50);
            defaultConfig.set("items.firework_bundle.duration_days", 0);
            defaultConfig.set("items.firework_bundle.max_uses", 0);
            defaultConfig.set("items.firework_bundle.category", "FLIGHT");
            defaultConfig.set("items.firework_bundle.global", false);
            defaultConfig.set("items.firework_bundle.allowed_worlds", List.of("students"));
            defaultConfig.set("items.firework_bundle.description", List.of(
                "§7זיקוקים לטיסה עם אליטרה",
                "§e🔢 כמות: 32"
            ));
            defaultConfig.set("items.firework_bundle.purchase_message", "זיקוקים מוכנים להמראה!");
            
            // === ITEMS CATEGORY ===
            
            // Ender Pearl Pack
            defaultConfig.set("items.ender_pearl_pack.display_name", "פנינות טלפורט");
            defaultConfig.set("items.ender_pearl_pack.material", "ENDER_PEARL");
            defaultConfig.set("items.ender_pearl_pack.amount", 16);
            defaultConfig.set("items.ender_pearl_pack.price", 40);
            defaultConfig.set("items.ender_pearl_pack.duration_days", 0);
            defaultConfig.set("items.ender_pearl_pack.max_uses", 0);
            defaultConfig.set("items.ender_pearl_pack.category", "ITEMS");
            defaultConfig.set("items.ender_pearl_pack.global", false);
            defaultConfig.set("items.ender_pearl_pack.allowed_worlds", List.of("students"));
            defaultConfig.set("items.ender_pearl_pack.description", List.of(
                "§7קפוץ למרחקים!",
                "§e🔢 כמות: 16"
            ));
            defaultConfig.set("items.ender_pearl_pack.purchase_message", "קפיצת האמונה מוכנה!");
            
            // Invisibility Potion
            defaultConfig.set("items.invisibility_potion.display_name", "שיקוי היעלמות");
            defaultConfig.set("items.invisibility_potion.material", "POTION");
            defaultConfig.set("items.invisibility_potion.potion_type", "INVISIBILITY");
            defaultConfig.set("items.invisibility_potion.potion_duration", 180);
            defaultConfig.set("items.invisibility_potion.amount", 1);
            defaultConfig.set("items.invisibility_potion.price", 30);
            defaultConfig.set("items.invisibility_potion.duration_days", 0);
            defaultConfig.set("items.invisibility_potion.max_uses", 0);
            defaultConfig.set("items.invisibility_potion.category", "ITEMS");
            defaultConfig.set("items.invisibility_potion.global", false);
            defaultConfig.set("items.invisibility_potion.allowed_worlds", List.of("students"));
            defaultConfig.set("items.invisibility_potion.description", List.of(
                "§7היעלם למשך 3 דקות!",
                "§e🔢 שימוש חד פעמי"
            ));
            defaultConfig.set("items.invisibility_potion.purchase_message", "עכשיו אף אחד לא יראה אותך!");
            
            // Chorus Fruit
            defaultConfig.set("items.chorus_fruit.display_name", "פרי הטלפורט");
            defaultConfig.set("items.chorus_fruit.material", "CHORUS_FRUIT");
            defaultConfig.set("items.chorus_fruit.amount", 8);
            defaultConfig.set("items.chorus_fruit.price", 25);
            defaultConfig.set("items.chorus_fruit.duration_days", 0);
            defaultConfig.set("items.chorus_fruit.max_uses", 0);
            defaultConfig.set("items.chorus_fruit.category", "ITEMS");
            defaultConfig.set("items.chorus_fruit.global", false);
            defaultConfig.set("items.chorus_fruit.allowed_worlds", List.of("students"));
            defaultConfig.set("items.chorus_fruit.description", List.of(
                "§7אכול וזוז למקום אקראי!",
                "§e🔢 כמות: 8"
            ));
            defaultConfig.set("items.chorus_fruit.purchase_message", "פרי הטלפורט מוכן!");
            
            // === COSMETICS CATEGORY ===
            
            // Star Particles
            defaultConfig.set("items.particle_stars.display_name", "עקבות כוכבים ⭐");
            defaultConfig.set("items.particle_stars.material", "NETHER_STAR");
            defaultConfig.set("items.particle_stars.price", 100);
            defaultConfig.set("items.particle_stars.duration_days", 3);
            defaultConfig.set("items.particle_stars.max_uses", 0);
            defaultConfig.set("items.particle_stars.category", "COSMETICS");
            defaultConfig.set("items.particle_stars.global", true);
            defaultConfig.set("items.particle_stars.description", List.of(
                "§7כוכבים עוקבים אחריך!",
                "§e⏱ תוקף: 3 ימים"
            ));
            defaultConfig.set("items.particle_stars.purchase_message", "עכשיו כוכבים עוקבים אחריך!");
            defaultConfig.set("items.particle_stars.expire_message", "עקבות הכוכבים נגמרו!");
            
            // Heart Particles
            defaultConfig.set("items.particle_hearts.display_name", "עקבות לבבות ❤️");
            defaultConfig.set("items.particle_hearts.material", "RED_DYE");
            defaultConfig.set("items.particle_hearts.price", 100);
            defaultConfig.set("items.particle_hearts.duration_days", 3);
            defaultConfig.set("items.particle_hearts.max_uses", 0);
            defaultConfig.set("items.particle_hearts.category", "COSMETICS");
            defaultConfig.set("items.particle_hearts.global", true);
            defaultConfig.set("items.particle_hearts.description", List.of(
                "§7לבבות עוקבים אחריך!",
                "§e⏱ תוקף: 3 ימים"
            ));
            defaultConfig.set("items.particle_hearts.purchase_message", "עכשיו לבבות עוקבים אחריך!");
            
            // === PETS CATEGORY ===
            
            // Cat Pet
            defaultConfig.set("items.pet_cat.display_name", "חתול נאמן 🐱");
            defaultConfig.set("items.pet_cat.material", "CAT_SPAWN_EGG");
            defaultConfig.set("items.pet_cat.price", 150);
            defaultConfig.set("items.pet_cat.duration_days", 3);
            defaultConfig.set("items.pet_cat.max_uses", 0);
            defaultConfig.set("items.pet_cat.category", "PETS");
            defaultConfig.set("items.pet_cat.global", true);
            defaultConfig.set("items.pet_cat.description", List.of(
                "§7חבר קטן שתמיד איתך!",
                "§e⏱ תוקף: 3 ימים"
            ));
            defaultConfig.set("items.pet_cat.purchase_message", "יש לך חתול חדש! הוא יעקוב אחריך.");
            defaultConfig.set("items.pet_cat.expire_message", "החתול שלך הלך לחופשה...");
            
            // Dog Pet
            defaultConfig.set("items.pet_dog.display_name", "כלב אמיץ 🐕");
            defaultConfig.set("items.pet_dog.material", "WOLF_SPAWN_EGG");
            defaultConfig.set("items.pet_dog.price", 150);
            defaultConfig.set("items.pet_dog.duration_days", 3);
            defaultConfig.set("items.pet_dog.max_uses", 0);
            defaultConfig.set("items.pet_dog.category", "PETS");
            defaultConfig.set("items.pet_dog.global", true);
            defaultConfig.set("items.pet_dog.description", List.of(
                "§7חבר נאמן שתמיד איתך!",
                "§e⏱ תוקף: 3 ימים"
            ));
            defaultConfig.set("items.pet_dog.purchase_message", "יש לך כלב חדש! הוא יעקוב אחריך.");
            defaultConfig.set("items.pet_dog.expire_message", "הכלב שלך הלך לחופשה...");
            
            // Parrot Pet
            defaultConfig.set("items.pet_parrot.display_name", "תוכי צבעוני 🦜");
            defaultConfig.set("items.pet_parrot.material", "PARROT_SPAWN_EGG");
            defaultConfig.set("items.pet_parrot.price", 180);
            defaultConfig.set("items.pet_parrot.duration_days", 3);
            defaultConfig.set("items.pet_parrot.max_uses", 0);
            defaultConfig.set("items.pet_parrot.category", "PETS");
            defaultConfig.set("items.pet_parrot.global", true);
            defaultConfig.set("items.pet_parrot.description", List.of("§7תוכי צבעוני שעף לידך!", "§e⏱ תוקף: 3 ימים"));
            defaultConfig.set("items.pet_parrot.purchase_message", "יש לך תוכי חדש!");
            defaultConfig.set("items.pet_parrot.expire_message", "התוכי שלך הלך לחופשה...");
            
            // === MORE COSMETICS (PARTICLES) ===
            
            // Flame Particles
            defaultConfig.set("items.particle_flames.display_name", "עקבות אש 🔥");
            defaultConfig.set("items.particle_flames.material", "BLAZE_POWDER");
            defaultConfig.set("items.particle_flames.price", 120);
            defaultConfig.set("items.particle_flames.duration_days", 3);
            defaultConfig.set("items.particle_flames.max_uses", 0);
            defaultConfig.set("items.particle_flames.category", "COSMETICS");
            defaultConfig.set("items.particle_flames.global", true);
            defaultConfig.set("items.particle_flames.description", List.of("§7להבות עוקבות אחריך!", "§e⏱ תוקף: 3 ימים"));
            defaultConfig.set("items.particle_flames.purchase_message", "עכשיו אש עוקבת אחריך!");
            
            // Note Particles
            defaultConfig.set("items.particle_notes.display_name", "עקבות מוזיקה 🎵");
            defaultConfig.set("items.particle_notes.material", "NOTE_BLOCK");
            defaultConfig.set("items.particle_notes.price", 100);
            defaultConfig.set("items.particle_notes.duration_days", 3);
            defaultConfig.set("items.particle_notes.max_uses", 0);
            defaultConfig.set("items.particle_notes.category", "COSMETICS");
            defaultConfig.set("items.particle_notes.global", true);
            defaultConfig.set("items.particle_notes.description", List.of("§7תווים עוקבים אחריך!", "§e⏱ תוקף: 3 ימים"));
            defaultConfig.set("items.particle_notes.purchase_message", "עכשיו מוזיקה עוקבת אחריך!");
            
            // Sparkle Particles
            defaultConfig.set("items.particle_sparkle.display_name", "עקבות נצנצים ✨");
            defaultConfig.set("items.particle_sparkle.material", "GLOWSTONE_DUST");
            defaultConfig.set("items.particle_sparkle.price", 110);
            defaultConfig.set("items.particle_sparkle.duration_days", 3);
            defaultConfig.set("items.particle_sparkle.max_uses", 0);
            defaultConfig.set("items.particle_sparkle.category", "COSMETICS");
            defaultConfig.set("items.particle_sparkle.global", true);
            defaultConfig.set("items.particle_sparkle.description", List.of("§7נצנצים עוקבים אחריך!", "§e⏱ תוקף: 3 ימים"));
            defaultConfig.set("items.particle_sparkle.purchase_message", "עכשיו נצנצים עוקבים אחריך!");
            
            // Portal Particles
            defaultConfig.set("items.particle_portal.display_name", "עקבות פורטל 🌀");
            defaultConfig.set("items.particle_portal.material", "ENDER_EYE");
            defaultConfig.set("items.particle_portal.price", 150);
            defaultConfig.set("items.particle_portal.duration_days", 3);
            defaultConfig.set("items.particle_portal.max_uses", 0);
            defaultConfig.set("items.particle_portal.category", "COSMETICS");
            defaultConfig.set("items.particle_portal.global", true);
            defaultConfig.set("items.particle_portal.description", List.of("§7חלקיקי פורטל עוקבים אחריך!", "§e⏱ תוקף: 3 ימים"));
            defaultConfig.set("items.particle_portal.purchase_message", "עכשיו פורטל עוקב אחריך!");
            
            // Soul Fire Particles
            defaultConfig.set("items.particle_soul_fire.display_name", "עקבות אש נשמות 💙");
            defaultConfig.set("items.particle_soul_fire.material", "SOUL_TORCH");
            defaultConfig.set("items.particle_soul_fire.price", 180);
            defaultConfig.set("items.particle_soul_fire.duration_days", 3);
            defaultConfig.set("items.particle_soul_fire.max_uses", 0);
            defaultConfig.set("items.particle_soul_fire.category", "COSMETICS");
            defaultConfig.set("items.particle_soul_fire.global", true);
            defaultConfig.set("items.particle_soul_fire.description", List.of("§7להבות כחולות עוקבות אחריך!", "§e⏱ תוקף: 3 ימים"));
            defaultConfig.set("items.particle_soul_fire.purchase_message", "עכשיו אש נשמות עוקבת אחריך!");
            
            // Snowflake Particles
            defaultConfig.set("items.particle_snowflake.display_name", "עקבות שלג ❄️");
            defaultConfig.set("items.particle_snowflake.material", "SNOWBALL");
            defaultConfig.set("items.particle_snowflake.price", 100);
            defaultConfig.set("items.particle_snowflake.duration_days", 3);
            defaultConfig.set("items.particle_snowflake.max_uses", 0);
            defaultConfig.set("items.particle_snowflake.category", "COSMETICS");
            defaultConfig.set("items.particle_snowflake.global", true);
            defaultConfig.set("items.particle_snowflake.description", List.of("§7פתיתי שלג עוקבים אחריך!", "§e⏱ תוקף: 3 ימים"));
            defaultConfig.set("items.particle_snowflake.purchase_message", "עכשיו שלג עוקב אחריך!");
            
            // Cherry Particles
            defaultConfig.set("items.particle_cherry.display_name", "עקבות דובדבן 🌸");
            defaultConfig.set("items.particle_cherry.material", "CHERRY_SAPLING");
            defaultConfig.set("items.particle_cherry.price", 130);
            defaultConfig.set("items.particle_cherry.duration_days", 3);
            defaultConfig.set("items.particle_cherry.max_uses", 0);
            defaultConfig.set("items.particle_cherry.category", "COSMETICS");
            defaultConfig.set("items.particle_cherry.global", true);
            defaultConfig.set("items.particle_cherry.description", List.of("§7עלי דובדבן עוקבים אחריך!", "§e⏱ תוקף: 3 ימים"));
            defaultConfig.set("items.particle_cherry.purchase_message", "עכשיו עלי דובדבן עוקבים אחריך!");
            
            // === DECORATIONS CATEGORY (World-restricted: build, students) ===
            
            // Lanterns
            defaultConfig.set("items.deco_lantern.display_name", "פנסים מאירים 🏮");
            defaultConfig.set("items.deco_lantern.material", "LANTERN");
            defaultConfig.set("items.deco_lantern.amount", 16);
            defaultConfig.set("items.deco_lantern.price", 80);
            defaultConfig.set("items.deco_lantern.category", "DECORATIONS");
            defaultConfig.set("items.deco_lantern.global", false);
            defaultConfig.set("items.deco_lantern.allowed_worlds", List.of("build", "students", "solo-build"));
            defaultConfig.set("items.deco_lantern.description", List.of("§7פנסים לקישוט הבית!", "§e🔢 כמות: 16"));
            defaultConfig.set("items.deco_lantern.purchase_message", "פנסים מוכנים לקישוט!");
            
            // Soul Lanterns
            defaultConfig.set("items.deco_soul_lantern.display_name", "פנסי נשמות 💙");
            defaultConfig.set("items.deco_soul_lantern.material", "SOUL_LANTERN");
            defaultConfig.set("items.deco_soul_lantern.amount", 16);
            defaultConfig.set("items.deco_soul_lantern.price", 100);
            defaultConfig.set("items.deco_soul_lantern.category", "DECORATIONS");
            defaultConfig.set("items.deco_soul_lantern.global", false);
            defaultConfig.set("items.deco_soul_lantern.allowed_worlds", List.of("build", "students", "solo-build"));
            defaultConfig.set("items.deco_soul_lantern.description", List.of("§7פנסים כחולים מיוחדים!", "§e🔢 כמות: 16"));
            defaultConfig.set("items.deco_soul_lantern.purchase_message", "פנסי נשמות מוכנים!");
            
            // Glow Berries
            defaultConfig.set("items.deco_glow_berries.display_name", "ענבי זוהר 🍇");
            defaultConfig.set("items.deco_glow_berries.material", "GLOW_BERRIES");
            defaultConfig.set("items.deco_glow_berries.amount", 32);
            defaultConfig.set("items.deco_glow_berries.price", 60);
            defaultConfig.set("items.deco_glow_berries.category", "DECORATIONS");
            defaultConfig.set("items.deco_glow_berries.global", false);
            defaultConfig.set("items.deco_glow_berries.allowed_worlds", List.of("build", "students", "solo-build"));
            defaultConfig.set("items.deco_glow_berries.description", List.of("§7צמחים זוהרים לקישוט!", "§e🔢 כמות: 32"));
            defaultConfig.set("items.deco_glow_berries.purchase_message", "ענבי זוהר מוכנים!");
            
            // Candles
            defaultConfig.set("items.deco_candles.display_name", "נרות צבעוניים 🕯️");
            defaultConfig.set("items.deco_candles.material", "CANDLE");
            defaultConfig.set("items.deco_candles.amount", 16);
            defaultConfig.set("items.deco_candles.price", 50);
            defaultConfig.set("items.deco_candles.category", "DECORATIONS");
            defaultConfig.set("items.deco_candles.global", false);
            defaultConfig.set("items.deco_candles.allowed_worlds", List.of("build", "students", "solo-build"));
            defaultConfig.set("items.deco_candles.description", List.of("§7נרות לאווירה!", "§e🔢 כמות: 16"));
            defaultConfig.set("items.deco_candles.purchase_message", "נרות מוכנים!");
            
            // Chains
            defaultConfig.set("items.deco_chains.display_name", "שרשראות ברזל ⛓️");
            defaultConfig.set("items.deco_chains.material", "CHAIN");
            defaultConfig.set("items.deco_chains.amount", 32);
            defaultConfig.set("items.deco_chains.price", 70);
            defaultConfig.set("items.deco_chains.category", "DECORATIONS");
            defaultConfig.set("items.deco_chains.global", false);
            defaultConfig.set("items.deco_chains.allowed_worlds", List.of("build", "students", "solo-build"));
            defaultConfig.set("items.deco_chains.description", List.of("§7שרשראות לתליה!", "§e🔢 כמות: 32"));
            defaultConfig.set("items.deco_chains.purchase_message", "שרשראות מוכנות!");
            
            // Item Frames
            defaultConfig.set("items.deco_item_frame.display_name", "מסגרות תמונה 🖼️");
            defaultConfig.set("items.deco_item_frame.material", "ITEM_FRAME");
            defaultConfig.set("items.deco_item_frame.amount", 8);
            defaultConfig.set("items.deco_item_frame.price", 40);
            defaultConfig.set("items.deco_item_frame.category", "DECORATIONS");
            defaultConfig.set("items.deco_item_frame.global", false);
            defaultConfig.set("items.deco_item_frame.allowed_worlds", List.of("build", "students", "solo-build"));
            defaultConfig.set("items.deco_item_frame.description", List.of("§7מסגרות לתמונות!", "§e🔢 כמות: 8"));
            defaultConfig.set("items.deco_item_frame.purchase_message", "מסגרות מוכנות!");
            
            // Glow Item Frames
            defaultConfig.set("items.deco_glow_frame.display_name", "מסגרות זוהרות ✨");
            defaultConfig.set("items.deco_glow_frame.material", "GLOW_ITEM_FRAME");
            defaultConfig.set("items.deco_glow_frame.amount", 8);
            defaultConfig.set("items.deco_glow_frame.price", 80);
            defaultConfig.set("items.deco_glow_frame.category", "DECORATIONS");
            defaultConfig.set("items.deco_glow_frame.global", false);
            defaultConfig.set("items.deco_glow_frame.allowed_worlds", List.of("build", "students", "solo-build"));
            defaultConfig.set("items.deco_glow_frame.description", List.of("§7מסגרות זוהרות!", "§e🔢 כמות: 8"));
            defaultConfig.set("items.deco_glow_frame.purchase_message", "מסגרות זוהרות מוכנות!");
            
            // Paintings
            defaultConfig.set("items.deco_painting.display_name", "ציורים 🎨");
            defaultConfig.set("items.deco_painting.material", "PAINTING");
            defaultConfig.set("items.deco_painting.amount", 8);
            defaultConfig.set("items.deco_painting.price", 60);
            defaultConfig.set("items.deco_painting.category", "DECORATIONS");
            defaultConfig.set("items.deco_painting.global", false);
            defaultConfig.set("items.deco_painting.allowed_worlds", List.of("build", "students", "solo-build"));
            defaultConfig.set("items.deco_painting.description", List.of("§7ציורים לקיר!", "§e🔢 כמות: 8"));
            defaultConfig.set("items.deco_painting.purchase_message", "ציורים מוכנים!");
            
            // Armor Stand
            defaultConfig.set("items.deco_armor_stand.display_name", "בובות תצוגה");
            defaultConfig.set("items.deco_armor_stand.material", "ARMOR_STAND");
            defaultConfig.set("items.deco_armor_stand.amount", 4);
            defaultConfig.set("items.deco_armor_stand.price", 100);
            defaultConfig.set("items.deco_armor_stand.category", "DECORATIONS");
            defaultConfig.set("items.deco_armor_stand.global", false);
            defaultConfig.set("items.deco_armor_stand.allowed_worlds", List.of("build", "students", "solo-build"));
            defaultConfig.set("items.deco_armor_stand.description", List.of("§7בובות להצגת שריון!", "§e🔢 כמות: 4"));
            defaultConfig.set("items.deco_armor_stand.purchase_message", "בובות תצוגה מוכנות!");
            
            // Flower Pot
            defaultConfig.set("items.deco_flower_pot.display_name", "עציצים 🪴");
            defaultConfig.set("items.deco_flower_pot.material", "FLOWER_POT");
            defaultConfig.set("items.deco_flower_pot.amount", 8);
            defaultConfig.set("items.deco_flower_pot.price", 30);
            defaultConfig.set("items.deco_flower_pot.category", "DECORATIONS");
            defaultConfig.set("items.deco_flower_pot.global", false);
            defaultConfig.set("items.deco_flower_pot.allowed_worlds", List.of("build", "students", "solo-build"));
            defaultConfig.set("items.deco_flower_pot.description", List.of("§7עציצים לפרחים!", "§e🔢 כמות: 8"));
            defaultConfig.set("items.deco_flower_pot.purchase_message", "עציצים מוכנים!");
            
            // Sea Pickle (glowing decorations)
            defaultConfig.set("items.deco_sea_pickle.display_name", "מלפפוני ים 🥒");
            defaultConfig.set("items.deco_sea_pickle.material", "SEA_PICKLE");
            defaultConfig.set("items.deco_sea_pickle.amount", 16);
            defaultConfig.set("items.deco_sea_pickle.price", 45);
            defaultConfig.set("items.deco_sea_pickle.category", "DECORATIONS");
            defaultConfig.set("items.deco_sea_pickle.global", false);
            defaultConfig.set("items.deco_sea_pickle.allowed_worlds", List.of("build", "students", "solo-build"));
            defaultConfig.set("items.deco_sea_pickle.description", List.of("§7קישוט זוהר למים!", "§e🔢 כמות: 16"));
            defaultConfig.set("items.deco_sea_pickle.purchase_message", "מלפפוני ים מוכנים!");
            
            // === WEAPONS CATEGORY (VERY EXPENSIVE) ===
            
            // Netherite Sword
            defaultConfig.set("items.weapon_netherite_sword.display_name", "חרב נתרייט ⚔️");
            defaultConfig.set("items.weapon_netherite_sword.material", "NETHERITE_SWORD");
            defaultConfig.set("items.weapon_netherite_sword.amount", 1);
            defaultConfig.set("items.weapon_netherite_sword.price", 5000);
            defaultConfig.set("items.weapon_netherite_sword.category", "WEAPONS");
            defaultConfig.set("items.weapon_netherite_sword.global", false);
            defaultConfig.set("items.weapon_netherite_sword.allowed_worlds", List.of("students"));
            defaultConfig.set("items.weapon_netherite_sword.description", List.of("§7החרב החזקה ביותר!", "§c§lמחיר יקר מאוד!"));
            defaultConfig.set("items.weapon_netherite_sword.purchase_message", "יש לך חרב נתרייט!");
            
            // Diamond Sword
            defaultConfig.set("items.weapon_diamond_sword.display_name", "חרב יהלום 💎");
            defaultConfig.set("items.weapon_diamond_sword.material", "DIAMOND_SWORD");
            defaultConfig.set("items.weapon_diamond_sword.amount", 1);
            defaultConfig.set("items.weapon_diamond_sword.price", 2000);
            defaultConfig.set("items.weapon_diamond_sword.category", "WEAPONS");
            defaultConfig.set("items.weapon_diamond_sword.global", false);
            defaultConfig.set("items.weapon_diamond_sword.allowed_worlds", List.of("students"));
            defaultConfig.set("items.weapon_diamond_sword.description", List.of("§7חרב יהלום חזקה!", "§c§lמחיר יקר!"));
            defaultConfig.set("items.weapon_diamond_sword.purchase_message", "יש לך חרב יהלום!");
            
            // Netherite Axe
            defaultConfig.set("items.weapon_netherite_axe.display_name", "גרזן נתרייט 🪓");
            defaultConfig.set("items.weapon_netherite_axe.material", "NETHERITE_AXE");
            defaultConfig.set("items.weapon_netherite_axe.amount", 1);
            defaultConfig.set("items.weapon_netherite_axe.price", 4500);
            defaultConfig.set("items.weapon_netherite_axe.category", "WEAPONS");
            defaultConfig.set("items.weapon_netherite_axe.global", false);
            defaultConfig.set("items.weapon_netherite_axe.allowed_worlds", List.of("students"));
            defaultConfig.set("items.weapon_netherite_axe.description", List.of("§7הגרזן החזק ביותר!", "§c§lמחיר יקר מאוד!"));
            defaultConfig.set("items.weapon_netherite_axe.purchase_message", "יש לך גרזן נתרייט!");
            
            // Trident
            defaultConfig.set("items.weapon_trident.display_name", "קלשון 🔱");
            defaultConfig.set("items.weapon_trident.material", "TRIDENT");
            defaultConfig.set("items.weapon_trident.amount", 1);
            defaultConfig.set("items.weapon_trident.price", 6000);
            defaultConfig.set("items.weapon_trident.category", "WEAPONS");
            defaultConfig.set("items.weapon_trident.global", false);
            defaultConfig.set("items.weapon_trident.allowed_worlds", List.of("students"));
            defaultConfig.set("items.weapon_trident.description", List.of("§7נשק נדיר ועוצמתי!", "§c§lנדיר ויקר!"));
            defaultConfig.set("items.weapon_trident.purchase_message", "יש לך קלשון!");
            
            // Bow
            defaultConfig.set("items.weapon_bow.display_name", "קשת 🏹");
            defaultConfig.set("items.weapon_bow.material", "BOW");
            defaultConfig.set("items.weapon_bow.amount", 1);
            defaultConfig.set("items.weapon_bow.price", 800);
            defaultConfig.set("items.weapon_bow.category", "WEAPONS");
            defaultConfig.set("items.weapon_bow.global", false);
            defaultConfig.set("items.weapon_bow.allowed_worlds", List.of("students"));
            defaultConfig.set("items.weapon_bow.description", List.of("§7קשת לירי מרחוק!", "§e🔢 כמות: 1"));
            defaultConfig.set("items.weapon_bow.purchase_message", "יש לך קשת!");
            
            // Crossbow
            defaultConfig.set("items.weapon_crossbow.display_name", "קשת מצולבת");
            defaultConfig.set("items.weapon_crossbow.material", "CROSSBOW");
            defaultConfig.set("items.weapon_crossbow.amount", 1);
            defaultConfig.set("items.weapon_crossbow.price", 1200);
            defaultConfig.set("items.weapon_crossbow.category", "WEAPONS");
            defaultConfig.set("items.weapon_crossbow.global", false);
            defaultConfig.set("items.weapon_crossbow.allowed_worlds", List.of("students"));
            defaultConfig.set("items.weapon_crossbow.description", List.of("§7קשת מצולבת חזקה!", "§e🔢 כמות: 1"));
            defaultConfig.set("items.weapon_crossbow.purchase_message", "יש לך קשת מצולבת!");
            
            // Arrows Bundle
            defaultConfig.set("items.weapon_arrows.display_name", "חבילת חיצים 🏹");
            defaultConfig.set("items.weapon_arrows.material", "ARROW");
            defaultConfig.set("items.weapon_arrows.amount", 64);
            defaultConfig.set("items.weapon_arrows.price", 300);
            defaultConfig.set("items.weapon_arrows.category", "WEAPONS");
            defaultConfig.set("items.weapon_arrows.global", false);
            defaultConfig.set("items.weapon_arrows.allowed_worlds", List.of("students"));
            defaultConfig.set("items.weapon_arrows.description", List.of("§7חיצים רגילים!", "§e🔢 כמות: 64"));
            defaultConfig.set("items.weapon_arrows.purchase_message", "יש לך חיצים!");
            
            // Shield
            defaultConfig.set("items.weapon_shield.display_name", "מגן 🛡️");
            defaultConfig.set("items.weapon_shield.material", "SHIELD");
            defaultConfig.set("items.weapon_shield.amount", 1);
            defaultConfig.set("items.weapon_shield.price", 500);
            defaultConfig.set("items.weapon_shield.category", "WEAPONS");
            defaultConfig.set("items.weapon_shield.global", false);
            defaultConfig.set("items.weapon_shield.allowed_worlds", List.of("students"));
            defaultConfig.set("items.weapon_shield.description", List.of("§7מגן להגנה!", "§e🔢 כמות: 1"));
            defaultConfig.set("items.weapon_shield.purchase_message", "יש לך מגן!");
            
            // Mace (1.21)
            defaultConfig.set("items.weapon_mace.display_name", "אלה ⚒️");
            defaultConfig.set("items.weapon_mace.material", "MACE");
            defaultConfig.set("items.weapon_mace.amount", 1);
            defaultConfig.set("items.weapon_mace.price", 8000);
            defaultConfig.set("items.weapon_mace.category", "WEAPONS");
            defaultConfig.set("items.weapon_mace.global", false);
            defaultConfig.set("items.weapon_mace.allowed_worlds", List.of("students"));
            defaultConfig.set("items.weapon_mace.description", List.of("§7נשק חדש ועוצמתי!", "§c§lהכי נדיר!"));
            defaultConfig.set("items.weapon_mace.purchase_message", "יש לך אלה!");
            
            // === FOOD CATEGORY (VERY EXPENSIVE - Best Food) ===
            
            // Enchanted Golden Apple
            defaultConfig.set("items.food_enchanted_apple.display_name", "תפוח זהב קסום 🍎✨");
            defaultConfig.set("items.food_enchanted_apple.material", "ENCHANTED_GOLDEN_APPLE");
            defaultConfig.set("items.food_enchanted_apple.amount", 1);
            defaultConfig.set("items.food_enchanted_apple.price", 3000);
            defaultConfig.set("items.food_enchanted_apple.category", "FOOD");
            defaultConfig.set("items.food_enchanted_apple.global", false);
            defaultConfig.set("items.food_enchanted_apple.allowed_worlds", List.of("students"));
            defaultConfig.set("items.food_enchanted_apple.description", List.of("§7האוכל הטוב ביותר במשחק!", "§c§lנדיר ויקר מאוד!"));
            defaultConfig.set("items.food_enchanted_apple.purchase_message", "יש לך תפוח זהב קסום!");
            
            // Golden Apple
            defaultConfig.set("items.food_golden_apple.display_name", "תפוח זהב 🍎");
            defaultConfig.set("items.food_golden_apple.material", "GOLDEN_APPLE");
            defaultConfig.set("items.food_golden_apple.amount", 4);
            defaultConfig.set("items.food_golden_apple.price", 800);
            defaultConfig.set("items.food_golden_apple.category", "FOOD");
            defaultConfig.set("items.food_golden_apple.global", false);
            defaultConfig.set("items.food_golden_apple.allowed_worlds", List.of("students"));
            defaultConfig.set("items.food_golden_apple.description", List.of("§7תפוח זהב עם אפקטים!", "§e🔢 כמות: 4"));
            defaultConfig.set("items.food_golden_apple.purchase_message", "יש לך תפוחי זהב!");
            
            // Golden Carrot
            defaultConfig.set("items.food_golden_carrot.display_name", "גזר זהב 🥕");
            defaultConfig.set("items.food_golden_carrot.material", "GOLDEN_CARROT");
            defaultConfig.set("items.food_golden_carrot.amount", 16);
            defaultConfig.set("items.food_golden_carrot.price", 400);
            defaultConfig.set("items.food_golden_carrot.category", "FOOD");
            defaultConfig.set("items.food_golden_carrot.global", false);
            defaultConfig.set("items.food_golden_carrot.allowed_worlds", List.of("students"));
            defaultConfig.set("items.food_golden_carrot.description", List.of("§7האוכל הכי משביע!", "§e🔢 כמות: 16"));
            defaultConfig.set("items.food_golden_carrot.purchase_message", "יש לך גזרי זהב!");
            
            // Cooked Beef
            defaultConfig.set("items.food_steak.display_name", "סטייק 🥩");
            defaultConfig.set("items.food_steak.material", "COOKED_BEEF");
            defaultConfig.set("items.food_steak.amount", 32);
            defaultConfig.set("items.food_steak.price", 200);
            defaultConfig.set("items.food_steak.category", "FOOD");
            defaultConfig.set("items.food_steak.global", false);
            defaultConfig.set("items.food_steak.allowed_worlds", List.of("students"));
            defaultConfig.set("items.food_steak.description", List.of("§7בשר מבושל!", "§e🔢 כמות: 32"));
            defaultConfig.set("items.food_steak.purchase_message", "יש לך סטייקים!");
            
            // Cooked Porkchop
            defaultConfig.set("items.food_porkchop.display_name", "צלע חזיר 🍖");
            defaultConfig.set("items.food_porkchop.material", "COOKED_PORKCHOP");
            defaultConfig.set("items.food_porkchop.amount", 32);
            defaultConfig.set("items.food_porkchop.price", 180);
            defaultConfig.set("items.food_porkchop.category", "FOOD");
            defaultConfig.set("items.food_porkchop.global", false);
            defaultConfig.set("items.food_porkchop.allowed_worlds", List.of("students"));
            defaultConfig.set("items.food_porkchop.description", List.of("§7בשר חזיר מבושל!", "§e🔢 כמות: 32"));
            defaultConfig.set("items.food_porkchop.purchase_message", "יש לך צלעות חזיר!");
            
            // Bread
            defaultConfig.set("items.food_bread.display_name", "לחם 🍞");
            defaultConfig.set("items.food_bread.material", "BREAD");
            defaultConfig.set("items.food_bread.amount", 64);
            defaultConfig.set("items.food_bread.price", 100);
            defaultConfig.set("items.food_bread.category", "FOOD");
            defaultConfig.set("items.food_bread.global", false);
            defaultConfig.set("items.food_bread.allowed_worlds", List.of("students"));
            defaultConfig.set("items.food_bread.description", List.of("§7לחם טעים!", "§e🔢 כמות: 64"));
            defaultConfig.set("items.food_bread.purchase_message", "יש לך לחם!");
            
            // === POTIONS CATEGORY (VERY VERY EXPENSIVE) ===
            
            // Strength Potion
            defaultConfig.set("items.potion_strength.display_name", "שיקוי כוח 💪");
            defaultConfig.set("items.potion_strength.material", "POTION");
            defaultConfig.set("items.potion_strength.potion_type", "STRENGTH");
            defaultConfig.set("items.potion_strength.potion_duration", 480);
            defaultConfig.set("items.potion_strength.amount", 1);
            defaultConfig.set("items.potion_strength.price", 1500);
            defaultConfig.set("items.potion_strength.category", "POTIONS");
            defaultConfig.set("items.potion_strength.global", false);
            defaultConfig.set("items.potion_strength.allowed_worlds", List.of("students"));
            defaultConfig.set("items.potion_strength.description", List.of("§7כוח מוגבר ל-8 דקות!", "§c§lיקר מאוד!"));
            defaultConfig.set("items.potion_strength.purchase_message", "יש לך שיקוי כוח!");
            
            // Speed Potion
            defaultConfig.set("items.potion_speed.display_name", "שיקוי מהירות ⚡");
            defaultConfig.set("items.potion_speed.material", "POTION");
            defaultConfig.set("items.potion_speed.potion_type", "SWIFTNESS");
            defaultConfig.set("items.potion_speed.potion_duration", 480);
            defaultConfig.set("items.potion_speed.amount", 1);
            defaultConfig.set("items.potion_speed.price", 1000);
            defaultConfig.set("items.potion_speed.category", "POTIONS");
            defaultConfig.set("items.potion_speed.global", false);
            defaultConfig.set("items.potion_speed.allowed_worlds", List.of("students"));
            defaultConfig.set("items.potion_speed.description", List.of("§7מהירות מוגברת ל-8 דקות!", "§c§lיקר מאוד!"));
            defaultConfig.set("items.potion_speed.purchase_message", "יש לך שיקוי מהירות!");
            
            // Regeneration Potion
            defaultConfig.set("items.potion_regen.display_name", "שיקוי התחדשות ❤️");
            defaultConfig.set("items.potion_regen.material", "POTION");
            defaultConfig.set("items.potion_regen.potion_type", "REGENERATION");
            defaultConfig.set("items.potion_regen.potion_duration", 120);
            defaultConfig.set("items.potion_regen.amount", 1);
            defaultConfig.set("items.potion_regen.price", 2000);
            defaultConfig.set("items.potion_regen.category", "POTIONS");
            defaultConfig.set("items.potion_regen.global", false);
            defaultConfig.set("items.potion_regen.allowed_worlds", List.of("students"));
            defaultConfig.set("items.potion_regen.description", List.of("§7התחדשות חיים ל-2 דקות!", "§c§lיקר מאוד!"));
            defaultConfig.set("items.potion_regen.purchase_message", "יש לך שיקוי התחדשות!");
            
            // Fire Resistance Potion
            defaultConfig.set("items.potion_fire_res.display_name", "שיקוי עמידות לאש 🔥");
            defaultConfig.set("items.potion_fire_res.material", "POTION");
            defaultConfig.set("items.potion_fire_res.potion_type", "FIRE_RESISTANCE");
            defaultConfig.set("items.potion_fire_res.potion_duration", 480);
            defaultConfig.set("items.potion_fire_res.amount", 1);
            defaultConfig.set("items.potion_fire_res.price", 800);
            defaultConfig.set("items.potion_fire_res.category", "POTIONS");
            defaultConfig.set("items.potion_fire_res.global", false);
            defaultConfig.set("items.potion_fire_res.allowed_worlds", List.of("students"));
            defaultConfig.set("items.potion_fire_res.description", List.of("§7עמידות לאש ל-8 דקות!", "§c§lיקר!"));
            defaultConfig.set("items.potion_fire_res.purchase_message", "יש לך שיקוי עמידות לאש!");
            
            // Night Vision Potion
            defaultConfig.set("items.potion_night_vision.display_name", "שיקוי ראיית לילה 👁️");
            defaultConfig.set("items.potion_night_vision.material", "POTION");
            defaultConfig.set("items.potion_night_vision.potion_type", "NIGHT_VISION");
            defaultConfig.set("items.potion_night_vision.potion_duration", 480);
            defaultConfig.set("items.potion_night_vision.amount", 1);
            defaultConfig.set("items.potion_night_vision.price", 600);
            defaultConfig.set("items.potion_night_vision.category", "POTIONS");
            defaultConfig.set("items.potion_night_vision.global", false);
            defaultConfig.set("items.potion_night_vision.allowed_worlds", List.of("students"));
            defaultConfig.set("items.potion_night_vision.description", List.of("§7ראיית לילה ל-8 דקות!", "§e🔢 שימוש חד פעמי"));
            defaultConfig.set("items.potion_night_vision.purchase_message", "יש לך שיקוי ראיית לילה!");
            
            // Water Breathing Potion
            defaultConfig.set("items.potion_water_breath.display_name", "שיקוי נשימה במים 🐠");
            defaultConfig.set("items.potion_water_breath.material", "POTION");
            defaultConfig.set("items.potion_water_breath.potion_type", "WATER_BREATHING");
            defaultConfig.set("items.potion_water_breath.potion_duration", 480);
            defaultConfig.set("items.potion_water_breath.amount", 1);
            defaultConfig.set("items.potion_water_breath.price", 700);
            defaultConfig.set("items.potion_water_breath.category", "POTIONS");
            defaultConfig.set("items.potion_water_breath.global", false);
            defaultConfig.set("items.potion_water_breath.allowed_worlds", List.of("students"));
            defaultConfig.set("items.potion_water_breath.description", List.of("§7נשימה במים ל-8 דקות!", "§e🔢 שימוש חד פעמי"));
            defaultConfig.set("items.potion_water_breath.purchase_message", "יש לך שיקוי נשימה במים!");
            
            // Jump Boost Potion
            defaultConfig.set("items.potion_jump.display_name", "שיקוי קפיצה 🦘");
            defaultConfig.set("items.potion_jump.material", "POTION");
            defaultConfig.set("items.potion_jump.potion_type", "LEAPING");
            defaultConfig.set("items.potion_jump.potion_duration", 480);
            defaultConfig.set("items.potion_jump.amount", 1);
            defaultConfig.set("items.potion_jump.price", 900);
            defaultConfig.set("items.potion_jump.category", "POTIONS");
            defaultConfig.set("items.potion_jump.global", false);
            defaultConfig.set("items.potion_jump.allowed_worlds", List.of("students"));
            defaultConfig.set("items.potion_jump.description", List.of("§7קפיצה גבוהה ל-8 דקות!", "§c§lיקר!"));
            defaultConfig.set("items.potion_jump.purchase_message", "יש לך שיקוי קפיצה!");
            
            // === SPAWN EGGS CATEGORY (VERY VERY EXPENSIVE) ===
            
            // Creeper Spawn Egg
            defaultConfig.set("items.egg_creeper.display_name", "ביצת קריפר 💣");
            defaultConfig.set("items.egg_creeper.material", "CREEPER_SPAWN_EGG");
            defaultConfig.set("items.egg_creeper.amount", 1);
            defaultConfig.set("items.egg_creeper.price", 3000);
            defaultConfig.set("items.egg_creeper.category", "SPAWN_EGGS");
            defaultConfig.set("items.egg_creeper.global", false);
            defaultConfig.set("items.egg_creeper.allowed_worlds", List.of("students"));
            defaultConfig.set("items.egg_creeper.description", List.of("§7יוצר קריפר!", "§c§lמסוכן!"));
            defaultConfig.set("items.egg_creeper.purchase_message", "יש לך ביצת קריפר!");
            
            // Zombie Spawn Egg
            defaultConfig.set("items.egg_zombie.display_name", "ביצת זומבי 🧟");
            defaultConfig.set("items.egg_zombie.material", "ZOMBIE_SPAWN_EGG");
            defaultConfig.set("items.egg_zombie.amount", 1);
            defaultConfig.set("items.egg_zombie.price", 2000);
            defaultConfig.set("items.egg_zombie.category", "SPAWN_EGGS");
            defaultConfig.set("items.egg_zombie.global", false);
            defaultConfig.set("items.egg_zombie.allowed_worlds", List.of("students"));
            defaultConfig.set("items.egg_zombie.description", List.of("§7יוצר זומבי!", "§c§lמסוכן!"));
            defaultConfig.set("items.egg_zombie.purchase_message", "יש לך ביצת זומבי!");
            
            // Skeleton Spawn Egg
            defaultConfig.set("items.egg_skeleton.display_name", "ביצת שלד 💀");
            defaultConfig.set("items.egg_skeleton.material", "SKELETON_SPAWN_EGG");
            defaultConfig.set("items.egg_skeleton.amount", 1);
            defaultConfig.set("items.egg_skeleton.price", 2500);
            defaultConfig.set("items.egg_skeleton.category", "SPAWN_EGGS");
            defaultConfig.set("items.egg_skeleton.global", false);
            defaultConfig.set("items.egg_skeleton.allowed_worlds", List.of("students"));
            defaultConfig.set("items.egg_skeleton.description", List.of("§7יוצר שלד!", "§c§lמסוכן!"));
            defaultConfig.set("items.egg_skeleton.purchase_message", "יש לך ביצת שלד!");
            
            // Spider Spawn Egg
            defaultConfig.set("items.egg_spider.display_name", "ביצת עכביש 🕷️");
            defaultConfig.set("items.egg_spider.material", "SPIDER_SPAWN_EGG");
            defaultConfig.set("items.egg_spider.amount", 1);
            defaultConfig.set("items.egg_spider.price", 2200);
            defaultConfig.set("items.egg_spider.category", "SPAWN_EGGS");
            defaultConfig.set("items.egg_spider.global", false);
            defaultConfig.set("items.egg_spider.allowed_worlds", List.of("students"));
            defaultConfig.set("items.egg_spider.description", List.of("§7יוצר עכביש!", "§c§lמסוכן!"));
            defaultConfig.set("items.egg_spider.purchase_message", "יש לך ביצת עכביש!");
            
            // Enderman Spawn Egg
            defaultConfig.set("items.egg_enderman.display_name", "ביצת אנדרמן 👾");
            defaultConfig.set("items.egg_enderman.material", "ENDERMAN_SPAWN_EGG");
            defaultConfig.set("items.egg_enderman.amount", 1);
            defaultConfig.set("items.egg_enderman.price", 4000);
            defaultConfig.set("items.egg_enderman.category", "SPAWN_EGGS");
            defaultConfig.set("items.egg_enderman.global", false);
            defaultConfig.set("items.egg_enderman.allowed_worlds", List.of("students"));
            defaultConfig.set("items.egg_enderman.description", List.of("§7יוצר אנדרמן!", "§c§lמאוד מסוכן!"));
            defaultConfig.set("items.egg_enderman.purchase_message", "יש לך ביצת אנדרמן!");
            
            // Blaze Spawn Egg
            defaultConfig.set("items.egg_blaze.display_name", "ביצת להבה 🔥");
            defaultConfig.set("items.egg_blaze.material", "BLAZE_SPAWN_EGG");
            defaultConfig.set("items.egg_blaze.amount", 1);
            defaultConfig.set("items.egg_blaze.price", 5000);
            defaultConfig.set("items.egg_blaze.category", "SPAWN_EGGS");
            defaultConfig.set("items.egg_blaze.global", false);
            defaultConfig.set("items.egg_blaze.allowed_worlds", List.of("students"));
            defaultConfig.set("items.egg_blaze.description", List.of("§7יוצר להבה!", "§c§lמאוד מסוכן!"));
            defaultConfig.set("items.egg_blaze.purchase_message", "יש לך ביצת להבה!");
            
            // Wither Skeleton Spawn Egg
            defaultConfig.set("items.egg_wither_skeleton.display_name", "ביצת שלד כהה ☠️");
            defaultConfig.set("items.egg_wither_skeleton.material", "WITHER_SKELETON_SPAWN_EGG");
            defaultConfig.set("items.egg_wither_skeleton.amount", 1);
            defaultConfig.set("items.egg_wither_skeleton.price", 6000);
            defaultConfig.set("items.egg_wither_skeleton.category", "SPAWN_EGGS");
            defaultConfig.set("items.egg_wither_skeleton.global", false);
            defaultConfig.set("items.egg_wither_skeleton.allowed_worlds", List.of("students"));
            defaultConfig.set("items.egg_wither_skeleton.description", List.of("§7יוצר שלד כהה!", "§c§lמאוד מאוד מסוכן!"));
            defaultConfig.set("items.egg_wither_skeleton.purchase_message", "יש לך ביצת שלד כהה!");
            
            // Phantom Spawn Egg
            defaultConfig.set("items.egg_phantom.display_name", "ביצת פאנטום 👻");
            defaultConfig.set("items.egg_phantom.material", "PHANTOM_SPAWN_EGG");
            defaultConfig.set("items.egg_phantom.amount", 1);
            defaultConfig.set("items.egg_phantom.price", 3500);
            defaultConfig.set("items.egg_phantom.category", "SPAWN_EGGS");
            defaultConfig.set("items.egg_phantom.global", false);
            defaultConfig.set("items.egg_phantom.allowed_worlds", List.of("students"));
            defaultConfig.set("items.egg_phantom.description", List.of("§7יוצר פאנטום!", "§c§lמסוכן!"));
            defaultConfig.set("items.egg_phantom.purchase_message", "יש לך ביצת פאנטום!");
            
            // Iron Golem Spawn Egg
            defaultConfig.set("items.egg_iron_golem.display_name", "ביצת גולם ברזל 🤖");
            defaultConfig.set("items.egg_iron_golem.material", "IRON_GOLEM_SPAWN_EGG");
            defaultConfig.set("items.egg_iron_golem.amount", 1);
            defaultConfig.set("items.egg_iron_golem.price", 4500);
            defaultConfig.set("items.egg_iron_golem.category", "SPAWN_EGGS");
            defaultConfig.set("items.egg_iron_golem.global", false);
            defaultConfig.set("items.egg_iron_golem.allowed_worlds", List.of("students"));
            defaultConfig.set("items.egg_iron_golem.description", List.of("§7יוצר גולם ברזל!", "§a§lידידותי!"));
            defaultConfig.set("items.egg_iron_golem.purchase_message", "יש לך ביצת גולם ברזל!");
            
            // Villager Spawn Egg
            defaultConfig.set("items.egg_villager.display_name", "ביצת כפרי 👨‍🌾");
            defaultConfig.set("items.egg_villager.material", "VILLAGER_SPAWN_EGG");
            defaultConfig.set("items.egg_villager.amount", 1);
            defaultConfig.set("items.egg_villager.price", 2500);
            defaultConfig.set("items.egg_villager.category", "SPAWN_EGGS");
            defaultConfig.set("items.egg_villager.global", false);
            defaultConfig.set("items.egg_villager.allowed_worlds", List.of("students"));
            defaultConfig.set("items.egg_villager.description", List.of("§7יוצר כפרי לסחר!", "§a§lידידותי!"));
            defaultConfig.set("items.egg_villager.purchase_message", "יש לך ביצת כפרי!");
            
            defaultConfig.save(configFile);
            plugin.getLogger().info("Created default shop_items.yml");
            
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to create shop_items.yml: " + e.getMessage());
        }
    }
    
    // === Getters ===
    
    public ShopItem getItem(String id) {
        return items.get(id);
    }
    
    public Collection<ShopItem> getAllItems() {
        return Collections.unmodifiableCollection(items.values());
    }
    
    public List<ShopItem> getItemsByCategory(ShopCategory category) {
        return Collections.unmodifiableList(itemsByCategory.getOrDefault(category, List.of()));
    }
    
    public boolean hasItem(String id) {
        return items.containsKey(id);
    }
}

