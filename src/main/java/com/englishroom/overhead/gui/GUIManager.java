package com.englishroom.overhead.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.OverheadCursorPlugin.RankDefinition;
import com.englishroom.overhead.bookinput.BookInputManager;
import com.englishroom.overhead.group.GroupManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Manages all GUI interactions for the overhead plugin.
 * Supports book input (preferred) and chat input (fallback) for name/phone changes.
 */
public class GUIManager implements Listener {
    
    private final OverheadCursorPlugin plugin;
    
    // Book input manager for writable book GUI text input
    private BookInputManager bookInputManager;
    
    // Title constants
    private static final String PLAYER_DETAILS_TITLE = "פרטי התלמיד";
    private static final String CC_MODIFY_TITLE = "הוסף ¢¢";
    private static final String VERIFY_SUBMENU_TITLE = "אימות שחקן";
    private static final String DATA_MANAGEMENT_TITLE = "נתוני שחקן";
    private static final String TEXT_DETAIL_TITLE = "פרטי שדה";
    
    // Track which GUI each player has open and their target
    private final Map<UUID, UUID> playerDetailsTargets = new HashMap<>(); // OP UUID -> Target UUID
    private final Map<UUID, UUID> ccModifyTargets = new HashMap<>(); // OP UUID -> Target UUID
    private final Map<UUID, UUID> groupManagementTargets = new HashMap<>(); // OP UUID -> Target UUID
    private final Map<UUID, Integer> groupManagementPage = new HashMap<>(); // OP UUID -> Page number
    private final Map<UUID, UUID> verifySubMenuTargets = new HashMap<>(); // OP UUID -> Target UUID
    private final Map<UUID, UUID> dataManagementTargets = new HashMap<>(); // OP UUID -> Target UUID
    private final Map<UUID, UUID> textDetailTargets = new HashMap<>(); // OP UUID -> Target UUID
    private final Map<UUID, String> textDetailField = new HashMap<>(); // OP UUID -> Field name being viewed
    
    // Track players waiting for chat input for name change (fallback)
    private final Map<UUID, UUID> awaitingNameChange = new HashMap<>(); // OP UUID -> Target UUID
    private final Map<UUID, UUID> awaitingPhoneChange = new HashMap<>(); // OP UUID -> Target UUID
    
    public GUIManager(OverheadCursorPlugin plugin) {
        this.plugin = plugin;
    }
    
    /**
     * Set the BookInputManager for writable book GUI text input.
     * When set, name/phone changes will use book input instead of chat.
     */
    public void setBookInputManager(BookInputManager bookInputManager) {
        this.bookInputManager = bookInputManager;
    }
    
    /**
     * Open the player details GUI for an OP viewing a target player.
     * Also works with offline players via UUID.
     */
    public void openPlayerDetailsGUI(Player op, Player target) {
        openPlayerDetailsGUI(op, target.getUniqueId());
    }
    
    /**
     * Open the player details GUI for an OP viewing a target player by UUID.
     * Works with both online and offline players.
     */
    public void openPlayerDetailsGUI(Player op, UUID targetUUID) {
        // Create 45-slot inventory (5 rows)
        Inventory gui = Bukkit.createInventory(null, 45, Component.text(PLAYER_DETAILS_TITLE)
                .color(NamedTextColor.DARK_PURPLE)
                .decoration(TextDecoration.BOLD, true));
        
        // Fill with gray glass panes as background
        ItemStack filler = createFillerPane();
        for (int i = 0; i < gui.getSize(); i++) {
            gui.setItem(i, filler);
        }
        
        // Get current overhead name, CC, and rank
        String currentName = plugin.getStoredText(targetUUID);
        if (currentName == null) {
            currentName = "NEW";
        }
        long currentCC = plugin.getStoredCC(targetUUID);
        int currentRank = plugin.getStoredRank(targetUUID);
        RankDefinition rankDef = plugin.getRankDefinition(currentRank);
        String currentPhone = plugin.getStoredPhone(targetUUID);
        boolean isVerified = plugin.isVerified(targetUUID);
        
        // Row 1: Basic info items
        // Place sign item at slot 10 - "שנה שם"
        ItemStack signItem = createSignItem(currentName);
        gui.setItem(10, signItem);
        
        // Place CC bottle at slot 12 - "הוסף CC"
        ItemStack ccItem = createCCBottleItem(currentCC, currentRank, rankDef);
        gui.setItem(12, ccItem);
        
        // Place phone item at slot 14 - "הוסף טלפון"
        ItemStack phoneItem = createPhoneItem(currentPhone);
        gui.setItem(14, phoneItem);
        
        // Place group management item at slot 16 - "ניהול קבוצות"
        ItemStack groupItem = createGroupManagementItem(targetUUID);
        gui.setItem(16, groupItem);
        
        // Row 3: New management items
        // Place verify item at slot 28 - "אימות"
        ItemStack verifyItem = createVerifyItem(isVerified);
        gui.setItem(28, verifyItem);
        
        // Place data management item at slot 30 - "נתוני שחקן"
        ItemStack dataItem = createDataManagementItem(targetUUID);
        gui.setItem(30, dataItem);
        
        // Place ban item at slot 34 - "באן"
        ItemStack banItem = createBanItem();
        gui.setItem(34, banItem);
        
        // Track the target
        playerDetailsTargets.put(op.getUniqueId(), targetUUID);
        
        // Open the GUI
        op.openInventory(gui);
    }
    
