package com.englishroom.overhead.book;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.build.BuildWorldManager;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.quest.QuestDefinition;
import com.englishroom.overhead.quest.QuestManager;
import com.englishroom.overhead.shop.ShopManager;
import com.englishroom.overhead.shop.model.PlayerPurchase;
import com.englishroom.overhead.shop.model.ShopCategory;
import com.englishroom.overhead.shop.model.ShopItem;
import com.englishroom.overhead.shop.repository.PurchaseRepository;
import com.englishroom.overhead.shop.repository.ShopItemRepository;
import com.englishroom.overhead.webhook.ExternalQuestManager;
import com.englishroom.overhead.webhook.RewardDeliveryService;
import com.englishroom.overhead.webhook.WebhookPayload;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Manages the Book of Courage GUI menus.
 */
public class BookGUIManager implements Listener {
    
    private final OverheadCursorPlugin plugin;
    private QuestManager questManager;
    private LessonService lessonService;
    private ExternalQuestManager externalQuestManager;
    private RewardDeliveryService rewardDeliveryService;
    private ShopManager shopManager;
    private BuildWorldManager buildWorldManager;
    
    // GUI Titles
    public static final String MAIN_GUI_TITLE = "Book of Courage";
    public static final String QUESTS_GUI_TITLE = "Courage Quests";
    public static final String TELEPORT_GUI_TITLE = "טלפורט";
    public static final String REWARDS_GUI_TITLE = "פרסים ממתינים";
    public static final String COSMETICS_TOGGLE_GUI_TITLE = "הקוסמטיקה שלי";
    
    // NamespacedKey for reward IDs in item PDC
    private NamespacedKey rewardIdKey;
    
    // Teleport commands (configurable)
    private String smpCommand = "mvtp students";
    private String spawnCommand = "mvtp t_hub";
    private String soloBuildCommand = "mvtp solo-build";
    
    public BookGUIManager(OverheadCursorPlugin plugin) {
        this.plugin = plugin;
        this.rewardIdKey = new NamespacedKey(plugin, "reward_id");
    }
    
    /**
     * Set the quest manager reference.
     */
    public void setQuestManager(QuestManager questManager) {
        this.questManager = questManager;
    }
    
    /**
     * Set the lesson service reference for checking if players are in lessons.
     */
    public void setLessonService(LessonService lessonService) {
        this.lessonService = lessonService;
    }
    
    /**
     * Set the external quest manager for pending rewards.
     */
    public void setExternalQuestManager(ExternalQuestManager externalQuestManager) {
        this.externalQuestManager = externalQuestManager;
    }
    
    /**
     * Set the reward delivery service.
     */
    public void setRewardDeliveryService(RewardDeliveryService rewardDeliveryService) {
        this.rewardDeliveryService = rewardDeliveryService;
    }
    
    /**
     * Set the shop manager for shop access.
     */
    public void setShopManager(ShopManager shopManager) {
        this.shopManager = shopManager;
    }
    
    /**
     * Set the build world manager for build world features.
     */
    public void setBuildWorldManager(BuildWorldManager buildWorldManager) {
        this.buildWorldManager = buildWorldManager;
    }
    
    /**
     * Configure teleport commands.
     */
    public void configureTeleport(String smpCommand, String spawnCommand) {
        this.smpCommand = smpCommand;
        this.spawnCommand = spawnCommand;
    }
    