    /**
     * Create the phone item.
     */
    private ItemStack createPhoneItem(String currentPhone) {
        ItemStack phone = new ItemStack(Material.BELL);
        ItemMeta meta = phone.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("הוסף טלפון")
                    .color(NamedTextColor.AQUA)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            
            List<Component> lore = new ArrayList<>();
            lore.add(Component.text("לחץ ימני לעדכון טלפון")
                    .color(NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false));
            lore.add(Component.empty());
            
            if (currentPhone != null && !currentPhone.isEmpty()) {
                lore.add(Component.text("טלפון: " + currentPhone)
                        .color(NamedTextColor.GREEN)
                        .decoration(TextDecoration.ITALIC, false));
            } else {
                lore.add(Component.text("לא קיים טלפון")
                        .color(NamedTextColor.RED)
                        .decoration(TextDecoration.ITALIC, false));
            }
            
            meta.lore(lore);
            phone.setItemMeta(meta);
        }
        return phone;
    }
    
    /**
     * Create the group management item.
     */
    private ItemStack createGroupManagementItem(UUID targetUUID) {
        ItemStack item = new ItemStack(Material.DIAMOND);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("ניהול תלמיד בקבוצה")
                    .color(NamedTextColor.LIGHT_PURPLE)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            
            List<Component> lore = new ArrayList<>();
            lore.add(Component.text("לחץ לניהול קבוצות")
                    .color(NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false));
            lore.add(Component.empty());
            
            // Show how many groups the player is in
            GroupManager groupManager = plugin.getGroupManager();
            if (groupManager != null) {
                List<GroupManager.GroupData> playerGroups = groupManager.getPlayerGroups(targetUUID);
                lore.add(Component.text("קבוצות: " + playerGroups.size())
                        .color(NamedTextColor.YELLOW)
                        .decoration(TextDecoration.ITALIC, false));
            }
            
            meta.lore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }
    
    /**
     * Create the verify item.
     */
    private ItemStack createVerifyItem(boolean isVerified) {
        ItemStack item = new ItemStack(isVerified ? Material.LIME_WOOL : Material.YELLOW_WOOL);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("אימות")
                    .color(isVerified ? NamedTextColor.GREEN : NamedTextColor.YELLOW)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            
            List<Component> lore = new ArrayList<>();
            lore.add(Component.text("לחץ לניהול אימות")
                    .color(NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false));
            lore.add(Component.empty());
            
            if (isVerified) {
                lore.add(Component.text("סטטוס: מאומת ✓")
                        .color(NamedTextColor.GREEN)
                        .decoration(TextDecoration.ITALIC, false));
            } else {
                lore.add(Component.text("סטטוס: לא מאומת ✗")
                        .color(NamedTextColor.RED)
                        .decoration(TextDecoration.ITALIC, false));
            }
            
            meta.lore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }
    
    /**
     * Create the data management item.
     */
    private ItemStack createDataManagementItem(UUID targetUUID) {
        ItemStack item = new ItemStack(Material.BOOK);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("נתוני שחקן")
                    .color(NamedTextColor.AQUA)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            
            List<Component> lore = new ArrayList<>();
            lore.add(Component.text("לחץ לצפייה ועריכת נתונים")
                    .color(NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false));
            
            meta.lore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }
    
    /**
     * Create the ban item.
     */
    private ItemStack createBanItem() {
        ItemStack item = new ItemStack(Material.TNT);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("באן")
                    .color(NamedTextColor.RED)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            
            List<Component> lore = new ArrayList<>();
            lore.add(Component.text("לחץ לחסום את השחקן")
                    .color(NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false));
            lore.add(Component.empty());
            lore.add(Component.text("⚠ פעולה זו אינה הפיכה!")
                    .color(NamedTextColor.RED)
                    .decoration(TextDecoration.ITALIC, false));
            
            meta.lore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }
    
    /**
     * Open the verify sub-menu.
     */
    public void openVerifySubMenu(Player op, UUID targetUUID) {
        // Create 27-slot inventory (3 rows)
        Inventory gui = Bukkit.createInventory(null, 27, Component.text(VERIFY_SUBMENU_TITLE)
                .color(NamedTextColor.GREEN)
                .decoration(TextDecoration.BOLD, true));
        
        // Fill with gray glass panes as background
        ItemStack filler = createFillerPane();
        for (int i = 0; i < gui.getSize(); i++) {
            gui.setItem(i, filler);
        }
        
        boolean isVerified = plugin.isVerified(targetUUID);
        
        // Get player name
        Player targetPlayer = Bukkit.getPlayer(targetUUID);
        String targetName = targetPlayer != null ? targetPlayer.getName() : Bukkit.getOfflinePlayer(targetUUID).getName();
        if (targetName == null) targetName = "Unknown";
        
        // Green wool - verify player (slot 11)
        if (!isVerified) {
            ItemStack verifyItem = new ItemStack(Material.GREEN_WOOL);
            ItemMeta meta = verifyItem.getItemMeta();
            if (meta != null) {
                meta.displayName(Component.text("אמת שחקן")
                        .color(NamedTextColor.GREEN)
                        .decoration(TextDecoration.ITALIC, false)
                        .decoration(TextDecoration.BOLD, true));
                meta.lore(List.of(
                        Component.text("לחץ לאימות " + targetName)
                                .color(NamedTextColor.GRAY)
                                .decoration(TextDecoration.ITALIC, false),
                        Component.empty(),
                        Component.text("השחקן יועבר לעולם הראשי")
                                .color(NamedTextColor.YELLOW)
                                .decoration(TextDecoration.ITALIC, false)
                ));
                verifyItem.setItemMeta(meta);
            }
            gui.setItem(11, verifyItem);
        } else {
            // Already verified
            ItemStack alreadyVerified = new ItemStack(Material.LIME_WOOL);
            ItemMeta meta = alreadyVerified.getItemMeta();
            if (meta != null) {
                meta.displayName(Component.text("השחקן כבר מאומת")
                        .color(NamedTextColor.GREEN)
                        .decoration(TextDecoration.ITALIC, false)
                        .decoration(TextDecoration.BOLD, true));
                meta.lore(List.of(
                        Component.text("✓ " + targetName + " מאומת")
                                .color(NamedTextColor.GREEN)
                                .decoration(TextDecoration.ITALIC, false)
                ));
                alreadyVerified.setItemMeta(meta);
            }
            gui.setItem(11, alreadyVerified);
        }
        
        // Barrier - back (slot 15)
        ItemStack backItem = new ItemStack(Material.BARRIER);
        ItemMeta backMeta = backItem.getItemMeta();
        if (backMeta != null) {
            backMeta.displayName(Component.text("חזרה")
                    .color(NamedTextColor.RED)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            backItem.setItemMeta(backMeta);
        }
        gui.setItem(15, backItem);
        
        // Track target
        verifySubMenuTargets.put(op.getUniqueId(), targetUUID);
        
        op.openInventory(gui);
    }
    
    /**
     * Open the data management sub-menu.
     */
    public void openDataManagementSubMenu(Player op, UUID targetUUID) {
        // Create 54-slot inventory (6 rows) for expanded data view
        Inventory gui = Bukkit.createInventory(null, 54, Component.text(DATA_MANAGEMENT_TITLE)
                .color(NamedTextColor.AQUA)
                .decoration(TextDecoration.BOLD, true));
        
        // Fill with gray glass panes as background
        ItemStack filler = createFillerPane();
        for (int i = 0; i < gui.getSize(); i++) {
            gui.setItem(i, filler);
        }
        
        // Get basic player data
        String phone = plugin.getStoredPhone(targetUUID);
        String email = plugin.getStoredEmail(targetUUID);
        String notes = plugin.getStoredNotes(targetUUID);
        String overheadName = plugin.getStoredText(targetUUID);
        String birthdate = plugin.getStoredBirthdate(targetUUID);
        String clientStatus = plugin.getClientStatus(targetUUID);
        boolean verified = plugin.isVerified(targetUUID);
        
        // Get parent-configurable fields
        List<String> crucialCategories = plugin.getCrucialCategories(targetUUID);
        List<String> criticalAnxieties = plugin.getCriticalAnxieties(targetUUID);
        List<String> favoriteStuff = plugin.getFavoriteStuff(targetUUID);
        String mainDifficulties = plugin.getMainDifficulties(targetUUID);
        List<String> mainValues = plugin.getMainValues(targetUUID);
        String selfTalkSentence = plugin.getSelfTalkSentence(targetUUID);
        
        // ==================== ROW 1: Basic Info (slots 10-16) ====================
        
        // Phone (slot 10)
        ItemStack phoneItem = new ItemStack(Material.BELL);
        ItemMeta phoneMeta = phoneItem.getItemMeta();
        if (phoneMeta != null) {
            phoneMeta.displayName(Component.text("טלפון")
                    .color(NamedTextColor.AQUA)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            phoneMeta.lore(List.of(
                    Component.text(phone != null && !phone.isEmpty() ? phone : "לא קיים")
                            .color(phone != null && !phone.isEmpty() ? NamedTextColor.WHITE : NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.empty(),
                    Component.text("לחץ לעריכה")
                            .color(NamedTextColor.YELLOW)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            phoneItem.setItemMeta(phoneMeta);
        }
        gui.setItem(10, phoneItem);
        
        // Email (slot 11)
        ItemStack emailItem = new ItemStack(Material.PAPER);
        ItemMeta emailMeta = emailItem.getItemMeta();
        if (emailMeta != null) {
            emailMeta.displayName(Component.text("אימייל")
                    .color(NamedTextColor.YELLOW)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            emailMeta.lore(List.of(
                    Component.text(email != null && !email.isEmpty() ? email : "לא קיים")
                            .color(email != null && !email.isEmpty() ? NamedTextColor.WHITE : NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.empty(),
                    Component.text("לחץ לעריכה")
                            .color(NamedTextColor.YELLOW)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            emailItem.setItemMeta(emailMeta);
        }
        gui.setItem(11, emailItem);
        
        // Overhead Name (slot 12)
        ItemStack nameItem = new ItemStack(Material.NAME_TAG);
        ItemMeta nameMeta = nameItem.getItemMeta();
        if (nameMeta != null) {
            nameMeta.displayName(Component.text("שם תצוגה")
                    .color(NamedTextColor.GOLD)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            nameMeta.lore(List.of(
                    Component.text(overheadName != null && !overheadName.isEmpty() ? overheadName : "לא קיים")
                            .color(overheadName != null && !overheadName.isEmpty() ? NamedTextColor.WHITE : NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.empty(),
                    Component.text("לחץ לעריכה")
                            .color(NamedTextColor.YELLOW)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            nameItem.setItemMeta(nameMeta);
        }
        gui.setItem(12, nameItem);
        
        // Birthdate (slot 13)
        ItemStack birthdateItem = new ItemStack(Material.CAKE);
        ItemMeta birthdateMeta = birthdateItem.getItemMeta();
        if (birthdateMeta != null) {
            birthdateMeta.displayName(Component.text("תאריך לידה")
                    .color(NamedTextColor.WHITE)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            birthdateMeta.lore(List.of(
                    Component.text(birthdate != null && !birthdate.isEmpty() ? birthdate : "לא קיים")
                            .color(birthdate != null && !birthdate.isEmpty() ? NamedTextColor.WHITE : NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.empty(),
                    Component.text("לחץ לעריכה")
                            .color(NamedTextColor.YELLOW)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            birthdateItem.setItemMeta(birthdateMeta);
        }
        gui.setItem(13, birthdateItem);
        
        // Client Status (slot 14)
        ItemStack statusItem = new ItemStack(Material.EMERALD);
        ItemMeta statusMeta = statusItem.getItemMeta();
        if (statusMeta != null) {
            statusMeta.displayName(Component.text("סטטוס לקוח")
                    .color(NamedTextColor.GREEN)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            statusMeta.lore(List.of(
                    Component.text(clientStatus != null ? clientStatus : "lead")
                            .color(NamedTextColor.WHITE)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.empty(),
                    Component.text("לחץ לשינוי")
                            .color(NamedTextColor.YELLOW)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.text("(lead / client / past-client)")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            statusItem.setItemMeta(statusMeta);
        }
        gui.setItem(14, statusItem);
        
        // Verified Status (slot 15) - display only, no edit
        ItemStack verifiedItem = new ItemStack(verified ? Material.LIME_WOOL : Material.RED_WOOL);
        ItemMeta verifiedMeta = verifiedItem.getItemMeta();
        if (verifiedMeta != null) {
            verifiedMeta.displayName(Component.text("סטטוס אימות")
                    .color(verified ? NamedTextColor.GREEN : NamedTextColor.RED)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            verifiedMeta.lore(List.of(
                    Component.text(verified ? "מאומת ✓" : "לא מאומת ✗")
                            .color(verified ? NamedTextColor.GREEN : NamedTextColor.RED)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.empty(),
                    Component.text("(לשינוי השתמש בתפריט אימות)")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            verifiedItem.setItemMeta(verifiedMeta);
        }
        gui.setItem(15, verifiedItem);
        
        // ==================== ROW 2: Text Fields with Detail View (slots 19-25) ====================
        
        // Notes (slot 19) - Click for details
        ItemStack notesItem = new ItemStack(Material.WRITABLE_BOOK);
        ItemMeta notesMeta = notesItem.getItemMeta();
        if (notesMeta != null) {
            notesMeta.displayName(Component.text("הערות")
                    .color(NamedTextColor.LIGHT_PURPLE)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            String notesDisplay = notes != null && !notes.isEmpty() ? 
                    (notes.length() > 30 ? notes.substring(0, 30) + "..." : notes) : "אין הערות";
            notesMeta.lore(List.of(
                    Component.text(notesDisplay)
                            .color(notes != null && !notes.isEmpty() ? NamedTextColor.WHITE : NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.empty(),
                    Component.text("לחץ לפרטים")
                            .color(NamedTextColor.GREEN)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            notesItem.setItemMeta(notesMeta);
        }
        gui.setItem(19, notesItem);
        
        // Main Difficulties (slot 21) - Click for details
        ItemStack difficultiesItem = new ItemStack(Material.COBWEB);
        ItemMeta difficultiesMeta = difficultiesItem.getItemMeta();
        if (difficultiesMeta != null) {
            difficultiesMeta.displayName(Component.text("קשיים עיקריים")
                    .color(NamedTextColor.RED)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            String difficultiesDisplay = mainDifficulties != null && !mainDifficulties.isEmpty() ?
                    (mainDifficulties.length() > 30 ? mainDifficulties.substring(0, 30) + "..." : mainDifficulties) : "לא מוגדר";
            difficultiesMeta.lore(List.of(
                    Component.text(difficultiesDisplay)
                            .color(mainDifficulties != null && !mainDifficulties.isEmpty() ? NamedTextColor.WHITE : NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.empty(),
                    Component.text("לחץ לפרטים")
                            .color(NamedTextColor.GREEN)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            difficultiesItem.setItemMeta(difficultiesMeta);
        }
        gui.setItem(21, difficultiesItem);
        
        // Self Talk Sentence (slot 23) - Click for details
        ItemStack selfTalkItem = new ItemStack(Material.ECHO_SHARD);
        ItemMeta selfTalkMeta = selfTalkItem.getItemMeta();
        if (selfTalkMeta != null) {
            selfTalkMeta.displayName(Component.text("משפט עידוד עצמי")
                    .color(NamedTextColor.AQUA)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            String selfTalkDisplay = selfTalkSentence != null && !selfTalkSentence.isEmpty() ?
                    (selfTalkSentence.length() > 30 ? selfTalkSentence.substring(0, 30) + "..." : selfTalkSentence) : "לא מוגדר";
            selfTalkMeta.lore(List.of(
                    Component.text(selfTalkDisplay)
                            .color(selfTalkSentence != null && !selfTalkSentence.isEmpty() ? NamedTextColor.WHITE : NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.empty(),
                    Component.text("לחץ לפרטים")
                            .color(NamedTextColor.GREEN)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            selfTalkItem.setItemMeta(selfTalkMeta);
        }
        gui.setItem(23, selfTalkItem);
        
        // ==================== ROW 3: List Fields - VIEW ONLY (slots 28-34) ====================
        
        // Crucial Categories (slot 28) - VIEW ONLY
        ItemStack categoriesItem = new ItemStack(Material.COMPASS);
        ItemMeta categoriesMeta = categoriesItem.getItemMeta();
        if (categoriesMeta != null) {
            categoriesMeta.displayName(Component.text("קטגוריות לשיפור")
                    .color(NamedTextColor.GOLD)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            List<Component> categoriesLore = new ArrayList<>();
            if (crucialCategories.isEmpty()) {
                categoriesLore.add(Component.text("לא מוגדר")
                        .color(NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false));
            } else {
                for (String cat : crucialCategories) {
                    categoriesLore.add(Component.text("• " + cat)
                            .color(NamedTextColor.WHITE)
                            .decoration(TextDecoration.ITALIC, false));
                }
            }
            categoriesLore.add(Component.empty());
            categoriesLore.add(Component.text("(צפייה בלבד - עדכון דרך CRM)")
                    .color(NamedTextColor.DARK_GRAY)
                    .decoration(TextDecoration.ITALIC, true));
            categoriesMeta.lore(categoriesLore);
            categoriesItem.setItemMeta(categoriesMeta);
        }
        gui.setItem(28, categoriesItem);
        
        // Critical Anxieties (slot 30) - VIEW ONLY
        ItemStack anxietiesItem = new ItemStack(Material.SPIDER_EYE);
        ItemMeta anxietiesMeta = anxietiesItem.getItemMeta();
        if (anxietiesMeta != null) {
            anxietiesMeta.displayName(Component.text("חרדות להימנע")
                    .color(NamedTextColor.DARK_RED)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            List<Component> anxietiesLore = new ArrayList<>();
            if (criticalAnxieties.isEmpty()) {
                anxietiesLore.add(Component.text("לא מוגדר")
                        .color(NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false));
            } else {
                for (String anx : criticalAnxieties) {
                    anxietiesLore.add(Component.text("• " + anx)
                            .color(NamedTextColor.WHITE)
                            .decoration(TextDecoration.ITALIC, false));
                }
            }
            anxietiesLore.add(Component.empty());
            anxietiesLore.add(Component.text("(צפייה בלבד - עדכון דרך CRM)")
                    .color(NamedTextColor.DARK_GRAY)
                    .decoration(TextDecoration.ITALIC, true));
            anxietiesMeta.lore(anxietiesLore);
            anxietiesItem.setItemMeta(anxietiesMeta);
        }
        gui.setItem(30, anxietiesItem);
        
        // Favorite Stuff (slot 32) - VIEW ONLY
        ItemStack favoritesItem = new ItemStack(Material.GOLDEN_APPLE);
        ItemMeta favoritesMeta = favoritesItem.getItemMeta();
        if (favoritesMeta != null) {
            favoritesMeta.displayName(Component.text("דברים אהובים")
                    .color(NamedTextColor.LIGHT_PURPLE)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            List<Component> favoritesLore = new ArrayList<>();
            if (favoriteStuff.isEmpty()) {
                favoritesLore.add(Component.text("לא מוגדר")
                        .color(NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false));
            } else {
                for (String fav : favoriteStuff) {
                    favoritesLore.add(Component.text("• " + fav)
                            .color(NamedTextColor.WHITE)
                            .decoration(TextDecoration.ITALIC, false));
                }
            }
            favoritesLore.add(Component.empty());
            favoritesLore.add(Component.text("(צפייה בלבד - עדכון דרך CRM)")
                    .color(NamedTextColor.DARK_GRAY)
                    .decoration(TextDecoration.ITALIC, true));
            favoritesMeta.lore(favoritesLore);
            favoritesItem.setItemMeta(favoritesMeta);
        }
        gui.setItem(32, favoritesItem);
        
        // Main Values (slot 34) - VIEW ONLY
        ItemStack valuesItem = new ItemStack(Material.NETHER_STAR);
        ItemMeta valuesMeta = valuesItem.getItemMeta();
        if (valuesMeta != null) {
            valuesMeta.displayName(Component.text("ערכים ליישום")
                    .color(NamedTextColor.YELLOW)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            List<Component> valuesLore = new ArrayList<>();
            if (mainValues.isEmpty()) {
                valuesLore.add(Component.text("לא מוגדר")
                        .color(NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false));
            } else {
                for (String val : mainValues) {
                    valuesLore.add(Component.text("• " + val)
                            .color(NamedTextColor.WHITE)
                            .decoration(TextDecoration.ITALIC, false));
                }
            }
            valuesLore.add(Component.empty());
            valuesLore.add(Component.text("(צפייה בלבד - עדכון דרך CRM)")
                    .color(NamedTextColor.DARK_GRAY)
                    .decoration(TextDecoration.ITALIC, true));
            valuesMeta.lore(valuesLore);
            valuesItem.setItemMeta(valuesMeta);
        }
        gui.setItem(34, valuesItem);
        
        // ==================== ROW 5: Back Button (slot 49) ====================
        
        // Barrier - back
        ItemStack backItem = new ItemStack(Material.BARRIER);
        ItemMeta backMeta = backItem.getItemMeta();
        if (backMeta != null) {
            backMeta.displayName(Component.text("חזרה")
                    .color(NamedTextColor.RED)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            backItem.setItemMeta(backMeta);
        }
        gui.setItem(49, backItem);
        
        // Track target
        dataManagementTargets.put(op.getUniqueId(), targetUUID);
        
        op.openInventory(gui);
    }
    
    /**
     * Open the text detail sub-menu for viewing and editing text fields.
     * Shows full text content and options to append or replace.
     * 
     * @param op The operator viewing the detail
     * @param targetUUID The target player's UUID
     * @param fieldName The field being viewed (notes, main_difficulties, self_talk_sentence)
     */
    public void openTextDetailSubMenu(Player op, UUID targetUUID, String fieldName) {
        // Create 27-slot inventory (3 rows)
        Inventory gui = Bukkit.createInventory(null, 27, Component.text(TEXT_DETAIL_TITLE)
                .color(NamedTextColor.LIGHT_PURPLE)
                .decoration(TextDecoration.BOLD, true));
        
        // Fill with gray glass panes as background
        ItemStack filler = createFillerPane();
        for (int i = 0; i < gui.getSize(); i++) {
            gui.setItem(i, filler);
        }
        
        // Get the field value based on field name
        String fieldValue = "";
        String fieldDisplayName = "";
        NamedTextColor fieldColor = NamedTextColor.WHITE;
        Material fieldMaterial = Material.PAPER;
        
        switch (fieldName) {
            case "notes" -> {
                fieldValue = plugin.getStoredNotes(targetUUID);
                fieldDisplayName = "הערות";
                fieldColor = NamedTextColor.LIGHT_PURPLE;
                fieldMaterial = Material.WRITABLE_BOOK;
            }
            case "main_difficulties" -> {
                fieldValue = plugin.getMainDifficulties(targetUUID);
                fieldDisplayName = "קשיים עיקריים";
                fieldColor = NamedTextColor.RED;
                fieldMaterial = Material.COBWEB;
            }
            case "self_talk_sentence" -> {
                fieldValue = plugin.getSelfTalkSentence(targetUUID);
                fieldDisplayName = "משפט עידוד עצמי";
                fieldColor = NamedTextColor.AQUA;
                fieldMaterial = Material.ECHO_SHARD;
            }
        }
        
        if (fieldValue == null) fieldValue = "";
        
        // ==================== ROW 1: Field Info Display (slot 13) ====================
        
        // Display item with full text in lore (hoverable)
        ItemStack displayItem = new ItemStack(fieldMaterial);
        ItemMeta displayMeta = displayItem.getItemMeta();
        if (displayMeta != null) {
            displayMeta.displayName(Component.text(fieldDisplayName)
                    .color(fieldColor)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            
            List<Component> lore = new ArrayList<>();
            lore.add(Component.empty());
            
            // Split long text into multiple lines for lore display
            if (fieldValue.isEmpty()) {
                lore.add(Component.text("(אין תוכן)")
                        .color(NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, true));
            } else {
                // Split into lines of ~40 characters
                String[] words = fieldValue.split(" ");
                StringBuilder line = new StringBuilder();
                for (String word : words) {
                    if (line.length() + word.length() + 1 > 40) {
                        lore.add(Component.text(line.toString().trim())
                                .color(NamedTextColor.WHITE)
                                .decoration(TextDecoration.ITALIC, false));
                        line = new StringBuilder();
                    }
                    line.append(word).append(" ");
                }
                if (line.length() > 0) {
                    lore.add(Component.text(line.toString().trim())
                            .color(NamedTextColor.WHITE)
                            .decoration(TextDecoration.ITALIC, false));
                }
            }
            
            lore.add(Component.empty());
            lore.add(Component.text("העבר עם העכבר לצפייה בתוכן המלא")
                    .color(NamedTextColor.DARK_GRAY)
                    .decoration(TextDecoration.ITALIC, true));
            
            displayMeta.lore(lore);
            displayItem.setItemMeta(displayMeta);
        }
        gui.setItem(13, displayItem);
        
        // ==================== ROW 2: Edit Options (slots 11, 15) ====================
        
        // Add Below / Append (slot 11) - LIME_WOOL
        ItemStack appendItem = new ItemStack(Material.LIME_WOOL);
        ItemMeta appendMeta = appendItem.getItemMeta();
        if (appendMeta != null) {
            appendMeta.displayName(Component.text("הוסף מתחת")
                    .color(NamedTextColor.GREEN)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            appendMeta.lore(List.of(
                    Component.text("הוסף טקסט חדש מתחת לקיים")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.empty(),
                    Component.text("לחץ לכתיבה בספר")
                            .color(NamedTextColor.YELLOW)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            appendItem.setItemMeta(appendMeta);
        }
        gui.setItem(11, appendItem);
        
        // Replace (slot 15) - ORANGE_WOOL
        ItemStack replaceItem = new ItemStack(Material.ORANGE_WOOL);
        ItemMeta replaceMeta = replaceItem.getItemMeta();
        if (replaceMeta != null) {
            replaceMeta.displayName(Component.text("החלף")
                    .color(NamedTextColor.GOLD)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            replaceMeta.lore(List.of(
                    Component.text("החלף את הטקסט הקיים בחדש")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.empty(),
                    Component.text("לחץ לכתיבה בספר")
                            .color(NamedTextColor.YELLOW)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            replaceItem.setItemMeta(replaceMeta);
        }
        gui.setItem(15, replaceItem);
        
        // ==================== ROW 3: Back Button (slot 22) ====================
        
        // Barrier - back
        ItemStack backItem = new ItemStack(Material.BARRIER);
        ItemMeta backMeta = backItem.getItemMeta();
        if (backMeta != null) {
            backMeta.displayName(Component.text("חזרה")
                    .color(NamedTextColor.RED)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            backItem.setItemMeta(backMeta);
        }
        gui.setItem(22, backItem);
        
        // Track target and field
        textDetailTargets.put(op.getUniqueId(), targetUUID);
        textDetailField.put(op.getUniqueId(), fieldName);
        
        op.openInventory(gui);
    }
    
    /**
     * Open the CC (Courage Coins) modification GUI.
     */
    public void openCCModifyGUI(Player op, UUID targetUUID) {
        // Create 27-slot inventory (3 rows)
        Inventory gui = Bukkit.createInventory(null, 27, Component.text(CC_MODIFY_TITLE)
                .color(NamedTextColor.GOLD)
                .decoration(TextDecoration.BOLD, true));
        
        // Fill with gray glass panes as background
        ItemStack filler = createFillerPane();
        for (int i = 0; i < gui.getSize(); i++) {
            gui.setItem(i, filler);
        }
        
        // Get current CC and rank
        long currentCC = plugin.getStoredCC(targetUUID);
        int currentRank = plugin.getStoredRank(targetUUID);
        RankDefinition rankDef = plugin.getRankDefinition(currentRank);
        
        // Green wool - add 1 CC (slot 11)
        ItemStack addCCItem = new ItemStack(Material.GREEN_WOOL);
        ItemMeta addMeta = addCCItem.getItemMeta();
        if (addMeta != null) {
            addMeta.displayName(Component.text("+1 ¢¢")
                    .color(NamedTextColor.GREEN)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            addMeta.lore(List.of(
                    Component.text("לחץ להוסיף 1 מטבע אומץ")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.empty(),
                    Component.text("¢¢ נוכחי: " + plugin.formatCC(currentCC))
                            .color(NamedTextColor.YELLOW)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.text("דרגה: (" + currentRank + ") " + rankDef.name)
                            .color(NamedTextColor.AQUA)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            addCCItem.setItemMeta(addMeta);
        }
        gui.setItem(11, addCCItem);
        
        // Red wool - remove 1 CC (slot 15)
        ItemStack removeCCItem = new ItemStack(Material.RED_WOOL);
        ItemMeta removeMeta = removeCCItem.getItemMeta();
        if (removeMeta != null) {
            removeMeta.displayName(Component.text("-1 ¢¢")
                    .color(NamedTextColor.RED)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            removeMeta.lore(List.of(
                    Component.text("לחץ להוריד 1 מטבע אומץ")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.empty(),
                    Component.text("¢¢ נוכחי: " + plugin.formatCC(currentCC))
                            .color(NamedTextColor.YELLOW)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.text("דרגה: (" + currentRank + ") " + rankDef.name)
                            .color(NamedTextColor.AQUA)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            removeCCItem.setItemMeta(removeMeta);
        }
        gui.setItem(15, removeCCItem);
        
        // Barrier - exit (slot 26, bottom far right)
        ItemStack exitItem = new ItemStack(Material.BARRIER);
        ItemMeta exitMeta = exitItem.getItemMeta();
        if (exitMeta != null) {
            exitMeta.displayName(Component.text("יציאה")
                    .color(NamedTextColor.RED)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            exitMeta.lore(List.of(
                    Component.text("לחץ לסגירת התפריט")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            exitItem.setItemMeta(exitMeta);
        }
        gui.setItem(26, exitItem);
        
        // Track the target
        ccModifyTargets.put(op.getUniqueId(), targetUUID);
        
        // Open the GUI
        op.openInventory(gui);
    }
    
    /**
     * Create a gray glass pane for GUI background.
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
     * Create the sign item for name change.
     */
    private ItemStack createSignItem(String currentName) {
        ItemStack sign = new ItemStack(Material.OAK_SIGN);
        ItemMeta meta = sign.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("שנה שם")
                    .color(NamedTextColor.GOLD)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            meta.lore(List.of(
                    Component.text("לחץ לשינוי שם ה-Overhead")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.empty(),
                    Component.text("שם נוכחי: " + currentName)
                            .color(NamedTextColor.YELLOW)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            sign.setItemMeta(meta);
        }
        return sign;
    }
    
    /**
     * Create the CC (Courage Coins) bottle item.
     */
    private ItemStack createCCBottleItem(long currentCC, int currentRank, RankDefinition rankDef) {
        ItemStack bottle = new ItemStack(Material.EXPERIENCE_BOTTLE);
        ItemMeta meta = bottle.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("הוסף ¢¢")
                    .color(NamedTextColor.GREEN)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            meta.lore(List.of(
                    Component.text("לחץ לניהול מטבעות אומץ")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.empty(),
                    Component.text("¢¢ נוכחי: " + plugin.formatCC(currentCC))
                            .color(NamedTextColor.YELLOW)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.text("דרגה: (" + currentRank + ") " + rankDef.name)
                            .color(NamedTextColor.AQUA)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            bottle.setItemMeta(meta);
        }
        return bottle;
    }
    
    /**
     * Update the CC display in the GUI after modification.
     */
    private void updateCCGUI(Inventory gui, long newCC, int rank, RankDefinition rankDef) {
        // Update green wool lore
        ItemStack addItem = gui.getItem(11);
        if (addItem != null && addItem.getType() == Material.GREEN_WOOL) {
            ItemMeta meta = addItem.getItemMeta();
            if (meta != null) {
                meta.lore(List.of(
                        Component.text("לחץ להוסיף 1 מטבע אומץ")
                                .color(NamedTextColor.GRAY)
                                .decoration(TextDecoration.ITALIC, false),
                        Component.empty(),
                        Component.text("¢¢ נוכחי: " + plugin.formatCC(newCC))
                                .color(NamedTextColor.YELLOW)
                                .decoration(TextDecoration.ITALIC, false),
                        Component.text("דרגה: (" + rank + ") " + rankDef.name)
                                .color(NamedTextColor.AQUA)
                                .decoration(TextDecoration.ITALIC, false)
                ));
                addItem.setItemMeta(meta);
            }
        }
        
        // Update red wool lore
        ItemStack removeItem = gui.getItem(15);
        if (removeItem != null && removeItem.getType() == Material.RED_WOOL) {
            ItemMeta meta = removeItem.getItemMeta();
            if (meta != null) {
                meta.lore(List.of(
                        Component.text("לחץ להוריד 1 מטבע אומץ")
                                .color(NamedTextColor.GRAY)
                                .decoration(TextDecoration.ITALIC, false),
                        Component.empty(),
                        Component.text("¢¢ נוכחי: " + plugin.formatCC(newCC))
                                .color(NamedTextColor.YELLOW)
                                .decoration(TextDecoration.ITALIC, false),
                        Component.text("דרגה: (" + rank + ") " + rankDef.name)
                                .color(NamedTextColor.AQUA)
                                .decoration(TextDecoration.ITALIC, false)
                ));
                removeItem.setItemMeta(meta);
            }
        }
    }
    
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        
        Component titleComponent = event.getView().title();
        String title = getPlainText(titleComponent);
        
        // Handle player details GUI
        if (title.contains(PLAYER_DETAILS_TITLE)) {
            event.setCancelled(true);
            handlePlayerDetailsClick(player, event);
            return;
        }
        
        // Handle CC modify GUI
        if (title.contains(CC_MODIFY_TITLE)) {
            event.setCancelled(true);
            handleCCModifyClick(player, event);
            return;
        }
        
        // Handle group management GUI
        if (title.contains(GROUP_MANAGEMENT_TITLE)) {
            event.setCancelled(true);
            handleGroupManagementClick(player, event);
            return;
        }
        
        // Handle group list GUI
        if (title.contains(GROUP_LIST_TITLE)) {
            event.setCancelled(true);
            handleGroupListClick(player, event);
            return;
        }
        
        // Handle verify sub-menu
        if (title.contains(VERIFY_SUBMENU_TITLE)) {
            event.setCancelled(true);
            handleVerifySubMenuClick(player, event);
            return;
        }
        
        // Handle data management sub-menu
        if (title.contains(DATA_MANAGEMENT_TITLE)) {
            event.setCancelled(true);
            handleDataManagementClick(player, event);
            return;
        }
        
        // Handle text detail sub-menu
        if (title.contains(TEXT_DETAIL_TITLE)) {
            event.setCancelled(true);
            handleTextDetailClick(player, event);
            return;
        }
    }
    
    private void handlePlayerDetailsClick(Player player, InventoryClickEvent event) {
        UUID targetUUID = playerDetailsTargets.get(player.getUniqueId());
        if (targetUUID == null) {
            return;
        }
        
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null) {
            return;
        }
        
        Material type = clicked.getType();
        int slot = event.getSlot();
        
        // Sign item - change name
        if (type == Material.OAK_SIGN) {
            player.closeInventory();
            startNameInput(player, targetUUID);
            return;
        }
        
        // CC bottle - open CC modify GUI
        if (type == Material.EXPERIENCE_BOTTLE) {
            player.closeInventory();
            openCCModifyGUI(player, targetUUID);
            return;
        }
        
        // Phone item (BELL) - prompt for phone number (only in row 1)
        if (type == Material.BELL && slot == 14) {
            player.closeInventory();
            startPhoneInput(player, targetUUID);
            return;
        }
        
        // Group management item (DIAMOND) - open group management GUI
        if (type == Material.DIAMOND) {
            player.closeInventory();
            openGroupManagementGUI(player, targetUUID, 0);
            return;
        }
        
        // Verify item (YELLOW_WOOL or LIME_WOOL at slot 28) - open verify sub-menu
        if ((type == Material.YELLOW_WOOL || type == Material.LIME_WOOL) && slot == 28) {
            player.closeInventory();
            openVerifySubMenu(player, targetUUID);
            return;
        }
        
        // Data management item (BOOK at slot 30) - open data management sub-menu
        if (type == Material.BOOK && slot == 30) {
            player.closeInventory();
            openDataManagementSubMenu(player, targetUUID);
            return;
        }
        
        // Ban item (TNT at slot 34) - execute ban
        if (type == Material.TNT && slot == 34) {
            player.closeInventory();
            executeBan(player, targetUUID);
            return;
        }
    }
    
    /**
     * Start name input - uses book input if available, otherwise chat.
     */
    private void startNameInput(Player player, UUID targetUUID) {
        Player targetPlayer = Bukkit.getPlayer(targetUUID);
        String targetName = targetPlayer != null ? targetPlayer.getName() : "Unknown";
        
        player.sendMessage(Component.text(""));
        player.sendMessage(Component.text("═══════════════════════════════")
                .color(NamedTextColor.GOLD));
        player.sendMessage(Component.text("  שינוי שם Overhead עבור: " + targetName)
                .color(NamedTextColor.YELLOW));
        player.sendMessage(Component.text("═══════════════════════════════")
                .color(NamedTextColor.GOLD));
        
        // Use book input if available, otherwise fallback to chat
        if (bookInputManager != null && bookInputManager.isAvailable()) {
            openBookNameInput(player, targetUUID, targetName);
        } else {
            openChatNameInput(player, targetUUID);
        }
    }
    
    /**
     * Open book GUI for name input.
     */
    private void openBookNameInput(Player player, UUID targetUUID, String targetName) {
        player.sendMessage(Component.text("  כתוב את השם החדש בספר:")
                .color(NamedTextColor.AQUA));
        player.sendMessage(Component.text(""));
        
        // Schedule book input with a small delay
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            boolean opened = bookInputManager.openBookInput(player, "הכנס שם", (p, text) -> {
                if (text == null || text.trim().isEmpty()) {
                    p.sendMessage(Component.text("שינוי השם בוטל - לא הוזן שם.")
                            .color(NamedTextColor.RED));
                    return;
                }
                
                // Use only the first line for name (names are single-line)
                String newName = text.trim().split("\n")[0].trim();
                if (newName.isEmpty()) {
                    p.sendMessage(Component.text("שינוי השם בוטל - לא הוזן שם.")
                            .color(NamedTextColor.RED));
                    return;
                }
                
                plugin.setStoredText(targetUUID, newName);
                p.sendMessage(Component.text("השם של " + targetName + " שונה ל: " + newName)
                        .color(NamedTextColor.GREEN));
                p.playSound(p.getLocation(), org.bukkit.Sound.ENTITY_VILLAGER_YES, 1.0f, 1.0f);
            });
            
            if (!opened) {
                // Book input failed, fallback to chat
                openChatNameInput(player, targetUUID);
            }
        }, 3L);
    }
    
    /**
     * Open chat input for name (fallback).
     */
    private void openChatNameInput(Player player, UUID targetUUID) {
        awaitingNameChange.put(player.getUniqueId(), targetUUID);
        
        // Send clickable cancel message
        TextComponent message = new TextComponent("  הקלד את השם החדש בצ'אט | ");
        message.setColor(net.md_5.bungee.api.ChatColor.GRAY);
        
        TextComponent cancel = new TextComponent("בטל");
        cancel.setColor(net.md_5.bungee.api.ChatColor.RED);
        cancel.setBold(true);
        cancel.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/overhead cancelnameinput"));
        
        player.spigot().sendMessage(message, cancel);
        player.sendMessage(Component.text(""));
    }
    
    /**
     * Cancel name input.
     */
    public void cancelNameInput(Player player) {
        if (awaitingNameChange.remove(player.getUniqueId()) != null) {
            player.sendMessage(Component.text("שינוי השם בוטל.")
                    .color(NamedTextColor.RED));
        }
    }
    
    /**
     * Clear all pending inputs for a player (used when starting excellent round).
     * This silently clears without sending messages.
     */
    public void clearPendingInputs(UUID playerId) {
        awaitingNameChange.remove(playerId);
        awaitingPhoneChange.remove(playerId);
        
        // Also cancel any pending book input
        if (bookInputManager != null) {
            bookInputManager.cancelInput(playerId);
        }
    }
    
    /**
     * Check if player has any pending inputs.
     */
    public boolean hasPendingInputs(UUID playerId) {
        if (awaitingNameChange.containsKey(playerId) || awaitingPhoneChange.containsKey(playerId)) {
            return true;
        }
        // Also check for pending book input
        if (bookInputManager != null && bookInputManager.hasPendingInput(playerId)) {
            return true;
        }
        return false;
    }
    
    /**
     * Start phone input - uses book input if available, otherwise chat.
     */
    private void startPhoneInput(Player player, UUID targetUUID) {
        Player targetPlayer = Bukkit.getPlayer(targetUUID);
        String targetName = targetPlayer != null ? targetPlayer.getName() : "Unknown";
        
        player.sendMessage(Component.text(""));
        player.sendMessage(Component.text("═══════════════════════════════")
                .color(NamedTextColor.AQUA));
        player.sendMessage(Component.text("  הוספת טלפון עבור: " + targetName)
                .color(NamedTextColor.YELLOW));
        player.sendMessage(Component.text("═══════════════════════════════")
                .color(NamedTextColor.AQUA));
        
        // Use book input if available, otherwise fallback to chat
        if (bookInputManager != null && bookInputManager.isAvailable()) {
            openBookPhoneInput(player, targetUUID, targetName);
        } else {
            openChatPhoneInput(player, targetUUID);
        }
    }
    
    /**
     * Open book GUI for phone input.
     */
    private void openBookPhoneInput(Player player, UUID targetUUID, String targetName) {
        player.sendMessage(Component.text("  כתוב את מספר הטלפון בספר:")
                .color(NamedTextColor.AQUA));
        player.sendMessage(Component.text(""));
        
        // Schedule book input with a small delay
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            boolean opened = bookInputManager.openBookInput(player, "הכנס טלפון", (p, text) -> {
                if (text == null || text.trim().isEmpty()) {
                    p.sendMessage(Component.text("הוספת טלפון בוטלה - לא הוזן טלפון.")
                            .color(NamedTextColor.RED));
                    return;
                }
                
                // Use only the first line for phone (phone numbers are single-line)
                String phone = text.trim().split("\n")[0].trim();
                if (phone.isEmpty()) {
                    p.sendMessage(Component.text("הוספת טלפון בוטלה - לא הוזן טלפון.")
                            .color(NamedTextColor.RED));
                    return;
                }
                
                plugin.setStoredPhone(targetUUID, phone);
                p.sendMessage(Component.text("הטלפון של " + targetName + " עודכן ל: " + phone)
                        .color(NamedTextColor.GREEN));
                p.playSound(p.getLocation(), org.bukkit.Sound.ENTITY_VILLAGER_YES, 1.0f, 1.0f);
            });
            
            if (!opened) {
                // Book input failed, fallback to chat
                openChatPhoneInput(player, targetUUID);
            }
        }, 3L);
    }
    
    /**
     * Open chat input for phone (fallback).
     */
    private void openChatPhoneInput(Player player, UUID targetUUID) {
        awaitingPhoneChange.put(player.getUniqueId(), targetUUID);
        
        // Send clickable cancel message
        TextComponent message = new TextComponent("  הכנס טלפון חדש | ");
        message.setColor(net.md_5.bungee.api.ChatColor.GRAY);
        
        TextComponent cancel = new TextComponent("בטל");
        cancel.setColor(net.md_5.bungee.api.ChatColor.RED);
        cancel.setBold(true);
        cancel.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/overhead cancelphoneinput"));
        
        player.spigot().sendMessage(message, cancel);
        player.sendMessage(Component.text(""));
    }
    
    /**
     * Cancel phone input.
     */
    public void cancelPhoneInput(Player player) {
        if (awaitingPhoneChange.remove(player.getUniqueId()) != null) {
            player.sendMessage(Component.text("הוספת טלפון בוטלה.")
                    .color(NamedTextColor.RED));
        }
    }
    
    private void handleCCModifyClick(Player player, InventoryClickEvent event) {
        UUID targetUUID = ccModifyTargets.get(player.getUniqueId());
        if (targetUUID == null) {
            return;
        }
        
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null) {
            return;
        }
        
        Material type = clicked.getType();
        
        // Green wool - add 1 CC (with title and sound effects)
        if (type == Material.GREEN_WOOL) {
            long currentCC = plugin.getStoredCC(targetUUID);
            long newCC = currentCC + 1;
            plugin.setStoredCC(targetUUID, newCC, true); // true = show effects
            
            int rank = plugin.getStoredRank(targetUUID);
            RankDefinition rankDef = plugin.getRankDefinition(rank);
            
            // Update the GUI
            updateCCGUI(event.getInventory(), newCC, rank, rankDef);
            
            // Play sound for the OP using the GUI
            player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.5f, 1.2f);
            return;
        }
        
        // Red wool - remove 1 CC (no effects for removal)
        if (type == Material.RED_WOOL) {
            long currentCC = plugin.getStoredCC(targetUUID);
            long newCC = Math.max(0, currentCC - 1);
            plugin.setStoredCC(targetUUID, newCC, false); // false = no effects
            
            int rank = plugin.getStoredRank(targetUUID);
            RankDefinition rankDef = plugin.getRankDefinition(rank);
            
            // Update the GUI
            updateCCGUI(event.getInventory(), newCC, rank, rankDef);
            
            // Play sound
            player.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, 0.5f, 0.8f);
            return;
        }
        
        // Barrier - exit
        if (type == Material.BARRIER) {
            player.closeInventory();
            player.playSound(player.getLocation(), org.bukkit.Sound.UI_BUTTON_CLICK, 0.5f, 1.0f);
        }
    }
    
    private static final String GROUP_MANAGEMENT_TITLE = "ניהול תלמיד בקבוצה";
    private static final String GROUP_LIST_TITLE = "הוסף לקבוצה";
    
    /**
     * Open group management GUI for a target player.
     */
    public void openGroupManagementGUI(Player op, UUID targetUUID, int page) {
        GroupManager groupManager = plugin.getGroupManager();
        if (groupManager == null) {
            op.sendMessage(Component.text("§cשגיאה: מנהל הקבוצות לא זמין."));
            return;
        }
        
        Player targetPlayer = Bukkit.getPlayer(targetUUID);
        String targetName = targetPlayer != null ? targetPlayer.getName() : "Unknown";
        
        // Create 27-slot inventory (3 rows)
        Inventory gui = Bukkit.createInventory(null, 27, Component.text(GROUP_MANAGEMENT_TITLE)
                .color(NamedTextColor.LIGHT_PURPLE)
                .decoration(TextDecoration.BOLD, true));
        
        // Fill with gray glass panes as background
        ItemStack filler = createFillerPane();
        for (int i = 0; i < gui.getSize(); i++) {
            gui.setItem(i, filler);
        }
        
        // Get groups the player belongs to
        List<GroupManager.GroupData> playerGroups = groupManager.getPlayerGroups(targetUUID);
        
        // Place green wool items for each group (first row, slots 0-8)
        int slot = 0;
        for (GroupManager.GroupData group : playerGroups) {
            if (slot >= 9) break; // Only show first 9 groups in first row
            
            ItemStack groupItem = new ItemStack(Material.GREEN_WOOL);
            ItemMeta meta = groupItem.getItemMeta();
            if (meta != null) {
                meta.displayName(Component.text(group.getGroupId())
                        .color(NamedTextColor.GREEN)
                        .decoration(TextDecoration.ITALIC, false)
                        .decoration(TextDecoration.BOLD, true));
                
                List<Component> lore = new ArrayList<>();
                if (!group.getDescription().isEmpty()) {
                    lore.add(Component.text(group.getDescription())
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false));
                }
                lore.add(Component.empty());
                lore.add(Component.text("לחץ להסרה מהקבוצה")
                        .color(NamedTextColor.RED)
                        .decoration(TextDecoration.ITALIC, false));
                
                meta.lore(lore);
                groupItem.setItemMeta(meta);
            }
            gui.setItem(slot, groupItem);
            slot++;
        }
        
        // Add "Join group" item at bottom left (slot 18)
        ItemStack joinItem = new ItemStack(Material.EMERALD);
        ItemMeta joinMeta = joinItem.getItemMeta();
        if (joinMeta != null) {
            joinMeta.displayName(Component.text("הוסף לקבוצה")
                    .color(NamedTextColor.GREEN)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            joinMeta.lore(List.of(
                    Component.text("לחץ לבחירת קבוצה")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            joinItem.setItemMeta(joinMeta);
        }
        gui.setItem(18, joinItem);
        
        // Add back button at bottom right (slot 26)
        ItemStack backItem = new ItemStack(Material.BARRIER);
        ItemMeta backMeta = backItem.getItemMeta();
        if (backMeta != null) {
            backMeta.displayName(Component.text("חזרה")
                    .color(NamedTextColor.RED)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            backItem.setItemMeta(backMeta);
        }
        gui.setItem(26, backItem);
        
        // Track the target
        groupManagementTargets.put(op.getUniqueId(), targetUUID);
        groupManagementPage.put(op.getUniqueId(), page);
        
        op.openInventory(gui);
    }
    
    /**
     * Open the "add to group" list GUI.
     */
    public void openGroupListGUI(Player op, UUID targetUUID, int page) {
        GroupManager groupManager = plugin.getGroupManager();
        if (groupManager == null) {
            op.sendMessage(Component.text("§cשגיאה: מנהל הקבוצות לא זמין."));
            return;
        }
        
        // Create 54-slot inventory (6 rows)
        Inventory gui = Bukkit.createInventory(null, 54, Component.text(GROUP_LIST_TITLE)
                .color(NamedTextColor.GREEN)
                .decoration(TextDecoration.BOLD, true));
        
        // Fill with gray glass panes as background
        ItemStack filler = createFillerPane();
        for (int i = 0; i < gui.getSize(); i++) {
            gui.setItem(i, filler);
        }
        
        // Get all groups
        List<GroupManager.GroupData> allGroups = groupManager.getAllGroups();
        
        // Pagination (45 items per page, leaving bottom row for navigation)
        int startIndex = page * 45;
        int endIndex = Math.min(startIndex + 45, allGroups.size());
        
        for (int i = startIndex; i < endIndex; i++) {
            GroupManager.GroupData group = allGroups.get(i);
            boolean isInGroup = group.getPlayers().contains(targetUUID);
            
            ItemStack groupItem = new ItemStack(isInGroup ? Material.LIME_WOOL : Material.WHITE_WOOL);
            ItemMeta meta = groupItem.getItemMeta();
            if (meta != null) {
                meta.displayName(Component.text(group.getGroupId())
                        .color(isInGroup ? NamedTextColor.GREEN : NamedTextColor.WHITE)
                        .decoration(TextDecoration.ITALIC, false)
                        .decoration(TextDecoration.BOLD, true));
                
                List<Component> lore = new ArrayList<>();
                if (!group.getDescription().isEmpty()) {
                    lore.add(Component.text(group.getDescription())
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false));
                }
                lore.add(Component.empty());
                if (isInGroup) {
                    lore.add(Component.text("כבר בקבוצה זו")
                            .color(NamedTextColor.GREEN)
                            .decoration(TextDecoration.ITALIC, false));
                } else {
                    lore.add(Component.text("לחץ להוספה לקבוצה")
                            .color(NamedTextColor.YELLOW)
                            .decoration(TextDecoration.ITALIC, false));
                }
                
                meta.lore(lore);
                groupItem.setItemMeta(meta);
            }
            gui.setItem(i - startIndex, groupItem);
        }
        
        // Navigation arrows if needed
        int totalPages = (int) Math.ceil(allGroups.size() / 45.0);
        
        if (page > 0) {
            ItemStack prevItem = new ItemStack(Material.ARROW);
            ItemMeta prevMeta = prevItem.getItemMeta();
            if (prevMeta != null) {
                prevMeta.displayName(Component.text("עמוד קודם")
                        .color(NamedTextColor.YELLOW)
                        .decoration(TextDecoration.ITALIC, false));
                prevItem.setItemMeta(prevMeta);
            }
            gui.setItem(45, prevItem);
        }
        
        if (page < totalPages - 1) {
            ItemStack nextItem = new ItemStack(Material.ARROW);
            ItemMeta nextMeta = nextItem.getItemMeta();
            if (nextMeta != null) {
                nextMeta.displayName(Component.text("עמוד הבא")
                        .color(NamedTextColor.YELLOW)
                        .decoration(TextDecoration.ITALIC, false));
                nextItem.setItemMeta(nextMeta);
            }
            gui.setItem(53, nextItem);
        }
        
        // Back button
        ItemStack backItem = new ItemStack(Material.BARRIER);
        ItemMeta backMeta = backItem.getItemMeta();
        if (backMeta != null) {
            backMeta.displayName(Component.text("חזרה")
                    .color(NamedTextColor.RED)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            backItem.setItemMeta(backMeta);
        }
        gui.setItem(49, backItem);
        
        // Track the target
        groupManagementTargets.put(op.getUniqueId(), targetUUID);
        groupManagementPage.put(op.getUniqueId(), page);
        
        op.openInventory(gui);
    }
    
    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        
        UUID playerUUID = player.getUniqueId();
        
        // Clean up tracking
        playerDetailsTargets.remove(playerUUID);
        ccModifyTargets.remove(playerUUID);
        groupManagementTargets.remove(playerUUID);
        groupManagementPage.remove(playerUUID);
        verifySubMenuTargets.remove(playerUUID);
        dataManagementTargets.remove(playerUUID);
        textDetailTargets.remove(playerUUID);
        textDetailField.remove(playerUUID);
    }
    
    /**
     * Handle clicks in group management GUI.
     */
    private void handleGroupManagementClick(Player player, InventoryClickEvent event) {
        UUID targetUUID = groupManagementTargets.get(player.getUniqueId());
        if (targetUUID == null) {
            return;
        }
        
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null) {
            return;
        }
        
        Material type = clicked.getType();
        
        // Green wool - clicked on a group the player belongs to (prompt removal)
        if (type == Material.GREEN_WOOL) {
            ItemMeta meta = clicked.getItemMeta();
            if (meta != null && meta.hasDisplayName()) {
                String groupId = getPlainText(meta.displayName());
                player.closeInventory();
                promptGroupRemoval(player, targetUUID, groupId);
            }
            return;
        }
        
        // Emerald - open group list to add to a group
        if (type == Material.EMERALD) {
            player.closeInventory();
            openGroupListGUI(player, targetUUID, 0);
            return;
        }
        
        // Barrier - go back to player details
        if (type == Material.BARRIER) {
            player.closeInventory();
            Player targetPlayer = Bukkit.getPlayer(targetUUID);
            if (targetPlayer != null) {
                openPlayerDetailsGUI(player, targetPlayer);
            }
            return;
        }
    }
    
    /**
     * Handle clicks in group list GUI (add to group).
     */
    private void handleGroupListClick(Player player, InventoryClickEvent event) {
        UUID targetUUID = groupManagementTargets.get(player.getUniqueId());
        if (targetUUID == null) {
            return;
        }
        
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null) {
            return;
        }
        
        Material type = clicked.getType();
        int slot = event.getSlot();
        int page = groupManagementPage.getOrDefault(player.getUniqueId(), 0);
        
        // Arrow - navigation
        if (type == Material.ARROW) {
            if (slot == 45) {
                // Previous page
                player.closeInventory();
                openGroupListGUI(player, targetUUID, Math.max(0, page - 1));
            } else if (slot == 53) {
                // Next page
                player.closeInventory();
                openGroupListGUI(player, targetUUID, page + 1);
            }
            return;
        }
        
        // Barrier - go back to group management
        if (type == Material.BARRIER) {
            player.closeInventory();
            openGroupManagementGUI(player, targetUUID, 0);
            return;
        }
        
        // White wool - add to group
        if (type == Material.WHITE_WOOL) {
            ItemMeta meta = clicked.getItemMeta();
            if (meta != null && meta.hasDisplayName()) {
                String groupId = getPlainText(meta.displayName());
                player.closeInventory();
                promptGroupAddition(player, targetUUID, groupId);
            }
            return;
        }
        
        // Lime wool - already in group, do nothing (or show message)
        if (type == Material.LIME_WOOL) {
            player.sendMessage(Component.text("§eהתלמיד כבר בקבוצה זו."));
            return;
        }
    }
    
    /**
     * Handle clicks in verify sub-menu.
     */
    private void handleVerifySubMenuClick(Player player, InventoryClickEvent event) {
        UUID targetUUID = verifySubMenuTargets.get(player.getUniqueId());
        if (targetUUID == null) {
            return;
        }
        
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null) {
            return;
        }
        
        Material type = clicked.getType();
        
        // Green wool - verify player
        if (type == Material.GREEN_WOOL) {
            player.closeInventory();
            
            // Set verified to true
            plugin.setVerified(targetUUID, true);
            
            // Get target player for teleport and notification
            Player targetPlayer = Bukkit.getPlayer(targetUUID);
            String targetName = targetPlayer != null ? targetPlayer.getName() : 
                    Bukkit.getOfflinePlayer(targetUUID).getName();
            
            player.sendMessage(Component.text("§a✓ השחקן " + targetName + " אומת בהצלחה!"));
            
            // Complete verification flow if online
            if (targetPlayer != null && plugin.getVerificationManager() != null) {
                plugin.getVerificationManager().completeVerification(targetPlayer);
            }
            return;
        }
        
        // Barrier - go back to player details
        if (type == Material.BARRIER) {
            player.closeInventory();
            openPlayerDetailsGUI(player, targetUUID);
            return;
        }
    }
    
    /**
     * Handle clicks in data management sub-menu.
     */
    private void handleDataManagementClick(Player player, InventoryClickEvent event) {
        UUID targetUUID = dataManagementTargets.get(player.getUniqueId());
        if (targetUUID == null) {
            return;
        }
        
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null) {
            return;
        }
        
        Material type = clicked.getType();
        int slot = event.getSlot();
        
        // ==================== ROW 1: Basic Info (slots 10-15) ====================
        
        // Phone (slot 10, BELL)
        if (type == Material.BELL && slot == 10) {
            player.closeInventory();
            startPhoneInput(player, targetUUID);
            return;
        }
        
        // Email (slot 11, PAPER)
        if (type == Material.PAPER && slot == 11) {
            player.closeInventory();
            startEmailInput(player, targetUUID);
            return;
        }
        
        // Overhead Name (slot 12, NAME_TAG)
        if (type == Material.NAME_TAG && slot == 12) {
            player.closeInventory();
            startNameInput(player, targetUUID);
            return;
        }
        
        // Birthdate (slot 13, CAKE)
        if (type == Material.CAKE && slot == 13) {
            player.closeInventory();
            startBirthdateInput(player, targetUUID);
            return;
        }
        
        // Client Status (slot 14, EMERALD)
        if (type == Material.EMERALD && slot == 14) {
            player.closeInventory();
            cycleClientStatus(player, targetUUID);
            return;
        }
        
        // Verified Status (slot 15) - view only, no action
        
        // ==================== ROW 2: Text Fields with Detail View (slots 19, 21, 23) ====================
        
        // Notes (slot 19, WRITABLE_BOOK) - Open detail sub-menu
        if (type == Material.WRITABLE_BOOK && slot == 19) {
            player.closeInventory();
            openTextDetailSubMenu(player, targetUUID, "notes");
            return;
        }
        
        // Main Difficulties (slot 21, COBWEB) - Open detail sub-menu
        if (type == Material.COBWEB && slot == 21) {
            player.closeInventory();
            openTextDetailSubMenu(player, targetUUID, "main_difficulties");
            return;
        }
        
        // Self Talk Sentence (slot 23, ECHO_SHARD) - Open detail sub-menu
        if (type == Material.ECHO_SHARD && slot == 23) {
            player.closeInventory();
            openTextDetailSubMenu(player, targetUUID, "self_talk_sentence");
            return;
        }
        
        // ==================== ROW 3: List Fields - VIEW ONLY (no click actions) ====================
        // Slots 28, 30, 32, 34 - Compass, Spider Eye, Golden Apple, Nether Star
        // These are view-only, clicks are ignored
        
        // ==================== ROW 5: Back Button (slot 49) ====================
        
        // Barrier - go back to player details
        if (type == Material.BARRIER) {
            player.closeInventory();
            openPlayerDetailsGUI(player, targetUUID);
            return;
        }
    }
    
    /**
     * Handle clicks in text detail sub-menu.
     */
    private void handleTextDetailClick(Player player, InventoryClickEvent event) {
        UUID targetUUID = textDetailTargets.get(player.getUniqueId());
        String fieldName = textDetailField.get(player.getUniqueId());
        if (targetUUID == null || fieldName == null) {
            return;
        }
        
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null) {
            return;
        }
        
        Material type = clicked.getType();
        int slot = event.getSlot();
        
        // Append (slot 11, LIME_WOOL) - Add below existing text
        if (type == Material.LIME_WOOL && slot == 11) {
            player.closeInventory();
            startTextFieldInput(player, targetUUID, fieldName, true); // append mode
            return;
        }
        
        // Replace (slot 15, ORANGE_WOOL) - Replace existing text
        if (type == Material.ORANGE_WOOL && slot == 15) {
            player.closeInventory();
            startTextFieldInput(player, targetUUID, fieldName, false); // replace mode
            return;
        }
        
        // Barrier - go back to data management
        if (type == Material.BARRIER) {
            player.closeInventory();
            // Clean up tracking
            textDetailTargets.remove(player.getUniqueId());
            textDetailField.remove(player.getUniqueId());
            openDataManagementSubMenu(player, targetUUID);
            return;
        }
    }
    
    /**
     * Execute ban on a player.
     */
    private void executeBan(Player op, UUID targetUUID) {
        Player targetPlayer = Bukkit.getPlayer(targetUUID);
        String targetName = targetPlayer != null ? targetPlayer.getName() : 
                Bukkit.getOfflinePlayer(targetUUID).getName();
        
        if (targetName == null) {
            op.sendMessage(Component.text("§cלא ניתן למצוא את שם השחקן."));
            return;
        }
        
        // Confirm ban with clickable message
        op.sendMessage(Component.empty());
        op.sendMessage(Component.text("═══════════════════════════════")
                .color(NamedTextColor.RED));
        op.sendMessage(Component.text("  ⚠ האם לחסום את " + targetName + "?")
                .color(NamedTextColor.RED));
        op.sendMessage(Component.text("  פעולה זו אינה הפיכה!")
                .color(NamedTextColor.GRAY));
        
        // Send clickable ban message
        TextComponent message = new TextComponent("  ");
        
        TextComponent confirm = new TextComponent("אישור חסימה");
        confirm.setColor(net.md_5.bungee.api.ChatColor.RED);
        confirm.setBold(true);
        confirm.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, 
                "/ban " + targetName));
        
        op.spigot().sendMessage(message, confirm);
        
        op.sendMessage(Component.text("═══════════════════════════════")
                .color(NamedTextColor.RED));
        op.sendMessage(Component.empty());
    }
    
    /**
     * Start email input for a target player.
     */
    private void startEmailInput(Player player, UUID targetUUID) {
        Player targetPlayer = Bukkit.getPlayer(targetUUID);
        String targetName = targetPlayer != null ? targetPlayer.getName() : "Unknown";
        
        player.sendMessage(Component.empty());
        player.sendMessage(Component.text("═══════════════════════════════")
                .color(NamedTextColor.YELLOW));
        player.sendMessage(Component.text("  עדכון אימייל עבור: " + targetName)
                .color(NamedTextColor.YELLOW));
        player.sendMessage(Component.text("═══════════════════════════════")
                .color(NamedTextColor.YELLOW));
        
        if (bookInputManager != null && bookInputManager.isAvailable()) {
            player.sendMessage(Component.text("  כתוב את האימייל בספר:")
                    .color(NamedTextColor.AQUA));
            player.sendMessage(Component.empty());
            
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                bookInputManager.openBookInput(player, "הכנס אימייל", (p, text) -> {
                    if (text == null || text.trim().isEmpty()) {
                        p.sendMessage(Component.text("עדכון האימייל בוטל.")
                                .color(NamedTextColor.RED));
                        return;
                    }
                    
                    String email = text.trim().split("\n")[0].trim();
                    plugin.setStoredEmail(targetUUID, email);
                    p.sendMessage(Component.text("האימייל של " + targetName + " עודכן ל: " + email)
                            .color(NamedTextColor.GREEN));
                    p.playSound(p.getLocation(), org.bukkit.Sound.ENTITY_VILLAGER_YES, 1.0f, 1.0f);
                });
            }, 3L);
        }
    }
    
    /**
     * Start notes input for a target player.
     */
    private void startNotesInput(Player player, UUID targetUUID) {
        Player targetPlayer = Bukkit.getPlayer(targetUUID);
        String targetName = targetPlayer != null ? targetPlayer.getName() : "Unknown";
        
        player.sendMessage(Component.empty());
        player.sendMessage(Component.text("═══════════════════════════════")
                .color(NamedTextColor.LIGHT_PURPLE));
        player.sendMessage(Component.text("  עדכון הערות עבור: " + targetName)
                .color(NamedTextColor.YELLOW));
        player.sendMessage(Component.text("═══════════════════════════════")
                .color(NamedTextColor.LIGHT_PURPLE));
        
        if (bookInputManager != null && bookInputManager.isAvailable()) {
            player.sendMessage(Component.text("  כתוב את ההערות בספר:")
                    .color(NamedTextColor.AQUA));
            player.sendMessage(Component.empty());
            
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                bookInputManager.openBookInput(player, "הכנס הערות", (p, text) -> {
                    if (text == null || text.trim().isEmpty()) {
                        p.sendMessage(Component.text("עדכון ההערות בוטל.")
                                .color(NamedTextColor.RED));
                        return;
                    }
                    
                    plugin.setStoredNotes(targetUUID, text.trim());
                    p.sendMessage(Component.text("ההערות של " + targetName + " עודכנו.")
                            .color(NamedTextColor.GREEN));
                    p.playSound(p.getLocation(), org.bukkit.Sound.ENTITY_VILLAGER_YES, 1.0f, 1.0f);
                });
            }, 3L);
        }
    }
    
    /**
     * Start text field input for a target player with append/replace mode.
     * Used for notes, main_difficulties, and self_talk_sentence fields.
     * 
     * @param player The OP player
     * @param targetUUID The target player's UUID
     * @param fieldName The field being edited
     * @param appendMode If true, append to existing text; if false, replace
     */
    private void startTextFieldInput(Player player, UUID targetUUID, String fieldName, boolean appendMode) {
        Player targetPlayer = Bukkit.getPlayer(targetUUID);
        String targetName = targetPlayer != null ? targetPlayer.getName() : "Unknown";
        
        // Get field display name and current value
        String fieldDisplayName;
        String currentValue;
        NamedTextColor color;
        
        switch (fieldName) {
            case "notes" -> {
                fieldDisplayName = "הערות";
                currentValue = plugin.getStoredNotes(targetUUID);
                color = NamedTextColor.LIGHT_PURPLE;
            }
            case "main_difficulties" -> {
                fieldDisplayName = "קשיים עיקריים";
                currentValue = plugin.getMainDifficulties(targetUUID);
                color = NamedTextColor.RED;
            }
            case "self_talk_sentence" -> {
                fieldDisplayName = "משפט עידוד עצמי";
                currentValue = plugin.getSelfTalkSentence(targetUUID);
                color = NamedTextColor.AQUA;
            }
            default -> {
                player.sendMessage(Component.text("שדה לא מוכר: " + fieldName).color(NamedTextColor.RED));
                return;
            }
        }
        
        if (currentValue == null) currentValue = "";
        
        String modeText = appendMode ? "הוספה מתחת" : "החלפה";
        
        player.sendMessage(Component.empty());
        player.sendMessage(Component.text("═══════════════════════════════")
                .color(color));
        player.sendMessage(Component.text("  " + modeText + " - " + fieldDisplayName + " עבור: " + targetName)
                .color(NamedTextColor.YELLOW));
        player.sendMessage(Component.text("═══════════════════════════════")
                .color(color));
        
        if (bookInputManager != null && bookInputManager.isAvailable()) {
            if (appendMode && !currentValue.isEmpty()) {
                player.sendMessage(Component.text("  תוכן נוכחי: " + 
                        (currentValue.length() > 50 ? currentValue.substring(0, 50) + "..." : currentValue))
                        .color(NamedTextColor.GRAY));
            }
            player.sendMessage(Component.text("  כתוב את הטקסט החדש בספר:")
                    .color(NamedTextColor.AQUA));
            player.sendMessage(Component.empty());
            
            final String existingValue = currentValue;
            
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                bookInputManager.openBookInput(player, "הכנס " + fieldDisplayName, (p, text) -> {
                    if (text == null || text.trim().isEmpty()) {
                        p.sendMessage(Component.text("העדכון בוטל.")
                                .color(NamedTextColor.RED));
                        // Return to detail sub-menu
                        openTextDetailSubMenu(p, targetUUID, fieldName);
                        return;
                    }
                    
                    String newValue;
                    if (appendMode && !existingValue.isEmpty()) {
                        // Append with newline
                        newValue = existingValue + "\n" + text.trim();
                    } else {
                        // Replace entirely
                        newValue = text.trim();
                    }
                    
                    // Save based on field type
                    switch (fieldName) {
                        case "notes" -> plugin.setStoredNotes(targetUUID, newValue);
                        case "main_difficulties" -> plugin.setMainDifficulties(targetUUID, newValue);
                        case "self_talk_sentence" -> plugin.setSelfTalkSentence(targetUUID, newValue);
                    }
                    
                    p.sendMessage(Component.text(fieldDisplayName + " של " + targetName + " עודכן.")
                            .color(NamedTextColor.GREEN));
                    p.playSound(p.getLocation(), org.bukkit.Sound.ENTITY_VILLAGER_YES, 1.0f, 1.0f);
                    
                    // Return to detail sub-menu to see the updated value
                    openTextDetailSubMenu(p, targetUUID, fieldName);
                });
            }, 3L);
        } else {
            player.sendMessage(Component.text("שגיאה: מנהל הספר לא זמין.")
                    .color(NamedTextColor.RED));
        }
    }
    
    /**
     * Start birthdate input for a target player.
     */
    private void startBirthdateInput(Player player, UUID targetUUID) {
        Player targetPlayer = Bukkit.getPlayer(targetUUID);
        String targetName = targetPlayer != null ? targetPlayer.getName() : "Unknown";
        
        player.sendMessage(Component.empty());
        player.sendMessage(Component.text("═══════════════════════════════")
                .color(NamedTextColor.WHITE));
        player.sendMessage(Component.text("  עדכון תאריך לידה עבור: " + targetName)
                .color(NamedTextColor.YELLOW));
        player.sendMessage(Component.text("  פורמט: DD/MM/YYYY")
                .color(NamedTextColor.GRAY));
        player.sendMessage(Component.text("═══════════════════════════════")
                .color(NamedTextColor.WHITE));
        
        if (bookInputManager != null && bookInputManager.isAvailable()) {
            player.sendMessage(Component.text("  כתוב את התאריך בספר:")
                    .color(NamedTextColor.AQUA));
            player.sendMessage(Component.empty());
            
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                bookInputManager.openBookInput(player, "הכנס תאריך לידה", (p, text) -> {
                    if (text == null || text.trim().isEmpty()) {
                        p.sendMessage(Component.text("עדכון התאריך בוטל.")
                                .color(NamedTextColor.RED));
                        return;
                    }
                    
                    String birthdate = text.trim().split("\n")[0].trim();
                    plugin.setStoredBirthdate(targetUUID, birthdate);
                    p.sendMessage(Component.text("תאריך הלידה של " + targetName + " עודכן ל: " + birthdate)
                            .color(NamedTextColor.GREEN));
                    p.playSound(p.getLocation(), org.bukkit.Sound.ENTITY_VILLAGER_YES, 1.0f, 1.0f);
                });
            }, 3L);
        }
    }
    
    /**
     * Cycle client status between lead -> client -> past-client -> lead.
     */
    private void cycleClientStatus(Player player, UUID targetUUID) {
        String currentStatus = plugin.getClientStatus(targetUUID);
        String newStatus;
        
        switch (currentStatus) {
            case "lead" -> newStatus = "client";
            case "client" -> newStatus = "past-client";
            case "past-client" -> newStatus = "lead";
            default -> newStatus = "lead";
        }
        
        plugin.setClientStatus(targetUUID, newStatus);
        
        Player targetPlayer = Bukkit.getPlayer(targetUUID);
        String targetName = targetPlayer != null ? targetPlayer.getName() : "Unknown";
        
        player.sendMessage(Component.text("§a✓ סטטוס הלקוח של " + targetName + " שונה ל: " + newStatus));
        player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_VILLAGER_YES, 1.0f, 1.0f);
        
        // Reopen the data management menu to show updated status
        openDataManagementSubMenu(player, targetUUID);
    }
    
    /**
     * Prompt for group removal with clickable confirmation.
     */
    private void promptGroupRemoval(Player player, UUID targetUUID, String groupId) {
        Player targetPlayer = Bukkit.getPlayer(targetUUID);
        String targetName = targetPlayer != null ? targetPlayer.getName() : "Unknown";
        
        player.sendMessage(Component.text(""));
        player.sendMessage(Component.text("═══════════════════════════════")
                .color(NamedTextColor.RED));
        player.sendMessage(Component.text("  האם להוציא את " + targetName + " מהקבוצה " + groupId + "?")
                .color(NamedTextColor.YELLOW));
        
        // Send clickable removal message
        TextComponent message = new TextComponent("  ");
        
        TextComponent remove = new TextComponent("הוצאה");
        remove.setColor(net.md_5.bungee.api.ChatColor.RED);
        remove.setBold(true);
        remove.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, 
                "/overhead group " + groupId + " remove " + targetName));
        
        player.spigot().sendMessage(message, remove);
        
        player.sendMessage(Component.text("═══════════════════════════════")
                .color(NamedTextColor.RED));
        player.sendMessage(Component.text(""));
    }
    
    /**
     * Prompt for group addition with clickable confirmation.
     */
    private void promptGroupAddition(Player player, UUID targetUUID, String groupId) {
        Player targetPlayer = Bukkit.getPlayer(targetUUID);
        String targetName = targetPlayer != null ? targetPlayer.getName() : "Unknown";
        
        player.sendMessage(Component.text(""));
        player.sendMessage(Component.text("═══════════════════════════════")
                .color(NamedTextColor.GREEN));
        player.sendMessage(Component.text("  האם להוסיף את " + targetName + " לקבוצה " + groupId + "?")
                .color(NamedTextColor.YELLOW));
        
        // Send clickable addition message
        TextComponent message = new TextComponent("  ");
        
        TextComponent add = new TextComponent("הוסף");
        add.setColor(net.md_5.bungee.api.ChatColor.GREEN);
        add.setBold(true);
        add.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, 
                "/overhead group " + groupId + " add " + targetName));
        
        player.spigot().sendMessage(message, add);
        
        player.sendMessage(Component.text("═══════════════════════════════")
                .color(NamedTextColor.GREEN));
        player.sendMessage(Component.text(""));
    }
    
    @EventHandler
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        UUID playerUUID = player.getUniqueId();
        
        // Check if player is awaiting name change input
        UUID nameTargetUUID = awaitingNameChange.get(playerUUID);
        if (nameTargetUUID != null) {
            handleNameChangeChat(player, playerUUID, nameTargetUUID, event);
            return;
        }
        
        // Check if player is awaiting phone change input
        UUID phoneTargetUUID = awaitingPhoneChange.get(playerUUID);
        if (phoneTargetUUID != null) {
            handlePhoneChangeChat(player, playerUUID, phoneTargetUUID, event);
            return;
        }
    }
    
    private void handleNameChangeChat(Player player, UUID playerUUID, UUID targetUUID, AsyncPlayerChatEvent event) {
        // Cancel the chat message
        event.setCancelled(true);
        
        String message = event.getMessage().trim();
        
        // Handle cancel
        if (message.equalsIgnoreCase("cancel") || message.equalsIgnoreCase("בטל")) {
            awaitingNameChange.remove(playerUUID);
            
            // Run on main thread
            Bukkit.getScheduler().runTask(plugin, () -> {
                player.sendMessage(Component.text("שינוי השם בוטל.")
                        .color(NamedTextColor.RED));
            });
            return;
        }
        
        // Set the new name
        awaitingNameChange.remove(playerUUID);
        
        // Run on main thread since we're modifying plugin data
        Bukkit.getScheduler().runTask(plugin, () -> {
            plugin.setStoredText(targetUUID, message);
            
            Player targetPlayer = Bukkit.getPlayer(targetUUID);
            String targetName = targetPlayer != null ? targetPlayer.getName() : "Unknown";
            
            player.sendMessage(Component.text("השם של " + targetName + " שונה ל: " + message)
                    .color(NamedTextColor.GREEN));
            player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_VILLAGER_YES, 1.0f, 1.0f);
        });
    }
    
    private void handlePhoneChangeChat(Player player, UUID playerUUID, UUID targetUUID, AsyncPlayerChatEvent event) {
        // Cancel the chat message
        event.setCancelled(true);
        
        String message = event.getMessage().trim();
        
        // Handle cancel
        if (message.equalsIgnoreCase("cancel") || message.equalsIgnoreCase("בטל")) {
            awaitingPhoneChange.remove(playerUUID);
            
            // Run on main thread
            Bukkit.getScheduler().runTask(plugin, () -> {
                player.sendMessage(Component.text("הוספת טלפון בוטלה.")
                        .color(NamedTextColor.RED));
            });
            return;
        }
        
        // Set the new phone
        awaitingPhoneChange.remove(playerUUID);
        
        // Run on main thread since we're modifying plugin data
        Bukkit.getScheduler().runTask(plugin, () -> {
            plugin.setStoredPhone(targetUUID, message);
            
            Player targetPlayer = Bukkit.getPlayer(targetUUID);
            String targetName = targetPlayer != null ? targetPlayer.getName() : "Unknown";
            
            player.sendMessage(Component.text("הטלפון של " + targetName + " עודכן ל: " + message)
                    .color(NamedTextColor.GREEN));
            player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_VILLAGER_YES, 1.0f, 1.0f);
        });
    }
    
    /**
     * Helper to get plain text from a Component.
     */
    private String getPlainText(Component component) {
        if (component == null) {
            return "";
        }
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(component);
    }
}