    /**
     * Open the main Book of Courage GUI.
     */
    public void openMainGUI(Player player) {
        Inventory gui = Bukkit.createInventory(null, 27, Component.text(MAIN_GUI_TITLE)
                .color(NamedTextColor.GOLD)
                .decoration(TextDecoration.BOLD, true));
        
        // Fill with glass panes
        ItemStack filler = createFillerPane();
        for (int i = 0; i < gui.getSize(); i++) {
            gui.setItem(i, filler);
        }
        
        // Check for pending rewards
        int pendingCount = 0;
        if (externalQuestManager != null) {
            pendingCount = externalQuestManager.getPendingRewardCount(player.getUniqueId());
        }
        
        // Pending Rewards button (slot 4 - top center) - ONLY show if there are pending rewards
        if (pendingCount > 0) {
            ItemStack rewardsItem = new ItemStack(Material.CHEST);
            rewardsItem.setAmount(Math.min(pendingCount, 64));
            ItemMeta rewardsMeta = rewardsItem.getItemMeta();
            if (rewardsMeta != null) {
                rewardsMeta.displayName(Component.text("🎁 פרסים ממתינים! 🎁")
                        .color(NamedTextColor.GREEN)
                        .decoration(TextDecoration.BOLD, true)
                        .decoration(TextDecoration.ITALIC, false));
                rewardsMeta.lore(List.of(
                        Component.text("יש לך " + pendingCount + " פרסים ממתינים!")
                                .color(NamedTextColor.YELLOW)
                                .decoration(TextDecoration.ITALIC, false),
                        Component.empty(),
                        Component.text("לחץ כדי לקבל את הפרסים שלך")
                                .color(NamedTextColor.GRAY)
                                .decoration(TextDecoration.ITALIC, false)
                ));
                rewardsItem.setItemMeta(rewardsMeta);
            }
            gui.setItem(4, rewardsItem);
        }
        
        // Courage Quests button (slot 11 - left center)
        ItemStack questsItem = new ItemStack(Material.ENCHANTED_BOOK);
        ItemMeta questsMeta = questsItem.getItemMeta();
        if (questsMeta != null) {
            questsMeta.displayName(Component.text("משימות אומץ")
                    .color(NamedTextColor.LIGHT_PURPLE)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            questsMeta.lore(List.of(
                    Component.text("לחץ לצפייה במשימות האומץ")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            questsItem.setItemMeta(questsMeta);
        }
        gui.setItem(11, questsItem);
        
        // Shop button (slot 13 - center)
        ItemStack shopItem = new ItemStack(Material.EMERALD);
        ItemMeta shopMeta = shopItem.getItemMeta();
        if (shopMeta != null) {
            // Get player's CC for display
            long playerCC = plugin.getStoredCC(player.getUniqueId());
            
            shopMeta.displayName(Component.text("🏪 חנות הגיבורים")
                    .color(NamedTextColor.GREEN)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            shopMeta.lore(List.of(
                    Component.text("לחץ לפתיחת החנות")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.empty(),
                    Component.text("§6מטבעות: " + plugin.formatCC(playerCC) + " ¢¢")
            ));
            shopItem.setItemMeta(shopMeta);
        }
        gui.setItem(13, shopItem);
        
        // Teleport button (slot 15 - right center)
        ItemStack teleportItem = new ItemStack(Material.ENDER_PEARL);
        ItemMeta teleportMeta = teleportItem.getItemMeta();
        if (teleportMeta != null) {
            teleportMeta.displayName(Component.text("טלפורט")
                    .color(NamedTextColor.AQUA)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            teleportMeta.lore(List.of(
                    Component.text("לחץ לפתיחת תפריט הטלפורט")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            teleportItem.setItemMeta(teleportMeta);
        }
        gui.setItem(15, teleportItem);
        
        // My Cosmetics button (slot 22 - bottom center)
        ItemStack cosmeticsItem = new ItemStack(Material.ARMOR_STAND);
        ItemMeta cosmeticsMeta = cosmeticsItem.getItemMeta();
        if (cosmeticsMeta != null) {
            cosmeticsMeta.displayName(Component.text("✨ הקוסמטיקה שלי")
                    .color(NamedTextColor.LIGHT_PURPLE)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            cosmeticsMeta.lore(List.of(
                    Component.text("הפעל/כבה אפקטים וחיות מחמד")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            cosmeticsItem.setItemMeta(cosmeticsMeta);
        }
        gui.setItem(22, cosmeticsItem);
        
        // Build World button (slot 20 - bottom left) - only show in build world
        if (buildWorldManager != null && buildWorldManager.isEnabled() && buildWorldManager.isInBuildWorld(player)) {
            ItemStack buildItem = new ItemStack(Material.BRICKS);
            ItemMeta buildMeta = buildItem.getItemMeta();
            if (buildMeta != null) {
                buildMeta.displayName(Component.text("🏗️ בנייה")
                        .color(NamedTextColor.YELLOW)
                        .decoration(TextDecoration.BOLD, true)
                        .decoration(TextDecoration.ITALIC, false));
                buildMeta.lore(List.of(
                        Component.text("נהל את חלקות הבנייה שלך")
                                .color(NamedTextColor.GRAY)
                                .decoration(TextDecoration.ITALIC, false)
                ));
                buildItem.setItemMeta(buildMeta);
            }
            gui.setItem(20, buildItem);
        }
        
        player.openInventory(gui);
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1.0f, 1.0f);
    }
    
    /**
     * Open the Quests GUI.
     */
    public void openQuestsGUI(Player player) {
        Inventory gui = Bukkit.createInventory(null, 54, Component.text(QUESTS_GUI_TITLE)
                .color(NamedTextColor.LIGHT_PURPLE)
                .decoration(TextDecoration.BOLD, true));
        
        // Fill with glass panes
        ItemStack filler = createFillerPane();
        for (int i = 0; i < gui.getSize(); i++) {
            gui.setItem(i, filler);
        }
        
        // Get player's completed quests
        UUID playerUUID = player.getUniqueId();
        List<String> completedInstanceIds = plugin.getCompletedQuests(playerUUID);
        
        // Add quest items starting at slot 10 (avoiding edges)
        int slot = 10;
        if (questManager != null) {
            for (QuestDefinition quest : questManager.getAllQuests()) {
                if (slot >= 44) break; // Leave room for back button
                
                // Skip edge slots
                while (slot % 9 == 0 || slot % 9 == 8) {
                    slot++;
                    if (slot >= 44) break;
                }
                
                boolean completed = questManager.hasCompletedQuest(playerUUID, quest.getId(), completedInstanceIds);
                ItemStack questItem = createQuestItem(quest, completed);
                gui.setItem(slot, questItem);
                slot++;
            }
        }
        
        // Back button (slot 49 - bottom center)
        gui.setItem(49, createBackButton());
        
        player.openInventory(gui);
    }
    
    /**
     * Create a quest item for the GUI.
     */
    private ItemStack createQuestItem(QuestDefinition quest, boolean completed) {
        ItemStack item = new ItemStack(quest.getItemMaterial());
        ItemMeta meta = item.getItemMeta();
        
        if (meta != null) {
            // Name with completion color
            NamedTextColor nameColor = completed ? NamedTextColor.GREEN : NamedTextColor.RED;
            meta.displayName(Component.text(quest.getName())
                    .color(nameColor)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            
            // Build lore
            List<Component> lore = new ArrayList<>();
            
            // Description
            if (quest.getDescription() != null && !quest.getDescription().isEmpty()) {
                lore.add(Component.text(quest.getDescription())
                        .color(NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false));
            }
            
            lore.add(Component.empty());
            
            // Graduation method
            lore.add(Component.text("סיום: " + quest.getGraduation())
                    .color(NamedTextColor.YELLOW)
                    .decoration(TextDecoration.ITALIC, false));
            
            // Coins reward
            NamedTextColor coinsColor = completed ? NamedTextColor.GREEN : NamedTextColor.GOLD;
            lore.add(Component.text("פרס: " + quest.getCoins() + " ¢¢")
                    .color(coinsColor)
                    .decoration(TextDecoration.ITALIC, false));
            
            lore.add(Component.empty());
            
            // Completion status
            if (completed) {
                lore.add(Component.text("✓ הושלם")
                        .color(NamedTextColor.GREEN)
                        .decoration(TextDecoration.BOLD, true)
                        .decoration(TextDecoration.ITALIC, false));
            } else {
                lore.add(Component.text("✗ לא הושלם")
                        .color(NamedTextColor.RED)
                        .decoration(TextDecoration.BOLD, true)
                        .decoration(TextDecoration.ITALIC, false));
            }
            
            meta.lore(lore);
            item.setItemMeta(meta);
        }
        
        return item;
    }
    
    /**
     * Open the Teleport GUI.
     */
    public void openTeleportGUI(Player player) {
        Inventory gui = Bukkit.createInventory(null, 27, Component.text(TELEPORT_GUI_TITLE)
                .color(NamedTextColor.AQUA)
                .decoration(TextDecoration.BOLD, true));
        
        // Fill with glass panes
        ItemStack filler = createFillerPane();
        for (int i = 0; i < gui.getSize(); i++) {
            gui.setItem(i, filler);
        }
        
        // SMP Map button (slot 11 - left center)
        ItemStack smpItem = new ItemStack(Material.GRASS_BLOCK);
        ItemMeta smpMeta = smpItem.getItemMeta();
        if (smpMeta != null) {
            smpMeta.displayName(Component.text("SMP Map")
                    .color(NamedTextColor.GREEN)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            smpMeta.lore(List.of(
                    Component.text("לחץ לטלפורט לעולם SMP")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            smpItem.setItemMeta(smpMeta);
        }
        gui.setItem(11, smpItem);
        
        // Solo Build button (slot 13 - center)
        ItemStack soloBuildItem = new ItemStack(Material.BRICKS);
        ItemMeta soloBuildMeta = soloBuildItem.getItemMeta();
        if (soloBuildMeta != null) {
            soloBuildMeta.displayName(Component.text("Solo Build")
                    .color(NamedTextColor.GOLD)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            soloBuildMeta.lore(List.of(
                    Component.text("לחץ לטלפורט לעולם הבנייה הפרטי")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            soloBuildItem.setItemMeta(soloBuildMeta);
        }
        gui.setItem(13, soloBuildItem);
        
        // Spawn button (slot 15 - right center)
        ItemStack spawnItem = new ItemStack(Material.NETHER_STAR);
        ItemMeta spawnMeta = spawnItem.getItemMeta();
        if (spawnMeta != null) {
            spawnMeta.displayName(Component.text("Spawn")
                    .color(NamedTextColor.YELLOW)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            spawnMeta.lore(List.of(
                    Component.text("לחץ לחזרה ל-Spawn")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            spawnItem.setItemMeta(spawnMeta);
        }
        gui.setItem(15, spawnItem);
        
        // Back button (slot 22 - bottom center)
        gui.setItem(22, createBackButton());
        
        player.openInventory(gui);
    }
    
    /**
     * Open the Pending Rewards GUI.
     */
    public void openPendingRewardsGUI(Player player) {
        if (externalQuestManager == null) {
            player.sendMessage(Component.text("מערכת הפרסים לא זמינה כרגע.")
                    .color(NamedTextColor.RED));
            return;
        }
        
        List<ExternalQuestManager.PendingReward> rewards = externalQuestManager.getPendingRewards(player.getUniqueId());
        
        if (rewards.isEmpty()) {
            player.sendMessage(Component.text("אין לך פרסים ממתינים!")
                    .color(NamedTextColor.YELLOW));
            return;
        }
        
        Inventory gui = Bukkit.createInventory(null, 54, Component.text(REWARDS_GUI_TITLE)
                .color(NamedTextColor.GREEN)
                .decoration(TextDecoration.BOLD, true));
        
        // Fill with glass panes
        ItemStack filler = createFillerPane();
        for (int i = 0; i < gui.getSize(); i++) {
            gui.setItem(i, filler);
        }
        
        // Add reward items starting at slot 10 (avoiding edges)
        int slot = 10;
        for (ExternalQuestManager.PendingReward reward : rewards) {
            if (slot >= 44) break;
            
            // Skip edge slots
            while (slot % 9 == 0 || slot % 9 == 8) {
                slot++;
                if (slot >= 44) break;
            }
            
            ItemStack rewardItem = createPendingRewardItem(reward);
            gui.setItem(slot, rewardItem);
            slot++;
        }
        
        // Back button (slot 49 - bottom center)
        gui.setItem(49, createBackButton());
        
        player.openInventory(gui);
        player.playSound(player.getLocation(), Sound.BLOCK_CHEST_OPEN, 0.5f, 1.0f);
    }
    
    /**
     * Open the Cosmetics Toggle GUI - shows all owned cosmetics and pets with toggle state.
     * Effects are displayed on the LEFT side, Pets on the RIGHT side.
     */
    public void openCosmeticsToggleGUI(Player player) {
        if (shopManager == null) {
            player.sendMessage(Component.text("מערכת החנות לא זמינה כרגע.")
                    .color(NamedTextColor.RED));
            return;
        }
        
        PurchaseRepository purchaseRepo = shopManager.getPurchaseRepository();
        ShopItemRepository itemRepo = shopManager.getItemRepository();
        
        if (purchaseRepo == null || itemRepo == null) {
            player.sendMessage(Component.text("מערכת החנות לא זמינה כרגע.")
                    .color(NamedTextColor.RED));
            return;
        }
        
        // Get all active cosmetics and pets purchases, separated by category
        List<PlayerPurchase> activePurchases = purchaseRepo.getActivePurchases(player.getUniqueId());
        List<PlayerPurchase> cosmetics = new ArrayList<>();
        List<PlayerPurchase> pets = new ArrayList<>();
        
        for (PlayerPurchase p : activePurchases) {
            ShopItem item = itemRepo.getItem(p.getItemId());
            if (item == null) continue;
            if (item.getCategory() == ShopCategory.COSMETICS) {
                cosmetics.add(p);
            } else if (item.getCategory() == ShopCategory.PETS) {
                pets.add(p);
            }
        }
        
        if (cosmetics.isEmpty() && pets.isEmpty()) {
            player.sendMessage(Component.text("אין לך קוסמטיקה או חיות מחמד פעילות!")
                    .color(NamedTextColor.YELLOW));
            player.sendMessage(Component.text("בקר בחנות כדי לרכוש!")
                    .color(NamedTextColor.GRAY));
            return;
        }
        
        Inventory gui = Bukkit.createInventory(null, 54, Component.text(COSMETICS_TOGGLE_GUI_TITLE)
                .color(NamedTextColor.LIGHT_PURPLE)
                .decoration(TextDecoration.BOLD, true));
        
        // Fill with glass panes
        ItemStack filler = createFillerPane();
        for (int i = 0; i < gui.getSize(); i++) {
            gui.setItem(i, filler);
        }
        
        // Add section headers
        // Effects header (slot 1)
        ItemStack effectsHeader = new ItemStack(Material.NETHER_STAR);
        ItemMeta effectsMeta = effectsHeader.getItemMeta();
        if (effectsMeta != null) {
            effectsMeta.displayName(Component.text("✨ אפקטים")
                    .color(NamedTextColor.LIGHT_PURPLE)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            effectsHeader.setItemMeta(effectsMeta);
        }
        gui.setItem(1, effectsHeader);
        
        // Pets header (slot 7)
        ItemStack petsHeader = new ItemStack(Material.LEAD);
        ItemMeta petsMeta = petsHeader.getItemMeta();
        if (petsMeta != null) {
            petsMeta.displayName(Component.text("🐾 חיות מחמד")
                    .color(NamedTextColor.GOLD)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            petsHeader.setItemMeta(petsMeta);
        }
        gui.setItem(7, petsHeader);
        
        // Effects on LEFT side (slots 10, 11, 12 | 19, 20, 21 | 28, 29, 30 | 37, 38, 39)
        int[] effectSlots = {10, 11, 12, 19, 20, 21, 28, 29, 30, 37, 38, 39};
        int effectIndex = 0;
        for (PlayerPurchase purchase : cosmetics) {
            if (effectIndex >= effectSlots.length) break;
            
            ShopItem item = itemRepo.getItem(purchase.getItemId());
            if (item == null) continue;
            
            boolean enabled = purchaseRepo.isCosmeticEnabled(player.getUniqueId(), purchase.getItemId());
            ItemStack toggleItem = createCosmeticToggleItem(item, enabled, purchase);
            gui.setItem(effectSlots[effectIndex], toggleItem);
            effectIndex++;
        }
        
        // Pets on RIGHT side (slots 14, 15, 16 | 23, 24, 25 | 32, 33, 34 | 41, 42, 43)
        int[] petSlots = {14, 15, 16, 23, 24, 25, 32, 33, 34, 41, 42, 43};
        int petIndex = 0;
        for (PlayerPurchase purchase : pets) {
            if (petIndex >= petSlots.length) break;
            
            ShopItem item = itemRepo.getItem(purchase.getItemId());
            if (item == null) continue;
            
            boolean enabled = purchaseRepo.isCosmeticEnabled(player.getUniqueId(), purchase.getItemId());
            ItemStack toggleItem = createCosmeticToggleItem(item, enabled, purchase);
            gui.setItem(petSlots[petIndex], toggleItem);
            petIndex++;
        }
        
        // Back button (slot 49 - bottom center)
        gui.setItem(49, createBackButton());
        
        player.openInventory(gui);
        player.playSound(player.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 0.5f, 1.0f);
    }
    
    /**
     * Create an item for toggling a cosmetic/pet in the GUI.
     */
    private ItemStack createCosmeticToggleItem(ShopItem item, boolean enabled, PlayerPurchase purchase) {
        ItemStack guiItem = new ItemStack(item.getMaterial());
        ItemMeta meta = guiItem.getItemMeta();
        
        if (meta != null) {
            // Name with toggle state indicator
            NamedTextColor nameColor = enabled ? NamedTextColor.GREEN : NamedTextColor.RED;
            String statusPrefix = enabled ? "✓ " : "✗ ";
            
            meta.displayName(Component.text(statusPrefix + item.getDisplayName())
                    .color(nameColor)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            
            // Build lore
            List<Component> lore = new ArrayList<>();
            
            // Category indicator
            String categoryName = item.getCategory() == ShopCategory.PETS ? "חיית מחמד" : "אפקט קוסמטי";
            lore.add(Component.text("סוג: " + categoryName)
                    .color(NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false));
            
            // Time remaining
            if (purchase.getExpiresAt() > 0) {
                long remainingMs = purchase.getExpiresAt() - System.currentTimeMillis();
                if (remainingMs > 0) {
                    long hours = remainingMs / (1000 * 60 * 60);
                    long days = hours / 24;
                    hours = hours % 24;
                    
                    String timeStr;
                    if (days > 0) {
                        timeStr = days + " ימים ו-" + hours + " שעות";
                    } else {
                        timeStr = hours + " שעות";
                    }
                    lore.add(Component.text("⏱ נותר: " + timeStr)
                            .color(NamedTextColor.YELLOW)
                            .decoration(TextDecoration.ITALIC, false));
                }
            }
            
            lore.add(Component.empty());
            
            // Toggle status
            if (enabled) {
                lore.add(Component.text("מצב: מופעל ✓")
                        .color(NamedTextColor.GREEN)
                        .decoration(TextDecoration.ITALIC, false));
            } else {
                lore.add(Component.text("מצב: כבוי ✗")
                        .color(NamedTextColor.RED)
                        .decoration(TextDecoration.ITALIC, false));
            }
            
            lore.add(Component.empty());
            lore.add(Component.text("► לחץ להחלפת מצב")
                    .color(NamedTextColor.AQUA)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            
            meta.lore(lore);
            
            // Store item ID in PDC for identification when clicking
            meta.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, "cosmetic_item_id"), 
                    PersistentDataType.STRING, 
                    item.getId()
            );
            
            guiItem.setItemMeta(meta);
        }
        
        return guiItem;
    }

    /**
     * Create an item for a pending reward in the GUI.
     */
    private ItemStack createPendingRewardItem(ExternalQuestManager.PendingReward reward) {
        // Use custom item or default to chest
        Material material = Material.CHEST;
        if (reward.getQuestItem() != null && !reward.getQuestItem().isEmpty()) {
            try {
                // Convert underscore format to enum (e.g., "Oxidized_Copper" -> "OXIDIZED_COPPER")
                String materialName = reward.getQuestItem().toUpperCase().replace(" ", "_");
                material = Material.valueOf(materialName);
            } catch (IllegalArgumentException e) {
                // Invalid material, keep default chest
                plugin.getLogger().warning("[BookGUI] Invalid quest_item material: " + reward.getQuestItem());
            }
        }
        
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        
        if (meta != null) {
            // Name showing the quest label (or quest_id as fallback)
            String displayName = reward.getDisplayLabel();
            
            meta.displayName(Component.text("🎁 " + displayName)
                    .color(NamedTextColor.GOLD)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            
            // Build lore showing reward contents
            List<Component> lore = new ArrayList<>();
            
            // Show quest description if available, otherwise message
            String description = reward.getQuestDescription();
            if (description != null && !description.isEmpty()) {
                // Truncate description if too long
                if (description.length() > 40) {
                    description = description.substring(0, 37) + "...";
                }
                lore.add(Component.text(description)
                        .color(NamedTextColor.WHITE)
                        .decoration(TextDecoration.ITALIC, true));
                lore.add(Component.empty());
            } else if (reward.getMessage() != null && !reward.getMessage().isEmpty()) {
                // Fallback to message
                String msg = reward.getMessage();
                if (msg.length() > 40) {
                    msg = msg.substring(0, 37) + "...";
                }
                lore.add(Component.text(msg)
                        .color(NamedTextColor.WHITE)
                        .decoration(TextDecoration.ITALIC, true));
                lore.add(Component.empty());
            }
            
            lore.add(Component.text("תכולה:")
                    .color(NamedTextColor.YELLOW)
                    .decoration(TextDecoration.ITALIC, false));
            
            // List items with their display labels
            for (WebhookPayload.RewardItem rewardItem : reward.getItems()) {
                String itemDisplayName = rewardItem.getDisplayName();
                int amount = rewardItem.getAmount();
                
                NamedTextColor itemColor = rewardItem.isCC() ? NamedTextColor.GOLD : 
                        rewardItem.isCustom() ? NamedTextColor.LIGHT_PURPLE : NamedTextColor.GRAY;
                
                lore.add(Component.text("  • " + itemDisplayName + " x" + amount)
                        .color(itemColor)
                        .decoration(TextDecoration.ITALIC, false));
            }
            
            // Show world restrictions if any
            if (reward.getRewardLocations() != null && !reward.getRewardLocations().isEmpty()) {
                lore.add(Component.empty());
                lore.add(Component.text("🌍 ניתן לאסוף ב: " + reward.getAllowedWorldsDisplay())
                        .color(NamedTextColor.YELLOW)
                        .decoration(TextDecoration.ITALIC, false));
            }
            
            lore.add(Component.empty());
            lore.add(Component.text("► לחץ לקבלת הפרס!")
                    .color(NamedTextColor.GREEN)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            
            meta.lore(lore);
            
            // Store reward ID in PDC for identification when clicking
            meta.getPersistentDataContainer().set(rewardIdKey, PersistentDataType.STRING, reward.getRewardId());
            
            item.setItemMeta(meta);
        }
        
        return item;
    }
    
    /**
     * Create a filler glass pane.
     */
    private ItemStack createFillerPane() {
        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = pane.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.empty());
            pane.setItemMeta(meta);
        }
        return pane;
    }
    
    /**
     * Create a back button.
     */
    private ItemStack createBackButton() {
        ItemStack back = new ItemStack(Material.ARROW);
        ItemMeta meta = back.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("חזרה")
                    .color(NamedTextColor.RED)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            back.setItemMeta(meta);
        }
        return back;
    }
    
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        
        String title = getPlainTitle(event);
        
        // Handle Main GUI
        if (title.contains(MAIN_GUI_TITLE)) {
            event.setCancelled(true);
            handleMainGUIClick(player, event);
            return;
        }
        
        // Handle Quests GUI
        if (title.contains(QUESTS_GUI_TITLE)) {
            event.setCancelled(true);
            handleQuestsGUIClick(player, event);
            return;
        }
        
        // Handle Teleport GUI
        if (title.contains(TELEPORT_GUI_TITLE)) {
            event.setCancelled(true);
            handleTeleportGUIClick(player, event);
            return;
        }
        
        // Handle Pending Rewards GUI
        if (title.contains(REWARDS_GUI_TITLE)) {
            event.setCancelled(true);
            handleRewardsGUIClick(player, event);
            return;
        }
        
        // Handle Cosmetics Toggle GUI
        if (title.contains(COSMETICS_TOGGLE_GUI_TITLE)) {
            event.setCancelled(true);
            handleCosmeticsToggleClick(player, event);
        }
    }
    
    private void handleMainGUIClick(Player player, InventoryClickEvent event) {
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.GRAY_STAINED_GLASS_PANE) {
            return;
        }
        
        // Pending Rewards button (chest)
        if (clicked.getType() == Material.CHEST) {
            player.closeInventory();
            Bukkit.getScheduler().runTaskLater(plugin, () -> openPendingRewardsGUI(player), 1L);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.0f);
            return;
        }
        
        // Quests button (enchanted book)
        if (clicked.getType() == Material.ENCHANTED_BOOK) {
            player.closeInventory();
            Bukkit.getScheduler().runTaskLater(plugin, () -> openQuestsGUI(player), 1L);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.0f);
            return;
        }
        
        // Shop button (emerald) - open shop
        if (clicked.getType() == Material.EMERALD) {
            player.closeInventory();
            if (shopManager != null) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> 
                    shopManager.getGuiManager().openMainShop(player), 1L);
            }
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.0f);
            return;
        }
        
        // Teleport button (ender pearl)
        if (clicked.getType() == Material.ENDER_PEARL) {
            player.closeInventory();
            Bukkit.getScheduler().runTaskLater(plugin, () -> openTeleportGUI(player), 1L);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.0f);
            return;
        }
        
        // Cosmetics toggle button (armor stand)
        if (clicked.getType() == Material.ARMOR_STAND) {
            player.closeInventory();
            Bukkit.getScheduler().runTaskLater(plugin, () -> openCosmeticsToggleGUI(player), 1L);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.0f);
            return;
        }
        
        // Build World button (bricks)
        if (clicked.getType() == Material.BRICKS) {
            player.closeInventory();
            if (buildWorldManager != null && buildWorldManager.isEnabled()) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> 
                    buildWorldManager.getGuiManager().openMainBuildMenu(player), 1L);
            }
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.0f);
        }
    }
    
    private void handleQuestsGUIClick(Player player, InventoryClickEvent event) {
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.GRAY_STAINED_GLASS_PANE) {
            return;
        }
        
        // Back button
        if (clicked.getType() == Material.ARROW) {
            player.closeInventory();
            Bukkit.getScheduler().runTaskLater(plugin, () -> openMainGUI(player), 1L);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.0f);
            return;
        }
        
        // Quest item clicked - play a subtle sound but do nothing else
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.3f, 1.2f);
    }
    
    private void handleTeleportGUIClick(Player player, InventoryClickEvent event) {
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.GRAY_STAINED_GLASS_PANE) {
            return;
        }
        
        // Check if teleport should be blocked during a lesson
        if (isTeleportBlockedDuringLesson(player)) {
            // Back button is still allowed
            if (clicked.getType() == Material.ARROW) {
                player.closeInventory();
                Bukkit.getScheduler().runTaskLater(plugin, () -> openMainGUI(player), 1L);
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.0f);
                return;
            }
            // Block any teleport action and close the GUI
            player.closeInventory();
            player.sendMessage(ChatColor.RED + "לא ניתן להשתמש בטלפורט בזמן שיעור. החלון נסגר.");
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.5f, 0.5f);
            return;
        }
        
        // SMP Map button
        if (clicked.getType() == Material.GRASS_BLOCK) {
            player.closeInventory();
            executeTeleportCommand(player, smpCommand);
            player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
            return;
        }
        
        // Solo Build button
        if (clicked.getType() == Material.BRICKS) {
            player.closeInventory();
            executeTeleportCommand(player, soloBuildCommand);
            player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
            return;
        }
        
        // Spawn button
        if (clicked.getType() == Material.NETHER_STAR) {
            player.closeInventory();
            executeTeleportCommand(player, spawnCommand);
            player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
            return;
        }
        
        // Back button
        if (clicked.getType() == Material.ARROW) {
            player.closeInventory();
            Bukkit.getScheduler().runTaskLater(plugin, () -> openMainGUI(player), 1L);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.0f);
        }
    }
    
    /**
     * Execute a teleport command for a player, running as console to bypass permissions.
     * Supports multiple command formats:
     * - "mvtp <world>" -> "mvtp <player> <world>"
     * - "mv tp <world>" -> "mv tp <player> <world>"
     * - Any command with {player} placeholder will have it replaced
     */
    private void executeTeleportCommand(Player player, String command) {
        String finalCommand;
        
        // Check if command has a {player} placeholder
        if (command.contains("{player}")) {
            finalCommand = command.replace("{player}", player.getName());
        }
        // Handle "mvtp <world>" format - insert player name after mvtp
        else if (command.toLowerCase().startsWith("mvtp ")) {
            String destination = command.substring(5).trim(); // Get everything after "mvtp "
            finalCommand = "mvtp " + player.getName() + " " + destination;
        }
        // Handle "mv tp <world>" format - insert player name after "mv tp"
        else if (command.toLowerCase().startsWith("mv tp ")) {
            String destination = command.substring(6).trim(); // Get everything after "mv tp "
            finalCommand = "mv tp " + player.getName() + " " + destination;
        }
        // Default: just append player name at the end
        else {
            finalCommand = command + " " + player.getName();
        }
        
        // Execute as console to bypass player permission checks
        try {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), finalCommand);
            plugin.getLogger().info("Teleport command executed for " + player.getName() + ": " + finalCommand);
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to execute teleport command: " + finalCommand + " - " + e.getMessage());
            player.sendMessage(ChatColor.RED + "שגיאה בטלפורט. נסה שוב או פנה למנהל.");
        }
    }
    
    private void handleRewardsGUIClick(Player player, InventoryClickEvent event) {
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.GRAY_STAINED_GLASS_PANE) {
            return;
        }
        
        // Back button
        if (clicked.getType() == Material.ARROW) {
            player.closeInventory();
            Bukkit.getScheduler().runTaskLater(plugin, () -> openMainGUI(player), 1L);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.0f);
            return;
        }
        
        // Reward item clicked (chest)
        if (clicked.getType() == Material.CHEST) {
            ItemMeta meta = clicked.getItemMeta();
            if (meta == null) return;
            
            // Get reward ID from PDC
            String rewardId = meta.getPersistentDataContainer().get(rewardIdKey, PersistentDataType.STRING);
            if (rewardId == null) return;
            
            // Find and claim the reward
            if (externalQuestManager != null && rewardDeliveryService != null) {
                List<ExternalQuestManager.PendingReward> rewards = externalQuestManager.getPendingRewards(player.getUniqueId());
                
                for (ExternalQuestManager.PendingReward reward : rewards) {
                    if (reward.getRewardId().equals(rewardId)) {
                        // Check world restriction
                        String currentWorld = player.getWorld().getName();
                        if (!reward.canClaimInWorld(currentWorld)) {
                            // Player is in the wrong world
                            player.sendMessage(Component.text("⚠ אתה לא יכול לאסוף את הפרס הזה כאן!")
                                    .color(NamedTextColor.RED));
                            player.sendMessage(Component.text("עליך להיות באחד מהעולמות: " + reward.getAllowedWorldsDisplay())
                                    .color(NamedTextColor.YELLOW));
                            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                            return;
                        }
                        
                        // Close inventory first
                        player.closeInventory();
                        
                        // Remove from pending
                        externalQuestManager.removePendingReward(player.getUniqueId(), rewardId);
                        
                        // Deliver the reward
                        rewardDeliveryService.deliverReward(player, reward);
                        
                        // Play success sound
                        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);
                        
                        plugin.getLogger().info("[BookGUI] " + player.getName() + " claimed reward: " + rewardId);
                        return;
                    }
                }
            }
            
            // Reward not found
            player.sendMessage(Component.text("לא ניתן למצוא את הפרס הזה.")
                    .color(NamedTextColor.RED));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.5f, 1.0f);
        }
    }
    
    private void handleCosmeticsToggleClick(Player player, InventoryClickEvent event) {
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.GRAY_STAINED_GLASS_PANE) {
            return;
        }
        
        // Back button
        if (clicked.getType() == Material.ARROW) {
            player.closeInventory();
            Bukkit.getScheduler().runTaskLater(plugin, () -> openMainGUI(player), 1L);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.0f);
            return;
        }
        
        // Cosmetic toggle item clicked
        ItemMeta meta = clicked.getItemMeta();
        if (meta == null) return;
        
        // Get cosmetic item ID from PDC
        String itemId = meta.getPersistentDataContainer().get(
                new NamespacedKey(plugin, "cosmetic_item_id"), 
                PersistentDataType.STRING
        );
        if (itemId == null) return;
        
        if (shopManager == null) return;
        
        PurchaseRepository purchaseRepo = shopManager.getPurchaseRepository();
        if (purchaseRepo == null) return;
        
        // Toggle the cosmetic
        boolean nowEnabled = purchaseRepo.toggleCosmetic(player.getUniqueId(), itemId);
        
        // Notify PetService if this is a pet toggle (for UltraCosmetics integration)
        if (itemId.startsWith("pet_") && shopManager.getPetService() != null) {
            shopManager.getPetService().onPetToggled(player, itemId, nowEnabled);
        }
        
        // Play sound based on new state
        if (nowEnabled) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.7f, 1.2f);
            player.sendMessage(Component.text("✓ הופעל!")
                    .color(NamedTextColor.GREEN));
        } else {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.8f);
            player.sendMessage(Component.text("✗ כבוי")
                    .color(NamedTextColor.RED));
        }
        
        // Refresh the GUI to show new state
        player.closeInventory();
        Bukkit.getScheduler().runTaskLater(plugin, () -> openCosmeticsToggleGUI(player), 1L);
    }
    
    /**
     * Check if teleport should be blocked because the player is in a lesson.
     */
    private boolean isTeleportBlockedDuringLesson(Player player) {
        if (this.lessonService == null) {
            return false;
        }
        
        UUID playerId = player.getUniqueId();
        
        // Check if player is a student in a lesson
        if (this.lessonService.findTeacherForStudent(playerId).isPresent()) {
            return true;
        }
        
        // Check if player is a teacher with an active lesson
        if (this.lessonService.getSession(playerId).isPresent()) {
            return true;
        }
        
        return false;
    }
    
    /**
     * Get plain text title from inventory.
     */
    private String getPlainTitle(InventoryClickEvent event) {
        try {
            return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                    .plainText().serialize(event.getView().title());
        } catch (Exception e) {
            return "";
        }
    }
}

